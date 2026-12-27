package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.UserManager;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;

import java.util.Collections;
import java.util.EnumMap;

import rikka.shizuku.Shizuku;

/** Full-only screen. Opening it never prompts for root or changes a phone setting. */
public final class PermanentUnlocksFragment extends BaseSeslPrefsFragment {
    private static final int REQUEST_ACCESS = 5401;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final EnumMap<PermanentOption, String> values = new EnumMap<>(PermanentOption.class);
    private boolean busy;
    private int generation;

    private final Shizuku.OnRequestPermissionResultListener permission = (code, result) -> {
        if (code != REQUEST_ACCESS || !isAdded() || getView() == null) return;
        if (result != PackageManager.PERMISSION_GRANTED && host() != null) {
            host().showToast(RestartAccess.State.DENIED.message);
        }
        refresh(false);
    };

    @Override public void onStart() {
        super.onStart();
        Shizuku.addRequestPermissionResultListener(permission);
    }

    @Override public void onStop() {
        Shizuku.removeRequestPermissionResultListener(permission);
        super.onStop();
    }

    @Override public void onResume() {
        super.onResume();
        refresh(false);
    }

    @Override public void onDestroyView() {
        generation++;
        busy = false;
        values.clear();
        super.onDestroyView();
    }

    private boolean supported() {
        UserManager users = requireContext().getSystemService(UserManager.class);
        return users != null && users.isSystemUser() && "samsung".equalsIgnoreCase(Build.MANUFACTURER);
    }

    private void refresh(boolean rootRead) {
        SettingsHost h = host();
        if (h == null || busy || !supported()) return;
        Context context = requireContext().getApplicationContext();
        int token = ++generation;
        busy = true;
        reloadScreen();
        h.runBackground(() -> {
            EnumMap<PermanentOption, String> fresh = PermanentSettings.scan(context, rootRead);
            main.post(() -> {
                if (generation != token || !isAdded() || getView() == null) return;
                busy = false;
                values.clear();
                values.putAll(fresh);
                reloadScreen();
            });
        });
    }

    @Override protected void buildPreferences(@NonNull PreferenceScreen screen) {
        SettingsHost h = host();
        if (h == null) return;
        if (!supported()) {
            addActionPref(addCategory(screen, "Permanent unlocks"), getString(R.string.diag_state_unavailable),
                    getString(R.string.ui_open_this_page_in_the_main_profile), null, null);
            return;
        }

        PreferenceCategory settings = addCategory(screen, "Permanent · One UI settings");
        RestartAccess.State state = RestartAccess.state();
        String help = "Use Shizuku to change a switch. Android saves the value across restarts.";
        if (state == RestartAccess.State.ASK) help = "Tap to grant Shizuku access. No switches will change.";
        else if (state != RestartAccess.State.READY) help = state.message + " Tap for setup.";
        boolean start = state == RestartAccess.State.STOPPED && h.pkgVersion(RestartAccess.MANAGER) != null;
        if (start) help = "Start the service with root. Wireless debugging is available as a fallback.";
        addActionPref(settings, busy ? getString(R.string.ui_checking_settings) : start ? getString(R.string.ui_start_shizuku) : "Shizuku", help, null,
                busy ? null : () -> {
                    if (start) {
                        RestartAccess.start(h, requireContext());
                    } else if (state == RestartAccess.State.ASK) {
                        try { Shizuku.requestPermission(REQUEST_ACCESS); }
                        catch (RuntimeException e) { h.showToast(RestartAccess.State.STOPPED.message); }
                    } else if (state == RestartAccess.State.READY) {
                        refresh(false);
                    } else {
                        h.navigateToSubPage(new FullToolsSubFragments.SetupDownloadsFragment(),
                                "Setup & downloads", "Shizuku access");
                    }
                });

        SharedPreferences originals = PermanentSettings.originals(requireContext());
        for (PermanentOption option : PermanentOption.values()) {
            if (!option.needsRoot()) addOption(settings, option, originals, state == RestartAccess.State.READY);
        }

        PreferenceCategory root = addCategory(screen, "One-time root · Saved phone flags");
        GalaxyHeadlineFragment.addEntry(this, root);
        addActionPref(root, getString(R.string.ui_check_flags_with_root),
                getString(R.string.ui_use_if_android_hides_values_each_change),
                null, busy ? null : () -> refresh(true));
        for (PermanentOption option : PermanentOption.values()) {
            if (option.needsRoot() && option != PermanentOption.HEADLINE) addOption(root, option, originals, true);
        }
        addActionPref(root, getString(R.string.ui_review_system_ui_restart),
                getString(R.string.ui_after_changing_headline_restart_system_ui_with),
                null, busy ? null : () -> h.promptRestartPackages(Collections.emptyList(), true));

        PreferenceCategory runtime = addCategory(screen, "Root required · Runtime features");
        addActionPref(runtime, getString(R.string.ui_version_model_and_galaxy_ai_hooks),
                getString(R.string.ui_saved_switches_need_vector_or_lsposed_running), null,
                () -> h.navigateToSubPage(AppPresetsSubFragment.newInstance(false), "App presets", "Hook targets"));
        addActionPref(runtime, getString(R.string.ui_galaxy_ai_configuration),
                getString(R.string.ui_the_live_xml_patch_ends_at_reboot),
                null, () -> h.navigateToSubPage(new AiXmlPatchSubFragment(), "Galaxy AI configuration", "Root required"));
        addActionPref(runtime, getString(R.string.ui_torch_fix), getString(R.string.ui_the_live_camera_patch_also_ends_at),
                null, () -> h.navigateToSubPage(new TorchFixSubFragment(), "Torch fix", "Root required"));
    }

