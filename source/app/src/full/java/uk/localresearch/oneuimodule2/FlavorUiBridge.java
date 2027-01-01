package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Build;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.SeslLinearLayoutCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Full-flavor UI coordinator (GitHub / LSPosed / Vector edition).
 * Owns destination-specific app bars, Home-only module-hooks SeslSwitchBar,
 * the 5-priority adaptive Home dashboard, Tools maintenance, and About screens.
 */
final class FlavorUiBridge {
    static void installUpdate(SettingsActivity activity, UpdateChecker.ReleaseInfo info) {
        VerifiedUpdate.open(activity, info);
    }

    static void resumeAlerts(SettingsActivity activity) {
        if (BriefReminder.OPEN.equals(activity.getIntent().getAction())) {
            activity.getIntent().setAction(null);
            activity.getWindow().getDecorView().post(() -> {
                if (!activity.isFinishing() && !activity.isDestroyed()) BriefPage.open(activity);
            });
            return;
        }
        if (WhatsNew.showIfUpdated(activity)) return;
        if (!WelcomeTour.showIfNew(activity)) ReleaseAlertJob.resume(activity);
    }
    static void alertPermissionResult(SettingsActivity activity,int code,int[] results) {
        if(code == ReleaseAlertJob.REQUEST) ReleaseAlertJob.permissionResult(activity,results);
    }

    static final String SETTINGS_BACKUP = "Backup & Reset";
    static final String SETTINGS_LOGS = "Logs & Diagnostics";
    static final String SETTINGS_APPEARANCE = "Appearance & Haptics";
    static final String SETTINGS_UPDATES = "Updates & Privacy";
    static final String SETTINGS_ABOUT = "About & Credits";

    private static final String TAG_HOME = "tab_home";
    private static final String TAG_SYSTEM = "tab_system";
    private static final String TAG_TOOLS = "tab_tools";
    private static final Set<String> TOP_TAB_TAGS = new HashSet<>(
            Arrays.asList(TAG_HOME, TAG_SYSTEM, TAG_TOOLS));

    private FlavorUiBridge() {}

    static boolean isTopTabId(int id) {
        return id == R.id.nav_home
                || id == R.id.nav_system || id == R.id.nav_tools;
    }

    static String tagForTab(int navId) {
        if (navId == R.id.nav_system) return TAG_SYSTEM;
        if (navId == R.id.nav_tools) return TAG_TOOLS;
        return TAG_HOME;
    }

    static Set<String> topTabTags() {
        return TOP_TAB_TAGS;
    }

    static Fragment createTabFragment(int navId) {
        if (navId == R.id.nav_system) return new AppsFragment();
        if (navId == R.id.nav_tools) return new ToolsPrefsFragment();
        return new HomeFragment();
    }

    /** Full edition displays the global module-hooks SeslSwitchBar ONLY on Home. */
    static boolean shouldShowMasterSwitchBar(int currentTabId, boolean inSubPage) {
        return !inSubPage && currentTabId == R.id.nav_home;
    }

    static int getMasterSwitchOnTextRes(int currentTabId) {
        return R.string.switchbar_module_hooks_on;
    }

    static int getMasterSwitchOffTextRes(int currentTabId) {
        return R.string.switchbar_module_hooks_off;
    }

