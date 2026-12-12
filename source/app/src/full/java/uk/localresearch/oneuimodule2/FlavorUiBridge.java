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
 * Owns the 4-tab navigation (Home, Galaxy AI, System, Tools), root/Xposed tools,
 * GitHub OTA update checker, and full Home/About/Tools screens.
 */
final class FlavorUiBridge {

    private static final String TAG_HOME = "tab_home";
    private static final String TAG_AI = "tab_galaxy_ai";
    private static final String TAG_SYSTEM = "tab_system";
    private static final String TAG_TOOLS = "tab_tools";
    private static final Set<String> TOP_TAB_TAGS = new HashSet<>(
            Arrays.asList(TAG_HOME, TAG_AI, TAG_SYSTEM, TAG_TOOLS));

    private FlavorUiBridge() {}

    static boolean isTopTabId(int id) {
        return id == R.id.nav_home || id == R.id.nav_galaxy_ai
                || id == R.id.nav_system || id == R.id.nav_tools;
    }

    static String tagForTab(int navId) {
        if (navId == R.id.nav_galaxy_ai) return TAG_AI;
        if (navId == R.id.nav_system) return TAG_SYSTEM;
        if (navId == R.id.nav_tools) return TAG_TOOLS;
        return TAG_HOME;
    }

    static Set<String> topTabTags() {
        return TOP_TAB_TAGS;
    }

    static Fragment createTabFragment(int navId) {
        if (navId == R.id.nav_galaxy_ai) return new GalaxyAiPrefsFragment();
        if (navId == R.id.nav_system) return new SystemPrefsFragment();
        if (navId == R.id.nav_tools) return new ToolsPrefsFragment();
        return new HomeFragment();
    }

    static boolean shouldShowMasterSwitchBar(int currentTabId, boolean inSubPage) {
        return !inSubPage;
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

    static String buildMainSubtitle(Context ctx, SharedPreferences prefs,
                                    CompatChecker.DeviceSnapshot device,
                                    boolean worldReadable, boolean moduleActive) {
        boolean incFsBlocked = !moduleActive && device != null && device.apkOnIncrementalFs;
        if (incFsBlocked) {
            return "IncFS Blocked";
        }
        boolean enabled = prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED);
        boolean activeOk = moduleActive && worldReadable;
        String oneUiPart = (device != null && device.realOneUiInt > 0)
                ? ("One UI " + Config.pretty(device.realOneUiInt))
                : ("SDK " + Build.VERSION.SDK_INT);
        boolean aiOn = prefs.getBoolean(Config.K_AI_VERSION_ON, Config.D_AI_VERSION_ON);
        int aiVal = prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION);

