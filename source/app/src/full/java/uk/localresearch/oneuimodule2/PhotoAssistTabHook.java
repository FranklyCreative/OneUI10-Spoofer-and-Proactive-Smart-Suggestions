package uk.localresearch.oneuimodule2;

import android.app.Activity;
import android.content.Intent;
import android.view.View;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

/** Restore the editor's own tab. Do not intercept any generation or service calls. */
final class PhotoAssistTabHook {
    private static final String TAB_BAR = GalleryMenuPolicy.EDITOR
            + ".spe.controller.states.adjustment.modeList.PhotoAssistMainTab";
    private PhotoAssistTabHook() {}

    static String install(ClassLoader loader) {
        try {
            Class<?> bar = Class.forName(TAB_BAR, false, loader);
            Method hidden = bar.getDeclaredMethod("d", int.class);
            if (!View.class.isAssignableFrom(bar) || Modifier.isStatic(hidden.getModifiers())
                    || hidden.getReturnType() != boolean.class) return "unexpected tab layout";
            XposedBridge.hookMethod(hidden, new XC_MethodHook() {
                private volatile Boolean supported;

                @Override protected void afterHookedMethod(MethodHookParam param) {
                    if (param.hasThrowable() || !Boolean.TRUE.equals(param.getResult())
                            || !Integer.valueOf(GalleryMenuPolicy.VIDEO_TAB).equals(param.args[0])) return;
                    try {
                        View view = (View) param.thisObject;
                        if (!(view.getContext() instanceof Activity)) return;
                        Activity editor = (Activity) view.getContext();
                        if (!GalleryMenuPolicy.EDITOR_ACTIVITY.equals(editor.getClass().getName())) return;
                        if (supported == null) {
                            android.content.pm.PackageInfo pkg = editor.getPackageManager()
                                    .getPackageInfo(editor.getPackageName(), 0);
                            supported = GalleryMenuPolicy.supportsEditor(pkg.packageName,
                                    pkg.getLongVersionCode(), pkg.versionName);
                        }
                        Intent intent = editor.getIntent();
                        if (!supported || intent == null) return;
                        // The editor excludes collage sessions even when the feature is native.
                        if (GalleryMenuPolicy.showVideoTab((Integer) param.args[0],
                                intent.getStringExtra("service"))) param.setResult(false);
                    } catch (Throwable ignored) {
                        // Unknown editor contexts retain Samsung's original result.
                    }
                }
            });
            return "tab registered";
        } catch (Throwable unavailable) {
            return "tab unavailable";
        }
    }
}
