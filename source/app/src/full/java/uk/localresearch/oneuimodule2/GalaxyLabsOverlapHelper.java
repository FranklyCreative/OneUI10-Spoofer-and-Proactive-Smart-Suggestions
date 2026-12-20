package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.pm.PackageManager;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import de.robv.android.xposed.XSharedPreferences;

/**
 * Pure-Java and safe runtime detection of Eddie's Galaxy Labs (com.eddie.galaxylabs)
 * module overlaps so OneUi Pro cleanly yields instead of clashing.
 * Zero root (`su`) calls: relies only on PackageManager, XSharedPreferences (when
 * readable), non-root filesystem markers, and runtime already-patched checks.
 */
public final class GalaxyLabsOverlapHelper {

    static final String GALAXY_LABS_PKG = "com.eddie.galaxylabs";
    static final String PREFS_NAME = "settings";

    static final String KEY_ENABLED = "enabled";
    static final String KEY_SPOOF_BOOT = "spoof.boot";
    static final String KEY_AI = "ai";
    static final String KEY_ONEUI = "oneui";

    static final String KEY_DRESSROOM_S27_WALLPAPERS = "dressroom.s27wallpapers";
    static final String KEY_PORTRAIT = "camera.portrait24fps";
    static final String KEY_CINEMA = "camera.portraitcinemalook";
    static final String KEY_PROACTIVE = "settings.proactive";
    static final String KEY_VIDEO_GOOGLE = "photo.genvideo.google";
    static final String KEY_MEMORY_GOOGLE = "memory.google";
    static final String KEY_GALLERY_ZOOM = "gallery.zoom";
    static final String KEY_PHOTO_SHORTS = "photo.shorts";
    static final String KEY_CALENDAR_EVENTS = "calendar.events";
    static final String KEY_VOICE_SCHEDULE = "voicerecorder.schedule";
    static final String KEY_RAW_DEVICE = "raw.device";
    static final String KEY_PREMIUM_ENTRY = "premium.entry";
    public static final String KEY_CAMERA_OPEN_GATE = "camera.opengate";
    public static final String KEY_CAMERA_PRO_SCAN = "camera.proscan";
    public static final String KEY_BROWSER_DEV = "browser.developer";
    public static final String KEY_PHOTO_GENVIDEO = "photo.genvideo";
    public static final String KEY_GENVIDEO_ENTRY = "genvideo.entry";
    public static final String KEY_HEALTH_ENTRY = "health.entry";
    public static final String KEY_KEYBOARD_REFINE = "keyboard.refine";
    public static final String KEY_WEATHER_DEMO = "weather.demo";

    static final String OVERLAY_S27_WALLPAPER_PATH =
            "/data/overlays/homewallpaper/downloads/com.eddie.galaxylabs.signature.s27";

    private static final String BOOT_ID_PATH = "/proc/sys/kernel/random/boot_id";

    static final List<String> MONITORED_KEYS = Collections.unmodifiableList(Arrays.asList(
            KEY_DRESSROOM_S27_WALLPAPERS,
            KEY_PORTRAIT, KEY_CINEMA, KEY_PROACTIVE, KEY_VIDEO_GOOGLE, KEY_MEMORY_GOOGLE,
            KEY_GALLERY_ZOOM,
            KEY_PHOTO_SHORTS,
            KEY_CALENDAR_EVENTS,
            KEY_VOICE_SCHEDULE,
            KEY_RAW_DEVICE,
            KEY_PREMIUM_ENTRY,
            KEY_CAMERA_OPEN_GATE,
            KEY_CAMERA_PRO_SCAN,
            KEY_BROWSER_DEV,
            KEY_PHOTO_GENVIDEO,
            KEY_GENVIDEO_ENTRY,
            KEY_HEALTH_ENTRY,
            KEY_KEYBOARD_REFINE,
            KEY_WEATHER_DEMO,
            KEY_AI,
            KEY_ONEUI
    ));

