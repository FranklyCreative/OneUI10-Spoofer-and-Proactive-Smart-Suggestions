package uk.localresearch.oneuimodule2;

import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/**
 * Authentic SESL9 PreferenceFragmentCompat for the Galaxy AI tab.
 * Uses Samsung Settings split rows (SeslSwitchPreferenceScreen) so users can quick-toggle
 * or tap into each suite's dedicated uncluttered sub-page.
 */
public final class GalaxyAiPrefsFragment extends BaseSeslPrefsFragment {

    @Override
    protected boolean isTopLevelTab() {
        return true;
    }

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        final SettingsHost h = host();
        if (h == null) return;
        final SharedPreferences prefs = h.getSpoofPrefs();
        final CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();

        // Conditional ROM XML prerequisite shortcuts when stock ROM lacks Galaxy AI tags
        if (device != null && !device.floatingXmlPatched) {
            PreferenceCategory reqCat = addCategory(screen, "Recommended first step");
            Preference xmlShortcut = addActionPref(reqCat,
                    R.drawable.ic_oui_labs_outline,
                    "Live Galaxy AI XML Patcher",
                    "ROM lacks built-in AI XML tags. Apply " + FloatingFeaturePatchHelper.SAFE_AI_TAGS.size()
                            + " safe tags live (no reboot) to unlock Settings > Galaxy AI.",
                    R.color.oneui_warning,
                    () -> h.navigateToSubPage(new AiXmlPatchSubFragment(),
                            "Live AI XML Patcher", FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() + " safe tags \u00b7 zero reboot"));
            xmlShortcut.setDotVisibility(true);

            addActionPref(reqCat,
                    R.drawable.ic_oui_checkbox_checked_outline,
                    "Scope Checklist",
                    "View the exact installed apps to tick in Vector or LSPosed",
                    R.color.oneui_primary,
                    () -> h.navigateToSubPage(new ScopeChecklistFragment(),
                            "Scope Checklist", "Installed apps to tick"));
        }

