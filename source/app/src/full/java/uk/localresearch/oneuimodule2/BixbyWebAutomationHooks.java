package uk.localresearch.oneuimodule2;

import android.util.Log;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Opt-in Bixby web automation client-mode report. Hooks only
 * {@code com.samsung.android.bixby.agent}. Samsung's server still decides
 * whether a web task starts. Failures are logged and skipped.
 */
final class BixbyWebAutomationHooks {
    private static final String TAG = "OneUI10BixbyWeb";
    static final String TARGET = "com.samsung.android.bixby.agent";
    static final String DEVICE_CONTEXT =
            "com.samsung.android.bixby.agent.context.device.MobileDeviceContext";
    private static final ThreadLocal<Boolean> REENTER = new ThreadLocal<Boolean>();

    private BixbyWebAutomationHooks() {}

    static String install(ClassLoader cl) {
        if (cl == null) return "skipped";
        try {
            Class<?> ctx = XposedHelpers.findClassIfExists(DEVICE_CONTEXT, cl);
            if (ctx == null) {
                Log.w(TAG, "MobileDeviceContext absent; skipping web automation hook");
                return "absent";
            }
            int n = 0;
            n += hookUpdate(ctx);
            n += hookSetter(ctx);
            n += hookTaskUpdate(ctx);
            n += hookTaskSetter(ctx);
            return n > 0 ? "OK (" + n + ")" : "no methods";
        } catch (Throwable t) {
            Log.w(TAG, "web automation hook skipped: " + t.getClass().getSimpleName());
            return "skipped (" + t.getClass().getSimpleName() + ")";
        }
    }

    private static int hookUpdate(Class<?> ctx) {
        try {
            return XposedBridge.hookAllMethods(ctx, "updateWebAutomationMode", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        forceAllowed(param.thisObject);
                    } catch (Throwable ignored) {}
                }
            }).size();
        } catch (Throwable t) {
            Log.w(TAG, "updateWebAutomationMode skipped: " + t.getClass().getSimpleName());
            return 0;
        }
    }

    private static int hookSetter(Class<?> ctx) {
        try {
            return XposedBridge.hookAllMethods(ctx, "setWebAutomationMode", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        if (param.args != null && param.args.length >= 1
                                && (param.args[0] == null || param.args[0] instanceof String)) {
                            param.args[0] = ProactiveSuggestionExtractor.allowedWebAutomationMode();
                        }
                    } catch (Throwable ignored) {}
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        forceAllowed(param.thisObject);
                    } catch (Throwable ignored) {}
                }
            }).size();
        } catch (Throwable t) {
            Log.w(TAG, "setWebAutomationMode skipped: " + t.getClass().getSimpleName());
            return 0;
        }
    }

    static void forceAllowed(Object deviceContext) {
        if (deviceContext == null) return;
        if (Boolean.TRUE.equals(REENTER.get())) return;
        String allowed = ProactiveSuggestionExtractor.allowedWebAutomationMode();
        REENTER.set(Boolean.TRUE);
        try {
            XposedHelpers.callMethod(deviceContext, "setWebAutomationMode", allowed);
            return;
        } catch (Throwable ignored) {
        } finally {
            REENTER.remove();
        }
        String[] fields = {"webAutomationMode", "mWebAutomationMode", "automationMode"};
        for (String field : fields) {
            try {
                XposedHelpers.setObjectField(deviceContext, field, allowed);
                return;
            } catch (Throwable ignored) {}
        }
    }

    private static int hookTaskUpdate(Class<?> ctx) {
        try {
            return XposedBridge.hookAllMethods(ctx, "updateTaskAutomationMode", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        forceTaskAllowed(param.thisObject);
                    } catch (Throwable ignored) {}
                }
            }).size();
        } catch (Throwable t) {
            Log.w(TAG, "updateTaskAutomationMode skipped: " + t.getClass().getSimpleName());
            return 0;
        }
    }

    private static int hookTaskSetter(Class<?> ctx) {
        try {
            return XposedBridge.hookAllMethods(ctx, "setTaskAutomationMode", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        if (param.args != null && param.args.length >= 1
                                && (param.args[0] == null || param.args[0] instanceof String)) {
                            param.args[0] = ProactiveSuggestionExtractor.allowedWebAutomationMode();
                        }
                    } catch (Throwable ignored) {}
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        forceTaskAllowed(param.thisObject);
                    } catch (Throwable ignored) {}
                }
            }).size();
        } catch (Throwable t) {
            Log.w(TAG, "setTaskAutomationMode skipped: " + t.getClass().getSimpleName());
            return 0;
        }
    }

    static void forceTaskAllowed(Object deviceContext) {
        if (deviceContext == null) return;
        if (Boolean.TRUE.equals(REENTER.get())) return;
        String allowed = ProactiveSuggestionExtractor.allowedWebAutomationMode();
        REENTER.set(Boolean.TRUE);
        try {
            XposedHelpers.callMethod(deviceContext, "setTaskAutomationMode", allowed);
            return;
        } catch (Throwable ignored) {
        } finally {
            REENTER.remove();
        }
        String[] fields = {"taskAutomationMode", "mTaskAutomationMode"};
        for (String field : fields) {
            try {
                XposedHelpers.setObjectField(deviceContext, field, allowed);
                return;
            } catch (Throwable ignored) {}
        }
    }
}
