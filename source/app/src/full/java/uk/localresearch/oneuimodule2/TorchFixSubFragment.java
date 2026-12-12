package uk.localresearch.oneuimodule2;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/**
 * Dedicated SESL9 sub-page for Built-in Camera Assistant Torch Fix (TorchFixHelper).
 */
public final class TorchFixSubFragment extends BaseSeslPrefsFragment {

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        final SettingsHost h = host();
        if (h == null) return;
        final boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_TORCH_FIX);
        final TorchFixHelper.TorchStatus ts = TorchFixHelper.probeReadOnly();

        PreferenceCategory statusCat = addCategory(screen, "Torch Fix Status");
        addActionPref(statusCat,
                "Flashlight toggle status",
                ts.shortLabel(),
                (ts.flagPresent || ts.bindMounted) ? R.color.oneui_success : R.color.oneui_warning,
                null);
        addActionPref(statusCat,
                "System camera feature XML",
                TorchFixHelper.CAMERA_FEATURE_PATH + (ts.xmlExists ? " (Present)" : " (Missing)"),
                ts.xmlExists ? R.color.oneui_success : R.color.oneui_error,
                null);

        PreferenceCategory actCat = addCategory(screen, "Actions");
        addActionPref(actCat,
                "Apply Torch Fix live (no reboot)",
                "Bind-mounts patched camera-feature.xml live in the global mount namespace (DirtyFrag-safe)",
                unlocked ? R.color.oneui_primary : null,
                unlocked ? () -> runLive(h) : null);
        addActionPref(actCat,
                "Install persistent boot module",
                "Installs KernelSU/Magisk module v2.1 for permanent root setups",
                null,
                unlocked ? () -> runInstall(h) : null);
        addActionPref(actCat,
                "Save KernelSU / Magisk ZIP",
                "Export " + TorchFixHelper.ZIP_FILENAME + " to flash manually",
                null,
                unlocked ? h::startTorchZipExport : null);
        addActionPref(actCat,
                "Remove Torch Fix live",
                "Restores stock camera-feature.xml right away with zero reboot",
                unlocked ? R.color.oneui_error : null,
                unlocked ? () -> runRemove(h) : null);

        PreferenceCategory noteCat = addCategory(screen, "Temporary Root & DirtyFrag Safety");
        addActionPref(noteCat,
                "Zero reboot required",
                "Apply Torch Fix live patches a copy of your phone's own camera-feature.xml and bind-mounts it immediately with zero reboot. Never full-reboot or soft-reboot if your root is temporary.",
                null,
                null);
    }

    private void runLive(final SettingsHost h) {
        if (!h.runExclusiveAsync(() -> {
            final TorchFixHelper.ActionResult r = TorchFixHelper.applyLiveWithRoot();
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> showResultDialog(h,
                        r.ok ? "Torch Fix active" : "Torch Fix", r.ok, r.message));
            }
        })) return;
        h.showToast("Applying Torch Fix live (no reboot)...");
    }

    private void runInstall(final SettingsHost h) {
        if (!h.runExclusiveAsync(() -> {
            final TorchFixHelper.ActionResult r = TorchFixHelper.installWithRoot(
                    requireContext().getApplicationContext());
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> showResultDialog(h,
                        r.ok ? "Torch Fix installed" : "Torch Fix install", r.ok, r.message));
            }
        })) return;
        h.showToast("Installing Torch Fix v2.1...");
    }

    private void runRemove(final SettingsHost h) {
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle("Remove Torch Fix live?")
                .setMessage("This restores your stock camera-feature.xml immediately with no reboot needed and removes any installed boot module.")
                .setPositiveButton("Remove", (d, w) -> {
                    if (!h.runExclusiveAsync(() -> {
                        final TorchFixHelper.ActionResult r = TorchFixHelper.removeWithRoot();
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(() -> showResultDialog(h,
                                    r.ok ? "Torch Fix removed" : "Remove Torch Fix", r.ok, r.message));
                        }
                    })) return;
                    h.showToast("Removing Torch Fix live...");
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
