package uk.localresearch.oneuimodule2;

/** Only the selection bar implementation in this Gallery release was inspected. */
final class GalleryMenuPolicy {
    static final String PACKAGE = "com.sec.android.gallery3d";
    static final String VIDEO = "SUPPORT_GEN_VIDEO_LIST_MENU";
    private GalleryMenuPolicy() {}

    static boolean supported(String pkg, long build) {
        return PACKAGE.equals(pkg) && build == 1600000047L;
    }

    static boolean isVideoMenu(String flag) {
        return VIDEO.equals(flag);
    }

    enum Shorts { UNCHANGED, ACTION, HINT }

    static Shorts shorts(boolean feature, boolean supported, int count) {
        if (!feature || !supported || count < 1) return Shorts.UNCHANGED;
        return count >= 5 && count <= 30 ? Shorts.ACTION : Shorts.HINT;
    }
}
