package uk.localresearch.oneuimodule2;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Shared settings keys, defaults, scope presets and the hard blocklist. */
final class Config {
    private Config() {}

    static final String PKG = "uk.localresearch.oneuimodule2";
    static final String PREFS = "spoof";
    static final String TAG = "OneUI10Spoof";

    // Keys
    static final String K_ENABLED = "enabled";
    static final String K_ONEUI = "oneui";
    static final String K_SEP = "sep";
    static final String K_FEATURES = "features";
    static final String K_GETPROP = "getprop";
    static final String K_MODEL_ON = "model_on";
    static final String K_MODEL = "model";
    static final String K_DEVICE = "device";
    static final String K_MARKETNAME = "marketname";
    static final String K_PRODUCT = "product";
    static final String K_ANY_SCOPED = "any_scoped";
    static final String K_VERBOSE = "verbose";
    static final String K_PRESET_PREFIX = "preset_";

    // Safe defaults
    static final boolean D_ENABLED = true;
    static final int D_ONEUI = 100000;   // One UI 10.0
    static final int D_SEP = 190000;     // SEP / SEM_PLATFORM_INT for One UI 10
    static final boolean D_FEATURES = true;
    static final boolean D_GETPROP = true;
    static final boolean D_MODEL_ON = false; // identity spoof is opt-in
    static final String D_MODEL = "SM-S958B"; // Galaxy S27 Ultra (BIS listing SM-S958B/DS)
    static final String D_DEVICE = "";        // blank = keep real device codename
    static final String D_MARKETNAME = "Galaxy S27 Ultra";
    static final String D_PRODUCT = "";       // blank = keep real product name
    static final boolean D_ANY_SCOPED = false;
    static final boolean D_VERBOSE = false;

    static final String TEST_APP = "uk.localresearch.oneuicheck";

    /** Preset id -> packages. Order is the order shown in the settings screen. */
    static final Map<String, String[]> PRESETS = new LinkedHashMap<>();
    static final Map<String, String> PRESET_LABELS = new LinkedHashMap<>();
    static final Map<String, Boolean> PRESET_DEFAULTS = new LinkedHashMap<>();
    static {
        add("test", "Test app (One UI version check) - safe", true, TEST_APP);
        add("goodlock", "Good Lock + modules (QuickStar, Home Up, MultiStar, LockStar)", false,
                "com.samsung.android.goodlock", "com.samsung.android.qstuner",
                "com.samsung.android.app.homestar", "com.samsung.android.multistar",
                "com.samsung.systemui.lockstar");
        add("samsungapps", "Samsung apps (Tips, Notes, Members, Gallery)", false,
                "com.samsung.android.app.tips", "com.samsung.android.app.notes",
                "com.samsung.android.voc", "com.sec.android.gallery3d");
        add("camera", "Camera, Clock and Weather", true,
                "com.sec.android.app.camera", "com.sec.android.app.clockpackage",
                "com.sec.android.daemonapp");
        add("store", "Galaxy Store - may offer apps that won't run", false,
                "com.sec.android.app.samsungapps");
        add("settings", "Settings - RISKY, can crash Settings", false,
                "com.android.settings");
    }

    private static void add(String id, String label, boolean def, String... pkgs) {
        PRESETS.put(id, pkgs);
        PRESET_LABELS.put(id, label);
        PRESET_DEFAULTS.put(id, def);
    }

    /** Never hooked, even if someone ticks them in Vector. */
    static final Set<String> BLOCKED = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "android", "system", "com.android.systemui", "com.android.phone",
            "com.samsung.android.spay", "com.samsung.android.samsungpay.gear",
            "com.samsung.android.spayfw", "com.samsung.android.wallet",
            "com.google.android.gms", "com.google.android.gsf", "com.android.vending",
            "com.samsung.android.knox.attestation", "com.samsung.android.knox.containercore",
            "com.samsung.android.kgclient", "com.samsung.android.fmm",
            "com.osp.app.signin", "com.samsung.android.mobileservice",
            "com.sec.android.app.launcher", "com.samsung.android.biometrics.app.setting",
            "com.android.providers.settings", "com.sec.android.soagent",
            "com.wssyncmldm", "com.samsung.android.authfw")));

    static boolean isBlocked(String pkg, String process) {
        if (pkg == null) return true;
        if (BLOCKED.contains(pkg)) return true;
        if (process != null && (process.equals("system_server") || process.equals("android")
                || process.startsWith("com.android.systemui"))) return true;
        return pkg.startsWith("com.samsung.android.knox") || pkg.contains("spay")
                || pkg.startsWith("com.google.android.gms");
    }

    /** Device codenames look like "m3q": lowercase letters, digits, underscore. Blank = keep real. */
    static boolean validDevice(String d) {
        return d != null && d.matches("[a-z0-9_]{1,32}");
    }

    static String presetFor(String pkg) {
        for (Map.Entry<String, String[]> e : PRESETS.entrySet()) {
            for (String p : e.getValue()) if (p.equals(pkg)) return e.getKey();
        }
        return null;
    }

    /** "100000" -> "10.0", "90500" -> "9.5" */
    static String pretty(int oneui) {
        if (oneui <= 0) return "?";
        int major = oneui / 10000;
        int minor = (oneui % 10000) / 100;
        return major + "." + (minor % 10 == 0 ? String.valueOf(minor / 10) : String.valueOf(minor));
    }

    private static final String[] MODEL_PARTS = {
            "", "system.", "vendor.", "odm.", "product.", "system_ext.", "bootimage.", "system_dlkm.", "vendor_dlkm."
    };
    private static final String[] MARKETNAME_PARTS = {
            "", "system.", "vendor.", "odm.", "product."
    };

    /** Builds the complete system-property override map (pure Java for JVM unit tests). */
    static Map<String, String> buildPropertyOverrides(
            int oneui, int sep, boolean modelOn, String model, String device, String marketName, String product) {
        Map<String, String> out = new LinkedHashMap<>();
        out.put("ro.build.version.oneui", String.valueOf(oneui));
        out.put("ro.build.version.sep", String.valueOf(sep));
        if (!modelOn) return out;
        String m = model == null ? "" : model.trim();
        if (m.length() > 0) {
            for (String part : MODEL_PARTS) out.put("ro.product." + part + "model", m);
            out.put("ro.boot.em.model", m);
            out.put("ro.product.model_for_attestation", m);
        }
        String d = device == null ? "" : device.trim();
        if (d.length() > 0 && validDevice(d)) {
            for (String part : MODEL_PARTS) out.put("ro.product." + part + "device", d);
            out.put("ro.product.device_for_attestation", d);
        }
        String mn = marketName == null ? "" : marketName.trim();
        if (mn.length() > 0) {
            for (String part : MARKETNAME_PARTS) out.put("ro.product." + part + "marketname", mn);
            out.put("ro.config.marketing_name", mn);
        }
        String pr = product == null ? "" : product.trim();
        if (pr.length() > 0 && validDevice(pr)) {
            for (String part : MODEL_PARTS) out.put("ro.product." + part + "name", pr);
            out.put("ro.product.name_for_attestation", pr);
        }
        return out;
    }
}
