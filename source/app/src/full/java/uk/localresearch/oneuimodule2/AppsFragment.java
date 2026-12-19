package uk.localresearch.oneuimodule2;

import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatCheckBox;
import androidx.appcompat.widget.SearchView;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.util.EnumMap;

/** Compact app directory. Navigate first, change switches only on the detail page. */
public final class AppsFragment extends BaseSeslPrefsFragment {
    private static final String STATE_QUERY = "apps_query";
    private static final String STATE_SELECTED = "apps_selected";
    private PreferenceCategory available;
    private PreferenceCategory unavailable;
    private PreferenceCategory more;
    private PreferenceCategory empty;
    private boolean running;
    private final EnumMap<AppTopic, Preference> rows = new EnumMap<>(AppTopic.class);
    private final EnumMap<AppTopic, Boolean> selections = new EnumMap<>(AppTopic.class);
    private String query = "";
    private boolean selectedOnly;
    private SearchView search;
    private AppCompatCheckBox filter;

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (state != null) {
            query = state.getString(STATE_QUERY, "");
            selectedOnly = state.getBoolean(STATE_SELECTED, false);
        }
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putString(STATE_QUERY, query == null ? "" : query);
        out.putBoolean(STATE_SELECTED, selectedOnly);
    }

    @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup parent,
                                       @Nullable Bundle state) {
        LinearLayout root = (LinearLayout) inflater.inflate(R.layout.apps_directory, parent, false);
        View prefs = super.onCreateView(inflater, root, state);
        root.addView(prefs, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout controls = root.findViewById(R.id.apps_controls);
        search = root.findViewById(R.id.apps_search);
        filter = root.findViewById(R.id.apps_selected_only);
        // Stack the controls on narrow split screens and at large font sizes.
        android.content.res.Configuration config = getResources().getConfiguration();
        if (config.screenWidthDp < 350 || config.fontScale > 1.18f) {
            controls.setOrientation(LinearLayout.VERTICAL);
            search.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI
                | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        search.setQuery(query, false);
        filter.setChecked(selectedOnly);
        search.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override public boolean onQueryTextSubmit(String text) {
                search.clearFocus();
                return true;
            }
            @Override public boolean onQueryTextChange(String text) {
                query = text == null ? "" : text;
                applyFilter();
                return true;
            }
        });
        filter.setOnCheckedChangeListener((button, checked) -> {
            selectedOnly = checked;
            applyFilter();
        });
        applyFilter();
        return root;
    }

    @Override public void onDestroyView() {
        if (search != null) search.setOnQueryTextListener(null);
        if (filter != null) filter.setOnCheckedChangeListener(null);
        search = null;
        filter = null;
        super.onDestroyView();
    }

    private void resetFilter() {
        query = "";
        selectedOnly = false;
        if (search != null) {
            search.setQuery("", false);
            search.clearFocus();
        }
        if (filter != null) filter.setChecked(false);
        applyFilter();
    }

    private void applyFilter() {
        if (empty == null) return;
        for (AppTopic topic : rows.keySet()) {
            rows.get(topic).setVisible(topic.matches(query, selectedOnly, selections.get(topic)));
        }
        available.setTitle(selectedOnly ? getString(R.string.apps_selected_group) : "Available");
        unavailable.setTitle(selectedOnly ? getString(R.string.apps_selected_unavailable) : "Unavailable");
        boolean hasApps = showGroup(available);
        boolean hasUnavailable = showGroup(unavailable);
        boolean hasMore = showGroup(more);
        boolean noResults = !hasApps && !hasUnavailable && !hasMore;
        empty.setVisible(noResults);
        if (noResults) empty.getPreference(0).setTitle(selectedOnly
                ? R.string.apps_no_selection : R.string.apps_no_match);
    }

    private static boolean showGroup(PreferenceCategory group) {
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            if (group.getPreference(i).isVisible()) {
                group.setVisible(true);
                return true;
            }
        }
        group.setVisible(false);
        return false;
    }

    @Override protected boolean isTopLevelTab() { return true; }

    @Override protected void buildPreferences(@NonNull PreferenceScreen screen) {
        SettingsHost h = host();
        if (h == null) return;
        rows.clear();
        selections.clear();
        SharedPreferences p = h.getSpoofPrefs();
        running = h.isModuleHookActive() && p.getBoolean(Config.K_ENABLED, Config.D_ENABLED);
        if (!running) {
            addNavigationPref(addCategory(screen, null), R.drawable.ic_oui_info_outline,
                    "Check setup", "Review module status and saved settings", null,
                    () -> h.navigateToSubPage(new HomeFragment(), "Setup overview", h.installedVersionName()));
        }
        available = addCategory(screen, "Available");
        unavailable = addCategory(screen, "Unavailable");
        suite(h, AppTopic.SELECT, "com.samsung.android.app.smartcapture", R.drawable.ic_oui_bixby,
                CompatChecker.CAT_AI_SELECT, AiSuiteSubFragment.SUITE_AI_SELECT,
                "Ask Bixby", h.isPresetOn("aiselect"));
        suite(h, AppTopic.CALLS, "com.samsung.android.dialer", R.drawable.ic_oui_call,
                CompatChecker.CAT_MORE_AI, AiSuiteSubFragment.SUITE_MORE_AI,
                "Call recording, Interpreter and media",
                h.isPresetOn("galaxy_ai_more")
                        || p.getBoolean(Config.K_CALL_RECORDING_OTHER_APPS, Config.D_CALL_RECORDING_OTHER_APPS)
                        || p.getBoolean(Config.K_BROWSER_DEV_MENU, Config.D_BROWSER_DEV_MENU));
        boolean gallery = usable(h, "com.sec.android.gallery3d");
        boolean editor = usable(h, "com.sec.android.mimage.photoretouching");
        String photo = AppReadiness.gallery(gallery, editor,
                p.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER),
                h.isPresetOn("samsungapps"), h.isPresetOn("photoeditor"), running);
        boolean supported = h.isCategoryAvailable(CompatChecker.CAT_OBJECT_ERASER);
        boolean photoSelected = p.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER)
                || p.getBoolean(Config.K_LIVE_EFFECT_GS, Config.D_LIVE_EFFECT_GS)
                || p.getBoolean(Config.K_GALLERY_ZOOM_ENHANCER, Config.D_GALLERY_ZOOM_ENHANCER)
                || p.getBoolean(Config.K_GALLERY_LIVE_WALLPAPER, Config.D_GALLERY_LIVE_WALLPAPER)
                || p.getBoolean(Config.K_GALLERY_SHORTS_COUNTRY, Config.D_GALLERY_SHORTS_COUNTRY)
                || p.getBoolean(Config.K_GALLERY_SMART_LASSO, Config.D_GALLERY_SMART_LASSO)
                || p.getBoolean(Config.K_GALLERY_SEARCH_SUMMARY, Config.D_GALLERY_SEARCH_SUMMARY)
                || p.getBoolean(Config.K_GALLERY_CREATE_MOVIE, Config.D_GALLERY_CREATE_MOVIE)
                || p.getBoolean(Config.K_GALLERY_AI_MENU, Config.D_GALLERY_AI_MENU)
                || p.getBoolean(Config.K_VIDEO_TAB, Config.D_VIDEO_TAB)
                || p.getBoolean(Config.K_PRO_SCAN, Config.D_PRO_SCAN)
                || h.isPresetOn("photoeditor");
        String gallerySummary = !gallery || !editor ? photo : !supported
                ? h.unavailableBadge(CompatChecker.CAT_OBJECT_ERASER, "Check Photo Assist compatibility")
                : photo;
        row(gallery && editor && supported, AppTopic.GALLERY, photoSelected, "com.sec.android.gallery3d",
                R.drawable.ic_oui_image_outline, gallerySummary,
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_PHOTO),
                        "Gallery", "Photo Assist, Shorts and Gen video"));
        boolean headline = h.isCategoryAvailable(CompatChecker.CAT_HEADLINE);
        boolean google = usable(h, HeadlineSubFragment.GOOGLE);
        boolean hook = p.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE);
        row(headline && google, AppTopic.GEMINI, hook, HeadlineSubFragment.GEMINI,
                R.drawable.ic_oui_notification_outline, !google ? "Enable or install the Google app"
                        : !headline ? h.unavailableBadge(CompatChecker.CAT_HEADLINE, "Requires a compatible System UI")
                        : hook ? "Headline hook selected · Live needs an ongoing notification" : "Samsung Headline",
                () -> h.navigateToSubPage(new HeadlineSubFragment(), "Samsung Headline", "Gemini Live"));
        suite(h, AppTopic.WRITING, "com.samsung.android.honeyboard", R.drawable.ic_oui_edit,
                CompatChecker.CAT_WRITING_TRANSCRIPT, AiSuiteSubFragment.SUITE_WRITING,
                "Writing and transcripts", p.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE)
                        || h.isPresetOn("writing_assist") || h.isPresetOn("transcript_assist") || h.isPresetOn("bixby"));
        boolean memory = usable(h, "com.samsung.android.app.memory");
        row(memory, AppTopic.COLLECTION, CollectionsKeyStore.countSavedCredentials(requireContext()) > 0,
                "com.samsung.android.app.memory", R.drawable.ic_oui_labs_outline,
                CollectionsKeyStore.buildEntrySummary(requireContext()),
                () -> h.navigateToSubPage(new MyCollectionsAiFragment(), "My Collection", "Manual AI tools"));
        suite(h, AppTopic.BRIEF, "com.samsung.android.smartsuggestions", R.drawable.ic_oui_wallpaper,
                CompatChecker.CAT_NOW_SUITE, AiSuiteSubFragment.SUITE_NOW, "Now Nudge and Ambient",
                p.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE)
                        || p.getBoolean(Config.K_WEATHER_PDE, Config.D_WEATHER_PDE)
                        || h.isPresetOn("now_suite"));
        suite(h, AppTopic.HEALTH, "com.sec.android.app.shealth", R.drawable.ic_oui_samsung_health,
                CompatChecker.CAT_HEALTH_ASSIST, AiSuiteSubFragment.SUITE_HEALTH, "Health Assist",
                p.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST) || h.isPresetOn("health_assist"));
        more = addCategory(screen, "More");
        rows.put(AppTopic.MODULES, addNavigationPref(more, R.drawable.ic_oui_info_outline,
                AppTopic.MODULES.title, "Compare OneUi Pro and Galaxy Labs settings", null,
                () -> h.navigateToSubPage(new ModuleStatusFragment(), "Feature sources", "OneUi Pro and Galaxy Labs")));
        selections.put(AppTopic.MODULES, false);
        rows.put(AppTopic.BETA, addNavigationPref(more, R.drawable.ic_oui_labs_outline,
                AppTopic.BETA.title, "Cinematic look, Proactive assistance and S27 wallpapers", null,
                () -> h.navigateToSubPage(new BetaFeaturesFragment(), "One UI 9.5", "Galaxy Labs compatibility")));
        selections.put(AppTopic.BETA, p.getBoolean(BetaSupport.CINEMA, false));
        rows.put(AppTopic.SETTINGS, addNavigationPref(more, R.drawable.ic_oui_star_outline,
                AppTopic.SETTINGS.title, "Version targets, edge glow and AI tools", null,
                () -> h.navigateToSubPage(new GalaxyAiPrefsFragment(), "Galaxy AI",
                        FlavorUiBridge.buildGalaxyAiSubtitle(p))));
        selections.put(AppTopic.SETTINGS, false); // A directory, never a selected app.
        rows.put(AppTopic.OTHER, addNavigationPref(more, R.drawable.ic_oui_apps_outline, AppTopic.OTHER.title,
                "Clock, Weather, Good Lock and Samsung apps", null,
                () -> h.navigateToSubPage(AppPresetsSubFragment.newInstance(false), "App presets", "Other apps")));
        selections.put(AppTopic.OTHER, h.isPresetOn("test") || h.isPresetOn("camera")
                || h.isPresetOn("goodlock") || h.isPresetOn("samsungapps")
                || h.isPresetOn("smart_view") || h.isPresetOn("edge_panel")
                || p.getBoolean(Config.K_CAMERA_OPEN_GATE, Config.D_CAMERA_OPEN_GATE));
        empty = addCategory(screen, null);
        addActionPref(empty, R.drawable.ic_oui_clear, getString(R.string.apps_no_match),
                getString(R.string.apps_reset_hint), null, this::resetFilter);
        applyFilter();
    }

    private boolean usable(SettingsHost h, String pkg) {
        return h.pkgVersion(pkg) != null && !CompatChecker.isPackageDisabled(requireContext(), pkg);
    }

    private void suite(SettingsHost h, AppTopic topic, String pkg, int fallback, String category,
                       String suite, String detail, boolean selected) {
        boolean supported = h.isCategoryAvailable(category);
        row(supported, topic, selected, pkg, fallback,
                supported ? AppReadiness.feature(true, selected, running) + " · " + detail
                        : h.unavailableBadge(category, "Check compatibility"),
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(suite), topic.title, detail));
    }

    private void row(boolean supported, AppTopic topic, boolean selected, String pkg,
                     int fallback, String summary, Runnable open) {
        Preference item = addNavigationPref(supported ? available : unavailable, fallback,
                topic.title, summary, null, open);
        rows.put(topic, item);
        selections.put(topic, selected);
        try {
            item.setIcon(requireContext().getPackageManager().getApplicationIcon(pkg));
        } catch (PackageManager.NameNotFoundException | SecurityException ignored) {
            // Keep the bundled icon for missing or hidden apps.
        }
    }
}
