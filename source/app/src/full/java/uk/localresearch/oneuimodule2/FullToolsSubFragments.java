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
        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
            SettingsHost h = host();
            if (h == null) return;
            CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();

            PreferenceCategory mgrCat = addCategory(screen, "Root & Xposed Managers");
            addDownloadRow(mgrCat, h, "KernelSU", "Recommended root manager for temp root / DirtyFrag",
                    firstVer(h, "me.weishu.kernelsu", "com.rifsxd.ksunext"), Config.URL_KERNELSU);
            addDownloadRow(mgrCat, h, "Magisk", "Alternative permanent root manager",
                    h.pkgVersion("com.topjohnwu.magisk"), Config.URL_MAGISK);
            addDownloadRow(mgrCat, h, "ZygiskNext", "Required Zygisk module for KernelSU or Magisk",
                    null, Config.URL_ZYGISKNEXT);
            addDownloadRow(mgrCat, h, "Vector", "Recommended Xposed engine for Android 11 to 17",
                    firstVer(h, "org.matrix.vector.manager", "org.lsposed.vector"), Config.URL_VECTOR);
            addDownloadRow(mgrCat, h, "LSPosed (JingMatrix)", "Maintained LSPosed alternative",
                    firstVer(h, "org.lsposed.manager", "io.github.jingmatrix.lsposed"), Config.URL_LSPOSED);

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
                    "Install KernelSU/Magisk, ZygiskNext & Vector",
                    "All official GitHub release links are gathered in Setup & Downloads.",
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
                    "Force-stops changed apps so updated flags take effect right away",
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
