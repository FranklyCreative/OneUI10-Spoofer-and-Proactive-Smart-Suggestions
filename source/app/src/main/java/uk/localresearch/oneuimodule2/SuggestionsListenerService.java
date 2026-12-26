package uk.localresearch.oneuimodule2;

import android.app.Notification;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import java.util.List;

/**
 * Reads notifications on device and posts suggestion cards when the feature is on.
 * Does nothing if the master toggle is off. Never uploads notification content.
 */
public final class SuggestionsListenerService extends NotificationListenerService {

    private Handler worker;
    private static volatile SuggestionsListenerService instance;
    private static final java.util.concurrent.ConcurrentHashMap<String, Long> LAST_CHANGE = new java.util.concurrent.ConcurrentHashMap<>();

    /** Live notification by key, straight from the listener (its PendingIntents keep their allowlist token). */
    static StatusBarNotification findActive(String key) {
        SuggestionsListenerService s = instance;
        if (s == null || key == null) return null;
        try {
            StatusBarNotification[] a = s.getActiveNotifications(new String[]{key});
            return a != null && a.length > 0 ? a[0] : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** v2.8: keys currently showing, so an update (e.g. my reply appended) can be told apart from a new post. */
    private static final java.util.Set<String> LIVE = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final SysUiPayload.ProactiveDedupeCache PROACTIVE_DEDUPE = new SysUiPayload.ProactiveDedupeCache();

    // Read only on an explicit foreground request. Null distinguishes a disconnected listener.
    static StatusBarNotification[] currentForBrief() {
        SuggestionsListenerService service = instance;
        if (service == null) return null;
        try { return service.getActiveNotifications(); }
        catch (RuntimeException disconnected) { return null; }
    }

    /**
     * Read-only Gemini Live Headline probe. Returns null when the listener is disconnected,
     * otherwise whether the Google app currently has notification id 100 on the Live channel.
     */
    static Boolean geminiLiveHeadlineNotificationPresent() {
        StatusBarNotification[] active = currentForBrief();
        if (active == null) return null;
        try {
            for (StatusBarNotification sbn : active) {
                if (sbn == null) continue;
                String channel = null;
                if (sbn.getNotification() != null) {
                    channel = sbn.getNotification().getChannelId();
                }
                if (Config.isGeminiLiveHeadlineNotification(sbn.getPackageName(), sbn.getId(), channel)) {
                    return Boolean.TRUE;
                }
            }
            return Boolean.FALSE;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Read-only probe for Google {@code mobile_control_channel_id}. Returns null when the listener
     * is disconnected. This channel does not drive the Headline pill.
     */
    static Boolean geminiMobileControlNotificationPresent() {
        StatusBarNotification[] active = currentForBrief();
        if (active == null) return null;
        try {
            for (StatusBarNotification sbn : active) {
                if (sbn == null) continue;
                String channel = null;
                if (sbn.getNotification() != null) {
                    channel = sbn.getNotification().getChannelId();
                }
                if (Config.isGeminiMobileControlNotification(sbn.getPackageName(), channel)) {
                    return Boolean.TRUE;
                }
            }
            return Boolean.FALSE;
        } catch (Throwable ignored) {
            return null;
        }
    }

    static Long lastChange(String key) { return key == null ? null : LAST_CHANGE.get(key); }

    static android.content.Context instanceOr(android.content.Context c) {
        SuggestionsListenerService s = instance;
        return s != null ? s : c;
    }

    private static void noteChange(String key) {
        if (key == null) return;
        LAST_CHANGE.put(key, SystemClock.elapsedRealtime());
        if (LAST_CHANGE.size() > 200) LAST_CHANGE.clear();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        CrashReporter.install(this);
        HandlerThread t = new HandlerThread("suggest-worker");
        t.setDaemon(true);
        t.start();
        worker = new Handler(t.getLooper());
    }

    @Override
    public void onDestroy() {
        if (instance == this) instance = null;
        if (worker != null) worker.getLooper().quitSafely();
        super.onDestroy();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_UI_HIDDEN) GemmaRuntime.release();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        GemmaRuntime.release();
    }

    @Override
    public void onListenerDisconnected() {
        if (instance == this) instance = null;
        GemmaRuntime.release();
    }

    @Override
    public void onListenerConnected() {
        instance = this;
        Log.w(SuggestionsConfig.TAG, "notification listener connected");
        try {
            StatusBarNotification[] act = getActiveNotifications();
            if (act != null) for (StatusBarNotification a : act) if (a != null) LIVE.add(a.getKey());
        } catch (Throwable ignored) {}
        if (worker != null && ((SuggestionsConfig.enabled(this) && SysUiBridge.inlineEnabled(this))
                || SysUiBridge.proactiveEnabled(this))) {
            worker.post(() -> SysUiBridge.push(this, null, SysUiPayload.STATE_PING, null, 1500));
        }
    }

    @Override
    public void onNotificationPosted(final StatusBarNotification sbn) {
        if (sbn == null || worker == null) return;
        if (!SuggestionsConfig.enabled(this) && !SysUiBridge.proactiveEnabled(this)) return;
        noteChange(sbn.getKey());
        final boolean wasLive = !LIVE.add(sbn.getKey());
        if (LIVE.size() > 500) LIVE.clear();
        final NotifContext x;
        try {
            // Snapshot now; the StatusBarNotification must not be used off-thread after cancellation.
            x = NotifContext.from(this, sbn);
            x.updateOfLive = wasLive;
        } catch (Throwable t) {
            Log.w(SuggestionsConfig.TAG, "snapshot failed " + sbn.getPackageName() + ": " + t.getClass().getSimpleName());
            return;
        }
        worker.post(() -> handle(x));
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn == null) return;
        noteChange(sbn.getKey());
        final String key = sbn.getKey();
        LIVE.remove(key);
        PROACTIVE_DEDUPE.forget(key);
        if (Config.PKG.equals(sbn.getPackageName()) || getPackageName().equals(sbn.getPackageName())) CardDedupe.forget(sbn.getId());
        if (worker != null && ((SuggestionsConfig.enabled(this) && SysUiBridge.inlineEnabled(this))
                || SysUiBridge.proactiveEnabled(this))) {
            worker.post(() -> SysUiBridge.clearIfPushed(this, key));
        }
    }

    private void handle(NotifContext x) {
        try {
            boolean cardsEnabled = SuggestionsConfig.enabled(this);
            boolean proactiveEnabled = SysUiBridge.proactiveEnabled(this);
            if (!cardsEnabled && !proactiveEnabled) return;
            if (Config.PKG.equals(x.pkg) || getPackageName().equals(x.pkg)) return;
            if (ProactiveSuggestionExtractor.isHardDenied(x.pkg)) return;
            if (SuggestionsConfig.CHANNEL_ID.equals(x.channel)) return;
            if (x.ongoing) return;
            if ((x.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
            if (SuggestionsConfig.inQuietHours(this)) return;
            if (!SuggestionsConfig.chargingOk(this)) return;

            SuggestionsConfig.rememberPackage(this, x.pkg);
            java.util.Set<String> cardAllow = SuggestionsConfig.allowlist(this);
            boolean cardsAllowed = cardsEnabled && cardAllow.contains(x.pkg);
            boolean proactiveAllowed = proactiveEnabled
                    && !ProactiveSuggestionExtractor.isHardDenied(x.pkg)
                    && (SysUiBridge.proactiveAllowlist(this).contains(x.pkg) || cardAllow.contains(x.pkg));
            if (!cardsAllowed && !proactiveAllowed) return;
            String why = x.conversationReason();
            if (SuggestionsConfig.isSystemNoise(x.pkg, x.category, x.title, x.text, why == null)) { skip("system-noise", x); return; }
            // v2.8: like / follow / repost / summary alerts get nothing at all (X wraps them in MessagingStyle + Reply).
            String alert = ConversationGate.engagementReason(x.title, x.convTitle, x.text, x.messages.size());
            if (alert != null) { skip(alert, x); return; }
            // v2.9: calendar / reminder / alarm alerts already show the event; only genuinely useful extras
            String cal = CalendarGate.sourceReason(x.pkg, x.category);
            if (cal != null) { handleCalendar(x, cal, cardsAllowed, proactiveAllowed); return; }

            if (why == null) handleMessage(x, cardsAllowed, proactiveAllowed);
            else handleOther(x, cardsAllowed, proactiveAllowed);
        } catch (Throwable t) {
            Log.w(SuggestionsConfig.TAG, "handle failed: " + t.getClass().getSimpleName());
        }
    }

    private void handleMessage(NotifContext x, boolean cardsAllowed, boolean proactiveAllowed) {
        if (x.title.isEmpty() && x.text.isEmpty() && x.messages.isEmpty()) return;
        if (ConversationGate.skipSelfLast(x.lastIsMine(), x.updateOfLive)) {
            skip("self-last", x);
            PROACTIVE_DEDUPE.forget(x.key);
            if ((cardsAllowed && SysUiBridge.inlineEnabled(this)) || proactiveAllowed) {
                SysUiBridge.clearIfPushed(this, x.key); // I've replied: old suggestions no longer fit
            }
            return;
        }
        String proactiveBody = proactiveMessageBody(x);
        if (!cardsAllowed && proactiveAllowed && PROACTIVE_DEDUPE.isDuplicate(x.key, x.title, proactiveBody)) {
            return;
        }
        // v2.8: chats only debounce; they no longer share the hourly card cap that alerts used to fill up.
        if (!RateLimiter.allowChat(this, "reply|" + x.convKey(), 4)) { skip("debounce", x); return; }

        List<String> generatedReplies = null;
        if (cardsAllowed) {
            generatedReplies = handleMessageReplies(x);
        }
        if (proactiveAllowed) {
            pushProactiveForMessage(x, proactiveBody, generatedReplies);
        }
    }

    private List<String> handleMessageReplies(NotifContext x) {
        if (AiRouter.canUseAi(this)) {
            long t0 = SystemClock.elapsedRealtime();
            boolean allowInline = SuggestionsConfig.enabled(this) && SysUiBridge.inlineEnabled(this);
            // In-notification only when user explicitly opted in; otherwise safe standalone suggestion card.
            boolean inNotif = allowInline && x.canDirectReply() && x.key != null
                    && SysUiBridge.push(this, x.key, SysUiPayload.STATE_THINKING, null, 700);
            SuggestionStore.Entry e = inNotif ? SuggestionNotifier.newEntry(x) : SuggestionNotifier.postThinking(this, x);
            AiRouter.ReplyOutcome out = AiRouter.generateReplies(this, x, 25_000);
            if (out.replies != null && !out.replies.isEmpty()) {
                if (inNotif && allowInline && SysUiBridge.push(this, x.key, SysUiPayload.STATE_READY, out.replies, 1000)) {
                    SuggestionNotifier.markInline(this, e, x, out.replies, out.source, SystemClock.elapsedRealtime() - t0);
                    return out.replies;
                }
                SuggestionNotifier.postReplies(this, e, x, out.replies, out.source, SystemClock.elapsedRealtime() - t0);
                return out.replies;
            }
            if (inNotif && allowInline) SysUiBridge.push(this, x.key, SysUiPayload.STATE_CLEAR, null, 300);
            List<Suggestion> rules = SuggestionRules.fromNotification(x.pkg, x.title, x.text);
            if (!rules.isEmpty()) SuggestionNotifier.postActions(this, e, x, rules, "rules", SystemClock.elapsedRealtime() - t0);
            else SuggestionNotifier.cancel(this, e);
            return null;
        }
        List<Suggestion> rules = SuggestionRules.fromNotification(x.pkg, x.title, x.text);
        if (!rules.isEmpty()) SuggestionNotifier.postActions(this, null, x, rules, "rules", 0);
        return null;
    }

    private static String proactiveMessageBody(NotifContext x) {
        String latest = x.lastIncomingText();
        return (latest != null && !latest.trim().isEmpty()) ? latest : x.text;
    }

    private void pushProactiveForMessage(NotifContext x, String body, List<String> precomputedReplies) {
        try {
            if (x == null || !SysUiPayload.shouldServeProactiveKey(x.key)) return;
            if (!PROACTIVE_DEDUPE.shouldProcess(x.key, x.title, body)) return;

            List<String> replies = precomputedReplies;
            if ((replies == null || replies.isEmpty()) && AiRouter.canUseAi(this)) {
                AiRouter.ReplyOutcome ro = AiRouter.generateReplies(this, x, 25_000);
                if (ro != null && ro.replies != null && !ro.replies.isEmpty()) {
                    replies = ro.replies;
                }
            }

            List<Suggestion> actions = null;
            List<ProactiveSuggestionExtractor.Suggestion> extracted =
                    ProactiveSuggestionExtractor.extract(x.title, body);
            List<Suggestion> ruleActions = SuggestionRules.fromNotification(x.pkg, x.title, body);
            boolean hasActionSignal = (extracted != null && !extracted.isEmpty())
                    || (ruleActions != null && !ruleActions.isEmpty());
            if (AiRouter.canUseAi(this) && (hasActionSignal || replies == null || replies.isEmpty())) {
                AiRouter.ActionOutcome ao = AiRouter.generateActions(this, x.pkg, x.title, body);
                if (ao != null && ao.actions != null && !ao.actions.isEmpty()) {
                    actions = ao.actions;
                }
            }
            if (actions == null || actions.isEmpty()) {
                actions = SysUiPayload.extractorToSuggestions(x.pkg, extracted);
            }
            if (actions == null || actions.isEmpty()) {
                actions = ruleActions;
            }

            List<Suggestion> replySuggestions = SysUiPayload.repliesToSuggestions(x.pkg, replies);
            List<Suggestion> merged = SysUiPayload.mergeProactiveActionsAndReplies(actions, replySuggestions);
            if (!merged.isEmpty()) {
                SysUiBridge.pushProactive(this, x.key, x.pkg, x.title, body, merged, 1000L);
            }
        } catch (Throwable t) {
            Log.w(SuggestionsConfig.TAG, "proactive message push skipped: " + t.getClass().getSimpleName());
        }
    }

    private void pushProactiveActions(NotifContext x, String body, List<Suggestion> precomputed) {
        try {
            if (x == null || !SysUiPayload.shouldServeProactiveKey(x.key)) return;
            if (!PROACTIVE_DEDUPE.shouldProcess(x.key, x.title, body)) return;
            List<Suggestion> actions = precomputed;
            if ((actions == null || actions.isEmpty()) && AiRouter.canUseAi(this)) {
                AiRouter.ActionOutcome out = AiRouter.generateActions(this, x.pkg, x.title, body);
                if (out != null && out.actions != null && !out.actions.isEmpty()) {
                    actions = out.actions;
                }
            }
            if (actions == null || actions.isEmpty()) {
                List<ProactiveSuggestionExtractor.Suggestion> extracted =
                        ProactiveSuggestionExtractor.extract(x.title, body);
                actions = SysUiPayload.extractorToSuggestions(x.pkg, extracted);
            }
            if (actions == null || actions.isEmpty()) {
                actions = SuggestionRules.fromNotification(x.pkg, x.title, body);
            }
            if (actions != null && !actions.isEmpty()) {
                SysUiBridge.pushProactive(this, x.key, x.pkg, x.title, body, actions, 1000L);
            }
        } catch (Throwable t) {
            Log.w(SuggestionsConfig.TAG, "proactive push skipped: " + t.getClass().getSimpleName());
        }
    }

    private static void skip(String reason, NotifContext x) {
        Log.w(SuggestionsConfig.TAG, "skip " + reason + " " + x.pkg);
    }

    private void handleCalendar(NotifContext x, String reason, boolean cardsAllowed, boolean proactiveAllowed) {
        java.util.Calendar now = java.util.Calendar.getInstance();
        int minute = now.get(java.util.Calendar.HOUR_OF_DAY) * 60 + now.get(java.util.Calendar.MINUTE);
        List<Suggestion> list = CalendarGate.usefulActions(x.pkg, x.title, x.text, minute);
        if (list.isEmpty()) { skip(reason, x); return; }
        if (!cardsAllowed && proactiveAllowed && PROACTIVE_DEDUPE.isDuplicate(x.key, x.title, x.text)) {
            return;
        }
        if (!RateLimiter.allow(this, "card|" + x.convKey(), -1)) { skip("rate", x); return; }
        Log.w(SuggestionsConfig.TAG, "calendar-useful " + list.size() + " " + x.pkg);
        if (cardsAllowed) {
            SuggestionNotifier.postActions(this, null, x, list, "rules", 0);
        }
        if (proactiveAllowed && SysUiPayload.shouldServeProactiveKey(x.key)
                && PROACTIVE_DEDUPE.shouldProcess(x.key, x.title, x.text)) {
            SysUiBridge.pushProactive(this, x.key, x.pkg, x.title, x.text, list, 1000L);
        }
    }

    private void handleOther(NotifContext x, boolean cardsAllowed, boolean proactiveAllowed) {
        if (!cardsAllowed && proactiveAllowed && PROACTIVE_DEDUPE.isDuplicate(x.key, x.title, x.text)) {
            return;
        }
        if (!RateLimiter.allow(this, "card|" + x.convKey(), -1)) { skip("rate", x); return; }
        if (!cardsAllowed) {
            if (proactiveAllowed) pushProactiveActions(x, x.text, null);
            return;
        }
        long t0 = SystemClock.elapsedRealtime();
        SuggestionStore.Entry e = null;
        List<Suggestion> list = null;
        String source = "rules";
        if (AiRouter.canUseAi(this)) {
            e = SuggestionNotifier.postThinking(this, x);
            AiRouter.ActionOutcome out = AiRouter.generateActions(this, x.pkg, x.title, x.text);
            if (out.actions != null && !out.actions.isEmpty()) {
                list = out.actions;
                source = out.source;
            }
        }
        if (list == null || list.isEmpty()) list = SuggestionRules.fromNotification(x.pkg, x.title, x.text);
        if (proactiveAllowed) {
            pushProactiveActions(x, x.text, list);
        }
        if (list == null || list.isEmpty()) {
            SuggestionNotifier.cancel(this, e);
            return;
        }
        SuggestionNotifier.postActions(this, e, x, list, source, SystemClock.elapsedRealtime() - t0);
    }
}
