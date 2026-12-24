package uk.localresearch.oneuimodule2;

/**
 * Pure-Java policy for the opt-in Bixby browser bridge.
 * Hooks stay inside {@code com.samsung.android.bixby.agent}. Consent stays honest
 * unless the user turns on the explicit consent spoof.
 */
final class BixbyBridgePolicy {
    private BixbyBridgePolicy() {}

    static final String TARGET = "com.samsung.android.bixby.agent";
    static final String TARGET_BIXBY_VERSION = "5.0.20.14";
    static final String PERM_SDEVICE = "com.samsung.android.permission.ACCESS_SDEVICE_CONTROL";
    static final String SBROWSER = "com.sec.android.app.sbrowser";
    static final String CONSENT_ALLOWED = "CONSENT_ALLOWED";
    static final int ONEUI_95000 = 95000;
    static final String MARKET_S27 = "Galaxy S27 Ultra";
    static final String ACTION_WEB_AUTO_TRIGGER = "WEB_AUTO_TRIGGER";
    static final String PLATFORM_JAR = "/system_ext/framework/com.samsung.extensions.sdevicecontrol.jar";

    static boolean isBixbyTarget(String pkg) {
        return TARGET.equals(pkg);
    }

    /** Never override a live platform extension. Fall back only when it is actually null. */
    static boolean shouldFallbackPlatform(Object platformExtension) {
        return platformExtension == null;
    }

    static boolean isStubClassName(String className) {
        if (className == null) return false;
        String n = className.toLowerCase(java.util.Locale.ROOT);
        return n.contains("stub") || n.endsWith(".stub");
    }

    static boolean shouldSpoofSdevicePermission(boolean bridgeOn, boolean permissionToggleOn, String permission) {
        return bridgeOn && permissionToggleOn && PERM_SDEVICE.equals(permission);
    }

    static boolean shouldForceSdeviceAvailable(boolean bridgeOn, boolean permissionToggleOn) {
        return bridgeOn && permissionToggleOn;
    }

    static boolean shouldSpoofOneUi95000(boolean bridgeOn, boolean oneUiToggleOn) {
        return bridgeOn && oneUiToggleOn;
    }

    static boolean shouldSpoofS27Market(boolean bridgeOn, boolean marketToggleOn) {
        return bridgeOn && marketToggleOn;
    }

    /**
     * Consent stays honest unless the user opted in. Never fabricate Samsung Internet
     * consent from the master bridge switch alone.
     */
    static boolean shouldSpoofSbrowserConsent(boolean bridgeOn, boolean consentToggleOn, String pkg) {
        return bridgeOn && consentToggleOn && SBROWSER.equals(pkg);
    }

    static boolean shouldRegisterTrigger(boolean bridgeOn, boolean triggerToggleOn) {
        return bridgeOn && triggerToggleOn;
    }

    static boolean isHardDeniedTarget(String pkg) {
        return ProactiveSuggestionExtractor.isHardDenied(pkg);
    }

    static boolean signatureArityMatches(int actual, int expected) {
        return actual == expected;
    }

    static String describeReadiness(boolean installed, String versionName, boolean bridgeOn,
                                    boolean platformPresent) {
        StringBuilder sb = new StringBuilder();
        if (!installed) {
            sb.append("Bixby is not installed. The browser bridge stays idle. ");
        } else {
            String ver = versionName == null || versionName.trim().isEmpty() ? "installed" : versionName.trim();
            sb.append("Bixby ").append(ver).append(" is installed. ");
            if (TARGET_BIXBY_VERSION.equals(ver)) {
                sb.append("Obfuscated hooks target Bixby 5.0.20.14 and skip cleanly if signatures differ. ");
            } else {
                sb.append("This build is not 5.0.20.14, so obfuscated hooks skip if class names differ. ");
            }
        }
        if (platformPresent) {
            sb.append("The platform sdevicecontrol library is present, so the stub fallback stays unused. ");
        } else {
            sb.append("If the platform extension is null, the bridge may install a guarded stub fallback. ");
        }
        sb.append(bridgeOn ? "The browser bridge switch is on. " : "The browser bridge switch is off. ");
        sb.append("Samsung Internet consent stays unchanged unless the separate consent spoof is on. ");
        sb.append("Tick com.samsung.android.bixby.agent in Vector after enabling a Bixby switch.");
        return sb.toString();
    }
}
