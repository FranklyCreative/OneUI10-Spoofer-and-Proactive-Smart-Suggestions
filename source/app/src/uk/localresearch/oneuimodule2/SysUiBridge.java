package uk.localresearch.oneuimodule2;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.HandlerThread;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * App side of the in-notification replies. Sends reply text for one notification key to System UI only
 * (explicit package, receiver guarded by our signature permission). System UI answers ACK when our hook is loaded.
 */
final class SysUiBridge {
    private SysUiBridge() {}

    static final String ACTION = Config.PKG + ".SYSUI_REPLIES";
    static final String PERM = Config.PKG + ".permission.SYSUI_BRIDGE";
    static final String SYSUI = "com.android.systemui";
    static final String EXTRA_KEY = "key", EXTRA_STATE = "state", EXTRA_REPLIES = "replies";
    static final int ACK = 0x5A1;

    static volatile long lastAckAt;
    static volatile long lastNoAckAt;
    private static final Set<String> PUSHED = ConcurrentHashMap.newKeySet();
    private static Handler resultHandler;

    private static synchronized Handler handler() {
        if (resultHandler == null) {
            HandlerThread t = new HandlerThread("sysui-bridge");
            t.start();
            resultHandler = new Handler(t.getLooper());
        }
        return resultHandler;
    }

    /** Blocks up to waitMs. True when System UI's hook took it. */
    static boolean push(Context c, String key, String state, List<String> replies, long waitMs) {
        if (!SysUiPayload.validState(state)) return false;
        if (!SysUiPayload.STATE_PING.equals(state) && !SysUiPayload.validKey(key)) return false;
        try {
            Intent i = new Intent(ACTION).setPackage(SYSUI)
                    .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                    .putExtra(EXTRA_KEY, key == null ? "" : key)
                    .putExtra(EXTRA_STATE, state);
            if (replies != null) i.putExtra(EXTRA_REPLIES, replies.toArray(new String[0]));
            final CountDownLatch latch = new CountDownLatch(1);
            final int[] code = {0};
            BroadcastReceiver result = new BroadcastReceiver() {
                @Override public void onReceive(Context ctx, Intent in) {
                    code[0] = getResultCode();
                    latch.countDown();
                }
            };
            c.sendOrderedBroadcast(i, null, result, handler(), 0, null, null);
            latch.await(waitMs, TimeUnit.MILLISECONDS);
            boolean ok = code[0] == ACK;
            if (ok) {
                lastAckAt = System.currentTimeMillis();
                if (SysUiPayload.STATE_CLEAR.equals(state)) PUSHED.remove(key);
                else if (!SysUiPayload.STATE_PING.equals(state)) PUSHED.add(key);
            } else {
                lastNoAckAt = System.currentTimeMillis();
            }
            return ok;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Clears replies we put on a notification (after the owner replied or it was dismissed). */
    static void clearIfPushed(Context c, String key) {
        if (key != null && PUSHED.contains(key)) push(c, key, SysUiPayload.STATE_CLEAR, null, 300);
    }

    static String statusText() {
        if (lastAckAt == 0 && lastNoAckAt == 0) return "System UI replies hook: not checked yet.";
        if (lastAckAt >= lastNoAckAt) return "System UI replies hook: active. Replies appear inside the app's own notification.";
        return "System UI replies hook: not active. Using the separate Suggestions card. Enable System UI in the module's Vector scope, then restart System UI.";
    }
}
