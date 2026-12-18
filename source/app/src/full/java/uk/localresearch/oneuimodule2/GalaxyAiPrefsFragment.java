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
                    "Live Galaxy AI XML Patcher",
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

        // Category 2: Galaxy AI features
        PreferenceCategory suitesCat = addCategory(screen, "Galaxy AI features");

        // 1. AI Select & Ask Bixby
        boolean selAvail = !h.isCategoryDimmed(CompatChecker.CAT_AI_SELECT);
        boolean selOn = h.isPresetOn("aiselect");
        String selSum = !selAvail
                ? h.unavailableBadge(CompatChecker.CAT_AI_SELECT, "Needs Capture 6.3.50+")
                : suiteSummary("Ask Bixby, Smart Capture and compatibility checks", selOn, hooksEnabled);
        addSplitSuitePref(suitesCat,
                R.drawable.ic_oui_bixby,
                "AI Select & Ask Bixby",
                selSum,
                null,
                selAvail,
                selOn,
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_AI_SELECT),
                        "AI Select & Ask Bixby", "Compatibility checks & capture"),
                checked -> {
                    prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "aiselect", checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });

        // 2. Writing & Transcript Assist
        boolean wrAvail = !h.isCategoryDimmed(CompatChecker.CAT_WRITING_TRANSCRIPT);
        boolean wrOn = prefs.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE)
                || h.isPresetOn("writing_assist") || h.isPresetOn("transcript_assist") || h.isPresetOn("bixby");
        String wrSum = !wrAvail
                ? h.unavailableBadge(CompatChecker.CAT_WRITING_TRANSCRIPT, "Keyboard & Recorder missing")
                : suiteSummary("Keyboard, Voice Recorder, Core Services and Bixby", wrOn, hooksEnabled);
        addSplitSuitePref(suitesCat,
                R.drawable.ic_oui_edit,
                "Writing & Transcript Assist",
                wrSum,
                null,
                wrAvail,
                wrOn,
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_WRITING),
                        "Writing & Transcript Assist", "Keyboard, Recorder & Bixby"),
                checked -> {
                    SharedPreferences.Editor ed = prefs.edit().putBoolean(Config.K_AI_ASSIST_SUITE, checked);
                    if (checked) {
                        ed.putBoolean(Config.K_PRESET_PREFIX + "writing_assist", true);
                        ed.putBoolean(Config.K_PRESET_PREFIX + "transcript_assist", true);
                    } else {
                        ed.putBoolean(Config.K_PRESET_PREFIX + "writing_assist", false);
                        ed.putBoolean(Config.K_PRESET_PREFIX + "transcript_assist", false);
                        ed.putBoolean(Config.K_PRESET_PREFIX + "bixby", false);
                    }
                    ed.commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });

        // 3. Photo Assist & Creative Studio
        boolean phAvail = !h.isCategoryDimmed(CompatChecker.CAT_OBJECT_ERASER);
        boolean phOn = prefs.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER)
                || h.isPresetOn("photoeditor");
        String phSum = !phAvail
                ? h.unavailableBadge(CompatChecker.CAT_OBJECT_ERASER, "Photo Editor not found")
                : suiteSummary("Erasers, Best Face, Sketchbook and Cloud Core", phOn, hooksEnabled);
        addSplitSuitePref(suitesCat,
                R.drawable.ic_oui_image_outline,
                "Photo Assist & Creative Studio",
                phSum,
                null,
                phAvail,
                phOn,
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_PHOTO),
                        "Photo Assist & Studio", "Erasers, Best Face & Cloud Core"),
                checked -> {
                    SharedPreferences.Editor ed = prefs.edit().putBoolean(Config.K_OBJECT_ERASER, checked);
                    if (checked) {
                        ed.putBoolean(Config.K_PRESET_PREFIX + "photoeditor", true);
                        ed.putBoolean(Config.K_PRESET_PREFIX + "samsungapps", true);
                    } else {
                        ed.putBoolean(Config.K_PRESET_PREFIX + "photoeditor", false);
                    }
                    ed.commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });

        // 4. Health Assist
        boolean hlAvail = !h.isCategoryDimmed(CompatChecker.CAT_HEALTH_ASSIST);
        boolean hlOn = prefs.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST)
                || h.isPresetOn("health_assist");
        String hlSum = !hlAvail
                ? h.unavailableBadge(CompatChecker.CAT_HEALTH_ASSIST, "Samsung Health missing")
                : suiteSummary("Samsung Health insights and Energy Score", hlOn, hooksEnabled);
        addSplitSuitePref(suitesCat,
                R.drawable.ic_oui_samsung_health,
                "Health Assist",
                hlSum,
                null,
                hlAvail,
                hlOn,
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_HEALTH),
                        "Health Assist", "Samsung Health AI"),
                checked -> {
                    prefs.edit()
                            .putBoolean(Config.K_HEALTH_ASSIST, checked)
                            .putBoolean(Config.K_PRESET_PREFIX + "health_assist", checked)
                            .commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });

        // 5. Now Brief, Now Nudge & Ambient
        boolean nowAvail = !h.isCategoryDimmed(CompatChecker.CAT_NOW_SUITE);
        boolean nowOn = prefs.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE)
                || h.isPresetOn("now_suite");
        String nowSum = !nowAvail
                ? h.unavailableBadge(CompatChecker.CAT_NOW_SUITE, "Smart Suggestions missing")
                : suiteSummary("Personal Data Intelligence, My Collection and Ambient", nowOn, hooksEnabled);
        addSplitSuitePref(suitesCat,
                R.drawable.ic_oui_wallpaper,
                "Now Brief, Now Nudge & Ambient",
                nowSum,
                null,
                nowAvail,
                nowOn,
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_NOW),
                        "Now Brief & Ambient", "PDI, PAC & My Collection"),
                checked -> {
                    prefs.edit()
                            .putBoolean(Config.K_NOW_SUITE, checked)
                            .putBoolean(Config.K_PRESET_PREFIX + "now_suite", checked)
                            .commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });

        // 6. Call, Browsing, Interpreter & Video AI
        boolean moreAvail = !h.isCategoryDimmed(CompatChecker.CAT_MORE_AI);
        boolean moreOn = h.isPresetOn("galaxy_ai_more");
        String moreSum = !moreAvail
                ? h.unavailableBadge(CompatChecker.CAT_MORE_AI, "Requires Android 11+")
                : suiteSummary("Call Assist, Internet, Interpreter, Audio and Video AI", moreOn, hooksEnabled);
        addSplitSuitePref(suitesCat,
                R.drawable.ic_oui_call,
                "Call, Browsing, Interpreter & Video AI",
                moreSum,
                null,
                moreAvail,
                moreOn,
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_MORE_AI),
                        "Call, Browsing & Video AI", "8 Samsung AI apps"),
                checked -> {
                    prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "galaxy_ai_more", checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });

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
                R.drawable.ic_oui_message_bot,
                "ChatGPT fallback (Gemma 4 first)",
                AiRouter.activeRouteSummary(requireContext()),
                null,
                () -> startActivity(new Intent(requireContext(), SuggestionsSettingsActivity.class)));

        boolean glowOn = prefs.getBoolean(Config.K_EDGE_GLOW, Config.D_EDGE_GLOW);
        addSwitchPref(connCat,
                R.drawable.ic_oui_edge_light,
                "Galaxy AI edge glow",
                "Subtle bezel animation on launch and major setup actions",
                glowOn,
                true,
                checked -> prefs.edit().putBoolean(Config.K_EDGE_GLOW, checked).commit());
        addActionPref(connCat,
                R.drawable.ic_oui_star,
                "Preview edge glow",
                "Play the screen-edge aurora animation once",
                null,
                h::previewEdgeGlow);
    }

    private static String suiteSummary(String description, boolean configured, boolean hooksEnabled) {
        return description;
    }
}
