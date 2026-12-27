package uk.localresearch.oneuimodule2;

import android.content.Intent;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/**
 * Authentic SESL9 PreferenceFragmentCompat for the Galaxy AI tab.
 * Hides the global module switch, shows a compact contextual banner when hooks are off,
 * clearly separates Device software from Target software, removes noisy Active prefixes,
 * and hosts the new AI connections -> My Collections AI entry.
 */
public final class GalaxyAiPrefsFragment extends BaseSeslPrefsFragment {

    @Override
    protected boolean isTopLevelTab() {
        return false;
    }

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        final SettingsHost h = host();
        if (h == null) return;
        final SharedPreferences prefs = h.getSpoofPrefs();
        final CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
        final boolean hooksEnabled = prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED);

        // Contextual banner when module hooks are intentionally disabled
        if (!hooksEnabled) {
            PreferenceCategory pausedCat = addCategory(screen, null);
            final boolean canEnableDirectly = h.isModuleHookActive();
            addNoticeCardPref(pausedCat,
                    R.drawable.ic_oui_info_outline,
                    R.color.oneui_surface,
                    R.color.oneui_text_primary,
                    getString(R.string.ai_hooks_off_title),
                    getString(R.string.ai_hooks_off_body),
                    getString(canEnableDirectly ? R.string.ai_hooks_off_enable : R.string.ai_hooks_off_action),
                    () -> {
                        if (canEnableDirectly) {
                            prefs.edit().putBoolean(Config.K_ENABLED, true).commit();
                            h.onPrefChanged();
                            h.pulseGlow(AiEdgeGlowOverlay.PulseKind.SETUP);
                            reloadScreen();
                        } else {
                            h.selectTab(R.id.nav_home);
                        }
                    },
                    canEnableDirectly ? getString(R.string.ai_hooks_off_action) : null,
                    canEnableDirectly ? () -> h.selectTab(R.id.nav_home) : null);
        }

        // Conditional ROM XML prerequisite shortcut when stock ROM lacks Galaxy AI tags
        if (device != null && !device.floatingXmlPatched
                && !FloatingFeaturePatchHelper.probeReadOnly().bindMounted) {
            PreferenceCategory reqCat = addCategory(screen, "Recommended first step");
            Preference xmlShortcut = addBadgeNavigationPref(reqCat,
                    R.drawable.ic_oui_labs_outline,
                    getString(R.string.ui_live_galaxy_ai_xml_patcher),
                    "Apply " + FloatingFeaturePatchHelper.SAFE_AI_TAGS.size()
                            + " safe flags live to unlock Settings > Galaxy AI",
                    getString(R.string.diag_state_needs_setup),
                    R.color.oneui_warning, R.color.oneui_warning_container,
                    () -> h.navigateToSubPage(new AiXmlPatchSubFragment(),
                            "Live AI XML Patcher", FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() + " safe tags \u00b7 zero reboot"));
            xmlShortcut.setDotVisibility(true);
        }

        // Category 1: Core AI unlock
        PreferenceCategory coreCat = addCategory(screen, "Core AI unlock");
        addValuePref(coreCat,
                R.drawable.ic_oui_device_outline,
                getString(R.string.ai_device_software),
                null,
                FlavorUiBridge.formatDeviceSoftwareFull(device),
                null);

        boolean aiVersionOn = prefs.getBoolean(Config.K_AI_VERSION_ON, Config.D_AI_VERSION_ON);
        int aiVer = prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION);
        int oneUi = prefs.getInt(Config.K_ONEUI, Config.D_ONEUI);
        boolean coreAvail = !h.isCategoryDimmed(CompatChecker.CAT_AI_CORE);

        String targetSummary;
        if (!coreAvail) {
            targetSummary = h.unavailableBadge(CompatChecker.CAT_AI_CORE, "Requires Android 11+");
        } else if (aiVersionOn) {
            targetSummary = "One UI " + Config.pretty(oneUi) + " \u00b7 AI " + aiVer;
        } else {
            targetSummary = "Version spoofing off \u00b7 Tap for targets & identity";
        }

        addSplitSuitePref(coreCat,
                R.drawable.ic_oui_star_outline,
                getString(R.string.ai_target_software),
                targetSummary,
                null,
                coreAvail,
                aiVersionOn,
                () -> h.navigateToSubPage(new AiCoreSubFragment(),
                        "AI Core & versions", "One UI " + Config.pretty(oneUi) + " \u00b7 AI " + aiVer),
                checked -> {
                    prefs.edit().putBoolean(Config.K_AI_VERSION_ON, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });

        // Category 2: App features live in Features tab
        PreferenceCategory appsCat = addCategory(screen, "App features");
        addNavigationPref(appsCat,
                R.drawable.ic_oui_apps_outline,
                getString(R.string.ui_browse_samsung_app_features),
                FlavorUiBridge.countEnabledGalaxyAiSuites(prefs)
                        + " of 7 suites configured \u00b7 Open the Features tab to manage each Samsung app",
                null,
                () -> h.selectTab(R.id.nav_system));

        // Category 3: Connected AI & visuals
        PreferenceCategory connCat = addCategory(screen, "Connected AI & visuals");
        String bridgeSummary = CollectionsKeyStore.buildEntrySummary(requireContext());
        addNavigationPref(connCat,
                R.drawable.ic_oui_labs_outline,
                getString(R.string.dest_collections_ai),
                bridgeSummary,
                null,
                () -> h.navigateToSubPage(new MyCollectionsAiFragment(),
                        getString(R.string.dest_collections_ai),
                        getString(R.string.sub_collections_ai)));
        addNavigationPref(connCat,
                R.drawable.ic_oui_star_outline,
                getString(R.string.ui_gemini_fallback_gemma_4_first),
                GeminiAuthStore.isFallbackActive(requireContext())
                        ? AiRouter.activeRouteSummary(requireContext())
                        : getString(R.string.ui_off_by_default_user_supplied_gemini_api),
                null,
                () -> startActivity(new Intent(requireContext(), SuggestionsSettingsActivity.class)));
        addNavigationPref(connCat,
                R.drawable.ic_oui_message_bot,
                getString(R.string.ui_chatgpt_fallback_gemma_4_first),
                AiRouter.activeRouteSummary(requireContext()),
                null,
                () -> startActivity(new Intent(requireContext(), SuggestionsSettingsActivity.class)));

        boolean glowOn = prefs.getBoolean(Config.K_EDGE_GLOW, Config.D_EDGE_GLOW);
        addSwitchPref(connCat,
                R.drawable.ic_oui_edge_light,
                getString(R.string.ui_galaxy_ai_edge_glow),
                getString(R.string.ui_subtle_bezel_animation_on_launch_and_major),
                glowOn,
                true,
                checked -> prefs.edit().putBoolean(Config.K_EDGE_GLOW, checked).commit());
        addActionPref(connCat,
                R.drawable.ic_oui_star,
                getString(R.string.ui_preview_edge_glow),
                getString(R.string.ui_play_the_screen_edge_aurora_animation_once),
                null,
                h::previewEdgeGlow);
    }
}
