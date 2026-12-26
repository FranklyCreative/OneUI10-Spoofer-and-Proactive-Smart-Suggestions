package uk.localresearch.oneuimodule2;

import android.content.Context;

import java.util.Collections;
import java.util.List;
import java.util.Set;

/** Play-flavor zero-hook stub (standalone suggestion cards only; zero System UI broadcasts). */
final class SysUiBridge {
    private SysUiBridge() {}

    static boolean inlineEnabled(Context c) {
        return false;
    }

    static boolean proactiveEnabled(Context c) {
        return false;
    }

    static boolean proactivePopupEnabled(Context c) {
        return false;
    }

    static boolean bridgeEnabled(Context c) {
        return false;
    }

    static Set<String> proactiveAllowlist(Context c) {
        return Collections.emptySet();
    }

    static void resetConfirmation() {}

    static boolean push(Context c, String key, String state, List<String> replies, long waitMs) {
        return false;
    }

    static boolean pushProactive(Context c, String key, List<Suggestion> actions, long waitMs) {
        return false;
    }

    static boolean pushProactive(Context c, String key, String sourcePkg, String title,
                                 String preview, List<Suggestion> actions, long waitMs) {
        return false;
    }

    static void clearIfPushed(Context c, String key) {}

    static String statusText() {
        return "Standalone on-device suggestion cards active.";
    }
}
