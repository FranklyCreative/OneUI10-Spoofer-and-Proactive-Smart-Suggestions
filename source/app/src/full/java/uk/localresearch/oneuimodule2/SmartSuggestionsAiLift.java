package uk.localresearch.oneuimodule2;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Lifts {@code SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION} to at least 20271 and
 * {@code SEC_FLOATING_FEATURE_FRAMEWORK_CONFIG_NOW_NUDGE_VERSION} to at least 3
 * inside {@code com.samsung.android.smartsuggestions} only.
 */
final class SmartSuggestionsAiLift {
    static final String TARGET = "com.samsung.android.smartsuggestions";
    static final int MIN_NOW_NUDGE_VERSION = 3;

    private SmartSuggestionsAiLift() {}

    static boolean shouldLift(String pkg, boolean nowSuiteOn, boolean proactiveOn) {
        return TARGET.equals(pkg) && (nowSuiteOn || proactiveOn);
    }

    static Object resolveAiVersion(String methodName, String key, Object realResult, int minVersion) {
        if (methodName == null || key == null) return null;
        if (Config.FF_FRAMEWORK_NOW_NUDGE.equals(key)) {
            int current = parse(realResult);
            int lifted = current < MIN_NOW_NUDGE_VERSION ? MIN_NOW_NUDGE_VERSION : current;
            if ("getInt".equals(methodName)) return Integer.valueOf(lifted);
            if ("getString".equals(methodName)) return String.valueOf(lifted);
            return null;
        }
        if (!Config.FF_AI_VERSION.equals(key) && !Config.FF_FRAMEWORK_AI_VERSION.equals(key)) return null;
        int floor = minVersion < Config.D_AI_VERSION ? Config.D_AI_VERSION : minVersion;
        int current = parse(realResult);
        int lifted = current < floor ? floor : current;
        if ("getInt".equals(methodName)) return Integer.valueOf(lifted);
        if ("getString".equals(methodName)) return String.valueOf(lifted);
        return null;
    }

    static String install(ClassLoader cl, final int minVersion) {
        int n = 0;
        XC_MethodHook hook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    if (param == null || param.hasThrowable() || param.method == null) return;
                    if (param.args == null || param.args.length < 1 || !(param.args[0] instanceof String)) return;
                    Object out = resolveAiVersion(param.method.getName(), (String) param.args[0],
                            param.getResult(), minVersion);
                    if (out != null) param.setResult(out);
                } catch (Throwable ignored) {}
            }
        };
        for (String clsName : new String[]{
                "com.samsung.android.feature.SemFloatingFeature",
                "com.samsung.android.feature.FloatingFeature"}) {
            Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
            if (cls == null) continue;
            for (String m : new String[]{"getInt", "getString"}) {
                try { n += XposedBridge.hookAllMethods(cls, m, hook).size(); } catch (Throwable ignored) {}
            }
        }
        return n > 0 ? "OK (" + n + ")" : "absent";
    }

    private static int parse(Object realResult) {
        if (realResult instanceof Integer) return ((Integer) realResult).intValue();
        if (realResult instanceof String) {
            try { return Integer.parseInt(((String) realResult).trim()); } catch (NumberFormatException ignored) {}
        }
        return 0;
    }
}
