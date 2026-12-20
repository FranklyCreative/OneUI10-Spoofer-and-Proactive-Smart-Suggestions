package uk.localresearch.oneuimodule2;

import android.app.AndroidAppHelper;
import android.app.Application;
import android.util.Log;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/** Camera 17.5.02.1 only. Works in the Camera process, leaving the camera XML and Camera Assistant alone. */
final class CameraVideoModes {
    private static final String TAG = "OneUiProCamera";
    private final boolean gate;
    private final boolean portrait;
    private volatile boolean registered;
    private volatile Boolean allowed;
    private boolean seenGate, seenPortrait, seenIndicator;

    private CameraVideoModes(boolean gate, boolean portrait) {
        this.gate = gate;
        this.portrait = portrait;
    }

    private static Method query(Class<?> owner, String method, Class<?> argument, Class<?> result)
            throws ReflectiveOperationException {
        Method m = owner.getDeclaredMethod(method, argument);
        if (!Modifier.isStatic(m.getModifiers()) || m.getReturnType() != result)
            throw new NoSuchMethodException(method);
        return m;
    }

    private static void checkEnum(Class<?> type, String field) throws ReflectiveOperationException {
        if (!type.isEnum() || !type.getDeclaredField(field).isEnumConstant()) throw new NoSuchFieldException(field);
    }

    private boolean supported() {
        if (!registered) return false;
        Boolean cached = allowed;
        if (cached != null) return cached;
        try {
            Application app = AndroidAppHelper.currentApplication();
            if (app == null) return false;
            allowed = BetaSupport.CAMERA.equals(app.getPackageName()) && BetaSupport.matched(app);
        } catch (Throwable unavailable) { allowed = false; }
        return allowed;
    }

    private static String key(XC_MethodHook.MethodHookParam p) {
        return !p.hasThrowable() && p.args != null && p.args.length == 1 && p.args[0] instanceof Enum<?>
                ? ((Enum<?>) p.args[0]).name() : "";
    }

    static String install(ClassLoader loader, boolean gate, boolean portrait) {
        if (!gate && !portrait) return "off";
        try {
            boolean useGate = gate && !GalaxyLabsOverlapHelper.shouldYieldInHook(
                    GalaxyLabsOverlapHelper.KEY_CAMERA_OPEN_GATE, BetaSupport.CAMERA);
            boolean usePortrait = portrait && !GalaxyLabsOverlapHelper.shouldYieldInHook(
                    GalaxyLabsOverlapHelper.KEY_PORTRAIT, BetaSupport.CAMERA)
                    && !GalaxyLabsOverlapHelper.shouldYieldInHook(GalaxyLabsOverlapHelper.KEY_CINEMA, BetaSupport.CAMERA);
            if (!useGate && !usePortrait) return "Galaxy Labs selected";
            CameraVideoModes modes = new CameraVideoModes(useGate, usePortrait);
            modes.register(loader);
            modes.registered = true;
            Log.i(TAG, "Camera profile checks registered. Open Gate=" + useGate + ", portrait 24=" + usePortrait);
            return "resolution settings registered";
        } catch (Throwable unsupported) {
            Log.i(TAG, "Camera profile unavailable: " + unsupported.getClass().getSimpleName());
            return "unrecognised Camera build";
        }
    }

    private void register(ClassLoader loader) throws ReflectiveOperationException {
        Class<?> features = Class.forName("z7.h", false, loader);
        Class<?> maps = Class.forName("z7.m", false, loader);
        Method profile = query(features, "J", maps, Map.class);
        if (portrait) {
            checkEnum(maps, CameraVideoOptions.FHD);
            checkEnum(maps, CameraVideoOptions.UHD);
            checkEnum(maps, CameraVideoOptions.FHD30);
            checkEnum(maps, CameraVideoOptions.UHD30);
        }
        if (gate) {
            checkEnum(maps, CameraVideoOptions.GATE);
            registerGate(loader, features);
        }
        XposedBridge.hookMethod(profile, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                String name = key(p);
                if (!CameraVideoOptions.relevant(name, gate, portrait) || !(p.getResult() instanceof Map)
                        || !supported()) return;
                Map<?, ?> result = (Map<?, ?>) p.getResult();
                Map<?, ?> updated = CameraVideoOptions.profile(name, result, gate, portrait);
                if (result != updated) p.setResult(updated);
                if (CameraVideoOptions.GATE.equals(name)) {
                    if (!seenGate) Log.i(TAG, "Rear 4:3 profile read, enabled=" + "true".equals(updated.get("value")));
                    seenGate = true;
                } else if (!CameraVideoOptions.standardPortrait(name) && !seenPortrait) {
                    seenPortrait = true;
                    Log.i(TAG, "Rear 24 fps profile read, portrait=" + String.valueOf(updated.get("supported-mode")).contains("portrait_video"));
                }
            }
        });
    }

    private void registerGate(ClassLoader loader, Class<?> features) throws ReflectiveOperationException {
        Class<?> flags = Class.forName("z7.d", false, loader);
        Class<?> strings = Class.forName("z7.o", false, loader);
        Class<?> resolution = Class.forName("dd.m2", false, loader);
        Class<?> selector = Class.forName("ui.d", false, loader);
        checkEnum(flags, CameraVideoOptions.ENABLE);
        checkEnum(strings, TorchFixHelper.OPEN_GATE_NORMAL_LENS);
        checkEnum(resolution, CameraVideoOptions.SIZE);
        Method available = query(features, "L", flags, boolean.class);
        Method lens = query(features, "I", strings, String.class);
        Method isGate = query(selector, "p1", resolution, boolean.class);
        XposedBridge.hookMethod(available, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                if (CameraVideoOptions.ENABLE.equals(key(p)) && supported()) {
                    if (!seenIndicator) Log.i(TAG, "Open Gate indicator requested");
                    seenIndicator = true;
                    p.setResult(true);
                }
            }
        });
        XposedBridge.hookMethod(lens, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                if (!TorchFixHelper.OPEN_GATE_NORMAL_LENS.equals(key(p)) || !supported()) return;
                if (p.getResult() == null || "".equals(p.getResult())) p.setResult(TorchFixHelper.OPEN_GATE_NORMAL_RES);
            }
        });
        XposedBridge.hookMethod(isGate, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) {
                if (CameraVideoOptions.SIZE.equals(key(p)) && supported()) p.setResult(true);
            }
        });
    }
}
