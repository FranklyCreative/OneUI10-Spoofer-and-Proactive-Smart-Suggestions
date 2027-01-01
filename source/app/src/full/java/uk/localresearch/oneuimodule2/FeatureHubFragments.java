package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.util.Arrays;
import java.util.Collections;

/**
 * Unified Full-edition Samsung-app Feature pages and their dedicated Advanced sub-menus.
 * Keeps everyday switches on top, technical/experimental switches tucked inside Advanced,
 * and a contextual Download / Update row at the bottom of every app page.
 */
final class FeatureHubFragments {
    private FeatureHubFragments() {}

    // ==================== 1. SYSTEM UI & LOCK SCREEN ====================
    public static final class SystemUiFeatureFragment extends ReviewablePrefs {
        @Override
        protected void buildChoices(@NonNull PreferenceScreen screen) {
            final SettingsHost h = host();
            if (h == null) return;
            final SharedPreferences prefs = h.getSpoofPrefs();
            final Context ctx = requireContext();
            final CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
            final boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_HEADLINE);

            if (SysUiCrashGuard.isPaused(ctx)) {
                PreferenceCategory guardCat = addCategory(screen, "Crash-Loop Protection");
                addActionPref(guardCat,
                        "Headline automatically paused",
                        "System UI restarted 3+ times within 30 seconds. Open Advanced below to clear the pause.",
                        R.color.oneui_error,
                        () -> h.navigateToSubPage(HeadlineSubFragment.newAdvanced(),
                                "System UI Advanced", "Crash-loop guard, test glows & GUS"));
            }

