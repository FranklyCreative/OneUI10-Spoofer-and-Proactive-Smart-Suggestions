package uk.localresearch.oneuimodule2;

import android.content.Intent;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/**
 * Full-flavor-only Setup & Downloads and 3-Step Walkthrough sub-pages
 * (excluded from Google Play flavor so zero root/Xposed links or classes enter the Play AAB).
 */
final class FullToolsSubFragments {
    private FullToolsSubFragments() {}

    /** One-stop official Setup & Downloads page (browser-only, zero background downloads). */
    public static final class SetupDownloadsFragment extends BaseSeslPrefsFragment {
        private static final String ROOT_CHECK = "check_with_root";
        private String snapshot;
        private boolean checking;
        private boolean requestedRoot;
        private boolean completedWhilePaused;
        private boolean rootUnavailable;

        private android.content.SharedPreferences scanSettings() {
            return requireContext().getSharedPreferences("module_detection", android.content.Context.MODE_PRIVATE);
        }

        @Override public void onResume() {
            super.onResume();
            if (completedWhilePaused) {
                completedWhilePaused = false;
                return;
            }
            refreshModules(scanSettings().getBoolean(ROOT_CHECK, false));
        }

        // The root manager dialog can pause and resume this page during a check.
        private void refreshModules(boolean withRoot) {
            requestedRoot = withRoot;
            if (checking) return;
            checking = true;
            snapshot = null;
            rootUnavailable = false;
            reloadScreen();
            android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
            new Thread(() -> {
                String output = RestartHelper.readModuleStatus(withRoot);
                boolean failed = withRoot && (output == null || !output.contains("module|"));
                String result = failed ? RestartHelper.readModuleStatus(false) : output;
                main.post(() -> {
                    checking = false;
                    if (!isAdded() || getView() == null) return;
                    if (requestedRoot != withRoot) {
                        refreshModules(requestedRoot);
                        return;
                    }
                    snapshot = result;
                    rootUnavailable = failed;
                    completedWhilePaused = !isResumed();
                    if (!completedWhilePaused) reloadScreen();
                });
            }, "module-status").start();
        }

        private void moduleRow(PreferenceCategory category, SettingsHost h, String title,
                               String id, String manager, String url) {
            ModuleProbe status = ModuleProbe.read(snapshot, id, manager);
            String label = checking ? "Checking…" : status.summary + " · View releases";
            addActionPref(category, title, label,
                    status.detected ? R.color.oneui_success : R.color.oneui_primary, () -> h.openUrl(url));
        }

        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
            SettingsHost h = host();
            if (h == null) return;
            CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();

