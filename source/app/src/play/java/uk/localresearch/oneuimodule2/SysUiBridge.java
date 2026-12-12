package uk.localresearch.oneuimodule2;

import android.content.Context;

import java.util.List;

/** Play-flavor zero-hook stub (standalone suggestion cards only; zero System UI broadcasts). */
final class SysUiBridge {
    private SysUiBridge() {}

    static boolean inlineEnabled(Context c) {
        return false;
    }

    static void resetConfirmation() {}

    static boolean push(Context c, String key, String state, List<String> replies, long waitMs) {
        return false;
    }

    static void clearIfPushed(Context c, String key) {}

    static String statusText() {
        return "Standalone on-device suggestion cards active.";
    }
}
