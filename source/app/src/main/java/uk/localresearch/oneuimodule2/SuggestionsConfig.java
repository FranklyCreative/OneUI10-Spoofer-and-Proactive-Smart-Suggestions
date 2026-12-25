package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.BatteryManager;

import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Settings for the optional local proactive-suggestions feature. Separate from spoof prefs. */
final class SuggestionsConfig {
    private SuggestionsConfig() {}

    static final String PREFS = "suggestions";
    static final String TAG = "OneUI10Suggest";
    static final String CHANNEL_ID = "proactive_suggestions";
    static final String CHANNEL_NAME = "Proactive suggestions";

    static final String K_ENABLED = "enabled";
    static final String K_QUIET = "quiet_hours";
    static final String K_QUIET_START = "quiet_start"; // minutes from midnight
    static final String K_QUIET_END = "quiet_end";
    static final String K_MAX_PER_HOUR = "max_per_hour";
    static final String K_DEBOUNCE_SEC = "debounce_sec";
    static final String K_ONLY_CHARGING = "only_charging";
    static final String K_ALLOWLIST = "allowlist";
    static final String K_SEEN_APPS = "seen_apps";
    static final String K_MODEL_NAME = "model_name";
    static final String K_RETENTION_DAYS = "retention_days";
    static final String K_GEMMA_BACKEND = "gemma_backend";

    static final boolean D_ENABLED = false;
    static final boolean D_QUIET = false;
    static final int D_QUIET_START = 22 * 60;
    static final int D_QUIET_END = 7 * 60;
    static final int D_MAX_PER_HOUR = 20;
    static final int D_DEBOUNCE_SEC = 60;
    static final boolean D_ONLY_CHARGING = false;
    static final int D_RETENTION_DAYS = 7;
    static final String D_GEMMA_BACKEND = "auto";

    /** Never read, even if ticked: system, screenshots, our own cards. */
    static final Set<String> SKIP_PACKAGES = Collections.unmodifiableSet(new HashSet<>(java.util.Arrays.asList(
            "android", "com.android.systemui", "com.android.shell", "com.android.settings",
            "com.samsung.android.app.smartcapture", "com.samsung.android.app.screenrecorder",
            "com.sec.android.app.screenrecorder", "com.samsung.android.capture", "com.sec.android.app.camera",
            "com.samsung.android.lool", "com.samsung.android.sm.devicesecurity", "com.android.providers.downloads",
            "com.samsung.android.app.galaxyfinder", "com.sec.android.gallery3d", Config.PKG, Config.PKG_PLAY)));

    private static final java.util.regex.Pattern SYSTEMISH = java.util.regex.Pattern.compile(
            "(?i)\\b(screenshot|screen recording|screen recorder|tap here to see your|tap to view|tap to see|"
            + "usb debugging|wireless debugging|charging|battery|is running in the background|is using battery|"
            + "download(ed|ing)? complete|installing|updating apps|backup|syncing|connected to|vpn)\\b");

