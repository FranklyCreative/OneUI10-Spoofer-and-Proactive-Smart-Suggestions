package uk.localresearch.oneuimodule2;

import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Pure-Java JSON settings backup and restore helper for OneUi Pro v3.0.
 * Validates every key, type, and numeric/string bound and safely rejects unknown or invalid entries.
 */
final class SettingsBackupHelper {
    private SettingsBackupHelper() {}

    static final int FORMAT_VERSION = 1;
    static final String BACKUP_FILENAME = "FeaturesUnlocker-settings-v3.1.json";
    private static final int MAX_TEXT_LEN = 64;

    private static final Set<String> BOOLEAN_KEYS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            Config.K_ENABLED,
            Config.K_FEATURES,
            Config.K_GETPROP,
            Config.K_AI_VERSION_ON,
            Config.K_MODEL_ON,
            Config.K_ANY_SCOPED,
            Config.K_VERBOSE,
            Config.K_SYSUI_HEADLINE,
            Config.K_SYSUI_INLINE_REPLIES,
            Config.K_SYSUI_NUDGE_GUS_TEST,
            Config.K_HEADLINE_GEMINI_LIVE,
            Config.K_NOW_BAR_AGSL_GLOW,
            Config.K_NOW_BAR_AGSL_SQUIRCLE,
            Config.K_NOW_BAR_AGSL_BLUR,
            Config.K_HEADLINE_AGSL_GLOW,
            Config.K_HEADLINE_AGSL_SQUIRCLE,
            Config.K_HEADLINE_AGSL_BLUR,
            Config.K_HEADLINE_GOOGLE_ENERGY,
            Config.K_PROACTIVE_ASSISTANCE,
            Config.K_BIXBY_WEB_AUTOMATION,
            Config.K_BIXBY_BROWSER_BRIDGE,
            Config.K_BIXBY_SDEVICE_PERMISSION,
            Config.K_BIXBY_ONEUI_95000,
            Config.K_BIXBY_S27_MARKET,
            Config.K_BIXBY_SBROWSER_CONSENT,
            Config.K_BIXBY_WEB_AUTO_TRIGGER,
            Config.K_PAC_GEMINI_PROVIDER,
            Config.K_OBJECT_ERASER,
            Config.K_AI_ASSIST_SUITE,
            Config.K_HEALTH_ASSIST,
            Config.K_NOW_SUITE,
            Config.AppGate.DAILY_BRIEF.key,
            Config.AppGate.AUDIO.key,
            Config.AppGate.WEATHER.key,
            Config.AppGate.SCROLL.key,
            Config.AppGate.SCHEDULE.key,
            Config.K_EDGE_GLOW,
            Config.K_HAPTICS,
            Config.K_SETUP_GUIDE_DISMISSED,
            Config.K_FF_SEP_BASIC_BOOST,
            Config.K_FF_EDGE_PANEL_BOOST,
            Config.K_AUTO_CRASH_REPORTS,
            Config.K_LIVE_EFFECT_GS,
            Config.K_GALLERY_ZOOM_ENHANCER,
            Config.K_GALLERY_LIVE_WALLPAPER,
            Config.K_SMART_VIEW,
            Config.K_EDGE_PANEL,
            Config.K_CALL_RECORDING_OTHER_APPS,
            Config.CallGate.SCAM.key,
            Config.CallGate.GREETING.key,
            Config.CallGate.VOICEMAIL.key,
            Config.K_GALLERY_SHORTS_COUNTRY,
            Config.K_CAMERA_OPEN_GATE,
            Config.K_PORTRAIT_24,
            Config.K_AUTO_PORTRAIT,
            Config.K_CINEMATIC_LOOK,
            Config.K_PRO_SCAN,
            Config.K_GALLERY_SMART_LASSO,
            Config.K_GALLERY_SEARCH_SUMMARY,
            Config.K_BROWSER_DEV_MENU,
            Config.K_GALLERY_CREATE_MOVIE,
            Config.K_GALLERY_AI_MENU,
            Config.K_VIDEO_TAB,
            Config.K_WEATHER_PDE
    )));

    private static final Set<String> KNOWN_CATEGORIES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            CompatChecker.CAT_AI_CORE,
            CompatChecker.CAT_AI_SELECT,
            CompatChecker.CAT_WRITING_TRANSCRIPT,
            CompatChecker.CAT_OBJECT_ERASER,
            CompatChecker.CAT_SMART_REPLIES,
            CompatChecker.CAT_TORCH_FIX,
            CompatChecker.CAT_HEADLINE,
            CompatChecker.CAT_APPS,
            CompatChecker.CAT_IDENTITY,
            CompatChecker.CAT_HEALTH_ASSIST,
            CompatChecker.CAT_NOW_SUITE,
            CompatChecker.CAT_MORE_AI,
            CompatChecker.CAT_AI_XML_PATCH,
            CompatChecker.CAT_SMART_VIEW,
            CompatChecker.CAT_EDGE_PANEL
    )));

    private static boolean isKnownBooleanKey(String key) {
        if (key == null) return false;
        if (BOOLEAN_KEYS.contains(key)) return true;
        if (key.startsWith(Config.K_PRESET_PREFIX)) {
            String presetId = key.substring(Config.K_PRESET_PREFIX.length());
            return Config.PRESETS.containsKey(presetId);
        }
        if (key.startsWith(Config.K_OVERRIDE_PREFIX)) {
            String catKey = key.substring(Config.K_OVERRIDE_PREFIX.length());
            return KNOWN_CATEGORIES.contains(catKey);
        }
        return false;
    }

    private static boolean isSafeText(String s) {
        if (s == null || s.length() > MAX_TEXT_LEN) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 || c == 0x7F) return false;
        }
        return true;
    }

    private static Integer asExactInt(Object val) {
        if (val instanceof Integer) return (Integer) val;
        if (val instanceof Long) {
            long l = (Long) val;
            if (l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) return Integer.valueOf((int) l);
        }
        return null;
    }

    /** Validates one key/value pair against known schema and bounds. Returns sanitized value or null if invalid. */
    private static Object validateEntry(String key, Object val) {
        if (key == null || val == null || val == JSONObject.NULL) return null;

        if (isKnownBooleanKey(key)) {
            return (val instanceof Boolean) ? val : null;
        }
        if (Config.K_ONEUI.equals(key)) {
            Integer v = asExactInt(val);
            return (v != null && v >= 10000 && v <= 990000) ? v : null;
        }
        if (Config.K_SEP.equals(key)) {
            Integer v = asExactInt(val);
            return (v != null && v >= 100000 && v <= 990000) ? v : null;
        }
        if (Config.K_AI_VERSION.equals(key)) {
            Integer v = asExactInt(val);
            return (v != null && Config.validAiVersion(v)) ? v : null;
        }
        if (Config.K_MODEL.equals(key) || Config.K_MARKETNAME.equals(key)) {
            if (!(val instanceof String)) return null;
            String trimmed = ((String) val).trim();
            return isSafeText(trimmed) ? trimmed : null;
        }
        if (Config.K_DEVICE.equals(key) || Config.K_PRODUCT.equals(key)) {
            if (!(val instanceof String)) return null;
            String trimmed = ((String) val).trim();
            if (trimmed.isEmpty()) return "";
            return Config.validDevice(trimmed) ? trimmed : null;
        }
        if (Config.K_HEADLINE_LIGHTING_PRESET.equals(key)) {
            if (!(val instanceof String)) return null;
            String trimmed = ((String) val).trim();
            return Config.isHeadlineLightingPreset(trimmed) ? Config.normalizeHeadlineLightingPreset(trimmed) : null;
        }
        if (Config.K_SYSUI_NUDGE_GUS_TYPE.equals(key)) {
            if (!(val instanceof String)) return null;
            String trimmed = ((String) val).trim();
            return Config.isGusNudgeType(trimmed) ? Config.normalizeGusNudgeType(trimmed) : null;
        }
        return null;
    }

    /** Pure-Java JSON serializer exporting all valid known module settings. */
    static String exportJson(Map<String, ?> allPrefs) {
        try {
            JSONObject settings = new JSONObject();
            if (allPrefs != null) {
                TreeMap<String, Object> sorted = new TreeMap<>();
                for (Map.Entry<String, ?> e : allPrefs.entrySet()) {
                    Object valid = validateEntry(e.getKey(), e.getValue());
                    if (valid != null) {
                        sorted.put(e.getKey(), valid);
                    }
                }
                for (Map.Entry<String, Object> e : sorted.entrySet()) {
                    settings.put(e.getKey(), e.getValue());
                }
            }
            JSONObject root = new JSONObject();
            root.put("app", Config.PKG);
            root.put("formatVersion", FORMAT_VERSION);
            root.put("settings", settings);
            return root.toString(2);
        } catch (JSONException e) {
            return "{\"app\":\"" + Config.PKG + "\",\"formatVersion\":" + FORMAT_VERSION + ",\"settings\":{}}";
        }
    }

    /**
     * Pure-Java JSON parser and validator for settings restore.
     * Accepts either the wrapped backup format ({formatVersion, app, settings:{...}}) or a flat settings object.
     * Unknown keys, wrong types, and out-of-range values are safely dropped.
     * Returns null when the JSON is malformed, wrong app package, or unsupported formatVersion.
     */
    static Map<String, Object> parseJson(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try {
            JSONObject root = new JSONObject(json);
            if (root.has("app")) {
                Object appObj = root.opt("app");
                if (!(appObj instanceof String)
                        || (!Config.PKG.equals(appObj) && !Config.PKG_PLAY.equals(appObj))) {
                    return null;
                }
            }
            if (root.has("formatVersion")) {
                Integer ver = asExactInt(root.opt("formatVersion"));
                if (ver == null || ver < 1 || ver > FORMAT_VERSION) {
                    return null;
                }
            }

            JSONObject settingsObj;
            if (root.has("settings")) {
                Object rawSettings = root.opt("settings");
                if (!(rawSettings instanceof JSONObject)) {
                    return null;
                }
                settingsObj = (JSONObject) rawSettings;
            } else {
                settingsObj = root;
            }

            Map<String, Object> out = new LinkedHashMap<>();
            Iterator<String> it = settingsObj.keys();
            while (it.hasNext()) {
                String key = it.next();
                Object raw = settingsObj.opt(key);
                Object valid = validateEntry(key, raw);
                if (valid != null) {
                    out.put(key, valid);
                }
            }
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    /** True when a validated backup map enables Gallery Zoom Enhancer (timeline crash warning). */
    public static boolean hasZoomEnhancerWarning(Map<String, Object> parsed) {
        return parsed != null && Boolean.TRUE.equals(parsed.get(Config.K_GALLERY_ZOOM_ENHANCER));
    }

    /** Mirror applyToPrefs. Never include unknown keys or unvalidated values, even from a legacy build. */
    static String previewChanges(Map<String, ?> current, Map<String, ?> incoming) {
        StringBuilder changes = new StringBuilder();
        for (String key : new java.util.TreeSet<>(incoming.keySet())) {
            Object value=validateEntry(key,incoming.get(key));
            if (value==null || value.equals(current.get(key))) continue;
            Object before=validateEntry(key,current.get(key));
            String label=key.replace('_',' ').trim();
            if (label.length()>0) label=Character.toUpperCase(label.charAt(0))+label.substring(1);
            if (changes.length()!=0) changes.append("\n\n");
            changes.append(label).append('\n')
                    .append(current.containsKey(key) ? present(before) : "Default")
                    .append(" → ").append(present(value));
        }
        return changes.toString();
    }

    private static String present(Object value) {
        if (value==null) return "Previous value";
        if (value instanceof Boolean) return Boolean.TRUE.equals(value) ? "On" : "Off";
        return value.toString().isEmpty() ? "Empty" : value.toString();
    }

    /** Applies a validated map from parseJson into SharedPreferences and returns the number of entries written. */
    static int applyToPrefs(SharedPreferences prefs, Map<String, Object> parsed) {
        if (prefs == null || parsed == null || parsed.isEmpty()) return 0;
        SharedPreferences.Editor ed = prefs.edit();
        int count = 0;
        for (Map.Entry<String, Object> e : parsed.entrySet()) {
            String key = e.getKey();
            Object val = validateEntry(key, e.getValue());
            if (val == null) continue;
            if (val instanceof Boolean) {
                ed.putBoolean(key, (Boolean) val);
                count++;
            } else if (val instanceof Integer) {
                ed.putInt(key, (Integer) val);
                count++;
            } else if (val instanceof String) {
                ed.putString(key, (String) val);
                count++;
            }
        }
        if (count > 0 && !ed.commit()) return -1;
        return count;
    }
}
