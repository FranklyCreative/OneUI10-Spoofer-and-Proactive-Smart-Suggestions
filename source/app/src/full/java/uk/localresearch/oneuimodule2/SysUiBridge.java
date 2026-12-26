package uk.localresearch.oneuimodule2;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * App side of the optional in-notification replies and Proactive Assistance chips.
 * Sends suggestion payloads for one notification key to System UI only (explicit package,
 * receiver guarded by our signature permission). Uses rate-limited non-foreground ping
 * and non-blocking sendBroadcast once confirmed so System UI never hits a foreground broadcast ANR.
 */
final class SysUiBridge {
    private SysUiBridge() {}

    static final String ACTION = Config.PKG + ".SYSUI_REPLIES";
    static final String PERM = Config.PKG + ".permission.SYSUI_BRIDGE";
    static final String SYSUI = "com.android.systemui";
    static final String EXTRA_KEY = "key", EXTRA_STATE = "state", EXTRA_REPLIES = "replies";
    static final String EXTRA_PROACTIVE_KINDS = "proactive_kinds";
    static final String EXTRA_PROACTIVE_LABELS = "proactive_labels";
    static final String EXTRA_PROACTIVE_PAYLOADS = "proactive_payloads";
    static final String EXTRA_PROACTIVE_POPUP = "proactive_popup";
    static final String EXTRA_PROACTIVE_TITLE = "proactive_title";
    static final String EXTRA_PROACTIVE_PREVIEW = "proactive_preview";
    static final String EXTRA_PROACTIVE_PKG = "proactive_pkg";
    static final int ACK = 0x5A1;
    static final long PING_MIN_INTERVAL_MS = 30_000L;

    static volatile long lastAckAt;
    static volatile long lastNoAckAt;
    static volatile boolean bridgeConfirmed;
    private static volatile long lastPingAtMs;
    private static final Set<String> PUSHED = ConcurrentHashMap.newKeySet();
    private static Handler resultHandler;

    private static synchronized Handler handler() {
        if (resultHandler == null) {
            HandlerThread t = new HandlerThread("sysui-bridge");
            t.setDaemon(true);
            t.start();
            resultHandler = new Handler(t.getLooper());
        }
        return resultHandler;
    }

    @SuppressWarnings("deprecation")
    private static SharedPreferences spoofPrefs(Context c) {
        try {
            return c.getSharedPreferences(Config.PREFS, Context.MODE_WORLD_READABLE);
        } catch (SecurityException se) {
            return c.getSharedPreferences(Config.PREFS, Context.MODE_PRIVATE);
        }
    }

    /** True only when the user explicitly opted into inline System UI reply pills. */
    static boolean inlineEnabled(Context c) {
        if (c == null) return Config.D_SYSUI_INLINE_REPLIES;
        try {
            return spoofPrefs(c).getBoolean(Config.K_SYSUI_INLINE_REPLIES, Config.D_SYSUI_INLINE_REPLIES);
        } catch (Throwable t) {
            return Config.D_SYSUI_INLINE_REPLIES;
        }
    }

    /** True only when the user explicitly opted into Proactive Assistance chips. */
    static boolean proactiveEnabled(Context c) {
        if (c == null) return Config.D_PROACTIVE_ASSISTANCE;
        try {
            return spoofPrefs(c).getBoolean(Config.K_PROACTIVE_ASSISTANCE, Config.D_PROACTIVE_ASSISTANCE);
        } catch (Throwable t) {
            return Config.D_PROACTIVE_ASSISTANCE;
        }
    }

    /** True only when both Proactive Assistance and the opt-in floating popup are enabled. */
    static boolean proactivePopupEnabled(Context c) {
        if (!proactiveEnabled(c)) return false;
        try {
            return spoofPrefs(c).getBoolean(Config.K_PROACTIVE_FLOATING_POPUP, Config.D_PROACTIVE_FLOATING_POPUP);
        } catch (Throwable t) {
            return Config.D_PROACTIVE_FLOATING_POPUP;
        }
    }

