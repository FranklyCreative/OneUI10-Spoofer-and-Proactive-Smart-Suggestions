package uk.localresearch.oneuimodule2;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Opt-in Samsung call options that are normally limited by region. Each switch is independent of the app presets.
 * Only menu availability changes here: Samsung and Google still decide whether the service itself runs.
 */
final class CallGateHooks {
    /** CallSettingsMenuFeature in Samsung Phone 18.5. The name is obfuscated, so its shape is checked before use. */
    private static final String MENU = "a7.q";

    private CallGateHooks() {}

    /** Returns null when no call switch applies to this app. */
    static String install(ClassLoader cl, String pkg, Map<String, ?> prefs) {
        StringBuilder result = new StringBuilder();
        if (Config.CallGate.SCAM.applies(pkg, prefs)) {
            result.append("scam region ").append(scam(cl, pkg));
        }
        Set<String> menus = new HashSet<>();
        for (Config.CallGate gate : Config.CallGate.values()) {
            if (gate.menu != null && gate.applies(pkg, prefs)) menus.add(gate.menu);
        }
        if (!menus.isEmpty()) {
            if (result.length() > 0) result.append("; ");
            result.append("call menus ").append(menus(cl, menus));
        }
        return result.length() == 0 ? null : result.toString();
    }

    private static String scam(ClassLoader cl, String pkg) {
        try {
            Class<?> csc = XposedHelpers.findClassIfExists("com.samsung.android.feature.SemCscFeature", cl);
            if (csc == null) return "absent";
            int count = XposedBridge.hookAllMethods(csc, "getString", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    if (param.hasThrowable() || param.args == null || param.args.length == 0
                            || !(param.args[0] instanceof String)) return;
                    Object real = param.getResult();
                    Locale locale = Locale.getDefault();
                    String value = Config.resolveScamSolution(pkg, (String) param.args[0],
                            real instanceof String ? (String) real : null,
                            locale.getLanguage(), locale.getCountry());
                    if (value != null) param.setResult(value);
                }
            }).size();
            return count > 0 ? "OK" : "absent";
        } catch (Throwable t) {
            return "skipped (" + t.getClass().getSimpleName() + ")";
        }
    }

    /** Both modules may set the same TRUE result, so there is no need to yield to Galaxy Labs here. */
    private static String menus(ClassLoader cl, Set<String> wanted) {
        try {
            Class<?> owner = XposedHelpers.findClassIfExists(MENU, cl);
            if (owner == null || !owner.isEnum()) return "not supported by this Samsung Phone version";
            Set<String> names = new HashSet<>();
            for (Object constant : owner.getEnumConstants()) names.add(((Enum<?>) constant).name());
            if (!names.containsAll(wanted)) return "not supported by this Samsung Phone version";
            // The saved greeting has its own region check, used by backups and by apps reading Call settings.
            // The voicemail greeting type follows its parent, so it needs nothing extra.
            String content = Config.CallGate.GREETING.menu + "_CONTENT";
            if (wanted.contains(Config.CallGate.GREETING.menu) && names.contains(content)) wanted.add(content);
            Method check = null;
            for (Method method : owner.getDeclaredMethods()) {
                Class<?>[] args = method.getParameterTypes();
                if (method.getReturnType() != boolean.class || Modifier.isStatic(method.getModifiers())
                        || args.length != 1 || args[0] != String.class) continue;
                if (check != null) return "ambiguous menu check";
                check = method;
            }
            if (check == null) return "menu check missing";
            XposedBridge.hookMethod(check, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    if (!param.hasThrowable() && param.thisObject instanceof Enum
                            && wanted.contains(((Enum<?>) param.thisObject).name())) param.setResult(Boolean.TRUE);
                }
            });
            return "OK (" + wanted.size() + ")";
        } catch (Throwable t) {
            return "skipped (" + t.getClass().getSimpleName() + ")";
        }
    }
}
