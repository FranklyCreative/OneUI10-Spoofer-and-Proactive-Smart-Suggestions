package uk.localresearch.oneuimodule2;

import android.app.AndroidAppHelper;
import android.app.Application;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/** Only expose Samsung's own resolution-aware option. Never replace a camera stream, LUT or frame callback. */
final class PortraitCinema {
    private PortraitCinema() {}

    static String install(ClassLoader loader) {
        try {
            Class<?> flags = Class.forName("z7.d", false, loader);
            Class<?> features = Class.forName("z7.h", false, loader);
            Class<?> presenter = Class.forName("wh.u", false, loader);
            Method query = features.getDeclaredMethod("L", flags);
            if (!flags.isEnum() || query.getReturnType() != boolean.class
                    || !Modifier.isStatic(query.getModifiers())
                    || presenter.getDeclaredMethod("G2").getReturnType() != boolean.class
                    || flags.getDeclaredField(BetaSupport.LOOK).getType() != flags) return "unrecognised camera";
            XposedBridge.hookMethod(query, new XC_MethodHook() {
                private volatile Boolean allow;

                @Override protected void afterHookedMethod(MethodHookParam param) {
                    if (param.hasThrowable() || !Boolean.FALSE.equals(param.getResult())
                            || !(param.args[0] instanceof Enum<?>)) return;
                    String name = ((Enum<?>) param.args[0]).name();
                    if (!BetaSupport.LOOK.equals(name)) return;
                    try {
                        if (allow == null) {
                            Application app = AndroidAppHelper.currentApplication();
                            if (app == null || !BetaSupport.CAMERA.equals(app.getPackageName())) return;
                            GalaxyLabsOverlapHelper.OverlapReport report = GalaxyLabsOverlapHelper.detect(app);
                            allow = BetaSupport.allowCinema(BetaSupport.matched(app), !report.cameraFree(), name);
                        }
                        if (allow) param.setResult(true);
                    } catch (Throwable unsupported) {
                        allow = false;
                    }
                }
            });
            return "native portrait control registered";
        } catch (Throwable unsupported) {
            return "camera contract unavailable";
        }
    }
}
