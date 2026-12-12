package uk.localresearch.oneuimodule2;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.SeslSwitchBar;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.appbar.CollapsingToolbarLayout;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Flagship Samsung One UI 9 (SESL9) AppCompatActivity host for Features Unlocker v4.0,
 * aligned 1:1 with ScreenRig 2.0.0 design architecture.
 * Uses ScreenRig's add/show/hide top-level tab lifecycle to prevent FragmentManager teardown bugs,
 * centered floating pill BottomNavigationView with official One UI icons (ic_oui_*),
 * collapsing One UI 9 AppBarLayout, and native SeslSwitchBar master switch.
 */
public final class SettingsActivity extends AppCompatActivity implements SettingsHost {

    private static final int REQ_EXPORT_TORCH_ZIP = 77;
    private static final int REQ_EXPORT_AI_XML_ZIP = 78;
    private static final int REQ_BACKUP_JSON = 79;
    private static final int REQ_RESTORE_JSON = 80;
    private static final String STATE_SELECTED_TAB = "sesl_selected_tab";

    private static final class SubPageHeader {
        final String title;
        final String subtitle;

        SubPageHeader(String title, String subtitle) {
            this.title = title;
            this.subtitle = subtitle;
        }
    }

    private SharedPreferences prefs;
    private boolean worldReadable;
    private CompatChecker.DeviceSnapshot device;
    private Map<String, CompatChecker.FeatureStatus> compat;
    private RestartHelper.PrefsSnapshot sessionBaseline;

    private AppBarLayout appBarLayout;
    private CollapsingToolbarLayout collapsingToolbar;
    private Toolbar toolbar;
    private SeslSwitchBar masterSwitchBar;
    private View bottomChromeContainer;
    private BottomNavigationView bottomNav;
    private AiEdgeGlowOverlay aiGlow;

    private int currentTabId = R.id.nav_home;
    private String activeTabTag = null;
    private boolean suppressSwitchBarCallback = false;
    private boolean suppressNavCallback = false;
    private int subPageSeq = 0;
    private final Deque<SubPageHeader> subPageHeaders = new ArrayDeque<>();
    private String updateStatusText = null;
    private boolean updateChecking = false;

