package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import java.util.Collections;

/** Native entry points and explicit ownership of the Portrait video option. */
public final class BetaFeaturesFragment extends BaseSeslPrefsFragment {
    static boolean canOpen(Context ctx, Intent route) {
        try {
            ResolveInfo info = ctx.getPackageManager().resolveActivity(route, PackageManager.MATCH_DEFAULT_ONLY);
            return info != null && info.activityInfo != null && info.activityInfo.enabled
                    && info.activityInfo.exported && info.activityInfo.applicationInfo.enabled
                    && (route.getPackage() == null || route.getPackage().equals(info.activityInfo.packageName))
                    && (info.activityInfo.permission == null
                    || ctx.checkSelfPermission(info.activityInfo.permission) == PackageManager.PERMISSION_GRANTED);
        } catch (RuntimeException unavailable) { return false; }
    }

    private void open(Intent intent, String failure) {
        try { startActivity(intent); }
        catch (RuntimeException blocked) { if (host() != null) host().showToast(failure); }
    }

    @Override protected void buildPreferences(@NonNull PreferenceScreen screen) {
        SettingsHost h = host();
        if (h == null) return;
        Context ctx = requireContext();
        GalaxyLabsOverlapHelper.OverlapReport report = GalaxyLabsOverlapHelper.detect(ctx);
        SharedPreferences prefs = h.getSpoofPrefs();
        boolean selected = prefs.getBoolean(BetaSupport.CINEMA, false);
        boolean matched = BetaSupport.matched(ctx);
        boolean occupied = report.overlapsKey(GalaxyLabsOverlapHelper.KEY_CINEMA)
                || report.overlapsKey(GalaxyLabsOverlapHelper.KEY_PORTRAIT);
        PreferenceCategory camera = addCategory(screen, "Camera");
        String summary;
        if (!matched) summary = "Available on Galaxy S26 Ultra SM-S948B, ZZLF and Camera 17.5.02.1 only.";
        else if (occupied) summary = "Galaxy Labs controls Portrait video. Use one module at a time.";
        else summary = "Experimental. Include Samsung Camera in Vector, then restart Camera. Select Portrait video → 24 fps → Quick controls. Camera chooses compatible resolutions.";
        addSwitchPref(camera, "Cinematic look", summary, selected, selected || (matched && !occupied), checked -> {
            if (checked && report.galaxyLabsInstalled && !report.prefsReadable) {
                reloadScreen();
                SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                        .setTitle("Use OneUi Pro for Portrait video?")
                        .setMessage("First turn off Portrait video 24 fps and Cinematic look in Galaxy Labs. This phone does not share their status with OneUi Pro. Leave this off if you already use Galaxy Labs for Camera.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Both are off", (d,w) -> save(h, true)));
            } else save(h, checked);
        });
        Intent cameraLaunch = h.safeLaunchIntent(BetaSupport.CAMERA);
        if (cameraLaunch != null) addNavigationPref(camera, R.drawable.ic_oui_apps_outline, "Open Camera",
                "Try rear FHD at 24 fps first. If 24 fps is missing, leave OneUi Pro off and use Galaxy Labs for both controls.",
                null, () -> open(cameraLaunch, "Camera is unavailable."));
        if (matched || selected) addActionPref(camera, "Restart Camera", "Save any recording first.", null,
                () -> h.promptRestartPackages(Collections.singletonList(BetaSupport.CAMERA), false));

        PreferenceCategory assistant = addCategory(screen, "Proactive assistance");
        Intent personal = new Intent(BetaSupport.PERSONAL).setPackage("com.android.settings");
        Intent general = new Intent(android.provider.Settings.ACTION_VOICE_INPUT_SETTINGS);
        boolean personalReady = canOpen(ctx, personal);
        addNavigationPref(assistant, R.drawable.ic_oui_settings_outline,
                personalReady ? "App access" : "Assistant settings", BetaSupport.assistantSummary(personalReady),
                null, () -> open(personalReady ? personal : general, "Open Settings → Apps → Default apps → Digital assistant."));
        addNavigationPref(assistant, R.drawable.ic_oui_message_bot, "OneUi Pro reply suggestions",
                "Manage allowed apps for notification replies separately from Samsung’s assistant.",
                null, () -> open(new Intent(ctx, SuggestionsSettingsActivity.class).putExtra("show_allowed_apps",true), "Reply settings are unavailable."));

        PreferenceCategory papers = addCategory(screen, "Wallpaper and style");
        addNavigationPref(papers, R.drawable.ic_oui_image_outline, "Galaxy S27 wallpapers",
                "Phone, DeX and Infinity videos from the optional wallpaper pack.",
                null, () -> h.navigateToSubPage(new WallpaperToolsFragment(), "Wallpapers", "Home and Lock screens"));

        PreferenceCategory labs = addCategory(screen, "Galaxy Labs");
        Intent launch = h.safeLaunchIntent(BetaSupport.LABS);
        String version = h.pkgVersion(BetaSupport.LABS);
        String detail = version == null ? "Optional companion for Samsung’s native menus."
                : "Installed " + version + (report.prefsReadable ? " · " + report.describeSummary()
                : " · Verify active features in Galaxy Labs.");
        if (launch != null) addNavigationPref(labs, R.drawable.ic_oui_labs_outline, "Open Galaxy Labs",
                detail, null, () -> open(launch, "Could not open Galaxy Labs."));
        addNavigationPref(labs, R.drawable.ic_oui_info_outline, "0.8.8 release notes",
                launch == null ? detail : "Camera, Proactive assistance and wallpaper compatibility",
                null, () -> h.openUrl("https://github.com/erikhoevik/Galaxy-Labs-Releases/releases/tag/v0.8.8"));
    }

    private void save(SettingsHost h, boolean checked) {
        if (h.getSpoofPrefs().edit().putBoolean(BetaSupport.CINEMA, checked).commit()) {
            h.onPrefChanged();
            h.showToast("Reopen Camera after restarting it.");
        } else h.showToast("Unable to save. Try again.");
        if (isAdded()) reloadScreen();
    }
}
