package uk.localresearch.oneuimodule2;

import android.app.Application;
import android.content.Context;
import android.database.Cursor;
import android.os.Build;
import android.provider.CalendarContract;
import android.util.Log;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * v2 hooks. Everything is per-process: nothing here changes the real system,
 * build.prop or any other app. Every hook is wrapped so a failure is logged and
 * skipped instead of crashing the host app.
 */
public final class SpoofHooks implements IXposedHookLoadPackage {

    private static final String ONEUI_FEATURE = "com.samsung.android.oneui.version";
    private static final int VERBOSE_HITS_PER_KEY = 5;
    static final String TELEMETRY_PREFIX = "[FeaturesUnlocker] ";
    private static final ConcurrentHashMap<String, Boolean> SUMMARY_LOGGED = new ConcurrentHashMap<>();

    private volatile String pkg = "?";
    private volatile boolean verbose;
    private final Map<String, String> overrides = new ConcurrentHashMap<>();
    private final Map<String, AtomicInteger> hits = new ConcurrentHashMap<>();

    private void log(String msg) {
        String line = "[" + Config.TAG + "] " + pkg + ": " + msg;
        try { XposedBridge.log(line); } catch (Throwable ignored) {}
        try { Log.i(Config.TAG, pkg + ": " + msg); } catch (Throwable ignored) {}
    }

    private void logVerbose(String msg) {
        String line = TELEMETRY_PREFIX + pkg + ": " + msg;
        try { XposedBridge.log("[" + Config.TAG + "] " + line); } catch (Throwable ignored) {}
        try { Log.i(Config.TAG, line); } catch (Throwable ignored) {}
    }

    private void logError(String msg) {
        String line = TELEMETRY_PREFIX + pkg + ": ERROR " + msg;
        try { XposedBridge.log("[" + Config.TAG + "] " + line); } catch (Throwable ignored) {}
        try { Log.e(Config.TAG, line); } catch (Throwable ignored) {}
    }

    private void hit(String what, Object from, Object to) {
        if (!verbose) return;
        int c = hits.computeIfAbsent(what, k -> new AtomicInteger()).incrementAndGet();
        if (c <= VERBOSE_HITS_PER_KEY) {
            logVerbose("hit " + what + ": " + from + " -> " + to + (c == VERBOSE_HITS_PER_KEY ? " [cap]" : ""));
        }
    }

    /** Pure-Java list of active AI-safe suite identifiers for a hooked target package. */
    static List<String> activeAiSuites(String targetPkg, boolean aiVersionOn, boolean photoAssistOn,
                                       boolean aiAssistOn, boolean healthAssistOn, boolean nowSuiteOn) {
        return activeAiSuites(targetPkg, aiVersionOn, photoAssistOn, aiAssistOn,
                healthAssistOn, nowSuiteOn, false);
    }

    /** Pure-Java list of active AI-safe suite identifiers including Smart View. */
    static List<String> activeAiSuites(String targetPkg, boolean aiVersionOn, boolean photoAssistOn,
                                       boolean aiAssistOn, boolean healthAssistOn, boolean nowSuiteOn,
                                       boolean smartViewOn) {
        return activeAiSuites(targetPkg, aiVersionOn, photoAssistOn, aiAssistOn,
                healthAssistOn, nowSuiteOn, smartViewOn, false);
    }

    /** Pure-Java list of active AI-safe suite identifiers including Smart View and Gallery Live Wallpapers. */
    static List<String> activeAiSuites(String targetPkg, boolean aiVersionOn, boolean photoAssistOn,
                                       boolean aiAssistOn, boolean healthAssistOn, boolean nowSuiteOn,
                                       boolean smartViewOn, boolean galleryLiveWallpaperOn) {
        return activeAiSuites(targetPkg, aiVersionOn, photoAssistOn, aiAssistOn,
                healthAssistOn, nowSuiteOn, smartViewOn, galleryLiveWallpaperOn, false);
    }

    /** Complete pure-Java list of active AI-safe suite identifiers including Edge Panel. */
    static List<String> activeAiSuites(String targetPkg, boolean aiVersionOn, boolean photoAssistOn,
                                       boolean aiAssistOn, boolean healthAssistOn, boolean nowSuiteOn,
                                       boolean smartViewOn, boolean galleryLiveWallpaperOn,
                                       boolean edgePanelOn) {
        List<String> suites = new ArrayList<>();
        if (aiVersionOn) suites.add("ai_core");
        if (aiVersionOn && Config.isBixbyOrCaptureTarget(targetPkg)) suites.add("ai_select");
        if (aiAssistOn && Config.isAiAssistTarget(targetPkg)) suites.add("writing_transcript");
        if (photoAssistOn && Config.isObjectEraserTarget(targetPkg)) suites.add("photo_assist");
        if (galleryLiveWallpaperOn && Config.isGalleryLiveWallpaperTarget(targetPkg)) suites.add("gallery_live_wallpaper");
        if (healthAssistOn && Config.isHealthAssistTarget(targetPkg)) suites.add("health_assist");
        if (nowSuiteOn && Config.isNowSuiteTarget(targetPkg)) suites.add("now_suite");
        if (smartViewOn && Config.isSmartViewTarget(targetPkg)) suites.add("smart_view");
        if (edgePanelOn && Config.isEdgePanelTarget(targetPkg)) suites.add("edge_panel");
        if (aiVersionOn && Config.isMoreAiTarget(targetPkg)) suites.add("more_ai");
        return suites;
    }

    /** Formats a single structured verbose summary line for the Live Log Viewer. */
    static String formatActiveSuitesSummary(String targetPkg, String processName, boolean skipVersionSpoof,
                                            boolean aiVersionOn, int aiVersion, boolean photoAssistOn,
                                            boolean aiAssistOn, boolean healthAssistOn, boolean nowSuiteOn) {
        return formatActiveSuitesSummary(targetPkg, processName, skipVersionSpoof,
                aiVersionOn, aiVersion, photoAssistOn, aiAssistOn, healthAssistOn, nowSuiteOn, false, false);
    }

    /** Formats a single structured verbose summary line for the Live Log Viewer including Smart View. */
    static String formatActiveSuitesSummary(String targetPkg, String processName, boolean skipVersionSpoof,
                                            boolean aiVersionOn, int aiVersion, boolean photoAssistOn,
                                            boolean aiAssistOn, boolean healthAssistOn, boolean nowSuiteOn,
                                            boolean smartViewOn) {
        return formatActiveSuitesSummary(targetPkg, processName, skipVersionSpoof,
                aiVersionOn, aiVersion, photoAssistOn, aiAssistOn, healthAssistOn, nowSuiteOn, smartViewOn, false);
    }

    /** Formats a single structured verbose summary line for the Live Log Viewer including Smart View and Gallery Live Wallpapers. */
    static String formatActiveSuitesSummary(String targetPkg, String processName, boolean skipVersionSpoof,
                                            boolean aiVersionOn, int aiVersion, boolean photoAssistOn,
                                            boolean aiAssistOn, boolean healthAssistOn, boolean nowSuiteOn,
                                            boolean smartViewOn, boolean galleryLiveWallpaperOn) {
        return formatActiveSuitesSummary(targetPkg, processName, skipVersionSpoof,
                aiVersionOn, aiVersion, photoAssistOn, aiAssistOn, healthAssistOn, nowSuiteOn,
                smartViewOn, galleryLiveWallpaperOn, false);
    }

    /** Formats a single structured verbose summary line for the Live Log Viewer including Edge Panel. */
    static String formatActiveSuitesSummary(String targetPkg, String processName, boolean skipVersionSpoof,
                                            boolean aiVersionOn, int aiVersion, boolean photoAssistOn,
                                            boolean aiAssistOn, boolean healthAssistOn, boolean nowSuiteOn,
                                            boolean smartViewOn, boolean galleryLiveWallpaperOn,
                                            boolean edgePanelOn) {
        List<String> suites = activeAiSuites(targetPkg, aiVersionOn, photoAssistOn,
                aiAssistOn, healthAssistOn, nowSuiteOn, smartViewOn, galleryLiveWallpaperOn, edgePanelOn);
        String safePkg = (targetPkg == null || targetPkg.isEmpty()) ? "?" : targetPkg;
        String safeProc = (processName == null || processName.isEmpty()) ? safePkg : processName;
        String suitesStr = suites.isEmpty() ? "none" : String.join(", ", suites);
        return TELEMETRY_PREFIX + "summary pkg=" + safePkg
                + " proc=" + safeProc
                + " mode=" + (skipVersionSpoof ? "ai-safe" : "full")
                + " ai=" + (aiVersionOn ? String.valueOf(aiVersion) : "off")
                + " suites=[" + suitesStr + "]";
    }