        // Category 1: AI Core & Spoof Version
        PreferenceCategory coreCat = addCategory(screen, "AI Core & Spoof Version");
        boolean aiVersionOn = prefs.getBoolean(Config.K_AI_VERSION_ON, Config.D_AI_VERSION_ON);
        int aiVer = prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION);
        int oneUi = prefs.getInt(Config.K_ONEUI, Config.D_ONEUI);
        int sep = prefs.getInt(Config.K_SEP, Config.D_SEP);
        boolean modelOn = prefs.getBoolean(Config.K_MODEL_ON, Config.D_MODEL_ON);
        boolean coreAvail = !h.isCategoryDimmed(CompatChecker.CAT_AI_CORE);

        String coreSummary = !coreAvail
                ? (h.unavailableBadge(CompatChecker.CAT_AI_CORE, "Requires Android 11+") + " \u00b7 Tap to inspect")
                : (aiVersionOn
                ? ("AI " + aiVer + " \u00b7 One UI " + Config.pretty(oneUi) + " \u00b7 SEP " + sep
                + (modelOn ? (" \u00b7 " + prefs.getString(Config.K_MODEL, Config.D_MODEL)) : ""))
                : "AI version spoof off \u00b7 Tap for custom targets & identity");

        addSplitSuitePref(coreCat,
                R.drawable.ic_oui_star_outline,
                "AI Core, Target Versions & Identity",
                coreSummary,
                aiVersionOn && coreAvail ? R.color.oneui_primary : null,
                coreAvail,
                aiVersionOn,
                () -> h.navigateToSubPage(new AiCoreSubFragment(),
                        "AI Core & Version Spoof", "AI " + aiVer + " \u00b7 One UI " + Config.pretty(oneUi)),
                checked -> {
                    prefs.edit().putBoolean(Config.K_AI_VERSION_ON, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });

        // Category 2: Galaxy AI Suites (each opens a dedicated SESL9 sub-page)
        PreferenceCategory suitesCat = addCategory(screen, "Galaxy AI Suites");

        // 1. AI Select & Ask Bixby
        boolean selAvail = !h.isCategoryDimmed(CompatChecker.CAT_AI_SELECT);
        boolean selOn = h.isPresetOn("aiselect");
        String selSum = !selAvail
                ? (h.unavailableBadge(CompatChecker.CAT_AI_SELECT, "Needs Capture 6.3.50+") + " \u00b7 Tap to inspect")
                : (selOn ? "Active \u00b7 Ask Bixby, Smart Capture & 3-gate diagnostics"
                : "Off \u00b7 Tap for 3-gate Ask Bixby diagnostics");
        addSplitSuitePref(suitesCat,
                R.drawable.ic_oui_bixby,
                "AI Select & Ask Bixby",
                selSum,
                selAvail && selOn ? R.color.oneui_primary : null,
                selAvail,
                selOn,
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_AI_SELECT),
                        "AI Select & Ask Bixby", "3-gate diagnostics & capture"),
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
                ? (h.unavailableBadge(CompatChecker.CAT_WRITING_TRANSCRIPT, "Keyboard & Recorder missing") + " \u00b7 Tap to inspect")
                : (wrOn ? "Active \u00b7 Keyboard, Voice Recorder, SCS, IntelliVoice & Bixby"
                : "Off (opt-in) \u00b7 AI-safe mode");
        addSplitSuitePref(suitesCat,
                R.drawable.ic_oui_edit,
                "Writing & Transcript Assist",
                wrSum,
                wrAvail && wrOn ? R.color.oneui_primary : null,
                wrAvail,
                wrOn,
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_WRITING),
                        "Writing & Transcript Assist", "Keyboard, Recorder, SCS & Bixby"),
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
                ? (h.unavailableBadge(CompatChecker.CAT_OBJECT_ERASER, "Photo Editor not found") + " \u00b7 Tap to inspect")
                : (phOn ? "Active \u00b7 Erasers, Best Face, Sketchbook, Cloud Core & AI Core"
                : "Off (opt-in) \u00b7 AI-safe mode");
        addSplitSuitePref(suitesCat,
                R.drawable.ic_oui_image_outline,
                "Photo Assist & Creative Studio",
                phSum,
                phAvail && phOn ? R.color.oneui_primary : null,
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
                ? (h.unavailableBadge(CompatChecker.CAT_HEALTH_ASSIST, "Samsung Health missing") + " \u00b7 Tap to inspect")
                : (hlOn ? "Active \u00b7 Samsung Health wellness & Energy Score AI"
                : "Off (opt-in) \u00b7 AI-safe mode");
        addSplitSuitePref(suitesCat,
                R.drawable.ic_oui_samsung_health,
                "Health Assist",
                hlSum,
                hlAvail && hlOn ? R.color.oneui_primary : null,
                hlAvail,
                hlOn,
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_HEALTH),
                        "Health Assist", "Samsung Health AI flags"),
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
                ? (h.unavailableBadge(CompatChecker.CAT_NOW_SUITE, "Smart Suggestions missing") + " \u00b7 Tap to inspect")
                : (nowOn ? "Active \u00b7 PDI, Personal Agent Core, My Collection & Dressroom"
                : "Off (opt-in) \u00b7 AI-safe mode");
        addSplitSuitePref(suitesCat,
                R.drawable.ic_oui_wallpaper,
                "Now Brief, Now Nudge & Ambient",
                nowSum,
                nowAvail && nowOn ? R.color.oneui_primary : null,
                nowAvail,
                nowOn,
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_NOW),
                        "Now Brief & Ambient", "PDI, PAC, My Collection & Dressroom"),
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
                ? (h.unavailableBadge(CompatChecker.CAT_MORE_AI, "Requires Android 11+") + " \u00b7 Tap to inspect")
                : (moreOn ? "Active \u00b7 Call Assist, In-Call UI, Browser, Interpreter, Audio & Video AI"
                : "Off (opt-in) \u00b7 AI-safe mode");
        addSplitSuitePref(suitesCat,
                R.drawable.ic_oui_call,
                "Call, Browsing, Interpreter & Video AI",
                moreSum,
                moreAvail && moreOn ? R.color.oneui_primary : null,
                moreAvail,
                moreOn,
                () -> h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_MORE_AI),
                        "Call, Browsing & Video AI", "8 Samsung AI packages"),
                checked -> {
                    prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "galaxy_ai_more", checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });

        // Category 3: Galaxy AI Screen-Edge Glow
        PreferenceCategory glowCat = addCategory(screen, "Galaxy AI Screen-Edge Glow");
        boolean glowOn = prefs.getBoolean(Config.K_EDGE_GLOW, Config.D_EDGE_GLOW);
        addSwitchPref(glowCat,
                R.drawable.ic_oui_edge_light,
                "Galaxy AI Edge Glow",
                "Subtle screen-edge aurora pulse when opening or saving changes",
                glowOn,
                true,
                checked -> {
                    prefs.edit().putBoolean(Config.K_EDGE_GLOW, checked).commit();
                    if (checked) h.pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                    else h.pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                });
        addActionPref(glowCat,
                R.drawable.ic_oui_star,
                "Preview Edge Glow",
                "Play the Galaxy AI screen-edge animation once",
                R.color.oneui_primary,
                h::previewEdgeGlow);
    }
}
