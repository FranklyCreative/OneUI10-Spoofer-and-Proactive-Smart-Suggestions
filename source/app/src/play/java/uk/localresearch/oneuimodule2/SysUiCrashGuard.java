package uk.localresearch.oneuimodule2;

import android.content.Context;

/** Play-flavor zero-root stub (no System UI hooks or root cleanup). */
final class SysUiCrashGuard {
    private SysUiCrashGuard() {}

    static boolean isPaused(Context ctx) {
        return false;
    }

    static void clearPause(Context ctx) {}
}
