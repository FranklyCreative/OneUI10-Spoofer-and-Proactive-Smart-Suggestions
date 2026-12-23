package uk.localresearch.oneuimodule2;

/** Expert RAW 6.0.04.6 uses a fixed list ending at 90500 during Application startup. */
final class ExpertRawCompatibility {
    static final String PACKAGE = "com.samsung.android.app.galaxyraw";
    static final String ONE_UI = "ro.build.version.oneui";
    private ExpertRawCompatibility() {}

    static boolean applies(String pkg, long code, int sdk, String sep, boolean has95, boolean has10) {
        return PACKAGE.equals(pkg) && code == 600406323L && sdk == 37
                && "180500".equals(sep) && has95 && !has10;
    }

    static int reportedVersion(String property, int value) {
        return ONE_UI.equals(property) && value == 100000 ? 90500 : value;
    }
}
