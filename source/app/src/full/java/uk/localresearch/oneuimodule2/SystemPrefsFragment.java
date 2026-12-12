package uk.localresearch.oneuimodule2;

import android.content.Intent;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/**
 * Authentic SESL9 PreferenceFragmentCompat for the System tab.
 * Routes cleanly into dedicated sub-pages for Live AI XML Patcher, Built-in Torch Fix,
 * Samsung Headline, Proactive Smart Replies, Safe App Presets, and Caution/Experimental Presets.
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

        // Category 1: Live System Patchers (Zero-Reboot)
        PreferenceCategory patchCat = addCategory(screen, "Live System Patchers");

        FloatingFeaturePatchHelper.PatchStatus ff = FloatingFeaturePatchHelper.probeReadOnly();
        boolean ffReady = ff.aiPatched || ff.bindMounted;
        boolean sepLiteNeedsPatch = device != null && CompatChecker.isSepLiteCategory(device.sepCategory) && !ffReady;
        String ffSummary = sepLiteNeedsPatch
                ? ("A-series " + device.sepCategory.trim() + " detected \u00b7 Enable sep_basic boost & apply live")
                : (ff.shortLabel() + " \u00b7 " + FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() + " safe Galaxy AI tags");
        Integer ffColor = ffReady ? Integer.valueOf(R.color.oneui_success)
                : (sepLiteNeedsPatch ? Integer.valueOf(R.color.oneui_warning) : null);
        Preference xmlPref = addActionPref(patchCat,
                R.drawable.ic_oui_labs_outline,
                "Live Galaxy AI XML Patcher",
                ffSummary,
                ffColor,
                () -> h.navigateToSubPage(new AiXmlPatchSubFragment(),
                        "Live AI XML Patcher", ff.shortLabel()));
        if (sepLiteNeedsPatch) xmlPref.setDotVisibility(true);

        TorchFixHelper.TorchStatus ts = TorchFixHelper.probeReadOnly();
        boolean torchReady = ts.flagPresent || ts.bindMounted;
        boolean torchDim = h.isCategoryDimmed(CompatChecker.CAT_TORCH_FIX);
        String torchSum = torchDim
                ? (h.unavailableBadge(CompatChecker.CAT_TORCH_FIX, "Camera XML missing") + " \u00b7 Tap to inspect")
                : ts.shortLabel();
        Integer torchColor = torchDim ? Integer.valueOf(R.color.oneui_warning)
                : (torchReady ? Integer.valueOf(R.color.oneui_success) : null);
        addActionPref(patchCat,
                R.drawable.ic_oui_flashlight,
                "Built-in Torch Fix",
                torchSum,
                torchColor,
                () -> h.navigateToSubPage(new TorchFixSubFragment(),
                        "Built-in Torch Fix", ts.shortLabel()));

        // Category 2: System UI & On-Device AI
        PreferenceCategory sysCat = addCategory(screen, "System UI & On-Device AI");

        boolean hlAvail = !h.isCategoryDimmed(CompatChecker.CAT_HEADLINE);
        boolean hlOn = prefs.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE);
        boolean hlPaused = SysUiCrashGuard.isPaused(requireContext());
        String hlSum;
        Integer hlColor = null;
        if (hlPaused) {
            hlSum = "Paused by crash-loop guard \u00b7 Tap to inspect";
            hlColor = R.color.oneui_error;
        } else if (!hlAvail) {
            hlSum = h.unavailableBadge(CompatChecker.CAT_HEADLINE, "Requires One UI 9.5") + " \u00b7 Tap to inspect";
            hlColor = R.color.oneui_warning;
        } else if (hlOn) {
            hlSum = "Active \u00b7 One UI 9.5 System UI status pill";
            hlColor = R.color.oneui_primary;
        } else {
            hlSum = "Off (opt-in) \u00b7 One UI 9.5 guard & crash-loop protection";
        }
        Preference hlPref = addSplitSuitePref(sysCat,
                R.drawable.ic_oui_notification_outline,
                "Samsung Headline System UI Pill",
                hlSum,
                hlColor,
                hlAvail && !hlPaused,
                hlOn,
                () -> h.navigateToSubPage(new HeadlineSubFragment(),
                        "Samsung Headline", "System UI pill & crash-loop guard"),
                checked -> {
                    prefs.edit().putBoolean(Config.K_SYSUI_HEADLINE, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        if (hlPaused) hlPref.setDotVisibility(true);

        boolean repliesOn = SuggestionsConfig.prefs(requireContext()).getBoolean(
                SuggestionsConfig.K_ENABLED, SuggestionsConfig.D_ENABLED);
        addActionPref(sysCat,
                R.drawable.ic_oui_message_bot,
                "Proactive Smart Replies & Gemma 4",
                repliesOn ? "Active \u00b7 Local rules & on-device Gemma 4" : "Off \u00b7 Configure local rules & on-device Gemma 4",
                repliesOn ? R.color.oneui_primary : null,
                () -> startActivity(new Intent(requireContext(), SuggestionsSettingsActivity.class)));

        // Category 3: App Scope Presets
        PreferenceCategory presetCat = addCategory(screen, "App Scope Presets");

        int safeOn = 0;
        String[] safeIds = {"test", "camera", "goodlock", "samsungapps"};
        for (String id : safeIds) {
            if (h.isPresetOn(id)) safeOn++;
        }
        addActionPref(presetCat,
                R.drawable.ic_oui_apps_outline,
                "Safe App Presets",
                safeOn + " of " + safeIds.length + " enabled \u00b7 Test app, Clock & Weather, Good Lock, Samsung Apps",
                safeOn > 0 ? R.color.oneui_primary : null,
                () -> h.navigateToSubPage(AppPresetsSubFragment.newInstance(false),
                        "Safe App Presets", "Recommended Samsung presets"));

        int riskyOn = 0;
        for (String id : new String[]{"samsung_camera", "store", "settings"}) {
            if (h.isPresetOn(id)) riskyOn++;
        }
        if (prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED)) riskyOn++;
        String riskySum = riskyOn > 0
                ? (riskyOn + " risky option" + (riskyOn == 1 ? "" : "s") + " active \u00b7 Tap to review or disable")
                : "All off (recommended) \u00b7 Camera, Galaxy Store, Settings & custom scope";
        Preference riskyPref = addActionPref(presetCat,
                R.drawable.ic_oui_error,
                "Caution & Experimental Presets",
                riskySum,
                riskyOn > 0 ? R.color.oneui_warning : null,
                () -> h.navigateToSubPage(AppPresetsSubFragment.newInstance(true),
                        "Caution & Experimental", "High-risk & custom scopes"));
        if (riskyOn > 0) riskyPref.setDotVisibility(true);
    }
}
