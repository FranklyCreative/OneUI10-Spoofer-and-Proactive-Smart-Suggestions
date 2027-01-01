package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/**
 * Full-flavor-only Download Hub (4 sub-menus + live Installed/Missing badges),
 * Restart & Verify hub, and 3-Step Walkthrough sub-pages.
 * Excluded from Google Play flavor so zero root/Xposed links or classes enter Play.
 */
final class FullToolsSubFragments {
    static final String URL_KERNELSU_NEXT = "https://github.com/KernelSU-Next/KernelSU-Next/releases";
    static final String URL_SHIZUKU = "https://shizuku.rikka.app/download/";
    static final String URL_GOOGLE_AI_STUDIO = "https://aistudio.google.com/apikey";

    static final String SEC_ROOT = "root";
    static final String SEC_HOOKS = "hooks";
    static final String SEC_AI = "ai";
    static final String SEC_COMPANIONS = "companions";

    private FullToolsSubFragments() {}

    /** Snapshot of installed vs missing core tool groups for Home and Download Hub badges. */
    static final class DownloadOverview {
        final boolean hasRootManager;
        final boolean hasHookOrShizuku;
        final boolean hasAiConfigured;
        final boolean hasCompanionOrPatch;
        final int installedCount;
        final int missingCount;

        DownloadOverview(boolean hasRootManager, boolean hasHookOrShizuku,
                         boolean hasAiConfigured, boolean hasCompanionOrPatch) {
            this.hasRootManager = hasRootManager;
            this.hasHookOrShizuku = hasHookOrShizuku;
            this.hasAiConfigured = hasAiConfigured;
            this.hasCompanionOrPatch = hasCompanionOrPatch;
            int ok = 0;
            if (hasRootManager) ok++;
            if (hasHookOrShizuku) ok++;
            if (hasAiConfigured) ok++;
            if (hasCompanionOrPatch) ok++;
            this.installedCount = ok;
            this.missingCount = 4 - ok;
        }

        String homeSummary() {
            return HomeUiState.formatDownloadHubSummary(installedCount, missingCount)
                    + " \u00b7 Root, Vector, AI models & APKs";
        }

        static DownloadOverview probe(Context ctx, SettingsHost h) {
            boolean root = firstVer(h, RootManager.BAKA, RootManager.KSU, RootManager.NEXT,
                    "com.topjohnwu.magisk") != null;
            boolean hooks = h.isModuleHookActive()
                    || firstVer(h, "org.matrix.vector.manager", "org.lsposed.vector",
                    "org.lsposed.manager", "io.github.jingmatrix.lsposed", RestartAccess.MANAGER) != null;
            boolean ai = AiRouter.canUseAi(ctx)
                    || CollectionsKeyStore.hasApiKey(ctx, CollectionsKeyStore.PROVIDER_GEMINI)
                    || GemmaRuntime.pickModel(ctx) != null;
            CompatChecker.DeviceSnapshot dev = h.getDeviceSnapshot();
            boolean comp = h.pkgVersion(BetaSupport.LABS) != null
                    || (dev != null && (dev.floatingXmlMounted || dev.torchBindMounted || dev.torchFlagPresent));
            return new DownloadOverview(root, hooks, ai, comp);
        }
    }

    /** Adds a consistent contextual Download / Update row at the bottom of any Features app page. */
    static void addContextualDownloadRow(@NonNull BaseSeslPrefsFragment frag,
                                         @NonNull PreferenceScreen screen,
                                         @NonNull SettingsHost h,
                                         @NonNull String section,
                                         @NonNull String summary) {
        PreferenceCategory dlCat = frag.addCategory(screen, frag.getString(R.string.tour_downloads));
        Preference row = frag.addNavigationPref(dlCat,
                R.drawable.ic_oui_download_circle_outline,
                frag.getString(R.string.tour_download),
                summary,
                null,
                () -> h.navigateToSubPage(SetupDownloadsFragment.newSection(section),
                        sectionTitle(section), sectionSubtitle(section)));
        MenuArtwork.icon(row, R.drawable.ic_oui_download_circle_outline, MenuArtwork.Tint.MINT);
    }

