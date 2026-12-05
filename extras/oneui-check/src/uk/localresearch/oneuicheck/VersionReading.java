package uk.localresearch.oneuicheck;

final class VersionReading {
    private VersionReading() {}

    static int[] appValues(int[] values) {
        return values == null ? new int[0] : values.clone();
    }

    static String formatOneUi(int raw) {
        if (raw <= 0) return "unavailable";
        int major = raw / 10000;
        int minor = (raw % 10000) / 100;
        return major + "." + (minor % 10 == 0 ? String.valueOf(minor / 10) : String.valueOf(minor));
    }
}
