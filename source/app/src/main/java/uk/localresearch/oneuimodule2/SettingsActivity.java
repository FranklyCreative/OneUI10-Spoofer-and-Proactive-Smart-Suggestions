package uk.localresearch.oneuimodule2;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import com.google.android.material.oneui.responsivepane.ResponsivePaneLayout;
import com.google.android.material.oneui.responsivepane.ResponsiveDrawerLayout;
import com.google.android.material.oneui.responsivepane.model.PaneState;
import com.google.android.material.oneui.responsivepane.model.ResponsiveConfig;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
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
import com.google.android.material.bottomsheet.BottomSheetDialog;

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
 * Flagship Samsung One UI 9 (SESL9) AppCompatActivity host for OneUi Pro v4.0,
 * aligned 1:1 with ScreenRig 2.0.0 design architecture.
 * Uses ScreenRig's add/show/hide top-level tab lifecycle to prevent FragmentManager teardown bugs,
 * centered floating pill BottomNavigationView with official One UI icons (ic_oui_*),
 * collapsing One UI 9 AppBarLayout, and native SeslSwitchBar master switch.
 */
public final class SettingsActivity extends AppCompatActivity implements SettingsHost {
    @Override
    protected void attachBaseContext(Context base) {
        AppAppearance.restore(base);
        super.attachBaseContext(base);
    }


    private static final int REQ_EXPORT_TORCH_ZIP = 77;
    private static final int REQ_EXPORT_AI_XML_ZIP = 78;
    private static final int REQ_BACKUP_JSON = 79;
    private static final int REQ_RESTORE_JSON = 80;
    private static final String STATE_SELECTED_TAB = "sesl_selected_tab";
    private static final String STATE_SUB_TITLES = "sesl_sub_titles";
    private static final String STATE_SUB_SUBTITLES = "sesl_sub_subtitles";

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
    private PendingRestartStore.State pendingState;

    private AppBarLayout appBarLayout;
    private CollapsingToolbarLayout collapsingToolbar;
    private Toolbar toolbar;
    private ScrollHeader scrollHeader;
    private View settingsContentHost;
    private View contentColumn;
    private SeslSwitchBar masterSwitchBar;
    private View bottomChromeContainer;
    private ScrollNavigation scrollNavigation;
    private View pendingRestartBar;
    private TextView pendingBarText;
    private AppCompatButton pendingBarAction;
    private BottomNavigationView bottomNav;
    private android.widget.ImageButton searchDock;

    boolean hasDockSearch() {
        return searchDock != null && searchDock.getVisibility() == View.VISIBLE;
    }

    private AiEdgeGlowOverlay aiGlow;

    private int lastFoldAvailWidth = -1;
    private int toolbarActions = 2;
    private int toolbarDestination = View.NO_ID;

    int toolbarActionSlots() { return toolbarActions; }

    private void fitToolbarActions() {
        android.util.DisplayMetrics metrics = getResources().getDisplayMetrics();
        int slots = 2;
        // SESL clears Toolbar.getTitle() while it crossfades the expanded and pinned headers.
        // Use the page title itself so the menu is stable throughout that transition.
        if (isInSubPage() && !subPageHeaders.isEmpty()) {
            String label = subPageHeaders.peek().title;
            if (label == null) label = "";
            android.text.TextPaint paint = new android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            paint.setTextSize(Math.max(19f * metrics.density, android.util.TypedValue.applyDimension(
                    android.util.TypedValue.COMPLEX_UNIT_SP, 19f, metrics)));
            int titleWidth = (int) Math.ceil(paint.measureText(label) + 10 * metrics.density);
            int available = lastFoldAvailWidth > 0 ? lastFoldAvailWidth :
                    Math.round(getResources().getConfiguration().screenWidthDp * metrics.density);
            slots = WindowPolicy.toolbarActions(available, titleWidth,
                    Math.round(48f * metrics.density), true);
        }
        if (slots != toolbarActions || toolbarDestination != currentTabId) {
            toolbarDestination = currentTabId;
            toolbarActions = slots;
            invalidateOptionsMenu();
        }
    }
    private int lastFoldScreenWidthDp = -1;
    private int lastFoldOrientation = -1;

    private int currentTabId = R.id.nav_home;
    private String activeTabTag = null;
    private boolean committingTab;
    private int requestedTab = View.NO_ID;
    private boolean animateRequestedTab;
    private boolean openingPage;
    private boolean closingPage;
    private Runnable requestedPage;
    private boolean requestedBack;
    private boolean measuringChrome;
    private int titleRequest;
    private boolean suppressSwitchBarCallback = false;
    private boolean suppressNavCallback = false;
    private boolean imeVisible = false;
    private int bottomChromeClearancePx = 0;
    private int safeBottomPx;
    private int lastFoldScreenHeightDp = -1;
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

        Configuration screen = getResources().getConfiguration();
        wideNavigation = WindowPolicy.useSideNavigation(screen.screenWidthDp, screen.screenHeightDp);
        setContentView(wideNavigation ? R.layout.settings_drawer : R.layout.activity_settings);

