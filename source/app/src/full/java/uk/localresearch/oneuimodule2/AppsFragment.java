package uk.localresearch.oneuimodule2;

import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/** Compact app directory. Navigate first, change switches only on the detail page. */
public final class AppsFragment extends BaseSeslPrefsFragment {
    private PreferenceCategory available;
    private PreferenceCategory unavailable;
    private boolean running;

    @Override protected boolean isTopLevelTab() { return true; }

    @Override protected void buildPreferences(@NonNull PreferenceScreen screen) {
        SettingsHost h = host();
        if (h == null) return;
        SharedPreferences p = h.getSpoofPrefs();
        running = h.isModuleHookActive() && p.getBoolean(Config.K_ENABLED, Config.D_ENABLED);
        if (!running) {
            addNavigationPref(addCategory(screen, null), R.drawable.ic_oui_info_outline,
                    "Check setup", "Review module status and saved settings", null,
                    () -> h.navigateToSubPage(new HomeFragment(), "Setup overview", h.installedVersionName()));
        }
        available = addCategory(screen, "Available");
        unavailable = addCategory(screen, "Unavailable");
        suite(h, "AI Select", "com.samsung.android.app.smartcapture", R.drawable.ic_oui_bixby,
                CompatChecker.CAT_AI_SELECT, AiSuiteSubFragment.SUITE_AI_SELECT,
                "Ask Bixby", h.isPresetOn("aiselect"));
        suite(h, "Calls, Browser & Video", "com.samsung.android.dialer", R.drawable.ic_oui_call,
                CompatChecker.CAT_MORE_AI, AiSuiteSubFragment.SUITE_MORE_AI,
                "Interpreter and media", h.isPresetOn("galaxy_ai_more"));
        boolean gallery = usable(h, "com.sec.android.gallery3d");
        boolean editor = usable(h, "com.sec.android.mimage.photoretouching");
        String photo = AppReadiness.gallery(gallery, editor,
                p.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER),
                h.isPresetOn("samsungapps"), h.isPresetOn("photoeditor"), running);
        boolean supported = h.isCategoryAvailable(CompatChecker.CAT_OBJECT_ERASER);
        row(gallery && editor && supported, "Gallery", "com.sec.android.gallery3d",
                R.drawable.ic_oui_image_outline, !supported ? "Check compatibility" : photo + " · Shorts",
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_PHOTO),
                        "Gallery", "Photo Assist and Shorts"));
        boolean headline = h.isCategoryAvailable(CompatChecker.CAT_HEADLINE);
        boolean google = usable(h, HeadlineSubFragment.GOOGLE);
        row(headline && google, "Gemini Live", HeadlineSubFragment.GEMINI, R.drawable.ic_oui_notification_outline,
                !google ? "Check Google app" : headline ? "Samsung Headline" : "Requires a compatible System UI",
                () -> h.navigateToSubPage(new HeadlineSubFragment(), "Samsung Headline", "Gemini Live"));
        suite(h, "Keyboard & Voice Recorder", "com.samsung.android.honeyboard", R.drawable.ic_oui_edit,
                CompatChecker.CAT_WRITING_TRANSCRIPT, AiSuiteSubFragment.SUITE_WRITING,
                "Writing and transcripts", p.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE)
                        || h.isPresetOn("writing_assist") || h.isPresetOn("transcript_assist") || h.isPresetOn("bixby"));
        boolean memory = usable(h, "com.samsung.android.app.memory");
        row(memory, "My Collection", "com.samsung.android.app.memory", R.drawable.ic_oui_labs_outline,
                memory ? CollectionsKeyStore.buildEntrySummary(requireContext()) : "Check My Collection",
                () -> h.navigateToSubPage(new MyCollectionsAiFragment(), "My Collection", "AI provider"));
        suite(h, "Now Brief", "com.samsung.android.smartsuggestions", R.drawable.ic_oui_wallpaper,
                CompatChecker.CAT_NOW_SUITE, AiSuiteSubFragment.SUITE_NOW, "Now Nudge and Ambient",
                p.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE) || h.isPresetOn("now_suite"));
        suite(h, "Samsung Health", "com.sec.android.app.shealth", R.drawable.ic_oui_samsung_health,
                CompatChecker.CAT_HEALTH_ASSIST, AiSuiteSubFragment.SUITE_HEALTH, "Health Assist",
                p.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST) || h.isPresetOn("health_assist"));
        available.setVisible(available.getPreferenceCount() > 0);
        unavailable.setVisible(unavailable.getPreferenceCount() > 0);
        PreferenceCategory other = addCategory(screen, "More");
        addNavigationPref(other, R.drawable.ic_oui_star_outline, "Galaxy AI settings",
                "All switches, target software and effects", null,
                () -> h.navigateToSubPage(new GalaxyAiPrefsFragment(), "Galaxy AI",
                        FlavorUiBridge.buildGalaxyAiSubtitle(p)));
        addNavigationPref(other, R.drawable.ic_oui_apps_outline, "Other apps",
                "Clock, Weather, Good Lock and Samsung apps", null,
                () -> h.navigateToSubPage(AppPresetsSubFragment.newInstance(false), "App presets", "Other apps"));
    }

    private boolean usable(SettingsHost h, String pkg) {
        return h.pkgVersion(pkg) != null && !CompatChecker.isPackageDisabled(requireContext(), pkg);
    }

    private void suite(SettingsHost h, String title, String pkg, int fallback, String category,
                       String suite, String detail, boolean selected) {
        boolean supported = h.isCategoryAvailable(category);
        row(supported, title, pkg, fallback,
                supported ? AppReadiness.feature(true, selected, running) + " · " + detail
                        : h.unavailableBadge(category, "Check compatibility"),
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(suite), title, detail));
    }

    private void row(boolean supported, String label, String pkg, int fallback,
                     String summary, Runnable open) {
        Preference item = addNavigationPref(supported ? available : unavailable, fallback,
                label, summary, null, open);
        try {
            item.setIcon(requireContext().getPackageManager().getApplicationIcon(pkg));
        } catch (PackageManager.NameNotFoundException | SecurityException ignored) {
            // Keep the bundled icon for missing or hidden apps.
        }
    }
}
