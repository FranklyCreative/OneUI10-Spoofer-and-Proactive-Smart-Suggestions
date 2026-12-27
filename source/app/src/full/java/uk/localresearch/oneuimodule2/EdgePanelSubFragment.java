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
                getString(R.string.ui_system_edge_panel_flag),
                romStatus,
                romColor,
                null);

        String addons = describeEdgeAddons(h);
        addValuePref(statusCat,
                R.drawable.ic_oui_apps_outline,
                getString(R.string.ui_edge_add_on_apps),
                getString(R.string.ui_checked_on_this_device),
                addons,
                null);

        // Controls
        PreferenceCategory optCat = addCategory(screen, "Edge panel options");
        boolean xmlBoostOn = prefs.getBoolean(Config.K_FF_EDGE_PANEL_BOOST, Config.D_FF_EDGE_PANEL_BOOST);
        addSwitchPref(optCat,
                R.drawable.ic_oui_labs_outline,
                getString(R.string.ui_include_in_live_xml_patcher),
                edgeMissing
                        ? getString(R.string.ui_merges_panel_into_floating_feature_xml_safely)
                        : getString(R.string.ui_rom_already_enables_edge_panel_keeps_panel),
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
                getString(R.string.ui_edge_panel_add_on_system_ui_flags),
                getString(R.string.ui_unlocks_edge_panel_flags_inside_tasks_edge),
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
                getString(R.string.ui_apply_edge_panel_xml_live),
                getString(R.string.ui_turns_on_edge_panel_boost_and_mounts),
                unlocked ? R.color.oneui_primary : null,
                unlocked ? () -> runApplyEdgeXmlLive(h, prefs) : null);

        addNavigationPref(actCat,
                R.drawable.ic_oui_settings_outline,
                getString(R.string.ui_open_display_edge_settings),
                getString(R.string.ui_toggle_edge_panels_directly_in_samsung_settings),
                null,
                () -> openSamsungEdgeSettings(h));

        addNavigationPref(actCat,
                R.drawable.ic_oui_labs_outline,
                getString(R.string.ui_open_live_galaxy_ai_xml_patcher),
                getString(R.string.ui_inspect_tags_install_boot_persistence_or_remove),
                null,
                () -> h.navigateToSubPage(new AiXmlPatchSubFragment(),
                        "Live AI XML Patcher", ps.shortLabel()));

        addActionPref(actCat,
                R.drawable.ic_oui_restart,
                getString(R.string.ui_restart_edge_add_on_services),
                getString(R.string.ui_force_stops_edge_add_on_packages_to),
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
                getString(R.string.ui_launcher_safe_design),
                getString(R.string.ui_on_one_ui_9_edge_panels_run),
                null,
                null);
    }

    private void runApplyEdgeXmlLive(final SettingsHost h, final SharedPreferences prefs) {
        prefs.edit()
                .putBoolean(Config.K_FF_EDGE_PANEL_BOOST, true)
                .putBoolean(Config.K_EDGE_PANEL, true)
                .putBoolean(Config.K_PRESET_PREFIX + "edge_panel", true)
                .commit();
        h.onPrefChanged();
        final boolean sepBasic = prefs.getBoolean(Config.K_FF_SEP_BASIC_BOOST, Config.D_FF_SEP_BASIC_BOOST);
        if (!h.runExclusiveAsync(() -> {
            final FloatingFeaturePatchHelper.ActionResult r =
                    FloatingFeaturePatchHelper.applyLiveWithRoot(sepBasic, true);
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    if (!isAdded()) return;
                    if (r.ok) h.pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
                    else if (getListView() != null) OneUiHaptics.play(getListView(), OneUiHaptics.Effect.REJECT);
                    SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                            .setTitle(r.ok ? getString(R.string.ui_edge_panel_xml_active) : getString(R.string.ui_edge_panel_xml_patch))
                            .setMessage(r.message + (r.ok
                                    ? "\n\nOpen Samsung Settings > Display > Edge panels (or restart One UI Home if not yet shown)."
                                    : ""))
                            .setPositiveButton("OK", (d, w) -> h.refreshAllState()));
                });
            }
        })) return;
        h.showToast(getString(R.string.ui_applying_edge_panel_xml_patch_live));
    }

    private void openSamsungEdgeSettings(SettingsHost h) {
        try {
            Intent edgeIntent = new Intent("com.samsung.settings.EDGE_PANELS");
            startActivity(edgeIntent);
            return;
        } catch (Throwable ignored) {}
        try {
            startActivity(new Intent(Settings.ACTION_DISPLAY_SETTINGS));
            h.showToast(getString(R.string.ui_look_for_edge_panels_under_display_settings));
        } catch (Throwable t) {
            h.showToast(getString(R.string.ui_could_not_open_display_settings));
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
