package uk.localresearch.oneuimodule2;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.widget.RemoteViews;

import java.util.List;

/** Galaxy AI-style suggestion cards: sparkle icon, gradient chips, one card per conversation. */
final class SuggestionNotifier {
    private SuggestionNotifier() {}

    static final int ACCENT = 0xFF3581FF; // Galaxy AI sparkle blue

    static void ensureChannel(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(
                SuggestionsConfig.CHANNEL_ID, SuggestionsConfig.CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription(c.getString(R.string.ui_local_suggestions_from_your_notifications_nothing_is));
        ch.setSound(null, null);
        ch.enableVibration(false);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    /** Stable id per source conversation, so a newer result replaces the older card. */
    static int idFor(String convKey) {
        return 8000 + ((convKey == null ? 0 : convKey.hashCode()) & 0x7FFF);
    }

    static String subtitleFor(NotifContext x) {
        String who = x.who();
        return who == null || who.isEmpty() ? labelFor(x) : NotifContext.clip(who, 40);
    }

    static void fill(SuggestionStore.Entry e, NotifContext x) {
        e.who = x.who() == null ? "" : NotifContext.clip(x.who(), 40);
        e.preview = NotifContext.clip(x.lastIncomingText(), 160);
        e.isMessage = x.isMessage();
        if (x.contentIntent != null) e.contentIntent = x.contentIntent;
    }

    /** Now Brief style context line, e.g. "Reply to Lisa on WhatsApp." */
    static String contextLine(SuggestionStore.Entry e) {
        String first = e.who == null ? "" : e.who.trim();
        int sp = first.indexOf(' ');
        if (sp > 0 && !first.startsWith("+")) first = first.substring(0, sp);
        String app = e.sourceLabel == null ? "" : e.sourceLabel;
        if (e.isMessage && !first.isEmpty()) return "Reply to " + first + (app.isEmpty() ? "." : " on " + app + ".");
        return app.isEmpty() ? "Suggested for this notification." : "Suggested from " + app + ".";
    }

    static String labelFor(NotifContext x) {
        return x.appLabel == null || x.appLabel.isEmpty() ? x.pkg : x.appLabel;
    }

    /** Store entry for a conversation without posting a card (used when replies go inside the app's own notification). */
    static SuggestionStore.Entry newEntry(NotifContext x) {
        SuggestionStore.Entry e = new SuggestionStore.Entry(idFor(x.convKey()));
        e.title = "Writing reply suggestions…";
        e.subtitle = subtitleFor(x);
        e.sourceLabel = labelFor(x);
        fill(e, x);
        e.sourceKey = x.key;
        e.replyIntent = x.replyIntent;
        e.remoteInputs = x.remoteInputs;
        SuggestionStore.put(e);
        return e;
    }

    /** Replies were placed in the source notification by the System UI hook; no separate card. */
    static void markInline(Context c, SuggestionStore.Entry e, NotifContext x, List<String> replies, long ms) {
        markInline(c, e, x, replies, "gemma", ms);
    }

    /** Replies were placed in the source notification by the System UI hook, recording the AI source. */
    static void markInline(Context c, SuggestionStore.Entry e, NotifContext x, List<String> replies, String source, long ms) {
        e.replies.clear();
        e.replies.addAll(replies);
        e.title = (x.isGroup ? "Reply in " : "Reply to ") + NotifContext.clip(x.who(), 40);
        e.source = source == null || source.isEmpty() ? "gemma" : source;
        e.latencyMs = ms;
        e.state = SuggestionStore.READY;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(e.id); // remove any older standalone card for this chat
        SuggestionLog.record(c, new Suggestion("reply-inline", e.title, "", "", "systemui", "", x.pkg, ""));
    }

    /** Immediately shows "Galaxy AI is thinking…" for this conversation. */
    static SuggestionStore.Entry postThinking(Context c, NotifContext x) {
        int id = idFor(x.convKey());
        SuggestionStore.Entry e = new SuggestionStore.Entry(id);
        e.title = x.isMessage() ? "Writing reply suggestions…" : "Looking for suggestions…";
        e.subtitle = subtitleFor(x);
        e.sourceLabel = labelFor(x);
        fill(e, x);
        e.sourceKey = x.key;
        e.replyIntent = x.replyIntent;
        e.remoteInputs = x.remoteInputs;
        SuggestionStore.put(e);
        notifyEntry(c, e, x.pkg, true);
        return e;
    }

    static void postReplies(Context c, SuggestionStore.Entry e, NotifContext x, List<String> replies, String source, long ms) {
        e.replies.clear();
        e.replies.addAll(replies);
        e.title = (x.isGroup ? "Reply in " : "Reply to ") + NotifContext.clip(x.who(), 40);
        e.subtitle = subtitleFor(x);
        e.sourceLabel = labelFor(x);
        fill(e, x);
        e.source = source;
        e.latencyMs = ms;
        e.state = SuggestionStore.READY;
        e.updated = System.currentTimeMillis();
        notifyEntry(c, e, x.pkg, false);
        SuggestionLog.record(c, new Suggestion("reply", e.title, "", "", "send", "", x.pkg, ""));
    }

    static void postActions(Context c, SuggestionStore.Entry e, NotifContext x, List<Suggestion> list, String source, long ms) {
        // v2.9: no add-event action for a notification that already comes from a calendar
        if (CalendarGate.isCalendarSource(x.pkg, x.category)) {
            List<Suggestion> keep = new java.util.ArrayList<>();
            for (Suggestion s : list) if (!CalendarGate.isAddEvent(s)) keep.add(s);
            list = keep;
        }
        if (list.isEmpty()) { cancel(c, e); return; }
        // v2.9: one card per identical suggestion set
        int cardId = e != null ? e.id : idFor(x.convKey());
        int dup = CardDedupe.duplicateOf(CardDedupe.signature(x.pkg, list.subList(0, Math.min(3, list.size()))), cardId, System.currentTimeMillis());
        if (dup >= 0) {
            android.util.Log.w(SuggestionsConfig.TAG, "skip duplicate-card " + x.pkg);
            if (e != null && e.id != dup) cancel(c, e);
            return;
        }
        if (e == null) {
            e = new SuggestionStore.Entry(idFor(x.convKey()));
            SuggestionStore.put(e);
        }
        e.actions.clear();
        e.actions.addAll(list.subList(0, Math.min(3, list.size())));
        e.title = list.get(0).title;
        e.sourceLabel = labelFor(x);
        fill(e, x);
        e.subtitle = subtitleFor(x) + (list.get(0).body.isEmpty() ? "" : "\n" + NotifContext.clip(list.get(0).body, 120));
        e.source = source;
        e.latencyMs = ms;
        e.state = SuggestionStore.READY;
        e.updated = System.currentTimeMillis();
        notifyEntry(c, e, x.pkg, false);
        for (Suggestion s : e.actions) SuggestionLog.record(c, s);
    }

    static void cancel(Context c, SuggestionStore.Entry e) {
        if (e == null) return;
        CardDedupe.forget(e.id);
        e.state = SuggestionStore.FAILED;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(e.id);
    }

    private static void notifyEntry(Context c, SuggestionStore.Entry e, String sourcePkg, boolean thinking) {
        ensureChannel(c);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        RemoteViews small = new RemoteViews(c.getPackageName(), R.layout.notif_suggest_small);
        RemoteViews big = new RemoteViews(c.getPackageName(), R.layout.notif_suggest_big);
        String headline = thinking ? "Suggested replies" : e.title;
        small.setTextViewText(R.id.title, headline);
        big.setTextViewText(R.id.title, headline);

        int[] chips = {R.id.chip0, R.id.chip1, R.id.chip2};
        int[] boxes = {R.id.chipbox0, R.id.chipbox1, R.id.chipbox2};
        String firstLine = e.subtitle;
        big.setTextViewText(R.id.context, contextLine(e));
        // Animated stars: twinkle loop while thinking, one burst when results land (AVDs started by ProgressBar).
        big.setViewVisibility(R.id.star_loop, thinking ? android.view.View.VISIBLE : android.view.View.GONE);
        big.setViewVisibility(R.id.star_burst, thinking ? android.view.View.GONE : android.view.View.VISIBLE);
        if (thinking) {
            small.setTextViewText(R.id.subtitle, "Writing replies… · " + e.subtitle);
            big.setTextViewText(R.id.title, e.isMessage ? "Writing replies…" : "Looking for suggestions…");
            big.setTextViewText(R.id.subtitle, e.preview == null || e.preview.isEmpty() ? e.subtitle : "“" + e.preview + "”");
            big.setViewVisibility(R.id.bars, android.view.View.VISIBLE);
        } else if (!e.replies.isEmpty()) {
            small.setTextViewText(R.id.subtitle, "“" + e.replies.get(0) + "”" + (e.replies.size() > 1 ? "  +" + (e.replies.size() - 1) : ""));
            if (e.preview != null && !e.preview.isEmpty()) big.setTextViewText(R.id.subtitle, "“" + e.preview + "”");
            else big.setViewVisibility(R.id.subtitle, android.view.View.GONE);
            for (int i = 0; i < chips.length && i < e.replies.size(); i++) {
                String r = e.replies.get(i);
                big.setTextViewText(chips[i], r);
                big.setViewVisibility(boxes[i], android.view.View.VISIBLE);
                big.setOnClickPendingIntent(boxes[i],
                        SuggestionActionReceiver.pendingReply(c, e, i, r, e.canSend() ? "send" : "copy"));
            }
        } else {
            small.setTextViewText(R.id.subtitle, firstLine.replace('\n', ' '));
            big.setTextViewText(R.id.subtitle, firstLine);
            for (int i = 0; i < chips.length && i < e.actions.size(); i++) {
                Suggestion s = e.actions.get(i);
                big.setTextViewText(chips[i], s.actionLabel + (s.body.isEmpty() || s.type.equals("calendar") ? "" : "  ·  " + NotifContext.clip(s.body, 50)));
                big.setViewVisibility(boxes[i], android.view.View.VISIBLE);
                big.setOnClickPendingIntent(boxes[i], SuggestionActionReceiver.pending(c, e.id * 4 + i, s.actionKind, s.actionData, e.id));
            }
        }

        Intent sheet = new Intent(c, SuggestionSheetActivity.class)
                .setData(Uri.parse("suggest-sheet:" + e.id))
                .putExtra(SuggestionSheetActivity.EXTRA_ID, e.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent open = PendingIntent.getActivity(c, e.id, sheet,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String sourceLabel = e.sourceLabel == null || e.sourceLabel.isEmpty() ? null : e.sourceLabel;
        if (!thinking && "chatgpt".equals(e.source)) {
            sourceLabel = sourceLabel == null ? "ChatGPT fallback" : (sourceLabel + " · ChatGPT fallback");
        } else if (!thinking && "gemini".equals(e.source)) {
            sourceLabel = sourceLabel == null ? "Gemini fallback" : (sourceLabel + " · Gemini fallback");
        }
        Notification.Builder b = new Notification.Builder(c, SuggestionsConfig.CHANNEL_ID)
                .setSmallIcon(Icon.createWithResource(c, R.drawable.sparkle_small))
                .setColor(ACCENT)
                .setStyle(new Notification.DecoratedCustomViewStyle())
                .setCustomContentView(small)
                .setCustomBigContentView(big)
                .setContentTitle(headline)
                .setContentText(e.subtitle)
                .setSubText(sourceLabel)
                .setContentIntent(open)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setGroup("suggest:" + sourcePkg)
                .setCategory(Notification.CATEGORY_RECOMMENDATION)
                .setVisibility(Notification.VISIBILITY_PRIVATE);
        if (thinking) b.setTimeoutAfter(60_000);
        else b.setTimeoutAfter(30 * 60_000L);
        nm.notify(e.id, b.build());
    }

    /** Old single-suggestion path, kept for rules-only cards. */
    static void post(Context c, Suggestion s) {
        NotifContext x = new NotifContext();
        x.pkg = s.sourcePkg;
        x.appLabel = s.sourcePkg;
        x.title = s.debounceKey;
        postActions(c, null, x, java.util.Collections.singletonList(s), "rules", 0);
    }
}
