package uk.localresearch.oneuimodule2;

import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.util.Map;

/**
 * Dedicated SESL9 sub-page for Live Galaxy AI XML Patcher (/system/etc/floating_feature.xml).
 * Supports safe Galaxy AI tags, A-series sep_basic boost, live zero-reboot bind-mount,
 * persistent KernelSU/Magisk module install, ZIP export, and live removal.
 */
public final class AiXmlPatchSubFragment extends BaseSeslPrefsFragment {

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        final SettingsHost h = host();
        if (h == null) return;
        final SharedPreferences prefs = h.getSpoofPrefs();
        final CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
        final boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_AI_XML_PATCH);
        final FloatingFeaturePatchHelper.PatchStatus ps = FloatingFeaturePatchHelper.probeReadOnly();

        // Status
        PreferenceCategory statusCat = addCategory(screen, "Live XML Status");
        addActionPref(statusCat,
                getString(R.string.ui_galaxy_ai_xml_status),
                ps.shortLabel(),
                (ps.aiPatched || ps.bindMounted) ? R.color.oneui_success : R.color.oneui_warning,
                null);
        addActionPref(statusCat,
                getString(R.string.ui_system_floating_feature_xml),
                FloatingFeaturePatchHelper.FLOATING_FEATURE_PATH + (ps.xmlExists ? " (Present)" : " (Missing)"),
                ps.xmlExists ? R.color.oneui_success : R.color.oneui_error,
                null);
        addActionPref(statusCat,
                getString(R.string.ui_boot_persistence_module),
                ps.bootModuleInstalled ? getString(R.string.ui_boot_module_installed) : getString(R.string.ui_live_only_until_installed_optional),
                ps.bootModuleInstalled ? R.color.oneui_success : null,
                null);
        if (device != null && FloatingFeaturePatchHelper.needsRebootForZygoteCache(
                ps.aiPatched, ps.bindMounted, device.realAiInt)) {
            addActionPref(statusCat,
                    getString(R.string.ui_zygote_cache_still_holds_pre_boot_xml),
                    getString(R.string.ui_patched_xml_is_live_on_disk_but),
                    R.color.oneui_warning,
                    null);
        }

        // Options
        PreferenceCategory optCat = addCategory(screen, "Patch Options");
        String sepDesc = (device != null && CompatChecker.isSepLiteCategory(device.sepCategory))
                ? ("Detected " + device.sepCategory.trim()
                + " on this phone. Turn this ON before applying live so Bixby and Ask Bixby unlock cleanly.")
                : "Optional for Galaxy A-series phones where Bixby or Galaxy AI menus stay hidden. Keeps all camera, display, and hardware tags intact.";
        addSwitchPref(optCat,
                getString(R.string.ui_a_series_bixby_sep_basic_boost),
                sepDesc,
                prefs.getBoolean(Config.K_FF_SEP_BASIC_BOOST, Config.D_FF_SEP_BASIC_BOOST),
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_FF_SEP_BASIC_BOOST, checked).commit();
                });

        boolean edgeNeeds = device != null && Config.needsEdgePanelBoost(device.edgeConfig);
        String edgeDesc = edgeNeeds
                ? "Detected missing or disabled Edge panel flag in ROM XML. Merges 'panel' safely into SEC_FLOATING_FEATURE_COMMON_CONFIG_EDGE and enables Edge Lighting frame effect without hooking Launcher or Settings."
                : "Optional non-destructive Edge panel XML unlock (adds 'panel', removes 'off' / '-edge_panel', preserves landscape/notch tokens). Never Xposed-hooks Launcher or Settings.";
        addSwitchPref(optCat,
                getString(R.string.ui_edge_panel_unlock_boost),
                edgeDesc,
                prefs.getBoolean(Config.K_FF_EDGE_PANEL_BOOST, Config.D_FF_EDGE_PANEL_BOOST),
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_FF_EDGE_PANEL_BOOST, checked).commit();
                });

        // Actions
        PreferenceCategory actCat = addCategory(screen, "Actions");
        addActionPref(actCat,
                getString(R.string.ui_apply_live_no_reboot),
                "Patches " + FloatingFeaturePatchHelper.SAFE_AI_TAGS.size()
                        + " safe Galaxy AI tags onto a copy of your own XML and bind-mounts live (DirtyFrag-safe)",
                unlocked ? R.color.oneui_primary : null,
                unlocked ? () -> runApplyLive(h) : null);
        addActionPref(actCat,
                getString(R.string.ui_install_persistent_boot_module),
                getString(R.string.ui_installs_a_root_module_and_applies_live),
                null,
                unlocked ? () -> runInstallPersistent(h) : null);
        addActionPref(actCat,
                getString(R.string.ui_save_module_zip),
                "Export " + FloatingFeaturePatchHelper.ZIP_FILENAME + " to flash manually",
                null,
                unlocked ? h::startAiXmlZipExport : null);
        addActionPref(actCat,
                getString(R.string.ui_remove_live_patch),
                getString(R.string.ui_restores_stock_floating_feature_xml_immediately_no),
                unlocked ? R.color.oneui_error : null,
                unlocked ? () -> runRemoveLive(h) : null);
        addActionPref(actCat,
                getString(R.string.ui_open_samsung_galaxy_ai_settings),
                getString(R.string.ui_verify_settings_galaxy_ai_directly),
                R.color.oneui_primary,
                h::openSamsungGalaxyAiSettings);

        // Details
        PreferenceCategory infoCat = addCategory(screen, "Details");
        addActionPref(infoCat,
                getString(R.string.ui_why_use_the_live_xml_patcher),
                getString(R.string.ui_unlocks_settings_galaxy_ai_system_wide_without),
                null,
                null);
        addActionPref(infoCat,
                "View " + FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() + " safe Galaxy AI XML tags",
                getString(R.string.ui_inspect_the_exact_tags_written_in_place),
                R.color.oneui_primary,
                () -> {
                    StringBuilder sb = new StringBuilder();
                    for (Map.Entry<String, String> e : FloatingFeaturePatchHelper.SAFE_AI_TAGS.entrySet()) {
                        sb.append(e.getKey()).append(" = ")
                                .append(e.getValue().isEmpty() ? "(empty)" : e.getValue()).append("\n");
                    }
                    sb.append("(optional boost) ").append(FloatingFeaturePatchHelper.SEP_CATEGORY_KEY)
                            .append(" = ").append(FloatingFeaturePatchHelper.SEP_CATEGORY_VALUE).append("\n");
                    sb.append("(optional boost) ").append(Config.FF_COMMON_CONFIG_EDGE)
                            .append(" += panel (strips off/-edge_panel)");
                    h.showMonospaceDialog(getString(R.string.ui_safe_galaxy_ai_xml_tags), sb.toString(), "Galaxy AI XML Tags");
                });
    }

    private void runApplyLive(final SettingsHost h) {
        final boolean sepBasic = h.getSpoofPrefs().getBoolean(
                Config.K_FF_SEP_BASIC_BOOST, Config.D_FF_SEP_BASIC_BOOST);
        final boolean edgePanel = h.getSpoofPrefs().getBoolean(
                Config.K_FF_EDGE_PANEL_BOOST, Config.D_FF_EDGE_PANEL_BOOST);
        if (!h.runExclusiveAsync(() -> {
            final FloatingFeaturePatchHelper.ActionResult r =
                    FloatingFeaturePatchHelper.applyLiveWithRoot(sepBasic, edgePanel);
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> showResultDialog(h,
                        r.ok ? getString(R.string.ui_galaxy_ai_xml_patch_active) : getString(R.string.ui_galaxy_ai_xml_patch), r.ok, r.message));
            }
        })) return;
        h.showToast(getString(R.string.ui_applying_galaxy_ai_xml_patch_live_no));
    }

    private void runInstallPersistent(final SettingsHost h) {
        final boolean sepBasic = h.getSpoofPrefs().getBoolean(
                Config.K_FF_SEP_BASIC_BOOST, Config.D_FF_SEP_BASIC_BOOST);
        final boolean edgePanel = h.getSpoofPrefs().getBoolean(
                Config.K_FF_EDGE_PANEL_BOOST, Config.D_FF_EDGE_PANEL_BOOST);
        if (!h.runExclusiveAsync(() -> {
            final FloatingFeaturePatchHelper.ActionResult r = FloatingFeaturePatchHelper.installWithRoot(
                    requireContext().getApplicationContext(), sepBasic, edgePanel);
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> showResultDialog(h,
                        r.ok ? getString(R.string.ui_boot_module_installed) : getString(R.string.ui_boot_module_install), r.ok, r.message));
            }
        })) return;
        h.showToast(getString(R.string.ui_installing_persistent_galaxy_ai_xml_boot_module));
    }

    private void runRemoveLive(final SettingsHost h) {
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.ui_remove_ai_xml_patch_live))
                .setMessage(getString(R.string.ui_this_restores_your_stock_floating_feature_xml))
                .setPositiveButton(getString(R.string.ui_remove), (d, w) -> {
                    if (!h.runExclusiveAsync(() -> {
                        final FloatingFeaturePatchHelper.ActionResult r = FloatingFeaturePatchHelper.removeWithRoot();
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(() -> showResultDialog(h,
                                    r.ok ? getString(R.string.ui_patch_removed) : getString(R.string.ui_remove_patch), r.ok, r.message));
                        }
                    })) return;
                    h.showToast(getString(R.string.ui_removing_ai_xml_patch_live));
                })
                .setNegativeButton(getString(R.string.ui_cancel), null));
    }

    private void showResultDialog(SettingsHost h, String title, boolean ok, String message) {
        if (!isAdded()) return;
        if (ok) h.pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
        else if (getListView() != null) OneUiHaptics.play(getListView(), OneUiHaptics.Effect.REJECT);
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", (d, w) -> h.refreshAllState()));
    }
}
