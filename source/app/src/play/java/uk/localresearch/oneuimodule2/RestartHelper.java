package uk.localresearch.oneuimodule2;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Play-flavor zero-root stub (never invokes shell or force-stops external packages). */
final class RestartHelper {
    private RestartHelper() {}

    static final class PrefsSnapshot {
        final boolean enabled = false;
        final int oneui = 0;
        final int sep = 0;
        final boolean features = false;
        final boolean getprop = false;
        final boolean aiVersionOn = false;
        final int aiVersion = 0;
        final boolean sysuiHeadline = false;
        final boolean modelOn = false;
        final String model = "";
        final String marketName = "";
        final String device = "";
        final String product = "";
        final boolean anyScoped = false;
        final Map<String, Boolean> presets = Collections.emptyMap();
        final boolean objectEraser = false;
        final boolean aiAssistSuite = false;
        final boolean healthAssist = false;
        final boolean nowSuite = false;
        final boolean liveEffectGs = false;
        final boolean zoomEnhancer = false;
        final boolean smartView = false;
        final boolean galleryLiveWallpaper = false;
        final boolean edgePanel = false;
        final boolean callRecordingOtherApps = false;
        final boolean galleryShortsCountry = false;
        final boolean cameraOpenGate = false;
        final boolean proScan = false;
        final boolean gallerySmartLasso = false;
        final boolean gallerySearchSummary = false;
        final boolean browserDevMenu = false;
        final boolean galleryCreateMovie = false;
        final boolean weatherPde = false;
        final boolean galleryAiMenu = false;
        final boolean videoTab = false;

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser,
                      boolean aiAssistSuite, boolean healthAssist, boolean nowSuite) {}

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser,
                      boolean aiAssistSuite, boolean healthAssist, boolean nowSuite,
                      boolean liveEffectGs, boolean zoomEnhancer, boolean smartView) {}

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser,
                      boolean aiAssistSuite, boolean healthAssist, boolean nowSuite,
                      boolean liveEffectGs, boolean zoomEnhancer, boolean smartView,
                      boolean galleryLiveWallpaper) {}

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser,
                      boolean aiAssistSuite, boolean healthAssist, boolean nowSuite,
                      boolean liveEffectGs, boolean zoomEnhancer, boolean smartView,
                      boolean galleryLiveWallpaper, boolean edgePanel) {}

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser,
                      boolean aiAssistSuite, boolean healthAssist, boolean nowSuite,
                      boolean liveEffectGs, boolean zoomEnhancer, boolean smartView,
                      boolean galleryLiveWallpaper, boolean edgePanel,
                      boolean callRecordingOtherApps, boolean galleryShortsCountry) {}

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser,
                      boolean aiAssistSuite, boolean healthAssist, boolean nowSuite,
                      boolean liveEffectGs, boolean zoomEnhancer, boolean smartView,
                      boolean galleryLiveWallpaper, boolean edgePanel,
                      boolean callRecordingOtherApps, boolean galleryShortsCountry,
                      boolean cameraOpenGate, boolean proScan,
                      boolean gallerySmartLasso, boolean gallerySearchSummary) {}

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser,
                      boolean aiAssistSuite, boolean healthAssist, boolean nowSuite,
                      boolean liveEffectGs, boolean zoomEnhancer, boolean smartView,
                      boolean galleryLiveWallpaper, boolean edgePanel,
                      boolean callRecordingOtherApps, boolean galleryShortsCountry,
                      boolean cameraOpenGate, boolean proScan,
                      boolean gallerySmartLasso, boolean gallerySearchSummary,
                      boolean browserDevMenu, boolean galleryCreateMovie, boolean weatherPde) {
            this(enabled, oneui, sep, features, getprop, aiVersionOn,
                    aiVersion, sysuiHeadline, modelOn, model, marketName, device,
                    product, anyScoped, presets, objectEraser, aiAssistSuite, healthAssist,
                    nowSuite, liveEffectGs, zoomEnhancer, smartView, galleryLiveWallpaper, edgePanel,
                    callRecordingOtherApps, galleryShortsCountry, cameraOpenGate, proScan, gallerySmartLasso, gallerySearchSummary,
                    browserDevMenu, galleryCreateMovie, weatherPde, Config.D_GALLERY_AI_MENU, Config.D_VIDEO_TAB);
        }

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser,
                      boolean aiAssistSuite, boolean healthAssist, boolean nowSuite,
                      boolean liveEffectGs, boolean zoomEnhancer, boolean smartView,
                      boolean galleryLiveWallpaper, boolean edgePanel,
                      boolean callRecordingOtherApps, boolean galleryShortsCountry,
                      boolean cameraOpenGate, boolean proScan,
                      boolean gallerySmartLasso, boolean gallerySearchSummary,
                      boolean browserDevMenu, boolean galleryCreateMovie, boolean weatherPde, boolean galleryAiMenu, boolean videoTab) {}
    }

    static final class RestartPlan {
        final List<String> packagesToForceStop = Collections.emptyList();
        final boolean needsSystemUiRestart = false;

        RestartPlan() {}

        RestartPlan(List<String> pkgs, boolean needsSysUi) {}

        boolean hasActions() {
            return false;
        }

        String describeForUser() {
            return "";
        }
    }

    static final class ExecResult {
        final boolean accessGranted = false;
        final int stoppedCount = 0;
        final boolean systemUiRestarted = false;
        final String message = "Unavailable in standard non-root edition.";
        final List<String> succeededPackages = Collections.emptyList();
        final List<String> failedPackages = Collections.emptyList();
        final boolean systemUiAttempted = false;
        final boolean systemUiSucceeded = false;

        boolean allSucceeded() {
            return false;
        }
    }

    static boolean isSafePackageToStop(String pkg) {
        return false;
    }

    static RestartPlan computePlan(PrefsSnapshot before, PrefsSnapshot after) {
        return new RestartPlan();
    }

    static RestartPlan planForPackages(Collection<String> pkgs, boolean includeSystemUi) {
        return new RestartPlan();
    }

    static ExecResult executeWithRoot(RestartPlan plan) {
        return new ExecResult();
    }
}