    /** True when either inline replies or proactive assistance needs the System UI bridge. */
    static boolean bridgeEnabled(Context c) {
        return inlineEnabled(c) || proactiveEnabled(c);
    }

    /** Allowlist configured on Proactive Assistance settings, always stripped of hard-denied packages. */
    static Set<String> proactiveAllowlist(Context c) {
        Set<String> fallback = ProactiveSuggestionExtractor.defaultAllowlist();
        if (c == null) return fallback;
        try {
            Set<String> stored = spoofPrefs(c).getStringSet(Config.K_PROACTIVE_ALLOWLIST, null);
            Set<String> out = stored == null ? fallback : new HashSet<>(stored);
            out.removeIf(ProactiveSuggestionExtractor::isHardDenied);
            return out;
        } catch (Throwable t) {
            return fallback;
        }
    }

    static void resetConfirmation() {
        bridgeConfirmed = false;
        lastPingAtMs = 0L;
    }

    /**
     * Pushes reply state to System UI.
     * STATE_PING uses a rate-limited background ordered broadcast once per 30s;
     * once confirmed, STATE_THINKING / STATE_READY / STATE_CLEAR use non-blocking sendBroadcast().
     */
    static boolean push(Context c, String key, String state, List<String> replies, long waitMs) {
        if (c == null || !SysUiPayload.validState(state)) return false;
        if (SysUiPayload.STATE_PROACTIVE.equals(state)) return false;
        if (!SysUiPayload.STATE_PING.equals(state) && !SysUiPayload.validKey(key)) return false;
        if (SysUiPayload.STATE_PING.equals(state)) {
            if (!bridgeEnabled(c)) return false;
        } else if (!SysUiPayload.STATE_CLEAR.equals(state) && !inlineEnabled(c)) {
            return false;
        }
        try {
            Intent i = new Intent(ACTION).setPackage(SYSUI)
                    .putExtra(EXTRA_KEY, key == null ? "" : key)
                    .putExtra(EXTRA_STATE, state);
            if (replies != null) i.putExtra(EXTRA_REPLIES, replies.toArray(new String[0]));

            if (SysUiPayload.STATE_PING.equals(state)) {
                long now = SystemClock.elapsedRealtime();
                if (lastPingAtMs > 0L && (now - lastPingAtMs) < PING_MIN_INTERVAL_MS) {
                    return bridgeConfirmed;
                }
                lastPingAtMs = now;
                final CountDownLatch latch = new CountDownLatch(1);
                final int[] code = {0};
                BroadcastReceiver result = new BroadcastReceiver() {
                    @Override public void onReceive(Context ctx, Intent in) {
                        code[0] = getResultCode();
                        latch.countDown();
                    }
                };
                long boundedWait = Math.min(Math.max(waitMs, 100L), 1500L);
                c.sendOrderedBroadcast(i, null, result, handler(), 0, null, null);
                latch.await(boundedWait, TimeUnit.MILLISECONDS);
                boolean ok = code[0] == ACK;
                bridgeConfirmed = ok;
                if (ok) {
                    lastAckAt = System.currentTimeMillis();
                } else {
                    lastNoAckAt = System.currentTimeMillis();
                }
                return ok;
            }

            if (SysUiPayload.STATE_CLEAR.equals(state)) {
                PUSHED.remove(key);
                if (!bridgeConfirmed) return false;
                c.sendBroadcast(i);
                return true;
            }

            if (!bridgeConfirmed) {
                if (!push(c, null, SysUiPayload.STATE_PING, null, Math.min(Math.max(waitMs, 200L), 1000L))) {
                    return false;
                }
            }
            c.sendBroadcast(i);
            PUSHED.add(key);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean pushProactive(Context c, String key, List<Suggestion> actions, long waitMs) {
        return pushProactive(c, key, null, null, null, actions, waitMs);
    }

    /**
     * Pushes validated Proactive Assistance action chips to System UI over the signature-protected
     * bridge so ZZLF renders them natively inside NudgeEnergyEffectView (16-stop GoogleColors AGSL)
     * and optionally displays the device-wide One UI 9.5 glowing floating popup.
     */
    static boolean pushProactive(Context c, String key, String sourcePkg, String title,
                                 String preview, List<Suggestion> actions, long waitMs) {
        if (c == null || !SysUiPayload.shouldServeProactiveKey(key) || !proactiveEnabled(c)) return false;
        List<SysUiPayload.ProactiveChip> chips = SysUiPayload.fromSuggestions(actions);
        if (chips.isEmpty()) return false;
        return sendProactivePayload(c, key, sourcePkg, title, preview, chips,
                proactivePopupEnabled(c), false, waitMs);
    }

    /**
     * Sends a live self-test floating popup over the real signature-protected System UI bridge so
     * the user can verify both bridge ACK and the glowing floating popup card immediately.
     */
    static boolean pushProactivePopupTest(Context c, String title, String preview,
                                          List<Suggestion> actions, long waitMs) {
        if (c == null) return false;
        List<SysUiPayload.ProactiveChip> chips = SysUiPayload.fromSuggestions(actions);
        if (chips.isEmpty()) return false;
        resetConfirmation();
        return sendProactivePayload(c, SysUiPayload.PROACTIVE_POPUP_TEST_KEY, Config.PKG,
                title, preview, chips, true, true, waitMs);
    }

    private static boolean sendProactivePayload(Context c, String key, String sourcePkg,
                                                String title, String preview,
                                                List<SysUiPayload.ProactiveChip> chips,
                                                boolean showPopup, boolean forcePing, long waitMs) {
        try {
            if (forcePing || !bridgeConfirmed) {
                if (!push(c, null, SysUiPayload.STATE_PING, null, Math.min(Math.max(waitMs, 200L), 1200L))) {
                    return false;
                }
            }
            int n = chips.size();
            String[] kinds = new String[n];
            String[] labels = new String[n];
            String[] payloads = new String[n];
            for (int i = 0; i < n; i++) {
                SysUiPayload.ProactiveChip chip = chips.get(i);
                kinds[i] = chip.kind;
                labels[i] = chip.label;
                payloads[i] = chip.payload;
            }
            Intent in = new Intent(ACTION).setPackage(SYSUI)
                    .putExtra(EXTRA_KEY, key)
                    .putExtra(EXTRA_STATE, SysUiPayload.STATE_PROACTIVE)
                    .putExtra(EXTRA_PROACTIVE_KINDS, kinds)
                    .putExtra(EXTRA_PROACTIVE_LABELS, labels)
                    .putExtra(EXTRA_PROACTIVE_PAYLOADS, payloads)
                    .putExtra(EXTRA_PROACTIVE_POPUP, showPopup)
                    .putExtra(EXTRA_PROACTIVE_PKG, sourcePkg == null ? "" : sourcePkg)
                    .putExtra(EXTRA_PROACTIVE_TITLE, SysUiPayload.cleanPopupTitle(title))
                    .putExtra(EXTRA_PROACTIVE_PREVIEW, SysUiPayload.cleanPopupPreview(preview));
            c.sendBroadcast(in);
            if (!SysUiPayload.isProactivePopupTestKey(key)) PUSHED.add(key);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Clears replies or proactive chips we put on a notification (after reply or dismissal). */
    static void clearIfPushed(Context c, String key) {
        if (key != null && PUSHED.contains(key)) push(c, key, SysUiPayload.STATE_CLEAR, null, 300);
    }

    static String statusText() {
        if (lastAckAt == 0 && lastNoAckAt == 0) {
            return "System UI inline replies: off or not checked yet (using safe standalone cards).";
        }
        if (bridgeConfirmed && lastAckAt >= lastNoAckAt) {
            return "System UI inline replies: active. Replies appear inside the app's own notification.";
        }
        return "System UI inline replies: not active. Using the separate Suggestions card. Enable inline replies here, tick System UI in Vector scope, then restart System UI.";
    }
}
