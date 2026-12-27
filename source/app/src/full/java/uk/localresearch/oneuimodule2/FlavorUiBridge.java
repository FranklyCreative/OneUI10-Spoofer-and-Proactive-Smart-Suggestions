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
    static void resumeAlerts(SettingsActivity activity) {
        if (BriefReminder.OPEN.equals(activity.getIntent().getAction())) {
            activity.getIntent().setAction(null);
            activity.getWindow().getDecorView().post(() -> {
                if (!activity.isFinishing() && !activity.isDestroyed()) BriefPage.open(activity);
            });
            return;
        }
        if (WhatsNew.showIfUpdated(activity)) return;
        if (WelcomeTour.showIfNew(activity) || ReleaseAlertJob.resume(activity)) return;
        if (activity.isColdStartOffer() && !activity.isInSubPage() && !CrashReporter.hasPendingCrash(activity)) {
            CoffeePrompt.showOnStartupIfEligible(activity);
        }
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
    private static final String TAG_CUSTOMISE = "tab_customise";
    private static final String TAG_TOOLS = "tab_tools";
    private static final Set<String> TOP_TAB_TAGS = new HashSet<>(
            Arrays.asList(TAG_HOME, TAG_SYSTEM, TAG_CUSTOMISE, TAG_TOOLS));

    private FlavorUiBridge() {}

    static boolean isTopTabId(int id) {
        return id == R.id.nav_home
                || id == R.id.nav_system || id == R.id.nav_customise || id == R.id.nav_tools;
    }

    static String tagForTab(int navId) {
        if (navId == R.id.nav_customise) return TAG_CUSTOMISE;
        if (navId == R.id.nav_system) return TAG_SYSTEM;
        if (navId == R.id.nav_tools) return TAG_TOOLS;
        return TAG_HOME;
    }

    static Set<String> topTabTags() {
        return TOP_TAB_TAGS;
    }

    static Fragment createTabFragment(int navId) {
        if (navId == R.id.nav_customise) return new CustomisationFragment();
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
        if (navId == R.id.nav_customise) return ctx.getString(R.string.customise_title);
        if (navId == R.id.nav_system) return ctx.getString(R.string.features_tab);
        if (navId == R.id.nav_tools) return ctx.getString(R.string.settings_tab);
        return ctx.getString(R.string.dest_home);
    }

    static String buildTabSubtitle(Context ctx, int navId, SharedPreferences prefs,
                                   CompatChecker.DeviceSnapshot device,
                                   boolean worldReadable, boolean moduleActive) {
        if (navId == R.id.nav_customise) return ctx.getString(R.string.customise_summary);
        if (navId == R.id.nav_system) {
            return buildFeaturesSubtitle();
        }
        if (navId == R.id.nav_tools) {
            return "Backup, logs, appearance, privacy & about";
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
                || prefs.getBoolean(BetaSupport.CINEMA, false)) n++;
        if (prefs.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST)
                || isPreset(prefs, "health_assist")) n++;
        if (prefs.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE)
                || prefs.getBoolean(Config.K_WEATHER_PDE, Config.D_WEATHER_PDE)
                || isPreset(prefs, "now_suite")) n++;
        if (isPreset(prefs, "galaxy_ai_more")
                || prefs.getBoolean(Config.K_CALL_RECORDING_OTHER_APPS, Config.D_CALL_RECORDING_OTHER_APPS)
                || prefs.getBoolean(Config.K_BROWSER_DEV_MENU, Config.D_BROWSER_DEV_MENU)) n++;
        return n;
    }

    static String buildGalaxyAiSubtitle(SharedPreferences prefs) {
        int count = countEnabledGalaxyAiSuites(prefs);
        boolean enabled = prefs != null && prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED);
        if (!enabled) {
            return "Hooks off \u00b7 " + count + " of 7 suites configured";
        }
        return count + " of 7 suites enabled";
    }

    private static String buildFeaturesSubtitle() {
        int activePatches = 0;
        FloatingFeaturePatchHelper.PatchStatus ff = FloatingFeaturePatchHelper.probeReadOnly();
        if (ff.aiPatched || ff.bindMounted) activePatches++;
        TorchFixHelper.TorchStatus ts = TorchFixHelper.probeReadOnly();
        if (ts.flagPresent || ts.bindMounted) activePatches++;
        if (activePatches == 1) return "Samsung apps, glows & 1 live patch";
        if (activePatches > 1) return "Samsung apps, glows & " + activePatches + " live patches";
        return "Samsung apps, glows & system patches";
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
        if (search != null) search.setShowAsAction(slots >= 1
                ? MenuItem.SHOW_AS_ACTION_ALWAYS : MenuItem.SHOW_AS_ACTION_NEVER);
        MenuItem coffeeItem = menu.findItem(R.id.action_buy_me_coffee);
        if (coffeeItem != null) {
            coffeeItem.setShowAsAction(slots >= 2
                    ? MenuItem.SHOW_AS_ACTION_ALWAYS : MenuItem.SHOW_AS_ACTION_NEVER);
            coffeeItem.setVisible(true);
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
                    return;
                } catch (Throwable ignored) {}
            }
        }
        act.showToast(act.getString(R.string.ui_vector_or_lsposed_app_was_not_found));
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

    static String scopeSummary(boolean activeHere, boolean readable, boolean enabled, int installed) {
        if (!activeHere) return "Enable " + (Config.IS_PREVIEW ? "OneUi Pro Preview" : "OneUi Pro")
                + " in Vector or LSPosed. Include this app in the scope.";
        if (!readable) return "Module loaded here. Review settings sharing before checking app scope.";
        if (!enabled) return "Module loaded here. Turn on Module hooks on Home to use it in other apps.";
        return "Active in this app. Review scope for " + installed
                + (installed == 1 ? " installed app." : " installed apps.");
    }

    private static String localizedScope(Context ctx, boolean active, boolean readable, boolean enabled, int count) {
        if (!active) return ctx.getString(R.string.home_scope_activate, ctx.getString(R.string.app_label));
        if (!readable) return ctx.getString(R.string.home_scope_share);
        if (!enabled) return ctx.getString(R.string.home_scope_enable);
        if (count == 1 && "en".equals(ctx.getResources().getConfiguration().getLocales().get(0).getLanguage())) {
            return scopeSummary(true, true, true, count);
        }
        return ctx.getString(R.string.home_scope_review, count);
    }

    static void bindHomeFragment(final HomeFragment frag, final View rootView, final SettingsHost host) {
        rootView.findViewById(R.id.galaxy_reviews).setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            host.openUrl("https://frankonedigital.com/reviews");
        });
        final Context ctx = frag.requireContext();
        final SharedPreferences prefs = host.getSpoofPrefs();
        final CompatChecker.DeviceSnapshot device = host.getDeviceSnapshot();
        final CompatChecker.DeviceSummary summary = CompatChecker.summarizeForDevice(device);
        final RestartHelper.RestartPlan pending = host.getPendingRestartPlan();

        boolean enabled = prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED);
        boolean setupDone = isSetupCompleted(prefs);
        boolean activeHere = host.isModuleHookActive();
        boolean readable = host.isWorldReadable();
        boolean incFs = device != null && device.apkOnIncrementalFs;
        HomeUiState.Snapshot uiState = HomeUiState.resolve(
                activeHere,
                readable,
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
                headline.setText(rootView.getContext().getString(R.string.ui_reinstall_required_for_vector));
                detail.setText(rootView.getContext().getString(R.string.ui_this_app_was_installed_in_incremental_mode));
                final String adbCmd = "adb install --no-incremental -r oneuimodule2-v" + host.installedVersionName() + ".apk";
                heroActions.setVisibility(View.VISIBLE);
                btnPrimary.setVisibility(View.VISIBLE);
                btnPrimary.setText(R.string.home_cta_view_reinstall);
                SeslDesignHelper.applyDangerPill(btnPrimary);
                btnPrimary.setOnClickListener(v -> {
                    OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                    host.showMonospaceDialog(
                            rootView.getContext().getString(R.string.ui_reinstall_without_incremental_mode),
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
                headline.setText(activeHere ? rootView.getContext().getString(R.string.ui_settings_sharing_is_unavailable) : rootView.getContext().getString(R.string.ui_module_hooks_are_inactive));
                detail.setText(activeHere ? R.string.home_manager_active : R.string.home_manager_inactive);
                String mgrLabel = (host.safeLaunchIntent("org.matrix.vector.manager") != null
                        || host.safeLaunchIntent("org.lsposed.vector") != null) ? ctx.getString(R.string.scope_open)
                        : (host.safeLaunchIntent("org.lsposed.manager") != null
                                || host.safeLaunchIntent("io.github.jingmatrix.lsposed") != null)
                                ? ctx.getString(R.string.home_open_lsposed) : ctx.getString(R.string.home_open_xposed);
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
                detail.setText(rootView.getContext().getString(R.string.ui_configure_safe_galaxy_ai_features_tailored_to));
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
                        : ctx.getString(R.string.home_ready_on, formatDeviceSoftwareShort(device)));
                int suitesOn = countEnabledGalaxyAiSuites(prefs);
                detail.setText(ctx.getString(finalInstalledScope == 1 ? R.string.home_suites_single : R.string.home_suites,
                        suitesOn, finalInstalledScope));
                heroActions.setVisibility(View.GONE);
                compatDivider.setVisibility(View.VISIBLE);
                compatRow.setVisibility(View.VISIBLE);
                break;
        }

        int pad = Math.round(8 * ctx.getResources().getDisplayMetrics().density);
        btnPrimary.setPaddingRelative(pad,btnPrimary.getPaddingTop(),pad,btnPrimary.getPaddingBottom());
        btnSecondary.setPaddingRelative(pad,btnSecondary.getPaddingTop(),pad,btnSecondary.getPaddingBottom());
        if (scopeCountView != null) {
            scopeCountView.setText(ctx.getString(R.string.home_group_count, summary.availableCount));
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
            btnReview.setText(R.string.home_cta_review_apply);
            btnReview.setOnClickListener(v -> {
                OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                host.openPendingRestartSheet();
            });
            if (btnReviewApps != null) {
                SeslDesignHelper.applySecondaryPill(btnReviewApps);
                btnReviewApps.setOnClickListener(v -> {
                    OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                    GalaxyCheckFragment.open(host);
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
                    activeHere, readable, enabled, frag.isSetupChecklistExpanded());
            if (collapsed) {
                frag.addQuickRow(setupCard,
                        R.drawable.ic_oui_checkbox_checked_outline,
                        "Module active \u00b7 Tap to review",
                        "Review app scope and run the built-in check",
                        "Active", R.color.oneui_success, R.color.oneui_success_container,
                        frag::toggleSetupChecklistExpanded,
                        false);
            } else {
                boolean activeNow = activeHere && readable && enabled;
                if (activeNow) {
                    frag.addQuickRow(setupCard,
                            R.drawable.ic_oui_checkbox_checked_outline,
                            "Module active \u00b7 Tap to collapse",
                            "Active in OneUi Pro. Check each app in your manager.",
                            "Hide", R.color.oneui_text_secondary, R.color.oneui_surface_variant,
                            frag::toggleSetupChecklistExpanded,
                            true);
                }
                boolean step1Done = dlOverview.managersInstalled();
                frag.addQuickRow(setupCard,
                        R.drawable.ic_oui_security_outline,
                        "1. Root & Hook Manager",
                        dlOverview.managerSummary(),
                        step1Done ? "Installed" : "Review",
                        step1Done ? R.color.oneui_success : R.color.oneui_warning,
                        step1Done ? R.color.oneui_success_container : R.color.oneui_warning_container,
                        () -> host.navigateToSubPage(new FullToolsSubFragments.SetupDownloadsFragment(),
                                "Download Modules & Tools", "Official HTTPS links only"),
                        true);

                frag.addQuickRow(setupCard,
                        R.drawable.ic_oui_checkbox_checked_outline,
                        "2. Enable & Tick Scope",
                        localizedScope(ctx, activeHere, readable, enabled, finalInstalledScope),
                        activeNow ? "Review" : "Step 2",
                        activeNow ? R.color.oneui_primary : R.color.oneui_warning,
                        activeNow ? R.color.oneui_surface_variant : R.color.oneui_warning_container,
                        () -> host.navigateToSubPage(new ScopeChecklistFragment(),
                                "Managed Apps", ctx.getString(R.string.home_installed_count, finalInstalledScope)),
                        true);

                boolean hasPending = pending != null && pending.hasActions();
                frag.addQuickRow(setupCard,
                        R.drawable.ic_oui_restart,
                        "3. Restart Apps & Verify",
                        hasPending ? HomeUiState.formatPendingCardSummary(
                                pending.packagesToForceStop.size(), pending.needsSystemUiRestart)
                                : "Apply changes and verify One UI 10 & AI 20271 in Spoof Check",
                        hasPending ? "Pending" : (activeNow ? "Check" : "Step 3"),
                        hasPending ? R.color.oneui_warning : R.color.oneui_primary,
                        hasPending ? R.color.oneui_warning_container : R.color.oneui_surface_variant,
                        () -> host.navigateToSubPage(new FullToolsSubFragments.RestartVerifyFragment(),
                                "Restart & Verify", "Pending restarts & Spoof Check"),
                        true);

                frag.addQuickRow(setupCard,
                        R.drawable.ic_oui_help,
                        "3-Step Guide & 6-Step Tour",
                        "Open the step-by-step walkthrough or Auto-detect & apply",
                        null, 0, 0,
                        () -> host.navigateToSubPage(new FullToolsSubFragments.WalkthroughFragment(),
                                "Guided setup", "3-step walkthrough"),
                        false);
            }
        }

        // Keep long diagnostics in the local review, before offering any provider help.
        rootView.findViewById(R.id.home_tips_container).setVisibility(View.GONE);
        TextView count = rootView.findViewById(R.id.home_check_count);
        int issues = GalaxyCheckFragment.attentionCount(host);
        count.setText(issues == 0 ? "" : ctx.getString(R.string.home_review_count, issues));
        rootView.findViewById(R.id.home_check_row).setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            GalaxyCheckFragment.open(host);
        });

        // 5. Quick Access Card
        SeslLinearLayoutCompat quickCard = rootView.findViewById(R.id.home_quick_card);
        quickCard.removeAllViews();
        GalaxyCheckFragment.addFavourites(frag,quickCard,host);

        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_download_circle_outline,
                "Download Modules & Tools",
                dlOverview.homeSummary(),
                dlOverview.missingCount == 0 ? "Ready" : (dlOverview.missingCount + " missing"),
                dlOverview.missingCount == 0 ? R.color.oneui_success : R.color.oneui_primary,
                dlOverview.missingCount == 0 ? R.color.oneui_success_container : R.color.oneui_surface_variant,
                () -> host.navigateToSubPage(new FullToolsSubFragments.SetupDownloadsFragment(),
                        "Download Modules & Tools", "Official HTTPS links only"),
                true);

        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_checkbox_checked_outline,
                "Managed Apps (Scope Checklist)",
                finalInstalledScope == 1 ? "1 installed app matches your current switches" :
                        finalInstalledScope + " installed apps match your current switches",
                null, 0, 0,
                () -> host.navigateToSubPage(new ScopeChecklistFragment(),
                        "Managed Apps", finalInstalledScope + " installed apps"),
                true);

        boolean anyPending = pending != null && pending.hasActions();
        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_security_outline,
                "Restart & Verify",
                anyPending
                        ? HomeUiState.formatPendingBarLabel(pending.packagesToForceStop.size(), pending.needsSystemUiRestart)
                        : "Pending restarts, Built-in Spoof Check & Auto-setup",
                anyPending ? "Pending" : null,
                anyPending ? R.color.oneui_warning : 0,
                anyPending ? R.color.oneui_warning_container : 0,
                () -> host.navigateToSubPage(new FullToolsSubFragments.RestartVerifyFragment(),
                        "Restart & Verify", "Restarts, Spoof Check & setup"),
                true);

        frag.addQuickRow(quickCard, R.drawable.ic_oui_help, "Setup help",
                "Check locally before asking Gemini", null, 0, 0,
                () -> host.navigateToSubPage(new SetupHelpFragment(),
                        "Setup help", "Local checks and optional AI guidance"), false);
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
        frag.addSwitchPref(lookCat,
                R.drawable.ic_oui_weather_snow,
                ctx.getString(R.string.snow_title),
                DecemberSnow.summary(ctx),
                DecemberSnow.enabled(ctx),
                true,
                checked -> {
                    if (ctx instanceof SettingsActivity) {
                        SettingsActivity sa = (SettingsActivity) ctx;
                        DecemberSnow.setEnabled(sa, checked);
                        if (checked) {
                            sa.startLaunchSnow(false);
                            if (!DecemberSnow.motionAllowed(sa)) sa.showToast(DecemberSnow.summary(sa));
                        }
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
                "Preview edge glow",
                "Play the screen-edge aurora animation once",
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
                frag.getString(SupportBanner.enabled() ? R.string.coffee_banner_summary : R.string.coffee_reviews_summary),
                null, () -> CoffeePrompt.showManual((SettingsActivity) frag.requireActivity()));
        coffee.setIconSpaceReserved(true);
        coffee.setIcon(R.drawable.ic_buy_me_coffee);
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
        frag.addNavigationPref(commCat, 0,
                "Buy Me a Coffee",
                "Optional support for Chris at FrankOneDigital",
                null,
                () -> CoffeePrompt.showManual((SettingsActivity) frag.requireActivity()));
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
