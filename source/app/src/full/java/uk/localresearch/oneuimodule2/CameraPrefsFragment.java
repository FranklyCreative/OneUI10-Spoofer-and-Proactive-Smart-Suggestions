package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import java.util.Collections;

/** Camera preferences affect only the opt-in features, never the broad Samsung Camera preset. */
public final class CameraPrefsFragment extends BaseSeslPrefsFragment {
    @Override protected void buildPreferences(@NonNull PreferenceScreen screen) {
        SettingsHost h = host();
        if (h == null) return;
        Context ctx = requireContext();
        SharedPreferences prefs = h.getSpoofPrefs();
        GalaxyLabsOverlapHelper.OverlapReport report = GalaxyLabsOverlapHelper.detect(ctx);
        boolean scan = prefs.getBoolean(Config.K_PRO_SCAN, Config.D_PRO_SCAN);
        boolean gate = prefs.getBoolean(Config.K_CAMERA_OPEN_GATE, Config.D_CAMERA_OPEN_GATE);
        boolean fps = prefs.getBoolean(Config.K_PORTRAIT_24, false);
        boolean cinema = prefs.getBoolean(BetaSupport.CINEMA, false);
        boolean scanner = h.pkgVersion(Config.PKG_VEX_SCANNER) != null
                && !CompatChecker.isPackageDisabled(ctx, Config.PKG_VEX_SCANNER);
        boolean matched = BetaSupport.matched(ctx) && !CompatChecker.isPackageDisabled(ctx, BetaSupport.CAMERA);
        boolean labsScan = report.overlapsKey(GalaxyLabsOverlapHelper.KEY_CAMERA_PRO_SCAN);
        boolean labsGate = report.overlapsKey(GalaxyLabsOverlapHelper.KEY_CAMERA_OPEN_GATE);
        boolean labsPortrait = !report.cameraFree();
        boolean unknown = report.galaxyLabsInstalled && !report.prefsReadable;

        PreferenceCategory features = addCategory(screen, "Features");
        addSwitchPref(features, getString(R.string.ui_enable_proscan),
                labsScan ? getString(R.string.ui_galaxy_labs_has_proscan_selected_turn_it)
                : !scanner ? getString(R.string.ui_enable_samsung_document_scan_to_use_proscan)
                : getString(R.string.ui_scan_two_pages_at_once_and_get),
                scan, scan || (scanner && !labsScan),
                on -> request(h, Config.K_PRO_SCAN, on, unknown, "ProScan"));
        String compatibility = "Requires Galaxy S26 Ultra SM-S948B, ZZLF and Camera 17.5.02.1.";
        addSwitchPref(features, getString(R.string.ui_open_gate),
                labsGate ? getString(R.string.ui_galaxy_labs_has_open_gate_selected_use)
                : !matched ? compatibility
                : getString(R.string.ui_record_in_4_3_at_1920_1440),
                gate, gate || (matched && !labsGate),
                on -> request(h, Config.K_CAMERA_OPEN_GATE, on, unknown, "Open Gate"));
        addSwitchPref(features, getString(R.string.ui_24_fps_in_portrait_video),
                labsPortrait ? getString(R.string.ui_turn_off_both_portrait_video_options_in)
                : !matched ? compatibility
                : getString(R.string.ui_show_24_fps_in_the_rear_portrait),
                fps, fps || (matched && !labsPortrait),
                on -> request(h, Config.K_PORTRAIT_24, on, unknown, "both Portrait video options"));
        addSwitchPref(features, getString(R.string.ui_cinematic_look_in_portrait_video),
                labsPortrait ? getString(R.string.ui_galaxy_labs_has_portrait_video_selected_turn)
                : !matched ? compatibility
                : getString(R.string.ui_use_the_rear_camera_at_fhd_and),
                cinema, cinema || (matched && !labsPortrait),
                on -> request(h, BetaSupport.CINEMA, on, unknown, "both Portrait video options"));

        PreferenceCategory setup = addCategory(screen, "Setup");
        if (scan && !labsScan) addActionPref(setup, getString(R.string.ui_proscan_setup),
                getString(R.string.ui_select_samsung_document_scan_in_vector_then), null, null);
        if ((gate && !labsGate) || ((fps || cinema) && !labsPortrait)) {
            addActionPref(setup, getString(R.string.ui_camera_in_vector),
                    getString(R.string.ui_vector_modules_oneui_pro_camera_leave_the),
                    null, null);
        }
        Intent labs = h.safeLaunchIntent(BetaSupport.LABS);
        if (labs != null && (labsPortrait || labsGate || labsScan)) {
            addNavigationPref(setup, R.drawable.ic_oui_labs_outline, getString(R.string.ui_open_galaxy_labs),
                    getString(R.string.ui_use_only_one_module_for_each_camera), null, () -> open(labs));
        }
        Intent camera = h.safeLaunchIntent(BetaSupport.CAMERA);
        if (camera != null) {
            androidx.preference.Preference shortcut = addNavigationPref(setup,
                    R.drawable.ic_oui_camera_outline, getString(R.string.ui_open_camera),
                    getString(R.string.ui_pro_video_open_gate_or_portrait_video), null, () -> open(camera));
            InstalledAppIcons.bind(shortcut, BetaSupport.CAMERA);
        }
        if (matched || gate || fps || cinema) addActionPref(setup, getString(R.string.ui_restart_camera), getString(R.string.ui_save_any_recording_first), null,
                () -> h.promptRestartPackages(Collections.singletonList(BetaSupport.CAMERA), false));
        if (setup.getPreferenceCount() == 0) screen.removePreference(setup);

        PreferenceCategory adv = addCategory(screen, "Advanced");
        addNavigationPref(adv, R.drawable.ic_oui_labs_outline,
                getString(R.string.collections_cat_advanced),
                getString(R.string.ui_built_in_camera_assistant_torch_fix_experimental),
                null,
                () -> h.navigateToSubPage(new FeatureHubFragments.CameraAdvancedFragment(),
                        "Camera Advanced", "Torch Fix & experimental presets"));

        FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                FullToolsSubFragments.SEC_COMPANIONS,
                getString(R.string.ui_built_in_torch_fix_companion_apk_matrix));
    }

    private void request(SettingsHost h, String key, boolean on, boolean unknown, String option) {
        if (on && unknown) {
            reloadScreen();
            SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                    .setTitle(getString(R.string.ui_use_oneui_pro_for_this_feature))
                    .setMessage("Galaxy Labs settings are private. Turn off " + option
                            + " in Galaxy Labs → Camera before continuing.")
                    .setNegativeButton(getString(R.string.ui_cancel), null)
                    .setPositiveButton(getString(R.string.ui_already_off), (d, w) -> save(h, key, true)));
        } else save(h, key, on);
    }

    private void save(SettingsHost h, String key, boolean on) {
        if (!isAdded()) return;
        if (h.getSpoofPrefs().edit().putBoolean(key, on).commit()) {
            h.onPrefChanged();
            if (!Config.K_PRO_SCAN.equals(key)) h.showToast(getString(R.string.ui_saved_restart_camera_to_apply));
        } else h.showToast(getString(R.string.ui_unable_to_save_try_again));
        reloadScreen();
    }

    private void open(Intent intent) {
        try { startActivity(intent); }
        catch (RuntimeException blocked) { if (host() != null) host().showToast(getString(R.string.ui_app_unavailable)); }
    }
}