            PreferenceCategory mgrCat = addCategory(screen, "Root & Xposed Managers");
            boolean found = false;
            for (String pkg : new String[]{RootManager.BAKA, RootManager.KSU, RootManager.NEXT}) {
                String version = h.pkgVersion(pkg);
                if (version == null) continue;
                android.content.pm.PackageManager pm = requireContext().getPackageManager();
                CharSequence label = null;
                try { label = pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)); }
                catch (android.content.pm.PackageManager.NameNotFoundException ignored) {}
                found = true;
                addActionPref(mgrCat, RootManager.displayName(pkg,label), "Installed · " + version
                                + "\nOpen to manage root access for OneUi Pro.",
                        R.color.oneui_success, () -> openManager(h, pkg));
            }
            if (!found) addDownloadRow(mgrCat, h, "KernelSU", "OneSU on Samsung also uses the KernelSU package",
                    null, Config.URL_KERNELSU);
            addDownloadRow(mgrCat, h, "Magisk", "Alternative permanent root manager",
                    h.pkgVersion("com.topjohnwu.magisk"), Config.URL_MAGISK);
            addSwitchPref(mgrCat, "Check modules with root",
                    rootUnavailable ? "Root check unavailable. Showing standard results. Toggle off and on to retry."
                            : "Allow a read-only root check for ZygiskNext and Vector each time this page opens.",
                    scanSettings().getBoolean(ROOT_CHECK, false), true, enabled -> {
                        scanSettings().edit().putBoolean(ROOT_CHECK, enabled).apply();
                        refreshModules(enabled);
                    });
            moduleRow(mgrCat, h, "ZygiskNext", ModuleProbe.NEXT, null, Config.URL_ZYGISKNEXT);
            moduleRow(mgrCat, h, "Vector", ModuleProbe.VECTOR,
                    firstVer(h, "org.matrix.vector.manager", "org.lsposed.vector"), Config.URL_VECTOR);
            addDownloadRow(mgrCat, h, "LSPosed (JingMatrix)", "Maintained LSPosed alternative",
                    firstVer(h, "org.lsposed.manager", "io.github.jingmatrix.lsposed"), Config.URL_LSPOSED);

            PreferenceCategory restart = addCategory(screen, "Optional Shizuku access");
            if (RestartAccess.offerChoice(h)) {
                RestartAccess.State status = RestartAccess.state();
                addActionPref(restart, "Shizuku", status.message,
                        status == RestartAccess.State.READY ? R.color.oneui_success : R.color.oneui_primary,
                        () -> openManager(h, RestartAccess.MANAGER));
            } else {
                addDownloadRow(restart, h, "Shizuku", "Change supported One UI settings and stop selected apps without root",
                        null, "https://shizuku.rikka.app/download/");
            }

            PreferenceCategory builtIn = addCategory(screen, "Bundled Live Modules (Zero Reboot)");
            addActionPref(builtIn,
                    "Live Galaxy AI XML Patcher",
                    device != null && device.floatingXmlMounted
                            ? "Active \u00b7 Live bind-mounted"
                            : "Zero reboot \u00b7 Keeps temporary root & DirtyFrag intact",
                    device != null && device.floatingXmlMounted ? R.color.oneui_success : R.color.oneui_primary,
                    () -> h.navigateToSubPage(new AiXmlPatchSubFragment(),
                            "Live AI XML Patcher", FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() + " safe tags \u00b7 zero reboot"));
            addActionPref(builtIn,
                    "Built-in Camera Assistant Torch Fix",
                    device != null && (device.torchBindMounted || device.torchFlagPresent)
                            ? "Active"
                            : "Zero reboot \u00b7 Keeps temporary root & DirtyFrag intact",
                    device != null && (device.torchBindMounted || device.torchFlagPresent)
                            ? R.color.oneui_success : R.color.oneui_primary,
                    () -> h.navigateToSubPage(new TorchFixSubFragment(),
                            "Built-in Torch Fix", "Camera flashlight fix"));

            PreferenceCategory aiCat = addCategory(screen, "Companion APKs & Gemma 4");
            addDownloadRow(aiCat, h, "Galaxy Labs", "Optional companion by Eddie. Use one module per feature.",
                    h.pkgVersion(BetaSupport.LABS), ContributorLinks.LABS_RELEASE);
            addActionPref(aiCat,
                    "Companion APK Matrix",
                    "Recommended Samsung APK versions for Android SDK " + (device != null ? device.sdkInt : Build.VERSION.SDK_INT),
                    R.color.oneui_primary,
                    () -> h.navigateToSubPage(new CompanionMatrixFragment(),
                            "Companion APK Matrix", "Tailored to " + Build.MODEL));
            addActionPref(aiCat,
                    "Gemma 4 E2B Model (Hugging Face)",
                    "Optional on-device Smart Replies (~2.58 GB, Apache 2.0)",
                    R.color.oneui_primary,
                    () -> h.openUrl(Config.URL_GEMMA_MODEL));
            addActionPref(aiCat,
                    "Configure Proactive Smart Replies",
                    "Import .litertlm model and manage notification rules",
                    null,
                    () -> startActivity(new Intent(requireContext(), SuggestionsSettingsActivity.class)));
        }

        private void openManager(SettingsHost h, String pkg) {
            Intent intent = h.safeLaunchIntent(pkg);
            if (intent != null) {
                try {
                    startActivity(intent);
                    return;
                } catch (android.content.ActivityNotFoundException | SecurityException ignored) {}
            }
            h.showToast("Open the manager from your apps screen.");
        }

        private void addDownloadRow(PreferenceCategory cat, SettingsHost h,
                                    String title, String desc, String ver, String url) {
            boolean installed = ver != null && !ver.trim().isEmpty();
            String sum = installed ? ("Installed (v" + ver + ") \u00b7 " + desc) : (desc + " \u00b7 Tap to download");
            addActionPref(cat, title, sum,
                    installed ? R.color.oneui_success : R.color.oneui_primary,
                    () -> h.openUrl(url));
        }

        private static String firstVer(SettingsHost h, String... pkgs) {
            for (String p : pkgs) {
                String v = h.pkgVersion(p);
                if (v != null) return v;
            }
            return null;
        }
    }

    /** 3-Step Guided Setup Walkthrough sub-page. */
    public static final class WalkthroughFragment extends BaseSeslPrefsFragment {
        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
            SettingsHost h = host();
            if (h == null) return;
            CompatChecker.DeviceSummary summary = CompatChecker.summarizeForDevice(h.getDeviceSnapshot());

            PreferenceCategory devCat = addCategory(screen, "Your Phone (" + Build.MODEL + ")");
            addActionPref(devCat, summary.headline,
                    summary.androidLabel + "\n" + summary.detail,
                    summary.portRom ? R.color.oneui_warning : R.color.oneui_primary,
                    null);

            PreferenceCategory step1 = addCategory(screen, "Step 1 of 3 \u00b7 Root & Xposed Manager");
            addActionPref(step1,
                    "Check BakaSU, OneSU, KernelSU or Magisk and Vector",
                    "Open Setup & downloads to check your manager and optional Shizuku access.",
                    R.color.oneui_primary,
                    () -> h.navigateToSubPage(new SetupDownloadsFragment(),
                            "Setup & Downloads", "Official links"));

            PreferenceCategory step2 = addCategory(screen, "Step 2 of 3 \u00b7 Enable & Scope");
            addActionPref(step2,
                    "Auto-set up for my phone",
                    "Enables only compatible, safe switches for " + Build.MODEL,
                    R.color.oneui_primary,
                    h::runOneTapAutoSetup);
            addActionPref(step2,
                    "Open Scope Checklist",
                    "Tick the matching installed apps inside Vector or LSPosed",
                    null,
                    () -> h.navigateToSubPage(new ScopeChecklistFragment(),
                            "Scope Checklist", "Installed apps to tick"));

            PreferenceCategory step3 = addCategory(screen, "Step 3 of 3 \u00b7 Apply & Verify");
            addActionPref(step3,
                    "Apply & restart scoped apps",
                    "Stop apps with root or Shizuku. Reopen them to apply changes.",
                    R.color.oneui_primary,
                    () -> h.promptRestartAllOrPending(false));
            addActionPref(step3,
                    "Open Built-in Spoof Check",
                    "Verify One UI 10 & AI 20271 values live in :spoofcheck",
                    R.color.oneui_success,
                    () -> startActivity(new Intent(requireContext(), SpoofTestActivity.class)));
        }
    }
}