    static String sectionTitle(String section) {
        if (SEC_ROOT.equals(section)) return "Root Managers";
        if (SEC_HOOKS.equals(section)) return "Hook Frameworks & Shizuku";
        if (SEC_AI.equals(section)) return "AI Models & Gemini Key";
        if (SEC_COMPANIONS.equals(section)) return "Companion APKs & Built-in Modules";
        return "Download Modules & Tools";
    }

    static String sectionSubtitle(String section) {
        if (SEC_ROOT.equals(section)) return "KernelSU, OneSU, BakaSU & Magisk";
        if (SEC_HOOKS.equals(section)) return "ZygiskNext, Vector, LSPosed & Shizuku";
        if (SEC_AI.equals(section)) return "Free Gemini key & offline Gemma 4";
        if (SEC_COMPANIONS.equals(section)) return "Releases, Galaxy Labs & live patches";
        return "Official HTTPS links only";
    }

    static String firstVer(SettingsHost h, String... pkgs) {
        for (String p : pkgs) {
            String v = h.pkgVersion(p);
            if (v != null && !v.trim().isEmpty()) return v.trim();
        }
        return null;
    }

    /**
     * One-stop official Download Hub (browser-only HTTPS links, zero background downloads).
     * Landing page shows live Missing / Installed overview and 4 focused sub-menus.
     */
    public static final class SetupDownloadsFragment extends BaseSeslPrefsFragment {
        private static final String ARG_SECTION = "download_section";
        private static final String ROOT_CHECK = "check_with_root";
        private String snapshot;
        private boolean checking;
        private boolean requestedRoot;
        private boolean completedWhilePaused;
        private boolean rootUnavailable;

        static SetupDownloadsFragment newSection(String section) {
            SetupDownloadsFragment f = new SetupDownloadsFragment();
            if (section != null) {
                Bundle b = new Bundle();
                b.putString(ARG_SECTION, section);
                f.setArguments(b);
            }
            return f;
        }

        private String activeSection() {
            Bundle args = getArguments();
            return args != null ? args.getString(ARG_SECTION, null) : null;
        }

        private android.content.SharedPreferences scanSettings() {
            return requireContext().getSharedPreferences("module_detection", Context.MODE_PRIVATE);
        }

