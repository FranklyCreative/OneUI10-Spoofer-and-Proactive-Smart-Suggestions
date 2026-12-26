package uk.localresearch.oneuimodule2;

import android.app.Application;
import android.app.Instrumentation;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.util.Log;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicBoolean;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Opt-in Bixby browser bridge. Hooks only {@code com.samsung.android.bixby.agent}.
 * Obfuscated targets are for Bixby 5.0.20.14 and skip cleanly when signatures differ.
 * Never overrides a live platform sdevicecontrol extension. Never fakes Samsung Internet
 * consent unless the separate consent spoof is on. Does not duplicate
 * {@link BixbyWebAutomationHooks} web-automation mode methods.
 */
final class BixbyBrowserBridgeHooks {
    private static final String TAG = "OneUI10BixbyBridge";
    static final String TARGET = BixbyBridgePolicy.TARGET;
    private static final AtomicBoolean TRIGGER_REGISTERED = new AtomicBoolean(false);

    private BixbyBrowserBridgeHooks() {}

    static String install(ClassLoader cl, boolean permissionSpoof, boolean oneUiSpoof,
                          boolean marketSpoof, boolean consentSpoof, boolean triggerOn,
                          boolean verbose) {
        if (cl == null) return "skipped";
        int n = 0;
        n += hookPlatformFallback(cl, verbose);
        n += hookAvailability(cl, permissionSpoof);
        if (permissionSpoof) n += hookPermissionChecks(cl);
        if (oneUiSpoof) n += hookOneUi95000(cl);
        if (marketSpoof) n += hookMarketName(cl);
        n += hookConsent(cl, consentSpoof);
        n += hookDeviceContextCreated(cl, oneUiSpoof, marketSpoof);
        n += hookObfuscated502014(cl, verbose);
        if (triggerOn) n += hookLockedTrigger(cl, verbose);
        if (n == 0) {
            Log.w(TAG, "Bixby 5.0.20.14 bridge targets did not match; leaving Bixby unchanged");
            return "absent";
        }
        return "OK (" + n + ")";
    }

