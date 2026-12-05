package uk.localresearch.oneuimodule2;

import android.util.Log;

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

    private String pkg = "?";
    private boolean verbose;
    private final Map<String, String> overrides = new HashMap<>();
    private final Map<String, AtomicInteger> hits = new ConcurrentHashMap<>();

    private void log(String msg) {
        String line = "[" + Config.TAG + "] " + pkg + ": " + msg;
        try { XposedBridge.log(line); } catch (Throwable ignored) {}
        try { Log.i(Config.TAG, pkg + ": " + msg); } catch (Throwable ignored) {}
    }

    private void hit(String what, Object from, Object to) {
        if (!verbose) return;
        int c = hits.computeIfAbsent(what, k -> new AtomicInteger()).incrementAndGet();
        if (c <= VERBOSE_HITS_PER_KEY) {
            log("read " + what + ": " + from + " -> " + to + (c == VERBOSE_HITS_PER_KEY ? " (further hits not logged)" : ""));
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

            boolean effectiveModelOn = modelOn && !Config.shouldSkipModelSpoof(lp.packageName);
            boolean skipVersionSpoof = Config.shouldSkipVersionSpoof(lp.packageName);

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

            // 5b. Samsung SemFloatingFeature AI version (20271), native AI enable flag, Photo Assist / Object Eraser, and Writing / Transcript Assist
            boolean hookFf = aiVersionOn
                    || (objectEraserOn && Config.isObjectEraserTarget(lp.packageName))
                    || (aiAssistOn && Config.isAiAssistTarget(lp.packageName));
            status.append("; floating AI ").append(
                    hookFf ? hookFloatingFeature(cl, aiVersion, aiVersionOn, objectEraserOn, aiAssistOn, lp.packageName) : "off");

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
        } catch (Throwable t) {
            log("setup failed, app left untouched: " + t);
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
                    if (param.args == null || param.args.length == 0 || !(param.args[0] instanceof String)) return;
                    String key = (String) param.args[0];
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
                                       final boolean aiAssistOn, final String targetPkg) {
        int n = 0;
        XC_MethodHook h = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    if (param.args == null || param.args.length == 0 || !(param.args[0] instanceof String)) return;
                    String key = (String) param.args[0];
                    String name = param.method.getName();
                    Object out = Config.resolveFloatingFeature(name, key, aiVersion, aiVersionOn, objectEraserOn, aiAssistOn, targetPkg);
                    if (out == null) return;
                    hit("SemFloatingFeature." + name + "(" + key + ")", param.getResult(), out);
                    param.setResult(out);
                } catch (Throwable ignored) {
                    // leave the real value in place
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
                + (aiAssistOn && Config.isAiAssistTarget(targetPkg) ? "+assist" : "");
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
