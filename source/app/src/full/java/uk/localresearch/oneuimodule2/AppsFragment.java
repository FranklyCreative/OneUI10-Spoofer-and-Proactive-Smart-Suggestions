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
import androidx.appcompat.widget.AppCompatEditText;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.util.EnumMap;

/**
 * Beginner-friendly Home directory organised into clear Start Here actions and plain-English
 * sub-menus, while preserving instant FeatureSearch across all OneUi Pro settings.
 */
public final class AppsFragment extends BaseSeslPrefsFragment {
    private static final String STATE_QUERY = "apps_query";
    private static final String STATE_SELECTED = "apps_selected";

    static final String CAT_AI_GLOWS = "ai_glows_proactive";
    static final String CAT_CAMERA_APPS = "camera_gallery_apps";
    static final String CAT_SYSTEM_ADV = "system_advanced";

    private PreferenceCategory startHere;
    private PreferenceCategory browseCategories;
    private PreferenceCategory quickAccess;
    private PreferenceCategory searchTopics;
    private PreferenceCategory empty;
    private boolean running;
    private final EnumMap<AppTopic, Preference> rows = new EnumMap<>(AppTopic.class);
    private String query = "";
    private boolean selectedOnly;
    private boolean searching;
    private View controls;
    private AppCompatEditText search;
    private View clear;
    private PreferenceCategory matches;
    private java.util.Map<String, ?> saved = java.util.Collections.emptyMap();
    private java.util.List<FeatureSearch> found = java.util.Collections.emptyList();
    private AppCompatCheckBox filter;

    @Override
    boolean closeSearch() {
        if (!searching || controls == null) return false;
        closeKeyboard();
        resetFilter();
        searching = false;
        controls.setVisibility(View.GONE);
        return true;
    }

    private void openSearch(boolean practice) {
        searching = true;
        controls.setVisibility(View.VISIBLE);
        ((SettingsActivity) requireActivity()).collapseForSearch();
        if (practice) {
            filter.setChecked(false);
            search.setText("Photo Assist");
            search.setSelection(search.length());
            closeKeyboard();
        } else {
            search.post(() -> {
                if (search == null || !searching || !isResumed() || isHidden()) return;
                search.requestFocus();
                requireContext().getSystemService(android.view.inputmethod.InputMethodManager.class)
                        .showSoftInput(search, 0);
            });
        }
    }