    private static final Map<String, String> KEY_LABELS;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put(KEY_DRESSROOM_S27_WALLPAPERS, "S27 Live/Signature Wallpapers (dressroom.s27wallpapers)");
        m.put(KEY_PORTRAIT, "Portrait video 24 fps");
        m.put(KEY_CINEMA, "Portrait video Cinematic look");
        m.put(KEY_PROACTIVE, "Proactive assistance");
        m.put(KEY_VIDEO_GOOGLE, "Gen video with Google");
        m.put(KEY_MEMORY_GOOGLE, "My Collection with Google");
        m.put(KEY_GALLERY_ZOOM, "Gallery Zoom Enhancer (gallery.zoom)");
        m.put(KEY_PHOTO_SHORTS, "Photo Shorts (photo.shorts)");
        m.put(KEY_CALENDAR_EVENTS, "Calendar cal_sync6 compat (calendar.events)");
        m.put(KEY_VOICE_SCHEDULE, "Voice Recorder Scheduled Recording (voicerecorder.schedule)");
        m.put(KEY_RAW_DEVICE, "Expert RAW One UI / device profile (raw.device)");
        m.put(KEY_PREMIUM_ENTRY, "Galaxy Premium entry (premium.entry)");
        m.put(KEY_CAMERA_OPEN_GATE, "Camera Open Gate XML mount (camera.opengate)");
        m.put(KEY_CAMERA_PRO_SCAN, "Document Scan Pro Scan (camera.proscan)");
        m.put(KEY_BROWSER_DEV, "Samsung Internet Developer menu (browser.developer)");
        m.put(KEY_PHOTO_GENVIDEO, "Photo Editor Gen video (photo.genvideo)");
        m.put(KEY_GENVIDEO_ENTRY, "Gen video entry (genvideo.entry)");
        m.put(KEY_HEALTH_ENTRY, "Samsung Health entry (health.entry)");
        m.put(KEY_KEYBOARD_REFINE, "Samsung Keyboard AI refine (keyboard.refine)");
        m.put(KEY_WEATHER_DEMO, "Weather demo mode (weather.demo)");
        m.put(KEY_AI, "Galaxy AI global toggle (ai)");
        m.put(KEY_ONEUI, "One UI spoof toggle (oneui)");
        KEY_LABELS = Collections.unmodifiableMap(m);
    }

    static String featureName(String key) {
        String label = KEY_LABELS.get(key);
        return label == null ? key : label.split(" \\(", 2)[0];
    }

    private GalaxyLabsOverlapHelper() {}

    static final class OverlapReport {
        final boolean galaxyLabsInstalled;
        final boolean prefsReadable;
        final boolean masterEnabled;
        final boolean s27OverlayPresent;
        final List<String> activeKeys;

        OverlapReport(boolean galaxyLabsInstalled, boolean prefsReadable, boolean masterEnabled,
                      boolean s27OverlayPresent, List<String> activeKeys) {
            this.galaxyLabsInstalled = galaxyLabsInstalled;
            this.prefsReadable = prefsReadable;
            this.masterEnabled = masterEnabled;
            this.s27OverlayPresent = s27OverlayPresent;
            this.activeKeys = activeKeys == null ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(activeKeys));
        }

        String setting(String key) {
            if (KEY_DRESSROOM_S27_WALLPAPERS.equals(key) && s27OverlayPresent) return "Wallpaper overlay detected";
            if (!prefsReadable) return galaxyLabsInstalled ? "Unknown · settings private" : "Not detected";
            if (!masterEnabled) return "Module switched off";
            return overlapsKey(key) ? "Selected" : "No active flag detected";
        }

        boolean hasAnyOverlap() {
            return s27OverlayPresent || !activeKeys.isEmpty();
        }

        boolean overlapsKey(String key) {
            return key != null && activeKeys.contains(key);
        }

        boolean overlapsLiveWallpaper() {
            return s27OverlayPresent || overlapsKey(KEY_DRESSROOM_S27_WALLPAPERS);
        }

        boolean cameraFree() {
            return !overlapsKey(KEY_PORTRAIT) && !overlapsKey(KEY_CINEMA);
        }

        boolean overlapsZoomEnhancer() {
            return overlapsKey(KEY_GALLERY_ZOOM);
        }

        boolean overlapsCalendar() {
            return overlapsKey(KEY_CALENDAR_EVENTS);
        }

        boolean overlapsVoiceSchedule() {
            return overlapsKey(KEY_VOICE_SCHEDULE);
        }

        boolean overlapsGalaxyRaw() {
            return overlapsKey(KEY_RAW_DEVICE);
        }

        boolean hasGalleryOrWallpaperOverlap() {
            return overlapsLiveWallpaper() || overlapsZoomEnhancer() || overlapsKey(KEY_PHOTO_SHORTS);
        }

        String describeSummary() {
            if (!galaxyLabsInstalled && !hasAnyOverlap()) {
                return "Galaxy Labs not detected.";
            }
            if (!hasAnyOverlap()) {
                return prefsReadable ? "No shared options detected in the available Galaxy Labs settings."
                        : "Galaxy Labs options are private. Check each feature there before enabling it here.";
            }
            List<String> parts = new ArrayList<>();
            for (String k : activeKeys) {
                String lbl = KEY_LABELS.get(k);
                parts.add(lbl != null ? lbl : k);
            }
            if (s27OverlayPresent) {
                parts.add("S27 wallpaper overlay APK/folder");
            }
            return "Active Galaxy Labs overlap detected: " + String.join(", ", parts)
                    + ". Keep only one module enabled for each shared feature.";
        }
    }

    /** Matches Galaxy Labs master switch guard (jd0.h): disabled only if enabled=false. */
    static boolean isMasterSwitchOff(Map<String, ?> glPrefs) {
        if (glPrefs == null || glPrefs.isEmpty()) return false;
        return glPrefs.containsKey(KEY_ENABLED) && Boolean.FALSE.equals(glPrefs.get(KEY_ENABLED));
    }

    /** Checks whether a specific Galaxy Labs pref key is active, respecting master switch and boot_id. */
    static boolean isPrefKeyActive(Map<String, ?> glPrefs, String key) {
        return isPrefKeyActive(glPrefs, key, null);
    }

    /** Checks whether a specific Galaxy Labs pref key is active, validating boot-scoped keys if bootId is known. */
    static boolean isPrefKeyActive(Map<String, ?> glPrefs, String key, String currentBootId) {
        if (key == null || key.isEmpty() || glPrefs == null || glPrefs.isEmpty()) return false;
        if (isMasterSwitchOff(glPrefs)) return false;
        if (!Boolean.TRUE.equals(glPrefs.get(key))) return false;
        if (KEY_AI.equals(key) || KEY_PREMIUM_ENTRY.equals(key)) {
            Object bootObj = glPrefs.get(KEY_SPOOF_BOOT);
            if (bootObj instanceof String && !((String) bootObj).isEmpty()
                    && currentBootId != null && !currentBootId.isEmpty()) {
                return currentBootId.equals(bootObj);
            }
        }
        return true;
    }

    /** Pure-Java overlap analyzer for deterministic JVM testing and runtime reporting. */
    static OverlapReport inspect(boolean galaxyLabsInstalled, Map<String, ?> glPrefs,
                                 boolean s27OverlayPresent, String currentBootId) {
        boolean readable = glPrefs != null && !glPrefs.isEmpty();
        boolean masterOff = isMasterSwitchOff(glPrefs);
        List<String> active = new ArrayList<>();
        if (readable && !masterOff) {
            for (String key : MONITORED_KEYS) {
                if (isPrefKeyActive(glPrefs, key, currentBootId)) {
                    active.add(key);
                }
            }
        }
        return new OverlapReport(galaxyLabsInstalled, readable, !masterOff, s27OverlayPresent, active);
    }

    /**
     * Pure-Java decision helper for hook-time yielding: yields if Galaxy Labs preference key
     * is active, if an overlapping S27 wallpaper overlay exists (for dressroom), or if the host
     * app already produces the desired target result (e.g. Boolean.TRUE / Boolean.FALSE).
     */
    static boolean shouldYieldInHook(String key, Map<String, ?> glPrefs, boolean s27OverlayPresent,
                                     String currentBootId, Object observedResult, Object targetResult) {
        if (targetResult != null && targetResult.equals(observedResult)) {
            return true;
        }
        if (KEY_DRESSROOM_S27_WALLPAPERS.equals(key) && s27OverlayPresent) {
            return true;
        }
        return isPrefKeyActive(glPrefs, key, currentBootId);
    }

    /**
     * Runtime pre-hook check (never calls su). Checks Galaxy Labs XSharedPreferences if readable,
     * plus the non-root S27 wallpaper overlay path when applicable.
     */
    static boolean shouldYieldInHook(String key, String pkg) {
        if (key == null) return false;
        if (KEY_DRESSROOM_S27_WALLPAPERS.equals(key) && hasS27WallpaperOverlay()) {
            return true;
        }
        Map<String, ?> prefs = readGalaxyLabsPrefsSafe();
        return isPrefKeyActive(prefs, key, readBootIdSafe());
    }

    /** Runtime check inside afterHookedMethod when observedResult already equals targetResult or prefs overlap. */
    static boolean shouldYieldInHook(String key, String pkg, Object observedResult, Object targetResult) {
        if (targetResult != null && targetResult.equals(observedResult)) {
            return true;
        }
        return shouldYieldInHook(key, pkg);
    }

    static OverlapReport detect(Context ctx) {
        boolean installed = isPackageInstalled(ctx, GALAXY_LABS_PKG);
        Map<String, ?> prefs = readGalaxyLabsPrefsSafe();
        boolean overlay = hasS27WallpaperOverlay();
        String bootId = readBootIdSafe();
        return inspect(installed, prefs, overlay, bootId);
    }

    static boolean hasS27WallpaperOverlay() {
        try {
            return new File(OVERLAY_S27_WALLPAPER_PATH).exists();
        } catch (Throwable ignored) {
            return false;
        }
    }

    static String readBootIdSafe() {
        try (BufferedReader br = new BufferedReader(new FileReader(BOOT_ID_PATH))) {
            String line = br.readLine();
            return line == null ? "" : line.trim();
        } catch (Throwable ignored) {
            return "";
        }
    }

    static Map<String, ?> readGalaxyLabsPrefsSafe() {
        try {
            XSharedPreferences sp = new XSharedPreferences(GALAXY_LABS_PKG, PREFS_NAME);
            sp.reload();
            Map<String, ?> all = sp.getAll();
            return all != null ? all : Collections.emptyMap();
        } catch (Throwable ignored) {
            return Collections.emptyMap();
        }
    }

    private static boolean isPackageInstalled(Context ctx, String pkg) {
        if (ctx == null || pkg == null) return false;
        try {
            PackageManager pm = ctx.getPackageManager();
            if (pm == null) return false;
            pm.getPackageInfo(pkg, 0);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