    static boolean getMasterSwitchChecked(Context ctx, SharedPreferences spoofPrefs, int currentTabId) {
        return spoofPrefs != null && spoofPrefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED);
    }

    static void onMasterSwitchChanged(SettingsActivity act, SharedPreferences spoofPrefs,
                                      int currentTabId, boolean checked) {
        spoofPrefs.edit().putBoolean(Config.K_ENABLED, checked).commit();
        act.onPrefChanged();
        act.refreshCurrentFragmentPublic();
    }

    static String buildTabTitle(Context ctx, int navId) {
        if (navId == R.id.nav_system) return ctx.getString(R.string.features_tab);
        if (navId == R.id.nav_tools) return ctx.getString(R.string.settings_tab);
        return ctx.getString(R.string.dest_home);
    }

    static String buildTabSubtitle(Context ctx, int navId, SharedPreferences prefs,
                                   CompatChecker.DeviceSnapshot device,
                                   boolean worldReadable, boolean moduleActive) {
        if (navId == R.id.nav_system) {
            return buildFeaturesSubtitle(ctx);
        }
        if (navId == R.id.nav_tools) {
            return "";
        }
        return buildHomeSubtitle(ctx, prefs, device, worldReadable, moduleActive);
    }

    private static String buildHomeSubtitle(Context ctx, SharedPreferences prefs,
                                            CompatChecker.DeviceSnapshot device,
                                            boolean worldReadable, boolean moduleActive) {
        String osPart = formatDeviceSoftwareShort(device);
        boolean incFsBlocked = !moduleActive && device != null && device.apkOnIncrementalFs;
        if (incFsBlocked) {
            return ctx.getString(R.string.home_status_blocked) + " \u00b7 " + osPart;
        }
        if (!moduleActive || !worldReadable) {
            return ctx.getString(R.string.home_status_inactive) + " \u00b7 " + osPart;
        }
        boolean enabled = prefs != null && prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED);
        if (!enabled) {
            return ctx.getString(R.string.home_status_paused) + " \u00b7 " + osPart;
        }
        if (!isSetupCompleted(prefs)) {
            return ctx.getString(R.string.home_status_setup) + " \u00b7 " + osPart;
        }
        return ctx.getString(R.string.home_status_active) + " \u00b7 " + osPart;
    }

    static final int GALAXY_AI_SUITES = 7;

    static int countEnabledGalaxyAiSuites(SharedPreferences prefs) {
        if (prefs == null) return 0;
        int n = 0;
        if (isPreset(prefs, "aiselect")) n++;
        if (prefs.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE)
                || isPreset(prefs, "writing_assist")
                || isPreset(prefs, "transcript_assist")
                || isPreset(prefs, "bixby")) n++;
        if (prefs.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER)
                || prefs.getBoolean(Config.K_LIVE_EFFECT_GS, Config.D_LIVE_EFFECT_GS)
                || prefs.getBoolean(Config.K_GALLERY_ZOOM_ENHANCER, Config.D_GALLERY_ZOOM_ENHANCER)
                || prefs.getBoolean(Config.K_GALLERY_LIVE_WALLPAPER, Config.D_GALLERY_LIVE_WALLPAPER)
                || prefs.getBoolean(Config.K_GALLERY_SHORTS_COUNTRY, Config.D_GALLERY_SHORTS_COUNTRY)
                || prefs.getBoolean(Config.K_GALLERY_SMART_LASSO, Config.D_GALLERY_SMART_LASSO)
                || prefs.getBoolean(Config.K_GALLERY_SEARCH_SUMMARY, Config.D_GALLERY_SEARCH_SUMMARY)
                || prefs.getBoolean(Config.K_GALLERY_CREATE_MOVIE, Config.D_GALLERY_CREATE_MOVIE)
                || prefs.getBoolean(Config.K_GALLERY_AI_MENU, Config.D_GALLERY_AI_MENU)
                || prefs.getBoolean(Config.K_VIDEO_TAB, Config.D_VIDEO_TAB)
                || isPreset(prefs, "photoeditor")) n++;
        if (prefs.getBoolean(Config.K_PRO_SCAN, Config.D_PRO_SCAN)
                || prefs.getBoolean(Config.K_CAMERA_OPEN_GATE, Config.D_CAMERA_OPEN_GATE)
                || prefs.getBoolean(Config.K_PORTRAIT_24, false)
                || prefs.getBoolean(Config.K_AUTO_PORTRAIT, false)
                || prefs.getBoolean(BetaSupport.CINEMA, false)) n++;
        if (prefs.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST)
                || isPreset(prefs, "health_assist")) n++;
        if (prefs.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE)
                || prefs.getBoolean(Config.K_WEATHER_PDE, Config.D_WEATHER_PDE)
                || isPreset(prefs, "now_suite")) n++;
        if (isPreset(prefs, "galaxy_ai_more")
                || prefs.getBoolean(Config.K_CALL_RECORDING_OTHER_APPS, Config.D_CALL_RECORDING_OTHER_APPS)
                || prefs.getBoolean(Config.CallGate.SCAM.key, false)
                || prefs.getBoolean(Config.CallGate.GREETING.key, false)
                || prefs.getBoolean(Config.CallGate.VOICEMAIL.key, false)
                || prefs.getBoolean(Config.K_BROWSER_DEV_MENU, Config.D_BROWSER_DEV_MENU)) n++;
        return n;
    }

    static String buildGalaxyAiSubtitle(SharedPreferences prefs) {
        int count = countEnabledGalaxyAiSuites(prefs);
        boolean enabled = prefs != null && prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED);
        if (!enabled) {
            return "Hooks off \u00b7 " + count + " of " + GALAXY_AI_SUITES + " suites configured";
        }
        return count + " of " + GALAXY_AI_SUITES + " suites enabled";
    }

    private static String buildFeaturesSubtitle(Context ctx) {
        int activePatches = 0;
        FloatingFeaturePatchHelper.PatchStatus ff = FloatingFeaturePatchHelper.probeReadOnly();
        if (ff.aiPatched || ff.bindMounted) activePatches++;
        TorchFixHelper.TorchStatus ts = TorchFixHelper.probeReadOnly();
        if (ts.flagPresent || ts.bindMounted) activePatches++;
        if (activePatches == 1) return "Samsung apps, glows & 1 live patch";
        if (activePatches > 1) return "Samsung apps, glows & " + activePatches + " live patches";
        return ctx.getString(R.string.tour_sub);
    }

    static boolean isSetupCompleted(@Nullable SharedPreferences prefs) {
        if (prefs == null) return false;
        if (prefs.getBoolean(Config.K_SETUP_GUIDE_DISMISSED, false)) return true;
        // Upgrading users who already saved preferences do not get pushed into first-run setup.
        try {
            return !prefs.getAll().isEmpty();
        } catch (Throwable ignored) {
            return true;
        }
    }

    private static boolean isPreset(SharedPreferences prefs, String id) {
        Boolean def = Config.PRESET_DEFAULTS.get(id);
        return prefs.getBoolean(Config.K_PRESET_PREFIX + id, Boolean.TRUE.equals(def));
    }

    static String formatDeviceSoftwareShort(@Nullable CompatChecker.DeviceSnapshot device) {
        if (device != null && device.realOneUiInt > 0) {
            return "One UI " + Config.pretty(device.realOneUiInt);
        }
        return "Android " + Build.VERSION.RELEASE;
    }

    static String formatDeviceSoftwareFull(@Nullable CompatChecker.DeviceSnapshot device) {
        if (device != null && device.realOneUiInt > 0) {
            return "One UI " + Config.pretty(device.realOneUiInt) + " \u00b7 Android " + Build.VERSION.RELEASE;
        }
        return "Android " + Build.VERSION.RELEASE + " \u00b7 SDK " + Build.VERSION.SDK_INT;
    }

    static void prepareToolbarMenu(SettingsActivity act, Menu menu) {
        int slots = act.toolbarActionSlots();
        MenuItem search = menu.findItem(R.id.action_find_feature);
        if (search != null) {
            search.setVisible(!act.hasDockSearch());
            search.setShowAsAction(slots >= 1
                    ? MenuItem.SHOW_AS_ACTION_ALWAYS : MenuItem.SHOW_AS_ACTION_NEVER);
            androidx.fragment.app.Fragment page = act.getSupportFragmentManager()
                    .findFragmentByTag(tagForTab(R.id.nav_system));
            boolean active = act.getCurrentTabId() == R.id.nav_system && !act.isInSubPage()
                    && page instanceof AppsFragment && ((AppsFragment)page).isSearching();
            android.widget.ImageButton dock = act.findViewById(R.id.feature_search_dock);
            dock.setActivated(active);
            dock.setImageResource(active ? R.drawable.ic_oui_close : R.drawable.ic_oui_search);
            CharSequence label = active ? act.getString(android.R.string.cancel) : search.getTitle();
            dock.setContentDescription(label);
            dock.setTooltipText(label);
            dock.setOnClickListener(v -> {
                OneUiHaptics.play(v, OneUiHaptics.Effect.TICK);
                handleToolbarOptionsItem(act, R.id.action_find_feature);
            });
        }
        MenuItem coffeeItem = menu.findItem(R.id.action_buy_me_coffee);
        if (coffeeItem != null) {
            coffeeItem.setShowAsAction(slots >= 2
                    ? MenuItem.SHOW_AS_ACTION_ALWAYS : MenuItem.SHOW_AS_ACTION_NEVER);
            coffeeItem.setVisible(!act.isInSubPage());
            if (coffeeItem.getActionView() == null) {
                coffeeItem.setActionView(CoffeePrompt.buildToolbarButton(act));
            }
        }
    }

    static boolean handleToolbarOptionsItem(SettingsActivity act, int itemId) {
        if (itemId == R.id.action_find_feature) {
            androidx.fragment.app.FragmentManager fm = act.getSupportFragmentManager();
            androidx.fragment.app.Fragment features = fm.findFragmentByTag(tagForTab(R.id.nav_system));
            if (act.getCurrentTabId() == R.id.nav_system && !act.isInSubPage()
                    && features instanceof AppsFragment && ((AppsFragment) features).closeSearch()) {
                return true;
            }
            act.selectTab(R.id.nav_system);
            act.getWindow().getDecorView().post(() -> {
                if (!fm.isDestroyed() && !fm.isStateSaved()) {
                    fm.setFragmentResult("open_search", new android.os.Bundle());
                }
            });
            return true;
        }
        if (itemId == R.id.action_buy_me_coffee) {
            CoffeePrompt.showManual(act);
            return true;
        }
        if (itemId == R.id.action_bug_report) {
            act.runBugReport();
            return true;
        }
        return false;
    }

    static void openXposedManager(SettingsActivity act) {
        String[] candidates = {
                "org.matrix.vector.manager",
                "org.lsposed.vector",
                "org.lsposed.manager",
                "io.github.jingmatrix.lsposed"
        };
        for (String pkg : candidates) {
            Intent launch = act.safeLaunchIntent(pkg);
            if (launch != null) {
                try {
                    act.startActivity(launch);
                    ReviewTools.afterVectorLaunch(act);
                    return;
                } catch (Throwable ignored) {}
            }
        }
        act.showToast("Vector or LSPosed app was not found. Opening Setup & Downloads.");
        act.navigateToSubPage(new FullToolsSubFragments.SetupDownloadsFragment(),
                "Setup & Downloads", "Root managers & bundled fixes");
    }

    static void openNotificationAccessWithDisclosure(Context ctx, boolean alreadyGranted,
                                                     Runnable openSystemSettings) {
        if (openSystemSettings != null) openSystemSettings.run();
    }

    static String[][] compatGuideRows() {
        return CompatChecker.COMPAT_ROWS;
    }

    static void refreshExtraFragment(@Nullable Fragment f) {
        if (f instanceof ScopeChecklistFragment) {
            ((ScopeChecklistFragment) f).refreshUi();
        }
    }

    static void bindHomeFragment(final HomeFragment frag, final View rootView, final SettingsHost host) {
        ReviewTools.attach(frag, host);
        FeatureWorkspace.attach(frag.requireContext(),host.getSpoofPrefs());
        final Context ctx = frag.requireContext();
        final SharedPreferences prefs = host.getSpoofPrefs();
        final CompatChecker.DeviceSnapshot device = host.getDeviceSnapshot();
        final CompatChecker.DeviceSummary summary = CompatChecker.summarizeForDevice(device);
        final RestartHelper.RestartPlan pending = host.getPendingRestartPlan();

        boolean enabled = prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED);
        boolean setupDone = isSetupCompleted(prefs);
        boolean incFs = device != null && device.apkOnIncrementalFs;
        HomeUiState.Snapshot uiState = HomeUiState.resolve(
                host.isModuleHookActive(),
                host.isWorldReadable(),
                incFs,
                enabled,
                setupDone,
                pending.packagesToForceStop.size(),
                pending.needsSystemUiRestart);

        List<CompatChecker.ScopeEntry> scopeEntries = CompatChecker.buildScopeChecklist(ctx, prefs);
        int installedScope = 0;
        for (CompatChecker.ScopeEntry e : scopeEntries) {
            if (e.installed) installedScope++;
        }
        final int finalInstalledScope = installedScope;

        // 1. Consolidate blocker actions into the unified Hero card (no double stacked status cards)
        View blockerCard = rootView.findViewById(R.id.home_blocker_card);
        if (blockerCard != null) blockerCard.setVisibility(View.GONE);

        // 2. Unified Device Readiness Hero Card
        TextView devTitle = rootView.findViewById(R.id.home_device_title);
        TextView devSub = rootView.findViewById(R.id.home_device_sub);
        TextView badge = rootView.findViewById(R.id.home_status_badge);
        TextView headline = rootView.findViewById(R.id.home_summary_headline);
        TextView detail = rootView.findViewById(R.id.home_summary_detail);
        View sparkleHost = rootView.findViewById(R.id.home_sparkle_host);
        View heroActions = rootView.findViewById(R.id.home_hero_actions);
        AppCompatButton btnPrimary = rootView.findViewById(R.id.btn_auto_setup);
        AppCompatButton btnSecondary = rootView.findViewById(R.id.btn_apply_restart);
        View compatDivider = rootView.findViewById(R.id.home_compat_divider);
        View compatRow = rootView.findViewById(R.id.home_compat_row);
        TextView scopeCountView = rootView.findViewById(R.id.home_scope_count);

        devTitle.setText(SeslDesignHelper.friendlyCurrentDeviceName());
        devSub.setText(formatDeviceSoftwareFull(device));

        switch (uiState.mode) {
            case BLOCKED_INCFS: {
                styleBadge(ctx, badge, ctx.getString(R.string.home_status_blocked),
                        R.color.oneui_error, R.color.oneui_error_container);
                if (sparkleHost != null) sparkleHost.setVisibility(View.GONE);
                headline.setText("Reinstall required for Vector");
                detail.setText("This app was installed in incremental mode, which Vector cannot read. Reinstall normally to enable module hooks.");
                final String adbCmd = "adb install --no-incremental -r oneuimodule2-v" + host.installedVersionName() + ".apk";
                heroActions.setVisibility(View.VISIBLE);
                btnPrimary.setVisibility(View.VISIBLE);
                btnPrimary.setText(R.string.home_cta_view_reinstall);
                SeslDesignHelper.applyDangerPill(btnPrimary);
                btnPrimary.setOnClickListener(v -> {
                    OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                    host.showMonospaceDialog(
                            "Reinstall without incremental mode",
                            "Option 1: Install the APK directly from Samsung My Files.\n\n"
                                    + "Option 2: Run this ADB command from a computer:\n\n"
                                    + adbCmd + "\n\nNo reboot is required.",
                            "ADB reinstall command");
                });
                btnSecondary.setVisibility(View.VISIBLE);
                btnSecondary.setText(R.string.home_cta_copy_command);
                SeslDesignHelper.applySecondaryPill(btnSecondary);
                btnSecondary.setOnClickListener(v -> {
                    OneUiHaptics.play(v, OneUiHaptics.Effect.CONFIRM);
                    host.copyToClipboard("ADB reinstall command", adbCmd, "Reinstall command copied.");
                });
                compatDivider.setVisibility(View.VISIBLE);
                compatRow.setVisibility(View.VISIBLE);
                break;
            }

            case BLOCKED_INACTIVE: {
                styleBadge(ctx, badge, ctx.getString(R.string.home_status_inactive),
                        R.color.oneui_warning, R.color.oneui_warning_container);
                if (sparkleHost != null) sparkleHost.setVisibility(View.GONE);
                headline.setText(!host.isWorldReadable()
                        ? "Enable OneUi Pro in Vector or LSPosed"
                        : ctx.getString(R.string.ui_inactive));
                detail.setText(R.string.ui_enable_tip);
                String mgrLabel = (host.safeLaunchIntent("org.matrix.vector.manager") != null
                        || host.safeLaunchIntent("org.lsposed.vector") != null) ? "Open Vector"
                        : (host.safeLaunchIntent("org.lsposed.manager") != null
                                || host.safeLaunchIntent("io.github.jingmatrix.lsposed") != null)
                                ? "Open LSPosed" : "Open Xposed manager";
                heroActions.setVisibility(View.VISIBLE);
                btnPrimary.setVisibility(View.VISIBLE);
                btnPrimary.setText(mgrLabel);
                SeslDesignHelper.applyPrimaryPill(btnPrimary);
                btnPrimary.setOnClickListener(v -> {
                    OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                    host.openXposedManager();
                });
                btnSecondary.setVisibility(View.VISIBLE);
                btnSecondary.setText(R.string.home_cta_setup_guide);
                SeslDesignHelper.applySecondaryPill(btnSecondary);
                btnSecondary.setOnClickListener(v -> {
                    OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                    host.navigateToSubPage(new FullToolsSubFragments.WalkthroughFragment(),
                            "Setup guide", "3-step walkthrough");
                });
                compatDivider.setVisibility(View.VISIBLE);
                compatRow.setVisibility(View.VISIBLE);
                break;
            }

            case SETUP_REQUIRED:
                styleBadge(ctx, badge, ctx.getString(R.string.home_status_setup),
                        R.color.oneui_warning, R.color.oneui_warning_container);
                if (sparkleHost != null) sparkleHost.setVisibility(View.VISIBLE);
                headline.setText(summary.headline);
                detail.setText("Configure safe Galaxy AI features tailored to your phone in one step.");
                heroActions.setVisibility(View.VISIBLE);
                btnPrimary.setVisibility(View.VISIBLE);
                btnPrimary.setText(R.string.home_cta_setup);
                SeslDesignHelper.applyPrimaryPill(btnPrimary);
                btnPrimary.setOnClickListener(v -> {
                    OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                    host.runOneTapAutoSetup();
                });
                btnSecondary.setVisibility(View.VISIBLE);
                btnSecondary.setText(R.string.home_cta_setup_guide);
                SeslDesignHelper.applySecondaryPill(btnSecondary);
                btnSecondary.setOnClickListener(v -> {
                    OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                    host.navigateToSubPage(new FullToolsSubFragments.WalkthroughFragment(),
                            "Setup guide", "3-step walkthrough");
                });
                compatDivider.setVisibility(View.GONE);
                compatRow.setVisibility(View.GONE);
                break;

            case PAUSED_BY_USER:
                styleBadge(ctx, badge, ctx.getString(R.string.home_status_paused),
                        R.color.oneui_text_secondary, R.color.oneui_surface_variant);
                if (sparkleHost != null) sparkleHost.setVisibility(View.GONE);
                headline.setText(R.string.home_paused_title);
                detail.setText(R.string.home_paused_body);
                heroActions.setVisibility(View.VISIBLE);
                btnPrimary.setVisibility(View.VISIBLE);
                btnPrimary.setText(R.string.home_cta_turn_hooks_on);
                SeslDesignHelper.applyPrimaryPill(btnPrimary);
                btnPrimary.setOnClickListener(v -> {
                    OneUiHaptics.play(v, OneUiHaptics.Effect.TOGGLE_ON);
                    prefs.edit().putBoolean(Config.K_ENABLED, true).commit();
                    host.onPrefChanged();
                    frag.refreshUi();
                    host.pulseGlow(AiEdgeGlowOverlay.PulseKind.SETUP);
                });
                btnSecondary.setVisibility(View.GONE);
                compatDivider.setVisibility(View.VISIBLE);
                compatRow.setVisibility(View.VISIBLE);
                break;

            case CHANGES_PENDING:
            case HEALTHY:
            default:
                styleBadge(ctx, badge, ctx.getString(R.string.home_status_active),
                        R.color.oneui_success, R.color.oneui_success_container);
                if (sparkleHost != null) sparkleHost.setVisibility(View.VISIBLE);
                headline.setText(summary.portRom
                        ? summary.headline
                        : ("Ready on " + formatDeviceSoftwareShort(device)));
                int suitesOn = countEnabledGalaxyAiSuites(prefs);
                detail.setText(suitesOn + " of " + GALAXY_AI_SUITES + " Galaxy AI suites enabled \u00b7 "
                        + finalInstalledScope + " managed apps.");
                heroActions.setVisibility(View.GONE);
                compatDivider.setVisibility(View.VISIBLE);
                compatRow.setVisibility(View.VISIBLE);
                break;
        }

        int pad = Math.round(8 * ctx.getResources().getDisplayMetrics().density);
        btnPrimary.setPaddingRelative(pad,btnPrimary.getPaddingTop(),pad,btnPrimary.getPaddingBottom());
        btnSecondary.setPaddingRelative(pad,btnSecondary.getPaddingTop(),pad,btnSecondary.getPaddingBottom());
        if (scopeCountView != null) {
            scopeCountView.setText(summary.availableCount + " groups");
        }
        compatRow.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            host.navigateToSubPage(new ToolsSubFragments.CompatGuideFragment(),
                    "Device compatibility", SeslDesignHelper.friendlyCurrentDeviceName());
        });

        // 3. State D: Separate Prominent Contextual Pending-Restart Card
        View pendingCard = rootView.findViewById(R.id.home_pending_card);
        if (uiState.mode == HomeUiState.Mode.CHANGES_PENDING) {
            pendingCard.setVisibility(View.VISIBLE);
            headline.setText(R.string.changes_saved_home);
            pendingCard.setBackgroundTintList(ColorStateList.valueOf(
                    SeslDesignHelper.tintedAccentContainer(ctx)));
            TextView pSum = rootView.findViewById(R.id.home_pending_summary);
            TextView pApps = rootView.findViewById(R.id.home_pending_apps);
            AppCompatButton btnReview = rootView.findViewById(R.id.btn_home_review_apply);
            AppCompatButton btnReviewApps = rootView.findViewById(R.id.btn_home_review_apps);
            pSum.setText(HomeUiState.formatPendingCardSummary(
                    pending.packagesToForceStop.size(), pending.needsSystemUiRestart));

            List<String> friendlyApps = (frag.getActivity() instanceof SettingsActivity)
                    ? ((SettingsActivity) frag.getActivity()).resolveFriendlyAppLabels(pending.packagesToForceStop)
                    : HomeUiState.friendlyNamesFor(pending.packagesToForceStop);
            StringBuilder detailLines = new StringBuilder();
            if (!friendlyApps.isEmpty()) {
                detailLines.append("Apps: ").append(HomeUiState.formatFriendlyAppList(friendlyApps, 4));
            }
            if (pending.needsSystemUiRestart) {
                if (detailLines.length() > 0) detailLines.append("\n");
                detailLines.append("System UI: status bar reloads briefly (~2 s)");
            }
            pApps.setText(detailLines.toString());
            pApps.setVisibility(detailLines.length() > 0 ? View.VISIBLE : View.GONE);

            SeslDesignHelper.applyPrimaryPill(btnReview);
            btnReview.setText(pending.needsSystemUiRestart
                    ? R.string.home_cta_review_apply
                    : R.string.home_cta_apply_now);
            btnReview.setOnClickListener(v -> {
                OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                host.applyPendingRestartsDirect();
            });
            if (btnReviewApps != null) {
                SeslDesignHelper.applySecondaryPill(btnReviewApps);
                btnReviewApps.setOnClickListener(v -> {
                    OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                    host.openPendingRestartSheet();
                });
            }
        } else {
            pendingCard.setVisibility(View.GONE);
        }

        // 3b. Auto-Collapsing 3-Step Setup Checklist Card
        FullToolsSubFragments.DownloadOverview dlOverview = FullToolsSubFragments.DownloadOverview.probe(ctx, host);
        SeslLinearLayoutCompat setupCard = rootView.findViewById(R.id.home_setup_card);
        if (setupCard != null) {
            setupCard.removeAllViews();
            setupCard.setVisibility(View.VISIBLE);
            boolean collapsed = HomeUiState.shouldAutoCollapseSetupChecklist(
                    host.isModuleHookActive(), host.isWorldReadable(), enabled, frag.isSetupChecklistExpanded());
            if (collapsed) {
                frag.addQuickRow(setupCard,
                        R.drawable.ic_oui_checkbox_checked,
                        "Setup complete",
                        "Review setup or replay the tour",
                        "Ready", R.color.oneui_success, R.color.oneui_success_container,
                        frag::toggleSetupChecklistExpanded,
                        false);
            } else {
                boolean activeNow = host.isModuleHookActive() && host.isWorldReadable() && enabled;
                if (activeNow) {
                    frag.addQuickRow(setupCard,
                            R.drawable.ic_oui_checkbox_checked,
                            "Setup complete",
                            "All 3 steps ready on " + SeslDesignHelper.friendlyCurrentDeviceName(),
                            "Hide", R.color.oneui_text_secondary, R.color.oneui_surface_variant,
                            frag::toggleSetupChecklistExpanded,
                            true);
                }
                boolean step1Done = dlOverview.hasRootManager && dlOverview.hasHookOrShizuku;
                frag.addQuickRow(setupCard,
                        R.drawable.ic_oui_security_2,
                        "1. Root & Hook Manager",
                        step1Done ? "Root & Vector/LSPosed detected \u00b7 Tap to manage downloads"
                                : "Install BakaSU/OneSU/KernelSU & Vector via official links",
                        step1Done ? "Ready" : "Step 1",
                        step1Done ? R.color.oneui_success : R.color.oneui_warning,
                        step1Done ? R.color.oneui_success_container : R.color.oneui_warning_container,
                        () -> host.navigateToSubPage(new FullToolsSubFragments.SetupDownloadsFragment(),
                                "Download Modules & Tools", "Official HTTPS links only"),
                        true);

                boolean step2Done = host.isModuleHookActive() && host.isWorldReadable();
                frag.addQuickRow(setupCard,
                        R.drawable.ic_oui_apps,
                        "2. Enable & Tick Scope",
                        step2Done ? "Module active \u00b7 " + finalInstalledScope + " managed apps ready in Vector"
                                : "Enable OneUi Pro in Vector, tick target apps & run Auto-setup",
                        step2Done ? "Active" : "Step 2",
                        step2Done ? R.color.oneui_success : R.color.oneui_warning,
                        step2Done ? R.color.oneui_success_container : R.color.oneui_warning_container,
                        () -> host.navigateToSubPage(new ScopeChecklistFragment(),
                                "Managed Apps", finalInstalledScope + " installed apps"),
                        true);

                boolean hasPending = pending != null && pending.hasActions();
                frag.addQuickRow(setupCard,
                        R.drawable.ic_oui_restart,
                        "3. Restart Apps & Verify",
                        hasPending ? HomeUiState.formatPendingCardSummary(
                                pending.packagesToForceStop.size(), pending.needsSystemUiRestart)
                                : "Apply changes and verify One UI 10 & AI 20271 in Spoof Check",
                        hasPending ? "Pending" : (activeNow ? "Verified" : "Step 3"),
                        hasPending ? R.color.oneui_warning : (activeNow ? R.color.oneui_success : R.color.oneui_primary),
                        hasPending ? R.color.oneui_warning_container : (activeNow ? R.color.oneui_success_container : R.color.oneui_surface_variant),
                        () -> host.navigateToSubPage(new FullToolsSubFragments.RestartVerifyFragment(),
                                "Restart & Verify", "Pending restarts & Spoof Check"),
                        true);

                frag.addQuickRow(setupCard,
                        R.drawable.ic_oui_tips,
                        "3-Step Guide & 6-Step Tour",
                        "Open the step-by-step walkthrough or Auto-detect & apply",
                        null, 0, 0,
                        () -> host.navigateToSubPage(new FullToolsSubFragments.WalkthroughFragment(),
                                "Guided setup", "3-step walkthrough"),
                        false);
            }
        }

        // 4. Contextual Advisories (Galaxy Labs overlap, sep_lite, risky presets, etc.)
        LinearLayout tipsContainer = rootView.findViewById(R.id.home_tips_container);
        tipsContainer.removeAllViews();
        List<CompatChecker.DiagnosticTip> allTips = host.getDiagnosticTips();
        List<CompatChecker.DiagnosticTip> shownTips = new ArrayList<>();
        for (CompatChecker.DiagnosticTip tip : allTips) {
            if ("error".equals(tip.severity)) continue;
            // Intentional module-off is already explained cleanly in the hero card
            if (uiState.mode == HomeUiState.Mode.PAUSED_BY_USER
                    && tip.title != null && tip.title.contains("paused")) {
                continue;
            }
            shownTips.add(tip);
        }
        if (shownTips.isEmpty()) {
            tipsContainer.setVisibility(View.GONE);
        } else {
            tipsContainer.setVisibility(View.VISIBLE);
            for (CompatChecker.DiagnosticTip tip : shownTips) {
                tipsContainer.addView(buildAdvisoryCard(frag, host, device, tip));
            }
        }

        // 5. Quick Access Card
        SeslLinearLayoutCompat quickCard = rootView.findViewById(R.id.home_quick_card);
        quickCard.removeAllViews();

        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_download,
                "Download Modules & Tools",
                dlOverview.homeSummary(),
                dlOverview.missingCount == 0 ? "Ready" : (dlOverview.missingCount + " missing"),
                dlOverview.missingCount == 0 ? R.color.oneui_success : R.color.oneui_primary,
                dlOverview.missingCount == 0 ? R.color.oneui_success_container : R.color.oneui_surface_variant,
                () -> host.navigateToSubPage(new FullToolsSubFragments.SetupDownloadsFragment(),
                        "Download Modules & Tools", "Official HTTPS links only"),
                true);

        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_apps,
                "Managed apps",
                finalInstalledScope + " apps selected",
                null, 0, 0,
                () -> host.navigateToSubPage(new ScopeChecklistFragment(),
                        "Managed Apps", finalInstalledScope + " installed apps"),
                true);

        boolean anyPending = pending != null && pending.hasActions();
        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_restart,
                "Restart & Verify",
                anyPending
                        ? HomeUiState.formatPendingBarLabel(pending.packagesToForceStop.size(), pending.needsSystemUiRestart)
                        : "Check changes or restart apps",
                anyPending ? "Pending" : null,
                anyPending ? R.color.oneui_warning : 0,
                anyPending ? R.color.oneui_warning_container : 0,
                () -> host.navigateToSubPage(new FullToolsSubFragments.RestartVerifyFragment(),
                        "Restart & Verify", "Restarts, Spoof Check & setup"),
                true);

        boolean hasGeminiKey = CollectionsKeyStore.hasApiKey(ctx, CollectionsKeyStore.PROVIDER_GEMINI);
        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_message_chat,
                "Gemini setup helper",
                hasGeminiKey ? "Get help with setup"
                        : "Setup tips and troubleshooting",
                null, 0, 0,
                () -> host.navigateToSubPage(new SetupHelpFragment(),
                        "Gemini setup helper", "AI-guided setup & troubleshooting"),
                false);
    }

    private static void styleBadge(Context ctx, TextView badge, String text, int fgRes, int bgRes) {
        badge.setText(text);
        int bg = ContextCompat.getColor(ctx, bgRes);
        int fg = (fgRes == R.color.oneui_primary)
                ? SeslDesignHelper.ensureReadableTextColor(
                        SeslDesignHelper.accentColor(ctx), bg,
                        ContextCompat.getColor(ctx, R.color.oneui_text_primary))
                : ContextCompat.getColor(ctx, fgRes);
        badge.setTextColor(fg);
        badge.setBackgroundTintList(ColorStateList.valueOf(bg));
    }

    // Keep recovery actions and safety warnings visible. Extra diagnostics open in place.
    static boolean collapseAdvisory(CompatChecker.DiagnosticTip tip) {
        return "info".equals(tip.severity) && tip.actionId == null && tip.title != null
                && !tip.title.contains("sep_lite") && tip.detail != null && !tip.detail.isEmpty();
    }

    static void bindDisclosure(View row, CompatChecker.DiagnosticTip tip) {
        TextView title = row.findViewById(R.id.row_title);
        TextView body = row.findViewById(R.id.row_subtitle);
        View arrow = row.findViewById(R.id.row_chevron);
        boolean placeholder = "Gemini Understander is stub-only".equals(tip.title);
        title.setText(placeholder ? "Gemini Understander unavailable" : tip.title);
        body.setText(placeholder ? "Only a placeholder is installed. Changing the phone model won’t enable it." : tip.detail);
        body.setVisibility(View.GONE);
        float down = row.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? -90f : 90f;
        arrow.setRotation(down);
        arrow.setVisibility(View.VISIBLE);
        int side = SeslDesignHelper.dp(row.getContext(), 18);
        int vPad = SeslDesignHelper.dp(row.getContext(), 12);
        row.setPaddingRelative(side, vPad, side, vPad);
        row.setMinimumHeight(SeslDesignHelper.dp(row.getContext(), 52));
        row.setStateDescription("Collapsed");
        row.setOnClickListener(v -> {
            boolean expand = body.getVisibility() != View.VISIBLE;
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            body.setVisibility(expand ? View.VISIBLE : View.GONE);
            v.setStateDescription(expand ? "Expanded" : "Collapsed");
            arrow.animate().cancel();
            float target = expand ? -down : down;
            if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
                arrow.animate().rotation(target).setDuration(170L).start();
            } else {
                arrow.setRotation(target);
            }
        });
    }

    private static View buildAdvisoryCard(final HomeFragment frag, final SettingsHost host,
                                          @Nullable final CompatChecker.DeviceSnapshot device,
                                          final CompatChecker.DiagnosticTip tip) {
        final Context ctx = frag.requireContext();
        float d = frag.getResources().getDisplayMetrics().density;
        int mH = Math.round(10f * d);
        int mB = Math.round(12f * d);
        int pH = Math.round(20f * d);
        int pV = Math.round(16f * d);

        boolean isGalaxyLabs = tip.title != null && tip.title.toLowerCase(java.util.Locale.ROOT).contains("galaxy labs");

        SeslLinearLayoutCompat card = new SeslLinearLayoutCompat(ctx);
        card.setOrientation(androidx.appcompat.widget.LinearLayoutCompat.VERTICAL);
        boolean isWarn = !isGalaxyLabs && "warn".equals(tip.severity);
        card.setBackgroundResource(R.drawable.sesl_sub_card_bg);
        card.setClipToOutline(true);
        if (isWarn) {
            card.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    ContextCompat.getColor(ctx, R.color.oneui_warning_container)));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(mH, 0, mH, mB);
        card.setLayoutParams(lp);

        if (isGalaxyLabs) {
            final String glVer = (device != null && device.galaxyLabsVer != null) ? device.galaxyLabsVer : "installed";
            View compactRow = LayoutInflater.from(ctx).inflate(R.layout.item_sesl_list_row, card, false);
            float density = ctx.getResources().getDisplayMetrics().density;
            compactRow.setMinimumHeight(Math.round(48 * density));
            compactRow.setPaddingRelative(Math.round(18*density),Math.round(6*density),
                    Math.round(18*density),Math.round(6*density));
            android.widget.ImageView ivIcon = compactRow.findViewById(R.id.row_icon);
            TextView tvTitle = compactRow.findViewById(R.id.row_title);
            TextView tvSub = compactRow.findViewById(R.id.row_subtitle);
            android.widget.ImageView ivChevron = compactRow.findViewById(R.id.row_chevron);
            if (ivIcon != null) {
                ivIcon.setVisibility(View.VISIBLE);
                ivIcon.setImageDrawable(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_info_outline, R.color.oneui_text_secondary));
            }
            if (tvTitle != null) {
                tvTitle.setText(R.string.home_overlap_title);
                tvTitle.setTextSize(14);
                tvTitle.setTextColor(ContextCompat.getColor(ctx, R.color.oneui_text_secondary));
            }
            if (tvSub != null) {
                tvSub.setVisibility(View.GONE);
            }
            if (ivChevron != null) {
                ivChevron.setVisibility(View.VISIBLE);
            }
            compactRow.setOnClickListener(v -> {
                OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                        .setTitle(R.string.home_overlap_title)
                        .setMessage("Detected package: com.eddie.galaxylabs (v" + glVer + ")\n\n"
                                + ctx.getString(R.string.home_overlap_body) + "\n\n"
                                + "Having both modules installed does not confirm a conflict on its own.")
                        .setPositiveButton(R.string.home_overlap_action, (dlg, w) ->
                                host.navigateToSubPage(new ScopeChecklistFragment(),
                                        "Managed apps", "Review managed apps"))
                        .setNeutralButton("Open Vector / LSPosed", (dlg, w) -> host.openXposedManager())
                        .setNegativeButton("Close", null));
            });
            card.addView(compactRow);
            return card;
        }

        if (collapseAdvisory(tip)) {
            View row = LayoutInflater.from(ctx).inflate(R.layout.item_sesl_list_row, card, false);
            bindDisclosure(row, tip);
            card.addView(row);
            return card;
        }

        card.setPadding(pH, pV, pH, pV);
        TextView title = new androidx.appcompat.widget.AppCompatTextView(ctx);
        title.setText(tip.title);
        title.setTextSize(15f);
        title.setTextColor(ContextCompat.getColor(ctx,
                isWarn ? R.color.oneui_warning : R.color.oneui_text_primary));
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        card.addView(title);

        TextView body = new androidx.appcompat.widget.AppCompatTextView(ctx);
        body.setText(tip.detail);
        body.setTextSize(14f);
        body.setTextColor(ContextCompat.getColor(ctx, R.color.oneui_text_primary));
        body.setPadding(0, Math.round(4f * d), 0, 0);
        card.addView(body);

        if ("fix_risky".equals(tip.actionId)) {
            AppCompatButton btn = (AppCompatButton) LayoutInflater.from(ctx)
                    .inflate(R.layout.view_sesl_btn_primary, card, false);
            SeslDesignHelper.applyPrimaryPill(btn);
            btn.setText("Switch off risky presets");
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            blp.topMargin = Math.round(12f * d);
            btn.setOnClickListener(v -> {
                OneUiHaptics.play(v, OneUiHaptics.Effect.CONFIRM);
                host.switchOffRiskyPresets();
            });
            card.addView(btn, blp);
        } else if (tip.title != null && tip.title.contains("sep_lite")) {
            AppCompatButton btn = (AppCompatButton) LayoutInflater.from(ctx)
                    .inflate(R.layout.view_sesl_btn_secondary, card, false);
            SeslDesignHelper.applySecondaryPill(btn);
            btn.setText("Open Live Galaxy AI XML Patcher");
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            blp.topMargin = Math.round(12f * d);
            btn.setOnClickListener(v -> {
                OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                host.navigateToSubPage(new AiXmlPatchSubFragment(),
                        "Live AI XML Patcher", FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() + " safe tags \u00b7 zero reboot");
            });
            card.addView(btn, blp);
        }
        return card;
    }

    static void addReviewLinks(ToolsPrefsFragment frag, PreferenceCategory links, SettingsHost host) {
        frag.addNavigationPref(links, R.drawable.ic_oui_apps_outline, frag.getString(R.string.tour_my),
                frag.getString(R.string.tour_my_s), null, () -> FeatureWorkspace.open(host));
        frag.addNavigationPref(links, R.drawable.ic_oui_info_outline, frag.getString(R.string.tour_news),
                frag.getString(R.string.tour_news_s), null, () -> WhatsNew.replay((SettingsActivity)frag.requireActivity()));
    }

    static void buildToolsPreferences(@NonNull final ToolsPrefsFragment frag,
                                      @NonNull PreferenceScreen screen,
                                      @NonNull final SettingsHost h) {
        final Context ctx = frag.requireContext();
        final SharedPreferences prefs = h.getSpoofPrefs();
        final String ver = h.installedVersionName();

        // 1. Backup & Reset
        PreferenceCategory backupCat = frag.addCategory(screen, SETTINGS_BACKUP);
        frag.addBackupAndResetInto(backupCat, h);

        // 2. Logs & Diagnostics
        PreferenceCategory logsCat = frag.addCategory(screen, SETTINGS_LOGS);
        frag.addNavigationPref(logsCat,
                R.drawable.ic_oui_report,
                "Diagnostics & bug report",
                "Privacy-sanitised report with optional root probe",
                null,
                h::runBugReport);
        frag.addNavigationPref(logsCat,
                R.drawable.ic_oui_document_outline,
                "Module logs",
                "View recent activity and errors",
                null,
                () -> h.navigateToSubPage(new LiveLogsFragment(),
                        "Module logs", "Structured and raw logs"));
        frag.addSwitchPref(logsCat,
                R.drawable.ic_oui_list,
                "Detailed logging",
                "Records concise hook summaries for Module logs and logcat",
                prefs.getBoolean(Config.K_VERBOSE, Config.D_VERBOSE),
                true,
                checked -> prefs.edit().putBoolean(Config.K_VERBOSE, checked).commit());
        frag.addNavigationPref(logsCat,
                R.drawable.ic_oui_security_outline,
                "Verify module",
                "Check live One UI 10, AI 20271 & hook status in :spoofcheck",
                null,
                () -> frag.startActivity(new Intent(ctx, SpoofTestActivity.class)));
        frag.addActionPref(logsCat,
                R.drawable.ic_oui_restart,
                "Restart managed apps",
                "Force-stop active target apps and reload System UI if needed",
                null,
                () -> h.promptRestartAllOrPending(true));

        // 3. Appearance & Haptics
        PreferenceCategory lookCat = frag.addCategory(screen, SETTINGS_APPEARANCE);
        frag.addHapticsPreferencesInto(lookCat, prefs);
        if (NewYearFireworks.inSeason()) {
            frag.addSwitchPref(lookCat,
                    R.drawable.ic_oui_star_outline,
                    ctx.getString(R.string.fireworks_title),
                    ctx.getString(R.string.fireworks_summary),
                    NewYearFireworks.enabled(ctx),
                    true,
                    checked -> {
                        if (ctx instanceof SettingsActivity) {
                            NewYearFireworks.setEnabled((SettingsActivity) ctx, checked);
                        }
                    });
        }
        frag.addSwitchPref(lookCat,
                R.drawable.ic_season_flake,
                ctx.getString(R.string.snow_title),
                ctx.getString(R.string.snow_summary),
                DecemberSnow.enabled(ctx),
                true,
                checked -> {
                    if (ctx instanceof SettingsActivity) {
                        SettingsActivity sa = (SettingsActivity) ctx;
                        DecemberSnow.setEnabled(sa, checked);
                        if (checked) sa.startLaunchSnow(false);
                        sa.invalidateOptionsMenu();
                    }
                });
        frag.addSwitchPref(lookCat,
                R.drawable.ic_oui_edge_light,
                "Galaxy AI edge glow",
                "Subtle bezel animation on launch and major setup actions",
                prefs.getBoolean(Config.K_EDGE_GLOW, Config.D_EDGE_GLOW),
                true,
                checked -> prefs.edit().putBoolean(Config.K_EDGE_GLOW, checked).commit());
        frag.addActionPref(lookCat,
                R.drawable.ic_oui_star_outline,
                ctx.getString(R.string.ui_preview_glow),
                null,
                null,
                h::previewEdgeGlow);

        // 4. Updates & Privacy
        PreferenceCategory updCat = frag.addCategory(screen, SETTINGS_UPDATES);
        String updSum = h.getUpdateStatusText() != null
                ? h.getUpdateStatusText()
                : ("Installed v" + ver);
        Preference updPref = frag.addActionPref(updCat,
                R.drawable.ic_oui_sync,
                h.isUpdateChecking() ? "Checking GitHub Releases..." : "Check for updates",
                updSum,
                null,
                h::runUpdateCheck);
        if (h.getUpdateStatusText() != null && h.getUpdateStatusText().startsWith("Update available")) {
            updPref.setDotVisibility(true);
        }
        if (ctx instanceof SettingsActivity) {
            SettingsActivity activity = (SettingsActivity) ctx;
            frag.addSwitchPref(updCat, R.drawable.ic_oui_download_circle_outline,
                    ctx.getString(R.string.alert_title), ReleaseAlertJob.summary(ctx),
                    ReleaseAlertJob.enabled(ctx), true, checked -> ReleaseAlertJob.change(activity, checked));
        }
        frag.addCrashReportInto(updCat, prefs, h);

        // 5. About & Credits
        PreferenceCategory aboutCat = frag.addCategory(screen, SETTINGS_ABOUT);
        frag.addValuePref(aboutCat, R.drawable.ic_oui_info_outline,
                "Version",
                Config.IS_PREVIEW ? "Preview test installation" : "OneUi Pro Full edition",
                "v" + ver, null);
        frag.addNavigationPref(aboutCat,
                R.drawable.ic_oui_download_circle_outline,
                "GitHub Releases",
                "Signed Full APKs, release notes and SHA-256 checksums",
                null,
                () -> h.openUrl(Config.URL_RELEASES));
        Preference coffee = frag.addNavigationPref(aboutCat, 0,
                "Buy Me a Coffee",
                "Optional support for Chris at FrankOneDigital. Opens in your browser.",
                null, () -> h.openUrl(CoffeePrompt.URL));
        applyCoffeeBadge(coffee);
        frag.addNavigationPref(aboutCat,
                R.drawable.ic_oui_info_outline,
                "About OneUi Pro",
                "Device & module details, open-source credits and privacy links",
                null,
                () -> h.navigateToSubPage(new ToolsSubFragments.AboutFragment(),
                        "About OneUi Pro", "Version " + ver));
        frag.addNavigationPref(aboutCat,
                R.drawable.ic_oui_labs_outline,
                "Open-source credits",
                "Samsung One UI 9 (SESL9), Google LiteRT-LM & Gemma 4 (Apache 2.0)",
                null,
                () -> h.navigateToSubPage(new ToolsSubFragments.AboutFragment(),
                        "Open-source credits", "Version " + ver));
    }

    static void buildAboutPreferences(@NonNull final ToolsSubFragments.AboutFragment frag,
                                      @NonNull PreferenceScreen screen,
                                      @NonNull final SettingsHost h) {
        SharedPreferences prefs = h.getSpoofPrefs();
        CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
        String ver = h.installedVersionName();

        PreferenceCategory verCat = frag.addCategory(screen, "OneUi Pro");
        frag.addValuePref(verCat, 0, "Version", "SESL9 One UI 9.5 Full edition", "v" + ver, null);
        frag.addValuePref(verCat, 0, "Developer", null, "FrankOneDigital", null);

        PreferenceCategory statCat = frag.addCategory(screen, "Device & module status");
        frag.addValuePref(statCat, 0, "Device", Build.MODEL, SeslDesignHelper.friendlyCurrentDeviceName(), null);
        frag.addValuePref(statCat, 0, "Device software", "SDK " + Build.VERSION.SDK_INT, formatDeviceSoftwareFull(device), null);
        boolean spoofAiActive = prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED)
                && prefs.getBoolean(Config.K_AI_VERSION_ON, Config.D_AI_VERSION_ON);
        int oneUiTarget = prefs.getInt(Config.K_ONEUI, Config.D_ONEUI);
        int spoofAiVal = prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION);
        frag.addValuePref(statCat, 0, "Target software",
                spoofAiActive ? "Active in scoped apps" : "AI spoof paused",
                "One UI " + Config.pretty(oneUiTarget) + " \u00b7 AI " + spoofAiVal, null);

        boolean incFsBlocked = !h.isModuleHookActive() && device != null && device.apkOnIncrementalFs;
        frag.addValuePref(statCat, 0, "Xposed hook", null,
                h.isModuleHookActive() ? "Active" : (incFsBlocked ? "IncFS blocked" : "Inactive"),
                h.isModuleHookActive() ? R.color.oneui_success
                        : (incFsBlocked ? R.color.oneui_error : R.color.oneui_warning));

        frag.addValuePref(statCat, 0, "Settings sharing", "xposedsharedprefs",
                h.isWorldReadable() ? "Available" : "Unavailable",
                h.isWorldReadable() ? R.color.oneui_success : R.color.oneui_warning);

        ContributorLinks.addTo(frag, screen, h);

        PreferenceCategory creditsCat = frag.addCategory(screen, "Open-source credits");
        frag.addNavigationPref(creditsCat, 0,
                "Samsung One UI 9 UI (SESL9)",
                "tribalfs/sesl-androidx and sesl-material-components-android",
                null,
                () -> h.openUrl("https://github.com/tribalfs/sesl-androidx"));
        frag.addNavigationPref(creditsCat, 0,
                "On-device AI (LiteRT-LM & Gemma 4)",
                "Google AI Edge LiteRT-LM and Gemma 4 E2B (Apache 2.0)",
                null,
                () -> h.openUrl(Config.URL_GEMMA_MODEL));
        frag.addNavigationPref(creditsCat, 0,
                "Source code & releases",
                "View source code and releases on GitHub",
                null,
                () -> h.openUrl(Config.URL_REPO));

        PreferenceCategory commCat = frag.addCategory(screen, "Privacy & community");
        frag.addNavigationPref(commCat, 0,
                "Privacy Policy",
                Config.URL_PRIVACY_POLICY,
                null,
                () -> h.openUrl(Config.URL_PRIVACY_POLICY));
        Preference support = frag.addNavigationPref(commCat, 0,
                "Buy Me a Coffee",
                "Optional support for Chris at FrankOneDigital",
                null,
                () -> h.openUrl(CoffeePrompt.URL));
        applyCoffeeBadge(support);
        frag.addNavigationPref(commCat, 0,
                "Follow @frankonedigital on X",
                "Release announcements and One UI tips",
                null,
                () -> h.openUrl(Config.URL_X_PROFILE));
        frag.addNavigationPref(commCat, 0,
                "FrankOneDigital.com",
                "Guides, downloads, and projects",
                null,
                () -> h.openUrl(Config.URL_WEBSITE));
    }

    // Navigation preferences normally tint symbols. Keep the branded cup in its own colours.
    static void applyCoffeeBadge(@NonNull Preference row) {
        row.setIconSpaceReserved(true);
        row.setIcon(R.drawable.ic_coffee_badge);
    }

    static void openSetupDownloads(@NonNull SettingsHost host) {
        host.navigateToSubPage(new FullToolsSubFragments.SetupDownloadsFragment(),
                "Setup & downloads", "Official links and fixes");
    }

    static void startSpoofCheck(@NonNull Context ctx) {
        ctx.startActivity(new Intent(ctx, SpoofTestActivity.class));
    }

    static void openAiXmlPatcher(@NonNull SettingsHost host) {
        host.navigateToSubPage(new AiXmlPatchSubFragment(),
                "Live AI XML Patcher", FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() + " safe tags \u00b7 zero reboot");
    }

    static void openTorchFix(@NonNull SettingsHost host) {
        host.navigateToSubPage(new TorchFixSubFragment(),
                "Built-in Torch Fix", "Camera flashlight fix");
    }
}
