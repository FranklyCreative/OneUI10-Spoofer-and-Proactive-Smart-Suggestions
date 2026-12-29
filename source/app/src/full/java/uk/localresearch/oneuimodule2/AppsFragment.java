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
 * Unified Full-edition Features tab (nav_system) grouped cleanly by Samsung app name
 * with zero Home/System overlap, an everyday-top / Advanced-bottom hierarchy, and full
 * live FeatureSearch across all OneUi Pro settings.
 */
public final class AppsFragment extends BaseSeslPrefsFragment {
    private static final String STATE_QUERY = "apps_query";
    private static final String STATE_SELECTED = "apps_selected";

    private PreferenceCategory appGroups;
    private PreferenceCategory systemAdvancedGroup;
    private PreferenceCategory searchTopics;
    private PreferenceCategory empty;
    private boolean running;
    private final EnumMap<AppTopic, Preference> rows = new EnumMap<>(AppTopic.class);
    private String query = "";
    private boolean selectedOnly;
    private boolean availableOnly;
    private AppCompatCheckBox available;
    private FeatureReadiness readiness;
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
            available.setChecked(false);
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
            availableOnly = state.getBoolean("apps_available",false);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("searching", searching);
        out.putString(STATE_QUERY, query == null ? "" : query);
        out.putBoolean(STATE_SELECTED, selectedOnly);
        out.putBoolean("apps_available",availableOnly);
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
        available = root.findViewById(R.id.apps_available_only);
        available.setChecked(availableOnly);
        available.setOnCheckedChangeListener((button, checked) -> {
            availableOnly = checked;
            applyFilter();
            if (getListView()!=null) getListView().scrollToPosition(0);
        });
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
        available = null;
        super.onDestroyView();
    }

    private void resetFilter() {
        query = "";
        selectedOnly = false;
        availableOnly = false;
        if (available!=null) available.setChecked(false);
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
        openSaved(this, hit);
    }

    static void openSaved(BaseSeslPrefsFragment owner, FeatureSearch hit) {
        SettingsHost h = owner.host();
        if (h == null || hit == null || !owner.isResumed() || owner.isHidden()) return;
        if ("Check my setup".equals(hit.title)) {
            ReviewTools.open(owner);
            return;
        }

        // Direct actions for Home & Download Hub items
        if (hit.group == AppTopic.TOOLS) {
            if ("Getting started".equals(hit.title)) {
                WelcomeTour.open(owner.getParentFragmentManager());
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
                if ("Edge panel".equals(hit.title)) {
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
        args.putString("search_row", hit.title);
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

    private void applyFilter() {
        if (empty == null) return;
        boolean browsing = query.isEmpty() && !selectedOnly && !availableOnly;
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

        if (readiness==null) readiness=new FeatureReadiness(this);
        found = availableOnly && query.trim().isEmpty() && !selectedOnly
                ? new java.util.ArrayList<>(FeatureSearch.all()) : FeatureSearch.find(query, selectedOnly, saved);
        if (availableOnly) found.removeIf(item -> readiness.blocker(item)!=null);
        matches.removeAll();
        java.util.EnumSet<AppTopic> covered = java.util.EnumSet.noneOf(AppTopic.class);
        for (FeatureSearch hit : found) {
            covered.add(hit.group);
            String detail = hit.group.title + (hit.key == null ? "" : hit.on(saved) ? "  \u00b7  On" : "  \u00b7  Off");
            String missing = readiness.blocker(hit);
            if (missing!=null) detail += "\n" + missing;
            Preference match = new SearchHitPreference(this,hit);
            match.setTitle(hit.title);
            match.setSummary(detail);
            match.setSingleLineTitle(false);
            match.setIconSpaceReserved(false);
            match.setPersistent(false);
            match.setOnPreferenceClickListener(row -> { openResult(hit); return true; });
            matches.addPreference(match);
            Preference source = rows.get(hit.group);
            android.graphics.drawable.Drawable art = source == null ? null : source.getIcon();
            if (art != null && art.getConstantState() != null) {
                match.setIcon(art.getConstantState().newDrawable(getResources()).mutate());
                match.setIconSpaceReserved(true);
            } else {
                MenuArtwork.section(match, hit.group.title);
            }
        }
        matches.setTitle(selectedOnly ? "Enabled switches · Hold to pin" : "Hold to pin · Info opens setup checks");
        matches.setVisible(!found.isEmpty());

        boolean hasTopics = false;
        for (AppTopic topic : rows.keySet()) {
            boolean show = !selectedOnly && !availableOnly && !covered.contains(topic) && topic.matches(query, false, false);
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
        readiness = null;
        rows.clear();
        SharedPreferences p = h.getSpoofPrefs();
        java.util.Map<String, Object> current = new java.util.HashMap<>(p.getAll());
        current.put(FeatureSearch.ALERT, ReleaseAlertJob.enabled(requireContext()));
        saved = current;
        running = h.isModuleHookActive() && p.getBoolean(Config.K_ENABLED, Config.D_ENABLED);

        matches = addCategory(screen, "Features and settings");

        // Top-level Samsung app sub-menus (1-8)
        appGroups = addCategory(screen, "Samsung apps");
        addNavigationPref(appGroups, R.drawable.ic_oui_search, "Check my setup",
                "App compatibility, restarts and recovery", null, () -> ReviewTools.open(this));

        // 1. System UI & Lock Screen
        boolean nowBarOn = p.getBoolean(Config.K_NOW_BAR_AGSL_GLOW, Config.D_NOW_BAR_AGSL_GLOW);
        boolean geminiOn = p.getBoolean(Config.K_HEADLINE_GEMINI_LIVE, Config.D_HEADLINE_GEMINI_LIVE);
        boolean hlPaused = SysUiCrashGuard.isPaused(requireContext());
        Preference sysUiRow = addNavigationPref(appGroups, R.drawable.ic_oui_edge_light,
                "System UI & Lock Screen",
                hlPaused ? "Headline paused by crash-loop guard \u00b7 Tap to review"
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
                "Smart Suggestions & Proactive",
                "Proactive Assistance chips, Gemini API key, Smart Replies / Gemma 4 & Now Brief ("
                        + (proOn ? "On" : "Off") + ")",
                null,
                () -> h.navigateToSubPage(new FeatureHubFragments.ProactiveSmartFeatureFragment(),
                        "Smart Suggestions & Proactive", "Proactive chips, Gemini & Now Brief"));
        MenuArtwork.icon(smartRow, R.drawable.ic_oui_message_bot, MenuArtwork.Tint.ORANGE);

        // 3. Gallery
        boolean galleryUsable = usable(h, "com.sec.android.gallery3d");
        boolean editorUsable = usable(h, "com.sec.android.mimage.photoretouching");
        String photoState = AppReadiness.gallery(galleryUsable, editorUsable,
                p.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER),
                h.isPresetOn("samsungapps"), h.isPresetOn("photoeditor"), running);
        Preference galleryRow = addNavigationPref(appGroups, R.drawable.ic_oui_image_outline,
                "Gallery",
                "Photo Assist, Object Eraser, Shorts, Gen Video & Search Summary \u00b7 " + photoState,
                null,
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_PHOTO),
                        "Gallery", "Photo Assist, Shorts & Gen Video"));
        applyTopicIcon(requireContext(), galleryRow, AppTopic.GALLERY, "com.sec.android.gallery3d", R.drawable.ic_oui_image_outline);

        // 4. Camera
        Preference cameraRow = addNavigationPref(appGroups, R.drawable.ic_oui_image_outline,
                "Camera",
                "ProScan, Open Gate 4:3, 24 fps Portrait video, Torch Fix & presets",
                null,
                () -> h.navigateToSubPage(new CameraPrefsFragment(),
                        "Camera", "ProScan, Open Gate & Portrait video"));
        applyTopicIcon(requireContext(), cameraRow, AppTopic.CAMERA, BetaSupport.CAMERA, R.drawable.ic_oui_image_outline);

        // 5. Samsung Keyboard & Writing
        Preference writingRow = addNavigationPref(appGroups, R.drawable.ic_oui_edit,
                "Samsung Keyboard & Writing",
                "Writing Assist, Voice Recorder Transcript Assist & scheduled recording",
                null,
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_WRITING),
                        "Samsung Keyboard & Writing", "Writing & Transcript Assist"));
        applyTopicIcon(requireContext(), writingRow, AppTopic.WRITING, "com.samsung.android.honeyboard", R.drawable.ic_oui_edit);

        // 6. Bixby & Samsung Internet
        Preference bixbyRow = addNavigationPref(appGroups, R.drawable.ic_oui_bixby,
                "Bixby & Samsung Internet",
                "AI Select & Ask Bixby, Bixby Web Automation, Browser dev menu & PAC bridge",
                null,
                () -> h.navigateToSubPage(new FeatureHubFragments.BixbyInternetFeatureFragment(),
                        "Bixby & Samsung Internet", "AI Select, automation & browser"));
        applyTopicIcon(requireContext(), bixbyRow, AppTopic.SELECT, "com.samsung.android.bixby.agent", R.drawable.ic_oui_bixby);

        // 7. Phone, Media & Health
        Preference phoneRow = addNavigationPref(appGroups, R.drawable.ic_oui_call,
                "Phone, Media & Health",
                "Call Recording, Interpreter, Smart View & Cast, Samsung Health Assist & My Collection",
                null,
                () -> h.navigateToSubPage(new FeatureHubFragments.PhoneMediaHealthFragment(),
                        "Phone, Media & Health", "Calls, Cast, Health & Collection"));
        MenuArtwork.icon(phoneRow, R.drawable.ic_oui_call, MenuArtwork.Tint.MINT);

        // 8. Other Samsung Apps
        Preference otherRow = addNavigationPref(appGroups, R.drawable.ic_oui_apps_outline,
                "Other Samsung Apps",
                "Clock, Weather, Good Lock, Samsung Apps & unavailable apps on this phone",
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
                "System Patches & Advanced",
                "Live Galaxy AI XML Patcher, Torch Fix, Permanent Unlocks, Feature Sources, Version Targets & Experimental (" + patchBadge + ")",
                null,
                () -> h.navigateToSubPage(new FeatureHubFragments.SystemPatchesAdvancedFragment(),
                        "System Patches & Advanced", "Live patches, targets & overlap"));
        MenuArtwork.icon(sysPatchRow, R.drawable.ic_oui_labs_outline, MenuArtwork.Tint.GREY);

        // Hidden topic index used strictly during live search so every AppTopic remains searchable.
        searchTopics = addCategory(screen, "Matching pages");
        registerSearchTopic(AppTopic.GEMINI, HeadlineSubFragment.GEMINI, R.drawable.ic_oui_edge_light,
                "Now Bar glow, Gemini Live and Headline pills",
                () -> h.navigateToSubPage(new FeatureHubFragments.SystemUiFeatureFragment(),
                        "System UI & Lock Screen", "Glows, Headline, Edge & Wallpapers"));
        registerSearchTopic(AppTopic.BRIEF, "com.samsung.android.smartsuggestions", R.drawable.ic_oui_message_bot,
                "Proactive Assistance, Now Brief, Now Nudge and Smart Replies",
                () -> h.navigateToSubPage(new FeatureHubFragments.ProactiveSmartFeatureFragment(),
                        "Smart Suggestions & Proactive", "Proactive chips, Gemini & Now Brief"));
        registerSearchTopic(AppTopic.SELECT, "com.samsung.android.app.smartcapture", R.drawable.ic_oui_bixby,
                "AI Select, Ask Bixby and Bixby Web Automation",
                () -> h.navigateToSubPage(new FeatureHubFragments.BixbyInternetFeatureFragment(),
                        "Bixby & Samsung Internet", "AI Select, automation & browser"));
        registerSearchTopic(AppTopic.WRITING, "com.samsung.android.honeyboard", R.drawable.ic_oui_edit,
                "Writing Assist and Voice Recorder transcripts",
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_WRITING),
                        "Samsung Keyboard & Writing", "Writing & Transcript Assist"));
        registerSearchTopic(AppTopic.COLLECTION, "com.samsung.android.app.memory", R.drawable.ic_oui_labs_outline,
                "Manual AI provider settings for My Collection",
                () -> h.navigateToSubPage(new MyCollectionsAiFragment(), "My Collection", "Manual AI tools"));
        registerSearchTopic(AppTopic.CAMERA, BetaSupport.CAMERA, R.drawable.ic_oui_image_outline,
                "ProScan, Open Gate and 24 fps Portrait video",
                () -> h.navigateToSubPage(new CameraPrefsFragment(), "Camera", "ProScan, Open Gate & Portrait video"));
        registerSearchTopic(AppTopic.GALLERY, "com.sec.android.gallery3d", R.drawable.ic_oui_image_outline,
                "Photo Assist, Shorts, Recompose and Gen video",
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_PHOTO),
                        "Gallery", "Photo Assist, Shorts & Gen Video"));
        registerSearchTopic(AppTopic.CALLS, "com.samsung.android.dialer", R.drawable.ic_oui_call,
                "Call recording, Live Translate, Smart View and Video",
                () -> h.navigateToSubPage(new FeatureHubFragments.PhoneMediaHealthFragment(),
                        "Phone, Media & Health", "Calls, Cast, Health & Collection"));
        registerSearchTopic(AppTopic.HEALTH, "com.sec.android.app.shealth", R.drawable.ic_oui_samsung_health,
                "Health Assist and Mood analysis",
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_HEALTH),
                        "Samsung Health", "Health Assist & Mood analysis"));
        registerSearchTopic(AppTopic.MODULES, "", R.drawable.ic_oui_info_outline,
                "See which app controls each feature",
                () -> h.navigateToSubPage(new ModuleStatusFragment(), "Feature sources", "OneUi Pro and Galaxy Labs"));
        registerSearchTopic(AppTopic.BETA, "", R.drawable.ic_oui_labs_outline,
                "Proactive Assistance, Bixby automation and wallpapers",
                () -> h.navigateToSubPage(new FeatureHubFragments.ProactiveSmartFeatureFragment(),
                        "Smart Suggestions & Proactive", "Proactive chips, Gemini & Now Brief"));
        registerSearchTopic(AppTopic.SETTINGS, "", R.drawable.ic_oui_star_outline,
                "Version targets, AI Core and connected AI tools",
                () -> h.navigateToSubPage(new GalaxyAiPrefsFragment(), "Version targets & AI Core",
                        FlavorUiBridge.buildGalaxyAiSubtitle(p)));
        registerSearchTopic(AppTopic.SYSTEM, "", R.drawable.ic_oui_labs_outline,
                "Live Galaxy AI XML Patcher, Torch Fix and Permanent unlocks",
                () -> h.navigateToSubPage(new FeatureHubFragments.SystemPatchesAdvancedFragment(),
                        "System Patches & Advanced", "Live patches, targets & overlap"));
        registerSearchTopic(AppTopic.OTHER, "", R.drawable.ic_oui_apps_outline,
                "Clock, Weather, Good Lock and other Samsung apps",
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
}
