package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;

/** Exact compatibility boundary. Other builds keep Samsung's own camera decisions. */
final class BetaSupport {
    static final String CAMERA = "com.sec.android.app.camera";
    static final String CINEMA = Config.K_CINEMATIC_LOOK;
    static final String LOOK = "SUPPORT_PORTRAIT_VIDEO_CINEMA_LOOK";
    static final String AUTO_PORTRAIT = "SUPPORT_AUTO_PORTRAIT";
    static final String LABS = "com.eddie.galaxylabs";
    static final String PERSONAL = "android.settings.PERSONAL_CONTEXT_SETTINGS";

    private BetaSupport() {}

    static boolean matched(Context ctx) {
        try {
            PackageInfo camera = ctx.getPackageManager().getPackageInfo(BetaSupport.CAMERA, 0);
            return BetaSupport.supportedCamera(Build.MODEL, Build.VERSION.INCREMENTAL,
                    camera.getLongVersionCode(), camera.versionName);
        } catch (Exception unavailable) {
            return false;
        }
    }

    static boolean supportedCamera(String model, String firmware, long code, String version) {
        return "SM-S948B".equals(model) && "S948BXXU7ZZLF".equals(firmware)
                && code == 1750201000L && "17.5.02.1".equals(version);
    }

    static boolean allowCinema(boolean verified, boolean labsUsingCamera, String flag) {
        return verified && !labsUsingCamera && LOOK.equals(flag);
    }

    static boolean allowPhotoPortrait(boolean verified, int aiVersion, boolean systemPortrait, String flag) {
        return verified && aiVersion == 20271 && !systemPortrait && AUTO_PORTRAIT.equals(flag);
    }

    static boolean changedToHomeVideo(int before, int after, boolean ourService) {
        return ourService && before >= 0 && after > 0 && before != after;
    }

    static String assistantSummary(boolean available) {
        return available ? "Choose which apps can provide context to your assistant. Review permissions in Settings."
                : "The system page is unavailable. Check Proactive assistance in Galaxy Labs and your default assistant.";
    }
}