        if (!activeOk) {
            return "Inactive \u00b7 " + oneUiPart;
        }
        if (!enabled) {
            return "Paused \u00b7 " + oneUiPart;
        }
        return "Active \u00b7 " + oneUiPart + (aiOn ? (" \u00b7 AI " + aiVal) : "");
    }

    static void prepareToolbarMenu(SettingsActivity act, Menu menu) {
        MenuItem applyItem = menu.findItem(R.id.action_apply_restart);
        if (applyItem != null) {
            RestartHelper.RestartPlan plan = act.getPendingRestartPlan();
            int count = plan.packagesToForceStop.size() + (plan.needsSystemUiRestart ? 1 : 0);
            applyItem.setTitle(count > 0 ? ("Apply & restart (" + count + ")") : act.getString(R.string.sesl_menu_apply));
        }
    }

    static boolean handleToolbarOptionsItem(SettingsActivity act, int itemId) {
        if (itemId == R.id.action_apply_restart) {
            act.promptRestartAllOrPending(false);
            return true;
        }
        if (itemId == R.id.action_bug_report) {
            act.runBugReport();
            return true;
        }
        if (itemId == R.id.action_check_updates) {
            act.runUpdateCheck();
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
        final Context ctx = frag.requireContext();
        final CompatChecker.DeviceSnapshot device = host.getDeviceSnapshot();
        final CompatChecker.DeviceSummary summary = CompatChecker.summarizeForDevice(device);

        boolean activeOk = host.isModuleHookActive() && host.isWorldReadable();
        boolean incFsBlocked = !host.isModuleHookActive() && device != null && device.apkOnIncrementalFs;

        TextView devTitle = rootView.findViewById(R.id.home_device_title);
        TextView devSub = rootView.findViewById(R.id.home_device_sub);
        TextView badge = rootView.findViewById(R.id.home_status_badge);
        TextView headline = rootView.findViewById(R.id.home_summary_headline);
        TextView detail = rootView.findViewById(R.id.home_summary_detail);
        AppCompatButton btnAuto = rootView.findViewById(R.id.btn_auto_setup);
        AppCompatButton btnApply = rootView.findViewById(R.id.btn_apply_restart);

        devTitle.setText(Build.MODEL);
        devSub.setText(summary.androidLabel);

        if (activeOk) {
            badge.setText("Active");
            badge.setTextColor(ContextCompat.getColor(ctx, R.color.oneui_success));
            badge.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(ctx, R.color.oneui_success_container)));
        } else if (incFsBlocked) {
            badge.setText("IncFS Blocked");
            badge.setTextColor(ContextCompat.getColor(ctx, R.color.oneui_error));
            badge.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(ctx, R.color.oneui_error_container)));
        } else {
            badge.setText("Inactive");
            badge.setTextColor(ContextCompat.getColor(ctx, R.color.oneui_warning));
            badge.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(ctx, R.color.oneui_warning_container)));
        }

        headline.setText(summary.headline);
        headline.setTextColor(summary.portRom
                ? ContextCompat.getColor(ctx, R.color.oneui_warning)
                : SeslDesignHelper.accentColor(ctx));
        detail.setText(summary.detail);

        btnAuto.setText("Auto-set up for my phone");
        SeslDesignHelper.applyPrimaryPill(btnAuto);
        btnAuto.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            host.runOneTapAutoSetup();
        });

        SeslDesignHelper.applySecondaryPill(btnApply);
        RestartHelper.RestartPlan pending = host.getPendingRestartPlan();
        int pendingCount = pending.packagesToForceStop.size() + (pending.needsSystemUiRestart ? 1 : 0);
        btnApply.setText(pendingCount > 0 ? ("Apply & restart (" + pendingCount + ")") : "Apply & restart");
        btnApply.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            host.promptRestartAllOrPending(false);
        });

        View incFsCard = rootView.findViewById(R.id.home_incfs_card);
        View inactiveCard = rootView.findViewById(R.id.home_inactive_card);
        if (incFsBlocked) {
            incFsCard.setVisibility(View.VISIBLE);
            inactiveCard.setVisibility(View.GONE);
            final String adbCmd = "adb install --no-incremental -r oneuimodule2-v" + host.installedVersionName() + ".apk";
            TextView incFsDetail = rootView.findViewById(R.id.home_incfs_detail);
            incFsDetail.setText("Installed via ADB Incremental Install (incremental-fs), which Vector cannot read from its isolated mount namespace. Reinstall from your file manager or over ADB:\n\n"
                    + adbCmd + "\n\nNo reboot needed.");
            View copyIncfsBtn = rootView.findViewById(R.id.btn_copy_incfs_adb);
            SeslDesignHelper.applyDangerPill(copyIncfsBtn);
            copyIncfsBtn.setOnClickListener(v -> {
                OneUiHaptics.play(v, OneUiHaptics.Effect.CONFIRM);
                host.copyToClipboard("ADB no-incremental command", adbCmd, "Copied: " + adbCmd);
            });
            View incfsSetupBtn = rootView.findViewById(R.id.btn_incfs_setup);
            SeslDesignHelper.applySecondaryPill(incfsSetupBtn);
            incfsSetupBtn.setOnClickListener(v -> {
                OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                host.navigateToSubPage(new FullToolsSubFragments.SetupDownloadsFragment(),
                        "Setup & Downloads", "Root managers & bundled fixes");
            });
        } else if (!activeOk) {
            incFsCard.setVisibility(View.GONE);
            inactiveCard.setVisibility(View.VISIBLE);
            TextView inTitle = rootView.findViewById(R.id.home_inactive_title);
            TextView inDetail = rootView.findViewById(R.id.home_inactive_detail);
            inTitle.setText(!host.isWorldReadable()
                    ? "Enable Features Unlocker in Vector or LSPosed"
                    : "Module not active in this process yet");
            inDetail.setText(!host.isWorldReadable()
                    ? "Hooked Samsung apps cannot read your settings until Features Unlocker is enabled in Vector or LSPosed."
                    : "Enable Features Unlocker in Vector or LSPosed, tick your apps, and reopen this app.");

            AppCompatButton btnMgr = rootView.findViewById(R.id.btn_open_manager);
            SeslDesignHelper.applyPrimaryPill(btnMgr);
            String mgrLabel = (host.safeLaunchIntent("org.matrix.vector.manager") != null || host.safeLaunchIntent("org.lsposed.vector") != null) ? "Open Vector"
                    : (host.safeLaunchIntent("org.lsposed.manager") != null
                            || host.safeLaunchIntent("io.github.jingmatrix.lsposed") != null)
                            ? "Open LSPosed" : "Open manager";
            btnMgr.setText(mgrLabel);
            btnMgr.setOnClickListener(v -> {
                OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                host.openXposedManager();
            });
            View btnOpenSetup = rootView.findViewById(R.id.btn_open_setup);
            SeslDesignHelper.applySecondaryPill(btnOpenSetup);
            btnOpenSetup.setOnClickListener(v -> {
                OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                host.navigateToSubPage(new FullToolsSubFragments.WalkthroughFragment(),
                        "3-Step Setup Guide", "Quick walkthrough");
            });
        } else {
            incFsCard.setVisibility(View.GONE);
            inactiveCard.setVisibility(View.GONE);
        }

        LinearLayout tipsContainer = rootView.findViewById(R.id.home_tips_container);
        tipsContainer.removeAllViews();
        List<CompatChecker.DiagnosticTip> allTips = host.getDiagnosticTips();
        List<CompatChecker.DiagnosticTip> shownTips = new ArrayList<>();
        for (CompatChecker.DiagnosticTip tip : allTips) {
            if ("error".equals(tip.severity)) continue;
            shownTips.add(tip);
        }
        if (shownTips.isEmpty()) {
            tipsContainer.setVisibility(View.GONE);
        } else {
            tipsContainer.setVisibility(View.VISIBLE);
            for (CompatChecker.DiagnosticTip tip : shownTips) {
                tipsContainer.addView(buildTipCard(frag, host, tip));
            }
        }

        SeslLinearLayoutCompat quickCard = rootView.findViewById(R.id.home_quick_card);
        quickCard.removeAllViews();

        List<CompatChecker.ScopeEntry> scopeEntries = CompatChecker.buildScopeChecklist(
                ctx, host.getSpoofPrefs());
        int installedScope = 0;
        for (CompatChecker.ScopeEntry e : scopeEntries) {
            if (e.installed) installedScope++;
        }
        final int finalInstalledScope = installedScope;

        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_checkbox_checked_outline,
                "Scope Checklist",
                finalInstalledScope + " installed apps match your current switches",
                finalInstalledScope + " apps",
                R.color.oneui_primary, R.color.oneui_surface_variant,
                () -> host.navigateToSubPage(new ScopeChecklistFragment(),
                        "Scope Checklist", finalInstalledScope + " installed apps"),
                true);

        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_apps_outline,
                "Companion APK Matrix",
                "Recommended Samsung app versions for Android SDK " + (device != null ? device.sdkInt : Build.VERSION.SDK_INT),
                "SDK " + (device != null ? device.sdkInt : Build.VERSION.SDK_INT),
                R.color.oneui_text_secondary, R.color.oneui_surface_variant,
                () -> host.navigateToSubPage(new CompanionMatrixFragment(),
                        "Companion APK Matrix", "Tailored to " + Build.MODEL),
                true);

        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_document_outline,
                "Live Module Logs",
                "Inspect filtered All, Spoof, and Errors module logs",
                null, 0, 0,
                () -> host.navigateToSubPage(new LiveLogsFragment(),
                        "Live Module Logs", "Sanitized log viewer"),
                true);

        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_security_outline,
                "Built-in Spoof Check",
                "Verify One UI 10, Galaxy AI 20271, and floating features live",
                "Verify",
                R.color.oneui_success, R.color.oneui_success_container,
                () -> frag.startActivity(new Intent(ctx, SpoofTestActivity.class)),
                false);
    }

    private static View buildTipCard(final HomeFragment frag, final SettingsHost host,
                                     final CompatChecker.DiagnosticTip tip) {
        Context ctx = frag.requireContext();
        float d = frag.getResources().getDisplayMetrics().density;
        int mH = Math.round(10f * d);
        int mB = Math.round(12f * d);
        int pH = Math.round(20f * d);
        int pV = Math.round(14f * d);

        SeslLinearLayoutCompat card = new SeslLinearLayoutCompat(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.getRoundedCorner().setRoundedCorners(androidx.appcompat.util.SeslRoundedCorner.ROUNDED_CORNER_ALL);
        card.getRoundedCorner().setRoundedCornerColor(
                androidx.appcompat.util.SeslRoundedCorner.ROUNDED_CORNER_ALL,
                ContextCompat.getColor(ctx, R.color.oneui_background));

        boolean isWarn = "warn".equals(tip.severity);
        card.setBackgroundColor(ContextCompat.getColor(ctx,
                isWarn ? R.color.oneui_warning_container : R.color.oneui_surface));
        card.setPadding(pH, pV, pH, pV);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(mH, 0, mH, mB);
        card.setLayoutParams(lp);

        TextView title = new TextView(ctx);
        title.setText(tip.title);
        title.setTextSize(14.5f);
        title.setTextColor(ContextCompat.getColor(ctx,
                isWarn ? R.color.oneui_warning : R.color.oneui_text_primary));
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        card.addView(title);

        TextView body = new TextView(ctx);
        body.setText(tip.detail);
        body.setTextSize(13f);
        body.setTextColor(ContextCompat.getColor(ctx, R.color.oneui_text_secondary));
        body.setPadding(0, Math.round(4f * d), 0, 0);
        card.addView(body);

        if ("fix_risky".equals(tip.actionId)) {
            AppCompatButton btn = (AppCompatButton) LayoutInflater.from(ctx)
                    .inflate(R.layout.view_sesl_btn_primary, card, false);
            SeslDesignHelper.applyPrimaryPill(btn);
            btn.setText("Switch off risky presets");
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            blp.topMargin = Math.round(10f * d);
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
            blp.topMargin = Math.round(10f * d);
            btn.setOnClickListener(v -> {
                OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                host.navigateToSubPage(new AiXmlPatchSubFragment(),
                        "Live AI XML Patcher", FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() + " safe tags \u00b7 zero reboot");
            });
            card.addView(btn, blp);
        }
        return card;
    }

    static void buildToolsPreferences(@NonNull final ToolsPrefsFragment frag,
                                      @NonNull PreferenceScreen screen,
                                      @NonNull final SettingsHost h) {
        final Context ctx = frag.requireContext();
        final SharedPreferences prefs = h.getSpoofPrefs();
        final CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
        final String ver = h.installedVersionName();

        // Category 1: Setup & Verification
        PreferenceCategory verifyCat = frag.addCategory(screen, "Setup & Verification");

        List<CompatChecker.ScopeEntry> scopeEntries = CompatChecker.buildScopeChecklist(ctx, prefs);
        int installedCount = 0;
        for (CompatChecker.ScopeEntry e : scopeEntries) {
            if (e.installed) installedCount++;
        }
        final int finalInstalledCount = installedCount;
        frag.addActionPref(verifyCat,
                R.drawable.ic_oui_checkbox_checked_outline,
                "Scope Checklist",
                installedCount + " installed apps match your switches \u00b7 Copy & open Vector/LSPosed",
                R.color.oneui_primary,
                () -> h.navigateToSubPage(new ScopeChecklistFragment(),
                        "Scope Checklist", finalInstalledCount + " installed apps"));

        int sdk = device != null ? device.sdkInt : Build.VERSION.SDK_INT;
        frag.addActionPref(verifyCat,
                R.drawable.ic_oui_apps_outline,
                "Companion APK Matrix",
                "Recommended Samsung companion versions tailored for Android SDK " + sdk,
                null,
                () -> h.navigateToSubPage(new CompanionMatrixFragment(),
                        "Companion APK Matrix", "Tailored to " + Build.MODEL));

        frag.addActionPref(verifyCat,
                R.drawable.ic_oui_device_outline,
                "Device Compatibility Guide",
                "Verified Galaxy S, Z, and A-series support from One UI 3.1 to 9.5",
                null,
                () -> h.navigateToSubPage(new ToolsSubFragments.CompatGuideFragment(),
                        "Compatibility Guide", "One UI 3.1 to 9.5 matrix"));

        frag.addActionPref(verifyCat,
                R.drawable.ic_oui_security_outline,
                "Built-in Spoof Check",
                "Verify One UI 10, Galaxy AI 20271, Bixby & Now Nudge live in :spoofcheck",
                R.color.oneui_success,
                () -> frag.startActivity(new Intent(ctx, SpoofTestActivity.class)));

        frag.addActionPref(verifyCat,
                R.drawable.ic_oui_download_circle_outline,
                "Setup & Downloads",
                "KernelSU, Magisk, ZygiskNext, Vector, LSPosed & Gemma 4 official links",
                null,
                () -> h.navigateToSubPage(new FullToolsSubFragments.SetupDownloadsFragment(),
                        "Setup & Downloads", "Official links & bundled fixes"));

        frag.addActionPref(verifyCat,
                R.drawable.ic_oui_help,
                "3-Step Quick Walkthrough",
                "Step-by-step setup guide for your " + Build.MODEL,
                null,
                () -> h.navigateToSubPage(new FullToolsSubFragments.WalkthroughFragment(),
                        "3-Step Setup Guide", "Quick walkthrough"));

        // Category 2: Diagnostics & Logs
        PreferenceCategory diagCat = frag.addCategory(screen, "Diagnostics & Logs");
        frag.addActionPref(diagCat,
                R.drawable.ic_oui_report,
                "Diagnostics & Bug Report",
                "Zero-su privacy-sanitized report + opt-in root Ask Bixby probe (Copy / Share / GitHub)",
                R.color.oneui_primary,
                h::runBugReport);

        frag.addActionPref(diagCat,
                R.drawable.ic_oui_document_outline,
                "Live Module Logs",
                "Searchable All / Spoof / Errors log viewer with opt-in root logcat",
                null,
                () -> h.navigateToSubPage(new LiveLogsFragment(),
                        "Live Module Logs", "Sanitized hook & crash logs"));

        frag.addSwitchPref(diagCat,
                R.drawable.ic_oui_list,
                "Verbose hook log",
                "Logs concise hook summaries for Live Module Logs and adb logcat",
                prefs.getBoolean(Config.K_VERBOSE, Config.D_VERBOSE),
                true,
                checked -> {
                    prefs.edit().putBoolean(Config.K_VERBOSE, checked).commit();
                    h.pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                });

        frag.addActionPref(diagCat,
                R.drawable.ic_oui_restart,
                "Apply & restart scoped apps",
                "Force-stop active target apps and reload System UI if Headline is enabled",
                null,
                () -> h.promptRestartAllOrPending(true));

        // Category 3: Opt-in Crash Reports & Privacy
        frag.addCrashReportSection(screen, prefs, h);

        // Category 4: Settings Backup & Restore
        frag.addBackupSection(screen, h);

        // Category 5: Haptics
        frag.addHapticsSection(screen, prefs);

        // Category 6: Updates & About
        PreferenceCategory aboutCat = frag.addCategory(screen, "Updates & About");
        String updSum = h.getUpdateStatusText() != null
                ? h.getUpdateStatusText()
                : ("Installed v" + ver + " \u00b7 Manual check only (zero background network calls)");
        Preference updPref = frag.addActionPref(aboutCat,
                R.drawable.ic_oui_sync,
                h.isUpdateChecking() ? "Checking GitHub Releases..." : "Check for updates",
                updSum,
                R.color.oneui_primary,
                h::runUpdateCheck);
        if (h.getUpdateStatusText() != null && h.getUpdateStatusText().startsWith("Update available")) {
            updPref.setDotVisibility(true);
        }

        frag.addActionPref(aboutCat,
                R.drawable.ic_oui_info_outline,
                "About Features Unlocker v" + ver,
                "One UI 9 (SESL9) status, open-source credits (tribalfs/sesl-androidx) & community",
                null,
                () -> h.navigateToSubPage(new ToolsSubFragments.AboutFragment(),
                        "About", "Features Unlocker v" + ver));
    }

    static void buildAboutPreferences(@NonNull final ToolsSubFragments.AboutFragment frag,
                                      @NonNull PreferenceScreen screen,
                                      @NonNull final SettingsHost h) {
        SharedPreferences prefs = h.getSpoofPrefs();
        CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
        String ver = h.installedVersionName();

        PreferenceCategory verCat = frag.addCategory(screen, "Features Unlocker");
        frag.addActionPref(verCat,
                "Features Unlocker v" + ver + " (SESL9 One UI 9)",
                "Free & open-source Samsung One UI & Galaxy AI unlocker built with authentic SESL9 components.",
                R.color.oneui_primary,
                null);

        PreferenceCategory statCat = frag.addCategory(screen, "Device & Module Status");
        boolean spoofAiActive = prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED)
                && prefs.getBoolean(Config.K_AI_VERSION_ON, Config.D_AI_VERSION_ON);
        int spoofAiVal = prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION);
        frag.addActionPref(statCat,
                "Real firmware",
                Build.MODEL + " \u00b7 One UI " + (device != null ? Config.pretty(device.realOneUiInt) : "?")
                        + " (SDK " + Build.VERSION.SDK_INT + ") \u00b7 Real AI "
                        + (device != null && device.realAiInt > 0 ? device.realAiInt : "n/a")
                        + (spoofAiActive ? (" \u2192 Spoof AI " + spoofAiVal) : " (AI spoof off)"),
                spoofAiActive ? R.color.oneui_success : null,
                null);

        boolean incFsBlocked = !h.isModuleHookActive() && device != null && device.apkOnIncrementalFs;
        frag.addActionPref(statCat,
                "Vector / LSPosed hook",
                h.isModuleHookActive()
                        ? "Active in this process"
                        : (incFsBlocked
                        ? "Blocked by ADB incremental-fs. Reinstall with adb install --no-incremental -r."
                        : "Enable Features Unlocker in Vector or LSPosed"),
                h.isModuleHookActive() ? R.color.oneui_success
                        : (incFsBlocked ? R.color.oneui_error : R.color.oneui_warning),
                null);

        frag.addActionPref(statCat,
                "Settings sharing (xposedsharedprefs)",
                h.isWorldReadable()
                        ? "Available (hooked apps can read saved toggles)"
                        : "Unavailable until enabled in Vector or LSPosed",
                h.isWorldReadable() ? R.color.oneui_success : R.color.oneui_warning,
                null);

        PreferenceCategory creditsCat = frag.addCategory(screen, "Open-Source Credits");
        frag.addActionPref(creditsCat,
                "Samsung One UI 9 UI (SESL9)",
                "Powered by tribalfs/sesl-androidx and tribalfs/sesl-material-components-android (SESL9).",
                null,
                () -> h.openUrl("https://github.com/tribalfs/sesl-androidx"));
        frag.addActionPref(creditsCat,
                "On-Device AI (LiteRT-LM & Gemma 4)",
                "Optional local Proactive Smart Replies powered by Google AI Edge LiteRT-LM & Gemma 4 E2B (Apache 2.0).",
                null,
                () -> h.openUrl(Config.URL_GEMMA_MODEL));
        frag.addActionPref(creditsCat,
                "Features Unlocker Source & Releases",
                "View full source code, changelogs, and release bundles on GitHub",
                R.color.oneui_primary,
                () -> h.openUrl(Config.URL_REPO));
        frag.addActionPref(creditsCat,
                "GitHub Releases",
                "Download official APKs and setup ZIPs",
                null,
                () -> h.openUrl(Config.URL_LATEST_RELEASE));

        PreferenceCategory commCat = frag.addCategory(screen, "Support, Privacy & Community");
        frag.addActionPref(commCat,
                "Privacy Policy",
                Config.URL_PRIVACY_POLICY,
                null,
                () -> h.openUrl(Config.URL_PRIVACY_POLICY));
        frag.addActionPref(commCat,
                "Support development on GitHub Sponsors",
                "Free & open-source forever. Buy me a beer or cake if this helped!",
                R.color.oneui_primary,
                () -> h.openUrl(Config.URL_SPONSORS));
        frag.addActionPref(commCat,
                "Follow @frankonedigital on X",
                "Release announcements, One UI tips, and updates",
                null,
                () -> h.openUrl(Config.URL_X_PROFILE));
        frag.addActionPref(commCat,
                "FrankOneDigital.com",
                "Guides, downloads, and projects",
                null,
                () -> h.openUrl(Config.URL_WEBSITE));
    }

    static void openSetupDownloads(@NonNull SettingsHost host) {
        host.navigateToSubPage(new FullToolsSubFragments.SetupDownloadsFragment(),
                "Setup & Downloads", "Official links & bundled fixes");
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
