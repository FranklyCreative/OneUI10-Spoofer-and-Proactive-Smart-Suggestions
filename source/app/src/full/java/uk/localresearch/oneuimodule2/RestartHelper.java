package uk.localresearch.oneuimodule2;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Computes which scoped apps or System UI need restarting after settings change,
 * and executes safe root force-stop / System UI restart commands when the user taps Yes.
 * Never performs a soft reboot.
 */
final class RestartHelper {
    private RestartHelper() {}

    static final class PrefsSnapshot {
        final boolean enabled;
        final int oneui;
        final int sep;
        final boolean features;
        final boolean getprop;
        final boolean aiVersionOn;
        final int aiVersion;
        final boolean sysuiHeadline;
        final boolean modelOn;
        final String model;
        final String marketName;
        final String device;
        final String product;
        final boolean anyScoped;
        final Map<String, Boolean> presets;
        final boolean objectEraser;
        final boolean aiAssistSuite;
        final boolean healthAssist;
        final boolean nowSuite;
        final boolean liveEffectGs;
        final boolean zoomEnhancer;
        final boolean smartView;
        final boolean galleryLiveWallpaper;
        final boolean edgePanel;
        final boolean callRecordingOtherApps;
        final boolean galleryShortsCountry;
        final boolean cameraOpenGate;
        final boolean proScan;
        final boolean gallerySmartLasso;
        final boolean gallerySearchSummary;
        final boolean browserDevMenu;
        final boolean galleryCreateMovie;
        final boolean weatherPde;
        final boolean galleryAiMenu;
        final boolean videoTab;

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets) {
            this(enabled, oneui, sep, features, getprop, aiVersionOn, aiVersion, sysuiHeadline,
                    modelOn, model, marketName, device, product, anyScoped, presets,
                    Config.D_OBJECT_ERASER, Config.D_AI_ASSIST_SUITE,
                    Config.D_HEALTH_ASSIST, Config.D_NOW_SUITE);
        }

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser) {
            this(enabled, oneui, sep, features, getprop, aiVersionOn, aiVersion, sysuiHeadline,
                    modelOn, model, marketName, device, product, anyScoped, presets,
                    objectEraser, Config.D_AI_ASSIST_SUITE,
                    Config.D_HEALTH_ASSIST, Config.D_NOW_SUITE);
        }

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser,
                      boolean aiAssistSuite) {
            this(enabled, oneui, sep, features, getprop, aiVersionOn, aiVersion, sysuiHeadline,
                    modelOn, model, marketName, device, product, anyScoped, presets,
                    objectEraser, aiAssistSuite, Config.D_HEALTH_ASSIST, Config.D_NOW_SUITE);
        }

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser,
                      boolean aiAssistSuite, boolean healthAssist, boolean nowSuite) {
            this(enabled, oneui, sep, features, getprop, aiVersionOn, aiVersion, sysuiHeadline,
                    modelOn, model, marketName, device, product, anyScoped, presets,
                    objectEraser, aiAssistSuite, healthAssist, nowSuite,
                    Config.D_LIVE_EFFECT_GS, Config.D_GALLERY_ZOOM_ENHANCER, Config.D_SMART_VIEW);
        }

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser,
                      boolean aiAssistSuite, boolean healthAssist, boolean nowSuite,
                      boolean liveEffectGs, boolean zoomEnhancer, boolean smartView) {
            this(enabled, oneui, sep, features, getprop, aiVersionOn, aiVersion, sysuiHeadline,
                    modelOn, model, marketName, device, product, anyScoped, presets,
                    objectEraser, aiAssistSuite, healthAssist, nowSuite, liveEffectGs, zoomEnhancer,
                    smartView,
                    presets != null && presets.containsKey(Config.K_GALLERY_LIVE_WALLPAPER)
                            ? Boolean.TRUE.equals(presets.get(Config.K_GALLERY_LIVE_WALLPAPER))
                            : Config.D_GALLERY_LIVE_WALLPAPER);
        }

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser,
                      boolean aiAssistSuite, boolean healthAssist, boolean nowSuite,
                      boolean liveEffectGs, boolean zoomEnhancer, boolean smartView,
                      boolean galleryLiveWallpaper) {
            this(enabled, oneui, sep, features, getprop, aiVersionOn, aiVersion, sysuiHeadline,
                    modelOn, model, marketName, device, product, anyScoped, presets,
                    objectEraser, aiAssistSuite, healthAssist, nowSuite, liveEffectGs, zoomEnhancer,
                    smartView, galleryLiveWallpaper, Config.D_EDGE_PANEL);
        }

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser,
                      boolean aiAssistSuite, boolean healthAssist, boolean nowSuite,
                      boolean liveEffectGs, boolean zoomEnhancer, boolean smartView,
                      boolean galleryLiveWallpaper, boolean edgePanel) {
            this(enabled, oneui, sep, features, getprop, aiVersionOn, aiVersion, sysuiHeadline,
                    modelOn, model, marketName, device, product, anyScoped, presets,
                    objectEraser, aiAssistSuite, healthAssist, nowSuite, liveEffectGs, zoomEnhancer,
                    smartView, galleryLiveWallpaper, edgePanel,
                    Config.D_CALL_RECORDING_OTHER_APPS, Config.D_GALLERY_SHORTS_COUNTRY);
        }

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser,
                      boolean aiAssistSuite, boolean healthAssist, boolean nowSuite,
                      boolean liveEffectGs, boolean zoomEnhancer, boolean smartView,
                      boolean galleryLiveWallpaper, boolean edgePanel,
                      boolean callRecordingOtherApps, boolean galleryShortsCountry) {
            this(enabled, oneui, sep, features, getprop, aiVersionOn, aiVersion, sysuiHeadline,
                    modelOn, model, marketName, device, product, anyScoped, presets,
                    objectEraser, aiAssistSuite, healthAssist, nowSuite, liveEffectGs, zoomEnhancer,
                    smartView, galleryLiveWallpaper, edgePanel, callRecordingOtherApps, galleryShortsCountry,
                    Config.D_CAMERA_OPEN_GATE, Config.D_PRO_SCAN,
                    Config.D_GALLERY_SMART_LASSO, Config.D_GALLERY_SEARCH_SUMMARY);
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
                      boolean gallerySmartLasso, boolean gallerySearchSummary) {
            this(enabled, oneui, sep, features, getprop, aiVersionOn, aiVersion, sysuiHeadline,
                    modelOn, model, marketName, device, product, anyScoped, presets,
                    objectEraser, aiAssistSuite, healthAssist, nowSuite, liveEffectGs, zoomEnhancer,
                    smartView, galleryLiveWallpaper, edgePanel, callRecordingOtherApps, galleryShortsCountry,
                    cameraOpenGate, proScan, gallerySmartLasso, gallerySearchSummary,
                    Config.D_BROWSER_DEV_MENU, Config.D_GALLERY_CREATE_MOVIE, Config.D_WEATHER_PDE);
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
                      boolean browserDevMenu, boolean galleryCreateMovie, boolean weatherPde, boolean galleryAiMenu, boolean videoTab) {
            this.enabled = enabled;
            this.oneui = oneui;
            this.sep = sep;
            this.features = features;
            this.getprop = getprop;
            this.aiVersionOn = aiVersionOn;
            this.aiVersion = aiVersion;
            this.sysuiHeadline = sysuiHeadline;
            this.modelOn = modelOn;
            this.model = model == null ? "" : model;
            this.marketName = marketName == null ? "" : marketName;
            this.device = device == null ? "" : device;
            this.product = product == null ? "" : product;
            this.anyScoped = anyScoped;
            this.presets = presets == null ? Collections.emptyMap() : new LinkedHashMap<>(presets);
            this.objectEraser = objectEraser;
            this.aiAssistSuite = aiAssistSuite;
            this.healthAssist = healthAssist;
            this.nowSuite = nowSuite;
            this.liveEffectGs = liveEffectGs;
            this.zoomEnhancer = zoomEnhancer;
            this.smartView = smartView;
            this.galleryLiveWallpaper = galleryLiveWallpaper;
            this.edgePanel = edgePanel;
            this.callRecordingOtherApps = callRecordingOtherApps;
            this.galleryShortsCountry = galleryShortsCountry;
            this.cameraOpenGate = cameraOpenGate;
            this.proScan = proScan;
            this.gallerySmartLasso = gallerySmartLasso;
            this.gallerySearchSummary = gallerySearchSummary;
            this.browserDevMenu = browserDevMenu;
            this.galleryCreateMovie = galleryCreateMovie;
            this.weatherPde = weatherPde;
            this.galleryAiMenu = galleryAiMenu;
            this.videoTab = videoTab;
        }
    }

    static final class RestartPlan {
        final List<String> packagesToForceStop;
        final boolean needsSystemUiRestart;

        RestartPlan(List<String> packagesToForceStop, boolean needsSystemUiRestart) {
            this.packagesToForceStop = Collections.unmodifiableList(new ArrayList<>(packagesToForceStop));
            this.needsSystemUiRestart = needsSystemUiRestart;
        }

        boolean hasActions() {
            return needsSystemUiRestart || !packagesToForceStop.isEmpty();
        }

        String describeForUser() {
            StringBuilder sb = new StringBuilder();
            sb.append("To apply your changes now:\n");
            if (!packagesToForceStop.isEmpty()) {
                sb.append("\n\u2022 Force-stop ").append(packagesToForceStop.size())
                        .append(packagesToForceStop.size() == 1 ? " app:\n  " : " apps:\n  ");
                int show = Math.min(packagesToForceStop.size(), 8);
                for (int i = 0; i < show; i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(packagesToForceStop.get(i));
                }
                if (packagesToForceStop.size() > show) {
                    sb.append(" (and ").append(packagesToForceStop.size() - show).append(" more)");
                }
            }
            if (needsSystemUiRestart) {
                sb.append("\n\u2022 Restart System UI (status bar flashes for ~2 seconds)");
            }
            return sb.toString();
        }
    }

    static final class ExecResult {
        final boolean accessGranted;
        final int stoppedCount;
        final boolean systemUiRestarted;
        final String message;
        final List<String> succeededPackages;
        final List<String> failedPackages;
        final boolean systemUiAttempted;
        final boolean systemUiSucceeded;

        ExecResult(boolean accessGranted, int stoppedCount, boolean systemUiRestarted, String message) {
            this(accessGranted, stoppedCount, systemUiRestarted, message,
                    Collections.emptyList(), Collections.emptyList(), systemUiRestarted, systemUiRestarted);
        }

        ExecResult(boolean accessGranted, int stoppedCount, boolean systemUiRestarted, String message,
                   List<String> succeededPackages, List<String> failedPackages,
                   boolean systemUiAttempted, boolean systemUiSucceeded) {
            this.accessGranted = accessGranted;
            this.stoppedCount = stoppedCount;
            this.systemUiRestarted = systemUiRestarted;
            this.message = message;
            this.succeededPackages = succeededPackages == null
                    ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(succeededPackages));
            this.failedPackages = failedPackages == null
                    ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(failedPackages));
            this.systemUiAttempted = systemUiAttempted;
            this.systemUiSucceeded = systemUiSucceeded;
        }

        boolean allSucceeded() {
            return accessGranted
                    && failedPackages.isEmpty()
                    && (!systemUiAttempted || systemUiSucceeded);
        }
    }

    /** Strict package allow check before passing to su/am force-stop. */
    static boolean isSafePackageToStop(String pkg) {
        if (pkg == null || !pkg.matches("[a-zA-Z0-9._]{3,128}")) return false;
        if (Config.PKG.equals(pkg) || RestartAccess.MANAGER.equals(pkg)
                || RootManager.BAKA.equals(pkg) || RootManager.KSU.equals(pkg) || RootManager.NEXT.equals(pkg)
                || "com.topjohnwu.magisk".equals(pkg)) return false;
        if ("android".equals(pkg) || "system".equals(pkg)
                || "com.android.systemui".equals(pkg)
                || "com.android.settings".equals(pkg)
                || "com.sec.android.app.launcher".equals(pkg)) {
            return false;
        }
        return !Config.isBlocked(pkg, pkg);
    }

    /** Computes minimal reset/restart actions needed between before and after snapshots (or all enabled if before == null). */
    static RestartPlan computePlan(PrefsSnapshot before, PrefsSnapshot after) {
        return computePlan(before,after,null);
    }

    private static void include(Set<String> targets,Map<String, Set<String>> reasons,String reason,String pkg) {
        targets.add(pkg);
        if (reasons!=null) reasons.computeIfAbsent(pkg,k -> new LinkedHashSet<>()).add(reason);
    }

    /** Same planner for the read-only explanation and the restart review. No extra target selection. */
    static RestartPlan computePlan(PrefsSnapshot before, PrefsSnapshot after, Map<String, Set<String>> reasons) {
        if (after == null) return new RestartPlan(Collections.emptyList(), false);

        boolean needsSystemUi;
        boolean spoofGlobalsChanged;
        if (before == null) {
            needsSystemUi = after.sysuiHeadline;
            spoofGlobalsChanged = true;
        } else {
            needsSystemUi = (before.sysuiHeadline != after.sysuiHeadline)
                    || (after.sysuiHeadline && (before.aiVersion != after.aiVersion || before.aiVersionOn != after.aiVersionOn));
            spoofGlobalsChanged = before.enabled != after.enabled
                    || before.oneui != after.oneui
                    || before.sep != after.sep
                    || before.features != after.features
                    || before.getprop != after.getprop
                    || before.aiVersionOn != after.aiVersionOn
                    || before.aiVersion != after.aiVersion
                    || before.modelOn != after.modelOn
                    || !Objects.equals(before.model, after.model)
                    || !Objects.equals(before.marketName, after.marketName)
                    || !Objects.equals(before.device, after.device)
                    || !Objects.equals(before.product, after.product)
                    || before.anyScoped != after.anyScoped;
        }

        Set<String> pkgs = new LinkedHashSet<>();
        for (Map.Entry<String, String[]> e : Config.PRESETS.entrySet()) {
            String id = e.getKey();
            boolean def = Boolean.TRUE.equals(Config.PRESET_DEFAULTS.get(id));
            boolean afterOn = after.presets.containsKey(id) ? Boolean.TRUE.equals(after.presets.get(id)) : def;
            boolean beforeOn = before != null && (before.presets.containsKey(id) ? Boolean.TRUE.equals(before.presets.get(id)) : def);

            boolean includePreset = (spoofGlobalsChanged && afterOn) || (before != null && beforeOn != afterOn);
            if (!includePreset) continue;
            for (String p : e.getValue()) {
                if (isSafePackageToStop(p)) include(pkgs, reasons, (spoofGlobalsChanged && afterOn ? "Global configuration · " : "App selection · ") + id.replace('_',' '), p);
            }
        }
        if (before != null) {
            for (Config.AppGate gate : Config.AppGate.values()) {
                if (Boolean.TRUE.equals(before.presets.get(gate.key)) != Boolean.TRUE.equals(after.presets.get(gate.key))
                        && isSafePackageToStop(gate.pkg)) include(pkgs, reasons, gate.key.replace('_',' '), gate.pkg);
            }
            for (Config.CallGate gate : Config.CallGate.values()) {
                if (Boolean.TRUE.equals(before.presets.get(gate.key)) == Boolean.TRUE.equals(after.presets.get(gate.key))) continue;
                for (String p : gate.packages) {
                    if (isSafePackageToStop(p)) include(pkgs, reasons, gate.key.replace('_',' '), p);
                }
            }
        }
        boolean eraserChanged = (before == null && after.objectEraser)
                || (before != null && before.objectEraser != after.objectEraser);
        boolean liveGsChanged = (before == null && after.liveEffectGs)
                || (before != null && before.liveEffectGs != after.liveEffectGs);
        boolean zoomChanged = (before == null && after.zoomEnhancer)
                || (before != null && before.zoomEnhancer != after.zoomEnhancer);
        boolean liveWpChanged = (before == null && after.galleryLiveWallpaper)
                || (before != null && before.galleryLiveWallpaper != after.galleryLiveWallpaper);
        if (eraserChanged || liveGsChanged) {
            if (isSafePackageToStop("com.sec.android.gallery3d")) include(pkgs, reasons, eraserChanged ? (liveGsChanged ? "Photo Assist and 3D Live effect" : "Photo Assist") : "3D Live effect", "com.sec.android.gallery3d");
            if (isSafePackageToStop("com.sec.android.mimage.photoretouching")) include(pkgs, reasons, eraserChanged ? (liveGsChanged ? "Photo Assist and 3D Live effect" : "Photo Assist") : "3D Live effect", "com.sec.android.mimage.photoretouching");
            if (isSafePackageToStop("com.samsung.android.photoremasterservice")) include(pkgs, reasons, eraserChanged ? (liveGsChanged ? "Photo Assist and 3D Live effect" : "Photo Assist") : "3D Live effect", "com.samsung.android.photoremasterservice");
            if (isSafePackageToStop("com.samsung.android.imageenhancer")) include(pkgs, reasons, eraserChanged ? (liveGsChanged ? "Photo Assist and 3D Live effect" : "Photo Assist") : "3D Live effect", "com.samsung.android.imageenhancer");
            if (isSafePackageToStop("com.samsung.android.app.sketchbook")) include(pkgs, reasons, eraserChanged ? (liveGsChanged ? "Photo Assist and 3D Live effect" : "Photo Assist") : "3D Live effect", "com.samsung.android.app.sketchbook");
            if (isSafePackageToStop("com.samsung.android.liveeffectservice")) include(pkgs, reasons, eraserChanged ? (liveGsChanged ? "Photo Assist and 3D Live effect" : "Photo Assist") : "3D Live effect", "com.samsung.android.liveeffectservice");
            if (isSafePackageToStop("com.samsung.android.visual.cloudcore")) include(pkgs, reasons, eraserChanged ? (liveGsChanged ? "Photo Assist and 3D Live effect" : "Photo Assist") : "3D Live effect", "com.samsung.android.visual.cloudcore");
            if (isSafePackageToStop("com.samsung.android.aicore")) include(pkgs, reasons, eraserChanged ? (liveGsChanged ? "Photo Assist and 3D Live effect" : "Photo Assist") : "3D Live effect", "com.samsung.android.aicore");
        }
        if (zoomChanged) {
            if (isSafePackageToStop("com.sec.android.gallery3d")) include(pkgs, reasons, "Zoom Enhancer", "com.sec.android.gallery3d");
            if (isSafePackageToStop("com.samsung.android.photoremasterservice")) include(pkgs, reasons, "Zoom Enhancer", "com.samsung.android.photoremasterservice");
        }
        if (liveWpChanged) {
            if (isSafePackageToStop("com.sec.android.gallery3d")) include(pkgs, reasons, "Live wallpapers", "com.sec.android.gallery3d");
            if (isSafePackageToStop("com.samsung.android.app.dressroom")) include(pkgs, reasons, "Live wallpapers", "com.samsung.android.app.dressroom");
            if (isSafePackageToStop("com.samsung.android.wallpaper.live")) include(pkgs, reasons, "Live wallpapers", "com.samsung.android.wallpaper.live");
        }
        boolean aiAssistChanged = (before == null && after.aiAssistSuite)
                || (before != null && before.aiAssistSuite != after.aiAssistSuite);
        if (aiAssistChanged) {
            if (isSafePackageToStop("com.samsung.android.honeyboard")) include(pkgs, reasons, "Writing, Transcript and Bixby AI", "com.samsung.android.honeyboard");
            if (isSafePackageToStop("com.sec.android.app.voicenote")) include(pkgs, reasons, "Writing, Transcript and Bixby AI", "com.sec.android.app.voicenote");
            if (isSafePackageToStop("com.samsung.android.intellivoiceservice")) include(pkgs, reasons, "Writing, Transcript and Bixby AI", "com.samsung.android.intellivoiceservice");
            if (isSafePackageToStop("com.samsung.android.scs")) include(pkgs, reasons, "Writing, Transcript and Bixby AI", "com.samsung.android.scs");
            if (isSafePackageToStop("com.samsung.android.bixby.agent")) include(pkgs, reasons, "Writing, Transcript and Bixby AI", "com.samsung.android.bixby.agent");
            if (isSafePackageToStop("com.samsung.android.bixby.wakeup")) include(pkgs, reasons, "Writing, Transcript and Bixby AI", "com.samsung.android.bixby.wakeup");
        }
        boolean healthChanged = (before == null && after.healthAssist)
                || (before != null && before.healthAssist != after.healthAssist);
        if (healthChanged) {
            if (isSafePackageToStop("com.sec.android.app.shealth")) include(pkgs, reasons, "Health Assist", "com.sec.android.app.shealth");
        }
        boolean nowSuiteChanged = (before == null && after.nowSuite)
                || (before != null && before.nowSuite != after.nowSuite);
        if (nowSuiteChanged) {
            if (isSafePackageToStop("com.samsung.android.smartsuggestions")) include(pkgs, reasons, "Now Suite", "com.samsung.android.smartsuggestions");
            if (isSafePackageToStop("com.samsung.android.pac")) include(pkgs, reasons, "Now Suite", "com.samsung.android.pac");
            if (isSafePackageToStop("com.samsung.android.app.memory")) include(pkgs, reasons, "Now Suite", "com.samsung.android.app.memory");
            if (isSafePackageToStop("com.samsung.android.app.dressroom")) include(pkgs, reasons, "Now Suite", "com.samsung.android.app.dressroom");
            if (isSafePackageToStop("com.samsung.android.wallpaper.live")) include(pkgs, reasons, "Now Suite", "com.samsung.android.wallpaper.live");
            if (isSafePackageToStop("com.samsung.android.rubin.app")) include(pkgs, reasons, "Now Suite", "com.samsung.android.rubin.app");
        }
        boolean smartViewChanged = (before == null && after.smartView)
                || (before != null && before.smartView != after.smartView);
        if (smartViewChanged) {
            if (isSafePackageToStop("com.samsung.android.smartmirroring")) include(pkgs, reasons, "Smart View", "com.samsung.android.smartmirroring");
        }
        boolean edgePanelChanged = (before == null && after.edgePanel)
                || (before != null && before.edgePanel != after.edgePanel);
        if (edgePanelChanged) {
            String[] edgePkgs = Config.PRESETS.get("edge_panel");
            if (edgePkgs != null) {
                for (String p : edgePkgs) {
                    if (isSafePackageToStop(p)) include(pkgs, reasons, "Edge panel", p);
                }
            }
        }
        boolean callRecordingChanged = (before == null && after.callRecordingOtherApps)
                || (before != null && before.callRecordingOtherApps != after.callRecordingOtherApps);
        if (callRecordingChanged) {
            for (String p : Config.CALL_RECORDING_TARGETS) {
                if (isSafePackageToStop(p)) include(pkgs, reasons, "Call recording", p);
            }
        }
        boolean shortsCountryChanged = (before == null && after.galleryShortsCountry)
                || (before != null && before.galleryShortsCountry != after.galleryShortsCountry);
        if (shortsCountryChanged) {
            if (isSafePackageToStop("com.sec.android.gallery3d")) include(pkgs, reasons, "Shorts region", "com.sec.android.gallery3d");
        }
        boolean openGateChanged = (before == null && after.cameraOpenGate)
                || (before != null && before.cameraOpenGate != after.cameraOpenGate);
        if (openGateChanged && isSafePackageToStop("com.sec.android.app.camera")) {
            include(pkgs, reasons, "Open Gate", "com.sec.android.app.camera");
        }
        boolean proScanChanged = (before == null && after.proScan)
                || (before != null && before.proScan != after.proScan);
        if (proScanChanged && isSafePackageToStop(Config.PKG_VEX_SCANNER)) {
            include(pkgs, reasons, "ProScan", Config.PKG_VEX_SCANNER);
        }
        boolean galleryExpChanged = (before == null && (after.gallerySmartLasso || after.gallerySearchSummary))
                || (before != null && (before.gallerySmartLasso != after.gallerySmartLasso
                        || before.gallerySearchSummary != after.gallerySearchSummary));
        if (galleryExpChanged && isSafePackageToStop("com.sec.android.gallery3d")) {
            include(pkgs, reasons, "Smart Lasso or search summary", "com.sec.android.gallery3d");
        }
        boolean browserDevChanged = (before == null && after.browserDevMenu)
                || (before != null && before.browserDevMenu != after.browserDevMenu);
        if (browserDevChanged) {
            if (isSafePackageToStop(Config.BROWSER)) include(pkgs, reasons, "Samsung Internet developer menu", Config.BROWSER);
            if (isSafePackageToStop(Config.BROWSER_BETA)) include(pkgs, reasons, "Samsung Internet developer menu", Config.BROWSER_BETA);
        }
        boolean videoTabChanged = before == null ? after.videoTab : before.videoTab != after.videoTab;
        if (videoTabChanged && isSafePackageToStop(GalleryMenuPolicy.EDITOR)) {
            include(pkgs, reasons, "Gen video tab", GalleryMenuPolicy.EDITOR);
        }
        boolean galleryMenuChanged = before == null ? after.galleryAiMenu
                : before.galleryAiMenu != after.galleryAiMenu;
        boolean createMovieChanged = (before == null && after.galleryCreateMovie)
                || (before != null && before.galleryCreateMovie != after.galleryCreateMovie);
        if ((createMovieChanged || galleryMenuChanged) && isSafePackageToStop("com.sec.android.gallery3d")) {
            include(pkgs, reasons, createMovieChanged ? (galleryMenuChanged ? "Create Movie and Shorts" : "Create Movie") : "Shorts button", "com.sec.android.gallery3d");
        }
        boolean weatherPdeChanged = (before == null && after.weatherPde)
                || (before != null && before.weatherPde != after.weatherPde);
        if (weatherPdeChanged && isSafePackageToStop("com.sec.android.daemonapp")) {
            include(pkgs, reasons, "Weather Personal Data Engine", "com.sec.android.daemonapp");
        }
        return new RestartPlan(new ArrayList<>(pkgs), needsSystemUi);
    }

    /**
     * Builds a safe force-stop plan for an explicit package collection.
     * Deduplicates entries, trims/filters blanks and unsafe packages, and excludes System UI by default.
     */
    static RestartPlan planForPackages(Collection<String> pkgs) {
        return planForPackages(pkgs, false);
    }

    /**
     * Builds a safe force-stop plan for an explicit package collection.
     * Deduplicates entries, trims/filters blanks and unsafe packages, and sets
     * needsSystemUiRestart only when includeSystemUi is explicitly true (never force-stopping System UI).
     */
    static RestartPlan planForPackages(Collection<String> pkgs, boolean includeSystemUi) {
        Set<String> safe = new LinkedHashSet<>();
        if (pkgs != null) {
            for (String raw : pkgs) {
                if (raw == null) continue;
                String p = raw.trim();
                if (p.isEmpty()) continue;
                if (isSafePackageToStop(p)) {
                    safe.add(p);
                }
            }
        }
        return new RestartPlan(new ArrayList<>(safe), includeSystemUi);
    }

    // The Shizuku action covers apps only, even when the Shizuku server runs as root.
    static ExecResult stopAppsOnly(RestartPlan plan, java.util.function.Predicate<String> stop) {
        List<String> done = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        for (String pkg : plan.packagesToForceStop) {
            if (isSafePackageToStop(pkg) && stop.test(pkg)) done.add(pkg);
            else failed.add(pkg);
        }
        String msg = "Shizuku stopped " + done.size() + " of " + plan.packagesToForceStop.size()
                + " apps. Reopen stopped apps to apply changes.";
        if (!failed.isEmpty()) msg += " Check Shizuku access and retry pending apps.";
        if (plan.needsSystemUiRestart) msg += " System UI is still pending and requires root.";
        return new ExecResult(true, done.size(), false, msg, done, failed, false, false);
    }

    /** Executes force-stops and optional System UI restart via su. Call only from a background thread after user confirms. */
    static ExecResult executeWithRoot(RestartPlan plan) {
        if (plan == null || !plan.hasActions()) {
            return new ExecResult(true, 0, false, "Nothing needed restarting.",
                    Collections.emptyList(), Collections.emptyList(), false, false);
        }
        String idOut = runSu("id -u");
        if (!verifiedRoot(idOut)) {
            return new ExecResult(false, 0, false,
                    rootFailure(idOut),
                    Collections.emptyList(), plan.packagesToForceStop, plan.needsSystemUiRestart, false);
        }

        List<String> succeeded = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        for (String pkg : plan.packagesToForceStop) {
            if (!isSafePackageToStop(pkg)) continue;
            if (runSuCode("am force-stop " + pkg) == 0) {
                succeeded.add(pkg);
            } else {
                failed.add(pkg);
            }
        }

        boolean sysuiDone = false;
        if (plan.needsSystemUiRestart) {
            // Restart System UI strictly last; never do a soft reboot.
            if (runSuCode("kill $(pidof com.android.systemui)") == 0) {
                sysuiDone = true;
            }
        }

        int totalApps = succeeded.size() + failed.size();
        boolean allOk = failed.isEmpty() && (!plan.needsSystemUiRestart || sysuiDone);
        String msg;
        if (allOk) {
            StringBuilder sb = new StringBuilder("All changes applied: restarted ");
            if (totalApps > 0) {
                sb.append(totalApps).append(totalApps == 1 ? " app" : " apps");
                if (plan.needsSystemUiRestart) sb.append(" and System UI.");
                else sb.append(".");
            } else if (plan.needsSystemUiRestart) {
                sb.append("System UI.");
            } else {
                sb.append("all targets.");
            }
            msg = sb.toString();
        } else {
            StringBuilder sb = new StringBuilder();
            if (totalApps > 0) {
                sb.append("Restarted ").append(succeeded.size()).append(" of ").append(totalApps)
                        .append(totalApps == 1 ? " app" : " apps").append(".");
                if (!failed.isEmpty()) {
                    sb.append(" ").append(failed.size())
                            .append(failed.size() == 1 ? " app remains" : " apps remain")
                            .append(" pending for retry.");
                }
            }
            if (plan.needsSystemUiRestart && !sysuiDone) {
                if (sb.length() > 0) sb.append(" ");
                sb.append("System UI restart failed and remains pending for retry.");
            }
            msg = sb.toString();
        }
        return new ExecResult(true, succeeded.size(), sysuiDone, msg,
                succeeded, failed, plan.needsSystemUiRestart, sysuiDone);
    }

    static final long SU_TIMEOUT_SECONDS = 15L;

    static boolean verifiedRoot(String out) {
        return out != null && out.trim().matches("(?s)(?:.*\\n)?0");
    }

    static String rootFailure(String result) {
        String reason = "timeout".equals(result) ? "Root check timed out."
                : "unavailable".equals(result) ? "Android could not start su."
                : "failed".equals(result) ? "The root command failed."
                : "Root session could not be verified.";
        return reason + " A saved grant can outlast a root session. Check your root manager or use Shizuku for apps. System UI requires root.";
    }

    static String readModuleStatus(boolean withRoot) {
        return runShell(withRoot ? "su" : "/system/bin/sh", ModuleProbe.COMMAND);
    }

    private static String runSu(String cmd) {
        return runShell("su", cmd);
    }

    private static String runShell(String shell, String cmd) {
        Process p = null;
        try {
            p = new ProcessBuilder(shell, "-c", cmd).redirectErrorStream(true).start();
            try { p.getOutputStream().close(); } catch (Throwable ignored) {}
            final Process proc = p;
            final StringBuilder sb = new StringBuilder();
            Thread reader = new Thread(() -> {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (sb.length() < 16_384) sb.append(line).append('\n');
                    }
                } catch (Throwable ignored) {}
            }, "su-reader");
            reader.setDaemon(true);
            reader.start();
            boolean finished = p.waitFor(SU_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finished) {
                p.destroyForcibly();
                try { reader.join(500L); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
                return "timeout";
            }
            try { reader.join(1000L); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
            return p.exitValue() == 0 ? sb.toString() : "failed";
        } catch (java.io.IOException unavailable) {
            return "unavailable";
        } catch (Throwable t) {
            return null;
        } finally {
            closeProcessQuietly(p);
        }
    }

    static boolean validStarter(String path) {
        return path != null && path.matches("/data/app/(?:~~[A-Za-z0-9_+=-]+/)?moe\\.shizuku\\.privileged\\.api-[A-Za-z0-9_+=-]+/lib/arm64/libshizuku\\.so");
    }

    static boolean startShizuku(android.content.Context context) {
        try {
            android.content.pm.PackageManager pm = context.getPackageManager();
            String pkg = "moe.shizuku.privileged.api";
            String fingerprint = "268b5590e868fb08bae7e0ac413564cd1ff88f5ccff74af9dbd0dc918e30db30";
            byte[] digest = new byte[32];
            for (int i=0; i<32; i++) digest[i] = (byte)Integer.parseInt(fingerprint.substring(2*i,2*i+2),16);
            android.content.pm.ApplicationInfo app = pm.getApplicationInfo(pkg,0);
            if (!app.enabled || !pm.hasSigningCertificate(pkg,digest,
                    android.content.pm.PackageManager.CERT_INPUT_SHA256)) return false;
            java.io.File file = new java.io.File(app.nativeLibraryDir,"libshizuku.so");
            String path = file.getAbsolutePath();
            if (!validStarter(path) || !path.equals(file.getCanonicalPath()) || !file.isFile()
                    || !path.equals(new java.io.File(app.sourceDir).getParent()+"/lib/arm64/libshizuku.so")) return false;
            return runSuCode("'" + path + "'") == 0;
        } catch (Exception unavailable) { return false; }
    }

    private static int runSuCode(String cmd) {
        Process p = null;
        try {
            p = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
            try { p.getOutputStream().close(); } catch (Throwable ignored) {}
            final Process proc = p;
            Thread reader = new Thread(() -> {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
                    while (br.readLine() != null) { /* drain */ }
                } catch (Throwable ignored) {}
            }, "su-drain");
            reader.setDaemon(true);
            reader.start();
            boolean finished = p.waitFor(SU_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finished) {
                p.destroyForcibly();
                try { reader.join(500L); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
                return -1;
            }
            try { reader.join(1000L); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
            return p.exitValue();
        } catch (Throwable t) {
            return -1;
        } finally {
            closeProcessQuietly(p);
        }
    }

    private static void closeProcessQuietly(Process p) {
        if (p == null) return;
        try { p.getInputStream().close(); } catch (Throwable ignored) {}
        try { p.getErrorStream().close(); } catch (Throwable ignored) {}
        try { p.getOutputStream().close(); } catch (Throwable ignored) {}
        try {
            if (p.isAlive()) p.destroyForcibly();
        } catch (Throwable ignored) {
            try { p.destroy(); } catch (Throwable ignored2) {}
        }
    }
}
