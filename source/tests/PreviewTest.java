package uk.localresearch.oneuimodule2;

/** Run against the Full preview classes, including their generated BuildConfig. */
public final class PreviewTest {
    public static void main(String[] args) {
        String official = "uk.localresearch.oneuimodule2";
        String preview = official + ".preview";
        if (!Config.PKG.equals(preview) || !Config.MODULE_NAMESPACE.equals(official)
                || !Config.IS_PREVIEW || Config.D_ENABLED || Config.D_ANY_SCOPED
                || !Config.isBlocked(official, official)
                || RestartHelper.isSafePackageToStop(official)
                || RestartHelper.isSafePackageToStop(preview)
                || !Config.isSelfTestProcess(preview, preview + ":spoofcheck")
                || Config.isSelfTestProcess(official, official + ":spoofcheck")
                || !SysUiBridge.PERM.equals(preview + ".permission.SYSUI_BRIDGE")
                || !SysUiBridge.ACTION.equals(preview + ".SYSUI_REPLIES")) {
            throw new AssertionError("Preview must remain isolated from the public installation");
        }
        System.out.println("PASS Preview identity, bridge, safe restart rules and disabled hooks");
    }
}
