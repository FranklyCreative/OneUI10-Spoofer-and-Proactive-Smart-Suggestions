package uk.localresearch.oneuimodule2;

import android.app.AndroidAppHelper;
import android.app.Application;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/** Opt-in Photo mode UI only. Samsung still decides whether it can detect and blur a subject. */
final class PhotoPortrait {
    private PhotoPortrait() {}

    private static boolean supported(Application app, ClassLoader loader, String name)
            throws ReflectiveOperationException {
        if (!BetaSupport.CAMERA.equals(app.getPackageName()) || !BetaSupport.matched(app)) return false;
        Class<?> ff = Class.forName("com.samsung.android.feature.SemFloatingFeature", false, loader);
        Object service = ff.getMethod("getInstance").invoke(null);
        int version = (Integer) ff.getMethod("getInt", String.class).invoke(service, Config.FF_AI_VERSION);
        boolean nativeOption = (Boolean) ff.getMethod("getBoolean", String.class)
                .invoke(service, "SEC_FLOATING_FEATURE_CAMERA_SUPPORT_AUTO_PORTRAIT");
        // Leave existing firmware and Galaxy Labs' XML-enabled portrait path in charge.
        return BetaSupport.allowPhotoPortrait(true, version, nativeOption, name);
    }

    static String install(ClassLoader loader) {
        try {
            Class<?> flags = Class.forName("z7.d", false, loader);
            Class<?> values = Class.forName("z7.h", false, loader);
            Class.forName("com.sec.android.app.camera.shootingmode.photo.autoportrait.AutoPortraitView", false, loader);
            Class.forName("com.samsung.android.camera.core2.maker.FrontAutoPortraitPhotoMaker", false, loader);
            Class.forName("com.samsung.android.camera.core2.maker.RearAutoPortraitPhotoMaker", false, loader);
            Method query = values.getDeclaredMethod("L", flags);
            if (!flags.isEnum() || !Modifier.isStatic(query.getModifiers()) || query.getReturnType() != boolean.class
                    || flags.getDeclaredField(BetaSupport.AUTO_PORTRAIT).getType() != flags) {
                return "unrecognised Camera build";
            }
            XposedBridge.hookMethod(query, new XC_MethodHook() {
                private volatile Boolean allowed;

                @Override protected void afterHookedMethod(MethodHookParam param) {
                    if (param.hasThrowable() || !Boolean.FALSE.equals(param.getResult())
                            || !(param.args[0] instanceof Enum<?>)) return;
                    String flag = ((Enum<?>) param.args[0]).name();
                    if (!BetaSupport.AUTO_PORTRAIT.equals(flag)) return;
                    try {
                        if (allowed == null) {
                            Application app = AndroidAppHelper.currentApplication();
                            if (app == null) return;
                            allowed = supported(app, loader, flag);
                        }
                        if (allowed) param.setResult(true);
                    } catch (Throwable unsupported) {
                        allowed = false;
                    }
                }
            });
            return "Auto portrait check registered";
        } catch (Throwable unsupported) {
            return "Auto portrait unavailable";
        }
    }
}
