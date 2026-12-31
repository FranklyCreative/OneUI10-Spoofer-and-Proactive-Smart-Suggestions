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
        boolean autoPortrait = prefs.getBoolean(Config.K_AUTO_PORTRAIT, false);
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
        addSwitchPref(features, "Enable ProScan",
                labsScan ? "Galaxy Labs has ProScan selected. Turn it off there before using this switch."
                : !scanner ? "Enable Samsung Document Scan to use ProScan."
                : "Scan two pages at once and get more PDF options and image enhancements.",
                scan, scan || (scanner && !labsScan),
                on -> request(h, Config.K_PRO_SCAN, on, unknown, "ProScan"));
        String compatibility = "Requires Galaxy S26 Ultra SM-S948B, ZZLF and Camera 17.5.02.1.";
        addSwitchPref(features, "Auto portrait in Photo mode",
                !matched ? compatibility : "Experimental. Let Camera suggest background blur for people and pets. "
                        + "Requires Galaxy AI 20271 and Camera support for portrait effects.",
                autoPortrait, autoPortrait || matched,
                on -> save(h, Config.K_AUTO_PORTRAIT, on));
        addSwitchPref(features, "Open Gate",
                labsGate ? "Galaxy Labs has Open Gate selected. Use one module at a time."
                : !matched ? compatibility
                : "Record in 4:3 at 1920 × 1440 pixels and 30 frames per second.",
                gate, gate || (matched && !labsGate),
                on -> request(h, Config.K_CAMERA_OPEN_GATE, on, unknown, "Open Gate"));
        addSwitchPref(features, "24 fps in Portrait video",
                labsPortrait ? "Turn off both Portrait video options in Galaxy Labs before using OneUi Pro."
                : !matched ? compatibility
                : "Show 24 fps in the rear Portrait video resolution picker.",
                fps, fps || (matched && !labsPortrait),
                on -> request(h, Config.K_PORTRAIT_24, on, unknown, "both Portrait video options"));
        addSwitchPref(features, "Cinematic look in Portrait video",
                labsPortrait ? "Galaxy Labs has Portrait video selected. Turn off both Portrait options there first."
                : !matched ? compatibility
                : "Use the rear camera at FHD and 24 fps with HDR video off. Requires 24 fps in Camera.",
                cinema, cinema || (matched && !labsPortrait),
                on -> request(h, BetaSupport.CINEMA, on, unknown, "both Portrait video options"));

        PreferenceCategory setup = addCategory(screen, "Setup");
        addActionPref(setup,"Resolution and HDR",
                "Compare Open Gate, Portrait video and Cinematic look before recording.",null,
                () -> SeslGlassHelper.showGlassDialog(new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                        .setTitle("Camera combinations")
                        .setMessage("Open Gate\n"+ReviewTools.cameraAdvice(Config.K_CAMERA_OPEN_GATE)
                                +"\n\nPortrait video\n"+ReviewTools.cameraAdvice(Config.K_PORTRAIT_24)
                                +"\n\nCinematic look\n"+ReviewTools.cameraAdvice(BetaSupport.CINEMA))
                        .setPositiveButton("Close",null)));
        if (scan && !labsScan) addActionPref(setup, "ProScan setup",
                "Select Samsung Document Scan in Vector, then reopen it.", null, null);
        if (autoPortrait) {
            addActionPref(setup, "Portrait effect in Photo",
                    "Restart Camera and check Photo mode for the blur control. If Camera becomes unstable, "
                    + "turn Auto portrait off here and restart Camera. Portrait video stays unchanged.", null, null);
        }
        if (autoPortrait || (gate && !labsGate) || ((fps || cinema) && !labsPortrait)) {
            addActionPref(setup, "Camera in Vector",
                    "Vector → Modules → OneUi Pro → Camera. Leave the separate Camera preset off.",
                    null, null);
        }
        Intent labs = h.safeLaunchIntent(BetaSupport.LABS);
        if (labs != null && (labsPortrait || labsGate || labsScan)) {
            addNavigationPref(setup, R.drawable.ic_oui_labs_outline, "Open Galaxy Labs",
                    "Use only one module for each Camera feature.", null, () -> open(labs));
        }
        Intent camera = h.safeLaunchIntent(BetaSupport.CAMERA);
        if (camera != null) {
            androidx.preference.Preference shortcut = addNavigationPref(setup,
                    R.drawable.ic_oui_image_outline, "Open Camera",
                    "Pro video → Open Gate, or Portrait video → Video size.", null, () -> open(camera));
            try { shortcut.setIcon(ctx.getPackageManager().getApplicationIcon(BetaSupport.CAMERA)); }
            catch (android.content.pm.PackageManager.NameNotFoundException | SecurityException unavailable) {
                MenuArtwork.icon(shortcut, R.drawable.ic_oui_image_outline, MenuArtwork.Tint.PINK);
            }
        }
        if (matched || autoPortrait || gate || fps || cinema) addActionPref(setup, "Restart Camera", "Save any recording first.", null,
                () -> h.promptRestartPackages(Collections.singletonList(BetaSupport.CAMERA), false));
        if (setup.getPreferenceCount() == 0) screen.removePreference(setup);

        PreferenceCategory adv = addCategory(screen, "Advanced");
        addNavigationPref(adv, R.drawable.ic_oui_labs_outline,
                "Advanced",
                "Built-in Camera Assistant Torch Fix & experimental Camera preset",
                null,
                () -> h.navigateToSubPage(new FeatureHubFragments.CameraAdvancedFragment(),
                        "Camera Advanced", "Torch Fix & experimental presets"));

        FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                FullToolsSubFragments.SEC_COMPANIONS,
                "Built-in Torch Fix, Companion APK Matrix & Galaxy Labs");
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
