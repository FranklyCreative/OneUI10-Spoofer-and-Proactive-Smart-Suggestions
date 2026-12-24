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

/** Compact app directory. Navigate first, change switches only on the detail page. */
public final class AppsFragment extends BaseSeslPrefsFragment {
    private static final String STATE_QUERY = "apps_query";
    private static final String STATE_SELECTED = "apps_selected";
    private PreferenceCategory setup;
    private PreferenceCategory available;
    private PreferenceCategory unavailable;
    private Preference reveal;
    private boolean expandedUnavailable;
    private PreferenceCategory more;
    private PreferenceCategory empty;
    private boolean running;
    private final EnumMap<AppTopic, Preference> rows = new EnumMap<>(AppTopic.class);
    private final EnumMap<AppTopic, Boolean> selections = new EnumMap<>(AppTopic.class);
    private String query = "";
    private boolean selectedOnly;
    private boolean searching;
    private View controls;
    @Override boolean closeSearch() {
        if (!searching || controls==null) return false;
        closeKeyboard();
        resetFilter();
        searching=false;
        controls.setVisibility(View.GONE);
        return true;
    }
    private void openSearch(boolean practice) {
        searching=true;
        controls.setVisibility(View.VISIBLE);
        ((SettingsActivity)requireActivity()).collapseForSearch();
        if (practice) {
            filter.setChecked(false);
            search.setText("Photo Assist");
            search.setSelection(search.length());
            closeKeyboard();
        } else {
            search.post(() -> {
                if (search==null || !searching || !isResumed() || isHidden()) return;
                search.requestFocus();
                requireContext().getSystemService(android.view.inputmethod.InputMethodManager.class)
                        .showSoftInput(search,0);
            });
        }
    }
    private AppCompatEditText search;
    private View clear;
    private PreferenceCategory matches;
    private java.util.Map<String,?> saved = java.util.Collections.emptyMap();
    private java.util.List<FeatureSearch> found = java.util.Collections.emptyList();
    private AppCompatCheckBox filter;

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (state != null) {
            searching=state.getBoolean("searching",false);
            query = state.getString(STATE_QUERY, "");
            selectedOnly = state.getBoolean(STATE_SELECTED, false);
            expandedUnavailable = state.getBoolean("expand_missing", false);
        }
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("searching",searching);
        out.putString(STATE_QUERY, query == null ? "" : query);
        out.putBoolean(STATE_SELECTED, selectedOnly);
        out.putBoolean("expand_missing", expandedUnavailable);
    }

    @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup parent,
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
        search.setOnFocusChangeListener((v,focused) -> {
            if (focused && getActivity() instanceof SettingsActivity) ((SettingsActivity)getActivity()).collapseForSearch();
        });
        search.setText(query);
        search.setSelection(query.length());
        filter.setChecked(selectedOnly);
        clear.setOnClickListener(v -> search.setText(""));
        field.setOnClickListener(v -> {
            search.requestFocus();
            requireContext().getSystemService(android.view.inputmethod.InputMethodManager.class).showSoftInput(search,0);
        });
        search.setOnEditorActionListener((v,action,event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            if (!query.isEmpty() && found.size()==1) openResult(found.get(0));
            else closeKeyboard();
            return true;
        });
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) {}
            public void afterTextChanged(android.text.Editable s) {
                query=s.toString();
                applyFilter();
                if (getListView()!=null) getListView().scrollToPosition(0);
            }
        });
        filter.setOnCheckedChangeListener((button, checked) -> {
            selectedOnly = checked;
            applyFilter();
            if (getListView()!=null) getListView().scrollToPosition(0);
        });
        applyFilter();
        return root;
    }

    @Override public void onViewCreated(@NonNull View view,@Nullable Bundle state) {
        super.onViewCreated(view,state);
        getParentFragmentManager().setFragmentResultListener("practice_search",getViewLifecycleOwner(),
                (key,result)->openSearch(true));
        getParentFragmentManager().setFragmentResultListener("open_search",getViewLifecycleOwner(),
                (key,result)->openSearch(false));
    }

    @Override public void onDestroyView() {
        controls=null;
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
        if (search==null) return;
        requireContext().getSystemService(android.view.inputmethod.InputMethodManager.class)
                .hideSoftInputFromWindow(search.getWindowToken(),0);
        search.clearFocus();
    }

    private void openResult(FeatureSearch hit) {
        SettingsHost h=host();
        if (h==null || !isResumed() || isHidden()) return;
        closeKeyboard();
        BaseSeslPrefsFragment page;
        switch(hit.group) {
            case SYSTEM: page=new SystemPrefsFragment(); break;
            case COLLECTION: page=new MyCollectionsAiFragment(); break;
            case TOOLS:
                page=new ToolsPrefsFragment();
                Bundle section=new Bundle();
                section.putString("section",hit.section);
                page.setArguments(section);
                break;
            case SELECT: page=AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_AI_SELECT); break;
            case CALLS: page=AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_MORE_AI); break;
            case CAMERA: page=new CameraPrefsFragment(); break;
            case GALLERY: page=AiSuiteSubFragment.newInstance(
                    hit.section == null ? AiSuiteSubFragment.SUITE_PHOTO : hit.section); break;
            case GEMINI: page=new HeadlineSubFragment(); break;
            case WRITING: page=AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_WRITING); break;
            case HEALTH: page=AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_HEALTH); break;
            case BRIEF: page=AiSuiteSubFragment.newInstance(hit.key.startsWith("brief_") ? "brief_options" : AiSuiteSubFragment.SUITE_NOW); break;
            case BETA:
                page = (Config.K_PROACTIVE_ASSISTANCE.equals(hit.key)
                        || Config.K_BIXBY_WEB_AUTOMATION.equals(hit.key)
                        || Config.K_BIXBY_BROWSER_BRIDGE.equals(hit.key)
                        || Config.K_PAC_GEMINI_PROVIDER.equals(hit.key))
                        ? new ProactiveAssistanceFragment() : new BetaFeaturesFragment();
                break;
            case SETTINGS: page=Config.K_EDGE_GLOW.equals(hit.key) ? new GalaxyAiPrefsFragment() : new AiCoreSubFragment(); break;
            case OTHER: page=AppPresetsSubFragment.newInstance(false); break;
            default: return;
        }
        Bundle args=page.getArguments()==null ? new Bundle() : new Bundle(page.getArguments());
        args.putString("search_row",hit.title);
        page.setArguments(args);
        h.navigateToSubPage(page,hit.group.title,"Search result");
    }

    private void applyFilter() {
        if (empty == null) return;
        if (setup!=null) setup.setVisible(query.isEmpty() && !selectedOnly);
        if (clear!=null) clear.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
        found=FeatureSearch.find(query,selectedOnly,saved);
        matches.removeAll();
        java.util.EnumSet<AppTopic> covered=java.util.EnumSet.noneOf(AppTopic.class);
        for (FeatureSearch hit:found) {
            covered.add(hit.group);
            String detail=hit.group.title+(hit.key==null ? "" : hit.on(saved) ? "  ·  On" : "  ·  Off");
            Preference match = addNavigationPref(matches,0,hit.title,detail,null,()->openResult(hit));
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
        for (AppTopic topic : rows.keySet()) {
            rows.get(topic).setVisible(!selectedOnly && !covered.contains(topic) && topic.matches(query,false,false));
        }
        available.setTitle(selectedOnly ? getString(R.string.apps_selected_group) : "Available");
        unavailable.setTitle(selectedOnly ? getString(R.string.apps_selected_unavailable) : "Unavailable");
        boolean hasApps = showGroup(available);
        boolean hasUnavailable = showGroup(unavailable);
        boolean browse = query.isEmpty() && !selectedOnly;
        if (reveal != null) {
            reveal.setVisible(browse && hasUnavailable);
            reveal.setTitle(expandedUnavailable ? "Hide unavailable apps"
                    : "Unavailable apps (" + unavailable.getPreferenceCount() + ")");
            if (browse && !expandedUnavailable) unavailable.setVisible(false);
        }
        boolean hasMore = showGroup(more);
        boolean noResults = found.isEmpty() && !hasApps && !hasUnavailable && !hasMore;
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
        java.util.Map<String,Object> current=new java.util.HashMap<>(p.getAll());
        current.put(FeatureSearch.ALERT,ReleaseAlertJob.enabled(requireContext()));
        saved=current;
        matches=addCategory(screen,"Features and settings");
        running = h.isModuleHookActive() && p.getBoolean(Config.K_ENABLED, Config.D_ENABLED);
        setup=null;
        if (!running) {
            PreferenceCategory start=setup=addCategory(screen,null);
            addNavigationPref(start,R.drawable.ic_oui_help,"Installation guide",
                    "See how to set up OneUi Pro in six steps",null,
                    () -> WelcomeTour.open(getParentFragmentManager()));
            addNavigationPref(start, R.drawable.ic_oui_info_outline,
                    "Check setup", "Review module status and saved settings", null,
                    () -> h.navigateToSubPage(new HomeFragment(), "Setup overview", h.installedVersionName()));
        }
        available = addCategory(screen, "Available");
        unavailable = addCategory(screen, "Unavailable");
        unavailable.setOrder(950);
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
                || h.isPresetOn("photoeditor");
        String gallerySummary = !gallery || !editor ? photo : !supported
                ? h.unavailableBadge(CompatChecker.CAT_OBJECT_ERASER, "Check Photo Assist compatibility")
                : photo;
        boolean cameraSelected = p.getBoolean(Config.K_PRO_SCAN, Config.D_PRO_SCAN)
                || p.getBoolean(Config.K_CAMERA_OPEN_GATE, Config.D_CAMERA_OPEN_GATE)
                || p.getBoolean(Config.K_PORTRAIT_24, false)
                || p.getBoolean(BetaSupport.CINEMA, false);
        row(usable(h, BetaSupport.CAMERA) || usable(h, Config.PKG_VEX_SCANNER) || cameraSelected,
                AppTopic.CAMERA, cameraSelected, BetaSupport.CAMERA, R.drawable.ic_oui_image_outline,
                "ProScan, Open Gate and Portrait video",
                () -> h.navigateToSubPage(new CameraPrefsFragment(), "Camera", ""));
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
                        : hook ? "On · Requires a Live notification" : "Samsung Headline",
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
                AppTopic.MODULES.title, "See which app controls each feature", null,
                () -> h.navigateToSubPage(new ModuleStatusFragment(), "Feature sources", "OneUi Pro and Galaxy Labs")));
        selections.put(AppTopic.MODULES, false);
        rows.put(AppTopic.BETA, addNavigationPref(more, R.drawable.ic_oui_labs_outline,
                AppTopic.BETA.title, "Proactive assistance and wallpapers", null,
                () -> h.navigateToSubPage(new BetaFeaturesFragment(), "One UI 9.5", "Galaxy Labs compatibility")));
        selections.put(AppTopic.BETA, false);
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
                || h.isPresetOn("smart_view") || h.isPresetOn("edge_panel"));
        MenuArtwork.icon(rows.get(AppTopic.MODULES), R.drawable.ic_oui_info_outline, MenuArtwork.Tint.MINT);
        MenuArtwork.icon(rows.get(AppTopic.BETA), R.drawable.ic_oui_labs_outline, MenuArtwork.Tint.ORANGE);
        MenuArtwork.icon(rows.get(AppTopic.SETTINGS), R.drawable.ic_oui_star_outline, MenuArtwork.Tint.PURPLE);
        MenuArtwork.icon(rows.get(AppTopic.OTHER), R.drawable.ic_oui_apps_outline, MenuArtwork.Tint.SKY);
        reveal = addNavigationPref(more, R.drawable.ic_oui_apps_outline, "Unavailable apps", null, null, () -> {
            expandedUnavailable = !expandedUnavailable;
            applyFilter();
            if (expandedUnavailable && unavailable.getPreferenceCount() > 0) {
                scrollToPreference(unavailable.getPreference(0));
            }
        });
        MenuArtwork.icon(reveal,R.drawable.ic_oui_apps_outline,MenuArtwork.Tint.GREY);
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
            PackageManager pm = requireContext().getPackageManager();
            android.content.pm.ApplicationInfo app = pm.getApplicationInfo(pkg, 0);
            if (app.icon != 0) {
                item.setIcon(pm.getApplicationIcon(app));
                return;
            }
        } catch (PackageManager.NameNotFoundException | SecurityException
                 | android.content.res.Resources.NotFoundException ignored) {
            // Unavailable package, or no accessible artwork on this firmware.
        }
        MenuArtwork.Tint tone;
        switch (topic) {
            case CAMERA: case GALLERY: tone = MenuArtwork.Tint.PINK; break;
            case HEALTH: case CALLS: tone = MenuArtwork.Tint.MINT; break;
            case SELECT: case GEMINI: tone = MenuArtwork.Tint.PURPLE; break;
            case BRIEF: tone = MenuArtwork.Tint.ORANGE; break;
            default: tone = MenuArtwork.Tint.SKY;
        }
        MenuArtwork.icon(item, fallback, tone);
    }
}
