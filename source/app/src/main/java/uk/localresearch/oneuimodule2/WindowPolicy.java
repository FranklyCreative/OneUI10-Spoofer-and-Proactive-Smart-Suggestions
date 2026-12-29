package uk.localresearch.oneuimodule2;

/** Window dimensions are dp. Clearance and measured control widths are pixels. */
final class WindowPolicy {
    private WindowPolicy() {}

    // Use the current window. Smallest width also describes the *other* orientation.
    static boolean useSideNavigation(int widthDp, int heightDp) {
        return widthDp >= 600 && (heightDp >= 600 || (widthDp >= 672 && widthDp > heightDp));
    }

    static int drawerWidthDp(int widthDp, float fontScale) {
        int min = fontScale >= 1.3f ? 256 : 228;
        return Math.min(300, Math.max(min, Math.round(widthDp * .29f)));
    }

    static boolean persistentDrawer(int widthDp, int heightDp, float fontScale) {
        // Keep more space for settings when text is enlarged. Landscape phones start on the rail.
        int details = fontScale >= 1.3f ? 480 : 420;
        return heightDp >= 520 && widthDp - drawerWidthDp(widthDp, fontScale) - 13 >= details;
    }

    static boolean allowFeedbackGlow(boolean applying, boolean settingUp) {
        return !applying && !settingUp;
    }

    static boolean inlineButtons(int available, int first, int second, int gap) {
        return available > gap && (available - gap) / 2 >= Math.max(first, second);
    }

    static boolean inlineControls(int available, int leading, int trailing, int gap) {
        return available > 0 && available >= leading + trailing + gap;
    }

    // Budget for Up, overflow, and the SESL title margins before pinning extra actions.
    static int toolbarActions(int paneWidth, int titleWidth, int slot, boolean detail) {
        if (!detail || slot <= 0 || paneWidth <= 0) return 2;
        int free = paneWidth - titleWidth - 2 * slot - slot / 2;
        return Math.max(0, Math.min(2, free / slot));
    }

    static boolean snowAction(int paneDp, float fontScale, boolean detail) {
        return !detail && paneDp >= 360 && fontScale <= 1.15f;
    }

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
