package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import androidx.annotation.NonNull;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/** Native One UI entry points. */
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
        addNavigationPref(addCategory(screen, "Camera"), R.drawable.ic_oui_image_outline, "Camera",
                "ProScan, Open Gate and Portrait video", null,
                () -> h.navigateToSubPage(new CameraPrefsFragment(), "Camera", ""));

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
        if (h != null) {
            addNavigationPref(assistant, R.drawable.ic_oui_star_outline,
                    ctx.getString(R.string.proactive_toggle_title),
                    ctx.getString(R.string.proactive_page_summary),
                    null, () -> h.navigateToSubPage(new ProactiveAssistanceFragment(),
                            ctx.getString(R.string.proactive_toggle_title),
                            ctx.getString(R.string.proactive_page_subtitle)));
        }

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
        addNavigationPref(labs, R.drawable.ic_oui_info_outline, "Download Galaxy Labs",
                launch == null ? detail : "Eddie’s latest release and notes on GitHub",
                null, () -> h.openUrl(ContributorLinks.LABS_RELEASE));
    }
}
