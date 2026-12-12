package uk.localresearch.oneuimodule2;

import java.util.Collections;
import java.util.List;

/** Play-flavor zero-root log bridge (app-sandbox logcat only). */
final class RootLogBridge {
    private RootLogBridge() {}

    static boolean isRootLogSupported() {
        return false;
    }

    static String collectRootLogs() {
        return "";
    }

    static List<String> readRootRawLogs(String filter, int maxLines) {
        return Collections.emptyList();
    }
}
