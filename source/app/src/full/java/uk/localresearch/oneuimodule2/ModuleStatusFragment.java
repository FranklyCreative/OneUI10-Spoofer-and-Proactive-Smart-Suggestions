package uk.localresearch.oneuimodule2;

import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import static uk.localresearch.oneuimodule2.GalaxyLabsOverlapHelper.*;

public final class ModuleStatusFragment extends BaseSeslPrefsFragment {
    @Override protected void buildPreferences(@NonNull PreferenceScreen screen) {
        SettingsHost h = host();
        if (h == null) return;
        SharedPreferences p = h.getSpoofPrefs();
        boolean enabled = p.getBoolean(Config.K_ENABLED,Config.D_ENABLED);
        boolean ready = enabled && h.isModuleHookActive();
        OverlapReport labs = detect(requireContext());
        PreferenceCategory overview = addCategory(screen, "Module status");
        addActionPref(overview, ready ? getString(R.string.ui_oneui_pro_module_active) : enabled ? getString(R.string.ui_oneui_pro_module_inactive) : getString(R.string.ui_oneui_pro_switched_off),
                getString(R.string.ui_these_are_settings_an_app_can_also), null, null);
        android.content.Intent launch = h.safeLaunchIntent(GALAXY_LABS_PKG);
        if (launch != null) addActionPref(overview, getString(R.string.ui_open_galaxy_labs),
                labs.prefsReadable ? getString(R.string.ui_return_here_to_refresh_the_comparison) : getString(R.string.ui_settings_are_private_check_the_switches_in),
                null, () -> { try { startActivity(launch); } catch (RuntimeException e) { h.showToast(getString(R.string.ui_open_galaxy_labs_from_your_apps)); } });
        PreferenceCategory media = addCategory(screen, "Gallery and AI");
        PreferenceCategory camera = addCategory(screen, "Camera");
        PreferenceCategory other = addCategory(screen, "Apps and system");
        for (String key : MONITORED_KEYS) {
            PreferenceCategory group = key.startsWith("camera.") || KEY_RAW_DEVICE.equals(key) ? camera
                    : key.startsWith("photo.") || key.startsWith("gallery.") || key.startsWith("memory.")
                    || KEY_DRESSROOM_S27_WALLPAPERS.equals(key) ? media : other;
            String own;
            switch (key) {
                case KEY_PHOTO_SHORTS: own = choice(p.getBoolean(Config.K_GALLERY_AI_MENU,Config.D_GALLERY_AI_MENU),ready)
                        + " (menu) · Samsung handles Create"; break;
                case KEY_GALLERY_ZOOM: own = choice(p.getBoolean(Config.K_GALLERY_ZOOM_ENHANCER,Config.D_GALLERY_ZOOM_ENHANCER),ready); break;
                case KEY_DRESSROOM_S27_WALLPAPERS: own = "Separate wallpaper importer"; break;
                case KEY_PORTRAIT: own = choice(p.getBoolean(Config.K_PORTRAIT_24,false),ready)
                        + (BetaSupport.matched(requireContext()) ? "" : " · unsupported camera build"); break;
                case KEY_CINEMA: own = choice(p.getBoolean(BetaSupport.CINEMA,false),ready)
                        + (BetaSupport.matched(requireContext()) ? "" : " · unsupported camera build"); break;
                case KEY_CAMERA_OPEN_GATE: own = choice(p.getBoolean(Config.K_CAMERA_OPEN_GATE,Config.D_CAMERA_OPEN_GATE),ready); break;
                case KEY_CAMERA_PRO_SCAN: own = choice(p.getBoolean(Config.K_PRO_SCAN,Config.D_PRO_SCAN),ready); break;
                case KEY_PROACTIVE: own = "System settings shortcut only"; break;
                case KEY_VIDEO_GOOGLE: own = "Separate Gemini video tool"; break;
                case KEY_MEMORY_GOOGLE: own = "Share selected text manually"; break;
                case KEY_VOICE_SCHEDULE: own = choice(Config.AppGate.SCHEDULE.applies(Config.AppGate.SCHEDULE.pkg,
                        h.isPresetOn("transcript_assist"),p.getBoolean(Config.K_AI_ASSIST_SUITE,Config.D_AI_ASSIST_SUITE),p.getAll()),ready); break;
                case KEY_CALENDAR_EVENTS: case KEY_RAW_DEVICE: own = "Samsung apps preset · " + choice(h.isPresetOn("samsungapps"),ready); break;
                case KEY_PREMIUM_ENTRY: own = "No dedicated switch"; break;
                case KEY_BROWSER_DEV: own = choice(p.getBoolean(Config.K_BROWSER_DEV_MENU,Config.D_BROWSER_DEV_MENU),ready); break;
                case KEY_AI: own = choice(p.getBoolean(Config.K_AI_VERSION_ON,Config.D_AI_VERSION_ON),ready); break;
                case KEY_ONEUI: own = "Target " + p.getInt(Config.K_ONEUI,Config.D_ONEUI) + " · depends on app scope"; break;
                default: own = "Unknown";
            }
            addActionPref(group, featureName(key), "OneUi Pro · " + own + "\nGalaxy Labs · " + labs.setting(key), null, null);
        }
    }

    private static String choice(boolean selected, boolean ready) {
        return !selected ? "Off" : ready ? "Selected" : "Selected, module inactive";
    }
}
