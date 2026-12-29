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
                "Galaxy AI XML status",
                ps.shortLabel(),
                (ps.aiPatched || ps.bindMounted) ? R.color.oneui_success : R.color.oneui_warning,
                null);
        addActionPref(statusCat,
                "System floating feature XML",
                FloatingFeaturePatchHelper.FLOATING_FEATURE_PATH + (ps.xmlExists ? " (Present)" : " (Missing)"),
                ps.xmlExists ? R.color.oneui_success : R.color.oneui_error,
                null);
        addActionPref(statusCat,
                "Boot persistence module",
                ReviewTools.xmlStatus(ps.bootModuleInstalled,ps.bindMounted,ps.aiPatched),
                ps.bootModuleInstalled ? R.color.oneui_success : null,
                null);
        if (device != null && FloatingFeaturePatchHelper.needsRebootForZygoteCache(
                ps.aiPatched, ps.bindMounted, device.realAiInt)) {
            addActionPref(statusCat,
                    "Zygote cache still holds pre-boot XML",
                    "Patched XML is live on disk, but Zygote preloaded stock values at boot. Scoped apps still get AI 20271 via Vector; Settings > Galaxy AI needs the persistent boot module + a full reboot (permanent root only).",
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
                "A-series / Bixby sep_basic boost",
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
                "Edge panel unlock boost",
                edgeDesc,
                prefs.getBoolean(Config.K_FF_EDGE_PANEL_BOOST, Config.D_FF_EDGE_PANEL_BOOST),
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_FF_EDGE_PANEL_BOOST, checked).commit();
                });

        addActionPref(optCat, "Before applying", getString(R.string.system_change_hint)
                + "\n\n" + getString(R.string.system_change_wallet), null, null);

        // Actions
        PreferenceCategory actCat = addCategory(screen, "Actions");
        addActionPref(actCat,"Before changing XML",
                "System-wide patches can affect Google Wallet and banking apps, even outside Vector’s app list. Leave unchanged if you rely on contactless payments.",
                R.color.oneui_warning,null);
        addActionPref(actCat,
                "Apply live (no reboot)",
                "Patches " + FloatingFeaturePatchHelper.SAFE_AI_TAGS.size()
                        + " safe Galaxy AI tags onto a copy of your own XML and bind-mounts live (DirtyFrag-safe)",
                unlocked ? R.color.oneui_primary : null,
                unlocked ? () -> SystemChangeReview.show(this, SystemChangeReview.Action.LIVE, () -> runApplyLive(h)) : null);
        addActionPref(actCat,
                "Install persistent boot module",
                "Installs a root module AND applies live right now (for permanent root)",
                null,
                unlocked ? () -> SystemChangeReview.show(this, SystemChangeReview.Action.INSTALL, () -> runInstallPersistent(h)) : null);
        addActionPref(actCat,
                "Save module ZIP",
                "Export " + FloatingFeaturePatchHelper.ZIP_FILENAME + " to flash manually",
                null,
                unlocked ? () -> SystemChangeReview.show(this, SystemChangeReview.Action.EXPORT, h::startAiXmlZipExport) : null);
        addActionPref(actCat,
                "Remove live patch",
                "Restores stock floating_feature.xml immediately (no reboot) and removes boot module",
                unlocked ? R.color.oneui_error : null,
                unlocked ? () -> runRemoveLive(h) : null);
        addActionPref(actCat,
                "Open Samsung Galaxy AI settings",
                "Verify Settings > Galaxy AI directly",
                R.color.oneui_primary,
                h::openSamsungGalaxyAiSettings);

        // Details
        PreferenceCategory infoCat = addCategory(screen, "Details");
        addActionPref(infoCat,
                "Why use the Live XML Patcher?",
                "Unlocks Settings > Galaxy AI system-wide without hooking Android Settings, preventing Settings crashes while keeping all stock hardware/camera tags untouched.",
                null,
                null);
        addActionPref(infoCat,
                "View " + FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() + " safe Galaxy AI XML tags",
                "Inspect the exact tags written in-place",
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
                    h.showMonospaceDialog("Safe Galaxy AI XML Tags", sb.toString(), "Galaxy AI XML Tags");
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
                        r.ok ? "Galaxy AI XML patch active" : "Galaxy AI XML patch", r.ok, r.message));
            }
        })) return;
        h.showToast("Applying Galaxy AI XML patch live (no reboot)...");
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
                        r.ok ? "Boot module installed" : "Boot module install", r.ok, r.message));
            }
        })) return;
        h.showToast("Installing persistent Galaxy AI XML boot module...");
    }

    private void runRemoveLive(final SettingsHost h) {
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle("Remove AI XML patch live?")
                .setMessage("This restores your stock floating_feature.xml immediately with no reboot needed and removes any installed boot module.")
                .setPositiveButton("Remove", (d, w) -> {
                    if (!h.runExclusiveAsync(() -> {
                        final FloatingFeaturePatchHelper.ActionResult r = FloatingFeaturePatchHelper.removeWithRoot();
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(() -> showResultDialog(h,
                                    r.ok ? "Patch removed" : "Remove patch", r.ok, r.message));
                        }
                    })) return;
                    h.showToast("Removing AI XML patch live...");
                })
                .setNegativeButton("Cancel", null));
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