    private static int hookPlatformFallback(ClassLoader cl, final boolean verbose) {
        int hooked = 0;
        String[] names = {
                "com.samsung.android.libraries.sdevicecontrol.SDeviceControlCompat",
                "com.samsung.android.bixby.agent.sdk.SDeviceControlCompat",
                "com.samsung.android.sdk.sdevicecontrol.SDeviceControlCompat",
                "SDeviceControlCompat"
        };
        for (String name : names) {
            Class<?> cls = XposedHelpers.findClassIfExists(name, cl);
            if (cls == null) continue;
            try {
                hooked += XposedBridge.hookAllMethods(cls, "getExtensions", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            Object real = param.getResult();
                            if (!BixbyBridgePolicy.shouldFallbackPlatform(real)) {
                                if (verbose) Log.i(TAG, "platform sdevicecontrol present; stub fallback unused");
                                return;
                            }
                            Object stub = newMirrorBridge(param.thisObject, cl);
                            if (stub != null) param.setResult(stub);
                        } catch (Throwable ignored) {}
                    }
                }).size();
            } catch (Throwable t) {
                Log.w(TAG, "getExtensions skipped: " + t.getClass().getSimpleName());
            }
        }
        return hooked;
    }

    private static Object newMirrorBridge(Object owner, ClassLoader cl) {
        try {
            Class<?> iface = null;
            if (owner != null) {
                for (Method m : owner.getClass().getMethods()) {
                    if ("getExtensions".equals(m.getName()) && m.getParameterTypes().length == 0
                            && m.getReturnType() != Void.TYPE && m.getReturnType().isInterface()) {
                        iface = m.getReturnType();
                        break;
                    }
                }
            }
            if (iface == null) {
                iface = XposedHelpers.findClassIfExists(
                        "com.samsung.android.libraries.sdevicecontrol.SDeviceControlExtensions", cl);
            }
            if (iface == null) {
                iface = XposedHelpers.findClassIfExists(
                        "com.samsung.android.sdk.sdevicecontrol.SDeviceControl", cl);
            }
            if (iface == null || !iface.isInterface()) return null;
            final Class<?> type = iface;
            return Proxy.newProxyInstance(cl, new Class<?>[]{type}, new InvocationHandler() {
                @Override
                public Object invoke(Object proxy, Method method, Object[] args) {
                    Class<?> ret = method.getReturnType();
                    if (ret == Boolean.TYPE) return Boolean.FALSE;
                    if (ret == Integer.TYPE) return 0;
                    if (ret == Long.TYPE) return 0L;
                    return null;
                }
            });
        } catch (Throwable t) {
            Log.w(TAG, "MirrorBridge stub skipped: " + t.getClass().getSimpleName());
            return null;
        }
    }

    private static int hookAvailability(ClassLoader cl, final boolean permissionSpoof) {
        if (!permissionSpoof) return 0;
        String[] names = {
                "com.samsung.android.agentcore.sdk.automation.AutomationAgentSdk$Companion",
                "com.samsung.android.bixby.agent.sdk.AutomationAgentSdk$Companion",
                "AutomationAgentSdk$Companion"
        };
        int hooked = 0;
        for (String name : names) {
            Class<?> cls = XposedHelpers.findClassIfExists(name, cl);
            if (cls == null) continue;
            try {
                hooked += XposedBridge.hookAllMethods(cls, "isSDeviceControlAvailable", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            if (param.args != null && param.args.length == 1
                                    && param.args[0] instanceof Context) {
                                param.setResult(Boolean.TRUE);
                            }
                        } catch (Throwable ignored) {}
                    }
                }).size();
            } catch (Throwable t) {
                Log.w(TAG, "isSDeviceControlAvailable skipped: " + t.getClass().getSimpleName());
            }
        }
        return hooked;
    }

    private static int hookPermissionChecks(ClassLoader cl) {
        int hooked = 0;
        XC_MethodHook permHook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    if (param.args == null || param.args.length < 1) return;
                    if (!(param.args[0] instanceof String)) return;
                    if (BixbyBridgePolicy.shouldSpoofSdevicePermission(
                            true, true, (String) param.args[0])) {
                        param.setResult(0); // PackageManager.PERMISSION_GRANTED
                    }
                } catch (Throwable ignored) {}
            }
        };
        for (String clsName : new String[]{"android.app.ContextImpl", "android.content.ContextWrapper"}) {
            Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
            if (cls == null) continue;
            for (String m : new String[]{"checkSelfPermission", "checkPermission"}) {
                try { hooked += XposedBridge.hookAllMethods(cls, m, permHook).size(); }
                catch (Throwable ignored) {}
            }
        }
        return hooked;
    }

    private static int hookOneUi95000(ClassLoader cl) {
        int hooked = 0;
        for (String clsName : new String[]{
                "com.samsung.android.bixby.agent.vendor.sec.n",
                "vendor.sec.n"}) {
            Class<?> vendor = XposedHelpers.findClassIfExists(clsName, cl);
            if (vendor == null) continue;
            try {
                hooked += XposedBridge.hookAllMethods(vendor, "Y", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            if (param.args == null || param.args.length == 0) {
                                param.setResult(BixbyBridgePolicy.ONEUI_95000);
                            }
                        } catch (Throwable ignored) {}
                    }
                }).size();
            } catch (Throwable ignored) {}
        }
        XC_MethodHook propHook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    if (param.args == null || param.args.length < 1) return;
                    if (!"ro.build.version.oneui".equals(param.args[0])) return;
                    String method = param.method.getName();
                    if ("getInt".equals(method)) {
                        param.setResult(BixbyBridgePolicy.ONEUI_95000);
                    } else if ("get".equals(method)) {
                        param.setResult(String.valueOf(BixbyBridgePolicy.ONEUI_95000));
                    }
                } catch (Throwable ignored) {}
            }
        };
        for (String clsName : new String[]{
                "android.os.SemSystemProperties",
                "com.samsung.android.os.SemSystemProperties"}) {
            Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
            if (cls == null) continue;
            for (String m : new String[]{"get", "getInt"}) {
                try { hooked += XposedBridge.hookAllMethods(cls, m, propHook).size(); }
                catch (Throwable ignored) {}
            }
        }
        return hooked;
    }

    private static int hookMarketName(ClassLoader cl) {
        int hooked = 0;
        for (String clsName : new String[]{
                "com.samsung.android.bixby.agent.vendor.sec.e",
                "vendor.sec.e"}) {
            Class<?> vendor = XposedHelpers.findClassIfExists(clsName, cl);
            if (vendor == null) continue;
            try {
                hooked += XposedBridge.hookAllMethods(vendor, "h0", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            if (param.args == null || param.args.length == 0) {
                                param.setResult(BixbyBridgePolicy.MARKET_S27);
                            }
                        } catch (Throwable ignored) {}
                    }
                }).size();
            } catch (Throwable ignored) {}
        }
        return hooked;
    }

    private static int hookConsent(ClassLoader cl, final boolean consentSpoof) {
        int hooked = 0;
        String[] mapOwners = {
                "com.samsung.android.libraries.sdevicecontrol.extensions.impl.SDeviceControlExtensionsImpl",
                "com.samsung.android.agentcore.sdk.automation.AutomationAgentSdk",
                "com.samsung.android.bixby.agent.sdk.AutomationAgentSdk",
                "com.samsung.android.bixby.agent.automation.ConsentManager"
        };
        for (String name : mapOwners) {
            Class<?> cls = XposedHelpers.findClassIfExists(name, cl);
            if (cls == null) continue;
            try {
                hooked += XposedBridge.hookAllMethods(cls, "getConsentStates", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            if (!consentSpoof) return; // keep consent honest
                            Object result = param.getResult();
                            if (!(result instanceof java.util.Map)) return;
                            @SuppressWarnings("unchecked")
                            java.util.Map<Object, Object> map = (java.util.Map<Object, Object>) result;
                            map.put(BixbyBridgePolicy.SBROWSER, BixbyBridgePolicy.CONSENT_ALLOWED);
                        } catch (Throwable ignored) {}
                    }
                }).size();
            } catch (Throwable ignored) {}
            try {
                hooked += XposedBridge.hookAllMethods(cls, "getConsentStateForTarget", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            if (!consentSpoof || param.args == null) return;
                            for (Object arg : param.args) {
                                if (BixbyBridgePolicy.SBROWSER.equals(arg)) {
                                    param.setResult(BixbyBridgePolicy.CONSENT_ALLOWED);
                                    return;
                                }
                            }
                        } catch (Throwable ignored) {}
                    }
                }).size();
            } catch (Throwable ignored) {}
            try {
                hooked += XposedBridge.hookAllMethods(cls, "isSDeviceControlAutomationConsentAllowed",
                        new XC_MethodHook() {
                            @Override
                            protected void afterHookedMethod(MethodHookParam param) {
                                try {
                                    if (!consentSpoof || param.args == null) return;
                                    for (Object arg : param.args) {
                                        if (arg instanceof java.util.Collection
                                                && ((java.util.Collection<?>) arg).contains(BixbyBridgePolicy.SBROWSER)) {
                                            param.setResult(Boolean.TRUE);
                                            return;
                                        }
                                    }
                                } catch (Throwable ignored) {}
                            }
                        }).size();
            } catch (Throwable ignored) {}
        }
        return hooked;
    }

    private static int hookDeviceContextCreated(ClassLoader cl, final boolean oneUiSpoof,
                                                final boolean marketSpoof) {
        Class<?> ctx = XposedHelpers.findClassIfExists(BixbyWebAutomationHooks.DEVICE_CONTEXT, cl);
        if (ctx == null) return 0;
        try {
            return XposedBridge.hookAllMethods(ctx, "updateJustAfterCreated", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        if (oneUiSpoof) {
                            trySet(param.thisObject, "oneUiVersion", BixbyBridgePolicy.ONEUI_95000);
                        }
                        if (marketSpoof) {
                            trySet(param.thisObject, "modelBrandName", BixbyBridgePolicy.MARKET_S27);
                        }
                    } catch (Throwable ignored) {}
                }
            }).size();
        } catch (Throwable t) {
            return 0;
        }
    }

    private static void trySet(Object target, String field, Object value) {
        try { XposedHelpers.setObjectField(target, field, value); } catch (Throwable ignored) {}
        try { XposedHelpers.setIntField(target, field, value instanceof Integer ? (Integer) value : 0); }
        catch (Throwable ignored) {}
    }

    /**
     * Bixby 5.0.20.14 obfuscated targets. Each hook checks class and arity, then
     * leaves Bixby's own result unless a documented spoof toggle applies.
     */
    private static int hookObfuscated502014(ClassLoader cl, final boolean verbose) {
        int hooked = 0;
        hooked += hookNamed(cl, "lw.j", "a", 1, verbose);
        hooked += hookCtor(cl, "xc0.n0", verbose);
        hooked += hookNamed(cl, "cc0.c", "B", 6, verbose);
        hooked += hookNamed(cl, "t80.m", "a", 1, verbose);
        hooked += hookNamed(cl, "p21.a0", "I", 5, verbose);
        hooked += hookNamed(cl, "xc0.b0", "x", 4, verbose);
        return hooked;
    }

    private static int hookNamed(ClassLoader cl, String className, String method, int arity,
                                 final boolean verbose) {
        Class<?> cls = XposedHelpers.findClassIfExists(className, cl);
        if (cls == null) return 0;
        int hooked = 0;
        for (Method m : cls.getDeclaredMethods()) {
            if (!method.equals(m.getName())) continue;
            if (!BixbyBridgePolicy.signatureArityMatches(m.getParameterTypes().length, arity)) continue;
            try {
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (verbose) {
                            Log.i(TAG, "Bixby 5.0.20.14 hook " + className + "." + method);
                        }
                    }
                });
                hooked++;
            } catch (Throwable t) {
                Log.w(TAG, className + "." + method + " skipped: " + t.getClass().getSimpleName());
            }
        }
        return hooked;
    }

    private static int hookCtor(ClassLoader cl, String className, final boolean verbose) {
        Class<?> cls = XposedHelpers.findClassIfExists(className, cl);
        if (cls == null) return 0;
        int hooked = 0;
        try {
            hooked += XposedBridge.hookAllConstructors(cls, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (verbose) Log.i(TAG, "Bixby 5.0.20.14 ctor " + className);
                }
            }).size();
        } catch (Throwable t) {
            Log.w(TAG, className + " ctor skipped: " + t.getClass().getSimpleName());
        }
        return hooked;
    }

    private static int hookLockedTrigger(final ClassLoader cl, final boolean verbose) {
        try {
            XposedHelpers.findAndHookMethod(Instrumentation.class, "callApplicationOnCreate",
                    Application.class, new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                Application app = (Application) param.args[0];
                                registerLockedTrigger(app, verbose);
                            } catch (Throwable ignored) {}
                        }
                    });
            return 1;
        } catch (Throwable t) {
            Log.w(TAG, "WEB_AUTO_TRIGGER skipped: " + t.getClass().getSimpleName());
            return 0;
        }
    }

    private static void registerLockedTrigger(Application app, final boolean verbose) {
        if (app == null || !TARGET.equals(app.getPackageName())) return;
        if (!TRIGGER_REGISTERED.compareAndSet(false, true)) return;
        BroadcastReceiver r = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (verbose) Log.i(TAG, "locked WEB_AUTO_TRIGGER received");
            }
        };
        IntentFilter filter = new IntentFilter(BixbyBridgePolicy.ACTION_WEB_AUTO_TRIGGER);
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                app.registerReceiver(r, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                app.registerReceiver(r, filter);
            }
        } catch (Throwable t) {
            TRIGGER_REGISTERED.set(false);
            Log.w(TAG, "WEB_AUTO_TRIGGER register skipped: " + t.getClass().getSimpleName());
        }
    }
}
