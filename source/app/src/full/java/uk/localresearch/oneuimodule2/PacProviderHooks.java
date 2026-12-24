package uk.localresearch.oneuimodule2;

import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Opt-in PAC provider policy unlock inside {@code com.samsung.android.pac} only.
 * Permits GOOGLE / GOOGLE_OPENAI selection. Never reads, stores, or logs an API key.
 */
final class PacProviderHooks {
    private static final String TAG = "OneUI10PacProvider";
    static final String TARGET = "com.samsung.android.pac";
    static final String APP_CLASS = "com.samsung.android.pac.PersonalAgentCoreApp";

    private PacProviderHooks() {}

    static String install(ClassLoader cl) {
        if (cl == null) return "skipped";
        int n = 0;
        try {
            n += hookApplyProviderConfig(cl);
        } catch (Throwable t) {
            Log.w(TAG, "applyProviderConfig skipped: " + t.getClass().getSimpleName());
        }
        try {
            n += relaxAllowlist(cl);
        } catch (Throwable t) {
            Log.w(TAG, "provider allowlist skipped: " + t.getClass().getSimpleName());
        }
        if (n == 0) {
            Log.w(TAG, "PAC provider names did not match this build; leaving PAC unchanged");
            return "absent";
        }
        return "OK (" + n + ")";
    }

    private static int hookApplyProviderConfig(ClassLoader cl) {
        Class<?> app = findPacAppClass(cl);
        if (app == null) return 0;
        int hooked = 0;
        for (Method m : app.getDeclaredMethods()) {
            if (!"applyProviderConfig".equals(m.getName())) continue;
            try {
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            if (param.args == null) return;
                            for (int i = 0; i < param.args.length; i++) {
                                Object arg = param.args[i];
                                if (arg instanceof String
                                        && ProactiveSuggestionExtractor.isGooglePacProvider((String) arg)) {
                                    // Keep the user-selected Google provider. Do not inspect keys.
                                    return;
                                }
                            }
                        } catch (Throwable ignored) {}
                    }
                });
                hooked++;
            } catch (Throwable t) {
                Log.w(TAG, "applyProviderConfig hook failed: " + t.getClass().getSimpleName());
            }
        }
        return hooked;
    }

    private static int relaxAllowlist(ClassLoader cl) {
        int changed = 0;
        String[] candidates = {
                "com.samsung.android.pac.AppConfig",
                "com.samsung.android.pac.config.AppConfig",
                "com.samsung.android.pac.provider.AppConfig",
                "com.samsung.android.pac.provider.ProviderConfig",
                "com.samsung.android.pac.PersonalAgentCoreApp"
        };
        for (String name : candidates) {
            Class<?> cls = XposedHelpers.findClassIfExists(name, cl);
            if (cls != null) changed += widenProviderList(cls);
        }
        Class<?> app = findPacAppClass(cl);
        if (app != null) changed += widenProviderList(app);
        return changed;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static int widenProviderList(Class<?> cls) {
        int changed = 0;
        for (Field f : cls.getDeclaredFields()) {
            try {
                f.setAccessible(true);
                Object value = java.lang.reflect.Modifier.isStatic(f.getModifiers()) ? f.get(null) : null;
                if (!(value instanceof List) && !(value instanceof Object[])) continue;
                List<Object> current = new ArrayList<Object>();
                if (value instanceof List) current.addAll((List) value);
                else {
                    for (Object o : (Object[]) value) current.add(o);
                }
                if (!looksLikeProviderList(current)) continue;
                boolean hasGoogle = false;
                boolean hasGoogleOpenAi = false;
                for (Object o : current) {
                    String n = providerName(o);
                    if ("GOOGLE".equals(n)) hasGoogle = true;
                    if ("GOOGLE_OPENAI".equals(n)) hasGoogleOpenAi = true;
                }
                Object google = enumOrString(cls, current, "GOOGLE");
                Object googleOpenAi = enumOrString(cls, current, "GOOGLE_OPENAI");
                if (!hasGoogle && google != null) current.add(google);
                if (!hasGoogleOpenAi && googleOpenAi != null) current.add(googleOpenAi);
                if (value instanceof List) {
                    ((List) value).clear();
                    ((List) value).addAll(current);
                    changed++;
                }
            } catch (Throwable ignored) {}
        }
        return changed;
    }

    private static boolean looksLikeProviderList(List<Object> current) {
        if (current == null || current.isEmpty()) return false;
        int known = 0;
        for (Object o : current) {
            if (ProactiveSuggestionExtractor.isKnownPacProvider(providerName(o))) known++;
        }
        return known > 0;
    }

    private static String providerName(Object o) {
        if (o == null) return "";
        if (o instanceof Enum) return ((Enum<?>) o).name();
        return String.valueOf(o).trim().toUpperCase(Locale.ROOT);
    }

    private static Object enumOrString(Class<?> owner, List<Object> current, String name) {
        if (!current.isEmpty() && current.get(0) instanceof Enum) {
            Class<?> type = current.get(0).getClass();
            try {
                @SuppressWarnings({"unchecked", "rawtypes"})
                Object value = Enum.valueOf((Class<Enum>) type.asSubclass(Enum.class), name);
                return value;
            } catch (Throwable ignored) {}
        }
        try {
            Class<?> nested = Class.forName(owner.getName() + "$Provider", false, owner.getClassLoader());
            if (nested.isEnum()) {
                @SuppressWarnings({"unchecked", "rawtypes"})
                Object value = Enum.valueOf((Class<Enum>) nested.asSubclass(Enum.class), name);
                return value;
            }
        } catch (Throwable ignored) {}
        return name;
    }

    static Class<?> findPacAppClass(ClassLoader cl) {
        if (cl == null) return null;
        String[] names = {
                APP_CLASS,
                "com.samsung.android.pac.app.PersonalAgentCoreApp",
                "com.samsung.android.pac.core.PersonalAgentCoreApp"
        };
        for (String name : names) {
            try {
                Class<?> found = XposedHelpers.findClassIfExists(name, cl);
                if (found != null) return found;
            } catch (Throwable ignored) {}
        }
        return findClassContaining(cl, "PersonalAgentCoreApp");
    }

    private static Class<?> findClassContaining(ClassLoader cl, String simple) {
        // Obfuscated builds may rename the package. Probe only the known simple name.
        try {
            return XposedHelpers.findClassIfExists("com.samsung.android.pac.app." + simple, cl);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
