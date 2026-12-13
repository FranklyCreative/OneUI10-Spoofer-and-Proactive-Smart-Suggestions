package uk.localresearch.oneuimodule2;

import android.content.Context;

import java.util.Collections;
import java.util.Map;

/** Play-flavor zero-root read-only stub (no system XML mounts or root operations). */
final class FloatingFeaturePatchHelper {
    private FloatingFeaturePatchHelper() {}

    static final String ZIP_FILENAME = "";
    static final Map<String, String> SAFE_AI_TAGS = Collections.emptyMap();

    static final class PatchStatus {
        final boolean xmlExists;
        final boolean aiPatched;
        final boolean sepBasicPresent;
        final boolean edgePanelPresent;
        final boolean bindMounted;
        final boolean bootModuleInstalled;

        PatchStatus(boolean xmlExists, boolean aiPatched, boolean sepBasicPresent,
                    boolean bindMounted, boolean bootModuleInstalled) {
            this(xmlExists, aiPatched, sepBasicPresent, false, bindMounted, bootModuleInstalled);
        }

        PatchStatus(boolean xmlExists, boolean aiPatched, boolean sepBasicPresent,
                    boolean edgePanelPresent, boolean bindMounted, boolean bootModuleInstalled) {
            this.xmlExists = xmlExists;
            this.aiPatched = aiPatched;
            this.sepBasicPresent = sepBasicPresent;
            this.edgePanelPresent = edgePanelPresent;
            this.bindMounted = bindMounted;
            this.bootModuleInstalled = bootModuleInstalled;
        }

        String shortLabel() {
            return "Standard device configuration";
        }
    }

    static PatchStatus probeReadOnly() {
        return new PatchStatus(false, false, false, false, false);
    }

    static byte[] buildZipFromAssets(Context ctx, boolean sepBasicBoost) {
        return buildZipFromAssets(ctx, sepBasicBoost, false);
    }

    static byte[] buildZipFromAssets(Context ctx, boolean sepBasicBoost, boolean edgePanelBoost) {
        throw new UnsupportedOperationException("Unavailable in non-root Play flavor");
    }
}