        appBarLayout = findViewById(R.id.app_bar);
        collapsingToolbar = findViewById(R.id.collapsing_toolbar);
        toolbar = findViewById(R.id.toolbar);
        settingsContentHost = findViewById(R.id.settings_content_host);
        contentColumn = findViewById(R.id.content_column);
        masterSwitchBar = findViewById(R.id.master_switch_bar);
        bottomChromeContainer = findViewById(R.id.bottom_chrome_container);
        pendingRestartBar = findViewById(R.id.pending_restart_bar);
        pendingBarText = findViewById(R.id.pending_bar_text);
        pendingBarAction = findViewById(R.id.pending_bar_action);
        bottomNav = findViewById(R.id.bottom_navigation);
        searchDock = findViewById(R.id.feature_search_dock);
        if (!wideNavigation) {
            scrollNavigation = new ScrollNavigation(bottomChromeContainer, bottomNav,
                    () -> pendingRestartBar.isShown() || searchDock.isActivated());
        }
        searchDock.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.oneui_text_primary)));

        if (pendingRestartBar != null) {
            SeslGlassHelper.applyPendingBarSurface(pendingRestartBar);
            pendingRestartBar.setOnClickListener(v -> {
                OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                openPendingRestartSheet();
            });
        }
        if (pendingBarAction != null) {
            SeslDesignHelper.applyPrimaryPill(pendingBarAction);
            pendingBarAction.setOnClickListener(v -> {
                OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                applyPendingRestartsDirect();
            });
        }

        setSupportActionBar(toolbar);
        SeslGlassHelper.attachToolbarOverflowWatcher(toolbar);
        if (wideNavigation) bindDrawer(savedInstanceState);
        toolbar.setNavigationOnClickListener(v -> {
            if (pane != null && getSupportFragmentManager().getBackStackEntryCount() == 0) {
                OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                if (pane.isOpen()) pane.close(); else pane.open();
                return;
            }
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            handleBackNavigation();
        });
        // Keep the SESL extended title and Back handling. Only the surfaces behind
        // the pinned controls change when the list scrolls.
        scrollHeader = findViewById(R.id.scroll_header);
        scrollHeader.track(toolbar, appBarLayout);
        appBarLayout.setTranslationZ(1f);
        collapsingToolbar.setBackgroundColor(getColor(R.color.oneui_background));
        collapsingToolbar.setContentScrimColor(android.graphics.Color.TRANSPARENT);
        collapsingToolbar.setStatusBarScrimColor(android.graphics.Color.TRANSPARENT);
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
        final int padH = getResources().getDimensionPixelSize(R.dimen.oneui_floating_margin_h);
        final int padTop = SeslDesignHelper.dp(this, 6f);
        final int padBottom = SeslDesignHelper.dp(this, 10f);
        ViewCompat.setOnApplyWindowInsetsListener(settingsRoot, (v, windowInsets) -> {
            Insets sysBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets safeBars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets imeInsets = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            imeVisible = imeInsets.bottom > sysBars.bottom;
            safeBottomPx = safeBars.bottom;
            // In two panes the outer frame already protects both columns from side cutouts.
            int left = wideNavigation ? 0 : safeBars.left;
            int right = wideNavigation ? 0 : safeBars.right;
            contentHost.setPadding(left, safeBars.top, right,
                    imeVisible ? imeInsets.bottom : 0);
            bottomChromeContainer.setPadding(
                    padH + left,
                    padTop,
                    padH + right,
                    padBottom + safeBars.bottom);
            if (contentHost.getWidth() > 0) applyResponsiveFoldLayout(true);
            syncFloatingBottomChrome();
            return windowInsets;
        });
        if (settingsContentHost != null) {
            settingsContentHost.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                if ((r - l) != (or - ol) || (b - t) != (ob - ot)) {
                    applyResponsiveFoldLayout(true);
                }
            });
            settingsContentHost.post(() -> applyResponsiveFoldLayout(savedInstanceState == null));
        }
        ViewCompat.requestApplyInsets(settingsRoot);

        bottomChromeContainer.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int h = (v.getVisibility() == View.VISIBLE) ? (b - t) : 0;
            h = WindowPolicy.clearance(safeBottomPx, h, imeVisible);
            if (h != bottomChromeClearancePx) {
                bottomChromeClearancePx = h;
                pushBottomClearanceToActiveFragment();
            }
        });

        // Authentic SESL9 Master SwitchBar (contextual per destination or SubPageSwitchController)
        syncMasterSwitchBar();
        // The same bar controls different preferences across pages. Never replay a
        // previous page's view state into the new page during a resize.
        masterSwitchBar.setSaveFromParentEnabled(false);
        masterSwitchBar.addOnSwitchChangeListener((switchView, isChecked) -> {
            if (suppressSwitchBarCallback || !masterSwitchBar.isShown()) return;
            OneUiHaptics.play(switchView, isChecked
                    ? OneUiHaptics.Effect.TOGGLE_ON : OneUiHaptics.Effect.TOGGLE_OFF);
            SubPageSwitchController subCtrl = findActiveSubPageSwitchController();
            if (subCtrl != null) {
                subCtrl.onSubPageSwitchChanged(isChecked);
            } else {
                FlavorUiBridge.onMasterSwitchChanged(this, prefs, currentTabId, isChecked);
            }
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
        bottomNav.setOnItemSelectedListener(item -> {
            if (scrollNavigation != null) scrollNavigation.reset();
            if (suppressNavCallback) return true;
            int id = item.getItemId();
            if (!FlavorUiBridge.isTopTabId(id)) {
                return false;
            }
            if (returnToTop(id)) return true;
            OneUiHaptics.play(bottomNav, OneUiHaptics.Effect.TICK);
            showTopLevelTab(id, true);
            return true;
        });

        // Sync chrome when popping sub-pages
        getSupportFragmentManager().addOnBackStackChangedListener(() -> {
            if (isFinishing() || isDestroyed()) return;
            FragmentManager fm = getSupportFragmentManager();
            if (fm.isDestroyed()) return;
            int count = fm.getBackStackEntryCount();
            // A tab's inclusive pop can report after its runOnCommit queued a new detail.
            if (openingPage && count == 0) return;
            boolean opened = openingPage;
            openingPage = false;
            closingPage = false;
            while (subPageHeaders.size() > count) {
                subPageHeaders.pop();
            }
            if (!committingTab && dispatchPendingNavigation()) return;
            refreshHeaderAndChrome();
            // The arriving page has just built its list. Only a returning page needs new rows.
            if (!opened && !committingTab) refreshCurrentFragment();
            else pushBottomClearanceToActiveFragment();
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                handleBackNavigation();
            }
        });

        if (savedInstanceState != null) {
            java.util.ArrayList<String> titles = savedInstanceState.getStringArrayList(STATE_SUB_TITLES);
            java.util.ArrayList<String> subs = savedInstanceState.getStringArrayList(STATE_SUB_SUBTITLES);
            if (titles != null) {
                for (int i = titles.size() - 1; i >= 0; i--) {
                    String t = titles.get(i);
                    String s = (subs != null && i < subs.size()) ? subs.get(i) : "";
                    subPageHeaders.push(new SubPageHeader(t, s));
                }
            }
        }
        currentTabId = savedInstanceState != null
                ? savedInstanceState.getInt(STATE_SELECTED_TAB, R.id.nav_home)
                : R.id.nav_home;
        if (!FlavorUiBridge.isTopTabId(currentTabId)) {
            currentTabId = R.id.nav_home;
        }
        if (savedInstanceState == null || getSupportFragmentManager().getBackStackEntryCount() == 0) {
            showTopLevelTab(currentTabId, false);
        }
        syncBottomNavSelection(currentTabId);

        refreshHeaderAndChrome();
        HolidayTitle.attach(collapsingToolbar, getString(R.string.dest_home), 6);
        restoredForSnow = savedInstanceState != null;
        final boolean isColdLaunch = (savedInstanceState == null);
        settingsRoot.post(() -> {
            if (isColdLaunch && NewYearFireworks.find(findViewById(android.R.id.content)) == null) {
                pulseGlow(AiEdgeGlowOverlay.PulseKind.OPEN);
            }
            CrashReporterUi.checkPendingCrashOnLaunch(this, prefs, bgExec);
        });
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (pane != null) {
            outState.putBoolean("drawerOpen",pane.isOpen());
            outState.putBoolean("drawerWide",persistentDrawer());
        }
        outState.putInt(STATE_SELECTED_TAB, currentTabId);
        java.util.ArrayList<String> titles = new java.util.ArrayList<>();
        java.util.ArrayList<String> subs = new java.util.ArrayList<>();
        for (SubPageHeader h : subPageHeaders) {
            titles.add(h.title);
            subs.add(h.subtitle != null ? h.subtitle : "");
        }
        outState.putStringArrayList(STATE_SUB_TITLES, titles);
        outState.putStringArrayList(STATE_SUB_SUBTITLES, subs);
    }

    // onStop removes the overlay. A return from Home or Recents skips onCreate.
    private boolean restoredForSnow;

    @Override
    protected void onStart() {
        super.onStart();
        if (isFinishing()) return;
        startLaunchSnow(restoredForSnow);
        if (BuildConfig.ENABLE_GITHUB_OTA) NewYearFireworks.onLaunch(this, restoredForSnow);
        restoredForSnow = false;
    }

    void startLaunchSnow(boolean restored) {
        DecemberSnow.onLaunch(this, restored,
                R.id.home_status_badge, R.id.btn_auto_setup, R.id.btn_apply_restart,
                R.id.home_blocker_primary, R.id.home_blocker_secondary, R.id.btn_home_review_apply,
                R.id.btn_home_review_apps, R.id.master_switch_bar, R.id.pending_restart_bar,
                R.id.bottom_navigation);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!wideNavigation) {
            SeslGlassHelper.applyFloatingPillGlass(bottomNav);
            if (!BuildConfig.IS_PLAY_FLAVOR) SeslGlassHelper.applyFloatingPillGlass(searchDock);
        }
        if (pendingRestartBar != null) SeslGlassHelper.applyPendingBarSurface(pendingRestartBar);
        startLaunchSnow(false);
        refreshAllState();
        FlavorUiBridge.resumeAlerts(this);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (scrollNavigation != null) scrollNavigation.touch(ev);
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) NewYearFireworks.stop(this);
        DecemberSnow.onTouch(this, ev);
        return super.dispatchTouchEvent(ev);
    }

    @Override
    public void onRequestPermissionsResult(int code, @NonNull String[] permissions, @NonNull int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        FlavorUiBridge.alertPermissionResult(this, code, results);
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        lastFoldAvailWidth = -1;
        applyResponsiveFoldLayout(true);
        refreshHeaderAndChrome();
    }

    @Override
    protected void onStop() {
        if (scrollNavigation != null) scrollNavigation.reset();
        NewYearFireworks.stop(this);
        DecemberSnow.stop(this);
        super.onStop();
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
        MenuItem sections = menu.findItem(R.id.action_sections);
        if (sections != null) sections.setVisible(SectionPicker.available(activePreferences()));
        MenuItem snow = menu.findItem(R.id.action_december_snow);
        if (snow != null) {
            boolean active = DecemberSnow.enabled(this);
            snow.setVisible(DecemberSnow.inSeason());
            snow.setChecked(active);
            snow.setTitle(active ? R.string.snow_off : R.string.snow_title);
            snow.setIcon(active ? R.drawable.ic_snow_off : R.drawable.ic_snow_on);
            android.content.res.Configuration window = getResources().getConfiguration();
            int width = lastFoldAvailWidth > 0
                    ? Math.round(lastFoldAvailWidth / getResources().getDisplayMetrics().density)
                    : window.screenWidthDp;
            // The last action is always next to More. Never move it in response to scroll offsets.
            boolean roomy = WindowPolicy.snowAction(width, window.fontScale, isInSubPage());
            snow.setShowAsAction(DecemberSnow.inSeason() && roomy
                    ? MenuItem.SHOW_AS_ACTION_ALWAYS : MenuItem.SHOW_AS_ACTION_NEVER);
        }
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
        if (id == R.id.action_theme) {
            AppAppearance.show(this, () -> {
                BaseSeslPrefsFragment page = activePreferences();
                if (page != null) {
                    androidx.preference.Preference row = page.findPreference("app_appearance");
                    if (row != null) row.setSummary(AppAppearance.label(this));
                }
            });
            return true;
        }
        if (id == R.id.action_sections) {
            SectionPicker.show(this, activePreferences());
            return true;
        }
        if (id == android.R.id.home) {
            handleBackNavigation();
            return true;
        }
        if (id == R.id.action_december_snow) {
            boolean enabled = !DecemberSnow.enabled(this);
            DecemberSnow.setEnabled(this, enabled);
            if (enabled) startLaunchSnow(false);
            item.setChecked(enabled);
            invalidateOptionsMenu();
            showToast(enabled ? getString(R.string.snow_summary) : "December snow is off.");
            return true;
        }
        if (FlavorUiBridge.handleToolbarOptionsItem(this, id)) {
            OneUiHaptics.play(toolbar, OneUiHaptics.Effect.TAP);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void handleBackNavigation() {
        if (pane != null && pane.isOpen() && !persistentDrawer()) {
            pane.close();
            return;
        }
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isDestroyed() || fm.isStateSaved() || isFinishing() || isDestroyed()) return;
        if (requestedPage != null) {
            requestedPage = null;
            return;
        }
        if (openingPage || committingTab) {
            requestedBack = true;
            return;
        }
        if (closingPage) return;
        if (fm.getBackStackEntryCount() > 0) {
            closingPage = true;
            fm.popBackStack();
            return;
        }
        Fragment current=fm.findFragmentByTag(tagForTab(currentTabId));
        if (current instanceof BaseSeslPrefsFragment && ((BaseSeslPrefsFragment)current).closeSearch()) return;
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

    // Snapshot visible fragments only after the preceding transaction has applied its show/hide.
    private boolean dispatchPendingNavigation() {
        int latest = requestedTab;
        requestedTab = View.NO_ID;
        if (latest != View.NO_ID && (latest != currentTabId || isInSubPage())) {
            showTopLevelTab(latest, animateRequestedTab);
            return true;
        }
        if (requestedBack) {
            requestedBack = false;
            handleBackNavigation();
            return true;
        }
        if (requestedPage == null) return false;
        Runnable page = requestedPage;
        requestedPage = null;
        page.run();
        return true;
    }

    /**
     * ScreenRig 2.0.0 add/show/hide top-level tab switching pattern.
     * Avoids tearing down child FragmentManagers on tab change or activity pause.
     */
    private void showTopLevelTab(int navId, boolean animate) {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isDestroyed() || fm.isStateSaved() || isFinishing() || isDestroyed()) return;
        // A second tap can precede the asynchronous add. Only the final destination should win.
        if (committingTab || openingPage || closingPage) {
            requestedTab = navId;
            animateRequestedTab = animate;
            requestedPage = null;
            requestedBack = false;
            return;
        }
        String tag = tagForTab(navId);
        currentTabId = navId;
        boolean leavingPage = fm.getBackStackEntryCount() > 0;
        if (leavingPage) {
            subPageHeaders.clear();
            fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }

        Set<String> topTags = FlavorUiBridge.topTabTags();
        Fragment target = fm.findFragmentByTag(tag);
        boolean returning = target != null;
        FragmentTransaction tx = fm.beginTransaction().setReorderingAllowed(true);
        // A zero animation ID lets SESL treat a tab switch like a detail push.
        // Its departing page can retain a one-third-width shift when shown again.
        // Give every tab transaction an explicit stationary exit, including search
        // and the first visit to a new tab. Only the arriving peer can fade.
        int immediate = R.animator.sesl_fragment_close_enter_pop_over;
        boolean fade = animate && !leavingPage && activeTabTag != null
                && !tag.equals(activeTabTag) && ScrollNavigation.canAnimate(this);
        tx.setCustomAnimations(fade ? R.animator.peer_tab_enter : immediate,
                immediate, immediate, immediate);
        for (Fragment existing : fm.getFragments()) {
            if (existing == null || existing.getId() != R.id.fragment_container
                    || !topTags.contains(existing.getTag())) continue;
            if (fm.findFragmentByTag(existing.getTag()) != existing) tx.remove(existing);
            else if (existing != target && (leavingPage || !existing.isHidden())) tx.hide(existing);
        }
        if (target == null) {
            target = createTabFragment(navId);
            tx.add(R.id.fragment_container, target, tag);
        } else {
            tx.show(target);
        }
        final Fragment destination = target;
        committingTab = true;
        tx.runOnCommit(() -> {
            committingTab = false;
            activeTabTag = tag;
            if (fm.isDestroyed() || isFinishing() || isDestroyed()) return;
            // SESL can defer GONE until the next layout. Match ScreenRig's tab host
            // so the outgoing text cannot show through the new page for one frame.
            for (Fragment page : fm.getFragments()) {
                if (page.getId() == R.id.fragment_container && page.isHidden()
                        && topTags.contains(page.getTag()) && page.getView() != null) {
                    page.getView().setVisibility(View.GONE);
                }
            }
            // A detail transition may have finished while the tab was hidden.
            // A peer fade changes only alpha, so restore the tab's horizontal origin.
            View root = destination.getView();
            if (root != null && !destination.isHidden()) root.setTranslationX(0f);
            if (dispatchPendingNavigation()) return;
            // Avoid a second synchronous preference rebuild in the opening animation.
            if (returning && !destination.isHidden()) refreshFragmentInstance(destination);
            else pushBottomClearanceToActiveFragment();
        });
        tx.commit();
        if (appBarLayout != null) {
            // SESL retains the incoming tab's list offset. Expanding over a scrolled page
            // would show the large heading and a second, empty compact title surface.
            View list = returning ? pageScroller(destination) : null;
            boolean atTop = list == null || !list.canScrollVertically(-1);
            appBarLayout.seslSetExpanded(atTop && !isWideOrCompactHeaderMode());
        }
        refreshHeaderAndChrome();
    }

    private void syncMasterSwitchBar() {
        if (masterSwitchBar == null || prefs == null) return;
        SubPageSwitchController subCtrl = findActiveSubPageSwitchController();
        if (subCtrl != null) {
            masterSwitchBar.setSwitchBarText(subCtrl.getSwitchOnTextRes(), subCtrl.getSwitchOffTextRes());
            suppressSwitchBarCallback = true;
            masterSwitchBar.setCheckedInternal(subCtrl.isSubPageSwitchChecked());
            suppressSwitchBarCallback = false;
            return;
        }
        masterSwitchBar.setSwitchBarText(
                FlavorUiBridge.getMasterSwitchOnTextRes(currentTabId),
                FlavorUiBridge.getMasterSwitchOffTextRes(currentTabId));
        boolean enabled = FlavorUiBridge.getMasterSwitchChecked(this, prefs, currentTabId);
        suppressSwitchBarCallback = true;
        masterSwitchBar.setCheckedInternal(enabled);
        suppressSwitchBarCallback = false;
    }

    @Nullable
    private SubPageSwitchController findActiveSubPageSwitchController() {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isDestroyed() || fm.getBackStackEntryCount() == 0) return null;
        List<Fragment> fragments = fm.getFragments();
        for (int i = fragments.size() - 1; i >= 0; i--) {
            Fragment f = fragments.get(i);
            if (f != null && f.isAdded() && !f.isHidden() && f instanceof SubPageSwitchController) {
                return (SubPageSwitchController) f;
            }
        }
        return null;
    }

    private static View pageScroller(Fragment page) {
        View root = page.getView();
        if (root == null) return null;
        if (page instanceof BaseSeslPrefsFragment) return ((BaseSeslPrefsFragment) page).getListView();
        if (page instanceof LiveLogsFragment) return ((LiveLogsFragment) page).scrollTarget();
        // Home, companion apps and the module scope checklist each own their root scroller.
        return root instanceof androidx.core.widget.NestedScrollView ? root : null;
    }

    @Nullable private BaseSeslPrefsFragment activePreferences() {
        List<Fragment> pages = getSupportFragmentManager().getFragments();
        for (int i = pages.size() - 1; i >= 0; i--) {
            Fragment page = pages.get(i);
            if (page.getId() == R.id.fragment_container && page.isAdded() && !page.isHidden()
                    && page.getView() != null && page instanceof BaseSeslPrefsFragment) {
                return (BaseSeslPrefsFragment) page;
            }
        }
        return null;
    }

    void followPage(Fragment page) {
        if (scrollHeader == null || page == null || page.isHidden() || page.getView() == null) return;
        scrollHeader.bind(pageScroller(page));
        if (toolbar != null) toolbar.post(() -> {
            if (isFinishing() || isDestroyed()) return;
            MenuItem item = toolbar.getMenu().findItem(R.id.action_sections);
            if (item != null) item.setVisible(SectionPicker.available(activePreferences()));
        });
    }

    private void pushBottomClearanceToActiveFragment() {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.isDestroyed()) return;
        List<Fragment> fragments = fm.getFragments();
        for (int i = fragments.size() - 1; i >= 0; i--) {
            Fragment f = fragments.get(i);
            if (f != null && f.getId() == R.id.fragment_container
                    && f.isAdded() && !f.isHidden()) {
                followPage(f);
                if (f instanceof HomeFragment) {
                    ((HomeFragment) f).setDynamicBottomInsetPx(bottomChromeClearancePx);
                } else if (f instanceof BaseSeslPrefsFragment) {
                    ((BaseSeslPrefsFragment) f).setDynamicBottomInsetPx(bottomChromeClearancePx);
                }
                return;
            }
        }
    }

    private boolean homeReviewOffscreen, wideNavigation;
    private android.widget.LinearLayout sideMenu;

    void updateHomeReminder(View review) {
        boolean outside = review != null && review.isShown() && !review.getGlobalVisibleRect(new android.graphics.Rect());
        if (outside != homeReviewOffscreen) {
            homeReviewOffscreen = outside;
            syncFloatingBottomChrome();
        }
    }

    private ResponsivePaneLayout pane;

    // A second tap returns to the start of the list without resetting search or switches.
    private boolean returnToTop(int tab) {
        FragmentManager fm = getSupportFragmentManager();
        if (committingTab || openingPage || closingPage || tab != currentTabId
                || fm.getBackStackEntryCount() != 0) return false;
        Fragment current = fm.findFragmentByTag(tagForTab(tab));
        if (current instanceof BaseSeslPrefsFragment && current.getView() != null) {
            androidx.recyclerview.widget.RecyclerView list = ((BaseSeslPrefsFragment) current).getListView();
            if (list != null) {
                list.stopScroll();
                list.scrollToPosition(0);
            }
        } else if (current instanceof HomeFragment && current.getView() != null) {
            View scroll = current.getView().findViewById(R.id.home_scroll);
            if (scroll != null) scroll.scrollTo(0, 0);
        }
        appBarLayout.seslSetExpanded(!imeVisible && !isWideOrCompactHeaderMode());
        return true;
    }

    private boolean persistentDrawer() {
        Configuration cfg = getResources().getConfiguration();
        return WindowPolicy.persistentDrawer(cfg.screenWidthDp, cfg.screenHeightDp, cfg.fontScale);
    }

    private Drawable destinationPill(float d) {
        android.graphics.drawable.GradientDrawable pill = new android.graphics.drawable.GradientDrawable();
        pill.setCornerRadius(28*d);
        pill.setColor(SeslDesignHelper.tintedAccentContainer(this));
        android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
        states.addState(new int[]{android.R.attr.state_selected},pill);
        states.addState(new int[]{},new android.graphics.drawable.ColorDrawable(0));
        android.graphics.drawable.GradientDrawable mask = new android.graphics.drawable.GradientDrawable();
        mask.setCornerRadius(28*d);
        mask.setColor(android.graphics.Color.WHITE);
        return new android.graphics.drawable.RippleDrawable(
                ColorStateList.valueOf(0x30808080), states, mask);
    }

    interface PaneTopics {
        androidx.preference.PreferenceCategory paneTopics();
    }

    // Reuse the actual feature rows (including installed app artwork and availability).
    // Only the open drawer shows the index. The closed rail keeps its three destinations.
    private void syncPaneTopics() {
        if (sideMenu == null || !wideNavigation || isDestroyed()) return;
        android.widget.LinearLayout index = findViewById(R.id.drawer_topics);
        boolean open = findViewById(R.id.drawer_label).getVisibility() == View.VISIBLE;
        FragmentManager fm = getSupportFragmentManager();
        Fragment page = fm.findFragmentByTag(tagForTab(currentTabId));
        androidx.preference.PreferenceCategory topics = page instanceof PaneTopics && page.isAdded()
                && fm.getBackStackEntryCount() > 0 ? ((PaneTopics)page).paneTopics() : null;
        if (topics == null || !open) {
            index.setVisibility(View.GONE);
            if (topics == null && index.getTag() != null) {
                index.removeAllViews();
                index.setTag(null);
            }
            return;
        }
        if (index.getTag() != topics) {
            index.removeAllViews();
            index.setTag(topics);
            TextView title = new androidx.appcompat.widget.AppCompatTextView(this);
            title.setText(topics.getTitle());
            title.setAccessibilityHeading(true);
            title.setTextSize(14f);
            int pad = SeslDesignHelper.dp(this, 12);
            title.setPaddingRelative(pad, pad, pad, pad / 2);
            index.addView(title, -1, -2);
            for (int i = 0; i < topics.getPreferenceCount(); i++) {
                androidx.preference.Preference pref = topics.getPreference(i);
                if (!pref.isVisible() || !pref.isSelectable()) continue;
                TextView row = new androidx.appcompat.widget.AppCompatTextView(this);
                row.setText(pref.getTitle());
                row.setTextSize(15f);
                row.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
                row.setTextColor(ContextCompat.getColor(this, R.color.oneui_text_primary));
                row.setMinHeight(SeslDesignHelper.dp(this, 52));
                row.setPaddingRelative(pad, pad * 2 / 3, pad, pad * 2 / 3);
                row.setCompoundDrawablePadding(pad);
                Drawable art = pref.getIcon();
                if (art != null && art.getConstantState() != null) {
                    Drawable icon = art.getConstantState().newDrawable(getResources()).mutate();
                    int size = SeslDesignHelper.dp(this, 26);
                    icon.setBounds(0, 0, size, size);
                    row.setCompoundDrawablesRelative(icon, null, null, null);
                }
                row.setBackground(destinationPill(getResources().getDisplayMetrics().density));
                row.setEnabled(pref.isEnabled());
                row.setFocusable(true);
                row.setOnClickListener(v -> {
                    if (row.isSelected() || openingPage || closingPage || committingTab
                            || fm.isStateSaved() || fm.isDestroyed() || !page.isAdded()) return;
                    // Return to the existing overview before invoking the original row.
                    // Switching siblings must not stack their detail screens.
                    closingPage = true;
                    requestedPage = () -> {
                        if (page.isAdded() && !page.isHidden() && pref.isEnabled()) pref.performClick();
                    };
                    fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
                });
                index.addView(row, -1, -2);
            }
        }
        index.setVisibility(View.VISIBLE);
        String current = subPageHeaders.isEmpty() ? null : subPageHeaders.peek().title;
        for (int i = 1; i < index.getChildCount(); i++) {
            TextView row = (TextView)index.getChildAt(i);
            row.setSelected(android.text.TextUtils.equals(row.getText(), current));
        }
    }

    private void bindDrawer(Bundle state) {
        pane = findViewById(R.id.settings_pane);
        ResponsiveDrawerLayout drawer = findViewById(R.id.responsive_pane_drawer);
        sideMenu = findViewById(R.id.drawer_destinations);
        float d = getResources().getDisplayMetrics().density;
        Configuration cfg = getResources().getConfiguration();
        int width = Math.round(d * WindowPolicy.drawerWidthDp(cfg.screenWidthDp, cfg.fontScale));
        View frame = findViewById(R.id.settings_pane_host);
        ViewCompat.setOnApplyWindowInsetsListener(frame, (v, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(safe.left, 0, safe.right, 0);
            return insets;
        });
        drawer.setMaxWidth(width);
        pane.setOutsideTouchEnabled(false);
        for (PaneState mode : PaneState.values()) {
            ResponsiveConfig defaults = pane.getPaneConfig(mode);
            pane.setPaneConfig(mode, defaults.copy(mode == PaneState.OPENED ? width : Math.round(72*d),
                    defaults.getElevation(), defaults.getBlur(), 1f));
        }
        View content = findViewById(R.id.responsive_pane_content);
        // SESL clamps the closed width to an icon rail. Follow its actual measured
        // edge instead of guessing the width from the animation fraction.
        TextView heading = findViewById(R.id.drawer_label);
        drawer.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            int measured = r-l;
            int gap = Math.round(13*d);
            int margin = measured + gap;
            android.view.ViewGroup.MarginLayoutParams lp =
                    (android.view.ViewGroup.MarginLayoutParams)content.getLayoutParams();
            if (lp.getMarginStart()!=margin) {
                lp.setMarginStart(margin);
                content.setLayoutParams(lp);
            }
            boolean labels = measured >= width - Math.round(16*d);
            heading.setVisibility(labels ? View.VISIBLE : View.INVISIBLE);
            syncPaneTopics();
            // ResponsiveDrawerLayout measures its children at the expanded width
            // while clipping the outer frame. Keep the collapsed highlight circular.
            android.view.ViewGroup.LayoutParams menuParams = sideMenu.getLayoutParams();
            int menuWidth = labels ? -1 : Math.round(52*d);
            if (menuParams.width != menuWidth) {
                menuParams.width = menuWidth;
                sideMenu.setLayoutParams(menuParams);
            }
            for (int i=0; i<sideMenu.getChildCount(); i++) {
                TextView row=(TextView)sideMenu.getChildAt(i);
                CharSequence text = labels ? row.getContentDescription() : "";
                if (!android.text.TextUtils.equals(row.getText(),text)) row.setText(text);
            }
        });
        pane.addResponsivePaneListener(new ResponsivePaneLayout.ResponsivePaneListener() {
            @Override public void onDrawerOpened(View v) {
                content.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            }
            @Override public void onDrawerClosed(View v) { }
            @Override public void onDrawerSlide(View v,float fraction) { }
        });
        View scroll = findViewById(R.id.fold_drawer_scroll);
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(scroll,(v,insets)->{
            androidx.core.graphics.Insets safe=insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars()
                    | androidx.core.view.WindowInsetsCompat.Type.displayCutout());
            v.setPadding(0,safe.top,0,safe.bottom);
            return insets;
        });
        Menu menu = bottomNav.getMenu();
        for (int i=0;i<menu.size();i++) {
            MenuItem item = menu.getItem(i);
            if (!item.isVisible()) continue;
            TextView row = new androidx.appcompat.widget.AppCompatTextView(this);
            row.setContentDescription(item.getTitle());
            row.setTooltipText(item.getTitle());
            row.setText(item.getTitle());
            row.setTextSize(16);
            row.setTextColor(ContextCompat.getColor(this,R.color.oneui_text_primary));
            row.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
            row.setMinHeight(Math.round(54*d));
            int pad = Math.round(14*d);
            row.setPaddingRelative(pad,Math.round(8*d),pad,Math.round(8*d));
            row.setCompoundDrawablePadding(pad);
            if (item.getIcon()!=null && item.getIcon().getConstantState()!=null) {
                Drawable icon = item.getIcon().getConstantState().newDrawable(getResources()).mutate();
                icon.setTint(ContextCompat.getColor(this,R.color.oneui_text_primary));
                icon.setBounds(0,0,Math.round(24*d),Math.round(24*d));
                row.setCompoundDrawablesRelative(icon,null,null,null);
            }
            row.setBackground(destinationPill(d));
            row.setFocusable(true);
            row.setTag(item.getItemId());
            row.setOnClickListener(v -> {
                if (!persistentDrawer()) pane.close();
                OneUiHaptics.play(v, OneUiHaptics.Effect.TICK);
                if (!returnToTop(item.getItemId())) {
                    showTopLevelTab(item.getItemId(), true);
                    syncBottomNavSelection(item.getItemId());
                }
            });
            sideMenu.addView(row,-1,-2);
        }
        boolean expanded = persistentDrawer();
        boolean open = state != null && state.containsKey("drawerOpen") &&
                state.getBoolean("drawerWide")==expanded ? state.getBoolean("drawerOpen") : expanded;
        if (open && expanded) {
            android.view.ViewGroup.MarginLayoutParams lp =
                    (android.view.ViewGroup.MarginLayoutParams)content.getLayoutParams();
            lp.setMarginStart(width + Math.round(13*d));
            content.setLayoutParams(lp);
        }
        pane.post(() -> {
            if (open) pane.open(false); else pane.close(false);
            appBarLayout.seslSetExpanded(false);
        });
    }

    private void syncFloatingBottomChrome() {
        if (bottomChromeContainer == null) return;
        FragmentManager fm = getSupportFragmentManager();
        boolean inSubPage = !fm.isDestroyed() && fm.getBackStackEntryCount() > 0;
        boolean onHomeTop = !inSubPage && currentTabId == R.id.nav_home;
        RestartHelper.RestartPlan plan = getPendingRestartPlan();
        boolean hasPending = !BuildConfig.IS_PLAY_FLAVOR && plan != null && plan.hasActions();
        // Avoid duplicating Home's prominent Restart Required card while on Home top-level.
        boolean showPendingBar = hasPending && !imeVisible && (!onHomeTop || homeReviewOffscreen);
        boolean showBottomNav = !inSubPage && !imeVisible && !wideNavigation;
        if (scrollNavigation != null && (!showBottomNav || showPendingBar)) scrollNavigation.reset();
        if (sideMenu != null) {
            sideMenu.setVisibility(wideNavigation ? View.VISIBLE : View.GONE);
            syncPaneTopics();
            for(int i=0;i<sideMenu.getChildCount();i++) {
                View row=sideMenu.getChildAt(i);
                boolean selected = Integer.valueOf(currentTabId).equals(row.getTag());
                row.setSelected(selected);

            }
        }

        if (pendingRestartBar != null) {
            if (showPendingBar) {
                boolean wasHidden = pendingRestartBar.getVisibility() != View.VISIBLE;
                pendingRestartBar.setVisibility(View.VISIBLE);
                if (wasHidden) {
                    SeslGlassHelper.applyPendingBarSurface(pendingRestartBar);
                    applyResponsivePendingBarWidth();
                }
                if (pendingBarText != null) {
                    pendingBarText.setText(HomeUiState.formatPendingBarLabel(
                            plan.packagesToForceStop.size(), plan.needsSystemUiRestart));
                }
            } else {
                pendingRestartBar.setVisibility(View.GONE);
            }
        }
        if (bottomNav != null) {
            bottomNav.setVisibility(showBottomNav ? View.VISIBLE : View.GONE);
            syncSearchDock(showBottomNav, lastFoldAvailWidth);
        }
        bottomChromeContainer.setVisibility((showPendingBar || showBottomNav) ? View.VISIBLE : View.GONE);
        if (measuringChrome) return;
        measuringChrome = true;
        bottomChromeContainer.post(() -> {
            measuringChrome = false;
            if (isFinishing() || isDestroyed()) return;
            int h = bottomChromeContainer.getVisibility() == View.VISIBLE ? bottomChromeContainer.getHeight() : 0;
            h = WindowPolicy.clearance(safeBottomPx, h, imeVisible);
            if (h != bottomChromeClearancePx) {
                bottomChromeClearancePx = h;
                pushBottomClearanceToActiveFragment();
            }
        });
    }

    // Keep the search action reachable in the toolbar when the dock is absent.
    private void syncSearchDock(boolean tabs, int measured) {
        if (searchDock == null || BuildConfig.IS_PLAY_FLAVOR) return;
        float d = getResources().getDisplayMetrics().density;
        int widthDp = measured > 0 ? Math.round(measured / d) : getResources().getConfiguration().screenWidthDp;
        boolean show = tabs && widthDp >= 288;
        if (hasDockSearch() != show) {
            searchDock.setVisibility(show ? View.VISIBLE : View.GONE);
            invalidateOptionsMenu();
        }
    }

    private boolean isWideOrCompactHeaderMode() {
        Configuration cfg = getResources().getConfiguration();
        return WindowPolicy.compactHeader(cfg.screenWidthDp, cfg.screenHeightDp, cfg.fontScale);
    }

    private void applyResponsiveFoldLayout(boolean collapseIfCompact) {

        if (settingsContentHost == null || contentColumn == null) return;
        int availWidth = settingsContentHost.getWidth() - settingsContentHost.getPaddingLeft() - settingsContentHost.getPaddingRight();
        Configuration cfg = getResources().getConfiguration();
        int screenWdp = cfg.screenWidthDp;
        int orient = cfg.orientation;
        boolean compact = isWideOrCompactHeaderMode();

        if (appBarLayout != null && (screenWdp != lastFoldScreenWidthDp || cfg.screenHeightDp != lastFoldScreenHeightDp || orient != lastFoldOrientation)) {
            lastFoldScreenWidthDp = screenWdp;
            lastFoldScreenHeightDp = cfg.screenHeightDp;
            lastFoldOrientation = orient;
            appBarLayout.seslSetCustomHeightProportion(false, compact ? 0.16f : 0.26f);
            if (collapseIfCompact && compact) {
                appBarLayout.seslSetExpanded(false);
            }
        }

        if (availWidth <= 0) return;
        if (availWidth != lastFoldAvailWidth) {
            lastFoldAvailWidth = availWidth;
            fitToolbarActions();
            if (!wideNavigation) {
                float widthDp = (availWidth - 2 * getResources().getDimensionPixelSize(R.dimen.oneui_floating_margin_h))
                        / getResources().getDisplayMetrics().density;
                syncSearchDock(bottomNav.getVisibility() == View.VISIBLE, availWidth);
                if (!BuildConfig.IS_PLAY_FLAVOR && availWidth / getResources().getDisplayMetrics().density >= 288f) {
                    widthDp -= 64f;
                }
                bottomNav.setLabelVisibilityMode(WindowPolicy.showLabels(widthDp,
                        bottomNav.getMenu().size(), cfg.fontScale)
                        ? BottomNavigationView.LABEL_VISIBILITY_LABELED
                        : BottomNavigationView.LABEL_VISIBILITY_UNLABELED);
            }
            int maxContentPx = getResources().getDimensionPixelSize(R.dimen.oneui_content_max_width);
            int sidePad = (maxContentPx > 0 && availWidth > maxContentPx)
                    ? (availWidth - maxContentPx) / 2
                    : 0;
            contentColumn.setPadding(sidePad, 0, sidePad, 0);
        }
        applyResponsivePendingBarWidth();
    }

    private void applyResponsivePendingBarWidth() {
        if (pendingRestartBar == null || bottomChromeContainer == null) return;
        int avail = bottomChromeContainer.getWidth();
        if (avail <= 0 && settingsContentHost != null) {
            avail = settingsContentHost.getWidth();
        }
        if (avail <= 0) return;
        int horizMargin = getResources().getDimensionPixelSize(R.dimen.oneui_floating_margin_h) * 2;
        int usable = Math.max(0, avail - Math.max(horizMargin,
                bottomChromeContainer.getPaddingLeft() + bottomChromeContainer.getPaddingRight()));
        int maxPendingPx = getResources().getDimensionPixelSize(R.dimen.oneui_pending_bar_max_width);
        int targetW = maxPendingPx > 0 ? Math.min(usable, maxPendingPx) : usable;
        ViewGroup.LayoutParams lp = pendingRestartBar.getLayoutParams();
        if (lp != null && lp.width != targetW) {
            lp.width = targetW;
            pendingRestartBar.setLayoutParams(lp);
        }
    }

    int getCurrentTabId() {
        return currentTabId;
    }

    boolean isInSubPage() {
        FragmentManager fm = getSupportFragmentManager();
        return !fm.isDestroyed() && fm.getBackStackEntryCount() > 0;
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
            if (f != null && f.getId() == R.id.fragment_container
                    && f.isAdded() && !f.isHidden()) {
                refreshFragmentInstance(f);
                return;
            }
        }
    }

    private void refreshFragmentInstance(@Nullable Fragment f) {
        if (f == null || !f.isAdded() || f.isDetached()) return;
        followPage(f);
        if (f instanceof HomeFragment) {
            ((HomeFragment) f).setDynamicBottomInsetPx(bottomChromeClearancePx);
            ((HomeFragment) f).refreshUi();
        } else if (f instanceof BaseSeslPrefsFragment) {
            ((BaseSeslPrefsFragment) f).setDynamicBottomInsetPx(bottomChromeClearancePx);
            ((BaseSeslPrefsFragment) f).reloadScreen();
        } else if (f instanceof CompanionMatrixFragment) {
            ((CompanionMatrixFragment) f).refreshUi();
        } else {
            FlavorUiBridge.refreshExtraFragment(f);
        }
    }

    private String buildLiveStatusSubtitle() {
        return FlavorUiBridge.buildTabSubtitle(
                this, currentTabId, prefs, device, worldReadable, isModuleActive());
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
        if (pendingState == null && !BuildConfig.IS_PLAY_FLAVOR) {
            pendingState = PendingRestartStore.loadOrInit(this, readSnapshot());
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
                prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED),
                prefs.getBoolean(Config.K_GALLERY_ZOOM_ENHANCER, Config.D_GALLERY_ZOOM_ENHANCER));
    }

    @Override
    public RestartHelper.RestartPlan getPendingRestartPlan() {
        if (BuildConfig.IS_PLAY_FLAVOR) return new RestartHelper.RestartPlan(java.util.Collections.emptyList(), false);
        ensureCoreState();
        return enabledTargets(PendingRestartStore.computePending(pendingState, readSnapshot()));
    }

    private RestartHelper.RestartPlan enabledTargets(RestartHelper.RestartPlan plan) {
        java.util.List<String> targets = new java.util.ArrayList<>();
        for (String pkg : plan.packagesToForceStop) {
            if (pkgVersion(pkg) != null) targets.add(pkg);
        }
        return new RestartHelper.RestartPlan(targets, plan.needsSystemUiRestart);
    }

    @Override
    public int getBottomChromeClearancePx() {
        return bottomChromeClearancePx;
    }

    @Override
    public void openPendingRestartSheet() {
        if (BuildConfig.IS_PLAY_FLAVOR) return;
        RestartHelper.RestartPlan plan = getPendingRestartPlan();
        if (!plan.hasActions()) {
            showToast("All settings are already applied.");
            return;
        }
        showRestartReviewSheet(plan, true);
    }

    @Override
    public void applyPendingRestartsDirect() {
        if (BuildConfig.IS_PLAY_FLAVOR) return;
        RestartHelper.RestartPlan plan = getPendingRestartPlan();
        if (!plan.hasActions()) {
            showToast("All settings are already applied.");
            return;
        }
        if (plan.needsSystemUiRestart || RestartAccess.offerChoice(this)) {
            showRestartReviewSheet(plan, true);
        } else {
            executeRestartPlan(plan, true, false);
        }
    }

    @Override
    public void markPendingRestartsAppliedManually() {
        if (BuildConfig.IS_PLAY_FLAVOR) return;
        RestartHelper.PrefsSnapshot cur = readSnapshot();
        pendingState = new PendingRestartStore.State(cur, java.util.Collections.emptyList(), false);
        PendingRestartStore.save(this, pendingState);
        syncFloatingBottomChrome();
        refreshHeaderAndChrome();
        refreshCurrentFragment();
        invalidateOptionsMenu();
        showToast("Marked pending restarts as applied.");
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
        return CompatChecker.pkgVersion(this, pkg);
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
        return BuildConfig.VERSION_NAME;
    }

    private long installedVersionCode() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (pi != null) return pi.getLongVersionCode();
        } catch (Throwable ignored) {}
        return BuildConfig.VERSION_CODE;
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
        syncFloatingBottomChrome();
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
        } else if ("smart_view".equals(presetId)) {
            ed.putBoolean(Config.K_SMART_VIEW, checked);
        } else if ("edge_panel".equals(presetId)) {
            ed.putBoolean(Config.K_EDGE_PANEL, checked);
            ed.putBoolean(Config.K_FF_EDGE_PANEL_BOOST, checked);
        }
        ed.commit();
        onPrefChanged();
    }

    @Override
    public void pulseGlow(AiEdgeGlowOverlay.PulseKind kind) {
        boolean glowOn = prefs != null && prefs.getBoolean(Config.K_EDGE_GLOW, Config.D_EDGE_GLOW);
        if (aiGlow != null) {
            aiGlow.pulseIfEnabled(kind, glowOn && WindowPolicy.allowFeedbackGlow(
                    kind == AiEdgeGlowOverlay.PulseKind.APPLY, kind == AiEdgeGlowOverlay.PulseKind.SETUP));
        }
        if (kind == AiEdgeGlowOverlay.PulseKind.APPLY && toolbar != null) {
            OneUiHaptics.play(toolbar, OneUiHaptics.Effect.AI_PULSE);
        }
    }

    @Override
    public void previewEdgeGlow() {
        // Resolve the current system policy at tap time, including Quick Panel changes.
        if (OneUiSparkleView.isReduceMotion(this)) {
            android.os.PowerManager power = getSystemService(android.os.PowerManager.class);
            showToast(getString(power != null && power.isPowerSaveMode()
                    ? R.string.ui_glow_power : R.string.ui_glow_motion));
            return;
        }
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
            toolbar.setNavigationContentDescription(androidx.appcompat.R.string.abc_action_bar_up_description);
            applyDestinationTitle(hdr.title, hdr.subtitle != null ? hdr.subtitle : "");
            SubPageSwitchController subCtrl = findActiveSubPageSwitchController();
            masterSwitchBar.setVisibility(subCtrl != null ? View.VISIBLE : View.GONE);
            if (subCtrl != null) {
                syncMasterSwitchBar();
            }
        } else {
            if (pane == null) toolbar.setNavigationIcon(null);
            else {
                toolbar.setNavigationIcon(SeslDesignHelper.tintedIcon(this, R.drawable.ic_oui_drawer, R.color.oneui_text_primary));
                toolbar.setNavigationContentDescription(R.string.toggle_drawer);
            }
            String tabTitle = FlavorUiBridge.buildTabTitle(this, currentTabId);
            applyDestinationTitle(tabTitle, buildLiveStatusSubtitle());
            boolean showSwitch = FlavorUiBridge.shouldShowMasterSwitchBar(currentTabId, false);
            masterSwitchBar.setVisibility(showSwitch ? View.VISIBLE : View.GONE);
            if (showSwitch) {
                syncMasterSwitchBar();
            }
        }
        syncFloatingBottomChrome();
    }

    private void applyExpandedTitleSizing(String safeTitle) {
        if (collapsingToolbar == null) return;
        final boolean isHero = !isInSubPage() && getString(R.string.dest_home).equals(safeTitle);
        Configuration cfg = getResources().getConfiguration();
        boolean landscape = cfg.orientation == Configuration.ORIENTATION_LANDSCAPE;
        final float sp = HolidayTitle.expandedTitleSp(isHero, cfg.screenWidthDp, landscape);
        int request = ++titleRequest;
        collapsingToolbar.post(() -> {
            if (request != titleRequest || isFinishing() || isDestroyed() || collapsingToolbar == null) return;
            TextView extended = findExtendedTitleView(collapsingToolbar, safeTitle);
            if (extended != null) {
                extended.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, sp);
                extended.setTypeface(Typeface.create(
                        isHero ? "sans-serif" : "sans-serif-medium",
                        isHero ? Typeface.BOLD : Typeface.NORMAL));
                extended.setLetterSpacing(isHero ? -0.02f : -0.01f);
            }
        });
    }

    private static TextView findExtendedTitleView(ViewGroup parent, String titleText) {
        if (parent == null) return null;
        TextView fallback = null;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View v = parent.getChildAt(i);
            if (v instanceof Toolbar) continue;
            if (v instanceof TextView) {
                TextView tv = (TextView) v;
                if (titleText != null && titleText.contentEquals(tv.getText())) return tv;
                if (fallback == null) fallback = tv;
            } else if (v instanceof ViewGroup) {
                TextView found = findExtendedTitleView((ViewGroup) v, titleText);
                if (found != null) return found;
            }
        }
        return fallback;
    }

    private void applyDestinationTitle(String title, String subtitle) {
        String safeTitle = (title != null && !title.trim().isEmpty())
                ? UiLabels.text(this, title.trim()) : getString(R.string.dest_home);
        String safeSub = subtitle != null ? UiLabels.text(this, subtitle) : "";
        collapsingToolbar.setTitle(safeTitle);
        collapsingToolbar.seslSetSubtitle(safeSub);
        toolbar.setTitle(safeTitle);
        applyExpandedTitleSizing(safeTitle);
        fitToolbarActions();
        ActionBar ab = getSupportActionBar();
        if (ab != null) {
            ab.setTitle(safeTitle);
        }
    }

    void collapseForSearch() { appBarLayout.seslSetExpanded(false); }

    static FragmentTransaction pageTransaction(FragmentManager fm, Context context) {
        FragmentTransaction tx = fm.beginTransaction();
        if (ScrollNavigation.canAnimate(context)) {
            boolean rtl = context.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            tx.setCustomAnimations(
                    rtl ? R.animator.sesl_fragment_open_enter_rtl : R.animator.sesl_fragment_open_enter,
                    rtl ? R.animator.sesl_fragment_open_exit_rtl : R.animator.sesl_fragment_open_exit,
                    rtl ? R.animator.sesl_fragment_close_enter_rtl : R.animator.sesl_fragment_close_enter,
                    rtl ? R.animator.sesl_fragment_close_exit_rtl : R.animator.sesl_fragment_close_exit);
        } else {
            // Zero IDs select SESL's sliding fallback, even for a stationary transaction.
            int immediate = R.animator.sesl_fragment_close_enter_pop_over;
            tx.setCustomAnimations(immediate, immediate, immediate, immediate);
        }
        return tx;
    }

    @Override
    public void navigateToSubPage(Fragment fragment, String title, String subtitle) {
        FragmentManager fm = getSupportFragmentManager();
        if (openingPage || fm.isStateSaved() || fm.isDestroyed() || isFinishing() || isDestroyed()) return;
        if (committingTab || closingPage) {
            if (requestedPage == null && !requestedBack) {
                requestedPage = () -> navigateToSubPage(fragment, title, subtitle);
            }
            return;
        }
        openingPage = true;
        subPageHeaders.push(new SubPageHeader(title, subtitle));

        FragmentTransaction tx = pageTransaction(fm, this).setReorderingAllowed(true);
        for (Fragment existing : fm.getFragments()) {
            if (existing != null && existing.getId() == R.id.fragment_container
                    && existing.isAdded() && !existing.isHidden()) {
                tx.hide(existing);
            }
        }
        String subTag = "sub_" + (++subPageSeq);
        tx.add(R.id.fragment_container, fragment, subTag);
        tx.addToBackStack(title);
        tx.commit();
        boolean searchTarget = fragment.getArguments()!=null && fragment.getArguments().containsKey("search_row");
        appBarLayout.seslSetExpanded(!searchTarget && !isWideOrCompactHeaderMode());
        // The back stack listener updates the title and toolbar once the new page is visible.
    }

    @Override
    public void selectTab(int navItemId) {
        showTopLevelTab(navItemId, false);
        syncBottomNavSelection(navItemId);
    }

    @Override
    public void runOneTapAutoSetup() {
        if (BuildConfig.IS_PLAY_FLAVOR) return;
        Map<String, Object> rec = CompatChecker.computeAutoSetupPrefs(device);
        Map<String, ?> current = prefs.getAll();
        int changes = 0;
        for (Map.Entry<String,Object> entry : rec.entrySet()) {
            if (!java.util.Objects.equals(current.get(entry.getKey()),entry.getValue())) changes++;
        }
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(this)
                .setTitle(R.string.auto_detect_apply)
                .setMessage(getString(R.string.auto_preview, SeslDesignHelper.friendlyCurrentDeviceName(), changes))
                .setNegativeButton(android.R.string.cancel,null)
                .setPositiveButton(R.string.apply_recommended,(dialog, which)->applyRecommendations(rec)));
    }

    private void applyRecommendations(Map<String,Object> rec) {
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
        ed.putBoolean(Config.K_SETUP_GUIDE_DISMISSED, true);
        ed.commit();
        syncMasterSwitchBar();
        refreshHeaderAndChrome();
        refreshCurrentFragment();
        invalidateOptionsMenu();
        pulseGlow(AiEdgeGlowOverlay.PulseKind.SETUP);
        showToast("Setup complete (" + enabledCount + " safe options configured). Review restarts when ready.");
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
                ? enabledTargets(RestartHelper.computePlan(null, readSnapshot()))
                : getPendingRestartPlan();
        if (!plan.hasActions() && forceAll) {
            showToast("No scoped apps or System UI toggles are enabled.");
            return;
        }
        if (!plan.hasActions()) {
            plan = enabledTargets(RestartHelper.computePlan(null, readSnapshot()));
        }
        if (!plan.hasActions()) {
            showToast("No scoped apps or System UI toggles are enabled.");
            return;
        }
        showRestartReviewSheet(plan, !forceAll);
    }

    @Override
    public void promptRestartPackages(List<String> pkgs, boolean includeSystemUi) {
        if (BuildConfig.IS_PLAY_FLAVOR) return;
        RestartHelper.RestartPlan plan = (pkgs == null)
                ? enabledTargets(RestartHelper.computePlan(null, readSnapshot()))
                : enabledTargets(RestartHelper.planForPackages(pkgs, includeSystemUi));
        if (!plan.hasActions()) {
            showToast("No apps need restarting for this feature.");
            return;
        }
        showRestartReviewSheet(plan, false);
    }

    private void showRestartReviewSheet(final RestartHelper.RestartPlan plan, final boolean coversFullPendingDiff) {
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        if (aiGlow != null) aiGlow.pulseIfEnabled(AiEdgeGlowOverlay.PulseKind.APPLY, false);
        View content = getLayoutInflater().inflate(R.layout.sheet_pending_restarts, null);
        sheet.setContentView(content);

        TextView subtitle = content.findViewById(R.id.sheet_pending_subtitle);
        View appsSection = content.findViewById(R.id.sheet_apps_section);
        TextView appsHeader = content.findViewById(R.id.sheet_apps_header);
        TextView appsList = content.findViewById(R.id.sheet_apps_list);
        View sysuiSection = content.findViewById(R.id.sheet_sysui_section);
        AppCompatButton btnApply = content.findViewById(R.id.sheet_btn_apply);
        AppCompatButton btnLater = content.findViewById(R.id.sheet_btn_later);
        AppCompatButton btnMarkDone = content.findViewById(R.id.sheet_btn_mark_done);

        subtitle.setText(HomeUiState.formatPendingCardSummary(
                plan.packagesToForceStop.size(), plan.needsSystemUiRestart));

        if (!plan.packagesToForceStop.isEmpty()) {
            appsSection.setVisibility(View.VISIBLE);
            int count = plan.packagesToForceStop.size();
            appsHeader.setText(getString(R.string.pending_sheet_apps_header) + " (" + count + ")");
            List<String> labels = resolveFriendlyAppLabels(plan.packagesToForceStop);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < labels.size(); i++) {
                if (i > 0) sb.append("\n");
                sb.append("\u2022 ").append(labels.get(i));
            }
            appsList.setText(sb.toString());
        } else {
            appsSection.setVisibility(View.GONE);
        }

        sysuiSection.setVisibility(plan.needsSystemUiRestart ? View.VISIBLE : View.GONE);

        subtitle.append(getString(R.string.restart_save_work));
        if (!plan.needsSystemUiRestart) btnApply.setText(getResources().getQuantityString(
                R.plurals.restart_now,plan.packagesToForceStop.size(),plan.packagesToForceStop.size()));
        SeslDesignHelper.applyPrimaryPill(btnApply);
        SeslDesignHelper.applySecondaryPill(btnLater);
        SeslDesignHelper.applySecondaryPill(btnMarkDone);
        btnMarkDone.setVisibility(coversFullPendingDiff ? View.VISIBLE : View.GONE);

        if (!plan.packagesToForceStop.isEmpty() && RestartAccess.offerChoice(this)) {
            AppCompatButton appsOnly = content.findViewById(R.id.sheet_btn_apps_only);
            SeslDesignHelper.applySecondaryPill(appsOnly);
            RestartAccess.configure(this, sheet, appsOnly, btnApply, plan.needsSystemUiRestart, () -> {
                sheet.dismiss();
                executeRestartPlan(plan, coversFullPendingDiff, true);
            });
        }

        btnApply.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            sheet.dismiss();
            executeRestartPlan(plan, coversFullPendingDiff, false);
        });
        btnLater.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            sheet.dismiss();
        });
        btnMarkDone.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.CONFIRM);
            sheet.dismiss();
            new AlertDialog.Builder(this).setTitle(R.string.confirm_manual_title)
                    .setMessage(R.string.confirm_manual_body)
                    .setNegativeButton(android.R.string.cancel,null)
                    .setPositiveButton(R.string.clear_reminder,(d,w)->markPendingRestartsAppliedManually()).show();
        });

        sheet.show();
        SeslGlassHelper.styleBottomSheet(sheet);
    }

    private void executeRestartPlan(final RestartHelper.RestartPlan plan, final boolean coversFullPendingDiff,
                                    final boolean appsOnly) {
        final RestartHelper.PrefsSnapshot snapshotAtAttempt = readSnapshot();
        if (!runExclusiveAsync(() -> {
            final RestartHelper.ExecResult res = appsOnly
                    ? RestartAccess.stopApps(plan) : RestartHelper.executeWithRoot(plan);
            ReviewHistory.add(this, res.accessGranted && res.allSucceeded(),
                    appsOnly ? "Restart selected apps" : "Apply managed restarts");
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (!res.accessGranted) {
                    OneUiHaptics.play(toolbar, OneUiHaptics.Effect.REJECT);
                    SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(this)
                            .setTitle(appsOnly ? "App restart unavailable" : "Root permission needed")
                            .setMessage(res.message)
                            .setPositiveButton("OK", null));
                    return;
                }
                pendingState = PendingRestartStore.afterExecution(
                        pendingState, snapshotAtAttempt, plan, res, coversFullPendingDiff);
                PendingRestartStore.save(this, pendingState);
                syncFloatingBottomChrome();
                refreshHeaderAndChrome();
                refreshCurrentFragment();
                invalidateOptionsMenu();
                if (res.allSucceeded()) {
                    OneUiHaptics.play(toolbar, OneUiHaptics.Effect.CONFIRM);
                    pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
                    showToast(res.message);
                } else {
                    OneUiHaptics.play(toolbar, OneUiHaptics.Effect.REJECT);
                    SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(this)
                            .setTitle("Some restarts could not finish")
                            .setMessage(res.message)
                            .setPositiveButton("Review pending", (d, w) -> openPendingRestartSheet())
                            .setNegativeButton("Close", null));
                }
            });
        })) return;
        showToast("Applying restarts...");
    }

    List<String> resolveFriendlyAppLabels(List<String> pkgs) {
        List<String> out = new java.util.ArrayList<>();
        if (pkgs == null) return out;
        PackageManager pm = getPackageManager();
        for (String pkg : pkgs) {
            String label = null;
            try {
                android.content.pm.ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                CharSequence cs = pm.getApplicationLabel(ai);
                if (cs != null && cs.length() > 0 && !pkg.contentEquals(cs)) {
                    label = cs.toString().trim();
                }
            } catch (Throwable ignored) {}
            out.add(label != null && !label.isEmpty() ? label : HomeUiState.friendlyPackageName(pkg));
        }
        return out;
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
                    final TextView tv = new androidx.appcompat.widget.AppCompatTextView(this);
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
                                OneUiHaptics.play(rootLogsBtn, OneUiHaptics.Effect.CONFIRM);
                            });
                        })) return;
                        rootLogsBtn.setEnabled(false);
                        rootLogsBtn.setText("Collecting root probes & logs...");
                    });
                } else {
                    ScrollView sv = new ScrollView(this);
                    final TextView tv = new androidx.appcompat.widget.AppCompatTextView(this);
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
                                copyToClipboard("OneUi Pro Report", activeReport[0], "Report copied to clipboard."))
                        .setNeutralButton("Share", (dlg, w) -> {
                            Intent send = new Intent(Intent.ACTION_SEND);
                            send.setType("text/plain");
                            send.putExtra(Intent.EXTRA_SUBJECT, "OneUi Pro v" + installedVer + " diagnostic report");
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
            final UpdateChecker.CheckResult res = UpdateChecker.fetchChanges();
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
                            .setPositiveButton("GitHub Releases", (d, w) -> openUrl(Config.IS_PREVIEW
                                    ? Config.ALLOWED_RELEASE_PREFIX : Config.URL_LATEST_RELEASE))
                            .setNegativeButton("Close", null));
                    return;
                }
                final UpdateChecker.ReleaseInfo info = res.info;
                OneUiHaptics.play(toolbar, OneUiHaptics.Effect.CONFIRM);
                if (UpdateChecker.isNewer(installedVer, info.tagName)) {
                    updateStatusText = "Update available: " + info.tagName;
                    refreshCurrentFragment();
                    StringBuilder msg = new StringBuilder();
                    msg.append("Installed: v").append(installedVer).append("\n");
                    msg.append("Latest: ").append(info.tagName).append("\n\n");
                    if (info.notes != null && !info.notes.isEmpty()) msg.append(info.notes).append("\n\n");
                    msg.append("After verification, Android will ask you to confirm the update.");
                    SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(this)
                            .setTitle("Update available: " + info.tagName)
                            .setMessage(msg.toString())
                            .setPositiveButton("Download & install", (d, w) -> FlavorUiBridge.installUpdate(this, info))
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
                        ? "This resets all OneUi Pro preferences to safe defaults."
                        : "This resets all OneUi Pro spoof switches, presets, and manual overrides to safe defaults.")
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
            final boolean edgeBoost = prefs.getBoolean(Config.K_FF_EDGE_PANEL_BOOST, Config.D_FF_EDGE_PANEL_BOOST);
            runExclusiveAsync(() -> {
                String err = null;
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os == null) throw new IllegalStateException("Output stream unavailable");
                    os.write(FloatingFeaturePatchHelper.buildZipFromAssets(
                            getApplicationContext(), sepBasic, edgeBoost));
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
                        showToast("Invalid backup file. Choose a OneUi Pro JSON backup.");
                        return;
                    }
                    if (!BuildConfig.IS_PLAY_FLAVOR && SettingsBackupHelper.hasZoomEnhancerWarning(finalParsed)) {
                        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(SettingsActivity.this)
                                .setTitle("Zoom Enhancer is enabled in this backup")
                                .setMessage("Enabling Zoom Enhancer can crash Samsung Gallery on timeline load when Media Provider lacks the AI.zoom_enhancer column. Live XML ZOOM_2K does not confirm compatibility.\n\nRestore with Zoom Enhancer turned off?")
                                .setPositiveButton("Restore with Zoom Enhancer off", (d, w) -> {
                                    if (isFinishing() || isDestroyed()) return;
                                    Map<String, Object> safe = new LinkedHashMap<>(finalParsed);
                                    safe.put(Config.K_GALLERY_ZOOM_ENHANCER, Boolean.FALSE);
                                    finishRestorePrefs(safe);
                                })
                                .setNeutralButton("Keep Zoom Enhancer on", (d, w) -> {
                                    if (isFinishing() || isDestroyed()) return;
                                    finishRestorePrefs(finalParsed);
                                })
                                .setNegativeButton("Cancel", null));
                        return;
                    }
                    finishRestorePrefs(finalParsed);
                });
            });
        }
    }

    private void finishRestorePrefs(Map<String, Object> finalParsed) {
        String changes = SettingsBackupHelper.previewChanges(prefs.getAll(),finalParsed);
        if (changes.isEmpty()) { showToast("No settings need to change."); return; }
        String note=BuildConfig.IS_PLAY_FLAVOR ? "" : "System-wide options may affect Wallet. Review these changes first.\n\n";
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(this)
                .setTitle("Review restored settings")
                .setMessage(note+changes+"\n\nSettings outside this list will stay as they are.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton("Restore", (dialog,which) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (!changes.equals(SettingsBackupHelper.previewChanges(prefs.getAll(),finalParsed))) {
                        finishRestorePrefs(finalParsed);
                        return;
                    }
                    applyReviewedRestore(finalParsed);
                }));
    }

    private void applyReviewedRestore(Map<String,Object> finalParsed) {
        int count = SettingsBackupHelper.applyToPrefs(prefs, finalParsed);
        ReviewHistory.add(this,count>=0,"Restore settings");
        if (count<0) {
            OneUiHaptics.play(toolbar, OneUiHaptics.Effect.REJECT);
            showToast("Couldn’t save the restored settings. Check free space before trying again.");
            return;
        }
        OneUiHaptics.play(toolbar, OneUiHaptics.Effect.CONFIRM);
        OneUiHaptics.setEnabledCache(prefs.getBoolean(Config.K_HAPTICS, Config.D_HAPTICS));
        syncMasterSwitchBar();
        onPrefChanged();
        refreshCurrentFragment();
        invalidateOptionsMenu();
        pulseGlow(AiEdgeGlowOverlay.PulseKind.SETUP);
        showToast("Restored " + count + " settings.");
    }

    private void finishSafWrite(@Nullable String err, String okMsg) {
        if (isFinishing() || isDestroyed()) return;
        if (err == null) {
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
            startActivity(new Intent("com.samsung.android.settings.action.INTELLIGENCE_SERVICE_SETTINGS")
                    .setPackage("com.android.settings"));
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
            OneUiHaptics.play(toolbar, OneUiHaptics.Effect.CONFIRM);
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
        TextView tv = new androidx.appcompat.widget.AppCompatTextView(this);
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

    PendingRestartStore.State pendingForReview() { return pendingState; }

    RestartHelper.PrefsSnapshot readSnapshot() {
        Map<String, Boolean> switches = readPresetMap();
        for (Config.AppGate gate : Config.AppGate.values()) {
            switches.put(gate.key, prefs.getBoolean(gate.key, false));
        }
        for (Config.CallGate gate : Config.CallGate.values()) {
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
                prefs.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE),
                prefs.getBoolean(Config.K_LIVE_EFFECT_GS, Config.D_LIVE_EFFECT_GS),
                prefs.getBoolean(Config.K_GALLERY_ZOOM_ENHANCER, Config.D_GALLERY_ZOOM_ENHANCER),
                prefs.getBoolean(Config.K_SMART_VIEW, Config.D_SMART_VIEW),
                prefs.getBoolean(Config.K_GALLERY_LIVE_WALLPAPER, Config.D_GALLERY_LIVE_WALLPAPER),
                prefs.getBoolean(Config.K_EDGE_PANEL, Config.D_EDGE_PANEL),
                prefs.getBoolean(Config.K_CALL_RECORDING_OTHER_APPS, Config.D_CALL_RECORDING_OTHER_APPS),
                prefs.getBoolean(Config.K_GALLERY_SHORTS_COUNTRY, Config.D_GALLERY_SHORTS_COUNTRY),
                prefs.getBoolean(Config.K_CAMERA_OPEN_GATE, Config.D_CAMERA_OPEN_GATE),
                prefs.getBoolean(Config.K_PRO_SCAN, Config.D_PRO_SCAN),
                prefs.getBoolean(Config.K_GALLERY_SMART_LASSO, Config.D_GALLERY_SMART_LASSO),
                prefs.getBoolean(Config.K_GALLERY_SEARCH_SUMMARY, Config.D_GALLERY_SEARCH_SUMMARY),
                prefs.getBoolean(Config.K_BROWSER_DEV_MENU, Config.D_BROWSER_DEV_MENU),
                prefs.getBoolean(Config.K_GALLERY_CREATE_MOVIE, Config.D_GALLERY_CREATE_MOVIE),
                prefs.getBoolean(Config.K_WEATHER_PDE, Config.D_WEATHER_PDE),
                prefs.getBoolean(Config.K_GALLERY_AI_MENU, Config.D_GALLERY_AI_MENU),
                prefs.getBoolean(Config.K_VIDEO_TAB, Config.D_VIDEO_TAB)
        );
    }
}