        @Override
        public void onResume() {
            super.onResume();
            String sec = activeSection();
            if (SEC_ROOT.equals(sec) || SEC_HOOKS.equals(sec)) {
                if (completedWhilePaused) {
                    completedWhilePaused = false;
                    return;
                }
                refreshModules(scanSettings().getBoolean(ROOT_CHECK, false));
            }
        }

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
            String label = checking ? "Checking\u2026" : status.summary + " \u00b7 Official HTTPS releases";
            addBadgeNavigationPref(category,
                    R.drawable.ic_oui_download_circle_outline,
                    title,
                    label,
                    checking ? "Checking" : (status.detected ? "Installed" : "Missing"),
                    status.detected ? R.color.oneui_success : R.color.oneui_warning,
                    status.detected ? R.color.oneui_success_container : R.color.oneui_warning_container,
                    () -> h.openUrl(url));
        }

        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
            SettingsHost h = host();
            if (h == null) return;
            String sec = activeSection();
            if (SEC_ROOT.equals(sec)) {
                buildRootSection(screen, h);
            } else if (SEC_HOOKS.equals(sec)) {
                buildHooksSection(screen, h);
            } else if (SEC_AI.equals(sec)) {
                buildAiSection(screen, h);
            } else if (SEC_COMPANIONS.equals(sec)) {
                buildCompanionsSection(screen, h);
            } else {
                buildLandingHub(screen, h);
            }
        }

        private void buildLandingHub(PreferenceScreen screen, SettingsHost h) {
            Context ctx = requireContext();
            DownloadOverview ov = DownloadOverview.probe(ctx, h);

            PreferenceCategory statusCat = addCategory(screen, "Overview");
            addActionPref(statusCat,
                    R.drawable.ic_oui_info_outline,
                    HomeUiState.formatDownloadHubSummary(ov.installedCount, ov.missingCount),
                    "All links open official HTTPS pages in your browser. OneUi Pro never runs background downloads.",
                    ov.missingCount == 0 ? R.color.oneui_success : R.color.oneui_primary,
                    null);
            addNavigationPref(statusCat, R.drawable.ic_oui_help,
                    "3-Step Guided Setup",
                    "New here? Open the plain-English walkthrough for " + SeslDesignHelper.friendlyCurrentDeviceName(),
                    null,
                    () -> h.navigateToSubPage(new WalkthroughFragment(),
                            "Guided setup", "3-step walkthrough"));

            PreferenceCategory hubs = addCategory(screen, "Download categories");

            Preference rootPref = addBadgeNavigationPref(hubs,
                    R.drawable.ic_oui_security_outline,
                    "Root Managers",
                    "KernelSU, KernelSU Next, BakaSU / OneSU & Magisk",
                    ov.hasRootManager ? "Installed" : "Missing",
                    ov.hasRootManager ? R.color.oneui_success : R.color.oneui_warning,
                    ov.hasRootManager ? R.color.oneui_success_container : R.color.oneui_warning_container,
                    () -> h.navigateToSubPage(newSection(SEC_ROOT),
                            sectionTitle(SEC_ROOT), sectionSubtitle(SEC_ROOT)));
            MenuArtwork.icon(rootPref, R.drawable.ic_oui_security_outline, MenuArtwork.Tint.ORANGE);

            Preference hooksPref = addBadgeNavigationPref(hubs,
                    R.drawable.ic_oui_labs_outline,
                    "Hook Frameworks & Shizuku",
                    "ZygiskNext, Vector (recommended), LSPosed JingMatrix & Shizuku",
                    ov.hasHookOrShizuku ? "Installed" : "Missing",
                    ov.hasHookOrShizuku ? R.color.oneui_success : R.color.oneui_warning,
                    ov.hasHookOrShizuku ? R.color.oneui_success_container : R.color.oneui_warning_container,
                    () -> h.navigateToSubPage(newSection(SEC_HOOKS),
                            sectionTitle(SEC_HOOKS), sectionSubtitle(SEC_HOOKS)));
            MenuArtwork.icon(hooksPref, R.drawable.ic_oui_labs_outline, MenuArtwork.Tint.PURPLE);

            Preference aiPref = addBadgeNavigationPref(hubs,
                    R.drawable.ic_oui_star_outline,
                    "AI Models & Gemini Key",
                    "Google AI Studio free Gemini API key, Gemma 4 E2B & Smart Replies",
                    ov.hasAiConfigured ? "Ready" : "Optional",
                    ov.hasAiConfigured ? R.color.oneui_success : R.color.oneui_primary,
                    ov.hasAiConfigured ? R.color.oneui_success_container : R.color.oneui_surface_variant,
                    () -> h.navigateToSubPage(newSection(SEC_AI),
                            sectionTitle(SEC_AI), sectionSubtitle(SEC_AI)));
            MenuArtwork.icon(aiPref, R.drawable.ic_oui_star_outline, MenuArtwork.Tint.SKY);

            Preference compPref = addBadgeNavigationPref(hubs,
                    R.drawable.ic_oui_apps_outline,
                    "Companion APKs & Built-in Modules",
                    "OneUi Pro Releases, Galaxy Labs, Companion Matrix, XML Patcher & Torch Fix",
                    ov.hasCompanionOrPatch ? "Installed" : "View",
                    ov.hasCompanionOrPatch ? R.color.oneui_success : R.color.oneui_primary,
                    ov.hasCompanionOrPatch ? R.color.oneui_success_container : R.color.oneui_surface_variant,
                    () -> h.navigateToSubPage(newSection(SEC_COMPANIONS),
                            sectionTitle(SEC_COMPANIONS), sectionSubtitle(SEC_COMPANIONS)));
            MenuArtwork.icon(compPref, R.drawable.ic_oui_apps_outline, MenuArtwork.Tint.MINT);
        }

        private void buildRootSection(PreferenceScreen screen, SettingsHost h) {
            PreferenceCategory installedCat = addCategory(screen, "Installed root managers");
            int found = 0;
            for (String pkg : new String[]{RootManager.BAKA, RootManager.KSU, RootManager.NEXT}) {
                String version = h.pkgVersion(pkg);
                if (version == null) continue;
                found++;
                android.content.pm.PackageManager pm = requireContext().getPackageManager();
                CharSequence label = null;
                try { label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)); }
                catch (android.content.pm.PackageManager.NameNotFoundException ignored) {}
                addBadgeNavigationPref(installedCat,
                        R.drawable.ic_oui_security_outline,
                        RootManager.displayName(pkg, label),
                        "Version " + version + " \u00b7 Tap to open and manage root access for OneUi Pro",
                        "Installed", R.color.oneui_success, R.color.oneui_success_container,
                        () -> openManager(h, pkg));
            }
            if (found == 0) {
                screen.removePreference(installedCat);
            }

            // OneSU and KernelSU share a package ID, so only the app label tells them apart.
            String ksuVersion = h.pkgVersion(RootManager.KSU);
            CharSequence ksuLabel = null;
            try {
                android.content.pm.PackageManager pm = requireContext().getPackageManager();
                ksuLabel = pm.getApplicationLabel(pm.getApplicationInfo(RootManager.KSU, 0));
            } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {}
            boolean oneSu = "OneSU".equals(RootManager.displayName(RootManager.KSU, ksuLabel));

            PreferenceCategory rootCat = addCategory(screen, "Official root managers");
            addDownloadRow(rootCat, h, "KernelSU",
                    "Official kernel-based root manager (Samsung OneSU uses this package ID)",
                    oneSu ? null : ksuVersion, Config.URL_KERNELSU);
            addDownloadRow(rootCat, h, "KernelSU Next",
                    "Official KernelSU Next releases for supported Samsung kernels",
                    h.pkgVersion(RootManager.NEXT), URL_KERNELSU_NEXT);
            addActionPref(rootCat,
                    "BakaSU / OneSU on Samsung",
                    "OneSU and BakaSU share KernelSU module compatibility. Grant superuser access to OneUi Pro inside your installed manager.",
                    null,
                    null);
            addDownloadRow(rootCat, h, "Magisk",
                    "Alternative permanent root manager (official GitHub releases)",
                    h.pkgVersion("com.topjohnwu.magisk"), Config.URL_MAGISK);

            PreferenceCategory oneRootCat = addCategory(screen, "1Root & OneSU");
            addDownloadRow(oneRootCat, h, "1Root (jonrazta89)",
                    "Roots selected Samsung builds until you restart. Check yours is listed. Needs Shizuku and OneSU. Use at your own risk.",
                    h.pkgVersion("com.one.root"), Config.URL_1ROOT);
            addDownloadRow(oneRootCat, h, "OneSU (jonrazta89)",
                    "KernelSU-compatible manager for Samsung, required by 1Root",
                    oneSu ? ksuVersion : null, Config.URL_ONESU);

            PreferenceCategory probeCat = addCategory(screen, "Optional module probe");
            addSwitchPref(probeCat, "Check modules with root",
                    rootUnavailable ? "Root check unavailable. Showing standard results. Toggle off and on to retry."
                            : "Allow a read-only root check for ZygiskNext and Vector when viewing Hook Frameworks.",
                    scanSettings().getBoolean(ROOT_CHECK, false), true, enabled -> {
                        scanSettings().edit().putBoolean(ROOT_CHECK, enabled).apply();
                        refreshModules(enabled);
                    });
        }

        private void buildHooksSection(PreferenceScreen screen, SettingsHost h) {
            PreferenceCategory xposedCat = addCategory(screen, "Xposed & Hook Frameworks");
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

            PreferenceCategory shizukuCat = addCategory(screen, "Shizuku (non-root helper)");
            if (RestartAccess.offerChoice(h)) {
                RestartAccess.State status = RestartAccess.state();
                boolean ready = status == RestartAccess.State.READY;
                addBadgeNavigationPref(shizukuCat,
                        R.drawable.ic_oui_apps_outline,
                        "Shizuku (installed)",
                        status.message,
                        ready ? "Ready" : "Open",
                        ready ? R.color.oneui_success : R.color.oneui_primary,
                        ready ? R.color.oneui_success_container : R.color.oneui_surface_variant,
                        () -> openManager(h, RestartAccess.MANAGER));
            }
            addDownloadRow(shizukuCat, h, "Shizuku Official Download",
                    "Change supported One UI settings and stop selected apps without root",
                    h.pkgVersion(RestartAccess.MANAGER), URL_SHIZUKU);
        }

        private void buildAiSection(PreferenceScreen screen, SettingsHost h) {
            Context ctx = requireContext();
            boolean hasGeminiKey = CollectionsKeyStore.hasApiKey(ctx, CollectionsKeyStore.PROVIDER_GEMINI)
                    || GeminiAuthStore.isFallbackActive(ctx);
            boolean hasGemma = GemmaRuntime.pickModel(ctx) != null;

            PreferenceCategory keysCat = addCategory(screen, "Cloud & On-Device Models");
            addBadgeNavigationPref(keysCat,
                    R.drawable.ic_oui_star_outline,
                    "Google AI Studio (Free Gemini API Key)",
                    "Get a free Gemini API key for glowing Proactive Assistance chips and replies",
                    hasGeminiKey ? "Saved" : "Missing",
                    hasGeminiKey ? R.color.oneui_success : R.color.oneui_warning,
                    hasGeminiKey ? R.color.oneui_success_container : R.color.oneui_warning_container,
                    () -> h.openUrl(URL_GOOGLE_AI_STUDIO));
            addBadgeNavigationPref(keysCat,
                    R.drawable.ic_oui_download_circle_outline,
                    "Gemma 4 E2B Model (Hugging Face)",
                    "Optional offline on-device Smart Replies (~2.58 GB, Apache 2.0)",
                    hasGemma ? "Installed" : "Optional",
                    hasGemma ? R.color.oneui_success : R.color.oneui_primary,
                    hasGemma ? R.color.oneui_success_container : R.color.oneui_surface_variant,
                    () -> h.openUrl(Config.URL_GEMMA_MODEL));

            PreferenceCategory setupCat = addCategory(screen, "Configure in OneUi Pro");
            addNavigationPref(setupCat, R.drawable.ic_oui_message_bot,
                    "Proactive Assistance & Gemini Key",
                    "Enable Proactive Assistance notification chips and connect your Gemini key",
                    null,
                    () -> h.navigateToSubPage(new FeatureHubFragments.ProactiveSmartFeatureFragment(),
                            "Smart Suggestions & Proactive", "Proactive chips, Gemini & Now Brief"));
            addNavigationPref(setupCat, R.drawable.ic_oui_settings_outline,
                    "On-Device Smart Replies & Model Import",
                    "Import a .litertlm Gemma model, save your Gemini API key, and manage rules",
                    null,
                    () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));
            addNavigationPref(setupCat, R.drawable.ic_oui_apps_outline,
                    "Companion Samsung APK Matrix",
                    "Check recommended Smart Suggestions & Samsung AI APK versions",
                    null,
                    () -> h.navigateToSubPage(new CompanionMatrixFragment(),
                            "Companion APK Matrix", "Tailored to " + Build.MODEL));
        }

        private void buildCompanionsSection(PreferenceScreen screen, SettingsHost h) {
            CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();

            PreferenceCategory releasesCat = addCategory(screen, "OneUi Pro & Companions");
            addBadgeNavigationPref(releasesCat,
                    R.drawable.ic_oui_download_circle_outline,
                    "OneUi Pro GitHub Releases",
                    "Installed: v" + h.installedVersionName() + " \u00b7 Browse all signed Full releases & changelogs",
                    "v" + h.installedVersionName(),
                    R.color.oneui_primary, R.color.oneui_surface_variant,
                    () -> h.openUrl(Config.URL_RELEASES));
            addActionPref(releasesCat,
                    "Latest Public Release",
                    "Jump straight to the newest public APK and SHA-256 checksum",
                    R.color.oneui_primary,
                    () -> h.openUrl(Config.URL_LATEST_RELEASE));
            addDownloadRow(releasesCat, h, "Galaxy Labs (by Eddie)",
                    "Optional companion module. Enable one module per feature to avoid overlap.",
                    h.pkgVersion(BetaSupport.LABS), ContributorLinks.LABS_RELEASE);
            addNavigationPref(releasesCat, R.drawable.ic_oui_apps_outline,
                    "Companion Samsung APK Matrix",
                    "Recommended Samsung APK versions for Android SDK " + (device != null ? device.sdkInt : Build.VERSION.SDK_INT),
                    null,
                    () -> h.navigateToSubPage(new CompanionMatrixFragment(),
                            "Companion APK Matrix", "Tailored to " + Build.MODEL));

            PreferenceCategory builtIn = addCategory(screen, "Built-in Zero-Reboot Modules");
            boolean xmlActive = device != null && device.floatingXmlMounted;
            addBadgeNavigationPref(builtIn,
                    R.drawable.ic_oui_labs_outline,
                    "Live Galaxy AI XML Patcher",
                    xmlActive
                            ? "Active \u00b7 Live bind-mounted (" + FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() + " safe tags)"
                            : "Zero reboot \u00b7 Keeps temporary root & DirtyFrag intact",
                    xmlActive ? "Installed" : "Off",
                    xmlActive ? R.color.oneui_success : R.color.oneui_primary,
                    xmlActive ? R.color.oneui_success_container : R.color.oneui_surface_variant,
                    () -> h.navigateToSubPage(new AiXmlPatchSubFragment(),
                            "Live AI XML Patcher", FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() + " safe tags \u00b7 zero reboot"));
            boolean torchActive = device != null && (device.torchBindMounted || device.torchFlagPresent);
            addBadgeNavigationPref(builtIn,
                    R.drawable.ic_oui_flashlight,
                    "Built-in Camera Assistant Torch Fix",
                    torchActive
                            ? "Active on this phone"
                            : "Zero reboot \u00b7 Keeps temporary root & DirtyFrag intact",
                    torchActive ? "Installed" : "Off",
                    torchActive ? R.color.oneui_success : R.color.oneui_primary,
                    torchActive ? R.color.oneui_success_container : R.color.oneui_surface_variant,
                    () -> h.navigateToSubPage(new TorchFixSubFragment(),
                            "Built-in Torch Fix", "Camera flashlight fix"));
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
            String sum = installed ? ("Version " + ver + " \u00b7 " + desc) : (desc + " \u00b7 Official HTTPS link");
            addBadgeNavigationPref(cat,
                    R.drawable.ic_oui_download_circle_outline,
                    title,
                    sum,
                    installed ? "Installed" : "Missing",
                    installed ? R.color.oneui_success : R.color.oneui_warning,
                    installed ? R.color.oneui_success_container : R.color.oneui_warning_container,
                    () -> h.openUrl(url));
        }
    }

    /** Clean Restart & Verify hub opened from Home's quick link. */
    public static final class RestartVerifyFragment extends BaseSeslPrefsFragment {
        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
            SettingsHost h = host();
            if (h == null) return;
            Context ctx = requireContext();
            RestartHelper.RestartPlan plan = h.getPendingRestartPlan();
            boolean hasPending = plan != null && plan.hasActions();

            PreferenceCategory restartCat = addCategory(screen, "Restart apps");
            addBadgeNavigationPref(restartCat,
                    R.drawable.ic_oui_restart,
                    hasPending ? "Apply pending restarts" : "Restart managed apps",
                    hasPending
                            ? HomeUiState.formatPendingCardSummary(plan.packagesToForceStop.size(), plan.needsSystemUiRestart)
                            : "Force-stop active target apps and reload System UI if needed",
                    hasPending ? "Pending" : "Ready",
                    hasPending ? R.color.oneui_warning : R.color.oneui_success,
                    hasPending ? R.color.oneui_warning_container : R.color.oneui_success_container,
                    () -> {
                        if (hasPending) h.openPendingRestartSheet();
                        else h.promptRestartAllOrPending(true);
                    });

            PreferenceCategory verifyCat = addCategory(screen, "Verify & Troubleshoot");
            addNavigationPref(verifyCat,
                    R.drawable.ic_oui_security_outline,
                    "Verify module (Spoof Check)",
                    "Check live One UI 10, AI 20271 & hook status in :spoofcheck",
                    R.color.oneui_success,
                    () -> startActivity(new Intent(ctx, SpoofTestActivity.class)));
            boolean hasGeminiKey = CollectionsKeyStore.hasApiKey(ctx, CollectionsKeyStore.PROVIDER_GEMINI);
            addNavigationPref(verifyCat,
                    R.drawable.ic_oui_star_outline,
                    "Gemini setup helper",
                    hasGeminiKey ? "Ask Gemini for tailored setup and troubleshooting steps"
                            : "Add a Gemini key for tailored help (offline guide works without one)",
                    null,
                    () -> h.navigateToSubPage(new SetupHelpFragment(),
                            "Gemini setup helper", "AI-guided setup & troubleshooting"));
            addActionPref(verifyCat,
                    R.drawable.ic_oui_star,
                    getString(R.string.auto_detect_apply),
                    "Re-applies recommended safe switches for " + SeslDesignHelper.friendlyCurrentDeviceName(),
                    null,
                    h::runOneTapAutoSetup);
            addNavigationPref(verifyCat,
                    R.drawable.ic_oui_help,
                    "Replay 6-step installation tour",
                    "Interactive walkthrough covering root, Vector scope & safe restarts",
                    null,
                    () -> WelcomeTour.open(getParentFragmentManager()));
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

            PreferenceCategory step1 = addCategory(screen, "Step 1 of 3 \u00b7 Root & Hook Manager");
            addActionPref(step1,
                    "Check BakaSU, OneSU, KernelSU or Magisk and Vector",
                    "Open Download Modules & Tools for official HTTPS links and optional Shizuku access.",
                    R.color.oneui_primary,
                    () -> h.navigateToSubPage(new SetupDownloadsFragment(),
                            "Download Modules & Tools", "Official HTTPS links only"));

            PreferenceCategory step2 = addCategory(screen, "Step 2 of 3 \u00b7 Enable & Tick Scope");
            addActionPref(step2,
                    "Auto-set up for my phone",
                    "Enables only compatible, safe switches for " + Build.MODEL,
                    R.color.oneui_primary,
                    h::runOneTapAutoSetup);
            addActionPref(step2,
                    "Open Managed Apps (Scope Checklist)",
                    "Tick the matching installed apps inside Vector or LSPosed",
                    null,
                    () -> h.navigateToSubPage(new ScopeChecklistFragment(),
                            "Managed Apps", "Installed apps to tick"));

            PreferenceCategory step3 = addCategory(screen, "Step 3 of 3 \u00b7 Restart Apps & Verify");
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