    /**
     * Hardened pure-Java argument validator for 1-arg and 2-arg SemFloatingFeature / FloatingFeature
     * calls (getBoolean, getString, getInt). Rejects null/empty keys without disturbing defaults.
     */
    static Object resolveFloatingFeatureArgs(String methodName, Object[] args, int aiVersion,
                                             boolean aiVersionOn, boolean objectEraserOn,
                                             boolean aiAssistOn, boolean healthAssistOn,
                                             boolean nowSuiteOn, String targetPkg) {
        return resolveFloatingFeatureArgs(methodName, args, aiVersion, aiVersionOn, objectEraserOn,
                aiAssistOn, healthAssistOn, nowSuiteOn, targetPkg, null, false, false, false, false);
    }

    /** Hardened pure-Java argument validator supporting real-value CSV merging and v4.3.0 opt-in unlocks. */
    static Object resolveFloatingFeatureArgs(String methodName, Object[] args, int aiVersion,
                                             boolean aiVersionOn, boolean objectEraserOn,
                                             boolean aiAssistOn, boolean healthAssistOn,
                                             boolean nowSuiteOn, String targetPkg,
                                             Object realResult, boolean liveEffectGsOn,
                                             boolean zoomEnhancerOn, boolean smartViewOn) {
        return resolveFloatingFeatureArgs(methodName, args, aiVersion, aiVersionOn, objectEraserOn,
                aiAssistOn, healthAssistOn, nowSuiteOn, targetPkg, realResult, liveEffectGsOn,
                zoomEnhancerOn, smartViewOn, false);
    }

    /** Complete pure-Java argument validator including Gallery Live Wallpapers. */
    static Object resolveFloatingFeatureArgs(String methodName, Object[] args, int aiVersion,
                                             boolean aiVersionOn, boolean objectEraserOn,
                                             boolean aiAssistOn, boolean healthAssistOn,
                                             boolean nowSuiteOn, String targetPkg,
                                             Object realResult, boolean liveEffectGsOn,
                                             boolean zoomEnhancerOn, boolean smartViewOn,
                                             boolean galleryLiveWallpaperOn) {
        return resolveFloatingFeatureArgs(methodName, args, aiVersion, aiVersionOn, objectEraserOn,
                aiAssistOn, healthAssistOn, nowSuiteOn, targetPkg, realResult, liveEffectGsOn,
                zoomEnhancerOn, smartViewOn, galleryLiveWallpaperOn, false);
    }

    /** Complete pure-Java argument validator including Edge Panel support. */
    static Object resolveFloatingFeatureArgs(String methodName, Object[] args, int aiVersion,
                                             boolean aiVersionOn, boolean objectEraserOn,
                                             boolean aiAssistOn, boolean healthAssistOn,
                                             boolean nowSuiteOn, String targetPkg,
                                             Object realResult, boolean liveEffectGsOn,
                                             boolean zoomEnhancerOn, boolean smartViewOn,
                                             boolean galleryLiveWallpaperOn, boolean edgePanelOn) {
        return resolveFloatingFeatureArgs(methodName, args, aiVersion, aiVersionOn, objectEraserOn,
                aiAssistOn, healthAssistOn, nowSuiteOn, targetPkg, realResult, liveEffectGsOn,
                zoomEnhancerOn, smartViewOn, galleryLiveWallpaperOn, edgePanelOn, false);
    }

    /** Complete pure-Java argument validator including Edge Panel and Gallery Create Movie. */
    static Object resolveFloatingFeatureArgs(String methodName, Object[] args, int aiVersion,
                                             boolean aiVersionOn, boolean objectEraserOn,
                                             boolean aiAssistOn, boolean healthAssistOn,
                                             boolean nowSuiteOn, String targetPkg,
                                             Object realResult, boolean liveEffectGsOn,
                                             boolean zoomEnhancerOn, boolean smartViewOn,
                                             boolean galleryLiveWallpaperOn, boolean edgePanelOn,
                                             boolean galleryCreateMovieOn) {
        if (methodName == null || methodName.isEmpty()) return null;
        if (args == null || args.length < 1 || args.length > 2) return null;
        if (!(args[0] instanceof String)) return null;
        String key = (String) args[0];
        if (key.isEmpty()) return null;
        return Config.resolveFloatingFeature(methodName, key, aiVersion, aiVersionOn,
                objectEraserOn, aiAssistOn, healthAssistOn, nowSuiteOn, targetPkg,
                realResult, liveEffectGsOn, zoomEnhancerOn, smartViewOn, galleryLiveWallpaperOn,
                edgePanelOn, galleryCreateMovieOn);
    }

