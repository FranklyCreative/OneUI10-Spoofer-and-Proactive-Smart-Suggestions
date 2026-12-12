package uk.localresearch.oneuimodule2;

import android.content.Context;

/** Play-flavor zero-root stub (no camera XML patching or root operations). */
final class TorchFixHelper {
    private TorchFixHelper() {}

    static final String ZIP_FILENAME = "";

    static final class TorchStatus {
        final boolean xmlExists;
        final boolean flagPresent;
        final boolean bindMounted;

        TorchStatus(boolean xmlExists, boolean flagPresent, boolean bindMounted) {
            this.xmlExists = xmlExists;
            this.flagPresent = flagPresent;
            this.bindMounted = bindMounted;
        }

        String shortLabel() {
            return "Standard ROM configuration";
        }
    }

    static TorchStatus probeReadOnly() {
        return new TorchStatus(false, false, false);
    }

    static byte[] buildZipFromAssets(Context ctx) {
        throw new UnsupportedOperationException("Unavailable in non-root Play flavor");
    }
}
