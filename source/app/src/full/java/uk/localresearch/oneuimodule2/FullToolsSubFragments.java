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
    static final String URL_KERNELSU_NEXT = "https://github.com/KernelSU-Next/KernelSU-Next/releases";
    static final String URL_SHIZUKU = "https://shizuku.rikka.app/download/";
    static final String URL_GOOGLE_AI_STUDIO = "https://aistudio.google.com/apikey";

    private FullToolsSubFragments() {}

    /** One-stop official Setup & Downloads page (browser-only HTTPS links, zero background downloads). */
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

        @Override
        public void onResume() {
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
            String label = checking ? "Checking\u2026" : status.summary + " \u00b7 View official releases";
            addActionPref(category, title, label,
                    status.detected ? R.color.oneui_success : R.color.oneui_primary, () -> h.openUrl(url));
        }

        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
            SettingsHost h = host();
            if (h == null) return;
            CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();

            // 1. OneUi Pro Updates
            PreferenceCategory updatesCat = addCategory(screen, "OneUi Pro Updates");
            addActionPref(updatesCat,
                    "OneUi Pro GitHub Releases",
                    "Installed: " + h.installedVersionName() + " \u00b7 Browse all signed Full releases & changelogs",
                    R.color.oneui_primary,
                    () -> h.openUrl(Config.URL_RELEASES));
            addActionPref(updatesCat,
                    "Latest Public Release",
                    "Jump straight to the newest public APK and SHA-256 checksum",
                    R.color.oneui_primary,
                    () -> h.openUrl(Config.URL_LATEST_RELEASE));
            addNavigationPref(updatesCat, R.drawable.ic_oui_help,
                    "3-Step Guided Setup",
                    "New here? Open the plain-English walkthrough for your phone",
                    null,
                    () -> h.navigateToSubPage(new WalkthroughFragment(),
                            "Guided setup", "3-step walkthrough"));

            // 2. Root Managers
            PreferenceCategory rootCat = addCategory(screen, "Root Managers");
            for (String pkg : new String[]{RootManager.BAKA, RootManager.KSU, RootManager.NEXT}) {
                String version = h.pkgVersion(pkg);
                if (version == null) continue;
                android.content.pm.PackageManager pm = requireContext().getPackageManager();
                CharSequence label = null;
                try { label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)); }
                catch (android.content.pm.PackageManager.NameNotFoundException ignored) {}
                addActionPref(rootCat, RootManager.displayName(pkg, label) + " (installed)",
                        "Version " + version + " \u00b7 Tap to open and manage root access for OneUi Pro",
                        R.color.oneui_success, () -> openManager(h, pkg));
            }
            addDownloadRow(rootCat, h, "KernelSU",
                    "Official kernel-based root manager (Samsung OneSU uses this package ID)",
                    h.pkgVersion(RootManager.KSU), Config.URL_KERNELSU);
            addDownloadRow(rootCat, h, "KernelSU Next",
                    "Official KernelSU Next releases for supported Samsung kernels",
                    h.pkgVersion(RootManager.NEXT), URL_KERNELSU_NEXT);
            addActionPref(rootCat,
                    "BakaSU / OneSU on Samsung",
                    "OneSU and BakaSU share KernelSU module compatibility. Grant superuser access to OneUi Pro inside your installed manager.",
                    null,
                    null);
            addDownloadRow(rootCat, h, "Magisk",
                    "Alternative permanent root manager (GitHub releases)",
                    h.pkgVersion("com.topjohnwu.magisk"), Config.URL_MAGISK);

            // 3. Xposed / Hook Frameworks
            PreferenceCategory xposedCat = addCategory(screen, "Xposed / Hook Frameworks");
            addSwitchPref(xposedCat, "Check modules with root",
                    rootUnavailable ? "Root check unavailable. Showing standard results. Toggle off and on to retry."
                            : "Allow a read-only root check for ZygiskNext and Vector each time this page opens.",
                    scanSettings().getBoolean(ROOT_CHECK, false), true, enabled -> {
                        scanSettings().edit().putBoolean(ROOT_CHECK, enabled).apply();
                        refreshModules(enabled);
                    });
            moduleRow(xposedCat, h, "ZygiskNext", ModuleProbe.NEXT, null, Config.URL_ZYGISKNEXT);
            moduleRow(xposedCat, h, "Vector (recommended)", ModuleProbe.VECTOR,
                    firstVer(h, "org.matrix.vector.manager", "org.lsposed.vector"), Config.URL_VECTOR);
            addDownloadRow(xposedCat, h, "LSPosed (JingMatrix)",
                    "Maintained LSPosed fork for Android 14-17",
                    firstVer(h, "org.lsposed.manager", "io.github.jingmatrix.lsposed"), Config.URL_LSPOSED);

            // 4. Non-Root Helper
            PreferenceCategory shizukuCat = addCategory(screen, "Non-Root Helper");
            if (RestartAccess.offerChoice(h)) {
                RestartAccess.State status = RestartAccess.state();
                addActionPref(shizukuCat, "Shizuku (installed)", status.message,
                        status == RestartAccess.State.READY ? R.color.oneui_success : R.color.oneui_primary,
                        () -> openManager(h, RestartAccess.MANAGER));
            }
            addDownloadRow(shizukuCat, h, "Shizuku Official Download",
                    "Change supported One UI settings and stop selected apps without root",
                    h.pkgVersion(RestartAccess.MANAGER), URL_SHIZUKU);

            // 5. Built-in Zero-Reboot Modules
            PreferenceCategory builtIn = addCategory(screen, "Built-in Zero-Reboot Modules");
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

            // 6. Companion Apps & AI Models
            PreferenceCategory aiCat = addCategory(screen, "Companion Apps & AI Models");
            addDownloadRow(aiCat, h, "Galaxy Labs (by Eddie)",
                    "Optional companion module. Enable one module per feature to avoid overlap.",
                    h.pkgVersion(BetaSupport.LABS), ContributorLinks.LABS_RELEASE);
            addActionPref(aiCat,
                    "Companion Samsung APK Matrix",
                    "Recommended Samsung APK versions for Android SDK " + (device != null ? device.sdkInt : Build.VERSION.SDK_INT),
                    R.color.oneui_primary,
                    () -> h.navigateToSubPage(new CompanionMatrixFragment(),
                            "Companion APK Matrix", "Tailored to " + Build.MODEL));
            addActionPref(aiCat,
                    "Gemma 4 E2B Model (Hugging Face)",
                    "Optional offline on-device Smart Replies (~2.58 GB, Apache 2.0)",
                    R.color.oneui_primary,
                    () -> h.openUrl(Config.URL_GEMMA_MODEL));
            addActionPref(aiCat,
                    "Google AI Studio (Free Gemini API Key)",
                    "Get a free Gemini API key for glowing Proactive Assistance chips and replies",
                    R.color.oneui_primary,
                    () -> h.openUrl(URL_GOOGLE_AI_STUDIO));
            addNavigationPref(aiCat, R.drawable.ic_oui_message_bot,
                    "Configure Proactive Assistance & Gemini Key",
                    "Enable the glowing floating popup, choose apps, and connect your Gemini key",
                    null,
                    () -> h.navigateToSubPage(new ProactiveAssistanceFragment(),
                            "Proactive Assistance", "Gemini chips, popup & Bixby"));
            addActionPref(aiCat,
                    "Configure On-Device Smart Replies",
                    "Import a .litertlm model, save your Gemini API key, and manage reply rules",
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
            String sum = installed ? ("Installed (v" + ver + ") \u00b7 " + desc) : (desc + " \u00b7 Tap to open official link");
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
                    "Open Modules & downloads for official links and optional Shizuku access.",
                    R.color.oneui_primary,
                    () -> h.navigateToSubPage(new SetupDownloadsFragment(),
                            "Modules & downloads", "Official links"));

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
