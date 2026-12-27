package uk.localresearch.oneuimodule2;

import android.content.SharedPreferences;
import android.graphics.drawable.Drawable;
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
import java.util.HashMap;
import java.util.Map;

/**
 * Unified Full-edition Features tab (nav_system) grouped cleanly by Samsung app name
 * with zero Home/System overlap, an everyday-top / Advanced-bottom hierarchy, and full
 * live FeatureSearch across all OneUi Pro settings.
 */
public final class AppsFragment extends BaseSeslPrefsFragment {
    private static final String STATE_QUERY = "apps_query";
    private static final String STATE_SELECTED = "apps_selected";
    private static final String STATE_FOCUSED = "apps_focused";
    private static final String STATE_CURSOR = "apps_cursor";
    private static final String STATE_END = "apps_end";

    private PreferenceCategory appGroups;
    private PreferenceCategory systemAdvancedGroup;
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
    boolean hasOpenSearch() { return searching; }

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
        // PreferenceFragmentCompat builds the initial list during super.onCreate().
        // Restore the query first so list state is applied to the matching results.
        if (state != null) {
            searching = state.getBoolean("searching", false);
            query = state.getString(STATE_QUERY, "");
            selectedOnly = state.getBoolean(STATE_SELECTED, false);
        }
        super.onCreate(state);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("searching", searching);
        out.putString(STATE_QUERY, query == null ? "" : query);
        out.putBoolean(STATE_SELECTED, selectedOnly);
        if (searching && search != null) {
            out.putBoolean(STATE_FOCUSED, search.hasFocus());
            out.putInt(STATE_CURSOR, search.getSelectionStart());
            out.putInt(STATE_END, search.getSelectionEnd());
        }
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle state) {
        super.onViewStateRestored(state);
        // The field intentionally opts out of automatic text saving. Preserve selection
        // in the same temporary state as the query, including over a change of display.
        if (state == null || !searching) return;
        if (!isHidden() && state.getBoolean(STATE_FOCUSED)) search.requestFocus();
        int n = search.length();
        int start = state.getInt(STATE_CURSOR, n);
        int end = state.getInt(STATE_END, n);
        if (start >= 0 && start <= n && end >= 0 && end <= n) search.setSelection(start, end);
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

        // Direct actions for Home & Download Hub items
        if (hit.group == AppTopic.TOOLS) {
            if ("Getting started".equals(hit.title)) {
                WelcomeTour.open(getParentFragmentManager());
                return;
            }
            if ("Setup overview".equals(hit.title)) {
                h.selectTab(R.id.nav_home);
                return;
            }
            if ("Setup guide".equals(hit.title)) {
                h.navigateToSubPage(new FullToolsSubFragments.WalkthroughFragment(),
                        "Guided setup", "3-step walkthrough");
                return;
            }
            if ("Gemini setup helper".equals(hit.title)) {
                h.navigateToSubPage(new SetupHelpFragment(),
                        "Gemini setup helper", "AI-guided setup & troubleshooting");
                return;
            }
            if ("Setup & downloads".equals(hit.title)) {
                h.navigateToSubPage(new FullToolsSubFragments.SetupDownloadsFragment(),
                        "Download Modules & Tools", "Official HTTPS links only");
                return;
            }
            if ("Managed apps".equals(hit.title)) {
                h.navigateToSubPage(new ScopeChecklistFragment(),
                        "Managed Apps", "Installed apps to tick");
                return;
            }
            if ("Companion apps".equals(hit.title)) {
                h.navigateToSubPage(new CompanionMatrixFragment(),
                        "Companion APK Matrix", SeslDesignHelper.friendlyCurrentDeviceName());
                return;
            }
            if ("Device compatibility".equals(hit.title)) {
                h.navigateToSubPage(new ToolsSubFragments.CompatGuideFragment(),
                        "Device compatibility", "One UI 3.1 to 9.5 matrix");
                return;
            }
            ToolsPrefsFragment page = new ToolsPrefsFragment();
            Bundle args = new Bundle();
            args.putString("section", mapToolsSectionForSearch(hit));
            args.putString("search_row", hit.title);
            page.setArguments(args);
            h.navigateToSubPage(page, mapToolsSectionForSearch(hit), "Search result");
            return;
        }

        BaseSeslPrefsFragment page;
        String destTitle = hit.group.title;
        switch (hit.group) {
            case SYSTEM:
                if (FeatureSearch.HEADLINE.equals(hit.title)) {
                    GalaxyHeadlineFragment.open(h);
                    return;
                } else if ("Edge panel".equals(hit.title)) {
                    page = new FeatureHubFragments.SystemUiFeatureFragment();
                    destTitle = "System UI & Lock Screen";
                } else if ("Smart View & Cast".equals(hit.title)) {
                    page = new FeatureHubFragments.PhoneMediaHealthFragment();
                    destTitle = "Phone, Media & Health";
                } else if ("Smart Replies".equals(hit.title)) {
                    page = new FeatureHubFragments.ProactiveSmartFeatureFragment();
                    destTitle = "Smart Suggestions & Proactive";
                } else {
                    page = new FeatureHubFragments.SystemPatchesAdvancedFragment();
                    destTitle = "System Patches & Advanced";
                }
                break;
            case COLLECTION:
                page = new MyCollectionsAiFragment();
                destTitle = "My Collection";
                break;
            case SELECT:
                if ("Check root access".equals(hit.title) || "Run advanced check".equals(hit.title)) {
                    page = AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_AI_SELECT);
                    destTitle = "Ask Bixby Diagnostics";
                } else {
                    page = new FeatureHubFragments.BixbyInternetFeatureFragment();
                    destTitle = "Bixby & Samsung Internet";
                }
                break;
            case CALLS:
                if (Config.K_BROWSER_DEV_MENU.equals(hit.key)) {
                    page = new FeatureHubFragments.BixbyInternetFeatureFragment();
                    destTitle = "Bixby & Samsung Internet";
                } else {
                    page = new FeatureHubFragments.PhoneMediaHealthFragment();
                    destTitle = "Phone, Media & Health";
                }
                break;
            case CAMERA:
                page = new CameraPrefsFragment();
                destTitle = "Camera";
                break;
            case GALLERY:
                page = AiSuiteSubFragment.newInstance(
                        hit.section == null ? AiSuiteSubFragment.SUITE_PHOTO : hit.section);
                destTitle = "Gallery";
                break;
            case GEMINI:
                if (Config.K_NOW_BAR_AGSL_GLOW.equals(hit.key)
                        || Config.K_HEADLINE_GEMINI_LIVE.equals(hit.key)
                        || Config.K_HEADLINE_GOOGLE_ENERGY.equals(hit.key)) {
                    page = new FeatureHubFragments.SystemUiFeatureFragment();
                    destTitle = "System UI & Lock Screen";
                } else {
                    page = HeadlineSubFragment.newAdvanced();
                    destTitle = "System UI Advanced";
                }
                break;
            case WRITING:
                page = AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_WRITING);
                destTitle = "Samsung Keyboard & Writing";
                break;
            case HEALTH:
                if (Config.K_HEALTH_ASSIST.equals(hit.key)) {
                    page = new FeatureHubFragments.PhoneMediaHealthFragment();
                    destTitle = "Phone, Media & Health";
                } else {
                    page = AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_HEALTH);
                    destTitle = "Samsung Health";
                }
                break;
            case BRIEF:
                if (hit.key != null && hit.key.startsWith("brief_")) {
                    page = AiSuiteSubFragment.newInstance("brief_options");
                    destTitle = "Now brief options";
                } else if (Config.K_WEATHER_PDE.equals(hit.key)
                        || Config.AppGate.DAILY_BRIEF.key.equals(hit.key)) {
                    page = new FeatureHubFragments.ProactiveAdvancedFragment();
                    destTitle = "Smart Suggestions Advanced";
                } else {
                    page = new FeatureHubFragments.ProactiveSmartFeatureFragment();
                    destTitle = "Smart Suggestions & Proactive";
                }
                break;
            case BETA:
                if ("Galaxy S27 wallpapers".equals(hit.title)) {
                    page = new FeatureHubFragments.SystemUiFeatureFragment();
                    destTitle = "System UI & Lock Screen";
                } else if (Config.K_PROACTIVE_ASSISTANCE.equals(hit.key)
                        || "Connect Gemini API key".equals(hit.title)) {
                    page = new FeatureHubFragments.ProactiveSmartFeatureFragment();
                    destTitle = "Smart Suggestions & Proactive";
                } else if (Config.K_BIXBY_WEB_AUTOMATION.equals(hit.key)) {
                    page = new FeatureHubFragments.BixbyInternetFeatureFragment();
                    destTitle = "Bixby & Samsung Internet";
                } else if (Config.K_BIXBY_BROWSER_BRIDGE.equals(hit.key)
                        || Config.K_PAC_GEMINI_PROVIDER.equals(hit.key)) {
                    page = new FeatureHubFragments.BixbyInternetAdvancedFragment();
                    destTitle = "Bixby & Browser Advanced";
                } else {
                    page = new BetaFeaturesFragment();
                }
                break;
            case SETTINGS:
                if (Config.K_EDGE_GLOW.equals(hit.key)) {
                    page = new FeatureHubFragments.SystemUiFeatureFragment();
                    destTitle = "System UI & Lock Screen";
                } else {
                    page = new AiCoreSubFragment();
                    destTitle = "AI Core & versions";
                }
                break;
            case OTHER:
                page = AppPresetsSubFragment.newInstance(false);
                destTitle = "Other Samsung Apps";
                break;
            default:
                return;
        }
        Bundle args = page.getArguments() == null ? new Bundle() : new Bundle(page.getArguments());
        args.putString("search_row", hit.targetRow());
        page.setArguments(args);
        h.navigateToSubPage(page, destTitle, "Search result");
    }

    private static String mapToolsSectionForSearch(FeatureSearch hit) {
        if ("Backup settings (JSON)".equals(hit.title)
                || "Restore settings (JSON)".equals(hit.title)
                || "Reset to safe defaults".equals(hit.title)) {
            return FlavorUiBridge.SETTINGS_BACKUP;
        }
        if ("Diagnostics & bug report".equals(hit.title)
                || "Module logs".equals(hit.title)
                || "Detailed logging".equals(hit.title)
                || "Verify module".equals(hit.title)
                || "Restart managed apps".equals(hit.title)) {
            return FlavorUiBridge.SETTINGS_LOGS;
        }
        if ("HD linear-motor haptics".equals(hit.title)
                || "Test haptics showcase".equals(hit.title)
                || "December snow".equals(hit.title)) {
            return FlavorUiBridge.SETTINGS_APPEARANCE;
        }
        if ("Check for updates".equals(hit.title)
                || "Automatic update alerts".equals(hit.title)
                || "Automatic crash reports".equals(hit.title)
                || "Report status & privacy".equals(hit.title)) {
            return FlavorUiBridge.SETTINGS_UPDATES;
        }
        return FlavorUiBridge.SETTINGS_ABOUT;
    }

    // The index groups several apps under each topic. Resolve specific feature artwork once
    // per screen build, then clone it so filtering never shares drawable state between rows.
    private final Map<String, Drawable.ConstantState> searchIcons = new HashMap<>();

    private Drawable searchIcon(FeatureSearch hit) {
        if (FeatureSearch.HEADLINE.equals(hit.title)) {
            return SeslDesignHelper.tintedIcon(requireContext(), R.drawable.ic_oui_notification_outline,
                    R.color.oneui_text_primary);
        }
        String[] packages = iconPackages(hit);
        if (packages == null || packages.length == 0) return null;
        Drawable.ConstantState cached = searchIcons.get(packages[0]);
        if (cached != null) return cached.newDrawable(getResources()).mutate();
        Drawable icon = InstalledAppIcons.resolve(requireContext(), packages);
        if (icon != null) searchIcons.put(packages[0], icon.getConstantState());
        return icon;
    }

    static String[] iconPackages(FeatureSearch hit) {
        String key = hit.key;
        if (key == null) return null;
        if (hit.group == AppTopic.OTHER && key.startsWith(Config.K_PRESET_PREFIX)) {
            String id = key.substring(Config.K_PRESET_PREFIX.length());
            // The broad Samsung Apps group has no single representative package.
            return "samsungapps".equals(id) ? null : Config.PRESETS.get(id);
        }
        if (Config.AppGate.SCHEDULE.key.equals(key) || (Config.K_PRESET_PREFIX + "transcript_assist").equals(key))
            return new String[]{Config.AppGate.SCHEDULE.pkg};
        if (Config.K_BROWSER_DEV_MENU.equals(key)) return new String[]{Config.BROWSER, Config.BROWSER_BETA};
        if ((Config.K_PRESET_PREFIX + "bixby").equals(key) || Config.K_BIXBY_WEB_AUTOMATION.equals(key)
                || Config.K_BIXBY_BROWSER_BRIDGE.equals(key)) return new String[]{InstalledAppIcons.BIXBY};
        if (Config.K_WEATHER_PDE.equals(key) || Config.AppGate.WEATHER.key.equals(key))
            return new String[]{InstalledAppIcons.WEATHER};
        if (Config.K_PAC_GEMINI_PROVIDER.equals(key) || Config.AppGate.DAILY_BRIEF.key.equals(key))
            return new String[]{InstalledAppIcons.PAC};
        if (Config.K_PRO_SCAN.equals(key)) return new String[]{Config.PKG_VEX_SCANNER, BetaSupport.CAMERA};
        return null;
    }

    private void applyFilter() {
        if (empty == null) return;
        boolean browsing = query.trim().isEmpty() && !selectedOnly;
        if (appGroups != null) appGroups.setVisible(browsing);
        if (systemAdvancedGroup != null) systemAdvancedGroup.setVisible(browsing);
        if (clear != null) clear.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);

        if (browsing) {
            found = java.util.Collections.emptyList();
            matches.removeAll();
            matches.setVisible(false);
            if (searchTopics != null) searchTopics.setVisible(false);
            empty.setVisible(false);
            return;
        }

        found = FeatureSearch.find(requireContext(), query, selectedOnly, saved);
        matches.removeAll();
        java.util.EnumSet<AppTopic> covered = java.util.EnumSet.noneOf(AppTopic.class);
        for (FeatureSearch hit : found) {
            covered.add(hit.group);
            String detail = UiLabels.text(requireContext(), hit.group.title) + (hit.key == null ? ""
                    : "  ·  " + getString(hit.on(saved) ? R.string.sesl_switchbar_on : R.string.sesl_switchbar_off));
            Preference match = addNavigationPref(matches, 0, hit.title, detail, null, () -> openResult(hit));
            match.setSingleLineTitle(false);
            Drawable specific = searchIcon(hit);
            if (specific != null) {
                match.setIconSpaceReserved(true);
                match.setIcon(specific);
                continue;
            }
            Preference source = rows.get(hit.group);
            Drawable art = source == null ? null : source.getIcon();
            if (art != null && art.getConstantState() != null) {
                match.setIcon(art.getConstantState().newDrawable(getResources()).mutate());
                match.setIconSpaceReserved(true);
            } else {
                MenuArtwork.section(match, hit.group.title);
            }
        }
        matches.setTitle(selectedOnly ? getString(R.string.ui_enabled_switches) : getString(R.string.ui_features_and_settings));
        matches.setVisible(!found.isEmpty());

        boolean hasTopics = false;
        for (AppTopic topic : rows.keySet()) {
            boolean show = !selectedOnly && !covered.contains(topic) && topic.matches(requireContext(), query, false, false);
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
        searchIcons.clear();
        SharedPreferences p = h.getSpoofPrefs();
        java.util.Map<String, Object> current = new java.util.HashMap<>(p.getAll());
        current.put(FeatureSearch.ALERT, ReleaseAlertJob.enabled(requireContext()));
        saved = current;
        running = h.isModuleHookActive() && p.getBoolean(Config.K_ENABLED, Config.D_ENABLED);

        matches = addCategory(screen, "Features and settings");

        // Top-level Samsung app sub-menus (1-8)
        appGroups = addCategory(screen, "Samsung apps");
        GalaxyHeadlineFragment.addEntry(this, appGroups);

        // 1. System UI & Lock Screen
        boolean nowBarOn = p.getBoolean(Config.K_NOW_BAR_AGSL_GLOW, Config.D_NOW_BAR_AGSL_GLOW);
        boolean geminiOn = p.getBoolean(Config.K_HEADLINE_GEMINI_LIVE, Config.D_HEADLINE_GEMINI_LIVE);
        boolean hlPaused = SysUiCrashGuard.isPaused(requireContext());
        Preference sysUiRow = addNavigationPref(appGroups, R.drawable.ic_oui_edge_light,
                getString(R.string.ui_system_ui_lock_screen),
                hlPaused ? getString(R.string.ui_headline_paused_by_crash_loop_guard_tap)
                        : "Now Bar glow, Gemini Live, Edge Panel, Edge Glow & Wallpapers ("
                        + (nowBarOn ? "Now Bar On" : "Now Bar Off")
                        + " \u00b7 " + (geminiOn ? "Gemini On" : "Gemini Off") + ")",
                hlPaused ? R.color.oneui_error : null,
                () -> h.navigateToSubPage(new FeatureHubFragments.SystemUiFeatureFragment(),
                        "System UI & Lock Screen", "Glows, Headline, Edge & Wallpapers"));
        MenuArtwork.icon(sysUiRow, R.drawable.ic_oui_edge_light, MenuArtwork.Tint.PURPLE);
        if (hlPaused) sysUiRow.setDotVisibility(true);

        // 2. Smart Suggestions & Proactive
        boolean proOn = p.getBoolean(Config.K_PROACTIVE_ASSISTANCE, Config.D_PROACTIVE_ASSISTANCE);
        Preference smartRow = addNavigationPref(appGroups, R.drawable.ic_oui_message_bot,
                getString(R.string.ui_smart_suggestions_proactive),
                "Proactive Assistance chips, Gemini API key, Smart Replies / Gemma 4 & Now Brief ("
                        + (proOn ? "On" : "Off") + ")",
                null,
                () -> h.navigateToSubPage(new FeatureHubFragments.ProactiveSmartFeatureFragment(),
                        "Smart Suggestions & Proactive", "Proactive chips, Gemini & Now Brief"));
        applyTopicIcon(requireContext(), smartRow, AppTopic.BRIEF, Config.AppGate.DAILY_BRIEF.pkg, R.drawable.ic_oui_message_bot);

        // 3. Gallery
        boolean galleryUsable = usable(h, "com.sec.android.gallery3d");
        boolean editorUsable = usable(h, "com.sec.android.mimage.photoretouching");
        String photoState = AppReadiness.gallery(galleryUsable, editorUsable,
                p.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER),
                h.isPresetOn("samsungapps"), h.isPresetOn("photoeditor"), running);
        Preference galleryRow = addNavigationPref(appGroups, R.drawable.ic_oui_image_outline,
                getString(R.string.ui_gallery),
                "Photo Assist, Object Eraser, Shorts, Gen Video & Search Summary \u00b7 " + photoState,
                null,
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_PHOTO),
                        "Gallery", "Photo Assist, Shorts & Gen Video"));
        applyTopicIcon(requireContext(), galleryRow, AppTopic.GALLERY, "com.sec.android.gallery3d", R.drawable.ic_oui_image_outline);

        // 4. Camera
        Preference cameraRow = addNavigationPref(appGroups, R.drawable.ic_oui_camera_outline,
                getString(R.string.ui_camera),
                getString(R.string.ui_proscan_open_gate_4_3_24_fps),
                null,
                () -> h.navigateToSubPage(new CameraPrefsFragment(),
                        "Camera", "ProScan, Open Gate & Portrait video"));
        applyTopicIcon(requireContext(), cameraRow, AppTopic.CAMERA, BetaSupport.CAMERA, R.drawable.ic_oui_camera_outline);

        // 5. Samsung Keyboard & Writing
        Preference writingRow = addNavigationPref(appGroups, R.drawable.ic_oui_keyboard,
                getString(R.string.ui_samsung_keyboard_writing),
                getString(R.string.ui_writing_assist_voice_recorder_transcript_assist_scheduled),
                null,
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_WRITING),
                        "Samsung Keyboard & Writing", "Writing & Transcript Assist"));
        applyTopicIcon(requireContext(), writingRow, AppTopic.WRITING, InstalledAppIcons.KEYBOARD, R.drawable.ic_oui_keyboard);

        // 6. Bixby & Samsung Internet
        Preference bixbyRow = addNavigationPref(appGroups, R.drawable.ic_oui_bixby,
                getString(R.string.ui_bixby_samsung_internet),
                getString(R.string.ui_ai_select_ask_bixby_bixby_web_automation),
                null,
                () -> h.navigateToSubPage(new FeatureHubFragments.BixbyInternetFeatureFragment(),
                        "Bixby & Samsung Internet", "AI Select, automation & browser"));
        applyTopicIcon(requireContext(), bixbyRow, AppTopic.SELECT, "com.samsung.android.bixby.agent", R.drawable.ic_oui_bixby);

        // 7. Phone, Media & Health
        Preference phoneRow = addNavigationPref(appGroups, R.drawable.ic_oui_call,
                getString(R.string.ui_phone_media_health),
                getString(R.string.ui_call_recording_interpreter_smart_view_cast_samsung),
                null,
                () -> h.navigateToSubPage(new FeatureHubFragments.PhoneMediaHealthFragment(),
                        "Phone, Media & Health", "Calls, Cast, Health & Collection"));
        applyTopicIcon(requireContext(), phoneRow, AppTopic.CALLS, InstalledAppIcons.PHONE, R.drawable.ic_oui_call);

        // 8. Other Samsung Apps
        Preference otherRow = addNavigationPref(appGroups, R.drawable.ic_oui_apps_outline,
                getString(R.string.ui_other_samsung_apps),
                getString(R.string.ui_clock_weather_good_lock_samsung_apps_unavailable),
                null,
                () -> h.navigateToSubPage(AppPresetsSubFragment.newInstance(false),
                        "Other Samsung Apps", "Presets & unavailable apps"));
        MenuArtwork.icon(otherRow, R.drawable.ic_oui_apps_outline, MenuArtwork.Tint.SKY);

        // 9. Single dedicated bottom Advanced sub-menu
        systemAdvancedGroup = addCategory(screen, "Advanced");
        int activePatches = 0;
        FloatingFeaturePatchHelper.PatchStatus ff = FloatingFeaturePatchHelper.probeReadOnly();
        if (ff.aiPatched || ff.bindMounted) activePatches++;
        TorchFixHelper.TorchStatus ts = TorchFixHelper.probeReadOnly();
        if (ts.flagPresent || ts.bindMounted) activePatches++;
        String patchBadge = activePatches > 0 ? (activePatches + " live") : "Targets & patches";
        Preference sysPatchRow = addNavigationPref(systemAdvancedGroup, R.drawable.ic_oui_labs_outline,
                getString(R.string.ui_system_patches_advanced),
                "Live Galaxy AI XML Patcher, Torch Fix, Permanent Unlocks, Feature Sources, Version Targets & Experimental (" + patchBadge + ")",
                null,
                () -> h.navigateToSubPage(new FeatureHubFragments.SystemPatchesAdvancedFragment(),
                        "System Patches & Advanced", "Live patches, targets & overlap"));
        MenuArtwork.icon(sysPatchRow, R.drawable.ic_oui_labs_outline, MenuArtwork.Tint.GREY);

        // Hidden topic index used strictly during live search so every AppTopic remains searchable.
        searchTopics = addCategory(screen, "Matching pages");
        registerSearchTopic(AppTopic.GEMINI, HeadlineSubFragment.GEMINI, R.drawable.ic_oui_edge_light,
                getString(R.string.ui_now_bar_glow_gemini_live_and_headline),
                () -> h.navigateToSubPage(new FeatureHubFragments.SystemUiFeatureFragment(),
                        "System UI & Lock Screen", "Glows, Headline, Edge & Wallpapers"));
        registerSearchTopic(AppTopic.BRIEF, "com.samsung.android.smartsuggestions", R.drawable.ic_oui_message_bot,
                getString(R.string.ui_proactive_assistance_now_brief_now_nudge_and),
                () -> h.navigateToSubPage(new FeatureHubFragments.ProactiveSmartFeatureFragment(),
                        "Smart Suggestions & Proactive", "Proactive chips, Gemini & Now Brief"));
        registerSearchTopic(AppTopic.SELECT, "com.samsung.android.app.smartcapture", R.drawable.ic_oui_bixby,
                getString(R.string.ui_ai_select_ask_bixby_and_bixby_web),
                () -> h.navigateToSubPage(new FeatureHubFragments.BixbyInternetFeatureFragment(),
                        "Bixby & Samsung Internet", "AI Select, automation & browser"));
        registerSearchTopic(AppTopic.WRITING, InstalledAppIcons.KEYBOARD, R.drawable.ic_oui_keyboard,
                getString(R.string.ui_writing_assist_and_voice_recorder_transcripts),
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_WRITING),
                        "Samsung Keyboard & Writing", "Writing & Transcript Assist"));
        registerSearchTopic(AppTopic.COLLECTION, "com.samsung.android.app.memory", R.drawable.ic_oui_labs_outline,
                getString(R.string.ui_manual_ai_provider_settings_for_my_collection),
                () -> h.navigateToSubPage(new MyCollectionsAiFragment(), "My Collection", "Manual AI tools"));
        registerSearchTopic(AppTopic.CAMERA, BetaSupport.CAMERA, R.drawable.ic_oui_camera_outline,
                getString(R.string.ui_proscan_open_gate_and_24_fps_portrait),
                () -> h.navigateToSubPage(new CameraPrefsFragment(), "Camera", "ProScan, Open Gate & Portrait video"));
        registerSearchTopic(AppTopic.GALLERY, "com.sec.android.gallery3d", R.drawable.ic_oui_image_outline,
                getString(R.string.ui_photo_assist_shorts_recompose_and_gen_video),
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_PHOTO),
                        "Gallery", "Photo Assist, Shorts & Gen Video"));
        registerSearchTopic(AppTopic.CALLS, "com.samsung.android.dialer", R.drawable.ic_oui_call,
                getString(R.string.ui_call_recording_live_translate_smart_view_and),
                () -> h.navigateToSubPage(new FeatureHubFragments.PhoneMediaHealthFragment(),
                        "Phone, Media & Health", "Calls, Cast, Health & Collection"));
        registerSearchTopic(AppTopic.HEALTH, "com.sec.android.app.shealth", R.drawable.ic_oui_samsung_health,
                getString(R.string.ui_health_assist_and_mood_analysis),
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_HEALTH),
                        "Samsung Health", "Health Assist & Mood analysis"));
        registerSearchTopic(AppTopic.MODULES, "", R.drawable.ic_oui_info_outline,
                getString(R.string.ui_see_which_app_controls_each_feature),
                () -> h.navigateToSubPage(new ModuleStatusFragment(), "Feature sources", "OneUi Pro and Galaxy Labs"));
        registerSearchTopic(AppTopic.BETA, "", R.drawable.ic_oui_labs_outline,
                getString(R.string.ui_proactive_assistance_bixby_automation_and_wallpapers),
                () -> h.navigateToSubPage(new FeatureHubFragments.ProactiveSmartFeatureFragment(),
                        "Smart Suggestions & Proactive", "Proactive chips, Gemini & Now Brief"));
        registerSearchTopic(AppTopic.SETTINGS, "", R.drawable.ic_oui_star_outline,
                getString(R.string.ui_version_targets_ai_core_and_connected_ai),
                () -> h.navigateToSubPage(new GalaxyAiPrefsFragment(), "Version targets & AI Core",
                        FlavorUiBridge.buildGalaxyAiSubtitle(p)));
        registerSearchTopic(AppTopic.SYSTEM, "", R.drawable.ic_oui_labs_outline,
                getString(R.string.ui_live_galaxy_ai_xml_patcher_torch_fix),
                () -> h.navigateToSubPage(new FeatureHubFragments.SystemPatchesAdvancedFragment(),
                        "System Patches & Advanced", "Live patches, targets & overlap"));
        registerSearchTopic(AppTopic.OTHER, "", R.drawable.ic_oui_apps_outline,
                getString(R.string.ui_clock_weather_good_lock_and_other_samsung),
                () -> h.navigateToSubPage(AppPresetsSubFragment.newInstance(false),
                        "Other Samsung Apps", "Presets & unavailable apps"));

        empty = addCategory(screen, null);
        addActionPref(empty, R.drawable.ic_oui_clear, getString(R.string.apps_no_match),
                getString(R.string.apps_reset_hint), null, this::resetFilter);
        applyFilter();
    }

    private boolean usable(SettingsHost h, String pkg) {
        return h.pkgVersion(pkg) != null && !CompatChecker.isPackageDisabled(requireContext(), pkg);
    }

    private void registerSearchTopic(AppTopic topic, String pkg,
                                     int fallback, String summary, Runnable open) {
        Preference item = addNavigationPref(searchTopics, fallback, topic.title, summary, null, open);
        rows.put(topic, item);
        applyTopicIcon(requireContext(), item, topic, pkg, fallback);
    }

    static void applyTopicIcon(android.content.Context ctx, Preference item, AppTopic topic,
                               String pkg, int fallback) {
        item.setSingleLineTitle(false);
        Drawable icon = InstalledAppIcons.installed(ctx, pkg);
        if (icon != null) {
            item.setIconSpaceReserved(true);
            item.setIcon(icon);
            return;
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
}