    @Override
    public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (state != null) {
            searching = state.getBoolean("searching", false);
            query = state.getString(STATE_QUERY, "");
            selectedOnly = state.getBoolean(STATE_SELECTED, false);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("searching", searching);
        out.putString(STATE_QUERY, query == null ? "" : query);
        out.putBoolean(STATE_SELECTED, selectedOnly);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup parent,
                             @Nullable Bundle state) {
        LinearLayout root = (LinearLayout) inflater.inflate(R.layout.apps_directory, parent, false);
        View prefs = super.onCreateView(inflater, root, state);
        root.addView(prefs, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout controls = root.findViewById(R.id.apps_controls);
        this.controls = controls;
        controls.setVisibility(searching ? View.VISIBLE : View.GONE);
        search = root.findViewById(R.id.apps_search);
        filter = root.findViewById(R.id.apps_selected_only);
        clear = root.findViewById(R.id.apps_clear);
        LinearLayout field = root.findViewById(R.id.apps_field);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI
                | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        search.setOnFocusChangeListener((v, focused) -> {
            if (focused && getActivity() instanceof SettingsActivity) {
                ((SettingsActivity) getActivity()).collapseForSearch();
            }
        });
        search.setText(query);
        search.setSelection(query.length());
        filter.setChecked(selectedOnly);
        clear.setOnClickListener(v -> search.setText(""));
        field.setOnClickListener(v -> {
            search.requestFocus();
            requireContext().getSystemService(android.view.inputmethod.InputMethodManager.class)
                    .showSoftInput(search, 0);
        });
        search.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            if (!query.isEmpty() && found.size() == 1) openResult(found.get(0));
            else closeKeyboard();
            return true;
        });
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(android.text.Editable s) {
                query = s.toString();
                applyFilter();
                if (getListView() != null) getListView().scrollToPosition(0);
            }
        });
        filter.setOnCheckedChangeListener((button, checked) -> {
            selectedOnly = checked;
            applyFilter();
            if (getListView() != null) getListView().scrollToPosition(0);
        });
        applyFilter();
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        getParentFragmentManager().setFragmentResultListener("practice_search", getViewLifecycleOwner(),
                (key, result) -> openSearch(true));
        getParentFragmentManager().setFragmentResultListener("open_search", getViewLifecycleOwner(),
                (key, result) -> openSearch(false));
    }

    @Override
    public void onDestroyView() {
        controls = null;
        clear = null;
        if (filter != null) filter.setOnCheckedChangeListener(null);
        search = null;
        filter = null;
        super.onDestroyView();
    }

    private void resetFilter() {
        query = "";
        selectedOnly = false;
        if (search != null) {
            search.setText("");
            search.clearFocus();
        }
        if (filter != null) filter.setChecked(false);
        applyFilter();
    }

    private void closeKeyboard() {
        if (search == null) return;
        requireContext().getSystemService(android.view.inputmethod.InputMethodManager.class)
                .hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.clearFocus();
    }

    private void openResult(FeatureSearch hit) {
        SettingsHost h = host();
        if (h == null || !isResumed() || isHidden()) return;
        closeKeyboard();
        BaseSeslPrefsFragment page;
        switch (hit.group) {
            case SYSTEM: page = new SystemPrefsFragment(); break;
            case COLLECTION: page = new MyCollectionsAiFragment(); break;
            case TOOLS:
                page = new ToolsPrefsFragment();
                Bundle section = new Bundle();
                section.putString("section", hit.section);
                page.setArguments(section);
                break;
            case SELECT: page = AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_AI_SELECT); break;
            case CALLS: page = AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_MORE_AI); break;
            case CAMERA: page = new CameraPrefsFragment(); break;
            case GALLERY: page = AiSuiteSubFragment.newInstance(
                    hit.section == null ? AiSuiteSubFragment.SUITE_PHOTO : hit.section); break;
            case GEMINI: page = new HeadlineSubFragment(); break;
            case WRITING: page = AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_WRITING); break;
            case HEALTH: page = AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_HEALTH); break;
            case BRIEF: page = AiSuiteSubFragment.newInstance(
                    hit.key != null && hit.key.startsWith("brief_") ? "brief_options" : AiSuiteSubFragment.SUITE_NOW); break;
            case BETA:
                page = (Config.K_PROACTIVE_ASSISTANCE.equals(hit.key)
                        || Config.K_PROACTIVE_FLOATING_POPUP.equals(hit.key)
                        || Config.K_BIXBY_WEB_AUTOMATION.equals(hit.key)
                        || Config.K_BIXBY_BROWSER_BRIDGE.equals(hit.key)
                        || Config.K_PAC_GEMINI_PROVIDER.equals(hit.key))
                        ? new ProactiveAssistanceFragment() : new BetaFeaturesFragment();
                break;
            case SETTINGS: page = Config.K_EDGE_GLOW.equals(hit.key) ? new GalaxyAiPrefsFragment() : new AiCoreSubFragment(); break;
            case OTHER: page = AppPresetsSubFragment.newInstance(false); break;
            default: return;
        }
        Bundle args = page.getArguments() == null ? new Bundle() : new Bundle(page.getArguments());
        args.putString("search_row", hit.title);
        page.setArguments(args);
        h.navigateToSubPage(page, hit.group.title, "Search result");
    }

    private void applyFilter() {
        if (empty == null) return;
        boolean browsing = query.isEmpty() && !selectedOnly;
        if (startHere != null) startHere.setVisible(browsing);
        if (browseCategories != null) browseCategories.setVisible(browsing);
        if (quickAccess != null) quickAccess.setVisible(browsing);
        if (clear != null) clear.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);

        if (browsing) {
            matches.removeAll();
            matches.setVisible(false);
            if (searchTopics != null) searchTopics.setVisible(false);
            empty.setVisible(false);
            return;
        }

        found = FeatureSearch.find(query, selectedOnly, saved);
        matches.removeAll();
        java.util.EnumSet<AppTopic> covered = java.util.EnumSet.noneOf(AppTopic.class);
        for (FeatureSearch hit : found) {
            covered.add(hit.group);
            String detail = hit.group.title + (hit.key == null ? "" : hit.on(saved) ? "  \u00b7  On" : "  \u00b7  Off");
            Preference match = addNavigationPref(matches, 0, hit.title, detail, null, () -> openResult(hit));
            Preference source = rows.get(hit.group);
            android.graphics.drawable.Drawable art = source == null ? null : source.getIcon();
            if (art != null && art.getConstantState() != null) {
                match.setIcon(art.getConstantState().newDrawable(getResources()).mutate());
                match.setIconSpaceReserved(true);
            } else {
                MenuArtwork.section(match, hit.group.title);
            }
        }
        matches.setTitle(selectedOnly ? "Enabled switches" : "Features and settings");
        matches.setVisible(!found.isEmpty());

        boolean hasTopics = false;
        for (AppTopic topic : rows.keySet()) {
            boolean show = !selectedOnly && !covered.contains(topic) && topic.matches(query, false, false);
            rows.get(topic).setVisible(show);
            if (show) hasTopics = true;
        }
        if (searchTopics != null) searchTopics.setVisible(hasTopics);

        boolean noResults = found.isEmpty() && !hasTopics;
        empty.setVisible(noResults);
        if (noResults) {
            empty.getPreference(0).setTitle(selectedOnly
                    ? R.string.apps_no_selection : R.string.apps_no_match);
        }
    }

    @Override
    protected boolean isTopLevelTab() {
        return true;
    }

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        SettingsHost h = host();
        if (h == null) return;
        rows.clear();
        SharedPreferences p = h.getSpoofPrefs();
        java.util.Map<String, Object> current = new java.util.HashMap<>(p.getAll());
        current.put(FeatureSearch.ALERT, ReleaseAlertJob.enabled(requireContext()));
        saved = current;
        running = h.isModuleHookActive() && p.getBoolean(Config.K_ENABLED, Config.D_ENABLED);

        matches = addCategory(screen, "Features and settings");

        // 1. Start here: always at the top so first-time users know what to do first.
        startHere = addCategory(screen, "Start here");
        Preference guideRow = addNavigationPref(startHere, R.drawable.ic_oui_help,
                "Guided setup (step by step)",
                running ? "Follow the 3-step setup guide or replay the welcome tour"
                        : "New to OneUi Pro? Follow 3 easy steps to get set up",
                null,
                () -> h.navigateToSubPage(new FullToolsSubFragments.WalkthroughFragment(),
                        "Guided setup", "Step-by-step setup"));
        MenuArtwork.icon(guideRow, R.drawable.ic_oui_help, MenuArtwork.Tint.SKY);

        Preference dlRow = addNavigationPref(startHere, R.drawable.ic_oui_download_circle_outline,
                "Download modules & tools",
                "Official links for KernelSU, Vector, Shizuku, Galaxy Labs & AI models",
                null,
                () -> h.navigateToSubPage(new FullToolsSubFragments.SetupDownloadsFragment(),
                        "Modules & downloads", "Official tools & links"));
        MenuArtwork.icon(dlRow, R.drawable.ic_oui_download_circle_outline, MenuArtwork.Tint.MINT);

        Preference overviewRow = addNavigationPref(startHere, R.drawable.ic_oui_home_outline,
                "Setup overview & status",
                running ? "Hooks active · Review phone readiness, quick actions & advisories"
                        : "Check why hooks are paused and see what needs enabling",
                null,
                () -> h.navigateToSubPage(new HomeFragment(), "Setup overview", h.installedVersionName()));
        MenuArtwork.icon(overviewRow, R.drawable.ic_oui_home_outline, MenuArtwork.Tint.PURPLE);

        if (!running) {
            Preference tourRow = addNavigationPref(startHere, R.drawable.ic_oui_info_outline,
                    "Six-step installation tour",
                    "Interactive walkthrough showing Vector scope and safe restart rules",
                    null,
                    () -> WelcomeTour.open(getParentFragmentManager()));
            MenuArtwork.icon(tourRow, R.drawable.ic_oui_info_outline, MenuArtwork.Tint.ORANGE);
        }

        // 2. Beginner-friendly sub-menus grouping features in plain English.
        browseCategories = addCategory(screen, "Explore features");

        Preference aiMenu = addNavigationPref(browseCategories, R.drawable.ic_oui_star_outline,
                "AI, Glows & Proactive",
                "Now Bar & Headline glows, floating Proactive popup, Gemini Live, Now Brief, Bixby & Writing",
                null,
                () -> h.navigateToSubPage(CategorySubFragment.newInstance(CAT_AI_GLOWS),
                        "AI, Glows & Proactive", "Glows, Gemini & assistants"));
        MenuArtwork.icon(aiMenu, R.drawable.ic_oui_star_outline, MenuArtwork.Tint.PURPLE);

        Preference mediaMenu = addNavigationPref(browseCategories, R.drawable.ic_oui_image_outline,
                "Camera, Gallery & Apps",
                "Camera ProScan & Open Gate, Photo Assist & Shorts, Calls & Browser, Samsung Health",
                null,
                () -> h.navigateToSubPage(CategorySubFragment.newInstance(CAT_CAMERA_APPS),
                        "Camera, Gallery & Apps", "Camera, media & health"));
        MenuArtwork.icon(mediaMenu, R.drawable.ic_oui_image_outline, MenuArtwork.Tint.PINK);

        Preference sysMenu = addNavigationPref(browseCategories, R.drawable.ic_oui_settings_outline,
                "System & Advanced",
                "Feature sources, One UI 9.5 & wallpapers, Galaxy AI settings, other apps & unavailable items",
                null,
                () -> h.navigateToSubPage(CategorySubFragment.newInstance(CAT_SYSTEM_ADV),
                        "System & Advanced", "Targets, presets & sources"));
        MenuArtwork.icon(sysMenu, R.drawable.ic_oui_settings_outline, MenuArtwork.Tint.SKY);

        // 3. Popular shortcuts (1 tap to Chris's most-used glowing & proactive pages).
        quickAccess = addCategory(screen, "Popular shortcuts");
        boolean proactiveOn = p.getBoolean(Config.K_PROACTIVE_ASSISTANCE, Config.D_PROACTIVE_ASSISTANCE);
        boolean popupOn = proactiveOn && p.getBoolean(Config.K_PROACTIVE_FLOATING_POPUP, Config.D_PROACTIVE_FLOATING_POPUP);
        Preference proQuick = addNavigationPref(quickAccess, R.drawable.ic_oui_message_bot,
                "Proactive Assistance & Floating Popup",
                popupOn ? "On · Glowing floating card & notification chips active"
                        : proactiveOn ? "On · Notification chips active (tap to enable floating popup)"
                        : "Get glowing Gemini reply & action chips across your apps",
                null,
                () -> h.navigateToSubPage(new ProactiveAssistanceFragment(),
                        "Proactive Assistance", "Gemini chips, popup & Bixby"));
        MenuArtwork.icon(proQuick, R.drawable.ic_oui_message_bot, MenuArtwork.Tint.ORANGE);

        boolean nowBarOn = p.getBoolean(Config.K_NOW_BAR_AGSL_GLOW, Config.D_NOW_BAR_AGSL_GLOW);
        boolean geminiOn = p.getBoolean(Config.K_HEADLINE_GEMINI_LIVE, Config.D_HEADLINE_GEMINI_LIVE);
        Preference glowQuick = addNavigationPref(quickAccess, R.drawable.ic_oui_edge_light,
                "Now Bar Glow & Gemini Live",
                (nowBarOn ? "Now Bar glow On" : "Now Bar glow Off")
                        + " · " + (geminiOn ? "Gemini Live On" : "Gemini Live Off"),
                null,
                () -> h.navigateToSubPage(new HeadlineSubFragment(),
                        "Now Bar Glow & Gemini Live", "Lock screen & status bar"));
        MenuArtwork.icon(glowQuick, R.drawable.ic_oui_edge_light, MenuArtwork.Tint.MINT);

        // Hidden topic index used strictly during live search so every AppTopic remains searchable.
        searchTopics = addCategory(screen, "Matching pages");
        registerSearchTopic(h, AppTopic.GEMINI, HeadlineSubFragment.GEMINI, R.drawable.ic_oui_notification_outline,
                "Now Bar glow, Gemini Live and Headline pills",
                () -> h.navigateToSubPage(new HeadlineSubFragment(), "Samsung Headline", "Gemini Live"));
        registerSearchTopic(h, AppTopic.BRIEF, "com.samsung.android.smartsuggestions", R.drawable.ic_oui_wallpaper,
                "Now Brief, Now Nudge and Ambient suggestions",
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_NOW),
                        AppTopic.BRIEF.title, "Now Nudge and Ambient"));
        registerSearchTopic(h, AppTopic.SELECT, "com.samsung.android.app.smartcapture", R.drawable.ic_oui_bixby,
                "AI Select and Ask Bixby tools",
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_AI_SELECT),
                        AppTopic.SELECT.title, "Ask Bixby"));
        registerSearchTopic(h, AppTopic.WRITING, "com.samsung.android.honeyboard", R.drawable.ic_oui_edit,
                "Writing Assist and Voice Recorder transcripts",
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_WRITING),
                        AppTopic.WRITING.title, "Writing and transcripts"));
        registerSearchTopic(h, AppTopic.COLLECTION, "com.samsung.android.app.memory", R.drawable.ic_oui_labs_outline,
                "Manual AI provider settings for My Collection",
                () -> h.navigateToSubPage(new MyCollectionsAiFragment(), "My Collection", "Manual AI tools"));
        registerSearchTopic(h, AppTopic.CAMERA, BetaSupport.CAMERA, R.drawable.ic_oui_image_outline,
                "ProScan, Open Gate and 24 fps Portrait video",
                () -> h.navigateToSubPage(new CameraPrefsFragment(), "Camera", ""));
        registerSearchTopic(h, AppTopic.GALLERY, "com.sec.android.gallery3d", R.drawable.ic_oui_image_outline,
                "Photo Assist, Shorts, Recompose and Gen video",
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_PHOTO),
                        "Gallery", "Photo Assist, Shorts and Gen video"));
        registerSearchTopic(h, AppTopic.CALLS, "com.samsung.android.dialer", R.drawable.ic_oui_call,
                "Call recording, Live Translate, Browser and Video",
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_MORE_AI),
                        AppTopic.CALLS.title, "Call recording, Interpreter and media"));
        registerSearchTopic(h, AppTopic.HEALTH, "com.sec.android.app.shealth", R.drawable.ic_oui_samsung_health,
                "Health Assist and Mood analysis",
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_HEALTH),
                        AppTopic.HEALTH.title, "Health Assist"));
        registerSearchTopic(h, AppTopic.MODULES, "", R.drawable.ic_oui_info_outline,
                "See which app controls each feature",
                () -> h.navigateToSubPage(new ModuleStatusFragment(), "Feature sources", "OneUi Pro and Galaxy Labs"));
        registerSearchTopic(h, AppTopic.BETA, "", R.drawable.ic_oui_labs_outline,
                "Proactive assistance, Bixby automation and wallpapers",
                () -> h.navigateToSubPage(new BetaFeaturesFragment(), "One UI 9.5", "Galaxy Labs compatibility"));
        registerSearchTopic(h, AppTopic.SETTINGS, "", R.drawable.ic_oui_star_outline,
                "Version targets, edge glow and connected AI tools",
                () -> h.navigateToSubPage(new GalaxyAiPrefsFragment(), "Galaxy AI",
                        FlavorUiBridge.buildGalaxyAiSubtitle(p)));
        registerSearchTopic(h, AppTopic.OTHER, "", R.drawable.ic_oui_apps_outline,
                "Clock, Weather, Good Lock and other Samsung apps",
                () -> h.navigateToSubPage(AppPresetsSubFragment.newInstance(false), "App presets", "Other apps"));

        empty = addCategory(screen, null);
        addActionPref(empty, R.drawable.ic_oui_clear, getString(R.string.apps_no_match),
                getString(R.string.apps_reset_hint), null, this::resetFilter);
        applyFilter();
    }

    private void registerSearchTopic(SettingsHost h, AppTopic topic, String pkg,
                                     int fallback, String summary, Runnable open) {
        Preference item = addNavigationPref(searchTopics, fallback, topic.title, summary, null, open);
        rows.put(topic, item);
        applyTopicIcon(requireContext(), item, topic, pkg, fallback);
    }

    static void applyTopicIcon(android.content.Context ctx, Preference item, AppTopic topic,
                               String pkg, int fallback) {
        if (pkg != null && !pkg.isEmpty()) {
            try {
                PackageManager pm = ctx.getPackageManager();
                android.content.pm.ApplicationInfo app = pm.getApplicationInfo(pkg, 0);
                if (app.icon != 0) {
                    item.setIcon(pm.getApplicationIcon(app));
                    return;
                }
            } catch (Throwable ignored) {}
        }
        MenuArtwork.Tint tone;
        switch (topic) {
            case CAMERA: case GALLERY: tone = MenuArtwork.Tint.PINK; break;
            case HEALTH: case CALLS: case MODULES: tone = MenuArtwork.Tint.MINT; break;
            case SELECT: case GEMINI: case SETTINGS: tone = MenuArtwork.Tint.PURPLE; break;
            case BRIEF: case BETA: tone = MenuArtwork.Tint.ORANGE; break;
            default: tone = MenuArtwork.Tint.SKY;
        }
        MenuArtwork.icon(item, fallback, tone);
    }

    /** Dedicated plain-English sub-menu page for each Home category. */
    public static final class CategorySubFragment extends BaseSeslPrefsFragment {
        private static final String ARG_CAT = "apps_category";
        private boolean expandedUnavailable;

        static CategorySubFragment newInstance(String category) {
            CategorySubFragment f = new CategorySubFragment();
            Bundle b = new Bundle();
            b.putString(ARG_CAT, category);
            f.setArguments(b);
            return f;
        }

        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
            SettingsHost h = host();
            if (h == null) return;
            SharedPreferences p = h.getSpoofPrefs();
            boolean running = h.isModuleHookActive() && p.getBoolean(Config.K_ENABLED, Config.D_ENABLED);
            String cat = getArguments() != null ? getArguments().getString(ARG_CAT, CAT_AI_GLOWS) : CAT_AI_GLOWS;

            if (CAT_AI_GLOWS.equals(cat)) {
                buildAiCategory(screen, h, p, running);
            } else if (CAT_CAMERA_APPS.equals(cat)) {
                buildMediaCategory(screen, h, p, running);
            } else {
                buildSystemCategory(screen, h, p, running);
            }
        }

        private void buildAiCategory(PreferenceScreen screen, SettingsHost h, SharedPreferences p, boolean running) {
            PreferenceCategory glows = addCategory(screen, "Glows & Live Assistants");
            boolean nowBarOn = p.getBoolean(Config.K_NOW_BAR_AGSL_GLOW, Config.D_NOW_BAR_AGSL_GLOW);
            boolean geminiOn = p.getBoolean(Config.K_HEADLINE_GEMINI_LIVE, Config.D_HEADLINE_GEMINI_LIVE);
            addTopicRow(glows, AppTopic.GEMINI, HeadlineSubFragment.GEMINI, R.drawable.ic_oui_notification_outline,
                    "Now Bar Glow & Gemini Live",
                    "Lock-screen Now Bar AGSL glow, Gemini Live pills, and status-bar AI effects ("
                            + (nowBarOn ? "Now Bar On" : "Now Bar Off") + ", "
                            + (geminiOn ? "Gemini Live On" : "Gemini Live Off") + ")",
                    () -> h.navigateToSubPage(new HeadlineSubFragment(), "Samsung Headline", "Gemini Live"));

            boolean proactiveOn = p.getBoolean(Config.K_PROACTIVE_ASSISTANCE, Config.D_PROACTIVE_ASSISTANCE);
            boolean popupOn = proactiveOn && p.getBoolean(Config.K_PROACTIVE_FLOATING_POPUP, Config.D_PROACTIVE_FLOATING_POPUP);
            Preference proRow = addNavigationPref(glows, R.drawable.ic_oui_message_bot,
                    "Proactive Assistance & Floating Popup",
                    "Glowing Gemini reply & action chips, floating popup above apps, Bixby browser automation, and PAC ("
                            + (popupOn ? "Popup On" : proactiveOn ? "Chips On" : "Off") + ")",
                    null,
                    () -> h.navigateToSubPage(new ProactiveAssistanceFragment(),
                            "Proactive Assistance", "Gemini chips, popup & Bixby"));
            MenuArtwork.icon(proRow, R.drawable.ic_oui_message_bot, MenuArtwork.Tint.ORANGE);

            PreferenceCategory suites = addCategory(screen, "Samsung AI Suites");
            addSuiteRow(suites, h, running, AppTopic.BRIEF, "com.samsung.android.smartsuggestions",
                    R.drawable.ic_oui_wallpaper, CompatChecker.CAT_NOW_SUITE, AiSuiteSubFragment.SUITE_NOW,
                    "Daily summaries, Now Nudge suggestions and Ambient widgets",
                    p.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE)
                            || p.getBoolean(Config.K_WEATHER_PDE, Config.D_WEATHER_PDE)
                            || h.isPresetOn("now_suite"));
            addSuiteRow(suites, h, running, AppTopic.SELECT, "com.samsung.android.app.smartcapture",
                    R.drawable.ic_oui_bixby, CompatChecker.CAT_AI_SELECT, AiSuiteSubFragment.SUITE_AI_SELECT,
                    "On-screen AI Select tools and Ask Bixby compatibility checks",
                    h.isPresetOn("aiselect"));
            addSuiteRow(suites, h, running, AppTopic.WRITING, "com.samsung.android.honeyboard",
                    R.drawable.ic_oui_edit, CompatChecker.CAT_WRITING_TRANSCRIPT, AiSuiteSubFragment.SUITE_WRITING,
                    "Samsung Keyboard Writing Assist and Voice Recorder AI transcripts",
                    p.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE)
                            || h.isPresetOn("writing_assist") || h.isPresetOn("transcript_assist") || h.isPresetOn("bixby"));
            addTopicRow(suites, AppTopic.COLLECTION, "com.samsung.android.app.memory", R.drawable.ic_oui_labs_outline,
                    AppTopic.COLLECTION.title,
                    "Connect your own Gemini, OpenAI, or Claude API key to My Collection ("
                            + CollectionsKeyStore.buildEntrySummary(requireContext()) + ")",
                    () -> h.navigateToSubPage(new MyCollectionsAiFragment(), "My Collection", "Manual AI tools"));
        }

        private void buildMediaCategory(PreferenceScreen screen, SettingsHost h, SharedPreferences p, boolean running) {
            PreferenceCategory photoCat = addCategory(screen, "Camera & Gallery");
            addTopicRow(photoCat, AppTopic.CAMERA, BetaSupport.CAMERA, R.drawable.ic_oui_image_outline,
                    AppTopic.CAMERA.title,
                    "Document ProScan, Open Gate 4:3 video, 24 fps Portrait video, and Cinematic look",
                    () -> h.navigateToSubPage(new CameraPrefsFragment(), "Camera", ""));

            boolean gallery = usable(h, "com.sec.android.gallery3d");
            boolean editor = usable(h, "com.sec.android.mimage.photoretouching");
            String photo = AppReadiness.gallery(gallery, editor,
                    p.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER),
                    h.isPresetOn("samsungapps"), h.isPresetOn("photoeditor"), running);
            addTopicRow(photoCat, AppTopic.GALLERY, "com.sec.android.gallery3d", R.drawable.ic_oui_image_outline,
                    "Gallery & Photo Assist",
                    "Object Eraser, Recompose, Shorts, Gen video, and Creative Studio · " + photo,
                    () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_PHOTO),
                            "Gallery", "Photo Assist, Shorts and Gen video"));

            PreferenceCategory appsCat = addCategory(screen, "Calls, Browser & Health");
            addSuiteRow(appsCat, h, running, AppTopic.CALLS, "com.samsung.android.dialer",
                    R.drawable.ic_oui_call, CompatChecker.CAT_MORE_AI, AiSuiteSubFragment.SUITE_MORE_AI,
                    "Call recording in other apps, Live Translate, Browser dev menu, and Studio media",
                    h.isPresetOn("galaxy_ai_more")
                            || p.getBoolean(Config.K_CALL_RECORDING_OTHER_APPS, Config.D_CALL_RECORDING_OTHER_APPS)
                            || p.getBoolean(Config.K_BROWSER_DEV_MENU, Config.D_BROWSER_DEV_MENU));
            addSuiteRow(appsCat, h, running, AppTopic.HEALTH, "com.sec.android.app.shealth",
                    R.drawable.ic_oui_samsung_health, CompatChecker.CAT_HEALTH_ASSIST, AiSuiteSubFragment.SUITE_HEALTH,
                    "Energy Score, Health Assist, and Mood analysis shortcuts",
                    p.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST) || h.isPresetOn("health_assist"));
        }

        private void buildSystemCategory(PreferenceScreen screen, SettingsHost h, SharedPreferences p, boolean running) {
            PreferenceCategory sysCat = addCategory(screen, "System, Targets & Presets");
            addTopicRow(sysCat, AppTopic.SETTINGS, "", R.drawable.ic_oui_star_outline,
                    AppTopic.SETTINGS.title,
                    "Set One UI / Galaxy AI version targets, screen-edge aurora glow, and connected tools",
                    () -> h.navigateToSubPage(new GalaxyAiPrefsFragment(), "Galaxy AI",
                            FlavorUiBridge.buildGalaxyAiSubtitle(p)));
            addTopicRow(sysCat, AppTopic.BETA, "", R.drawable.ic_oui_labs_outline,
                    "One UI 9.5 & Wallpapers",
                    "Galaxy S27 wallpapers, Proactive Assistance hub, and Galaxy Labs compatibility",
                    () -> h.navigateToSubPage(new BetaFeaturesFragment(), "One UI 9.5", "Galaxy Labs compatibility"));
            addTopicRow(sysCat, AppTopic.MODULES, "", R.drawable.ic_oui_info_outline,
                    AppTopic.MODULES.title,
                    "Check whether OneUi Pro or Galaxy Labs controls each feature to avoid conflicts",
                    () -> h.navigateToSubPage(new ModuleStatusFragment(), "Feature sources", "OneUi Pro and Galaxy Labs"));
            addTopicRow(sysCat, AppTopic.OTHER, "", R.drawable.ic_oui_apps_outline,
                    "Other Samsung apps",
                    "Clock, Weather, Good Lock modules, SoundAssistant, Smart View, and Edge panels",
                    () -> h.navigateToSubPage(AppPresetsSubFragment.newInstance(false), "App presets", "Other apps"));

            PreferenceCategory unavailCat = addCategory(screen, "Unavailable on this phone");
            java.util.List<String[]> missing = new java.util.ArrayList<>();
            checkMissing(h, missing, "Gallery & Photo Editor", "com.sec.android.gallery3d");
            checkMissing(h, missing, "Samsung Camera", BetaSupport.CAMERA);
            checkMissing(h, missing, "Samsung Health", "com.sec.android.app.shealth");
            checkMissing(h, missing, "Smart Suggestions (Now Brief)", "com.samsung.android.smartsuggestions");
            checkMissing(h, missing, "My Collection (Memory)", "com.samsung.android.app.memory");
            if (missing.isEmpty()) {
                addActionPref(unavailCat, R.drawable.ic_oui_checkbox_checked_outline,
                        "All core Samsung apps detected",
                        "No missing companion packages on this device.", R.color.oneui_success, null);
            } else {
                addNavigationPref(unavailCat, R.drawable.ic_oui_apps_outline,
                        expandedUnavailable ? "Hide unavailable apps"
                                : "Show unavailable apps (" + missing.size() + ")",
                        "Packages not installed or disabled on this phone",
                        null, () -> {
                            expandedUnavailable = !expandedUnavailable;
                            reloadScreen();
                        });
                if (expandedUnavailable) {
                    for (String[] m : missing) {
                        addActionPref(unavailCat, R.drawable.ic_oui_info_outline, m[0],
                                "Package missing or disabled: " + m[1], null, null);
                    }
                }
            }
        }

        private void checkMissing(SettingsHost h, java.util.List<String[]> out, String label, String pkg) {
            if (!usable(h, pkg)) out.add(new String[]{label, pkg});
        }

        private boolean usable(SettingsHost h, String pkg) {
            return h.pkgVersion(pkg) != null && !CompatChecker.isPackageDisabled(requireContext(), pkg);
        }

        private void addTopicRow(PreferenceCategory cat, AppTopic topic, String pkg, int fallback,
                                 String title, String summary, Runnable open) {
            Preference item = addNavigationPref(cat, fallback, title, summary, null, open);
            applyTopicIcon(requireContext(), item, topic, pkg, fallback);
        }

        private void addSuiteRow(PreferenceCategory cat, SettingsHost h, boolean running,
                                 AppTopic topic, String pkg, int fallback, String category,
                                 String suite, String detail, boolean selected) {
            boolean supported = h.isCategoryAvailable(category);
            String summary = supported
                    ? AppReadiness.feature(true, selected, running) + " \u00b7 " + detail
                    : h.unavailableBadge(category, "Check compatibility");
            addTopicRow(cat, topic, pkg, fallback, topic.title, summary,
                    () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(suite), topic.title, detail));
        }
    }
}
