package uk.localresearch.oneuimodule2;

/** All dimensions except the window bounds are measured pixels. */
final class WindowPolicy {
    private WindowPolicy() {}

    static boolean compactHeader(int widthDp, int heightDp, float fontScale) {
        return widthDp >= 600 || widthDp > heightDp || heightDp < 520 || fontScale >= 1.4f;
    }

    static int clearance(int safeBottom, int floatingHeight, boolean keyboard) {
        // The host already resizes around the keyboard. Floating controls include system padding.
        return keyboard ? 0 : Math.max(safeBottom, floatingHeight);
    }

    static boolean showLabels(float widthDp, int count, float fontScale) {
        return widthDp >= count * 68f * Math.max(1f, fontScale);
    }
}