    private final ExecutorService bgExec = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "settings-bg");
        t.setDaemon(true);
        return t;
    });
    private final AtomicBoolean isBusy = new AtomicBoolean(false);

    /** Replaced with "true" by SpoofHooks when LSPosed / Vector hooks this app. */
    static boolean isModuleActive() { return false; }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        CrashReporter.install(this);
        ensureCoreState();
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        setContentView(R.layout.activity_settings);

        appBarLayout = findViewById(R.id.app_bar);
        collapsingToolbar = findViewById(R.id.collapsing_toolbar);
        toolbar = findViewById(R.id.toolbar);
        masterSwitchBar = findViewById(R.id.master_switch_bar);
        bottomChromeContainer = findViewById(R.id.bottom_chrome_container);
        bottomNav = findViewById(R.id.bottom_navigation);

        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            handleBackNavigation();
        });
        appBarLayout.setUseFloatingToolbar(false);
        appBarLayout.seslSetAllowStateToHide(false);
        collapsingToolbar.seslEnableFadeToolbarTitle(true);

        // Edge glow overlay (non-interactive)
        aiGlow = new AiEdgeGlowOverlay(this, SeslDesignHelper.isDarkMode(this));
        FrameLayout glowHost = findViewById(R.id.edge_glow_host);
        glowHost.addView(aiGlow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Edge-to-edge system bar & cutout insets (clipped outer host matches ScreenRig 2.0.0)
        View settingsRoot = findViewById(R.id.settings_root);
        View contentHost = findViewById(R.id.settings_content_host);
        final int padH = SeslDesignHelper.dp(this, 16f);
        final int padTop = SeslDesignHelper.dp(this, 6f);
        final int padBottom = SeslDesignHelper.dp(this, 10f);
        ViewCompat.setOnApplyWindowInsetsListener(settingsRoot, (v, windowInsets) -> {
            Insets sysBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets safeBars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            contentHost.setPadding(safeBars.left, safeBars.top, safeBars.right, 0);
            bottomChromeContainer.setPadding(
                    padH + safeBars.left,
                    padTop,
                    padH + safeBars.right,
                    padBottom + sysBars.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(settingsRoot);

        // Authentic SESL9 Master SwitchBar
        masterSwitchBar.setSwitchBarText(R.string.sesl_switchbar_on, R.string.sesl_switchbar_off);
        syncMasterSwitchBar();
        masterSwitchBar.addOnSwitchChangeListener((switchView, isChecked) -> {
            if (suppressSwitchBarCallback) return;
            OneUiHaptics.play(switchView, isChecked
                    ? OneUiHaptics.Effect.TOGGLE_ON : OneUiHaptics.Effect.TOGGLE_OFF);
            FlavorUiBridge.onMasterSwitchChanged(this, prefs, currentTabId, isChecked);
        });

        // Authentic SESL9 Floating Pill BottomNavigationView (ScreenRig 2.0.0 pattern + active tab accent)
        ColorStateList navTint = new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_checked},
                        new int[]{}
                },
                new int[]{
                        SeslDesignHelper.accentColor(this),
                        ContextCompat.getColor(this, R.color.oneui_text_secondary)
                });
        bottomNav.setItemIconTintList(navTint);
        bottomNav.setItemTextColor(navTint);
        SeslGlassHelper.applyFloatingPillGlass(bottomNav);
        bottomNav.setOnItemSelectedListener(item -> {
            if (suppressNavCallback) return true;
            int id = item.getItemId();
            if (!FlavorUiBridge.isTopTabId(id)) {
                return false;
            }
            FragmentManager fm = getSupportFragmentManager();
            if (id == currentTabId && fm.getBackStackEntryCount() == 0) {
                appBarLayout.seslSetExpanded(true);
                return true;
            }
            OneUiHaptics.play(bottomNav, OneUiHaptics.Effect.TICK);
            showTopLevelTab(id);
            return true;
        });

        // Sync chrome when popping sub-pages
        getSupportFragmentManager().addOnBackStackChangedListener(() -> {
            if (isFinishing() || isDestroyed()) return;
            FragmentManager fm = getSupportFragmentManager();
            if (fm.isDestroyed()) return;
            int count = fm.getBackStackEntryCount();
            while (subPageHeaders.size() > count) {
                subPageHeaders.pop();
            }
            refreshHeaderAndChrome();
            refreshCurrentFragment();
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                handleBackNavigation();
            }
        });

        currentTabId = savedInstanceState != null
                ? savedInstanceState.getInt(STATE_SELECTED_TAB, R.id.nav_home)
                : R.id.nav_home;
        if (!FlavorUiBridge.isTopTabId(currentTabId)) {
            currentTabId = R.id.nav_home;
        }
        showTopLevelTab(currentTabId);
        syncBottomNavSelection(currentTabId);

        refreshHeaderAndChrome();
        settingsRoot.post(() -> {
            pulseGlow(AiEdgeGlowOverlay.PulseKind.OPEN);
            CrashReporterUi.checkPendingCrashOnLaunch(this, prefs, bgExec);
        });
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_SELECTED_TAB, currentTabId);
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        pulseGlow(AiEdgeGlowOverlay.PulseKind.OPEN);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAllState();
    }

    @Override
    protected void onDestroy() {
        bgExec.shutdownNow();
        super.onDestroy();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_settings_toolbar, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        int iconTint = ContextCompat.getColor(this, R.color.oneui_text_primary);
        FlavorUiBridge.prepareToolbarMenu(this, menu);
        for (int i = 0; i < menu.size(); i++) {
            Drawable icon = menu.getItem(i).getIcon();
            if (icon != null) {
                Drawable wrapped = DrawableCompat.wrap(icon.mutate());
                DrawableCompat.setTint(wrapped, iconTint);
                menu.getItem(i).setIcon(wrapped);
            }
        }
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onMenuOpened(int featureId, Menu menu) {
        SeslGlassHelper.enhanceToolbarOverflowPopup(toolbar);
        return super.onMenuOpened(featureId, menu);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home) {
            handleBackNavigation();
            return true;
        }
        if (FlavorUiBridge.handleToolbarOptionsItem(this, id)) {
            OneUiHaptics.play(toolbar, OneUiHaptics.Effect.TAP);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void handleBackNavigation() {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isDestroyed()) return;
        if (fm.getBackStackEntryCount() > 0) {
            if (!fm.isStateSaved()) {
                fm.popBackStack();
            }
            return;
        }
        if (currentTabId != R.id.nav_home) {
            selectTab(R.id.nav_home);
            return;
        }
        finish();
    }

    private static String tagForTab(int navId) {
        return FlavorUiBridge.tagForTab(navId);
    }

    private Fragment createTabFragment(int navId) {
        return FlavorUiBridge.createTabFragment(navId);
    }

    private void syncBottomNavSelection(int navId) {
        if (bottomNav != null && bottomNav.getSelectedItemId() != navId) {
            suppressNavCallback = true;
            bottomNav.setSelectedItemId(navId);
            suppressNavCallback = false;
        }
    }

    /**
     * ScreenRig 2.0.0 add/show/hide top-level tab switching pattern.
     * Avoids tearing down child FragmentManagers on tab change or activity pause.
     */
    private void showTopLevelTab(int navId) {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isDestroyed() || isFinishing() || isDestroyed()) return;

        String tag = tagForTab(navId);
        currentTabId = navId;
        if (fm.getBackStackEntryCount() > 0 && !fm.isStateSaved()) {
            subPageHeaders.clear();
            fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }

        Set<String> topTags = FlavorUiBridge.topTabTags();
        FragmentTransaction tx = fm.beginTransaction();
        for (Fragment existing : fm.getFragments()) {
            if (existing != null && topTags.contains(existing.getTag()) && !tag.equals(existing.getTag())) {
                tx.hide(existing);
            }
        }
        Fragment target = fm.findFragmentByTag(tag);
        if (target == null) {
            target = createTabFragment(navId);
            tx.add(R.id.fragment_container, target, tag);
        } else {
            tx.show(target);
        }
        tx.commitAllowingStateLoss();
        activeTabTag = tag;
        if (appBarLayout != null) {
            appBarLayout.seslSetExpanded(true);
        }
        syncMasterSwitchBar();
        refreshHeaderAndChrome();
        final Fragment refreshTarget = target;
        if (toolbar != null) {
            toolbar.post(() -> refreshFragmentInstance(refreshTarget));
        }
    }

    private void syncMasterSwitchBar() {
        if (masterSwitchBar == null || prefs == null) return;
        boolean enabled = FlavorUiBridge.getMasterSwitchChecked(this, prefs, currentTabId);
        suppressSwitchBarCallback = true;
        masterSwitchBar.setCheckedInternal(enabled);
        suppressSwitchBarCallback = false;
    }

    void refreshCurrentFragmentPublic() {
        refreshCurrentFragment();
    }

    private void refreshCurrentFragment() {
        if (isFinishing() || isDestroyed()) return;
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isDestroyed()) return;
        List<Fragment> fragments = fm.getFragments();
        for (int i = fragments.size() - 1; i >= 0; i--) {
            Fragment f = fragments.get(i);
            if (f != null && f.isAdded() && !f.isHidden()) {
                refreshFragmentInstance(f);
                return;
            }
        }
    }

    private void refreshFragmentInstance(@Nullable Fragment f) {
        if (f == null || !f.isAdded() || f.isDetached()) return;
        if (f instanceof HomeFragment) {
            ((HomeFragment) f).refreshUi();
        } else if (f instanceof BaseSeslPrefsFragment) {
            ((BaseSeslPrefsFragment) f).reloadScreen();
        } else if (f instanceof CompanionMatrixFragment) {
            ((CompanionMatrixFragment) f).refreshUi();
        } else {
            FlavorUiBridge.refreshExtraFragment(f);
        }
    }

    private String buildLiveStatusSubtitle() {
        return FlavorUiBridge.buildMainSubtitle(this, prefs, device, worldReadable, isModuleActive());
    }

    @SuppressWarnings("deprecation")
    private void ensureCoreState() {
        if (prefs == null) {
            if (BuildConfig.IS_PLAY_FLAVOR) {
                prefs = getSharedPreferences(Config.PREFS, Context.MODE_PRIVATE);
                worldReadable = false;
            } else {
                try {
                    prefs = getSharedPreferences(Config.PREFS, Context.MODE_WORLD_READABLE);
                    worldReadable = true;
                } catch (SecurityException e) {
                    prefs = getSharedPreferences(Config.PREFS, Context.MODE_PRIVATE);
                    worldReadable = false;
                }
            }
            OneUiHaptics.setEnabledCache(prefs.getBoolean(Config.K_HAPTICS, Config.D_HAPTICS));
        }
        if (device == null) {
            device = CompatChecker.probe(this, worldReadable, !BuildConfig.IS_PLAY_FLAVOR && isModuleActive());
        }
        if (compat == null && !BuildConfig.IS_PLAY_FLAVOR) {
            compat = CompatChecker.evaluate(device);
        }
        if (sessionBaseline == null && !BuildConfig.IS_PLAY_FLAVOR) {
            sessionBaseline = readSnapshot();
        }
    }

    // ==================== SettingsHost Implementation ====================

    @Override
    public SharedPreferences getSpoofPrefs() {
        ensureCoreState();
        return prefs;
    }

    @Override
    public boolean isWorldReadable() {
        ensureCoreState();
        return worldReadable;
    }

    @Override
    public boolean isModuleHookActive() {
        return isModuleActive();
    }

    @Override
    public CompatChecker.DeviceSnapshot getDeviceSnapshot() {
        ensureCoreState();
        return device;
    }

    @Override
    public Map<String, CompatChecker.FeatureStatus> getCompatMap() {
        ensureCoreState();
        return compat != null ? compat : java.util.Collections.emptyMap();
    }

    @Override
    public List<CompatChecker.DiagnosticTip> getDiagnosticTips() {
        if (BuildConfig.IS_PLAY_FLAVOR) return java.util.Collections.emptyList();
        return CompatChecker.diagnoseIssues(
                device,
                prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED),
                prefs.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE),
                prefs.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER),
                prefs.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST),
                prefs.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE),
                readPresetMap(),
                prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED));
    }

    @Override
    public RestartHelper.RestartPlan getPendingRestartPlan() {
        return RestartHelper.computePlan(sessionBaseline, readSnapshot());
    }

    @Override
    public boolean isPresetOn(String presetId) {
        Boolean def = Config.PRESET_DEFAULTS.get(presetId);
        return prefs.getBoolean(Config.K_PRESET_PREFIX + presetId, Boolean.TRUE.equals(def));
    }

    @Override
    public boolean isCategoryAvailable(String catKey) {
        CompatChecker.FeatureStatus st = compat.get(catKey);
        return st == null || st.available;
    }

    @Override
    public boolean isManualOverrideOn(String catKey) {
        return prefs.getBoolean(Config.K_OVERRIDE_PREFIX + catKey, false);
    }

    @Override
    public boolean isCategoryDimmed(String catKey) {
        return !isCategoryAvailable(catKey) && !isManualOverrideOn(catKey);
    }

    @Override
    public String unavailableBadge(String catKey, String fallback) {
        CompatChecker.FeatureStatus st = compat.get(catKey);
        if (st != null && st.badge != null && !st.badge.isEmpty()) {
            return st.badge;
        }
        return fallback;
    }

    @Override
    public String pkgVersion(String pkg) {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(pkg, 0);
            if (pi == null) return null;
            return pi.versionName != null ? pi.versionName : String.valueOf(pi.getLongVersionCode());
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    public Intent safeLaunchIntent(String pkg) {
        if (pkg == null) return null;
        try {
            return getPackageManager().getLaunchIntentForPackage(pkg);
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    public String installedVersionName() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (pi != null && pi.versionName != null && !pi.versionName.trim().isEmpty()) {
                return pi.versionName.trim();
            }
        } catch (Throwable ignored) {}
        return "4.1.1";
    }

    private long installedVersionCode() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (pi != null) return pi.getLongVersionCode();
        } catch (Throwable ignored) {}
        return 29L;
    }

    @Override
    public String getUpdateStatusText() {
        return updateStatusText;
    }

    @Override
    public boolean isUpdateChecking() {
        return updateChecking;
    }

    @Override
    public void onPrefChanged() {
        syncMasterSwitchBar();
        refreshHeaderAndChrome();
        pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
        invalidateOptionsMenu();
    }

    @Override
    public void togglePresetWithFeatureSync(String presetId, boolean checked) {
        SharedPreferences.Editor ed = prefs.edit();
        ed.putBoolean(Config.K_PRESET_PREFIX + presetId, checked);
        if ("writing_assist".equals(presetId) || "transcript_assist".equals(presetId) || "bixby".equals(presetId)) {
            if (checked) {
                ed.putBoolean(Config.K_AI_ASSIST_SUITE, true);
            } else {
                boolean anyOther = (!"writing_assist".equals(presetId) && isPresetOn("writing_assist"))
                        || (!"transcript_assist".equals(presetId) && isPresetOn("transcript_assist"))
                        || (!"bixby".equals(presetId) && isPresetOn("bixby"));
                if (!anyOther) {
                    ed.putBoolean(Config.K_AI_ASSIST_SUITE, false);
                }
            }
        } else if ("photoeditor".equals(presetId)) {
            ed.putBoolean(Config.K_OBJECT_ERASER, checked);
        } else if ("health_assist".equals(presetId)) {
            ed.putBoolean(Config.K_HEALTH_ASSIST, checked);
        } else if ("now_suite".equals(presetId)) {
            ed.putBoolean(Config.K_NOW_SUITE, checked);
        }
        ed.commit();
        onPrefChanged();
    }

    @Override
    public void pulseGlow(AiEdgeGlowOverlay.PulseKind kind) {
        boolean glowOn = prefs != null && prefs.getBoolean(Config.K_EDGE_GLOW, Config.D_EDGE_GLOW);
        if (aiGlow != null) {
            aiGlow.pulseIfEnabled(kind, glowOn);
        }
        if (kind == AiEdgeGlowOverlay.PulseKind.APPLY && toolbar != null) {
            OneUiHaptics.play(toolbar, OneUiHaptics.Effect.AI_PULSE);
        }
    }

    @Override
    public void previewEdgeGlow() {
        if (aiGlow != null) {
            aiGlow.pulse(AiEdgeGlowOverlay.PulseKind.APPLY);
        }
        if (toolbar != null) {
            OneUiHaptics.play(toolbar, OneUiHaptics.Effect.AI_PULSE);
        }
    }

    @Override
    public void refreshAllState() {
        if (prefs == null || isFinishing() || isDestroyed()) return;
        device = CompatChecker.probe(this, worldReadable, !BuildConfig.IS_PLAY_FLAVOR && isModuleActive());
        if (!BuildConfig.IS_PLAY_FLAVOR) {
            compat = CompatChecker.evaluate(device);
        }
        syncMasterSwitchBar();
        refreshHeaderAndChrome();
        refreshCurrentFragment();
        invalidateOptionsMenu();
    }

    @Override
    public void refreshHeaderAndChrome() {
        if (isFinishing() || isDestroyed()) return;
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isDestroyed()) return;
        boolean inSubPage = fm.getBackStackEntryCount() > 0;
        ActionBar ab = getSupportActionBar();
        if (ab != null) {
            ab.setDisplayHomeAsUpEnabled(inSubPage);
            ab.setHomeButtonEnabled(inSubPage);
        }

        if (inSubPage && !subPageHeaders.isEmpty()) {
            SubPageHeader hdr = subPageHeaders.peek();
            toolbar.setNavigationIcon(SeslDesignHelper.tintedIcon(
                    this, R.drawable.ic_oui_back, R.color.oneui_text_primary));
            toolbar.setNavigationContentDescription("Back");
            collapsingToolbar.setTitle(hdr.title);
            collapsingToolbar.seslSetSubtitle(hdr.subtitle != null ? hdr.subtitle : "");
            masterSwitchBar.setVisibility(View.GONE);
            bottomChromeContainer.setVisibility(View.GONE);
        } else {
            toolbar.setNavigationIcon(null);
            collapsingToolbar.setTitle(getString(R.string.sesl_main_title));
            collapsingToolbar.seslSetSubtitle(buildLiveStatusSubtitle());
            boolean showSwitch = FlavorUiBridge.shouldShowMasterSwitchBar(currentTabId, false);
            masterSwitchBar.setVisibility(showSwitch ? View.VISIBLE : View.GONE);
            if (showSwitch) {
                syncMasterSwitchBar();
            }
            bottomChromeContainer.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void navigateToSubPage(Fragment fragment, String title, String subtitle) {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isDestroyed() || isFinishing() || isDestroyed()) return;
        subPageHeaders.push(new SubPageHeader(title, subtitle));

        FragmentTransaction tx = fm.beginTransaction();
        tx.setCustomAnimations(
                R.animator.sesl_fragment_open_enter,
                R.animator.sesl_fragment_open_exit,
                R.animator.sesl_fragment_close_enter,
                R.animator.sesl_fragment_close_exit);
        for (Fragment existing : fm.getFragments()) {
            if (existing != null && existing.isAdded() && !existing.isHidden()) {
                tx.hide(existing);
            }
        }
        String subTag = "sub_" + (++subPageSeq);
        tx.add(R.id.fragment_container, fragment, subTag);
        tx.addToBackStack(title);
        tx.commitAllowingStateLoss();
        appBarLayout.seslSetExpanded(true);
        refreshHeaderAndChrome();
    }

    @Override
    public void selectTab(int navItemId) {
        showTopLevelTab(navItemId);
        syncBottomNavSelection(navItemId);
    }

    @Override
    public void runOneTapAutoSetup() {
        if (BuildConfig.IS_PLAY_FLAVOR) return;
        Map<String, Object> rec = CompatChecker.computeAutoSetupPrefs(device);
        SharedPreferences.Editor ed = prefs.edit();
        int enabledCount = 0;
        for (Map.Entry<String, Object> e : rec.entrySet()) {
            String k = e.getKey();
            Object v = e.getValue();
            if (v instanceof Boolean) {
                boolean b = (Boolean) v;
                ed.putBoolean(k, b);
                if (b && !Config.K_FEATURES.equals(k) && !Config.K_GETPROP.equals(k)) {
                    enabledCount++;
                }
            } else if (v instanceof Integer) {
                ed.putInt(k, (Integer) v);
            } else if (v instanceof String) {
                ed.putString(k, (String) v);
            }
        }
        ed.commit();
        syncMasterSwitchBar();
        refreshHeaderAndChrome();
        refreshCurrentFragment();
        invalidateOptionsMenu();
        pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
        showToast("Auto-setup applied (" + enabledCount + " safe options enabled). Tap Apply & restart when ready.");
    }

    @Override
    public void switchOffRiskyPresets() {
        prefs.edit()
                .putBoolean(Config.K_PRESET_PREFIX + "samsung_camera", false)
                .putBoolean(Config.K_PRESET_PREFIX + "store", false)
                .putBoolean(Config.K_PRESET_PREFIX + "settings", false)
                .putBoolean(Config.K_ANY_SCOPED, false)
                .commit();
        onPrefChanged();
        refreshCurrentFragment();
        showToast("Risky presets switched off.");
    }

    @Override
    public void promptRestartAllOrPending(boolean forceAll) {
        if (BuildConfig.IS_PLAY_FLAVOR) return;
        RestartHelper.RestartPlan plan = forceAll
                ? RestartHelper.computePlan(null, readSnapshot())
                : RestartHelper.computePlan(sessionBaseline, readSnapshot());
        if (!plan.hasActions()) {
            plan = RestartHelper.computePlan(null, readSnapshot());
        }
        if (!plan.hasActions()) {
            showToast("No scoped apps or System UI toggles are enabled.");
            return;
        }
        promptRestart(plan);
    }

    @Override
    public void promptRestartPackages(List<String> pkgs, boolean includeSystemUi) {
        if (BuildConfig.IS_PLAY_FLAVOR) return;
        RestartHelper.RestartPlan plan = (pkgs == null)
                ? RestartHelper.computePlan(null, readSnapshot())
                : RestartHelper.planForPackages(pkgs, includeSystemUi);
        if (!plan.hasActions()) {
            showToast("No apps need restarting for this feature.");
            return;
        }
        promptRestart(plan);
    }

    private void promptRestart(final RestartHelper.RestartPlan plan) {
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(this)
                .setTitle("Restart apps to apply changes?")
                .setMessage(plan.describeForUser()
                        + "\n\nGrant root (KernelSU or Magisk) if prompted. Apply these restarts now?")
                .setPositiveButton("Restart now", (d, w) -> {
                    if (!runExclusiveAsync(() -> {
                        final RestartHelper.ExecResult res = RestartHelper.executeWithRoot(plan);
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            if (res.rootAvailable) {
                                sessionBaseline = readSnapshot();
                                invalidateOptionsMenu();
                                refreshCurrentFragment();
                                pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
                                showToast(res.message);
                            } else {
                                OneUiHaptics.play(toolbar, OneUiHaptics.Effect.REJECT);
                                SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(this)
                                        .setTitle("Root permission needed")
                                        .setMessage(res.message)
                                        .setPositiveButton("OK", null));
                            }
                        });
                    })) return;
                    showToast("Restarting changed apps...");
                })
                .setNegativeButton("Later", (d, w) ->
                        showToast("Saved. Force-stop changed apps manually when ready.")));
    }

    @Override
    public void runBugReport() {
        final String installedVer = installedVersionName();
        final long code = installedVersionCode();
        if (!runExclusiveAsync(() -> {
            final String baseReport = BugReportCollector.collect(
                    getApplicationContext(), installedVer, code, worldReadable,
                    !BuildConfig.IS_PLAY_FLAVOR && isModuleActive(), prefs);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                final String[] activeReport = new String[]{baseReport};
                float d = getResources().getDisplayMetrics().density;

                LinearLayout wrap = new LinearLayout(this);
                wrap.setOrientation(LinearLayout.VERTICAL);
                wrap.setPadding(Math.round(20f * d), Math.round(10f * d), Math.round(20f * d), Math.round(6f * d));

                if (!BuildConfig.IS_PLAY_FLAVOR && RootLogBridge.isRootLogSupported()) {
                    AppCompatButton rootLogsBtn = (AppCompatButton) getLayoutInflater()
                            .inflate(R.layout.view_sesl_btn_secondary, wrap, false);
                    rootLogsBtn.setText("Include root crash & Ask Bixby probes (su)");
                    SeslDesignHelper.applySecondaryPill(rootLogsBtn);
                    LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    blp.bottomMargin = Math.round(10f * d);
                    wrap.addView(rootLogsBtn, blp);

                    ScrollView sv = new ScrollView(this);
                    final TextView tv = new TextView(this);
                    tv.setText(baseReport);
                    tv.setTextSize(11.5f);
                    tv.setTypeface(Typeface.MONOSPACE);
                    tv.setTextIsSelectable(true);
                    tv.setPadding(Math.round(4f * d), Math.round(4f * d), Math.round(4f * d), Math.round(8f * d));
                    sv.addView(tv);
                    wrap.addView(sv, new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, Math.round(320f * d)));

                    rootLogsBtn.setOnClickListener(v -> {
                        if (!runExclusiveAsync(() -> {
                            final String rootSection = BugReportCollector.collectRootLogs();
                            runOnUiThread(() -> {
                                if (isFinishing() || isDestroyed()) return;
                                activeReport[0] = baseReport + "\n" + rootSection;
                                tv.setText(activeReport[0]);
                                rootLogsBtn.setText("Root probes & crash logs included");
                                rootLogsBtn.setAlpha(0.6f);
                                pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                            });
                        })) return;
                        rootLogsBtn.setEnabled(false);
                        rootLogsBtn.setText("Collecting root probes & logs...");
                    });
                } else {
                    ScrollView sv = new ScrollView(this);
                    final TextView tv = new TextView(this);
                    tv.setText(baseReport);
                    tv.setTextSize(11.5f);
                    tv.setTypeface(Typeface.MONOSPACE);
                    tv.setTextIsSelectable(true);
                    tv.setPadding(Math.round(4f * d), Math.round(4f * d), Math.round(4f * d), Math.round(8f * d));
                    sv.addView(tv);
                    wrap.addView(sv, new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, Math.round(340f * d)));
                }

                AlertDialog.Builder dlgBuilder = new AlertDialog.Builder(this)
                        .setTitle(BuildConfig.IS_PLAY_FLAVOR ? "Device Diagnostics Report" : "Diagnostics & Bug Report")
                        .setView(wrap)
                        .setPositiveButton("Copy", (dlg, w) ->
                                copyToClipboard("Features Unlocker Report", activeReport[0], "Report copied to clipboard."))
                        .setNeutralButton("Share", (dlg, w) -> {
                            Intent send = new Intent(Intent.ACTION_SEND);
                            send.setType("text/plain");
                            send.putExtra(Intent.EXTRA_SUBJECT, "Features Unlocker v" + installedVer + " diagnostic report");
                            send.putExtra(Intent.EXTRA_TEXT, activeReport[0]);
                            startActivity(Intent.createChooser(send, "Share diagnostic report"));
                        });
                if (!BuildConfig.IS_PLAY_FLAVOR) {
                    dlgBuilder.setNegativeButton("GitHub Issue", (dlg, w) -> {
                        String issueTitle = "Report: " + Build.MODEL + " (v" + installedVer + ")";
                        openUrl(BugReportCollector.buildGitHubIssueUrl(issueTitle, activeReport[0]));
                    });
                } else {
                    dlgBuilder.setNegativeButton("Close", null);
                }
                SeslGlassHelper.showGlassDialog(dlgBuilder);
            });
        })) return;
        showToast("Collecting privacy-sanitized diagnostic report...");
    }

    @Override
    public void runUpdateCheck() {
        if (!BuildConfig.ENABLE_GITHUB_OTA) {
            showToast("Updates are delivered through Google Play.");
            return;
        }
        if (updateChecking) return;
        final String installedVer = installedVersionName();
        if (!runExclusiveAsync(() -> {
            final UpdateChecker.CheckResult res = UpdateChecker.fetchLatestRelease();
            runOnUiThread(() -> {
                updateChecking = false;
                if (isFinishing() || isDestroyed()) return;
                if (res.info == null) {
                    String err = res.error != null ? res.error : "Unknown update error";
                    updateStatusText = err;
                    refreshCurrentFragment();
                    SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(this)
                            .setTitle("Update check failed")
                            .setMessage(err + "\n\nYou can still open GitHub Releases in your browser.")
                            .setPositiveButton("GitHub Releases", (d, w) -> openUrl(Config.URL_LATEST_RELEASE))
                            .setNegativeButton("Close", null));
                    return;
                }
                final UpdateChecker.ReleaseInfo info = res.info;
                pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
                if (UpdateChecker.isNewer(installedVer, info.tagName)) {
                    updateStatusText = "Update available: " + info.tagName;
                    refreshCurrentFragment();
                    StringBuilder msg = new StringBuilder();
                    msg.append("Installed: v").append(installedVer).append("\n");
                    msg.append("Latest: ").append(info.tagName).append("\n\n");
                    if (info.notes != null && !info.notes.isEmpty()) msg.append(info.notes).append("\n\n");
                    msg.append("Remember: reinstall without ADB incremental mode and restart System UI if scoped.");
                    final String dlUrl = info.apkDownloadUrl != null ? info.apkDownloadUrl : info.htmlUrl;
                    SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(this)
                            .setTitle("Update available: " + info.tagName)
                            .setMessage(msg.toString())
                            .setPositiveButton("Download APK", (d, w) -> openUrl(dlUrl))
                            .setNeutralButton("Release page", (d, w) -> openUrl(info.htmlUrl))
                            .setNegativeButton("Later", null));
                } else {
                    updateStatusText = "Up to date (v" + installedVer + ", latest " + info.tagName + ")";
                    refreshCurrentFragment();
                    showToast("You are on the latest version (" + info.tagName + ").");
                }
            });
        })) return;
        updateChecking = true;
        updateStatusText = "Checking GitHub Releases...";
        refreshCurrentFragment();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void startAiXmlZipExport() {
        if (BuildConfig.IS_PLAY_FLAVOR) return;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/zip");
        i.putExtra(Intent.EXTRA_TITLE, FloatingFeaturePatchHelper.ZIP_FILENAME);
        try {
            startActivityForResult(i, REQ_EXPORT_AI_XML_ZIP);
        } catch (Throwable t) {
            showToast("Could not open file saver.");
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void startTorchZipExport() {
        if (BuildConfig.IS_PLAY_FLAVOR) return;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/zip");
        i.putExtra(Intent.EXTRA_TITLE, TorchFixHelper.ZIP_FILENAME);
        try {
            startActivityForResult(i, REQ_EXPORT_TORCH_ZIP);
        } catch (Throwable t) {
            showToast("Could not open file saver.");
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void startSettingsBackup() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, SettingsBackupHelper.BACKUP_FILENAME);
        try {
            startActivityForResult(i, REQ_BACKUP_JSON);
        } catch (Throwable t) {
            showToast("Could not open file saver.");
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void startSettingsRestore() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "*/*"});
        try {
            startActivityForResult(i, REQ_RESTORE_JSON);
        } catch (Throwable t) {
            showToast("Could not open file picker.");
        }
    }

    @Override
    public void promptResetDefaults() {
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(this)
                .setTitle("Reset to safe defaults?")
                .setMessage(BuildConfig.IS_PLAY_FLAVOR
                        ? "This resets all Features Unlocker preferences to safe defaults."
                        : "This resets all Features Unlocker spoof switches, presets, and manual overrides to safe defaults.")
                .setPositiveButton("Reset", (d, w) -> {
                    prefs.edit().clear().commit();
                    OneUiHaptics.setEnabledCache(Config.D_HAPTICS);
                    onPrefChanged();
                    refreshCurrentFragment();
                    showToast("Reset to safe defaults.");
                })
                .setNegativeButton("Cancel", null));
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();

        if (!BuildConfig.IS_PLAY_FLAVOR && requestCode == REQ_EXPORT_TORCH_ZIP) {
            runExclusiveAsync(() -> {
                String err = null;
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os == null) throw new IllegalStateException("Output stream unavailable");
                    os.write(TorchFixHelper.buildZipFromAssets(getApplicationContext()));
                    os.flush();
                } catch (Throwable t) {
                    err = t.getMessage();
                }
                final String finalErr = err;
                runOnUiThread(() -> finishSafWrite(finalErr, "Saved " + TorchFixHelper.ZIP_FILENAME));
            });
        } else if (!BuildConfig.IS_PLAY_FLAVOR && requestCode == REQ_EXPORT_AI_XML_ZIP) {
            final boolean sepBasic = prefs.getBoolean(Config.K_FF_SEP_BASIC_BOOST, Config.D_FF_SEP_BASIC_BOOST);
            runExclusiveAsync(() -> {
                String err = null;
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os == null) throw new IllegalStateException("Output stream unavailable");
                    os.write(FloatingFeaturePatchHelper.buildZipFromAssets(getApplicationContext(), sepBasic));
                    os.flush();
                } catch (Throwable t) {
                    err = t.getMessage();
                }
                final String finalErr = err;
                runOnUiThread(() -> finishSafWrite(finalErr, "Saved " + FloatingFeaturePatchHelper.ZIP_FILENAME));
            });
        } else if (requestCode == REQ_BACKUP_JSON) {
            final Map<String, ?> snapshot = new LinkedHashMap<>(prefs.getAll());
            runExclusiveAsync(() -> {
                String err = null;
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os == null) throw new IllegalStateException("Output stream unavailable");
                    os.write(SettingsBackupHelper.exportJson(snapshot).getBytes(StandardCharsets.UTF_8));
                    os.flush();
                } catch (Throwable t) {
                    err = t.getMessage();
                }
                final String finalErr = err;
                runOnUiThread(() -> finishSafWrite(finalErr, "Backup saved (" + SettingsBackupHelper.BACKUP_FILENAME + ")"));
            });
        } else if (requestCode == REQ_RESTORE_JSON) {
            runExclusiveAsync(() -> {
                String err = null;
                Map<String, Object> parsed = null;
                try (InputStream is = getContentResolver().openInputStream(uri)) {
                    if (is == null) throw new IllegalStateException("Input stream unavailable");
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int total = 0;
                    int n;
                    while ((n = is.read(buf)) > 0 && total < 256 * 1024) {
                        baos.write(buf, 0, n);
                        total += n;
                    }
                    parsed = SettingsBackupHelper.parseJson(new String(baos.toByteArray(), StandardCharsets.UTF_8));
                } catch (Throwable t) {
                    err = t.getMessage();
                }
                final String finalErr = err;
                final Map<String, Object> finalParsed = parsed;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (finalErr != null) {
                        OneUiHaptics.play(toolbar, OneUiHaptics.Effect.REJECT);
                        showToast("Restore failed: " + finalErr);
                        return;
                    }
                    if (finalParsed == null) {
                        OneUiHaptics.play(toolbar, OneUiHaptics.Effect.REJECT);
                        showToast("Invalid backup file. Choose a Features Unlocker JSON backup.");
                        return;
                    }
                    int count = SettingsBackupHelper.applyToPrefs(prefs, finalParsed);
                    OneUiHaptics.setEnabledCache(prefs.getBoolean(Config.K_HAPTICS, Config.D_HAPTICS));
                    syncMasterSwitchBar();
                    refreshHeaderAndChrome();
                    refreshCurrentFragment();
                    invalidateOptionsMenu();
                    pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
                    showToast("Restored " + count + " settings. Tap Apply & restart if needed.");
                });
            });
        }
    }

    private void finishSafWrite(@Nullable String err, String okMsg) {
        if (isFinishing() || isDestroyed()) return;
        if (err == null) {
            pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
            OneUiHaptics.play(toolbar, OneUiHaptics.Effect.CONFIRM);
            showToast(okMsg);
        } else {
            OneUiHaptics.play(toolbar, OneUiHaptics.Effect.REJECT);
            showToast("Save failed: " + err);
        }
    }

    @Override
    public void openSamsungGalaxyAiSettings() {
        try {
            startActivity(new Intent("com.samsung.android.settings.action.INTELLIGENCE_SERVICE_SETTINGS"));
            return;
        } catch (Throwable ignored) {}
        try {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
            showToast("Opened Settings. Look for Galaxy AI under Advanced features.");
        } catch (Throwable t) {
            showToast("Could not open device Settings.");
        }
    }

    @Override
    public void openXposedManager() {
        FlavorUiBridge.openXposedManager(this);
    }

    @Override
    public void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Throwable t) {
            showToast("Could not open browser.");
        }
    }

    @Override
    public void copyToClipboard(String label, String text, String toastMsg) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, text));
            pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
            showToast(toastMsg);
        }
    }

    @Override
    public void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override
    public void showMonospaceDialog(String title, String body, String copyLabel) {
        float d = getResources().getDisplayMetrics().density;
        ScrollView sv = new ScrollView(this);
        TextView tv = new TextView(this);
        tv.setText(body);
        tv.setTextSize(12f);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextIsSelectable(true);
        int p = Math.round(20f * d);
        tv.setPadding(p, Math.round(12f * d), p, Math.round(12f * d));
        sv.addView(tv);
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(sv)
                .setPositiveButton("Copy", (dlg, w) ->
                        copyToClipboard(copyLabel, body, "Copied to clipboard."))
                .setNegativeButton("Close", null));
    }

    @Override
    public boolean runExclusiveAsync(final Runnable task) {
        if (!isBusy.compareAndSet(false, true)) {
            showToast("Another action is still running. Please wait a moment.");
            return false;
        }
        try {
            bgExec.execute(() -> {
                try {
                    task.run();
                } finally {
                    isBusy.set(false);
                }
            });
            return true;
        } catch (Throwable rejected) {
            isBusy.set(false);
            return false;
        }
    }

    @Override
    public void runBackground(final Runnable task) {
        try {
            bgExec.execute(task);
        } catch (Throwable ignored) {}
    }

    private Map<String, Boolean> readPresetMap() {
        Map<String, Boolean> presetMap = new LinkedHashMap<>();
        for (Map.Entry<String, Boolean> e : Config.PRESET_DEFAULTS.entrySet()) {
            presetMap.put(e.getKey(), prefs.getBoolean(
                    Config.K_PRESET_PREFIX + e.getKey(), Boolean.TRUE.equals(e.getValue())));
        }
        return presetMap;
    }

    private RestartHelper.PrefsSnapshot readSnapshot() {
        Map<String, Boolean> switches = readPresetMap();
        for (Config.AppGate gate : Config.AppGate.values()) {
            switches.put(gate.key, prefs.getBoolean(gate.key, false));
        }
        return new RestartHelper.PrefsSnapshot(
                prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED),
                prefs.getInt(Config.K_ONEUI, Config.D_ONEUI),
                prefs.getInt(Config.K_SEP, Config.D_SEP),
                prefs.getBoolean(Config.K_FEATURES, Config.D_FEATURES),
                prefs.getBoolean(Config.K_GETPROP, Config.D_GETPROP),
                prefs.getBoolean(Config.K_AI_VERSION_ON, Config.D_AI_VERSION_ON),
                prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION),
                prefs.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE),
                prefs.getBoolean(Config.K_MODEL_ON, Config.D_MODEL_ON),
                prefs.getString(Config.K_MODEL, Config.D_MODEL),
                prefs.getString(Config.K_MARKETNAME, Config.D_MARKETNAME),
                prefs.getString(Config.K_DEVICE, Config.D_DEVICE),
                prefs.getString(Config.K_PRODUCT, Config.D_PRODUCT),
                prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED),
                switches,
                prefs.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER),
                prefs.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE),
                prefs.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST),
                prefs.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE)
        );
    }
}
