package uk.localresearch.oneuimodule2;

import android.content.Intent;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/**
 * Authentic SESL9 PreferenceFragmentCompat for the System tab.
 * Hides the global module switch and groups independent live patches, System UI & on-device AI,
 * and App Scope Presets clearly by control scope.
 */
public final class SystemPrefsFragment extends BaseSeslPrefsFragment {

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

        // Category 1: One UI System Features (Edge Panel first for easy discovery!)
        PreferenceCategory sysCat = addCategory(screen, "One UI system features");
        addNavigationPref(sysCat, R.drawable.ic_oui_labs_outline,
                "Permanent unlocks", "Check saved One UI settings and restore previous values", null,
                () -> h.navigateToSubPage(new PermanentUnlocksFragment(),
                        "Permanent unlocks", "What survives a restart"));

        boolean edgeMissing = device != null && Config.needsEdgePanelBoost(device.edgeConfig);
        boolean edgeOn = prefs.getBoolean(Config.K_EDGE_PANEL, Config.D_EDGE_PANEL)
                || prefs.getBoolean(Config.K_FF_EDGE_PANEL_BOOST, Config.D_FF_EDGE_PANEL_BOOST)
                || h.isPresetOn("edge_panel");
        String edgeSum;
        if (edgeOn) {
            edgeSum = edgeMissing
                    ? "Enabled \u00b7 Tap to apply live XML & open Edge settings"
                    : "Edge panel add-ons & System UI flags unlocked";
        } else if (edgeMissing) {
            edgeSum = "Disabled in ROM \u00b7 Enable to unlock Edge panels";
        } else {
            edgeSum = "Enabled in ROM \u00b7 Tap for live XML & add-on controls";
        }
        addSplitSuitePref(sysCat,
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
                            .putBoolean(Config.K_FF_EDGE_PANEL_BOOST, checked)
                            .putBoolean(Config.K_PRESET_PREFIX + "edge_panel", checked)
                            .commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });

        boolean hlAvail = !h.isCategoryDimmed(CompatChecker.CAT_HEADLINE);
        boolean hlOn = prefs.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE);
        boolean hlPaused = SysUiCrashGuard.isPaused(requireContext());
        if (hlPaused) {
            Preference hlPref = addBadgeNavigationPref(sysCat,
                    R.drawable.ic_oui_notification_outline,
                    "Headline hook",
                    "Paused by crash-loop guard",
                    getString(R.string.diag_state_failed),
                    R.color.oneui_error, R.color.oneui_error_container,
                    () -> h.navigateToSubPage(new HeadlineSubFragment(),
                            "Samsung Headline", "Crash-loop guard active"));
            hlPref.setDotVisibility(true);
        } else {
            String hlSum = !hlAvail
                    ? h.unavailableBadge(CompatChecker.CAT_HEADLINE, "Requires One UI 9.5")
                    : "Status bar Ongoing Activity pill with crash-loop guard";
            addSplitSuitePref(sysCat,
                    R.drawable.ic_oui_notification_outline,
                    "Headline hook",
                    hlSum,
                    null,
                    hlAvail,
                    hlOn,
                    () -> h.navigateToSubPage(new HeadlineSubFragment(),
                            "Samsung Headline", "Status pill & crash-loop guard"),
                    checked -> {
                        prefs.edit().putBoolean(Config.K_SYSUI_HEADLINE, checked).commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });
        }

        boolean svAvail = !h.isCategoryDimmed(CompatChecker.CAT_SMART_VIEW);
        boolean svOn = prefs.getBoolean(Config.K_SMART_VIEW, Config.D_SMART_VIEW)
                || h.isPresetOn("smart_view");
        String svSum = !svAvail
                ? h.unavailableBadge(CompatChecker.CAT_SMART_VIEW, "Smart Mirroring or Wi-Fi Direct missing")
                : "App Cast, D2D Quick Connect & Continuity inside Smart Mirroring";
        addSwitchPref(sysCat,
                R.drawable.ic_oui_smart_view,
                "Smart View & Cast",
                svSum,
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

        // Category 2: Live System Patches (Zero-Reboot)
        PreferenceCategory repliesCat = addCategory(screen, "Suggestions");
        boolean repliesOn = SuggestionsConfig.prefs(requireContext()).getBoolean(
                SuggestionsConfig.K_ENABLED, SuggestionsConfig.D_ENABLED);
        addNavigationPref(repliesCat,
                R.drawable.ic_oui_message_bot,
                "Smart Replies",
                repliesOn
                        ? (AiRouter.activeRouteSummary(requireContext()))
                        : "On-device reply suggestions with Gemma 4 and rules",
                null,
                () -> startActivity(new Intent(requireContext(), SuggestionsSettingsActivity.class)));

        PreferenceCategory patchCat = addCategory(screen, "Live system patches");

        FloatingFeaturePatchHelper.PatchStatus ff = FloatingFeaturePatchHelper.probeReadOnly();
        boolean ffReady = ff.aiPatched || ff.bindMounted;
        boolean sepLiteNeedsPatch = device != null && CompatChecker.isSepLiteCategory(device.sepCategory) && !ffReady;
        String ffSummary = sepLiteNeedsPatch
                ? ("A-series " + device.sepCategory.trim() + " detected \u00b7 Enable sep_basic boost")
                : (ff.shortLabel() + " \u00b7 " + FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() + " safe tags");
        Preference xmlPref;
        if (sepLiteNeedsPatch) {
            xmlPref = addBadgeNavigationPref(patchCat,
                    R.drawable.ic_oui_labs_outline,
                    "Galaxy AI configuration",
                    ffSummary,
                    getString(R.string.diag_state_needs_setup),
                    R.color.oneui_warning, R.color.oneui_warning_container,
                    () -> h.navigateToSubPage(new AiXmlPatchSubFragment(),
                            "Live AI XML Patcher", ff.shortLabel()));
            xmlPref.setDotVisibility(true);
        } else {
            addNavigationPref(patchCat,
                    R.drawable.ic_oui_labs_outline,
                    "Galaxy AI configuration",
                    ffSummary,
                    null,
                    () -> h.navigateToSubPage(new AiXmlPatchSubFragment(),
                            "Live AI XML Patcher", ff.shortLabel()));
        }

        TorchFixHelper.TorchStatus ts = TorchFixHelper.probeReadOnly();
        boolean torchDim = h.isCategoryDimmed(CompatChecker.CAT_TORCH_FIX);
        if (torchDim) {
            addBadgeNavigationPref(patchCat,
                    R.drawable.ic_oui_flashlight,
                    "Torch fix",
                    h.unavailableBadge(CompatChecker.CAT_TORCH_FIX, "Camera XML missing"),
                    getString(R.string.diag_state_unavailable),
                    R.color.oneui_warning, R.color.oneui_warning_container,
                    () -> h.navigateToSubPage(new TorchFixSubFragment(),
                            "Torch fix", ts.shortLabel()));
        } else {
            addNavigationPref(patchCat,
                    R.drawable.ic_oui_flashlight,
                    "Torch fix",
                    ts.shortLabel(),
                    null,
                    () -> h.navigateToSubPage(new TorchFixSubFragment(),
                            "Torch fix", ts.shortLabel()));
        }

        // Category 3: App Scope Presets
        PreferenceCategory presetCat = addCategory(screen, "App presets");

        int safeOn = 0;
        String[] safeIds = {"test", "camera", "goodlock", "samsungapps", "smart_view", "edge_panel"};
        for (String id : safeIds) {
            if (h.isPresetOn(id)) safeOn++;
        }
        addNavigationPref(presetCat,
                R.drawable.ic_oui_apps_outline,
                "Safe app presets",
                safeOn + " of " + safeIds.length + " enabled \u00b7 Test app, Clock & Weather, Good Lock, Samsung apps, Smart View, Edge",
                null,
                () -> h.navigateToSubPage(AppPresetsSubFragment.newInstance(false),
                        "Safe app presets", "Recommended Samsung presets"));

        int riskyOn = 0;
        for (String id : new String[]{"samsung_camera", "store", "settings"}) {
            if (h.isPresetOn(id)) riskyOn++;
        }
        if (prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED)) riskyOn++;
        if (riskyOn > 0) {
            Preference riskyPref = addBadgeNavigationPref(presetCat,
                    R.drawable.ic_oui_error,
                    "Experimental presets",
                    riskyOn + " risky option" + (riskyOn == 1 ? "" : "s") + " enabled",
                    "Review",
                    R.color.oneui_warning, R.color.oneui_warning_container,
                    () -> h.navigateToSubPage(AppPresetsSubFragment.newInstance(true),
                            "Caution & experimental", "High-risk & custom scopes"));
            riskyPref.setDotVisibility(true);
        } else {
            addNavigationPref(presetCat,
                    R.drawable.ic_oui_error,
                    "Experimental presets",
                    "All off (recommended) \u00b7 Camera, Galaxy Store, Settings and custom scope",
                    null,
                    () -> h.navigateToSubPage(AppPresetsSubFragment.newInstance(true),
                            "Caution & experimental", "High-risk & custom scopes"));
        }
    }
}
