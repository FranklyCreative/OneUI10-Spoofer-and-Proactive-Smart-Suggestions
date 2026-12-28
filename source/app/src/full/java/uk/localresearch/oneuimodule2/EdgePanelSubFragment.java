package uk.localresearch.oneuimodule2;

import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.util.Arrays;

/**
 * Dedicated SESL9 sub-page for Edge panel unlock & Live XML / Edge add-on controls.
 * Safely unlocks SEC_FLOATING_FEATURE_COMMON_CONFIG_EDGE=panel via live XML patcher and
 * supports unblocked Edge add-on packages without ever hooking Launcher or Settings.
 */
public final class EdgePanelSubFragment extends BaseSeslPrefsFragment {

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        final SettingsHost h = host();
        if (h == null) return;
        final SharedPreferences prefs = h.getSpoofPrefs();
        final CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
        final FloatingFeaturePatchHelper.PatchStatus ps = FloatingFeaturePatchHelper.probeReadOnly();

        final boolean edgeMissing = device != null && Config.needsEdgePanelBoost(device.edgeConfig);
        final boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_EDGE_PANEL);

        // Status
        PreferenceCategory statusCat = addCategory(screen, "Edge panel status");
        String romStatus;
        int romColor;
        if (!edgeMissing && ps.bindMounted) {
            romStatus = "Live XML patch mounted (Edge panel enabled)";
            romColor = R.color.oneui_success;
        } else if (!edgeMissing) {
            romStatus = "Enabled in device ROM ("
                    + (device.edgeConfig == null || device.edgeConfig.isEmpty() ? "panel" : device.edgeConfig)
                    + ")";
            romColor = R.color.oneui_success;
        } else if (ps.edgePanelPresent && ps.bootModuleInstalled) {
            romStatus = "Boot module installed (tap Apply live below)";
            romColor = R.color.oneui_warning;
        } else {
            romStatus = "Disabled or omitted in ROM XML (live unlock ready)";
            romColor = R.color.oneui_warning;
        }
        addActionPref(statusCat,
                R.drawable.ic_oui_edge_panels,
                "System Edge panel flag",
                romStatus,
                romColor,
                null);

        String addons = describeEdgeAddons(h);
        addValuePref(statusCat,
                R.drawable.ic_oui_apps_outline,
                "Edge add-on apps",
                "Checked on this device",
                addons,
                null);

        // Controls
        PreferenceCategory optCat = addCategory(screen, "Edge panel options");
        boolean xmlBoostOn = prefs.getBoolean(Config.K_FF_EDGE_PANEL_BOOST, Config.D_FF_EDGE_PANEL_BOOST);
        addSwitchPref(optCat,
                R.drawable.ic_oui_labs_outline,
                "Include in Live XML Patcher",
                edgeMissing
                        ? "Merges 'panel' into floating_feature.xml safely and enables Edge Lighting frame effect"
                        : "ROM already enables Edge panel; keeps 'panel' preserved in live bind-mounts",
                xmlBoostOn,
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_FF_EDGE_PANEL_BOOST, checked).commit();
                    h.onPrefChanged();
                });

        boolean hookOn = prefs.getBoolean(Config.K_EDGE_PANEL, Config.D_EDGE_PANEL)
                || h.isPresetOn("edge_panel");
        addSwitchPref(optCat,
                R.drawable.ic_oui_edge_panels,
                "Edge panel add-on & System UI flags",
                "Unlocks Edge panel flags inside Tasks Edge, Clipboard Edge, Apps Edge & System UI",
                hookOn,
                true,
                checked -> {
                    prefs.edit()
                            .putBoolean(Config.K_EDGE_PANEL, checked)
                            .putBoolean(Config.K_PRESET_PREFIX + "edge_panel", checked)
                            .commit();
                    h.onPrefChanged();
                });

        // Quick actions
        PreferenceCategory actCat = addCategory(screen, "Quick actions");
        addActionPref(actCat,
                R.drawable.ic_oui_labs_outline,
                "Apply Edge panel XML live",
                "Turns on Edge panel boost and mounts patched floating_feature.xml immediately (no reboot)",
                unlocked ? R.color.oneui_primary : null,
                unlocked ? () -> SystemChangeReview.show(this, SystemChangeReview.Action.LIVE, () -> runApplyEdgeXmlLive(h, prefs)) : null);

        addNavigationPref(actCat,
                R.drawable.ic_oui_settings_outline,
                "Open Display & Edge settings",
                "Toggle Edge panels directly in Samsung Settings > Display",
                null,
                () -> openSamsungEdgeSettings(h));

        addNavigationPref(actCat,
                R.drawable.ic_oui_labs_outline,
                "Open Live Galaxy AI XML Patcher",
                "Inspect tags, install boot persistence or remove live mounts",
                null,
                () -> h.navigateToSubPage(new AiXmlPatchSubFragment(),
                        "Live AI XML Patcher", ps.shortLabel()));

        addActionPref(actCat,
                R.drawable.ic_oui_restart,
                "Restart Edge add-on services",
                "Force-stops Edge add-on packages to pick up new hooks cleanly",
                null,
                () -> h.promptRestartPackages(Arrays.asList(
                        "com.samsung.android.app.taskedge",
                        "com.samsung.android.app.clipboardedge",
                        "com.samsung.android.app.appsedge",
                        "com.samsung.android.app.cocktailbarservice"), false));

        // Explanation
        PreferenceCategory infoCat = addCategory(screen, "How Edge panel unlock works");
        addActionPref(infoCat,
                0,
                "Launcher-safe design",
                "On One UI 9+, Edge panels run inside One UI Home (HoneySpace). Live XML patching unlocks Edge panels across Samsung Settings and One UI Home without ever hooking the launcher or Settings.",
                null,
                null);
    }

    private void runApplyEdgeXmlLive(final SettingsHost h, final SharedPreferences prefs) {
        final boolean sepBasic = prefs.getBoolean(Config.K_FF_SEP_BASIC_BOOST, Config.D_FF_SEP_BASIC_BOOST);
        if (!h.runExclusiveAsync(() -> {
            final FloatingFeaturePatchHelper.ActionResult r =
                    FloatingFeaturePatchHelper.applyLiveWithRoot(sepBasic, true);
            if (r.ok) {
                prefs.edit().putBoolean(Config.K_FF_EDGE_PANEL_BOOST, true)
                        .putBoolean(Config.K_EDGE_PANEL, true)
                        .putBoolean(Config.K_PRESET_PREFIX + "edge_panel", true).commit();
            }
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    if (!isAdded()) return;
                    if (r.ok) h.onPrefChanged();
                    if (r.ok) h.pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
                    else if (getListView() != null) OneUiHaptics.play(getListView(), OneUiHaptics.Effect.REJECT);
                    SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                            .setTitle(r.ok ? "Edge panel XML active" : "Edge panel XML patch")
                            .setMessage(r.message + (r.ok
                                    ? "\n\nOpen Samsung Settings > Display > Edge panels (or restart One UI Home if not yet shown)."
                                    : ""))
                            .setPositiveButton("OK", (d, w) -> h.refreshAllState()));
                });
            }
        })) return;
        h.showToast("Applying Edge panel XML patch live...");
    }

    private void openSamsungEdgeSettings(SettingsHost h) {
        try {
            Intent edgeIntent = new Intent("com.samsung.settings.EDGE_PANELS");
            startActivity(edgeIntent);
            return;
        } catch (Throwable ignored) {}
        try {
            startActivity(new Intent(Settings.ACTION_DISPLAY_SETTINGS));
            h.showToast("Look for Edge panels under Display settings.");
        } catch (Throwable t) {
            h.showToast("Could not open Display settings.");
        }
    }

    private static String describeEdgeAddons(SettingsHost h) {
        int count = 0;
        if (h.pkgVersion("com.samsung.android.app.taskedge") != null) count++;
        if (h.pkgVersion("com.samsung.android.app.clipboardedge") != null) count++;
        if (h.pkgVersion("com.samsung.android.app.appsedge") != null) count++;
        if (h.pkgVersion("com.samsung.android.app.cocktailbarservice") != null) count++;
        return count == 0 ? "Built into One UI Home" : (count + " add-on" + (count == 1 ? "" : "s") + " found");
    }
}