            // Now Bar AGSL glow
            PreferenceCategory nowBarCat = addCategory(screen, "Lock Screen Now Bar");
            boolean nowBarGlowOn = prefs.getBoolean(Config.K_NOW_BAR_AGSL_GLOW, Config.D_NOW_BAR_AGSL_GLOW);
            addSwitchPref(nowBarCat,
                    R.drawable.ic_oui_edge_light,
                    "Now Bar AGSL glow",
                    "Draws Samsung's extracted Now Bar AGSL glow around the lock-screen Now Bar. Tick System UI in Vector and restart System UI.",
                    nowBarGlowOn,
                    unlocked,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_NOW_BAR_AGSL_GLOW, checked).commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });
            addSwitchPref(nowBarCat,
                    "Squircle path",
                    "Off uses roundrect. On uses squircle on the lock-screen Now Bar.",
                    prefs.getBoolean(Config.K_NOW_BAR_AGSL_SQUIRCLE, Config.D_NOW_BAR_AGSL_SQUIRCLE),
                    unlocked && nowBarGlowOn,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_NOW_BAR_AGSL_SQUIRCLE, checked).commit();
                        h.onPrefChanged();
                    });
            addSwitchPref(nowBarCat,
                    "Glow blur",
                    "Applies a crisp feathered hardware blur around the Now Bar glow.",
                    prefs.getBoolean(Config.K_NOW_BAR_AGSL_BLUR, Config.D_NOW_BAR_AGSL_BLUR),
                    unlocked && nowBarGlowOn,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_NOW_BAR_AGSL_BLUR, checked).commit();
                        h.onPrefChanged();
                    });

            // Gemini Live & Status Bar Headline
            PreferenceCategory hlCat = addCategory(screen, "Gemini Live & Status Bar Headline");
            boolean geminiLiveOn = prefs.getBoolean(Config.K_HEADLINE_GEMINI_LIVE, Config.D_HEADLINE_GEMINI_LIVE);
            boolean googleEnergyOn = prefs.getBoolean(Config.K_HEADLINE_GOOGLE_ENERGY, Config.D_HEADLINE_GOOGLE_ENERGY);
            addSwitchPref(hlCat,
                    R.drawable.ic_oui_notification_outline,
                    "Gemini Live in Headline",
                    "Enables Google AI agent flags and Gemini Live ongoing status-bar pills in System UI.",
                    geminiLiveOn,
                    unlocked,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_HEADLINE_GEMINI_LIVE, checked).commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });
            addSwitchPref(hlCat,
                    R.drawable.ic_oui_star_outline,
                    "Google Energy glow (Gemini & Nudge)",
                    "Applies Google's native 16-stop Gemini AGSL shader to Proactive/Nudge chips and Gemini Headline pills (never Music or Call pills).",
                    googleEnergyOn,
                    unlocked,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_HEADLINE_GOOGLE_ENERGY, checked).commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });
            Intent launchGemini = h.safeLaunchIntent(HeadlineSubFragment.GEMINI);
            hlCat.addPreference(new GlowActionButtonPreference(
                    ctx,
                    AiGlowButtonFrame.Style.GEMINI,
                    launchGemini != null ? "Open Gemini Live" : "Set up Gemini API key",
                    launchGemini != null ? "Launch Gemini to test a Live status-bar pill"
                            : "Connect your Gemini API key for Proactive Assistance pills",
                    true,
                    launchGemini != null
                            ? () -> safeOpen(h, launchGemini)
                            : () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)
                                    .putExtra("show_gemini_fallback", true))));

            // Edge Panel, Edge Glow & One UI 9.5 Wallpapers
            PreferenceCategory uiCat = addCategory(screen, "Edge Panel, Glow & Wallpapers");
            boolean edgeMissing = device != null && Config.needsEdgePanelBoost(device.edgeConfig);
            boolean edgeOn = prefs.getBoolean(Config.K_EDGE_PANEL, Config.D_EDGE_PANEL)
                    || h.isPresetOn("edge_panel");
            String edgeSum = edgeOn
                    ? (edgeMissing ? "Enabled \u00b7 Tap to apply live XML & open Edge settings"
                            : "Edge panel add-ons & System UI flags unlocked")
                    : (edgeMissing ? "Disabled in ROM \u00b7 Enable to unlock Edge panels"
                            : "Enabled in ROM \u00b7 Tap for live XML & add-on controls");
            addSplitSuitePref(uiCat,
                    R.drawable.ic_oui_edge_panels,
                    "Edge panel",
                    edgeSum,
                    null,
                    true,
                    edgeOn,
                    () -> h.navigateToSubPage(new EdgePanelSubFragment(),
                            "Edge panel", edgeMissing ? "XML unlock & add-ons" : "Enabled in ROM"),
                    checked -> {
                        prefs.edit()
                                .putBoolean(Config.K_EDGE_PANEL, checked)
                                .putBoolean(Config.K_PRESET_PREFIX + "edge_panel", checked)
                                .commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });
            addSwitchPref(uiCat,
                    R.drawable.ic_oui_edge_light,
                    "Galaxy AI edge glow",
                    "Subtle bezel aurora animation on launch and major actions",
                    prefs.getBoolean(Config.K_EDGE_GLOW, Config.D_EDGE_GLOW),
                    true,
                    checked -> prefs.edit().putBoolean(Config.K_EDGE_GLOW, checked).commit());
            addNavigationPref(uiCat,
                    R.drawable.ic_oui_wallpaper,
                    "Galaxy S27 wallpapers",
                    "Phone, DeX and Infinity live wallpapers from the One UI 9.5 pack",
                    null,
                    () -> h.navigateToSubPage(new WallpaperToolsFragment(),
                            "Wallpapers", "Home and Lock screens"));
            addActionPref(uiCat,
                    R.drawable.ic_oui_restart,
                    "Restart System UI now",
                    "Reloads System UI once (status bar flashes ~2 seconds; never soft-reboots)",
                    null,
                    () -> h.promptRestartPackages(Collections.emptyList(), true));

            // Advanced sub-menu
            PreferenceCategory advCat = addCategory(screen, "Advanced");
            Preference advRow = addNavigationPref(advCat,
                    R.drawable.ic_oui_labs_outline,
                    "Advanced",
                    "Headline pill AGSL glow (test), GUS self-test, lighting preview, crash-loop guard & technical flags",
                    SysUiCrashGuard.isPaused(ctx) ? R.color.oneui_error : null,
                    () -> h.navigateToSubPage(HeadlineSubFragment.newAdvanced(),
                            "System UI Advanced", "Test glows, GUS & technical flags"));
            if (SysUiCrashGuard.isPaused(ctx)) advRow.setDotVisibility(true);

            FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                    FullToolsSubFragments.SEC_HOOKS,
                    "Vector, ZygiskNext, LSPosed & Shizuku for System UI hooks");
        }

        private void safeOpen(SettingsHost h, Intent intent) {
            try { startActivity(intent); }
            catch (RuntimeException e) { h.showToast("This shortcut is unavailable on your phone."); }
        }
    }

    // ==================== 2. SMART SUGGESTIONS & PROACTIVE ====================
    public static final class ProactiveSmartFeatureFragment extends ReviewablePrefs {
        @Override
        protected void buildChoices(@NonNull PreferenceScreen screen) {
            final SettingsHost h = host();
            if (h == null) return;
            final SharedPreferences prefs = h.getSpoofPrefs();
            final Context ctx = requireContext();

            boolean proactiveOn = prefs.getBoolean(Config.K_PROACTIVE_ASSISTANCE, Config.D_PROACTIVE_ASSISTANCE);
            boolean aiReady = AiRouter.canUseAi(ctx);

            PreferenceCategory proCat = addCategory(screen, "Proactive Assistance");
            addSwitchPref(proCat,
                    R.drawable.ic_oui_message_bot,
                    getString(R.string.proactive_toggle_title),
                    getString(R.string.proactive_toggle_summary),
                    proactiveOn,
                    true,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_PROACTIVE_ASSISTANCE, checked).commit();
                        if (!checked && !SysUiBridge.inlineEnabled(ctx)) {
                            SysUiBridge.resetConfirmation();
                        }
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });
            proCat.addPreference(new GlowActionButtonPreference(
                    ctx,
                    AiGlowButtonFrame.Style.GEMINI,
                    aiReady ? "Manage Gemini AI key" : "Connect Gemini API key",
                    aiReady ? AiRouter.activeRouteSummary(ctx)
                            : "Save your free Gemini API key for glowing Proactive Assistance chips",
                    true,
                    () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)
                            .putExtra("show_gemini_fallback", true))));

            PreferenceCategory repliesCat = addCategory(screen, "Smart Replies & Now Brief");
            boolean repliesOn = SuggestionsConfig.prefs(ctx).getBoolean(
                    SuggestionsConfig.K_ENABLED, SuggestionsConfig.D_ENABLED);
            addNavigationPref(repliesCat,
                    R.drawable.ic_oui_message_bot,
                    "Smart Replies",
                    repliesOn ? AiRouter.activeRouteSummary(ctx)
                            : "On-device reply suggestions with Gemma 4 E2B and instant rules",
                    null,
                    () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));

            boolean nowUnlocked = !h.isCategoryDimmed(CompatChecker.CAT_NOW_SUITE);
            boolean nowOn = prefs.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE) || h.isPresetOn("now_suite");
            addSplitSuitePref(repliesCat,
                    R.drawable.ic_oui_wallpaper,
                    "Enable Now Suite AI",
                    "Daily Now Brief summaries, Now Nudge cards, PAC & Photo Ambient wallpapers",
                    null,
                    nowUnlocked,
                    nowOn,
                    () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_NOW),
                            "Now Brief & Now Nudge", "Summaries, Ambient & components"),
                    checked -> {
                        prefs.edit()
                                .putBoolean(Config.K_NOW_SUITE, checked)
                                .putBoolean(Config.K_PRESET_PREFIX + "now_suite", checked)
                                .commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });
            addNavigationPref(repliesCat,
                    R.drawable.ic_oui_notification_outline,
                    BriefPage.TITLE,
                    "Summarise WhatsApp, Telegram and chosen app notifications on-device",
                    null,
                    () -> BriefPage.open(h));
            SamsungFeaturePages.link(this, repliesCat, false);

            PreferenceCategory advCat = addCategory(screen, "Advanced");
            addNavigationPref(advCat,
                    R.drawable.ic_oui_labs_outline,
                    "Advanced",
                    "Notification allowlist, bridge diagnostics, Weather PDE, PAC Daily Brief & widget options",
                    null,
                    () -> h.navigateToSubPage(new ProactiveAdvancedFragment(),
                            "Smart Suggestions Advanced", "Allowlist, bridge & experiments"));

            FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                    FullToolsSubFragments.SEC_AI,
                    "Free Gemini API key, Gemma 4 E2B model & Companion APK Matrix");
        }
    }

    public static final class ProactiveAdvancedFragment extends ReviewablePrefs {
        @Override
        protected void buildChoices(@NonNull PreferenceScreen screen) {
            final SettingsHost h = host();
            if (h == null) return;
            final SharedPreferences prefs = h.getSpoofPrefs();
            final Context ctx = requireContext();

            PreferenceCategory allowCat = addCategory(screen, "Notification Allowlist & Bridge");
            addNavigationPref(allowCat,
                    R.drawable.ic_oui_apps_outline,
                    getString(R.string.proactive_allowlist_title),
                    getString(R.string.proactive_allowlist_summary),
                    null,
                    () -> h.navigateToSubPage(new ProactiveAssistanceFragment.AllowlistSubFragment(),
                            getString(R.string.proactive_allowlist_title),
                            getString(R.string.proactive_allowlist_subtitle)));
            boolean aiReady = AiRouter.canUseAi(ctx);
            String bridgeState = SysUiBridge.bridgeConfirmed
                    ? "System UI bridge ACKed"
                    : "System UI bridge not verified yet";
            addValuePref(allowCat, R.drawable.ic_oui_info_outline,
                    "Proactive pipeline status",
                    (aiReady ? AiRouter.activeRouteSummary(ctx) : "Instant rules active (add a Gemini key for AI replies)")
                            + " \u00b7 " + bridgeState,
                    aiReady ? "AI ready" : "Rules",
                    null);
            addValuePref(allowCat, R.drawable.ic_oui_info_outline,
                    getString(R.string.proactive_tile_hint_title),
                    getString(R.string.proactive_tile_hint_summary),
                    getString(R.string.proactive_tile_hint_value),
                    null);

            PreferenceCategory ready = addCategory(screen, getString(R.string.proactive_cat_readiness));
            addValuePref(ready, 0, getString(R.string.proactive_ready_ai_version),
                    null, ProactiveAssistanceFragment.readAiVersion(), null);
            addValuePref(ready, 0, getString(R.string.proactive_ready_smartsuggestions),
                    null, ProactiveAssistanceFragment.versionOf(ctx, SmartSuggestionsAiLift.TARGET), null);
            boolean personal = ProactiveAssistanceFragment.personalContextResolves(ctx);
            addValuePref(ready, 0, getString(R.string.proactive_ready_personal_context),
                    null,
                    getString(personal ? R.string.proactive_ready_yes : R.string.proactive_ready_no),
                    null);
            if (personal) {
                addActionPref(ready, R.drawable.ic_oui_settings_outline,
                        getString(R.string.proactive_open_personal_context),
                        getString(R.string.proactive_open_personal_context_summary),
                        null,
                        () -> ProactiveAssistanceFragment.openPersonalContext(this, ctx));
            }

            PreferenceCategory expCat = addCategory(screen, "Now Brief & Weather experiments");
            boolean nowOn = prefs.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE);
            boolean dailyReady = nowOn && h.isPresetOn(Config.AppGate.DAILY_BRIEF.preset);
            addSwitchPref(expCat, "PAC Daily Brief",
                    dailyReady ? "Let Smart Suggestions request a daily brief. Restart Smart Suggestions after switching."
                            : "Enable Now Suite AI above to use this option.",
                    prefs.getBoolean(Config.AppGate.DAILY_BRIEF.key, false),
                    dailyReady,
                    checked -> {
                        prefs.edit().putBoolean(Config.AppGate.DAILY_BRIEF.key, checked).commit();
                        h.onPrefChanged();
                    });
            addSwitchPref(expCat, "Weather Personal Data Engine (PDE)",
                    "Experimental hook forcing ProfileFeaturesInfo.getSupportPDE() in Samsung Weather.",
                    prefs.getBoolean(Config.K_WEATHER_PDE, Config.D_WEATHER_PDE),
                    !h.isCategoryDimmed(CompatChecker.CAT_NOW_SUITE),
                    checked -> {
                        prefs.edit().putBoolean(Config.K_WEATHER_PDE, checked).commit();
                        h.onPrefChanged();
                    });
            addNavigationPref(expCat, R.drawable.ic_oui_apps_outline,
                    "More Now brief options",
                    "Audio brief, weather in the 4\u00d72 widget and card scrolling",
                    null,
                    () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance("brief_options"),
                            "Now brief options", "Smart Suggestions"));
        }
    }

    // ==================== 4b. CAMERA ADVANCED ====================
    public static final class CameraAdvancedFragment extends ReviewablePrefs {
        @Override
        protected void buildChoices(@NonNull PreferenceScreen screen) {
            final SettingsHost h = host();
            if (h == null) return;
            final SharedPreferences prefs = h.getSpoofPrefs();

            PreferenceCategory patchCat = addCategory(screen, "Camera patches & experimental");
            TorchFixHelper.TorchStatus ts = TorchFixHelper.probeReadOnly();
            boolean torchDim = h.isCategoryDimmed(CompatChecker.CAT_TORCH_FIX);
            addBadgeNavigationPref(patchCat,
                    R.drawable.ic_oui_flashlight,
                    "Torch fix",
                    torchDim ? h.unavailableBadge(CompatChecker.CAT_TORCH_FIX, "Camera XML missing") : ts.shortLabel(),
                    torchDim ? getString(R.string.diag_state_unavailable) : (ts.bindMounted || ts.flagPresent ? "Active" : "Off"),
                    torchDim ? R.color.oneui_warning : (ts.bindMounted || ts.flagPresent ? R.color.oneui_success : R.color.oneui_primary),
                    torchDim ? R.color.oneui_warning_container : (ts.bindMounted || ts.flagPresent ? R.color.oneui_success_container : R.color.oneui_surface_variant),
                    () -> h.navigateToSubPage(new TorchFixSubFragment(), "Torch fix", ts.shortLabel()));

            boolean camPreset = h.isPresetOn("samsung_camera") || prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED);
            addBadgeNavigationPref(patchCat,
                    R.drawable.ic_oui_error,
                    "Experimental presets",
                    camPreset ? "High-risk preset enabled \u00b7 Tap to review"
                            : "Off (recommended) \u00b7 Broad Samsung Camera preset & custom scope",
                    camPreset ? "Review" : "Off",
                    camPreset ? R.color.oneui_warning : R.color.oneui_text_secondary,
                    camPreset ? R.color.oneui_warning_container : R.color.oneui_surface_variant,
                    () -> h.navigateToSubPage(AppPresetsSubFragment.newInstance(true),
                            "Experimental presets", "High-risk & custom scopes"));

            FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                    FullToolsSubFragments.SEC_COMPANIONS,
                    "Built-in Torch Fix, Companion APK Matrix & Galaxy Labs");
        }
    }

    // ==================== 6. BIXBY & SAMSUNG INTERNET ====================
    public static final class BixbyInternetFeatureFragment extends ReviewablePrefs {
        @Override
        protected void buildChoices(@NonNull PreferenceScreen screen) {
            final SettingsHost h = host();
            if (h == null) return;
            final SharedPreferences prefs = h.getSpoofPrefs();
            final Context ctx = requireContext();
            boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_AI_SELECT);

            PreferenceCategory bixCat = addCategory(screen, "Bixby & AI Select");
            addSwitchPref(bixCat,
                    R.drawable.ic_oui_bixby,
                    "Enable AI Select & Ask Bixby",
                    "Unlocks Ask Bixby and My Collection UI inside Samsung Capture (including A-series support)",
                    h.isPresetOn("aiselect"),
                    unlocked,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "aiselect", checked).commit();
                        h.onPrefChanged();
                    });
            addSwitchPref(bixCat,
                    R.drawable.ic_oui_bixby,
                    "Bixby AI & Voice Wakeup",
                    "Applies AI-safe Bixby flags inside Bixby Agent and Bixby Voice Wakeup",
                    h.isPresetOn("bixby"),
                    unlocked,
                    checked -> h.togglePresetWithFeatureSync("bixby", checked));
            addSwitchPref(bixCat,
                    R.drawable.ic_oui_message_bot,
                    getString(R.string.bixby_web_toggle_title),
                    getString(R.string.bixby_web_toggle_summary),
                    prefs.getBoolean(Config.K_BIXBY_WEB_AUTOMATION, Config.D_BIXBY_WEB_AUTOMATION),
                    true,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_BIXBY_WEB_AUTOMATION, checked).commit();
                        h.onPrefChanged();
                    });

            PreferenceCategory netCat = addCategory(screen, "Samsung Internet");
            addSwitchPref(netCat,
                    R.drawable.ic_oui_apps_outline,
                    "Samsung Internet developer menu",
                    "Show developer settings in Samsung Internet or Beta. Select each browser separately in Vector.",
                    prefs.getBoolean(Config.K_BROWSER_DEV_MENU, Config.D_BROWSER_DEV_MENU),
                    !h.isCategoryDimmed(CompatChecker.CAT_MORE_AI),
                    checked -> {
                        prefs.edit().putBoolean(Config.K_BROWSER_DEV_MENU, checked).commit();
                        h.onPrefChanged();
                    });
            addValuePref(netCat, 0, getString(R.string.bixby_ready_version),
                    null, ProactiveAssistanceFragment.versionOf(ctx, BixbyWebAutomationHooks.TARGET), null);
            addValuePref(netCat, 0, getString(R.string.bixby_ready_browser),
                    null, ProactiveAssistanceFragment.browserVersions(ctx), null);
            addValuePref(netCat, 0, getString(R.string.bixby_ready_automation_api),
                    null, ProactiveAssistanceFragment.sbrowserAutomationApi(ctx), null);
            addActionPref(netCat,
                    R.drawable.ic_oui_restart,
                    "Restart Bixby & Samsung Internet",
                    "Force-stop Capture, Bixby and Samsung Internet so changes take effect",
                    null,
                    () -> h.promptRestartPackages(Arrays.asList(
                            "com.samsung.android.app.smartcapture",
                            "com.samsung.android.bixby.agent",
                            "com.samsung.android.bixby.wakeup",
                            Config.BROWSER,
                            Config.BROWSER_BETA), false));

            PreferenceCategory advCat = addCategory(screen, "Advanced");
            addNavigationPref(advCat,
                    R.drawable.ic_oui_labs_outline,
                    "Advanced",
                    "Bixby browser bridge (5 sub-toggles), PAC BYOK provider & Ask Bixby root diagnostics",
                    null,
                    () -> h.navigateToSubPage(new BixbyInternetAdvancedFragment(),
                            "Bixby & Browser Advanced", "Bridge, PAC & root checks"));

            FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                    FullToolsSubFragments.SEC_COMPANIONS,
                    "Companion Samsung APK Matrix (Bixby 5.0.20.14+, Samsung Internet 31+) & Galaxy Labs");
        }
    }

    public static final class BixbyInternetAdvancedFragment extends ReviewablePrefs {
        @Override
        protected void buildChoices(@NonNull PreferenceScreen screen) {
            final SettingsHost h = host();
            if (h == null) return;
            final SharedPreferences prefs = h.getSpoofPrefs();
            final Context ctx = requireContext();

            PreferenceCategory bridgeCat = addCategory(screen, "Bixby Browser Bridge (5 sub-toggles)");
            boolean bridgeOn = prefs.getBoolean(Config.K_BIXBY_BROWSER_BRIDGE, Config.D_BIXBY_BROWSER_BRIDGE);
            addSwitchPref(bridgeCat,
                    R.drawable.ic_oui_labs_outline,
                    getString(R.string.bixby_bridge_toggle_title),
                    getString(R.string.bixby_bridge_toggle_summary),
                    bridgeOn,
                    true,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_BIXBY_BROWSER_BRIDGE, checked).commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });
            addSwitchPref(bridgeCat,
                    R.drawable.ic_oui_labs_outline,
                    getString(R.string.bixby_bridge_permission_title),
                    getString(R.string.bixby_bridge_permission_summary),
                    prefs.getBoolean(Config.K_BIXBY_SDEVICE_PERMISSION, Config.D_BIXBY_SDEVICE_PERMISSION),
                    bridgeOn,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_BIXBY_SDEVICE_PERMISSION, checked).commit();
                        h.onPrefChanged();
                    });
            addSwitchPref(bridgeCat,
                    R.drawable.ic_oui_labs_outline,
                    getString(R.string.bixby_bridge_oneui_title),
                    getString(R.string.bixby_bridge_oneui_summary),
                    prefs.getBoolean(Config.K_BIXBY_ONEUI_95000, Config.D_BIXBY_ONEUI_95000),
                    bridgeOn,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_BIXBY_ONEUI_95000, checked).commit();
                        h.onPrefChanged();
                    });
            addSwitchPref(bridgeCat,
                    R.drawable.ic_oui_labs_outline,
                    getString(R.string.bixby_bridge_market_title),
                    getString(R.string.bixby_bridge_market_summary),
                    prefs.getBoolean(Config.K_BIXBY_S27_MARKET, Config.D_BIXBY_S27_MARKET),
                    bridgeOn,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_BIXBY_S27_MARKET, checked).commit();
                        h.onPrefChanged();
                    });
            addSwitchPref(bridgeCat,
                    R.drawable.ic_oui_labs_outline,
                    getString(R.string.bixby_bridge_consent_title),
                    getString(R.string.bixby_bridge_consent_summary),
                    prefs.getBoolean(Config.K_BIXBY_SBROWSER_CONSENT, Config.D_BIXBY_SBROWSER_CONSENT),
                    bridgeOn,
                    checked -> {
                        if (!checked) {
                            prefs.edit().putBoolean(Config.K_BIXBY_SBROWSER_CONSENT, false).commit();
                            h.onPrefChanged();
                            return;
                        }
                        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                                .setTitle(getString(R.string.bixby_bridge_consent_warning_title))
                                .setMessage(getString(R.string.bixby_bridge_consent_warning))
                                .setPositiveButton("I understand", (dlg, w) -> {
                                    prefs.edit().putBoolean(Config.K_BIXBY_SBROWSER_CONSENT, true).commit();
                                    h.onPrefChanged();
                                    reloadScreen();
                                })
                                .setNegativeButton("Cancel", (dlg, w) -> reloadScreen()));
                    });
            addSwitchPref(bridgeCat,
                    R.drawable.ic_oui_labs_outline,
                    getString(R.string.bixby_bridge_trigger_title),
                    getString(R.string.bixby_bridge_trigger_summary),
                    prefs.getBoolean(Config.K_BIXBY_WEB_AUTO_TRIGGER, Config.D_BIXBY_WEB_AUTO_TRIGGER),
                    bridgeOn,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_BIXBY_WEB_AUTO_TRIGGER, checked).commit();
                        h.onPrefChanged();
                    });
            String bixVer = ProactiveAssistanceFragment.versionOf(ctx, BixbyWebAutomationHooks.TARGET);
            addValuePref(bridgeCat, 0, getString(R.string.bixby_bridge_ready_status),
                    BixbyBridgePolicy.describeReadiness(
                            !"not installed".equals(bixVer),
                            "not installed".equals(bixVer) ? null : bixVer,
                            bridgeOn,
                            ProactiveAssistanceFragment.platformSdevicePresent()),
                    bridgeOn ? "On" : "Off", null);

            PreferenceCategory pac = addCategory(screen, getString(R.string.proactive_cat_pac));
            addSwitchPref(pac,
                    R.drawable.ic_oui_labs_outline,
                    getString(R.string.pac_gemini_toggle_title),
                    getString(R.string.pac_gemini_toggle_summary),
                    prefs.getBoolean(Config.K_PAC_GEMINI_PROVIDER, Config.D_PAC_GEMINI_PROVIDER),
                    true,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_PAC_GEMINI_PROVIDER, checked).commit();
                        h.onPrefChanged();
                    });
            String pacVer = ProactiveAssistanceFragment.versionOf(ctx, PacProviderHooks.TARGET);
            boolean pacInstalled = !"not installed".equals(pacVer);
            addValuePref(pac, 0, getString(R.string.pac_ready_version), null, pacVer, null);
            addValuePref(pac, 0, getString(R.string.pac_ready_status),
                    Config.describePacGeminiReadiness(
                            pacInstalled,
                            pacInstalled ? pacVer : null,
                            ProactiveAssistanceFragment.readAiVersion(),
                            prefs.getBoolean(Config.K_PAC_GEMINI_PROVIDER, Config.D_PAC_GEMINI_PROVIDER)),
                    pacInstalled ? "Installed" : "Missing", null);
            addValuePref(pac, 0, getString(R.string.pac_scope_hint), null, "Vector", null);

            PreferenceCategory rootCat = addCategory(screen, "Ask Bixby & Root Checks");
            addNavigationPref(rootCat,
                    R.drawable.ic_oui_security_outline,
                    "Ask Bixby compatibility & root check",
                    "Inspect all 3 Ask Bixby gates, check root access and run opt-in onboarding probe",
                    null,
                    () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_AI_SELECT),
                            "Ask Bixby Diagnostics", "3-gate check & root probe"));
        }
    }

    // ==================== 7. PHONE, MEDIA & HEALTH ====================
    public static final class PhoneMediaHealthFragment extends ReviewablePrefs {
        @Override
        protected void buildChoices(@NonNull PreferenceScreen screen) {
            final SettingsHost h = host();
            if (h == null) return;
            final SharedPreferences prefs = h.getSpoofPrefs();
            final Context ctx = requireContext();

            // Calls & Interpreter
            PreferenceCategory callCat = addCategory(screen, "Phone, Calls & Interpreter");
            SamsungFeaturePages.link(this, callCat, true);
            boolean moreUnlocked = !h.isCategoryDimmed(CompatChecker.CAT_MORE_AI);
            addSwitchPref(callCat,
                    R.drawable.ic_oui_call,
                    "Enable Call, Browsing, Interpreter & Video AI",
                    "Call Assist, In-Call UI Live Translate, Interpreter, Audio Eraser & Video AI (AI-safe mode)",
                    h.isPresetOn("galaxy_ai_more"),
                    moreUnlocked,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "galaxy_ai_more", checked).commit();
                        h.onPrefChanged();
                    });
            androidx.preference.SwitchPreferenceCompat callRecPref = addSwitchPref(callCat,
                    "Record calls in other apps (CSC)",
                    "Shows Samsung's recording options when your region leaves them out. Recording announcements stay on.",
                    prefs.getBoolean(Config.K_CALL_RECORDING_OTHER_APPS, Config.D_CALL_RECORDING_OTHER_APPS),
                    moreUnlocked,
                    null);
            callRecPref.setOnPreferenceChangeListener((pref, next) -> {
                boolean wantOn = Boolean.TRUE.equals(next);
                if (!wantOn) {
                    prefs.edit().putBoolean(Config.K_CALL_RECORDING_OTHER_APPS, false).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    return true;
                }
                SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                        .setTitle("Enable call recording override?")
                        .setMessage("This hooks CscFeature_VoiceCall_ConfigRecording to expose call recording and \"Record calls in other apps\" when AI 20271 is active.\n\n"
                                + "Consent announcements and Knox/enterprise restrictions stay untouched. Make sure call recording is legal in your region before enabling.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Enable", (d, w) -> {
                            if (!isAdded()) return;
                            prefs.edit().putBoolean(Config.K_CALL_RECORDING_OTHER_APPS, true).commit();
                            h.onPrefChanged();
                            reloadScreen();
                        }));
                return false;
            });
            androidx.preference.SwitchPreferenceCompat scamPref = addSwitchPref(callCat,
                    "Scam detection and caller check",
                    "Experimental. Shows the menus when your region leaves them out. Detection still depends on Google and your language.",
                    prefs.getBoolean(Config.CallGate.SCAM.key, false),
                    true,
                    null);
            scamPref.setOnPreferenceChangeListener((pref, next) -> {
                if (!Boolean.TRUE.equals(next)) {
                    prefs.edit().putBoolean(Config.CallGate.SCAM.key, false).commit();
                    h.onPrefChanged();
                    return true;
                }
                SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                        .setTitle("Show scam detection?")
                        .setMessage("Samsung's Phone apps will be told that Google scam detection is available in your region. The menus can then appear in Call settings.\n\n"
                                + "This does not prove that calls are being checked. Detection also needs a supported language, its language files and Google's service. Do not rely on it to catch a scam.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Turn on", (d, w) -> {
                            if (!isAdded()) return;
                            prefs.edit().putBoolean(Config.CallGate.SCAM.key, true).commit();
                            h.onPrefChanged();
                            reloadScreen();
                        }));
                return false;
            });
            addSwitchPref(callCat,
                    "Call screening greeting",
                    "Shows the option to write your own greeting. Needs call screening on your phone.",
                    prefs.getBoolean(Config.CallGate.GREETING.key, false),
                    true,
                    checked -> {
                        prefs.edit().putBoolean(Config.CallGate.GREETING.key, checked).commit();
                        h.onPrefChanged();
                    });
            addSwitchPref(callCat,
                    "Voicemail greeting",
                    "Shows the option to record your own greeting. Needs Samsung's on-device voicemail.",
                    prefs.getBoolean(Config.CallGate.VOICEMAIL.key, false),
                    true,
                    checked -> {
                        prefs.edit().putBoolean(Config.CallGate.VOICEMAIL.key, checked).commit();
                        h.onPrefChanged();
                    });
            addNavigationPref(callCat,
                    R.drawable.ic_oui_info_outline,
                    "Interpreter, Calls & Video details",
                    "Detected Samsung Phone, Interpreter, Studio & Audio Eraser packages and flags",
                    null,
                    () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_MORE_AI),
                            "Calls, Interpreter & Video", "Packages & technical flags"));

            // Smart View & Cast
            PreferenceCategory mediaCat = addCategory(screen, "Smart View & Cast");
            boolean svAvail = !h.isCategoryDimmed(CompatChecker.CAT_SMART_VIEW);
            boolean svOn = prefs.getBoolean(Config.K_SMART_VIEW, Config.D_SMART_VIEW) || h.isPresetOn("smart_view");
            addSwitchPref(mediaCat,
                    R.drawable.ic_oui_smart_view,
                    "Smart View & Cast",
                    svAvail ? "App Cast, D2D Quick Connect & Continuity inside Smart Mirroring"
                            : h.unavailableBadge(CompatChecker.CAT_SMART_VIEW, "Smart Mirroring or Wi-Fi Direct missing"),
                    svOn,
                    svAvail,
                    checked -> {
                        prefs.edit()
                                .putBoolean(Config.K_SMART_VIEW, checked)
                                .putBoolean(Config.K_PRESET_PREFIX + "smart_view", checked)
                                .commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });

            // Samsung Health & My Collection
            PreferenceCategory healthCat = addCategory(screen, "Samsung Health & My Collection");
            boolean healthAvail = !h.isCategoryDimmed(CompatChecker.CAT_HEALTH_ASSIST);
            boolean healthOn = prefs.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST) || h.isPresetOn("health_assist");
            addSplitSuitePref(healthCat,
                    R.drawable.ic_oui_samsung_health,
                    "Enable Health Assist AI",
                    "Energy Score, Health Assist insights & Mood analysis shortcuts inside Samsung Health",
                    null,
                    healthAvail,
                    healthOn,
                    () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_HEALTH),
                            "Samsung Health", "Mood analysis & shortcuts"),
                    checked -> {
                        prefs.edit()
                                .putBoolean(Config.K_HEALTH_ASSIST, checked)
                                .putBoolean(Config.K_PRESET_PREFIX + "health_assist", checked)
                                .commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });
            addNavigationPref(healthCat,
                    R.drawable.ic_oui_labs_outline,
                    "My Collection",
                    "Manual AI provider settings (" + CollectionsKeyStore.buildEntrySummary(ctx) + ")",
                    null,
                    () -> h.navigateToSubPage(new MyCollectionsAiFragment(),
                            "My Collection", "Manual AI tools"));

            FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                    FullToolsSubFragments.SEC_COMPANIONS,
                    "Companion Samsung APK Matrix (Health, Phone, Smart Mirroring) & Galaxy Labs");
        }
    }

    // ==================== 9. SYSTEM PATCHES & ADVANCED ====================
    public static final class SystemPatchesAdvancedFragment extends ReviewablePrefs {
        @Override
        protected void buildChoices(@NonNull PreferenceScreen screen) {
            final SettingsHost h = host();
            if (h == null) return;
            final SharedPreferences prefs = h.getSpoofPrefs();
            final CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();

            PreferenceCategory patchCat = addCategory(screen, "Zero-Reboot Live Patches");
            FloatingFeaturePatchHelper.PatchStatus ff = FloatingFeaturePatchHelper.probeReadOnly();
            boolean ffReady = ff.aiPatched || ff.bindMounted;
            boolean sepLiteNeedsPatch = device != null && CompatChecker.isSepLiteCategory(device.sepCategory) && !ffReady;
            String ffSummary = sepLiteNeedsPatch
                    ? ("A-series " + device.sepCategory.trim() + " detected \u00b7 Enable sep_basic boost")
                    : (ff.shortLabel() + " \u00b7 " + FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() + " safe tags");
            Preference xmlPref = addBadgeNavigationPref(patchCat,
                    R.drawable.ic_oui_labs_outline,
                    "Galaxy AI configuration",
                    ffSummary,
                    sepLiteNeedsPatch ? getString(R.string.diag_state_needs_setup) : (ffReady ? "Active" : "Off"),
                    sepLiteNeedsPatch ? R.color.oneui_warning : (ffReady ? R.color.oneui_success : R.color.oneui_primary),
                    sepLiteNeedsPatch ? R.color.oneui_warning_container : (ffReady ? R.color.oneui_success_container : R.color.oneui_surface_variant),
                    () -> h.navigateToSubPage(new AiXmlPatchSubFragment(),
                            "Live AI XML Patcher", ff.shortLabel()));
            if (sepLiteNeedsPatch) xmlPref.setDotVisibility(true);

            TorchFixHelper.TorchStatus ts = TorchFixHelper.probeReadOnly();
            boolean torchDim = h.isCategoryDimmed(CompatChecker.CAT_TORCH_FIX);
            addBadgeNavigationPref(patchCat,
                    R.drawable.ic_oui_flashlight,
                    "Torch fix",
                    torchDim ? h.unavailableBadge(CompatChecker.CAT_TORCH_FIX, "Camera XML missing") : ts.shortLabel(),
                    torchDim ? getString(R.string.diag_state_unavailable) : (ts.bindMounted || ts.flagPresent ? "Active" : "Off"),
                    torchDim ? R.color.oneui_warning : (ts.bindMounted || ts.flagPresent ? R.color.oneui_success : R.color.oneui_primary),
                    torchDim ? R.color.oneui_warning_container : (ts.bindMounted || ts.flagPresent ? R.color.oneui_success_container : R.color.oneui_surface_variant),
                    () -> h.navigateToSubPage(new TorchFixSubFragment(), "Torch fix", ts.shortLabel()));

            addNavigationPref(patchCat,
                    R.drawable.ic_oui_settings_outline,
                    "Permanent unlocks",
                    "Check saved One UI settings (Shizuku & one-time root) and restore previous values",
                    null,
                    () -> h.navigateToSubPage(new PermanentUnlocksFragment(),
                            "Permanent unlocks", "What survives a restart"));

            PreferenceCategory advCat = addCategory(screen, "Targets, Sources & Experimental");
            int oneUi = prefs.getInt(Config.K_ONEUI, Config.D_ONEUI);
            int aiVer = prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION);
            addNavigationPref(advCat,
                    R.drawable.ic_oui_star_outline,
                    "Version targets & AI Core",
                    "One UI " + Config.pretty(oneUi) + " \u00b7 AI " + aiVer + " \u00b7 Identity spoof & connected AI",
                    null,
                    () -> h.navigateToSubPage(new GalaxyAiPrefsFragment(),
                            "Version targets & AI Core", FlavorUiBridge.buildGalaxyAiSubtitle(prefs)));

            addNavigationPref(advCat,
                    R.drawable.ic_oui_info_outline,
                    "Feature sources (Galaxy Labs overlap)",
                    "Check whether OneUi Pro or Galaxy Labs controls each feature to avoid conflicts",
                    null,
                    () -> h.navigateToSubPage(new ModuleStatusFragment(),
                            "Feature sources", "OneUi Pro and Galaxy Labs"));

            int riskyOn = 0;
            if (h.isPresetOn("samsung_camera")) riskyOn++;
            if (prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED)) riskyOn++;
            Preference riskyPref = addBadgeNavigationPref(advCat,
                    R.drawable.ic_oui_error,
                    "Experimental presets",
                    riskyOn > 0
                            ? (riskyOn + " risky option" + (riskyOn == 1 ? "" : "s") + " enabled")
                            : "All off (recommended) \u00b7 Samsung Camera and custom scope",
                    riskyOn > 0 ? "Review" : "Off",
                    riskyOn > 0 ? R.color.oneui_warning : R.color.oneui_text_secondary,
                    riskyOn > 0 ? R.color.oneui_warning_container : R.color.oneui_surface_variant,
                    () -> h.navigateToSubPage(AppPresetsSubFragment.newInstance(true),
                            "Experimental presets", "High-risk & custom scopes"));
            if (riskyOn > 0) riskyPref.setDotVisibility(true);

            FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                    FullToolsSubFragments.SEC_COMPANIONS,
                    "OneUi Pro GitHub Releases, Galaxy Labs & built-in zero-reboot modules");
        }
    }
}