    private void installAppGate(ClassLoader cl, Config.AppGate gate) {
        try {
            if (gate == Config.AppGate.SCHEDULE
                    && GalaxyLabsOverlapHelper.shouldYieldInHook(
                            GalaxyLabsOverlapHelper.KEY_VOICE_SCHEDULE, pkg)) {
                log(gate.key + " yielded to Galaxy Labs (voicerecorder.schedule)");
                return;
            }
            Class<?> owner = XposedHelpers.findClass(gate.owner, cl);
            java.lang.reflect.Method method = owner.getDeclaredMethod(gate.method);
            if (method.getReturnType() != boolean.class) return;
            // Keep the real firmware requirement. Never change regional or device identity checks.
            if (gate == Config.AppGate.SCHEDULE
                    && !Boolean.TRUE.equals(XposedHelpers.callStaticMethod(owner, "isOneUI_9_5_up"))) {
                log("Scheduled recording needs One UI 9.5 or later");
                return;
            }
            XposedBridge.hookMethod(method, new XC_MethodHook() {
                private final java.util.concurrent.atomic.AtomicBoolean seen = new java.util.concurrent.atomic.AtomicBoolean();
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    if (param.hasThrowable()) return;
                    boolean previous = Boolean.TRUE.equals(param.getResult());
                    if (gate == Config.AppGate.SCHEDULE && previous) {
                        if (seen.compareAndSet(false, true)) {
                            log(gate.key + " already true; yielding cleanly without overwriting");
                        }
                        return;
                    }
                    param.setResult(Boolean.TRUE);
                    if (seen.compareAndSet(false, true)) log(gate.key + " observed=" + previous + " effective=true");
                }
            });
            log(gate.key + " installed");
        } catch (Throwable t) {
            log(gate.key + " skipped (" + t.getClass().getSimpleName() + ")");
        }
    }

    private void observeCapability(ClassLoader cl, String owner, String method, String label) {
        try {
            java.lang.reflect.Method check = XposedHelpers.findClass(owner, cl).getDeclaredMethod(method);
            if (check.getReturnType() != boolean.class) return;
            XposedBridge.hookMethod(check, new XC_MethodHook() {
                private final java.util.concurrent.atomic.AtomicBoolean seen = new java.util.concurrent.atomic.AtomicBoolean();
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    if (!param.hasThrowable() && seen.compareAndSet(false, true))
                        log(label + " observed=" + Boolean.TRUE.equals(param.getResult()));
                }
            });
        } catch (Throwable t) {
            log(label + " check unavailable");
        }
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        try {
            pkg = lp.packageName;
            boolean isSelfTest = Config.isSelfTestProcess(lp.packageName, lp.processName);
            if (Config.PKG.equals(lp.packageName) && !isSelfTest) {
                // Main settings process: only hook isModuleActive() so Settings always displays real firmware values.
                try {
                    XposedHelpers.findAndHookMethod(Config.MODULE_NAMESPACE + ".SettingsActivity", lp.classLoader,
                            "isModuleActive", XC_MethodReplacement.returnConstant(true));
                } catch (Throwable ignored) {}
                return;
            }
            if (isSelfTest) {
                try {
                    XposedHelpers.findAndHookMethod(Config.MODULE_NAMESPACE + ".SpoofTestActivity", lp.classLoader,
                            "isSelfHooked", XC_MethodReplacement.returnConstant(true));
                } catch (Throwable ignored) {}
            }
            if (Config.isBlocked(lp.packageName, lp.processName)) {
                if ("com.android.systemui".equals(lp.packageName)) {
                    log("version spoof skipped (System UI only runs reply pills and optional Samsung Headline).");
                } else {
                    log("BLOCKED for safety (process " + lp.processName + "), nothing hooked. Remove it from the Vector scope.");
                }
                return;
            }

            XSharedPreferences p = new XSharedPreferences(Config.PKG, Config.PREFS);
            try { p.reload(); } catch (Throwable ignored) {}
            Map<String, ?> all = null;
            try { all = p.getAll(); } catch (Throwable ignored) {}
            boolean saved = all != null && !all.isEmpty();

            boolean enabled = p.getBoolean(Config.K_ENABLED, Config.D_ENABLED);
            int oneui = p.getInt(Config.K_ONEUI, Config.D_ONEUI);
            int sep = p.getInt(Config.K_SEP, Config.D_SEP);
            boolean features = p.getBoolean(Config.K_FEATURES, Config.D_FEATURES);
            boolean getprop = p.getBoolean(Config.K_GETPROP, Config.D_GETPROP);
            boolean aiVersionOn = p.getBoolean(Config.K_AI_VERSION_ON, Config.D_AI_VERSION_ON);
            int aiVersion = p.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION);
            boolean objectEraserOn = p.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER);
            boolean liveEffectGsOn = p.getBoolean(Config.K_LIVE_EFFECT_GS, Config.D_LIVE_EFFECT_GS);
            boolean zoomEnhancerOn = p.getBoolean(Config.K_GALLERY_ZOOM_ENHANCER, Config.D_GALLERY_ZOOM_ENHANCER);
            boolean galleryLiveWallpaperOn = p.getBoolean(Config.K_GALLERY_LIVE_WALLPAPER, Config.D_GALLERY_LIVE_WALLPAPER);
            boolean aiAssistOn = p.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE);
            boolean healthAssistOn = p.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST);
            boolean nowSuiteOn = p.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE);
            boolean smartViewOn = p.getBoolean(Config.K_SMART_VIEW, Config.D_SMART_VIEW);
            boolean edgePanelOn = p.getBoolean(Config.K_EDGE_PANEL, Config.D_EDGE_PANEL);
            boolean callRecordingOn = p.getBoolean(Config.K_CALL_RECORDING_OTHER_APPS, Config.D_CALL_RECORDING_OTHER_APPS);
            boolean shortsCountryOn = p.getBoolean(Config.K_GALLERY_SHORTS_COUNTRY, Config.D_GALLERY_SHORTS_COUNTRY);
            boolean cameraOpenGateOn = p.getBoolean(Config.K_CAMERA_OPEN_GATE, Config.D_CAMERA_OPEN_GATE);
            boolean proScanOn = p.getBoolean(Config.K_PRO_SCAN, Config.D_PRO_SCAN);
            boolean smartLassoOn = p.getBoolean(Config.K_GALLERY_SMART_LASSO, Config.D_GALLERY_SMART_LASSO);
            boolean searchSummaryOn = p.getBoolean(Config.K_GALLERY_SEARCH_SUMMARY, Config.D_GALLERY_SEARCH_SUMMARY);
            boolean browserDevMenuOn = p.getBoolean(Config.K_BROWSER_DEV_MENU, Config.D_BROWSER_DEV_MENU);
            boolean galleryCreateMovieOn = p.getBoolean(Config.K_GALLERY_CREATE_MOVIE, Config.D_GALLERY_CREATE_MOVIE);
            boolean galleryMenuOn = p.getBoolean(Config.K_GALLERY_AI_MENU, Config.D_GALLERY_AI_MENU);
            boolean videoTabOn = p.getBoolean(Config.K_VIDEO_TAB, Config.D_VIDEO_TAB)
                    && GalleryMenuPolicy.EDITOR.equals(lp.packageName)
                    && lp.packageName.equals(lp.processName);
            boolean weatherPdeOn = p.getBoolean(Config.K_WEATHER_PDE, Config.D_WEATHER_PDE);
            boolean proactiveOn = p.getBoolean(Config.K_PROACTIVE_ASSISTANCE, Config.D_PROACTIVE_ASSISTANCE);
            boolean bixbyWebOn = p.getBoolean(Config.K_BIXBY_WEB_AUTOMATION, Config.D_BIXBY_WEB_AUTOMATION);
            boolean bixbyBridgeOn = p.getBoolean(Config.K_BIXBY_BROWSER_BRIDGE, Config.D_BIXBY_BROWSER_BRIDGE);
            boolean bixbyPermOn = p.getBoolean(Config.K_BIXBY_SDEVICE_PERMISSION, Config.D_BIXBY_SDEVICE_PERMISSION);
            boolean bixbyOneUiOn = p.getBoolean(Config.K_BIXBY_ONEUI_95000, Config.D_BIXBY_ONEUI_95000);
            boolean bixbyMarketOn = p.getBoolean(Config.K_BIXBY_S27_MARKET, Config.D_BIXBY_S27_MARKET);
            boolean bixbyConsentOn = p.getBoolean(Config.K_BIXBY_SBROWSER_CONSENT, Config.D_BIXBY_SBROWSER_CONSENT);
            boolean bixbyTriggerOn = p.getBoolean(Config.K_BIXBY_WEB_AUTO_TRIGGER, Config.D_BIXBY_WEB_AUTO_TRIGGER);
            boolean pacGeminiOn = p.getBoolean(Config.K_PAC_GEMINI_PROVIDER, Config.D_PAC_GEMINI_PROVIDER);
            if (!Config.validAiVersion(aiVersion)) {
                log("ignoring invalid AI version '" + aiVersion + "', using default " + Config.D_AI_VERSION);
                aiVersion = Config.D_AI_VERSION;
            }
            boolean modelOn = p.getBoolean(Config.K_MODEL_ON, Config.D_MODEL_ON);
            String model = p.getString(Config.K_MODEL, Config.D_MODEL);
            String device = p.getString(Config.K_DEVICE, Config.D_DEVICE);
            if (device != null && device.trim().length() > 0 && !Config.validDevice(device.trim())) {
                log("ignoring invalid device codename '" + device + "' (use lowercase letters, numbers, _ or leave blank)");
                device = "";
            }
            String marketName = p.getString(Config.K_MARKETNAME, Config.D_MARKETNAME);
            String product = p.getString(Config.K_PRODUCT, Config.D_PRODUCT);
            if (product != null && product.trim().length() > 0 && !Config.validDevice(product.trim())) {
                log("ignoring invalid product name '" + product + "' (use lowercase letters, numbers, _ or leave blank)");
                product = "";
            }
            boolean anyScoped = p.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED);
            verbose = p.getBoolean(Config.K_VERBOSE, Config.D_VERBOSE);

            if (!enabled) {
                log("master switch is OFF in the module settings, nothing hooked.");
                return;
            }
            // Independent of the presets, so a call option never turns on version or identity changes.
            String callGates = CallGateHooks.install(lp.classLoader, lp.packageName, all);
            if (callGates != null) log(callGates);
            String preset = Config.presetFor(lp.packageName);
            boolean presetOn = isSelfTest || (preset != null
                    && p.getBoolean(Config.K_PRESET_PREFIX + preset, Config.PRESET_DEFAULTS.get(preset)));
            boolean optInCallRecording = callRecordingOn && Config.isCallRecordingTarget(lp.packageName);
            boolean optInShortsCountry = shortsCountryOn && "com.sec.android.gallery3d".equals(lp.packageName);
            if (BetaSupport.CAMERA.equals(lp.packageName)) {
                if (!CameraVideoOptions.mainProcess(lp.packageName, lp.processName)) return;
                if (p.getBoolean(Config.K_AUTO_PORTRAIT, false)) {
                    log("Photo mode: " + PhotoPortrait.install(lp.classLoader));
                }
                boolean portrait24 = p.getBoolean(Config.K_PORTRAIT_24, false);
                if (cameraOpenGateOn || portrait24) {
                    log("Camera video: " + CameraVideoModes.install(lp.classLoader, cameraOpenGateOn, portrait24));
                }
                if (p.getBoolean(BetaSupport.CINEMA, false)) {
                    log("Portrait video: " + PortraitCinema.install(lp.classLoader));
                }
                // A Camera switch must not activate unrelated app, identity or AI overrides.
                if (!presetOn && !anyScoped) return;
            }
            boolean optInProScan = proScanOn && Config.isProScanTarget(lp.packageName);
            boolean optInGalleryExp = (smartLassoOn || searchSummaryOn || galleryCreateMovieOn || galleryMenuOn) && "com.sec.android.gallery3d".equals(lp.packageName);
            boolean optInBrowserDev = browserDevMenuOn && Config.isBrowserDevMenuTarget(lp.packageName);
            boolean optInWeatherPde = weatherPdeOn && Config.isWeatherPdeTarget(lp.packageName);
            boolean optInBixbyWeb = bixbyWebOn && BixbyWebAutomationHooks.TARGET.equals(lp.packageName);
            boolean optInBixbyBridge = bixbyBridgeOn && BixbyBrowserBridgeHooks.TARGET.equals(lp.packageName);
            boolean optInPacGemini = pacGeminiOn && PacProviderHooks.TARGET.equals(lp.packageName);
            boolean optInProactiveAi = SmartSuggestionsAiLift.shouldLift(
                    lp.packageName, nowSuiteOn || "now_suite".equals(preset) && presetOn, proactiveOn);
            if (!presetOn && !anyScoped && !optInCallRecording && !optInShortsCountry
                    && !optInProScan && !optInGalleryExp
                    && !optInBrowserDev && !optInWeatherPde && !videoTabOn
                    && !optInBixbyWeb && !optInBixbyBridge && !optInPacGemini && !optInProactiveAi) {
                log("scoped in Vector but not ticked in the module's app list"
                        + (preset == null ? " (not in any preset)" : " (preset '" + preset + "' is off)")
                        + ", nothing hooked.");
                return;
            }
            ClassLoader cl = lp.classLoader;
            if (!presetOn && !anyScoped && (optInBixbyWeb || optInBixbyBridge || optInPacGemini || optInProactiveAi)
                    && !optInCallRecording && !optInShortsCountry && !optInProScan && !optInGalleryExp
                    && !optInBrowserDev && !optInWeatherPde && !videoTabOn) {
                StringBuilder isolated = new StringBuilder("isolated opt-in hooks");
                if (optInProactiveAi) {
                    isolated.append("; smartsuggestions AI lift ")
                            .append(SmartSuggestionsAiLift.install(cl, Math.max(aiVersion, Config.D_AI_VERSION)));
                }
                if (optInBixbyWeb) {
                    isolated.append("; bixby web automation ").append(BixbyWebAutomationHooks.install(cl));
                }
                if (optInBixbyBridge) {
                    isolated.append("; bixby browser bridge ").append(BixbyBrowserBridgeHooks.install(
                            cl, bixbyPermOn, bixbyOneUiOn, bixbyMarketOn, bixbyConsentOn, bixbyTriggerOn, verbose));
                }
                if (optInPacGemini) {
                    isolated.append("; pac gemini provider ").append(PacProviderHooks.install(cl));
                }
                log("ACTIVE in process " + lp.processName + ": " + isolated);
                return;
            }
            Class<?> sysProps = XposedHelpers.findClassIfExists("android.os.SystemProperties", cl);
            String realOneui = realProp(sysProps, "ro.build.version.oneui");
            String realSep = realProp(sysProps, "ro.build.version.sep");

            if (presetOn && !isSelfTest) {
                for (Config.AppGate gate : Config.AppGate.values()) {
                    boolean suiteOn = gate == Config.AppGate.SCHEDULE ? aiAssistOn : nowSuiteOn;
                    if (gate.applies(lp.packageName, presetOn, suiteOn, all)) {
                        installAppGate(cl, gate);
                    }
                }
                // Only observe these capability checks. Never read a note or a weather profile.
                if (healthAssistOn && "com.sec.android.app.shealth".equals(lp.packageName)) {
                    observeCapability(cl, "com.moodanalysis.library.MoodAnalysisLibrary", "isAvailable", "DiaryMoodAnalysis");
                } else if (!weatherPdeOn && "com.sec.android.daemonapp".equals(lp.packageName)) {
                    observeCapability(cl, "com.samsung.android.weather.persistence.database.models.profile.ProfileFeaturesInfo",
                            "getSupportPDE", "Weather PDE");
                }
            }

            boolean effectiveModelOn = modelOn && !Config.shouldSkipModelSpoof(lp.packageName);
            boolean skipVersionSpoof = Config.shouldSkipVersionSpoof(lp.packageName, Build.VERSION.SDK_INT);
            boolean effectiveSmartView = smartViewOn || "smart_view".equals(preset);
            boolean effectiveEdgePanel = edgePanelOn || "edge_panel".equals(preset);
            boolean applySmartViewWfd = effectiveSmartView && Config.isSmartViewTarget(lp.packageName);

            StringBuilder status = new StringBuilder();
            status.append(saved ? "settings loaded" : "settings not readable or never saved, using safe defaults");

            if (skipVersionSpoof) {
                status.append("; version spoof skipped (early-One-UI AI-safe mode)");
                if (effectiveModelOn || applySmartViewWfd) {
                    if (effectiveModelOn) {
                        Map<String, String> allOverrides = Config.buildPropertyOverrides(
                                oneui, sep, true, model, device, marketName, product);
                        allOverrides.remove("ro.build.version.oneui");
                        allOverrides.remove("ro.build.version.sep");
                        overrides.putAll(allOverrides);
                    }
                    if (applySmartViewWfd) {
                        overrides.put(Config.PROP_WFD_ENABLE, "1");
                    }
                    status.append("; SystemProperties ").append(hookProps(sysProps));
                    Class<?> sem = XposedHelpers.findClassIfExists("android.os.SemSystemProperties", cl);
                    if (sem == null) sem = XposedHelpers.findClassIfExists("com.samsung.android.os.SemSystemProperties", cl);
                    status.append("; SemSystemProperties ").append(sem == null ? "absent" : hookProps(sem));
                }
            } else {
                overrides.putAll(Config.buildPropertyOverrides(oneui, sep, effectiveModelOn, model, device, marketName, product));
                if (applySmartViewWfd) overrides.put(Config.PROP_WFD_ENABLE, "1");
                status.append("; oneui ").append(realOneui).append("->").append(oneui);
                status.append(", sep ").append(realSep).append("->").append(sep);

                // 1. Build.VERSION.SEM_PLATFORM_INT (Samsung framework field, same value as ro.build.version.sep)
                status.append("; SEM_PLATFORM_INT ").append(hookSemField(cl, sep));

                // 2. android.os.SystemProperties.get/getInt/getLong
                status.append("; SystemProperties ").append(hookProps(sysProps));

                // 3. Samsung's SemSystemProperties, if present
                Class<?> sem = XposedHelpers.findClassIfExists("android.os.SemSystemProperties", cl);
                if (sem == null) sem = XposedHelpers.findClassIfExists("com.samsung.android.os.SemSystemProperties", cl);
                status.append("; SemSystemProperties ").append(sem == null ? "absent" : hookProps(sem));

                // 4. PackageManager.hasSystemFeature("com.samsung.android.oneui.version.N")
                status.append("; feature flags ").append(features ? hookFeatures(cl, oneui) : "off");

                // 5. getprop run as a subprocess (Runtime.exec / ProcessBuilder)
                status.append("; getprop ").append(getprop ? hookGetprop() : "off");
            }

            // 5b. Samsung SemFloatingFeature AI version (20271), native AI enable flag, Photo Assist, Writing/Transcript/Bixby Assist, Health Assist, and Now Suite
            boolean effectiveAiAssist = aiAssistOn || "writing_assist".equals(preset)
                    || "transcript_assist".equals(preset) || "bixby".equals(preset);
            // Decoupled from preset_photoeditor so enabling 3D Live effect / Zoom Enhancer does not override object_eraser=false.
            boolean effectivePhotoAssist = objectEraserOn;
            boolean effectiveHealthAssist = healthAssistOn || "health_assist".equals(preset);
            boolean effectiveNowSuite = nowSuiteOn || "now_suite".equals(preset);
            boolean geminiAgentTarget = Config.isGeminiAgentTarget(lp.packageName)
                    || Config.isAgentUnderstanderPackage(lp.packageName);
            boolean hookFf = !geminiAgentTarget && (aiVersionOn
                    || ((effectivePhotoAssist || liveEffectGsOn || zoomEnhancerOn) && Config.isObjectEraserTarget(lp.packageName))
                    || ((galleryLiveWallpaperOn || effectivePhotoAssist) && Config.isGalleryLiveWallpaperTarget(lp.packageName))
                    || (effectiveAiAssist && Config.isAiAssistTarget(lp.packageName))
                    || (effectiveHealthAssist && Config.isHealthAssistTarget(lp.packageName))
                    || (effectiveNowSuite && Config.isNowSuiteTarget(lp.packageName))
                    || (effectiveSmartView && Config.isSmartViewTarget(lp.packageName))
                    || (effectiveEdgePanel && Config.isEdgePanelTarget(lp.packageName))
                    || (galleryCreateMovieOn && "com.sec.android.gallery3d".equals(lp.packageName)));
            status.append("; floating AI ").append(
                    hookFf ? hookFloatingFeature(cl, aiVersion, aiVersionOn, effectivePhotoAssist,
                            effectiveAiAssist, effectiveHealthAssist, effectiveNowSuite, lp.packageName,
                            liveEffectGsOn, zoomEnhancerOn, effectiveSmartView, galleryLiveWallpaperOn,
                            effectiveEdgePanel, galleryCreateMovieOn) : "off");

            if (!isSelfTest && "com.sec.android.gallery3d".equals(lp.packageName)
                    && (zoomEnhancerOn || galleryLiveWallpaperOn || smartLassoOn || searchSummaryOn)) {
                status.append("; gallery features ").append(
                        hookGalleryFeatures(cl, zoomEnhancerOn, galleryLiveWallpaperOn, smartLassoOn, searchSummaryOn));
            }
            if (!isSelfTest && videoTabOn) {
                status.append("; Photo assist ").append(PhotoAssistTabHook.install(cl));
            }
            if (!isSelfTest && galleryMenuOn && GalleryMenuPolicy.PACKAGE.equals(lp.packageName)
                    && lp.packageName.equals(lp.processName)) {
                status.append("; Gallery AI menu ").append(GalleryMenuHooks.install(cl));
            }
            if (!isSelfTest && optInCallRecording) {
                status.append("; csc call_recording ").append(hookCscFeature(cl, lp.packageName));
            }
            if (!isSelfTest && optInShortsCountry) {
                status.append("; gallery shorts ").append(hookGalleryShortsCountry(cl));
            }
            if (!isSelfTest && optInProScan) {
                status.append("; pro_scan ").append(hookProScan(cl));
            }
            if (!isSelfTest && optInBrowserDev) {
                status.append("; browser_dev ").append(hookBrowserDevMenu(cl));
            }
            if (!isSelfTest && optInWeatherPde) {
                status.append("; weather_pde ").append(hookWeatherPde(cl));
            }
            if (!isSelfTest && Config.isGalleryLiveWallpaperTarget(lp.packageName)
                    && !"com.sec.android.gallery3d".equals(lp.packageName)
                    && galleryLiveWallpaperOn
                    && GalaxyLabsOverlapHelper.shouldYieldInHook(
                            GalaxyLabsOverlapHelper.KEY_DRESSROOM_S27_WALLPAPERS, lp.packageName)) {
                log("Galaxy Labs dressroom.s27wallpapers / S27 overlay active; yielding overlapping wallpaper hooks");
                status.append("; dressroom overlap=yielded");
            }
            if (!isSelfTest && "com.samsung.android.calendar".equals(lp.packageName)) {
                status.append("; calendar cal_sync6 ").append(hookCalendarCalSync6(cl));
            }
            if (!isSelfTest && "com.samsung.android.app.galaxyraw".equals(lp.packageName)) {
                status.append("; galaxyraw stub ").append(hookGalaxyRawStubGate(cl));
            }
            if (!isSelfTest && optInProactiveAi) {
                status.append("; smartsuggestions AI lift ")
                        .append(SmartSuggestionsAiLift.install(cl, Math.max(aiVersion, Config.D_AI_VERSION)));
            }
            if (!isSelfTest && optInBixbyWeb) {
                status.append("; bixby web automation ").append(BixbyWebAutomationHooks.install(cl));
            }
            if (!isSelfTest && optInBixbyBridge) {
                status.append("; bixby browser bridge ").append(BixbyBrowserBridgeHooks.install(
                        cl, bixbyPermOn, bixbyOneUiOn, bixbyMarketOn, bixbyConsentOn, bixbyTriggerOn, verbose));
            }
            if (!isSelfTest && optInPacGemini) {
                status.append("; pac gemini provider ").append(PacProviderHooks.install(cl));
            }

            // 6. Optional identity spoof (skipped in Camera for hardware/sensor safety)
            if (effectiveModelOn) {
                status.append("; model ").append(hookModel(cl, model, device, product));
                if (marketName != null && marketName.trim().length() > 0) {
                    status.append("; device_name ").append(hookDeviceName(cl, marketName.trim()));
                }
            } else if (modelOn) {
                status.append("; model spoof skipped in Camera for hardware safety");
            } else {
                status.append("; model spoof off");
            }

            log("ACTIVE in process " + lp.processName + ": " + status);
            if (verbose) {
                String procKey = (lp.processName != null ? lp.processName : lp.packageName) + "|" + lp.packageName;
                if (SUMMARY_LOGGED.putIfAbsent(procKey, Boolean.TRUE) == null) {
                    String summary = formatActiveSuitesSummary(lp.packageName, lp.processName, skipVersionSpoof,
                            aiVersionOn, aiVersion, effectivePhotoAssist, effectiveAiAssist,
                            effectiveHealthAssist, effectiveNowSuite, effectiveSmartView,
                            galleryLiveWallpaperOn, effectiveEdgePanel);
                    try { XposedBridge.log("[" + Config.TAG + "] " + summary); } catch (Throwable ignored) {}
                    try { Log.i(Config.TAG, summary); } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable t) {
            logError("setup failed, app left untouched: " + t);
        }
    }

    private static String realProp(Class<?> sysProps, String key) {
        try {
            if (sysProps == null) return "?";
            Object v = XposedHelpers.callStaticMethod(sysProps, "get", key, "");
            return v == null || "".equals(v) ? "unset" : v.toString();
        } catch (Throwable t) {
            return "?";
        }
    }

    private String hookSemField(ClassLoader cl, int sep) {
        try {
            Class<?> v = XposedHelpers.findClass("android.os.Build$VERSION", cl);
            int before = XposedHelpers.getStaticIntField(v, "SEM_PLATFORM_INT");
            XposedHelpers.setStaticIntField(v, "SEM_PLATFORM_INT", sep);
            int after = XposedHelpers.getStaticIntField(v, "SEM_PLATFORM_INT");
            return before + "->" + after + (after == sep ? " OK" : " FAILED");
        } catch (Throwable t) {
            return "FAILED (" + t.getClass().getSimpleName() + ")";
        }
    }

    private String hookProps(Class<?> cls) {
        if (cls == null) return "absent";
        int n = 0;
        XC_MethodHook h = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    if (param == null || param.hasThrowable() || param.method == null) return;
                    if (param.args == null || param.args.length == 0 || !(param.args[0] instanceof String)) return;
                    String key = (String) param.args[0];
                    if (key.isEmpty()) return;
                    String val = overrides.get(key);
                    if (val == null) return;
                    String name = param.method.getName();
                    Object out;
                    if ("getInt".equals(name)) out = Integer.parseInt(val);
                    else if ("getLong".equals(name)) out = Long.parseLong(val);
                    else if ("getBoolean".equals(name)) out = "1".equals(val) || Boolean.parseBoolean(val);
                    else if ("get".equals(name)) out = val;
                    else return;
                    hit(cls.getSimpleName() + "." + name + "(" + key + ")", param.getResult(), out);
                    param.setResult(out);
                } catch (Throwable ignored) {
                    // leave the real value in place
                }
            }
        };
        for (String m : new String[]{"get", "getInt", "getLong", "getBoolean"}) {
            try { n += XposedBridge.hookAllMethods(cls, m, h).size(); } catch (Throwable ignored) {}
        }
        return n > 0 ? "OK (" + n + " methods)" : "FAILED";
    }

    private String hookFeatures(ClassLoader cl, final int oneui) {
        try {
            Class<?> apm = XposedHelpers.findClass("android.app.ApplicationPackageManager", cl);
            int n = XposedBridge.hookAllMethods(apm, "hasSystemFeature", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        if (param.args == null || param.args.length == 0 || !(param.args[0] instanceof String)) return;
                        String f = (String) param.args[0];
                        if (!f.startsWith(ONEUI_FEATURE + ".")) return;
                        int v = Integer.parseInt(f.substring(ONEUI_FEATURE.length() + 1));
                        boolean r = v <= oneui;
                        hit("hasSystemFeature(" + f + ")", "real", r);
                        param.setResult(r);
                    } catch (Throwable ignored) {}
                }
            }).size();
            return n > 0 ? "OK" : "FAILED";
        } catch (Throwable t) {
            return "FAILED (" + t.getClass().getSimpleName() + ")";
        }
    }

    private String hookGetprop() {
        try {
            int n = XposedBridge.hookAllMethods(ProcessBuilder.class, "start", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        ProcessBuilder pb = (ProcessBuilder) param.thisObject;
                        List<String> cmd = pb.command();
                        if (cmd == null || (cmd.size() != 2 && cmd.size() != 3)) return;
                        String bin = cmd.get(0);
                        if (!("getprop".equals(bin) || bin.endsWith("/getprop"))) return;
                        String val = overrides.get(cmd.get(1));
                        if (val == null) return;
                        hit("getprop " + cmd.get(1), "real", val);
                        pb.command("/system/bin/echo", val);
                    } catch (Throwable ignored) {}
                }
            }).size();
            return n > 0 ? "OK" : "FAILED";
        } catch (Throwable t) {
            return "FAILED (" + t.getClass().getSimpleName() + ")";
        }
    }

    /**
     * Pure-Java cal_sync6 SQL projection compat patcher for Samsung Calendar (`mg.m.a`).
     * Replaces `"cal_sync6"` with `"NULL AS cal_sync6"` in place and yields (returns false)
     * when `"NULL AS cal_sync6"` is already present or no `"cal_sync6"` entry exists.
     */
    static boolean patchCalSync6Projection(String[] projection) {
        if (projection == null || projection.length == 0) return false;
        for (String col : projection) {
            if ("NULL AS cal_sync6".equals(col)) {
                return false;
            }
        }
        boolean patched = false;
        for (int i = 0; i < projection.length; i++) {
            if ("cal_sync6".equals(projection[i])) {
                projection[i] = "NULL AS cal_sync6";
                patched = true;
            }
        }
        return patched;
    }

    /** Yield-safe Gallery Live Wallpapers, Zoom Enhancer, Smart Lasso, and Search Summary hook. */
    private String hookGalleryFeatures(ClassLoader cl, final boolean zoomEnhancerOn,
                                       final boolean galleryLiveWallpaperOn) {
        return hookGalleryFeatures(cl, zoomEnhancerOn, galleryLiveWallpaperOn, false, false);
    }

    private String hookGalleryFeatures(ClassLoader cl, final boolean zoomEnhancerOn,
                                       final boolean galleryLiveWallpaperOn,
                                       final boolean smartLassoOn,
                                       final boolean searchSummaryOn) {
        try {
            final boolean yieldZoom = zoomEnhancerOn && GalaxyLabsOverlapHelper.shouldYieldInHook(
                    GalaxyLabsOverlapHelper.KEY_GALLERY_ZOOM, pkg);
            final boolean yieldLiveWp = galleryLiveWallpaperOn && GalaxyLabsOverlapHelper.shouldYieldInHook(
                    GalaxyLabsOverlapHelper.KEY_DRESSROOM_S27_WALLPAPERS, pkg);
            if (yieldZoom) {
                log("gallery zoom enhancer yielded to Galaxy Labs (gallery.zoom)");
            }
            if (yieldLiveWp) {
                log("gallery live wallpaper yielded to Galaxy Labs (dressroom.s27wallpapers / S27 overlay)");
            }
            final boolean activeZoom = zoomEnhancerOn && !yieldZoom;
            final boolean activeLiveWp = galleryLiveWallpaperOn && !yieldLiveWp;
            if (!activeZoom && !activeLiveWp && !smartLassoOn && !searchSummaryOn) {
                return "yielded (Galaxy Labs)";
            }
            if (activeZoom) {
                log("gallery zoom enhancer enabled (requires Media Provider AI.zoom_enhancer column)");
            }

            Class<?> cls = XposedHelpers.findClassIfExists(
                    "com.samsung.android.gallery.support.utils.Features", cl);
            if (cls == null) return "absent";

            XC_MethodHook hook = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        if (param == null || param.hasThrowable()) return;
                        Object target = param.thisObject != null ? param.thisObject
                                : (param.args != null && param.args.length > 0 ? param.args[0] : null);
                        if (!(target instanceof Enum<?>)) return;
                        String name = ((Enum<?>) target).name();
                        boolean matchedZoom = activeZoom && Config.isGalleryZoomEnhancerFeatureName(name);
                        boolean matchedLiveWp = activeLiveWp && Config.isGalleryLiveWallpaperFeatureName(name);
                        boolean matchedLasso = smartLassoOn && Config.isGallerySmartLassoFeatureName(name);
                        boolean matchedSummary = searchSummaryOn && Config.isGallerySearchSummaryFeatureName(name);
                        if (!matchedZoom && !matchedLiveWp && !matchedLasso && !matchedSummary) return;

                        if (Boolean.TRUE.equals(param.getResult())) {
                            // Already enabled natively or by Galaxy Labs — yield cleanly without overwriting.
                            return;
                        }
                        if (matchedZoom || matchedLiveWp) {
                            String overlapKey = matchedZoom
                                    ? GalaxyLabsOverlapHelper.KEY_GALLERY_ZOOM
                                    : GalaxyLabsOverlapHelper.KEY_DRESSROOM_S27_WALLPAPERS;
                            if (GalaxyLabsOverlapHelper.shouldYieldInHook(overlapKey, pkg, param.getResult(), Boolean.TRUE)) {
                                return;
                            }
                        }
                        String mName = param.method != null ? param.method.getName() : "isEnabled";
                        hit("Features." + mName + "(" + name + ")", param.getResult(), Boolean.TRUE);
                        param.setResult(Boolean.TRUE);
                    } catch (Throwable ignored) {}
                }
            };

            int n = XposedBridge.hookAllMethods(cls, "isEnabled", hook).size();
            List<String> targetEnums = new ArrayList<>();
            if (activeZoom) {
                targetEnums.add("SUPPORT_REMASTER_ZOOM_ENHANCER");
                targetEnums.add("SUPPORT_ZOOM_ENHANCER_TIMESTAMP");
            }
            if (activeLiveWp) {
                targetEnums.add("SUPPORT_LIVE_EFFECT_WALLPAPER");
                targetEnums.add("USE_SET_AS_VIDEO_WALLPAPER");
            }
            if (smartLassoOn) {
                targetEnums.add("SUPPORT_SMART_LASSO_AND_ERASER");
            }
            if (searchSummaryOn) {
                targetEnums.add("SUPPORT_SEARCH_RESULT_SUMMARY");
            }
            for (String enumField : targetEnums) {
                try {
                    Field f = cls.getDeclaredField(enumField);
                    f.setAccessible(true);
                    Object enumObj = f.get(null);
                    if (enumObj != null && enumObj.getClass() != cls) {
                        n += XposedBridge.hookAllMethods(enumObj.getClass(), "getEnabling", hook).size();
                    }
                } catch (Throwable ignored) {}
            }
            return n > 0 ? "OK (" + n + " methods)" : "absent";
        } catch (Throwable t) {
            return "FAILED (" + t.getClass().getSimpleName() + ")";
        }
    }

    /** Opt-in Samsung Document Scan Pro Scan hook; leaves client restrictions and C2PA untouched. */
    private String hookProScan(ClassLoader cl) {
        try {
            if (GalaxyLabsOverlapHelper.shouldYieldInHook(
                    GalaxyLabsOverlapHelper.KEY_CAMERA_PRO_SCAN, pkg)) {
                log("pro_scan yielded to Galaxy Labs (camera.proscan)");
                return "yielded (Galaxy Labs)";
            }
            Class<?> fp = XposedHelpers.findClassIfExists(
                    "com.samsung.android.app.vex.scanner.utils.FeatureProvider", cl);
            Class<?> ft = XposedHelpers.findClassIfExists(
                    "com.samsung.android.app.vex.scanner.utils.FeatureTag", cl);
            if (fp == null || ft == null || !ft.isEnum()) return "absent";
            java.lang.reflect.Method m = fp.getDeclaredMethod("getFeature", ft);
            XposedBridge.hookMethod(m, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        if (param == null || param.hasThrowable() || param.args == null || param.args.length != 1) return;
                        if (!(param.args[0] instanceof Enum<?>)) return;
                        if (!"SUPPORT_PRO_SCAN".equals(((Enum<?>) param.args[0]).name())) return;
                        if (Boolean.TRUE.equals(param.getResult())) return;
                        hit("FeatureProvider.getFeature(SUPPORT_PRO_SCAN)", param.getResult(), Boolean.TRUE);
                        param.setResult(Boolean.TRUE);
                    } catch (Throwable ignored) {}
                }
            });
            log("pro_scan hook installed: FeatureProvider.getFeature(SUPPORT_PRO_SCAN)");
            return "OK";
        } catch (Throwable t) {
            log("pro_scan hook skipped (" + t.getClass().getSimpleName() + ")");
            return "skipped (" + t.getClass().getSimpleName() + ")";
        }
    }

    /** Opt-in SemCscFeature hook for call recording on allowed targets; never bypasses Knox/MDM/TTS notice. */
    private String hookCscFeature(ClassLoader cl, final String targetPkg) {
        try {
            Class<?> cls = XposedHelpers.findClassIfExists(
                    "com.samsung.android.feature.SemCscFeature", cl);
            if (cls == null) return "absent";
            int n = XposedBridge.hookAllMethods(cls, "getString", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        if (param == null || param.hasThrowable() || param.args == null) return;
                        if (param.args.length < 1 || param.args.length > 2) return;
                        if (!(param.args[0] instanceof String)) return;
                        String key = (String) param.args[0];
                        String realStr = param.getResult() instanceof String ? (String) param.getResult() : null;
                        String out = Config.resolveCscFeature(targetPkg, key, realStr, true);
                        if (out == null) return;
                        hit("SemCscFeature.getString(" + key + ")", realStr, out);
                        param.setResult(out);
                    } catch (Throwable ignored) {}
                }
            }).size();
            return n > 0 ? "OK (" + n + " methods)" : "absent";
        } catch (Throwable t) {
            return "FAILED (" + t.getClass().getSimpleName() + ")";
        }
    }

    /**
     * Opt-in Gallery Shorts regional gate override (com.sec.android.gallery3d 16.0.00.46 only).
     * Exact verified targets:
     *   - com.samsung.android.gallery.module.story.shorts.ShortsCreation#isCountrySupported(Context)
     *   - com.samsung.android.gallery.module.abstraction.ShortsSupportPreference#isCountrySupported()
     *   - com.samsung.android.gallery.module.abstraction.ShortsSupportPreference#isSupported()
     * Never spoofs GalaxyPremium.
     */
    private String hookGalleryShortsCountry(ClassLoader cl) {
        int hooked = 0;
        List<String> notes = new ArrayList<>();
        XC_MethodHook allowTrue = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    if (param == null || param.hasThrowable()) return;
                    if (Boolean.TRUE.equals(param.getResult())) return;
                    String mLabel = param.method != null
                            ? param.method.getDeclaringClass().getSimpleName() + "." + param.method.getName()
                            : "ShortsGate";
                    hit(mLabel, param.getResult(), Boolean.TRUE);
                    param.setResult(Boolean.TRUE);
                } catch (Throwable ignored) {}
            }
        };
        try {
            Class<?> sc = XposedHelpers.findClassIfExists(
                    "com.samsung.android.gallery.module.story.shorts.ShortsCreation", cl);
            if (sc != null) {
                java.lang.reflect.Method m = sc.getDeclaredMethod("isCountrySupported", Context.class);
                XposedBridge.hookMethod(m, allowTrue);
                hooked++;
                notes.add("ShortsCreation.isCountrySupported");
                log("gallery shorts hook installed: ShortsCreation.isCountrySupported(Context)");
            } else {
                log("gallery shorts hook skipped: ShortsCreation absent");
            }
        } catch (Throwable t) {
            log("gallery shorts hook skipped: ShortsCreation.isCountrySupported (" + t.getClass().getSimpleName() + ")");
        }
        try {
            Class<?> sp = XposedHelpers.findClassIfExists(
                    "com.samsung.android.gallery.module.abstraction.ShortsSupportPreference", cl);
            if (sp != null) {
                for (String name : new String[]{"isCountrySupported", "isSupported"}) {
                    try {
                        java.lang.reflect.Method m = sp.getDeclaredMethod(name);
                        XposedBridge.hookMethod(m, allowTrue);
                        hooked++;
                        notes.add("ShortsSupportPreference." + name);
                        log("gallery shorts hook installed: ShortsSupportPreference." + name + "()");
                    } catch (Throwable t) {
                        log("gallery shorts hook skipped: ShortsSupportPreference." + name + " (" + t.getClass().getSimpleName() + ")");
                    }
                }
            } else {
                log("gallery shorts hook skipped: ShortsSupportPreference absent");
            }
        } catch (Throwable t) {
            log("gallery shorts hook skipped: ShortsSupportPreference (" + t.getClass().getSimpleName() + ")");
        }
        return hooked > 0 ? "OK (" + String.join(", ", notes) + ")" : "absent";
    }

    /**
     * Yield-safe Calendar cal_sync6 compat hook for ROMs whose CalendarProvider lacks `cal_sync6`.
     * Runs once after Application.attach(Context) and yields cleanly if Galaxy Labs `calendar.events`
     * is active, `NULL AS cal_sync6` is already patched, or the ROM supports `cal_sync6` natively.
     */
    private String hookCalendarCalSync6(final ClassLoader cl) {
        try {
            if (GalaxyLabsOverlapHelper.shouldYieldInHook(
                    GalaxyLabsOverlapHelper.KEY_CALENDAR_EVENTS, pkg)) {
                log("calendar cal_sync6 compat yielded to Galaxy Labs (calendar.events)");
                return "yielded (Galaxy Labs)";
            }
            XposedHelpers.findAndHookMethod(Application.class, "attach", Context.class, new XC_MethodHook() {
                private final java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (!done.compareAndSet(false, true)) return;
                    try {
                        if (GalaxyLabsOverlapHelper.shouldYieldInHook(
                                GalaxyLabsOverlapHelper.KEY_CALENDAR_EVENTS, pkg)) {
                            log("calendar cal_sync6 compat yielded to Galaxy Labs (calendar.events)");
                            return;
                        }
                        Context ctx = (Context) (param.args != null && param.args.length > 0 ? param.args[0] : null);
                        if (ctx == null || romHasCalSync6Column(ctx)) {
                            return;
                        }
                        Class<?> projCls = XposedHelpers.findClassIfExists("mg.m", cl);
                        if (projCls == null) return;
                        Field f = projCls.getDeclaredField("a");
                        f.setAccessible(true);
                        Object raw = f.get(null);
                        if (!(raw instanceof String[])) return;
                        String[] arr = (String[]) raw;
                        if (patchCalSync6Projection(arr)) {
                            log("calendar cal_sync6 projection patched to NULL AS cal_sync6");
                        }
                    } catch (Throwable t) {
                        log("calendar cal_sync6 skipped (" + t.getClass().getSimpleName() + ")");
                    }
                }
            });
            return "armed";
        } catch (Throwable t) {
            return "FAILED (" + t.getClass().getSimpleName() + ")";
        }
    }

    private static boolean romHasCalSync6Column(Context ctx) {
        if (ctx == null || ctx.getContentResolver() == null) return true;
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(
                    CalendarContract.Calendars.CONTENT_URI,
                    new String[]{"cal_sync6"},
                    "0=1",
                    null,
                    null);
            return true;
        } catch (IllegalArgumentException missingCol) {
            String msg = missingCol.getMessage();
            return msg == null || !msg.contains("cal_sync6");
        } catch (android.database.sqlite.SQLiteException sqlMissing) {
            String msg = sqlMissing.getMessage();
            return msg == null || (!msg.contains("cal_sync6") && !msg.contains("no such column"));
        } catch (Throwable ignored) {
            // SecurityException or transient provider unavailability: do not assume column is missing.
            return true;
        } finally {
            if (c != null) {
                try { c.close(); } catch (Throwable ignored) {}
            }
        }
    }

    /**
     * Yield-safe Expert RAW compatibility gate (`AppsStubUtil.isApkOneUiVersionNewerThanSystem -> false`).
     * Only overrides TRUE when needed and yields cleanly if Galaxy Labs `raw.device` is active or result is already FALSE.
     */
    private String hookGalaxyRawStubGate(ClassLoader cl) {
        try {
            if (GalaxyLabsOverlapHelper.shouldYieldInHook(
                    GalaxyLabsOverlapHelper.KEY_RAW_DEVICE, pkg)) {
                log("galaxyraw AppsStubUtil bypass yielded to Galaxy Labs (raw.device)");
                return "yielded (Galaxy Labs)";
            }
            Class<?> cls = XposedHelpers.findClassIfExists(
                    "com.samsung.android.app.galaxyraw.util.AppsStubUtil", cl);
            if (cls == null) return "absent";
            int n = XposedBridge.hookAllMethods(cls, "isApkOneUiVersionNewerThanSystem", new XC_MethodHook() {
                private final java.util.concurrent.atomic.AtomicBoolean seen = new java.util.concurrent.atomic.AtomicBoolean();
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        if (param == null || param.hasThrowable()) return;
                        if (GalaxyLabsOverlapHelper.shouldYieldInHook(
                                GalaxyLabsOverlapHelper.KEY_RAW_DEVICE, pkg, param.getResult(), Boolean.FALSE)) {
                            if (Boolean.FALSE.equals(param.getResult()) && seen.compareAndSet(false, true)) {
                                log("galaxyraw AppsStubUtil already false; yielding cleanly");
                            }
                            return;
                        }
                        if (Boolean.TRUE.equals(param.getResult())) {
                            hit("AppsStubUtil.isApkOneUiVersionNewerThanSystem", Boolean.TRUE, Boolean.FALSE);
                            param.setResult(Boolean.FALSE);
                            if (seen.compareAndSet(false, true)) {
                                log("galaxyraw AppsStubUtil bypassed (true -> false)");
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            }).size();
            return n > 0 ? "OK (" + n + " methods)" : "absent";
        } catch (Throwable t) {
            return "FAILED (" + t.getClass().getSimpleName() + ")";
        }
    }

    /** Opt-in Samsung Internet Developer menu hook; yields if Galaxy Labs browser.developer is active. */
    private String hookBrowserDevMenu(ClassLoader cl) {
        try {
            if (GalaxyLabsOverlapHelper.shouldYieldInHook(
                    GalaxyLabsOverlapHelper.KEY_BROWSER_DEV, pkg)) {
                log("browser_dev yielded to Galaxy Labs (browser.developer)");
                return "yielded (Galaxy Labs)";
            }
            Class<?> cls = XposedHelpers.findClassIfExists(
                    "com.sec.android.app.sbrowser.settings.SettingsFragmentUtil", cl);
            if (cls == null) return "absent";
            java.lang.reflect.Method m = cls.getDeclaredMethod("shouldDisableDebugSettings", String.class);
            if (m.getReturnType() != boolean.class) return "skipped (return mismatch)";
            XposedBridge.hookMethod(m, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        if (param == null || param.hasThrowable()) return;
                        if (Boolean.FALSE.equals(param.getResult())) return;
                        hit("SettingsFragmentUtil.shouldDisableDebugSettings", param.getResult(), Boolean.FALSE);
                        param.setResult(Boolean.FALSE);
                    } catch (Throwable ignored) {}
                }
            });
            log("browser_dev hook installed: SettingsFragmentUtil.shouldDisableDebugSettings(String)");
            return "OK";
        } catch (Throwable t) {
            log("browser_dev hook skipped (" + t.getClass().getSimpleName() + ")");
            return "skipped (" + t.getClass().getSimpleName() + ")";
        }
    }

    /** Opt-in Weather PDE hook (ProfileFeaturesInfo.getSupportPDE -> true). */
    private String hookWeatherPde(ClassLoader cl) {
        try {
            Class<?> cls = XposedHelpers.findClassIfExists(
                    "com.samsung.android.weather.persistence.database.models.profile.ProfileFeaturesInfo", cl);
            if (cls == null) return "absent";
            java.lang.reflect.Method m = cls.getDeclaredMethod("getSupportPDE");
            if (m.getReturnType() != boolean.class) return "skipped (return mismatch)";
            XposedBridge.hookMethod(m, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        if (param == null || param.hasThrowable()) return;
                        if (Boolean.TRUE.equals(param.getResult())) return;
                        hit("ProfileFeaturesInfo.getSupportPDE", param.getResult(), Boolean.TRUE);
                        param.setResult(Boolean.TRUE);
                    } catch (Throwable ignored) {}
                }
            });
            log("weather_pde hook installed: ProfileFeaturesInfo.getSupportPDE()");
            return "OK";
        } catch (Throwable t) {
            log("weather_pde hook skipped (" + t.getClass().getSimpleName() + ")");
            return "skipped (" + t.getClass().getSimpleName() + ")";
        }
    }

    private String hookFloatingFeature(ClassLoader cl, final int aiVersion,
                                       final boolean aiVersionOn, final boolean objectEraserOn,
                                       final boolean aiAssistOn, final boolean healthAssistOn,
                                       final boolean nowSuiteOn, final String targetPkg,
                                       final boolean liveEffectGsOn, final boolean zoomEnhancerOn,
                                       final boolean smartViewOn, final boolean galleryLiveWallpaperOn,
                                       final boolean edgePanelOn, final boolean galleryCreateMovieOn) {
        int n = 0;
        XC_MethodHook h = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    if (param == null || param.hasThrowable() || param.method == null) return;
                    Object out = resolveFloatingFeatureArgs(param.method.getName(), param.args,
                            aiVersion, aiVersionOn, objectEraserOn, aiAssistOn,
                            healthAssistOn, nowSuiteOn, targetPkg,
                            param.getResult(), liveEffectGsOn, zoomEnhancerOn, smartViewOn,
                            galleryLiveWallpaperOn, edgePanelOn, galleryCreateMovieOn);
                    if (out == null) return;
                    String clsLabel = param.method.getDeclaringClass() != null
                            ? param.method.getDeclaringClass().getSimpleName() : "SemFloatingFeature";
                    hit(clsLabel + "." + param.method.getName() + "(" + param.args[0] + ")", param.getResult(), out);
                    param.setResult(out);
                } catch (Throwable ignored) {
                    // leave the real value or default in place
                }
            }
        };
        for (String clsName : new String[]{
                "com.samsung.android.feature.SemFloatingFeature",
                "com.samsung.android.feature.FloatingFeature"}) {
            Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
            if (cls == null) continue;
            for (String m : new String[]{"getInt", "getString", "getBoolean"}) {
                try { n += XposedBridge.hookAllMethods(cls, m, h).size(); } catch (Throwable ignored) {}
            }
        }
        String tag = (aiVersionOn ? String.valueOf(aiVersion) : "ai-off")
                + (objectEraserOn && Config.isObjectEraserTarget(targetPkg) ? "+photo" : "")
                + (liveEffectGsOn && Config.isObjectEraserTarget(targetPkg) ? "+gs" : "")
                + (zoomEnhancerOn && Config.isObjectEraserTarget(targetPkg) ? "+zoom" : "")
                + (galleryLiveWallpaperOn && Config.isGalleryLiveWallpaperTarget(targetPkg) ? "+livewp" : "")
                + (aiAssistOn && Config.isAiAssistTarget(targetPkg) ? "+assist" : "")
                + (healthAssistOn && Config.isHealthAssistTarget(targetPkg) ? "+health" : "")
                + (nowSuiteOn && Config.isNowSuiteTarget(targetPkg) ? "+now" : "")
                + (smartViewOn && Config.isSmartViewTarget(targetPkg) ? "+smartview" : "")
                + (edgePanelOn && Config.isEdgePanelTarget(targetPkg) ? "+edgepanel" : "")
                + (galleryCreateMovieOn && "com.sec.android.gallery3d".equals(targetPkg) ? "+movie" : "")
                + (aiVersionOn && Config.isMoreAiTarget(targetPkg) ? "+moreai" : "");
        return n > 0 ? "OK (" + tag + ", " + n + " methods)" : "absent";
    }

    private String hookModel(ClassLoader cl, String model, String device, String product) {
        StringBuilder sb = new StringBuilder();
        try {
            Class<?> b = XposedHelpers.findClass("android.os.Build", cl);
            if (model != null && model.trim().length() > 0) {
                Object before = XposedHelpers.getStaticObjectField(b, "MODEL");
                XposedHelpers.setStaticObjectField(b, "MODEL", model.trim());
                sb.append(before).append("->").append(XposedHelpers.getStaticObjectField(b, "MODEL"));
            }
            if (device != null && device.trim().length() > 0) {
                Object before = XposedHelpers.getStaticObjectField(b, "DEVICE");
                XposedHelpers.setStaticObjectField(b, "DEVICE", device.trim());
                sb.append(", device ").append(before).append("->").append(device.trim());
            }
            if (product != null && product.trim().length() > 0) {
                Object before = XposedHelpers.getStaticObjectField(b, "PRODUCT");
                XposedHelpers.setStaticObjectField(b, "PRODUCT", product.trim());
                sb.append(", product ").append(before).append("->").append(product.trim());
            }
            return sb.length() == 0 ? "nothing set" : sb.toString();
        } catch (Throwable t) {
            return "FAILED (" + t.getClass().getSimpleName() + ")";
        }
    }

    private String hookDeviceName(ClassLoader cl, final String marketName) {
        int n = 0;
        XC_MethodHook h = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    if (param.args == null || param.args.length < 2) return;
                    if (!"device_name".equals(param.args[1])) return;
                    hit("Settings.device_name", param.getResult(), marketName);
                    param.setResult(marketName);
                } catch (Throwable ignored) {}
            }
        };
        for (String clsName : new String[]{"android.provider.Settings$System", "android.provider.Settings$Global"}) {
            Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
            if (cls == null) continue;
            for (String m : new String[]{"getString", "getStringForUser"}) {
                try { n += XposedBridge.hookAllMethods(cls, m, h).size(); } catch (Throwable ignored) {}
            }
        }
        return n > 0 ? "OK (" + marketName + ")" : "skipped";
    }
}
