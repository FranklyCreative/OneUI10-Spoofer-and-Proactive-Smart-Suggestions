package uk.localresearch.oneuimodule2;

import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;

/**
 * Dedicated SESL9 sub-page for Built-in Camera Assistant Torch Fix (TorchFixHelper)
 * and opt-in Camera Open Gate (1920x1440) sharing one camera-feature.xml bind-mount.
 */
public final class TorchFixSubFragment extends BaseSeslPrefsFragment {

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        final SettingsHost h = host();
        if (h == null) return;
        final SharedPreferences prefs = h.getSpoofPrefs();
        final boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_TORCH_FIX);
        final TorchFixHelper.TorchStatus ts = TorchFixHelper.probeReadOnly();
        final boolean openGateOn = prefs.getBoolean(Config.K_CAMERA_OPEN_GATE, Config.D_CAMERA_OPEN_GATE);
        final boolean openGateXml = TorchFixHelper.hasOpenGateFlags(
                readSmallUtf8(new File(TorchFixHelper.CAMERA_FEATURE_PATH)));
        final GalaxyLabsOverlapHelper.OverlapReport glReport =
                GalaxyLabsOverlapHelper.detect(requireContext());
        final boolean glOpenGate = glReport.overlapsKey(GalaxyLabsOverlapHelper.KEY_CAMERA_OPEN_GATE);

        // Keep the neutral state nullable. A nested int/null conditional unboxes null when both flags are off.
        Integer gateColor = null;
        if (openGateXml) gateColor = R.color.oneui_success;
        else if (openGateOn) gateColor = R.color.oneui_warning;
        PreferenceCategory statusCat = addCategory(screen, "Camera XML Status");
        addActionPref(statusCat,
                getString(R.string.ui_flashlight_toggle_status),
                ts.shortLabel(),
                (ts.flagPresent || ts.bindMounted) ? R.color.oneui_success : R.color.oneui_warning,
                null);
        addActionPref(statusCat,
                getString(R.string.ui_open_gate_xml_status_1920_1440),
                openGateXml
                        ? getString(R.string.ui_active_in_camera_feature_xml_normal_lens)
                        : (openGateOn ? getString(R.string.ui_enabled_tap_apply_live_to_merge_into) : getString(R.string.ui_off_in_camera_feature_xml)),
                gateColor,
                null);
        addActionPref(statusCat,
                getString(R.string.ui_system_camera_feature_xml),
                TorchFixHelper.CAMERA_FEATURE_PATH + (ts.xmlExists ? " (Present)" : " (Missing)"),
                ts.xmlExists ? R.color.oneui_success : R.color.oneui_error,
                null);

        PreferenceCategory optCat = addCategory(screen, "Open Gate Video (Opt-in)");
        if (glOpenGate) {
            addActionPref(optCat,
                    getString(R.string.ui_galaxy_labs_camera_opengate_active),
                    getString(R.string.ui_avoid_running_two_bind_mounts_on_camera),
                    R.color.oneui_warning,
                    null);
        }
        addSwitchPref(optCat,
                getString(R.string.ui_open_gate_video_1920_1440),
                getString(R.string.ui_shared_with_apps_camera_on_the_supported),
                openGateOn,
                openGateOn || (unlocked && !glOpenGate),
                checked -> {
                    prefs.edit().putBoolean(Config.K_CAMERA_OPEN_GATE, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });

        PreferenceCategory actCat = addCategory(screen, "Actions");
        addActionPref(actCat,
                openGateOn ? getString(R.string.ui_apply_torch_fix_open_gate_live_no) : getString(R.string.ui_apply_torch_fix_live_no_reboot),
                openGateOn
                        ? getString(R.string.ui_re_patches_stock_camera_feature_xml_with)
                        : getString(R.string.ui_bind_mounts_patched_camera_feature_xml_live),
                unlocked && !glOpenGate ? R.color.oneui_primary : null,
                unlocked && !glOpenGate ? () -> runLive(h, openGateOn) : null);
        addActionPref(actCat,
                getString(R.string.ui_install_persistent_boot_module),
                getString(R.string.ui_installs_the_torch_fix_root_module_v2),
                null,
                unlocked ? () -> runInstall(h) : null);
        addActionPref(actCat,
                getString(R.string.ui_save_module_zip),
                "Export " + TorchFixHelper.ZIP_FILENAME + " to flash manually",
                null,
                unlocked ? h::startTorchZipExport : null);
        addActionPref(actCat,
                getString(R.string.ui_remove_live_camera_xml_patch),
                getString(R.string.ui_restores_stock_camera_feature_xml_right_away),
                unlocked ? R.color.oneui_error : null,
                unlocked ? () -> runRemove(h) : null);

        PreferenceCategory noteCat = addCategory(screen, "Temporary Root & DirtyFrag Safety");
        addActionPref(noteCat,
                getString(R.string.ui_single_bind_mount_zero_reboot),
                getString(R.string.ui_patches_a_copy_of_your_phone_s),
                null,
                null);
    }

    private void runLive(final SettingsHost h, final boolean includeOpenGate) {
        if (!isAdded()) return;
        final android.content.Context appCtx = requireContext().getApplicationContext();
        if (!h.runExclusiveAsync(() -> {
            final TorchFixHelper.ActionResult r = TorchFixHelper.applyWithRoot(appCtx, includeOpenGate);
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    if (!isAdded()) return;
                    showResultDialog(h,
                            r.ok ? (includeOpenGate ? getString(R.string.ui_torch_fix_open_gate_active) : getString(R.string.ui_torch_fix_active))
                                    : getString(R.string.ui_camera_xml_patch),
                            r.ok, r.message);
                });
            }
        })) return;
        h.showToast(includeOpenGate
                ? getString(R.string.ui_applying_torch_fix_open_gate_live_no)
                : getString(R.string.ui_applying_torch_fix_live_no_reboot));
    }

    private void runInstall(final SettingsHost h) {
        if (!isAdded()) return;
        final android.content.Context appCtx = requireContext().getApplicationContext();
        if (!h.runExclusiveAsync(() -> {
            final TorchFixHelper.ActionResult r = TorchFixHelper.installWithRoot(appCtx);
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    if (!isAdded()) return;
                    showResultDialog(h,
                            r.ok ? getString(R.string.ui_torch_fix_installed) : getString(R.string.ui_torch_fix_install), r.ok, r.message);
                });
            }
        })) return;
        h.showToast(getString(R.string.ui_installing_torch_fix_v2_1));
    }

    private void runRemove(final SettingsHost h) {
        if (!isAdded()) return;
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.ui_remove_live_camera_xml_patch_2))
                .setMessage(getString(R.string.ui_this_restores_your_stock_camera_feature_xml))
                .setPositiveButton(getString(R.string.ui_remove), (d, w) -> {
                    if (!isAdded()) return;
                    if (!h.runExclusiveAsync(() -> {
                        final TorchFixHelper.ActionResult r = TorchFixHelper.removeWithRoot();
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(() -> {
                                if (!isAdded()) return;
                                showResultDialog(h,
                                        r.ok ? getString(R.string.ui_camera_xml_patch_removed) : getString(R.string.ui_remove_camera_xml_patch),
                                        r.ok, r.message);
                            });
                        }
                    })) return;
                    h.showToast(getString(R.string.ui_removing_camera_xml_patch_live));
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
                .setPositiveButton("OK", (d, w) -> {
                    if (!isAdded()) return;
                    h.refreshAllState();
                }));
    }

    private static String readSmallUtf8(File f) {
        if (f == null || !f.exists() || !f.canRead()) return "";
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int total = 0;
            int n;
            while ((n = fis.read(buf)) > 0 && total < 512 * 1024) {
                int take = Math.min(n, 512 * 1024 - total);
                out.write(buf, 0, take);
                total += take;
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return "";
        }
    }
}
