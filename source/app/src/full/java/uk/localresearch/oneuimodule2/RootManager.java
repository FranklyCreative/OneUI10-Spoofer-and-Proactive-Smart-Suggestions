package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.pm.PackageManager;

/** Names are display hints only. A manager being installed never implies a root grant. */
final class RootManager {
    static final String BAKA = "com.resukisu.resukisu";
    static final String KSU = "me.weishu.kernelsu";
    static final String NEXT = "com.rifsxd.ksunext";
    private RootManager() {}

    static String displayName(String pkg, CharSequence label) {
        if (BAKA.equals(pkg)) return label != null && "BakaSU".equalsIgnoreCase(label.toString().trim()) ? "BakaSU" : "ReSukiSU";
        if (NEXT.equals(pkg)) return "KernelSU Next";
        if (KSU.equals(pkg) && label != null && "OneSU".equalsIgnoreCase(label.toString().trim())) {
            return "OneSU";
        }
        return "KernelSU";
    }

    static String installedName(Context context) {
        PackageManager pm = context.getPackageManager();
        for (String pkg : new String[]{BAKA, KSU, NEXT}) {
            try {
                return displayName(pkg, pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
            } catch (PackageManager.NameNotFoundException | RuntimeException ignored) {
                // Another KernelSU variant may be installed.
            }
        }
        return "KernelSU";
    }
}