    private boolean canEnable(PermanentOption option) {
        SettingsHost h = host();
        if (h == null) return false;
        if (option == PermanentOption.WFD) return h.isCategoryAvailable(CompatChecker.CAT_SMART_VIEW);
        if (option == PermanentOption.BIXBY) {
            CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
            return device != null && device.isOneUi95OrNewer() && !device.isPortRomMismatch()
                    && !SysUiCrashGuard.isPaused(requireContext());
        }
        return true;
    }

    private void addOption(PreferenceCategory category, PermanentOption option,
                           SharedPreferences originals, boolean authorized) {
        String value = values.get(option);
        String saved = originals.getString(option.name(), null);
        boolean known = option.accepts(value);
        boolean on = option.enabled(value);
        boolean allowed = on || canEnable(option);
        String summary = option.detail;
        if (!known) summary = busy ? "Reading…" : "Unavailable or hidden on this build.";
        else if (!allowed) summary = "Unavailable on this device or paused by crash protection.";
        else if (value.isEmpty()) summary = "Default or hidden. " + summary;
        SwitchPreferenceCompat sw = addSwitchPref(category, option.title, summary, on,
                !busy && authorized && known && allowed, null);
        sw.setOnPreferenceChangeListener((preference, next) -> {
            confirm(option, value, option.encode(Boolean.TRUE.equals(next)), false);
            return false; // Only a verified readback may update the displayed state.
        });
        if (option.accepts(saved)) {
            boolean restore = !busy && authorized && known && (!option.enabled(saved) || canEnable(option));
            addActionPref(category, "Restore " + option.title,
                    "Original value · " + option.describe(saved), R.color.oneui_primary,
                    restore ? () -> confirm(option, value, saved, true) : null).setEnabled(restore);
        }
    }

    private void confirm(PermanentOption option, String before, String target, boolean restore) {
        if (busy || host() == null) return;
        String message = option.describe(before) + " → " + option.describe(target) + "\n\n"
                + option.detail + "\n\n" + (option.needsRoot()
                ? "This writes a device-wide property using root. It can stay active even if you remove the app."
                : "Shizuku will change this One UI setting. It may affect the whole device.");
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle(option.title).setMessage(message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(restore ? getString(R.string.ui_restore) : getString(R.string.apply_recommended), (d, w) -> apply(option, before, target)));
    }

    private void apply(PermanentOption option, String before, String target) {
        SettingsHost h = host();
        if (h == null || busy || !supported() || (option.enabled(target) && !canEnable(option))) return;
        Context context = requireContext().getApplicationContext();
        int token = ++generation;
        busy = true;
        if (!h.runExclusiveAsync(() -> {
            PermanentOption.Result result = PermanentSettings.change(context, option, before, target);
            main.post(() -> {
                if (generation != token || !isAdded() || getView() == null) return;
                busy = false;
                if (result == PermanentOption.Result.VERIFIED) {
                    values.put(option, target);
                    h.showToast(option.title + " · " + option.describe(target) + " · Verified");
                    reloadScreen();
                } else {
                    h.showToast(result.message);
                    refresh(false);
                }
            });
        })) busy = false;
        reloadScreen();
    }
}
