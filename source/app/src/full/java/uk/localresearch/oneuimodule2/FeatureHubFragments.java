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
    public static final class SystemUiFeatureFragment extends BaseSeslPrefsFragment {
        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
            final SettingsHost h = host();
            if (h == null) return;
            final SharedPreferences prefs = h.getSpoofPrefs();
            final Context ctx = requireContext();
            final CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
            final boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_HEADLINE);

            if (SysUiCrashGuard.isPaused(ctx)) {
                PreferenceCategory guardCat = addCategory(screen, "Crash-Loop Protection");
                addActionPref(guardCat,
                        getString(R.string.ui_headline_automatically_paused),
                        getString(R.string.ui_system_ui_restarted_3_times_within_30_2),
                        R.color.oneui_error,
                        () -> h.navigateToSubPage(HeadlineSubFragment.newAdvanced(),
                                "System UI Advanced", "Crash-loop guard, test glows & GUS"));
            }

            GalaxyHeadlineFragment.addEntry(this, addCategory(screen, "Status bar"));

            // Now Bar AGSL glow
            PreferenceCategory nowBarCat = addCategory(screen, "Lock Screen Now Bar");
            boolean nowBarGlowOn = prefs.getBoolean(Config.K_NOW_BAR_AGSL_GLOW, Config.D_NOW_BAR_AGSL_GLOW);
            addSwitchPref(nowBarCat,
                    R.drawable.ic_oui_edge_light,
                    getString(R.string.ui_now_bar_agsl_glow),
                    getString(R.string.ui_draws_samsung_s_extracted_now_bar_agsl),
                    nowBarGlowOn,
                    unlocked,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_NOW_BAR_AGSL_GLOW, checked).commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });
            addSwitchPref(nowBarCat,
                    getString(R.string.ui_squircle_path),
                    getString(R.string.ui_off_uses_roundrect_on_uses_squircle_on),
                    prefs.getBoolean(Config.K_NOW_BAR_AGSL_SQUIRCLE, Config.D_NOW_BAR_AGSL_SQUIRCLE),
                    unlocked && nowBarGlowOn,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_NOW_BAR_AGSL_SQUIRCLE, checked).commit();
                        h.onPrefChanged();
                    });
            addSwitchPref(nowBarCat,
                    getString(R.string.ui_glow_blur),
                    getString(R.string.ui_applies_a_crisp_feathered_hardware_blur_around),
                    prefs.getBoolean(Config.K_NOW_BAR_AGSL_BLUR, Config.D_NOW_BAR_AGSL_BLUR),
                    unlocked && nowBarGlowOn,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_NOW_BAR_AGSL_BLUR, checked).commit();
                        h.onPrefChanged();
                    });

            // Optional Vector effects are independent of the saved phone setting.
            PreferenceCategory hlCat = addCategory(screen, "Gemini Live effects · Vector");
            boolean geminiLiveOn = prefs.getBoolean(Config.K_HEADLINE_GEMINI_LIVE, Config.D_HEADLINE_GEMINI_LIVE);
            boolean googleEnergyOn = prefs.getBoolean(Config.K_HEADLINE_GOOGLE_ENERGY, Config.D_HEADLINE_GOOGLE_ENERGY);
            addSwitchPref(hlCat,
                    R.drawable.ic_oui_notification_outline,
                    getString(R.string.ui_gemini_live_in_headline),
                    getString(R.string.ui_enables_google_ai_agent_flags_and_gemini),
                    geminiLiveOn,
                    unlocked,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_HEADLINE_GEMINI_LIVE, checked).commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });
            addSwitchPref(hlCat,
                    R.drawable.ic_oui_star_outline,
                    getString(R.string.ui_google_energy_glow_gemini_nudge),
                    getString(R.string.ui_applies_google_s_native_16_stop_gemini),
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
                    launchGemini != null ? getString(R.string.ui_open_gemini_live) : getString(R.string.ui_set_up_gemini_api_key),
                    launchGemini != null ? getString(R.string.ui_launch_gemini_to_test_a_live_status)
                            : getString(R.string.ui_connect_your_gemini_api_key_for_proactive),
                    true,
                    launchGemini != null
                            ? () -> safeOpen(h, launchGemini)
                            : () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)
                                    .putExtra("show_gemini_fallback", true))));

            // Edge Panel, Edge Glow & One UI 9.5 Wallpapers
            PreferenceCategory uiCat = addCategory(screen, "Edge Panel, Glow & Wallpapers");
            boolean edgeMissing = device != null && Config.needsEdgePanelBoost(device.edgeConfig);
            boolean edgeOn = prefs.getBoolean(Config.K_EDGE_PANEL, Config.D_EDGE_PANEL)
                    || prefs.getBoolean(Config.K_FF_EDGE_PANEL_BOOST, Config.D_FF_EDGE_PANEL_BOOST)
                    || h.isPresetOn("edge_panel");
            String edgeSum = edgeOn
                    ? (edgeMissing ? "Enabled \u00b7 Tap to apply live XML & open Edge settings"
                            : "Edge panel add-ons & System UI flags unlocked")
                    : (edgeMissing ? "Disabled in ROM \u00b7 Enable to unlock Edge panels"
                            : "Enabled in ROM \u00b7 Tap for live XML & add-on controls");
            addSplitSuitePref(uiCat,
                    R.drawable.ic_oui_edge_panels,
                    getString(R.string.ui_edge_panel),
                    edgeSum,
                    null,
                    true,
                    edgeOn,
                    () -> h.navigateToSubPage(new EdgePanelSubFragment(),
                            "Edge panel", edgeMissing ? "XML unlock & add-ons" : "Enabled in ROM"),
                    checked -> {
                        prefs.edit()
                                .putBoolean(Config.K_EDGE_PANEL, checked)
                                .putBoolean(Config.K_FF_EDGE_PANEL_BOOST, checked)
                                .putBoolean(Config.K_PRESET_PREFIX + "edge_panel", checked)
                                .commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });
            addSwitchPref(uiCat,
                    R.drawable.ic_oui_edge_light,
                    getString(R.string.ui_galaxy_ai_edge_glow),
                    getString(R.string.ui_subtle_bezel_aurora_animation_on_launch_and),
                    prefs.getBoolean(Config.K_EDGE_GLOW, Config.D_EDGE_GLOW),
                    true,
                    checked -> prefs.edit().putBoolean(Config.K_EDGE_GLOW, checked).commit());
            addNavigationPref(uiCat,
                    R.drawable.ic_oui_wallpaper,
                    getString(R.string.ui_galaxy_s27_wallpapers),
                    getString(R.string.ui_phone_dex_and_infinity_live_wallpapers_from),
                    null,
                    () -> h.navigateToSubPage(new WallpaperToolsFragment(),
                            "Wallpapers", "Home and Lock screens"));
            addActionPref(uiCat,
                    R.drawable.ic_oui_restart,
                    getString(R.string.ui_restart_system_ui_now),
                    getString(R.string.ui_reloads_system_ui_once_status_bar_flashes),
                    null,
                    () -> h.promptRestartPackages(Collections.emptyList(), true));

            // Advanced sub-menu
            PreferenceCategory advCat = addCategory(screen, "Advanced");
            Preference advRow = addNavigationPref(advCat,
                    R.drawable.ic_oui_labs_outline,
                    getString(R.string.collections_cat_advanced),
                    getString(R.string.ui_headline_pill_agsl_glow_test_gus_self),
                    SysUiCrashGuard.isPaused(ctx) ? R.color.oneui_error : null,
                    () -> h.navigateToSubPage(HeadlineSubFragment.newAdvanced(),
                            "System UI Advanced", "Test glows, GUS & technical flags"));
            if (SysUiCrashGuard.isPaused(ctx)) advRow.setDotVisibility(true);

            FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                    FullToolsSubFragments.SEC_HOOKS,
                    getString(R.string.ui_vector_zygisknext_lsposed_shizuku_for_system_ui));
        }

        private void safeOpen(SettingsHost h, Intent intent) {
            try { startActivity(intent); }
            catch (RuntimeException e) { h.showToast(getString(R.string.ui_this_shortcut_is_unavailable_on_your_phone)); }
        }
    }

    // ==================== 2. SMART SUGGESTIONS & PROACTIVE ====================
    public static final class ProactiveSmartFeatureFragment extends BaseSeslPrefsFragment {
        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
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
                    aiReady ? getString(R.string.ui_manage_gemini_ai_key) : getString(R.string.ui_connect_gemini_api_key),
                    aiReady ? AiRouter.activeRouteSummary(ctx)
                            : getString(R.string.ui_save_your_free_gemini_api_key_for),
                    true,
                    () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)
                            .putExtra("show_gemini_fallback", true))));

            PreferenceCategory repliesCat = addCategory(screen, "Smart Replies & Now Brief");
            boolean repliesOn = SuggestionsConfig.prefs(ctx).getBoolean(
                    SuggestionsConfig.K_ENABLED, SuggestionsConfig.D_ENABLED);
            addNavigationPref(repliesCat,
                    R.drawable.ic_oui_message_bot,
                    getString(R.string.dest_smart_replies),
                    repliesOn ? AiRouter.activeRouteSummary(ctx)
                            : getString(R.string.ui_on_device_reply_suggestions_with_gemma_4),
                    null,
                    () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));

            boolean nowUnlocked = !h.isCategoryDimmed(CompatChecker.CAT_NOW_SUITE);
            boolean nowOn = prefs.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE) || h.isPresetOn("now_suite");
            InstalledAppIcons.bind(addSplitSuitePref(repliesCat,
                    R.drawable.ic_oui_wallpaper,
                    getString(R.string.ui_enable_now_suite_ai),
                    getString(R.string.ui_daily_now_brief_summaries_now_nudge_cards),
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
                    }), BriefPage.PDI);
            addNavigationPref(repliesCat,
                    R.drawable.ic_oui_notification_outline,
                    BriefPage.TITLE,
                    getString(R.string.ui_summarise_whatsapp_telegram_and_chosen_app_notifications),
                    null,
                    () -> BriefPage.open(h));

            PreferenceCategory advCat = addCategory(screen, "Advanced");
            addNavigationPref(advCat,
                    R.drawable.ic_oui_labs_outline,
                    getString(R.string.collections_cat_advanced),
                    getString(R.string.ui_notification_allowlist_bridge_diagnostics_weather_pde_pac),
                    null,
                    () -> h.navigateToSubPage(new ProactiveAdvancedFragment(),
                            "Smart Suggestions Advanced", "Allowlist, bridge & experiments"));

            FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                    FullToolsSubFragments.SEC_AI,
                    getString(R.string.ui_free_gemini_api_key_gemma_4_e2b));
        }
    }

    public static final class ProactiveAdvancedFragment extends BaseSeslPrefsFragment {
        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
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
                    () -> ProactiveAssistanceFragment.openAllowlist(h));
            boolean aiReady = AiRouter.canUseAi(ctx);
            String bridgeState = SysUiBridge.bridgeConfirmed
                    ? "System UI bridge ACKed"
                    : "System UI bridge not verified yet";
            addValuePref(allowCat, R.drawable.ic_oui_info_outline,
                    getString(R.string.ui_proactive_pipeline_status),
                    (aiReady ? AiRouter.activeRouteSummary(ctx) : "Instant rules active (add a Gemini key for AI replies)")
                            + " \u00b7 " + bridgeState,
                    aiReady ? getString(R.string.ui_ai_ready) : getString(R.string.ui_rules),
                    null);
            addValuePref(allowCat, R.drawable.ic_oui_info_outline,
                    getString(R.string.proactive_tile_hint_title),
                    getString(R.string.proactive_tile_hint_summary),
                    getString(R.string.proactive_tile_hint_value),
                    null);

            PreferenceCategory ready = addCategory(screen, getString(R.string.proactive_cat_readiness));
            addValuePref(ready, 0, getString(R.string.proactive_ready_ai_version),
                    null, ProactiveAssistanceFragment.readAiVersion(), null);
            InstalledAppIcons.bind(addValuePref(ready, 0, getString(R.string.proactive_ready_smartsuggestions),
                    null, ProactiveAssistanceFragment.versionOf(ctx, SmartSuggestionsAiLift.TARGET), null), SmartSuggestionsAiLift.TARGET);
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
            InstalledAppIcons.bind(addSwitchPref(expCat, getString(R.string.ui_pac_daily_brief),
                    dailyReady ? getString(R.string.ui_let_smart_suggestions_request_a_daily_brief)
                            : getString(R.string.ui_enable_now_suite_ai_above_to_use),
                    prefs.getBoolean(Config.AppGate.DAILY_BRIEF.key, false),
                    dailyReady,
                    checked -> {
                        prefs.edit().putBoolean(Config.AppGate.DAILY_BRIEF.key, checked).commit();
                        h.onPrefChanged();
                    }), InstalledAppIcons.PAC);
            InstalledAppIcons.bind(addSwitchPref(expCat, getString(R.string.ui_weather_personal_data_engine_pde),
                    getString(R.string.ui_experimental_hook_forcing_profilefeaturesinfo_getsupportpde_in_samsung),
                    prefs.getBoolean(Config.K_WEATHER_PDE, Config.D_WEATHER_PDE),
                    !h.isCategoryDimmed(CompatChecker.CAT_NOW_SUITE),
                    checked -> {
                        prefs.edit().putBoolean(Config.K_WEATHER_PDE, checked).commit();
                        h.onPrefChanged();
                    }), InstalledAppIcons.WEATHER);
            addNavigationPref(expCat, R.drawable.ic_oui_apps_outline,
                    getString(R.string.ui_more_now_brief_options),
                    getString(R.string.ui_audio_brief_weather_in_the_4_2),
                    null,
                    () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance("brief_options"),
                            "Now brief options", "Smart Suggestions"));
        }
    }

    // ==================== 4b. CAMERA ADVANCED ====================
    public static final class CameraAdvancedFragment extends BaseSeslPrefsFragment {
        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
            final SettingsHost h = host();
            if (h == null) return;
            final SharedPreferences prefs = h.getSpoofPrefs();

            PreferenceCategory patchCat = addCategory(screen, "Camera patches & experimental");
            TorchFixHelper.TorchStatus ts = TorchFixHelper.probeReadOnly();
            boolean torchDim = h.isCategoryDimmed(CompatChecker.CAT_TORCH_FIX);
            addBadgeNavigationPref(patchCat,
                    R.drawable.ic_oui_flashlight,
                    getString(R.string.ui_torch_fix),
                    torchDim ? h.unavailableBadge(CompatChecker.CAT_TORCH_FIX, "Camera XML missing") : ts.shortLabel(),
                    torchDim ? getString(R.string.diag_state_unavailable) : (ts.bindMounted || ts.flagPresent ? getString(R.string.home_status_active) : getString(R.string.proactive_tile_off)),
                    torchDim ? R.color.oneui_warning : (ts.bindMounted || ts.flagPresent ? R.color.oneui_success : R.color.oneui_primary),
                    torchDim ? R.color.oneui_warning_container : (ts.bindMounted || ts.flagPresent ? R.color.oneui_success_container : R.color.oneui_surface_variant),
                    () -> h.navigateToSubPage(new TorchFixSubFragment(), "Torch fix", ts.shortLabel()));

            boolean camPreset = h.isPresetOn("samsung_camera") || prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED);
            addBadgeNavigationPref(patchCat,
                    R.drawable.ic_oui_error,
                    getString(R.string.ui_experimental_presets),
                    camPreset ? getString(R.string.ui_high_risk_preset_enabled_tap_to_review)
                            : getString(R.string.ui_off_recommended_broad_samsung_camera_preset_custom),
                    camPreset ? getString(R.string.pending_review) : getString(R.string.proactive_tile_off),
                    camPreset ? R.color.oneui_warning : R.color.oneui_text_secondary,
                    camPreset ? R.color.oneui_warning_container : R.color.oneui_surface_variant,
                    () -> h.navigateToSubPage(AppPresetsSubFragment.newInstance(true),
                            "Experimental presets", "High-risk & custom scopes"));

            FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                    FullToolsSubFragments.SEC_COMPANIONS,
                    getString(R.string.ui_built_in_torch_fix_companion_apk_matrix));
        }
    }

    // ==================== 6. BIXBY & SAMSUNG INTERNET ====================
    public static final class BixbyInternetFeatureFragment extends BaseSeslPrefsFragment {
        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
            final SettingsHost h = host();
            if (h == null) return;
            final SharedPreferences prefs = h.getSpoofPrefs();
            final Context ctx = requireContext();
            boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_AI_SELECT);

            PreferenceCategory bixCat = addCategory(screen, "Bixby & AI Select");
            InstalledAppIcons.bind(addSwitchPref(bixCat,
                    R.drawable.ic_oui_bixby,
                    getString(R.string.ui_enable_ai_select_ask_bixby),
                    getString(R.string.ui_unlocks_ask_bixby_and_my_collection_ui_2),
                    h.isPresetOn("aiselect"),
                    unlocked,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "aiselect", checked).commit();
                        h.onPrefChanged();
                    }), "com.samsung.android.app.smartcapture", InstalledAppIcons.BIXBY);
            InstalledAppIcons.bind(addSwitchPref(bixCat,
                    R.drawable.ic_oui_bixby,
                    getString(R.string.ui_bixby_ai_voice_wakeup),
                    getString(R.string.ui_applies_ai_safe_bixby_flags_inside_bixby),
                    h.isPresetOn("bixby"),
                    unlocked,
                    checked -> h.togglePresetWithFeatureSync("bixby", checked)), InstalledAppIcons.BIXBY);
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
            InstalledAppIcons.bind(addSwitchPref(netCat,
                    R.drawable.ic_oui_apps_outline,
                    getString(R.string.ui_samsung_internet_developer_menu),
                    getString(R.string.ui_show_developer_settings_in_samsung_internet_or),
                    prefs.getBoolean(Config.K_BROWSER_DEV_MENU, Config.D_BROWSER_DEV_MENU),
                    !h.isCategoryDimmed(CompatChecker.CAT_MORE_AI),
                    checked -> {
                        prefs.edit().putBoolean(Config.K_BROWSER_DEV_MENU, checked).commit();
                        h.onPrefChanged();
                    }), Config.BROWSER, Config.BROWSER_BETA);
            addValuePref(netCat, 0, getString(R.string.bixby_ready_version),
                    null, ProactiveAssistanceFragment.versionOf(ctx, BixbyWebAutomationHooks.TARGET), null);
            addValuePref(netCat, 0, getString(R.string.bixby_ready_browser),
                    null, ProactiveAssistanceFragment.browserVersions(ctx), null);
            addValuePref(netCat, 0, getString(R.string.bixby_ready_automation_api),
                    null, ProactiveAssistanceFragment.sbrowserAutomationApi(ctx), null);
            addActionPref(netCat,
                    R.drawable.ic_oui_restart,
                    getString(R.string.ui_restart_bixby_samsung_internet),
                    getString(R.string.ui_force_stop_capture_bixby_and_samsung_internet),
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
                    getString(R.string.collections_cat_advanced),
                    getString(R.string.ui_bixby_browser_bridge_5_sub_toggles_pac),
                    null,
                    () -> h.navigateToSubPage(new BixbyInternetAdvancedFragment(),
                            "Bixby & Browser Advanced", "Bridge, PAC & root checks"));

            FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                    FullToolsSubFragments.SEC_COMPANIONS,
                    getString(R.string.ui_companion_samsung_apk_matrix_bixby_5_0));
        }
    }

    public static final class BixbyInternetAdvancedFragment extends BaseSeslPrefsFragment {
        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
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
                                .setPositiveButton(getString(R.string.ui_i_understand), (dlg, w) -> {
                                    prefs.edit().putBoolean(Config.K_BIXBY_SBROWSER_CONSENT, true).commit();
                                    h.onPrefChanged();
                                    reloadScreen();
                                })
                                .setNegativeButton(getString(R.string.ui_cancel), (dlg, w) -> reloadScreen()));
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
                    bridgeOn ? getString(R.string.proactive_tile_on) : getString(R.string.proactive_tile_off), null);

            PreferenceCategory pac = addCategory(screen, getString(R.string.proactive_cat_pac));
            InstalledAppIcons.bind(addSwitchPref(pac,
                    R.drawable.ic_oui_labs_outline,
                    getString(R.string.pac_gemini_toggle_title),
                    getString(R.string.pac_gemini_toggle_summary),
                    prefs.getBoolean(Config.K_PAC_GEMINI_PROVIDER, Config.D_PAC_GEMINI_PROVIDER),
                    true,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_PAC_GEMINI_PROVIDER, checked).commit();
                        h.onPrefChanged();
                    }), InstalledAppIcons.PAC);
            String pacVer = ProactiveAssistanceFragment.versionOf(ctx, PacProviderHooks.TARGET);
            boolean pacInstalled = !"not installed".equals(pacVer);
            addValuePref(pac, 0, getString(R.string.pac_ready_version), null, pacVer, null);
            addValuePref(pac, 0, getString(R.string.pac_ready_status),
                    Config.describePacGeminiReadiness(
                            pacInstalled,
                            pacInstalled ? pacVer : null,
                            ProactiveAssistanceFragment.readAiVersion(),
                            prefs.getBoolean(Config.K_PAC_GEMINI_PROVIDER, Config.D_PAC_GEMINI_PROVIDER)),
                    pacInstalled ? getString(R.string.gemma_badge_installed) : getString(R.string.ui_missing), null);
            addValuePref(pac, 0, getString(R.string.pac_scope_hint), null, "Vector", null);

            PreferenceCategory rootCat = addCategory(screen, "Ask Bixby & Root Checks");
            addNavigationPref(rootCat,
                    R.drawable.ic_oui_security_outline,
                    getString(R.string.ui_ask_bixby_compatibility_root_check),
                    getString(R.string.ui_inspect_all_3_ask_bixby_gates_check),
                    null,
                    () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_AI_SELECT),
                            "Ask Bixby Diagnostics", "3-gate check & root probe"));
        }
    }

    // ==================== 7. PHONE, MEDIA & HEALTH ====================
    public static final class PhoneMediaHealthFragment extends BaseSeslPrefsFragment {
        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
            final SettingsHost h = host();
            if (h == null) return;
            final SharedPreferences prefs = h.getSpoofPrefs();
            final Context ctx = requireContext();

            // Calls & Interpreter
            PreferenceCategory callCat = addCategory(screen, "Phone, Calls & Interpreter");
            boolean moreUnlocked = !h.isCategoryDimmed(CompatChecker.CAT_MORE_AI);
            InstalledAppIcons.bind(addSwitchPref(callCat,
                    R.drawable.ic_oui_call,
                    getString(R.string.ui_enable_call_browsing_interpreter_video_ai),
                    getString(R.string.ui_call_assist_in_call_ui_live_translate),
                    h.isPresetOn("galaxy_ai_more"),
                    moreUnlocked,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "galaxy_ai_more", checked).commit();
                        h.onPrefChanged();
                    }), InstalledAppIcons.PHONE);
            androidx.preference.SwitchPreferenceCompat callRecPref = addSwitchPref(callCat,
                    getString(R.string.ui_record_calls_in_other_apps_csc),
                    getString(R.string.ui_off_by_default_hooks_cscfeature_voicecall_configrecording_2),
                    prefs.getBoolean(Config.K_CALL_RECORDING_OTHER_APPS, Config.D_CALL_RECORDING_OTHER_APPS),
                    moreUnlocked,
                    null);
            InstalledAppIcons.bind(callRecPref, InstalledAppIcons.PHONE);
            callRecPref.setOnPreferenceChangeListener((pref, next) -> {
                boolean wantOn = Boolean.TRUE.equals(next);
                if (!wantOn) {
                    prefs.edit().putBoolean(Config.K_CALL_RECORDING_OTHER_APPS, false).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    return true;
                }
                SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                        .setTitle(getString(R.string.ui_enable_call_recording_override))
                        .setMessage(getString(R.string.ui_this_hooks_cscfeature_voicecall_configrecording_to_expose))
                        .setNegativeButton(getString(R.string.ui_cancel), null)
                        .setPositiveButton(getString(R.string.ui_enable), (d, w) -> {
                            if (!isAdded()) return;
                            prefs.edit().putBoolean(Config.K_CALL_RECORDING_OTHER_APPS, true).commit();
                            h.onPrefChanged();
                            reloadScreen();
                        }));
                return false;
            });
            addNavigationPref(callCat,
                    R.drawable.ic_oui_info_outline,
                    getString(R.string.ui_interpreter_calls_video_details),
                    getString(R.string.ui_detected_samsung_phone_interpreter_studio_audio_eraser),
                    null,
                    () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_MORE_AI),
                            "Calls, Interpreter & Video", "Packages & technical flags"));

            // Smart View & Cast
            PreferenceCategory mediaCat = addCategory(screen, "Smart View & Cast");
            boolean svAvail = !h.isCategoryDimmed(CompatChecker.CAT_SMART_VIEW);
            boolean svOn = prefs.getBoolean(Config.K_SMART_VIEW, Config.D_SMART_VIEW) || h.isPresetOn("smart_view");
            InstalledAppIcons.bind(addSwitchPref(mediaCat,
                    R.drawable.ic_oui_smart_view,
                    getString(R.string.ui_smart_view_cast),
                    svAvail ? getString(R.string.ui_app_cast_d2d_quick_connect_continuity_inside)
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
                    }), InstalledAppIcons.SMART_VIEW);

            // Samsung Health & My Collection
            PreferenceCategory healthCat = addCategory(screen, "Samsung Health & My Collection");
            boolean healthAvail = !h.isCategoryDimmed(CompatChecker.CAT_HEALTH_ASSIST);
            boolean healthOn = prefs.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST) || h.isPresetOn("health_assist");
            InstalledAppIcons.bind(addSplitSuitePref(healthCat,
                    R.drawable.ic_oui_samsung_health,
                    getString(R.string.ui_enable_health_assist_ai),
                    getString(R.string.ui_energy_score_health_assist_insights_mood_analysis),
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
                    }), HealthShortcut.PACKAGE);
            InstalledAppIcons.bind(addNavigationPref(healthCat,
                    R.drawable.ic_oui_labs_outline,
                    getString(R.string.ui_my_collection),
                    "Manual AI provider settings (" + CollectionsKeyStore.buildEntrySummary(ctx) + ")",
                    null,
                    () -> h.navigateToSubPage(new MyCollectionsAiFragment(),
                            "My Collection", "Manual AI tools")), InstalledAppIcons.MEMORY);

            FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                    FullToolsSubFragments.SEC_COMPANIONS,
                    getString(R.string.ui_companion_samsung_apk_matrix_health_phone_smart));
        }
    }

    // ==================== 9. SYSTEM PATCHES & ADVANCED ====================
    public static final class SystemPatchesAdvancedFragment extends BaseSeslPrefsFragment {
        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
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
                    getString(R.string.ui_galaxy_ai_configuration),
                    ffSummary,
                    sepLiteNeedsPatch ? getString(R.string.diag_state_needs_setup) : (ffReady ? getString(R.string.home_status_active) : getString(R.string.proactive_tile_off)),
                    sepLiteNeedsPatch ? R.color.oneui_warning : (ffReady ? R.color.oneui_success : R.color.oneui_primary),
                    sepLiteNeedsPatch ? R.color.oneui_warning_container : (ffReady ? R.color.oneui_success_container : R.color.oneui_surface_variant),
                    () -> h.navigateToSubPage(new AiXmlPatchSubFragment(),
                            "Live AI XML Patcher", ff.shortLabel()));
            if (sepLiteNeedsPatch) xmlPref.setDotVisibility(true);

            TorchFixHelper.TorchStatus ts = TorchFixHelper.probeReadOnly();
            boolean torchDim = h.isCategoryDimmed(CompatChecker.CAT_TORCH_FIX);
            addBadgeNavigationPref(patchCat,
                    R.drawable.ic_oui_flashlight,
                    getString(R.string.ui_torch_fix),
                    torchDim ? h.unavailableBadge(CompatChecker.CAT_TORCH_FIX, "Camera XML missing") : ts.shortLabel(),
                    torchDim ? getString(R.string.diag_state_unavailable) : (ts.bindMounted || ts.flagPresent ? getString(R.string.home_status_active) : getString(R.string.proactive_tile_off)),
                    torchDim ? R.color.oneui_warning : (ts.bindMounted || ts.flagPresent ? R.color.oneui_success : R.color.oneui_primary),
                    torchDim ? R.color.oneui_warning_container : (ts.bindMounted || ts.flagPresent ? R.color.oneui_success_container : R.color.oneui_surface_variant),
                    () -> h.navigateToSubPage(new TorchFixSubFragment(), "Torch fix", ts.shortLabel()));

            addNavigationPref(patchCat,
                    R.drawable.ic_oui_settings_outline,
                    getString(R.string.ui_permanent_unlocks),
                    getString(R.string.ui_check_saved_one_ui_settings_shizuku_one),
                    null,
                    () -> h.navigateToSubPage(new PermanentUnlocksFragment(),
                            "Permanent unlocks", "What survives a restart"));

            PreferenceCategory advCat = addCategory(screen, "Targets, Sources & Experimental");
            int oneUi = prefs.getInt(Config.K_ONEUI, Config.D_ONEUI);
            int aiVer = prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION);
            addNavigationPref(advCat,
                    R.drawable.ic_oui_star_outline,
                    getString(R.string.ui_version_targets_ai_core),
                    "One UI " + Config.pretty(oneUi) + " \u00b7 AI " + aiVer + " \u00b7 Identity spoof & connected AI",
                    null,
                    () -> h.navigateToSubPage(new GalaxyAiPrefsFragment(),
                            "Version targets & AI Core", FlavorUiBridge.buildGalaxyAiSubtitle(prefs)));

            addNavigationPref(advCat,
                    R.drawable.ic_oui_info_outline,
                    getString(R.string.ui_feature_sources_galaxy_labs_overlap),
                    getString(R.string.ui_check_whether_oneui_pro_or_galaxy_labs),
                    null,
                    () -> h.navigateToSubPage(new ModuleStatusFragment(),
                            "Feature sources", "OneUi Pro and Galaxy Labs"));

            int riskyOn = 0;
            if (h.isPresetOn("samsung_camera")) riskyOn++;
            if (prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED)) riskyOn++;
            Preference riskyPref = addBadgeNavigationPref(advCat,
                    R.drawable.ic_oui_error,
                    getString(R.string.ui_experimental_presets),
                    riskyOn > 0
                            ? (riskyOn + " risky option" + (riskyOn == 1 ? "" : "s") + " enabled")
                            : getString(R.string.ui_all_off_recommended_samsung_camera_and_custom),
                    riskyOn > 0 ? getString(R.string.pending_review) : getString(R.string.proactive_tile_off),
                    riskyOn > 0 ? R.color.oneui_warning : R.color.oneui_text_secondary,
                    riskyOn > 0 ? R.color.oneui_warning_container : R.color.oneui_surface_variant,
                    () -> h.navigateToSubPage(AppPresetsSubFragment.newInstance(true),
                            "Experimental presets", "High-risk & custom scopes"));
            if (riskyOn > 0) riskyPref.setDotVisibility(true);

            FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                    FullToolsSubFragments.SEC_COMPANIONS,
                    getString(R.string.ui_oneui_pro_github_releases_galaxy_labs_built));
        }
    }
}
