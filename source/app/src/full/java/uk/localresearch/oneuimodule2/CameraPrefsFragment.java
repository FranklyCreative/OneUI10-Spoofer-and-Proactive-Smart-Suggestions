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
public final class CameraPrefsFragment extends ReviewablePrefs {
    @Override protected void buildChoices(@NonNull PreferenceScreen screen) {
        SettingsHost h = host();
        if (h == null) return;
        Context ctx = requireContext();
        SharedPreferences prefs = h.getSpoofPrefs();
        GalaxyLabsOverlapHelper.OverlapReport report = GalaxyLabsOverlapHelper.detect(ctx);
        boolean scan = prefs.getBoolean(Config.K_PRO_SCAN, Config.D_PRO_SCAN);
        boolean gate = prefs.getBoolean(Config.K_CAMERA_OPEN_GATE, Config.D_CAMERA_OPEN_GATE);
        boolean fps = prefs.getBoolean(Config.K_PORTRAIT_24, false);
        boolean cinema = prefs.getBoolean(BetaSupport.CINEMA, false);
        boolean autoPortrait = prefs.getBoolean(Config.K_AUTO_PORTRAIT, false);
        boolean scanner = h.pkgVersion(Config.PKG_VEX_SCANNER) != null
                && !CompatChecker.isPackageDisabled(ctx, Config.PKG_VEX_SCANNER);
        boolean matched = BetaSupport.matched(ctx) && !CompatChecker.isPackageDisabled(ctx, BetaSupport.CAMERA);
        boolean labsScan = report.overlapsKey(GalaxyLabsOverlapHelper.KEY_CAMERA_PRO_SCAN);
        boolean labsGate = report.overlapsKey(GalaxyLabsOverlapHelper.KEY_CAMERA_OPEN_GATE);
        boolean labsPortrait = !report.cameraFree();
        boolean unknown = report.galaxyLabsInstalled && !report.prefsReadable;

        PreferenceCategory features = addCategory(screen, getString(R.string.features_tab));
        addSwitchPref(features, getString(R.string.tour_scan),
                labsScan ? getString(R.string.tour_scan_lab)
                : !scanner ? getString(R.string.tour_scan_off)
                : getString(R.string.tour_scan_note),
                scan, scan || (scanner && !labsScan),
                on -> request(h, Config.K_PRO_SCAN, on, unknown, "ProScan"));
        String compatibility = getString(R.string.tour_cam_req);
        addSwitchPref(features, getString(R.string.sg_portrait),
                matched ? getString(R.string.sg_portrait_hint) : compatibility,
                autoPortrait, autoPortrait || matched,
                on -> request(h, Config.K_AUTO_PORTRAIT, on, unknown, getString(R.string.sg_portrait)));
        addSwitchPref(features, "Open Gate",
                labsGate ? getString(R.string.tour_gate_lab)
                : !matched ? compatibility
                : getString(R.string.tour_gate_note),
                gate, gate || (matched && !labsGate),
                on -> request(h, Config.K_CAMERA_OPEN_GATE, on, unknown, "Open Gate"));
        addSwitchPref(features, getString(R.string.tour_fps),
                labsPortrait ? getString(R.string.tour_fps_lab)
                : !matched ? compatibility
                : getString(R.string.tour_fps_note),
                fps, fps || (matched && !labsPortrait),
                on -> request(h, Config.K_PORTRAIT_24, on, unknown, "both Portrait video options"));
        addSwitchPref(features, getString(R.string.tour_cine),
                labsPortrait ? getString(R.string.tour_cine_lab)
                : !matched ? compatibility
                : getString(R.string.tour_cine_note),
                cinema, cinema || (matched && !labsPortrait),
                on -> request(h, BetaSupport.CINEMA, on, unknown, "both Portrait video options"));

        PreferenceCategory setup = addCategory(screen, getString(R.string.tour_setup));
        addActionPref(setup,getString(R.string.tour_hdr),
                getString(R.string.tour_hdr_note),null,
                () -> SeslGlassHelper.showGlassDialog(new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                        .setTitle(getString(R.string.tour_combos))
                        .setMessage(R.string.tour_combo_body)
                        .setPositiveButton(getString(R.string.tour_close),null)));
        if (scan && !labsScan) addActionPref(setup, "ProScan setup",
                "Select Samsung Document Scan in Vector, then reopen it.", null, null);
        if (autoPortrait || (gate && !labsGate) || ((fps || cinema) && !labsPortrait)) {
            addActionPref(setup, "Camera in Vector",
                    "Vector → Modules → OneUi Pro → Camera. Leave the separate Camera preset off.",
                    null, null);
        }
        Intent labs = h.safeLaunchIntent(BetaSupport.LABS);
        if (labs != null && (labsPortrait || labsGate || labsScan)) {
            addNavigationPref(setup, R.drawable.ic_oui_labs_outline, getString(R.string.tour_openlabs),
                    getString(R.string.tour_one), null, () -> open(labs));
        }
        Intent camera = h.safeLaunchIntent(BetaSupport.CAMERA);
        if (camera != null) {
            androidx.preference.Preference shortcut = addNavigationPref(setup,
                    R.drawable.ic_oui_image_outline, getString(R.string.tour_cam_open),
                    getString(R.string.tour_path), null, () -> open(camera));
            try { shortcut.setIcon(ctx.getPackageManager().getApplicationIcon(BetaSupport.CAMERA)); }
            catch (android.content.pm.PackageManager.NameNotFoundException | SecurityException unavailable) {
                MenuArtwork.icon(shortcut, R.drawable.ic_oui_image_outline, MenuArtwork.Tint.PINK);
            }
        }
        if (matched || autoPortrait || gate || fps || cinema) addActionPref(setup, getString(R.string.tour_restart), getString(R.string.tour_save), null,
                () -> h.promptRestartPackages(Collections.singletonList(BetaSupport.CAMERA), false));
        if (setup.getPreferenceCount() == 0) screen.removePreference(setup);

        PreferenceCategory adv = addCategory(screen, getString(R.string.tour_advanced));
        addNavigationPref(adv, R.drawable.ic_oui_labs_outline,
                getString(R.string.tour_advanced),
                getString(R.string.tour_cam_adv),
                null,
                () -> h.navigateToSubPage(new FeatureHubFragments.CameraAdvancedFragment(),
                        "Camera Advanced", "Torch Fix & experimental presets"));

        FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                FullToolsSubFragments.SEC_COMPANIONS,
                getString(R.string.tour_cam_dl));
    }

    private void request(SettingsHost h, String key, boolean on, boolean unknown, String option) {
        if (on && unknown) {
            reloadScreen();
            SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                    .setTitle("Use OneUi Pro for this feature?")
                    .setMessage("Galaxy Labs settings are private. Turn off " + option
                            + " in Galaxy Labs → Camera before continuing.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Already off", (d, w) -> save(h, key, true)));
        } else save(h, key, on);
    }

    private void save(SettingsHost h, String key, boolean on) {
        if (!isAdded()) return;
        if (h.getSpoofPrefs().edit().putBoolean(key, on).commit()) {
            h.onPrefChanged();
            if (!Config.K_PRO_SCAN.equals(key)) h.showToast("Saved. Restart Camera to apply.");
        } else h.showToast("Unable to save. Try again.");
        reloadScreen();
    }

    private void open(Intent intent) {
        try { startActivity(intent); }
        catch (RuntimeException blocked) { if (host() != null) host().showToast("App unavailable."); }
    }
}
