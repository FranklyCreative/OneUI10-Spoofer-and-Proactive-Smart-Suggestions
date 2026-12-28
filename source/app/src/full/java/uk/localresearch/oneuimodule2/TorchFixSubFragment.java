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
                "Flashlight toggle status",
                ts.shortLabel(),
                (ts.flagPresent || ts.bindMounted) ? R.color.oneui_success : R.color.oneui_warning,
                null);
        addActionPref(statusCat,
                "Open Gate XML status (1920\u00d71440)",
                openGateXml
                        ? "Active in camera-feature.xml (normal lens)"
                        : (openGateOn ? "Enabled \u2014 tap Apply live to merge into XML" : "Off in camera-feature.xml"),
                gateColor,
                null);
        addActionPref(statusCat,
                "System camera feature XML",
                TorchFixHelper.CAMERA_FEATURE_PATH + (ts.xmlExists ? " (Present)" : " (Missing)"),
                ts.xmlExists ? R.color.oneui_success : R.color.oneui_error,
                null);

        PreferenceCategory optCat = addCategory(screen, "Open Gate Video (Opt-in)");
        if (glOpenGate) {
            addActionPref(optCat,
                    "Galaxy Labs camera.opengate active",
                    "Avoid running two bind-mounts on camera-feature.xml at the same time. Turn off Galaxy Labs Open Gate before applying here.",
                    R.color.oneui_warning,
                    null);
        }
        addSwitchPref(optCat,
                "Open Gate video (1920\u00d71440)",
                "Shared with Apps → Camera. On the supported build, select Samsung Camera in Vector and restart Camera first. Applying a live XML patch below is separate and also changes flashlight settings.",
                openGateOn,
                openGateOn || (unlocked && !glOpenGate),
                checked -> {
                    prefs.edit().putBoolean(Config.K_CAMERA_OPEN_GATE, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });

        PreferenceCategory actCat = addCategory(screen, "Actions");
        addActionPref(actCat,
                openGateOn ? "Apply Torch Fix + Open Gate live (no reboot)" : "Apply Torch Fix live (no reboot)",
                openGateOn
                        ? "Re-patches stock camera-feature.xml with flashlight + 1920\u00d71440 Open Gate in one bind-mount (DirtyFrag-safe)"
                        : "Bind-mounts patched camera-feature.xml live in the global mount namespace (DirtyFrag-safe)",
                unlocked && !glOpenGate ? R.color.oneui_primary : null,
                unlocked && !glOpenGate ? () -> SystemChangeReview.show(this, SystemChangeReview.Action.LIVE, () -> runLive(h, openGateOn)) : null);
        addActionPref(actCat,
                "Install persistent boot module",
                "Installs the Torch Fix root module v2.1 for permanent root setups",
                null,
                unlocked ? () -> SystemChangeReview.show(this, SystemChangeReview.Action.INSTALL, () -> runInstall(h)) : null);
        addActionPref(actCat,
                "Save module ZIP",
                "Export " + TorchFixHelper.ZIP_FILENAME + " to flash manually",
                null,
                unlocked ? () -> SystemChangeReview.show(this, SystemChangeReview.Action.EXPORT, h::startTorchZipExport) : null);
        addActionPref(actCat,
                "Remove live Camera XML patch",
                "Restores stock camera-feature.xml right away with zero reboot",
                unlocked ? R.color.oneui_error : null,
                unlocked ? () -> runRemove(h) : null);

        PreferenceCategory noteCat = addCategory(screen, "Temporary Root & DirtyFrag Safety");
        addActionPref(noteCat,
                "Single bind-mount, zero reboot",
                "Patches a copy of your phone's own stock camera-feature.xml and bind-mounts it immediately with zero reboot. Torch Fix and Open Gate share one mount so they never collide. Never full-reboot or soft-reboot if your root is temporary.",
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
                            r.ok ? (includeOpenGate ? "Torch Fix + Open Gate active" : "Torch Fix active")
                                    : "Camera XML patch",
                            r.ok, r.message);
                });
            }
        })) return;
        h.showToast(includeOpenGate
                ? "Applying Torch Fix + Open Gate live (no reboot)..."
                : "Applying Torch Fix live (no reboot)...");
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
                            r.ok ? "Torch Fix installed" : "Torch Fix install", r.ok, r.message);
                });
            }
        })) return;
        h.showToast("Installing Torch Fix v2.1...");
    }

    private void runRemove(final SettingsHost h) {
        if (!isAdded()) return;
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle("Remove live Camera XML patch?")
                .setMessage("This restores your stock camera-feature.xml immediately with no reboot needed and removes any installed boot module.")
                .setPositiveButton("Remove", (d, w) -> {
                    if (!isAdded()) return;
                    if (!h.runExclusiveAsync(() -> {
                        final TorchFixHelper.ActionResult r = TorchFixHelper.removeWithRoot();
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(() -> {
                                if (!isAdded()) return;
                                showResultDialog(h,
                                        r.ok ? "Camera XML patch removed" : "Remove Camera XML patch",
                                        r.ok, r.message);
                            });
                        }
                    })) return;
                    h.showToast("Removing Camera XML patch live...");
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
