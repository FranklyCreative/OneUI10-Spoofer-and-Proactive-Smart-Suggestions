package uk.localresearch.oneuimodule2;

import android.app.AndroidAppHelper;
import android.app.Application;
import android.view.Menu;
import android.view.MenuItem;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/** Gallery 16.0.00.47 keeps both native commands but hides the selection-bar entries. */
final class GalleryMenuHooks {
    private static final String ROOT = "com.samsung.android.gallery.";
    private static volatile Boolean supportedBuild;
    private GalleryMenuHooks() {}

    private static boolean supported() {
        Boolean cached = supportedBuild;
        if (cached != null) return cached;
        Application app = AndroidAppHelper.currentApplication();
        if (app == null) return false;
        try {
            String pkg = app.getPackageName();
            long build = app.getPackageManager().getPackageInfo(pkg, 0).getLongVersionCode();
            supportedBuild = GalleryMenuPolicy.supported(pkg, build);
            return supportedBuild;
        } catch (Exception ignored) {
            return false;
        }
    }

    static String install(ClassLoader loader) {
        try {
            Class<?> flags = Class.forName(ROOT + "support.utils.Features", false, loader);
            Method enabled = flags.getDeclaredMethod("isEnabled", flags);
            if (!flags.isEnum() || !Modifier.isStatic(enabled.getModifiers())
                    || enabled.getReturnType() != boolean.class) return "unknown flag API";
            enabled.setAccessible(true);
            // Let Gallery run its own country, selection, media and service checks.
            XposedBridge.hookMethod(enabled, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    if (param.hasThrowable() || !Boolean.FALSE.equals(param.getResult())) return;
                    Object flag = param.args[0];
                    if (flag instanceof Enum<?> && GalleryMenuPolicy.isVideoMenu(((Enum<?>) flag).name())
                            && supported()) param.setResult(true);
                }
            });
            try {
                installShorts(loader, flags, enabled);
                return "selection bar registered";
            } catch (Throwable unavailable) {
                return "Gen video only";
            }
        } catch (Throwable unavailable) {
            return "unavailable";
        }
    }

    private static void installShorts(ClassLoader loader, Class<?> flags, Method enabled)
            throws ReflectiveOperationException {
        Class<?> updater = Class.forName(ROOT + "app.ui.list.abstraction.ListMenuUpdater", false, loader);
        Method update = updater.getDeclaredMethod("updateShortsMenu", Menu.class);
        Class<?> support = Class.forName(ROOT + "module.abstraction.ShortsSupportPreference", false, loader);
        Method allowed = support.getDeclaredMethod("isSupported");
        if (!Modifier.isStatic(allowed.getModifiers()) || allowed.getReturnType() != boolean.class
                || update.getReturnType() != void.class) throw new NoSuchMethodException();
        allowed.setAccessible(true);
        java.lang.reflect.Field shorts = flags.getDeclaredField("SUPPORT_SHORTS");
        shorts.setAccessible(true);
        Class<?> ids = Class.forName(ROOT + "R$id", false, loader);
        int actionId = XposedHelpers.getStaticIntField(ids, "action_shorts");
        int hintId = XposedHelpers.getStaticIntField(ids, "action_shorts_dim");
        if (actionId == 0 || hintId == 0 || actionId == hintId) throw new NoSuchFieldException();
        XposedBridge.hookMethod(update, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam param) {
                if (param.hasThrowable() || !(param.args[0] instanceof Menu) || !supported()) return;
                try {
                    Menu menu = (Menu) param.args[0];
                    MenuItem action = menu.findItem(actionId);
                    MenuItem hint = menu.findItem(hintId);
                    if (action == null || hint == null || action.isVisible() || hint.isVisible()) return;
                    Object delegate = XposedHelpers.getObjectField(param.thisObject, "mInterface");
                    int count = (Integer) XposedHelpers.callMethod(delegate, "getSelectedItemCount");
                    GalleryMenuPolicy.Shorts choice = GalleryMenuPolicy.shorts(
                            Boolean.TRUE.equals(enabled.invoke(null, shorts.get(null))),
                            Boolean.TRUE.equals(allowed.invoke(null)), count);
                    if (choice == GalleryMenuPolicy.Shorts.ACTION) action.setVisible(true);
                    if (choice == GalleryMenuPolicy.Shorts.HINT) hint.setVisible(true);
                } catch (Throwable ignored) {
                    // Leave Gallery's original result alone when the native contract differs.
                }
            }
        });
    }
}
