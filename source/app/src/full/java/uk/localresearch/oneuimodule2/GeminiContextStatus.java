package uk.localresearch.oneuimodule2;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

/** Read-only discovery. An enabled service need not be the provider selected by Android. */
enum GeminiContextStatus {
    ENABLED("Enabled"), DISABLED("Disabled"), MISSING("Not detected"), UNKNOWN("Unknown");

    private static final String SERVICE =
            "android.service.personalcontext.understander.ContextUnderstanderService";
    final String label;

    GeminiContextStatus(String label) { this.label = label; }

    static boolean isStub(String version, boolean manifestFlag) {
        return manifestFlag || (version != null && version.contains(".stub"));
    }

    static GeminiContextStatus check(PackageManager pm) {
        Intent intent = new Intent(SERVICE).setPackage("com.google.android.googlequicksearchbox");
        try {
            if (hasDelegate(pm, intent, 0)) return ENABLED;
            return hasDelegate(pm, intent, PackageManager.MATCH_DISABLED_COMPONENTS) ? DISABLED : MISSING;
        } catch (RuntimeException unavailable) {
            return UNKNOWN;
        }
    }

    static boolean isDelegate(String name) {
        return name != null && name.endsWith(".AgentUnderstanderDelegationService");
    }

    private static boolean hasDelegate(PackageManager pm, Intent intent, int flags) {
        for (ResolveInfo info : pm.queryIntentServices(intent, flags)) {
            if (info.serviceInfo != null && isDelegate(info.serviceInfo.name)) return true;
        }
        return false;
    }
}
