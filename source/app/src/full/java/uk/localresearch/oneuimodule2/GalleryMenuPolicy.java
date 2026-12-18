package uk.localresearch.oneuimodule2;

/** Keep each optional UI change limited to the Samsung builds we inspected. */
final class GalleryMenuPolicy {
    static final String PACKAGE = "com.sec.android.gallery3d";
    static final String EDITOR = "com.sec.android.mimage.photoretouching";
    static final String EDITOR_ACTIVITY = EDITOR + ".SPEActivity";
    static final int VIDEO_TAB = 4;
    private GalleryMenuPolicy() {}

    static boolean supported(String pkg, long build) {
        return PACKAGE.equals(pkg) && build == 1600000047L;
    }

    static boolean supportsEditor(String pkg, long build, String version) {
        return EDITOR.equals(pkg) && build == 401200100L && "4.0.12.0".equals(version);
    }

    static boolean showVideoTab(int index, String service) {
        return index == VIDEO_TAB && (service == null || !service.contains("collage_service"));
    }

    enum Shorts { UNCHANGED, ACTION, HINT }

    static Shorts shorts(boolean feature, boolean supported, int count) {
        if (!feature || !supported || count < 1) return Shorts.UNCHANGED;
        return count >= 5 && count <= 30 ? Shorts.ACTION : Shorts.HINT;
    }
}
