package uk.localresearch.oneuimodule2;

import android.os.Build;
import android.util.Log;

import java.util.ArrayList;
import java.util.HashMap;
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

    private String pkg = "?";
    private boolean verbose;
    private final Map<String, String> overrides = new HashMap<>();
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
        List<String> suites = new ArrayList<>();
        if (aiVersionOn) suites.add("ai_core");
        if (aiVersionOn && Config.isBixbyOrCaptureTarget(targetPkg)) suites.add("ai_select");
        if (aiAssistOn && Config.isAiAssistTarget(targetPkg)) suites.add("writing_transcript");
        if (photoAssistOn && Config.isObjectEraserTarget(targetPkg)) suites.add("photo_assist");
        if (healthAssistOn && Config.isHealthAssistTarget(targetPkg)) suites.add("health_assist");
        if (nowSuiteOn && Config.isNowSuiteTarget(targetPkg)) suites.add("now_suite");
        if (aiVersionOn && Config.isMoreAiTarget(targetPkg)) suites.add("more_ai");
        return suites;
    }

    /** Formats a single structured verbose summary line for the Live Log Viewer. */
    static String formatActiveSuitesSummary(String targetPkg, String processName, boolean skipVersionSpoof,
                                            boolean aiVersionOn, int aiVersion, boolean photoAssistOn,
                                            boolean aiAssistOn, boolean healthAssistOn, boolean nowSuiteOn) {
        List<String> suites = activeAiSuites(targetPkg, aiVersionOn, photoAssistOn,
                aiAssistOn, healthAssistOn, nowSuiteOn);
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
        if (methodName == null || methodName.isEmpty()) return null;
        if (args == null || args.length < 1 || args.length > 2) return null;
        if (!(args[0] instanceof String)) return null;
        String key = (String) args[0];
        if (key.isEmpty()) return null;
        return Config.resolveFloatingFeature(methodName, key, aiVersion, aiVersionOn,
                objectEraserOn, aiAssistOn, healthAssistOn, nowSuiteOn, targetPkg);
    }

    private void installAppGate(ClassLoader cl, Config.AppGate gate) {
        try {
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
                    XposedHelpers.findAndHookMethod(Config.PKG + ".SettingsActivity", lp.classLoader,
                            "isModuleActive", XC_MethodReplacement.returnConstant(true));
                } catch (Throwable ignored) {}
                return;
            }
            if (isSelfTest) {
                try {
                    XposedHelpers.findAndHookMethod(Config.PKG + ".SpoofTestActivity", lp.classLoader,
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
            boolean aiAssistOn = p.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE);
            boolean healthAssistOn = p.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST);
            boolean nowSuiteOn = p.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE);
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
            String preset = Config.presetFor(lp.packageName);
            boolean presetOn = isSelfTest || (preset != null
                    && p.getBoolean(Config.K_PRESET_PREFIX + preset, Config.PRESET_DEFAULTS.get(preset)));
            if (!presetOn && !anyScoped) {
                log("scoped in Vector but not ticked in the module's app list"
                        + (preset == null ? " (not in any preset)" : " (preset '" + preset + "' is off)")
                        + ", nothing hooked.");
                return;
            }

            ClassLoader cl = lp.classLoader;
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
                } else if ("com.sec.android.daemonapp".equals(lp.packageName)) {
                    observeCapability(cl, "com.samsung.android.weather.persistence.database.models.profile.ProfileFeaturesInfo",
                            "getSupportPDE", "Weather PDE");
                }
            }

            boolean effectiveModelOn = modelOn && !Config.shouldSkipModelSpoof(lp.packageName);
            boolean skipVersionSpoof = Config.shouldSkipVersionSpoof(lp.packageName, Build.VERSION.SDK_INT);

            StringBuilder status = new StringBuilder();
            status.append(saved ? "settings loaded" : "settings not readable or never saved, using safe defaults");

            if (skipVersionSpoof) {
                status.append("; version spoof skipped (early-One-UI AI-safe mode)");
                if (effectiveModelOn) {
                    Map<String, String> allOverrides = Config.buildPropertyOverrides(
                            oneui, sep, true, model, device, marketName, product);
                    allOverrides.remove("ro.build.version.oneui");
                    allOverrides.remove("ro.build.version.sep");
                    overrides.putAll(allOverrides);
                    status.append("; SystemProperties ").append(hookProps(sysProps));
                    Class<?> sem = XposedHelpers.findClassIfExists("android.os.SemSystemProperties", cl);
                    if (sem == null) sem = XposedHelpers.findClassIfExists("com.samsung.android.os.SemSystemProperties", cl);
                    status.append("; SemSystemProperties ").append(sem == null ? "absent" : hookProps(sem));
                }
            } else {
                overrides.putAll(Config.buildPropertyOverrides(oneui, sep, effectiveModelOn, model, device, marketName, product));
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
            boolean effectivePhotoAssist = objectEraserOn || "photoeditor".equals(preset);
            boolean effectiveHealthAssist = healthAssistOn || "health_assist".equals(preset);
            boolean effectiveNowSuite = nowSuiteOn || "now_suite".equals(preset);
            boolean hookFf = aiVersionOn
                    || (effectivePhotoAssist && Config.isObjectEraserTarget(lp.packageName))
                    || (effectiveAiAssist && Config.isAiAssistTarget(lp.packageName))
                    || (effectiveHealthAssist && Config.isHealthAssistTarget(lp.packageName))
                    || (effectiveNowSuite && Config.isNowSuiteTarget(lp.packageName));
            status.append("; floating AI ").append(
                    hookFf ? hookFloatingFeature(cl, aiVersion, aiVersionOn, effectivePhotoAssist,
                            effectiveAiAssist, effectiveHealthAssist, effectiveNowSuite, lp.packageName) : "off");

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
                            effectiveHealthAssist, effectiveNowSuite);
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
                    else if ("get".equals(name)) out = val;
                    else return;
                    hit(cls.getSimpleName() + "." + name + "(" + key + ")", param.getResult(), out);
                    param.setResult(out);
                } catch (Throwable ignored) {
                    // leave the real value in place
                }
            }
        };
        for (String m : new String[]{"get", "getInt", "getLong"}) {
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

    private String hookFloatingFeature(ClassLoader cl, final int aiVersion,
                                       final boolean aiVersionOn, final boolean objectEraserOn,
                                       final boolean aiAssistOn, final boolean healthAssistOn,
                                       final boolean nowSuiteOn, final String targetPkg) {
        int n = 0;
        XC_MethodHook h = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    if (param == null || param.hasThrowable() || param.method == null) return;
                    Object out = resolveFloatingFeatureArgs(param.method.getName(), param.args,
                            aiVersion, aiVersionOn, objectEraserOn, aiAssistOn,
                            healthAssistOn, nowSuiteOn, targetPkg);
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
                + (aiAssistOn && Config.isAiAssistTarget(targetPkg) ? "+assist" : "")
                + (healthAssistOn && Config.isHealthAssistTarget(targetPkg) ? "+health" : "")
                + (nowSuiteOn && Config.isNowSuiteTarget(targetPkg) ? "+now" : "")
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