    /** True for screenshot/system notices that should never get a card. */
    static boolean isSystemNoise(String pkg, String category, String title, String text, boolean isMessage) {
        if (pkg == null || SKIP_PACKAGES.contains(pkg)) return true;
        if (pkg.startsWith("com.android.") && !pkg.equals("com.android.messaging")) return true;
        if (category != null) {
            switch (category) {
                case "sys": case "service": case "progress": case "transport": case "status": case "err":
                case "recommendation": case "promo": case "navigation": case "stopwatch": case "location_sharing":
                    return true;
                default: break;
            }
        }
        if (isMessage) return false; // a chat about batteries is still a chat
        String all = (title == null ? "" : title) + " " + (text == null ? "" : text);
        return SYSTEMISH.matcher(all).find();
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean enabled(Context c) {
        return prefs(c).getBoolean(K_ENABLED, D_ENABLED);
    }

    /** Normalizes Gemma backend mode to "auto", "cpu", or "gpu". */
    static String normalizeBackend(String mode) {
        if (mode == null) return D_GEMMA_BACKEND;
        String m = mode.trim().toLowerCase(java.util.Locale.ROOT);
        if ("cpu".equals(m) || "gpu".equals(m) || "auto".equals(m)) return m;
        return D_GEMMA_BACKEND;
    }

    static String gemmaBackend(Context c) {
        if (c == null) return D_GEMMA_BACKEND;
        return normalizeBackend(prefs(c).getString(K_GEMMA_BACKEND, D_GEMMA_BACKEND));
    }

    static void setGemmaBackend(Context c, String mode) {
        if (c == null) return;
        String norm = normalizeBackend(mode);
        prefs(c).edit().putString(K_GEMMA_BACKEND, norm).commit();
        GemmaRuntime.onBackendPreferenceChanged(norm);
    }

    /** Saves the opt-in System UI inline replies toggle in Config.PREFS with world-readable fallback on full builds. */
    @SuppressWarnings("deprecation")
    static void setInlineRepliesPref(Context c, boolean on) {
        if (c == null || BuildConfig.IS_PLAY_FLAVOR) return;
        try {
            SharedPreferences p;
            try {
                p = c.getSharedPreferences(Config.PREFS, Context.MODE_WORLD_READABLE);
            } catch (SecurityException se) {
                p = c.getSharedPreferences(Config.PREFS, Context.MODE_PRIVATE);
            }
            p.edit().putBoolean(Config.K_SYSUI_INLINE_REPLIES, on).commit();
        } catch (Throwable ignored) {}
        if (!on && !SysUiBridge.proactiveEnabled(c)) SysUiBridge.resetConfirmation();
    }

    static Set<String> allowlist(Context c) {
        Set<String> s = prefs(c).getStringSet(K_ALLOWLIST, null);
        return s == null ? new HashSet<String>() : new HashSet<String>(s);
    }

    static void rememberPackage(Context c, String pkg) {
        if (pkg == null || pkg.length() == 0 || Config.PKG.equals(pkg) || Config.PKG_PLAY.equals(pkg)) return;
        SharedPreferences p = prefs(c);
        Set<String> seen = new HashSet<String>(p.getStringSet(K_SEEN_APPS, Collections.<String>emptySet()));
        if (seen.add(pkg)) p.edit().putStringSet(K_SEEN_APPS, seen).apply();
    }

    static Set<String> seenApps(Context c) {
        return new HashSet<String>(prefs(c).getStringSet(K_SEEN_APPS, Collections.<String>emptySet()));
    }

    static boolean inQuietHours(Context c) {
        SharedPreferences p = prefs(c);
        if (!p.getBoolean(K_QUIET, D_QUIET)) return false;
        int start = p.getInt(K_QUIET_START, D_QUIET_START);
        int end = p.getInt(K_QUIET_END, D_QUIET_END);
        Calendar cal = Calendar.getInstance();
        int now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        if (start == end) return false;
        if (start < end) return now >= start && now < end;
        return now >= start || now < end; // wraps midnight
    }

    static boolean chargingOk(Context c) {
        if (!prefs(c).getBoolean(K_ONLY_CHARGING, D_ONLY_CHARGING)) return true;
        BatteryManager bm = (BatteryManager) c.getSystemService(Context.BATTERY_SERVICE);
        return bm != null && bm.isCharging();
    }

    static String formatMinutes(int mins) {
        int m = ((mins % (24 * 60)) + (24 * 60)) % (24 * 60);
        return String.format("%02d:%02d", m / 60, m % 60);
    }

    static int parseHhMm(String s, int fallback) {
        if (s == null) return fallback;
        String t = s.trim();
        int colon = t.indexOf(':');
        try {
            int h, m;
            if (colon < 0) {
                if (t.length() == 4) { h = Integer.parseInt(t.substring(0, 2)); m = Integer.parseInt(t.substring(2)); }
                else return fallback;
            } else {
                h = Integer.parseInt(t.substring(0, colon).trim());
                m = Integer.parseInt(t.substring(colon + 1).trim());
            }
            if (h < 0 || h > 23 || m < 0 || m > 59) return fallback;
            return h * 60 + m;
        } catch (Throwable ignored) {
            return fallback;
        }
    }
}
