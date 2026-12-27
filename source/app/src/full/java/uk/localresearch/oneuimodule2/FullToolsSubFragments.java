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
        final boolean hasHookManager;
        final boolean hasHookOrShizuku;
        final boolean hasAiConfigured;
        final boolean hasCompanionOrPatch;
        final int installedCount;
        final int missingCount;

        DownloadOverview(boolean hasRootManager, boolean hasHookManager, boolean hasShizuku,
                         boolean hasAiConfigured, boolean hasCompanionOrPatch) {
            this.hasRootManager = hasRootManager;
            this.hasHookManager = hasHookManager;
            this.hasHookOrShizuku = hasHookManager || hasShizuku;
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
                    + " \u00b7 Managers, AI models & APKs";
        }

        // Package visibility tells us which manager apps are installed, never a root
        // grant, a running framework, or which apps the user selected in its scope.
        boolean managersInstalled() {
            return hasRootManager && hasHookManager;
        }

        String managerSummary() {
            if (managersInstalled()) return "Root and hook manager apps installed. Check activation separately.";
            if (hasHookManager) return "Hook manager installed. Review root manager options.";
            if (hasHookOrShizuku) return "Shizuku can help with restarts. App hooks need Vector or LSPosed.";
            if (hasRootManager) return "Root manager installed. Check Vector or LSPosed.";
            return "Review root managers and hook frameworks in Downloads.";
        }

        static DownloadOverview probe(Context ctx, SettingsHost h) {
            boolean root = firstVer(h, RootManager.BAKA, RootManager.KSU, RootManager.NEXT,
                    "com.topjohnwu.magisk") != null;
            boolean hooks = firstVer(h, "org.matrix.vector.manager", "org.lsposed.vector",
                    "org.lsposed.manager", "io.github.jingmatrix.lsposed") != null;
            boolean shizuku = firstVer(h, RestartAccess.MANAGER) != null;
            boolean ai = AiRouter.canUseAi(ctx)
                    || CollectionsKeyStore.hasApiKey(ctx, CollectionsKeyStore.PROVIDER_GEMINI)
                    || GemmaRuntime.pickModel(ctx) != null;
            CompatChecker.DeviceSnapshot dev = h.getDeviceSnapshot();
            boolean comp = h.pkgVersion(BetaSupport.LABS) != null
                    || (dev != null && (dev.floatingXmlMounted || dev.torchBindMounted || dev.torchFlagPresent));
            return new DownloadOverview(root, hooks, shizuku, ai, comp);
        }
    }

    /** Adds a consistent contextual Download / Update row at the bottom of any Features app page. */
    static void addContextualDownloadRow(@NonNull BaseSeslPrefsFragment frag,
                                         @NonNull PreferenceScreen screen,
                                         @NonNull SettingsHost h,
                                         @NonNull String section,
                                         @NonNull String summary) {
        PreferenceCategory dlCat = frag.addCategory(screen, "Downloads & updates");
        Preference row = frag.addNavigationPref(dlCat,
                R.drawable.ic_oui_download_circle_outline,
                "Download or update required apps & modules",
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
                    checking ? getString(R.string.ui_checking) : (status.detected ? getString(R.string.gemma_badge_installed) : getString(R.string.ui_missing)),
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
                    getString(R.string.ui_all_links_open_official_https_pages_in),
                    ov.missingCount == 0 ? R.color.oneui_success : R.color.oneui_primary,
                    null);
            addNavigationPref(statusCat, R.drawable.ic_oui_help,
                    getString(R.string.ui_3_step_guided_setup),
                    "New here? Open the plain-English walkthrough for " + SeslDesignHelper.friendlyCurrentDeviceName(),
                    null,
                    () -> h.navigateToSubPage(new WalkthroughFragment(),
                            "Guided setup", "3-step walkthrough"));

            PreferenceCategory hubs = addCategory(screen, "Download categories");

            Preference rootPref = addBadgeNavigationPref(hubs,
                    R.drawable.ic_oui_security_outline,
                    getString(R.string.ui_root_managers),
                    getString(R.string.ui_kernelsu_kernelsu_next_bakasu_onesu_magisk),
                    ov.hasRootManager ? getString(R.string.gemma_badge_installed) : getString(R.string.ui_missing),
                    ov.hasRootManager ? R.color.oneui_success : R.color.oneui_warning,
                    ov.hasRootManager ? R.color.oneui_success_container : R.color.oneui_warning_container,
                    () -> h.navigateToSubPage(newSection(SEC_ROOT),
                            sectionTitle(SEC_ROOT), sectionSubtitle(SEC_ROOT)));
            MenuArtwork.icon(rootPref, R.drawable.ic_oui_security_outline, MenuArtwork.Tint.ORANGE);

            Preference hooksPref = addBadgeNavigationPref(hubs,
                    R.drawable.ic_oui_labs_outline,
                    getString(R.string.ui_hook_frameworks_shizuku),
                    getString(R.string.ui_zygisknext_vector_recommended_lsposed_jingmatrix_shizuku),
                    ov.hasHookOrShizuku ? getString(R.string.gemma_badge_installed) : getString(R.string.ui_missing),
                    ov.hasHookOrShizuku ? R.color.oneui_success : R.color.oneui_warning,
                    ov.hasHookOrShizuku ? R.color.oneui_success_container : R.color.oneui_warning_container,
                    () -> h.navigateToSubPage(newSection(SEC_HOOKS),
                            sectionTitle(SEC_HOOKS), sectionSubtitle(SEC_HOOKS)));
            MenuArtwork.icon(hooksPref, R.drawable.ic_oui_labs_outline, MenuArtwork.Tint.PURPLE);

            Preference aiPref = addBadgeNavigationPref(hubs,
                    R.drawable.ic_oui_star_outline,
                    getString(R.string.ui_ai_models_gemini_key),
                    getString(R.string.ui_google_ai_studio_free_gemini_api_key_2),
                    ov.hasAiConfigured ? getString(R.string.ui_ready) : getString(R.string.proactive_tile_hint_value),
                    ov.hasAiConfigured ? R.color.oneui_success : R.color.oneui_primary,
                    ov.hasAiConfigured ? R.color.oneui_success_container : R.color.oneui_surface_variant,
                    () -> h.navigateToSubPage(newSection(SEC_AI),
                            sectionTitle(SEC_AI), sectionSubtitle(SEC_AI)));
            MenuArtwork.icon(aiPref, R.drawable.ic_oui_star_outline, MenuArtwork.Tint.SKY);

            Preference compPref = addBadgeNavigationPref(hubs,
                    R.drawable.ic_oui_apps_outline,
                    getString(R.string.ui_companion_apks_built_in_modules),
                    getString(R.string.ui_oneui_pro_releases_galaxy_labs_companion_matrix),
                    ov.hasCompanionOrPatch ? getString(R.string.gemma_badge_installed) : getString(R.string.ui_view),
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
                        getString(R.string.gemma_badge_installed), R.color.oneui_success, R.color.oneui_success_container,
                        () -> openManager(h, pkg));
            }
            if (found == 0) {
                screen.removePreference(installedCat);
            }

            PreferenceCategory rootCat = addCategory(screen, "Official root managers");
            addDownloadRow(rootCat, h, "KernelSU",
                    getString(R.string.ui_official_kernel_based_root_manager_samsung_onesu),
                    h.pkgVersion(RootManager.KSU), Config.URL_KERNELSU);
            addDownloadRow(rootCat, h, getString(R.string.ui_kernelsu_next),
                    getString(R.string.ui_official_kernelsu_next_releases_for_supported_samsung),
                    h.pkgVersion(RootManager.NEXT), URL_KERNELSU_NEXT);
            addActionPref(rootCat,
                    getString(R.string.ui_bakasu_onesu_on_samsung),
                    getString(R.string.ui_onesu_and_bakasu_share_kernelsu_module_compatibility),
                    null,
                    null);
            addDownloadRow(rootCat, h, "Magisk",
                    getString(R.string.ui_alternative_permanent_root_manager_official_github_releases),
                    h.pkgVersion("com.topjohnwu.magisk"), Config.URL_MAGISK);

            PreferenceCategory probeCat = addCategory(screen, "Optional module probe");
            addSwitchPref(probeCat, getString(R.string.ui_check_modules_with_root),
                    rootUnavailable ? getString(R.string.ui_root_check_unavailable_showing_standard_results_toggle)
                            : getString(R.string.ui_allow_a_read_only_root_check_for_2),
                    scanSettings().getBoolean(ROOT_CHECK, false), true, enabled -> {
                        scanSettings().edit().putBoolean(ROOT_CHECK, enabled).apply();
                        refreshModules(enabled);
                    });
        }

        private void buildHooksSection(PreferenceScreen screen, SettingsHost h) {
            PreferenceCategory xposedCat = addCategory(screen, "Xposed & Hook Frameworks");
            addSwitchPref(xposedCat, getString(R.string.ui_check_modules_with_root),
                    rootUnavailable ? getString(R.string.ui_root_check_unavailable_showing_standard_results_toggle)
                            : getString(R.string.ui_allow_a_read_only_root_check_for),
                    scanSettings().getBoolean(ROOT_CHECK, false), true, enabled -> {
                        scanSettings().edit().putBoolean(ROOT_CHECK, enabled).apply();
                        refreshModules(enabled);
                    });
            moduleRow(xposedCat, h, "ZygiskNext", ModuleProbe.NEXT, null, Config.URL_ZYGISKNEXT);
            moduleRow(xposedCat, h, "Vector (recommended)", ModuleProbe.VECTOR,
                    firstVer(h, "org.matrix.vector.manager", "org.lsposed.vector"), Config.URL_VECTOR);
            addDownloadRow(xposedCat, h, getString(R.string.ui_lsposed_jingmatrix),
                    getString(R.string.ui_maintained_lsposed_fork_for_android_14_17),
                    firstVer(h, "org.lsposed.manager", "io.github.jingmatrix.lsposed"), Config.URL_LSPOSED);

            PreferenceCategory shizukuCat = addCategory(screen, "Shizuku (non-root helper)");
            if (RestartAccess.offerChoice(h)) {
                RestartAccess.State status = RestartAccess.state();
                boolean ready = status == RestartAccess.State.READY;
                addBadgeNavigationPref(shizukuCat,
                        R.drawable.ic_oui_apps_outline,
                        getString(R.string.ui_shizuku_installed),
                        status.message,
                        ready ? getString(R.string.ui_ready) : getString(R.string.ui_open),
                        ready ? R.color.oneui_success : R.color.oneui_primary,
                        ready ? R.color.oneui_success_container : R.color.oneui_surface_variant,
                        () -> openManager(h, RestartAccess.MANAGER));
            }
            addDownloadRow(shizukuCat, h, getString(R.string.ui_shizuku_official_download),
                    getString(R.string.ui_change_supported_one_ui_settings_and_stop),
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
                    getString(R.string.ui_google_ai_studio_free_gemini_api_key),
                    getString(R.string.ui_get_a_free_gemini_api_key_for),
                    hasGeminiKey ? getString(R.string.ui_saved) : getString(R.string.ui_missing),
                    hasGeminiKey ? R.color.oneui_success : R.color.oneui_warning,
                    hasGeminiKey ? R.color.oneui_success_container : R.color.oneui_warning_container,
                    () -> h.openUrl(URL_GOOGLE_AI_STUDIO));
            addBadgeNavigationPref(keysCat,
                    R.drawable.ic_oui_download_circle_outline,
                    getString(R.string.ui_gemma_4_e2b_model_hugging_face),
                    getString(R.string.ui_optional_offline_on_device_smart_replies_2),
                    hasGemma ? getString(R.string.gemma_badge_installed) : getString(R.string.proactive_tile_hint_value),
                    hasGemma ? R.color.oneui_success : R.color.oneui_primary,
                    hasGemma ? R.color.oneui_success_container : R.color.oneui_surface_variant,
                    () -> h.openUrl(Config.URL_GEMMA_MODEL));

            PreferenceCategory setupCat = addCategory(screen, "Configure in OneUi Pro");
            addNavigationPref(setupCat, R.drawable.ic_oui_message_bot,
                    getString(R.string.ui_proactive_assistance_gemini_key),
                    getString(R.string.ui_enable_proactive_assistance_notification_chips_and_connect),
                    null,
                    () -> h.navigateToSubPage(new FeatureHubFragments.ProactiveSmartFeatureFragment(),
                            "Smart Suggestions & Proactive", "Proactive chips, Gemini & Now Brief"));
            addNavigationPref(setupCat, R.drawable.ic_oui_settings_outline,
                    getString(R.string.ui_on_device_smart_replies_model_import),
                    getString(R.string.ui_import_a_litertlm_gemma_model_save_your),
                    null,
                    () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));
            addNavigationPref(setupCat, R.drawable.ic_oui_apps_outline,
                    getString(R.string.ui_companion_samsung_apk_matrix),
                    getString(R.string.ui_check_recommended_smart_suggestions_samsung_ai_apk),
                    null,
                    () -> h.navigateToSubPage(new CompanionMatrixFragment(),
                            "Companion APK Matrix", "Tailored to " + Build.MODEL));
        }

        private void buildCompanionsSection(PreferenceScreen screen, SettingsHost h) {
            CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();

            PreferenceCategory releasesCat = addCategory(screen, "OneUi Pro & Companions");
            addBadgeNavigationPref(releasesCat,
                    R.drawable.ic_oui_download_circle_outline,
                    getString(R.string.ui_oneui_pro_github_releases),
                    "Installed: v" + h.installedVersionName() + " \u00b7 Browse all signed Full releases & changelogs",
                    "v" + h.installedVersionName(),
                    R.color.oneui_primary, R.color.oneui_surface_variant,
                    () -> h.openUrl(Config.URL_RELEASES));
            addActionPref(releasesCat,
                    getString(R.string.ui_latest_public_release),
                    getString(R.string.ui_jump_straight_to_the_newest_public_apk),
                    R.color.oneui_primary,
                    () -> h.openUrl(Config.URL_LATEST_RELEASE));
            addDownloadRow(releasesCat, h, getString(R.string.ui_galaxy_labs_by_eddie),
                    getString(R.string.ui_optional_companion_module_enable_one_module_per),
                    h.pkgVersion(BetaSupport.LABS), ContributorLinks.LABS_RELEASE);
            addNavigationPref(releasesCat, R.drawable.ic_oui_apps_outline,
                    getString(R.string.ui_companion_samsung_apk_matrix),
                    "Recommended Samsung APK versions for Android SDK " + (device != null ? device.sdkInt : Build.VERSION.SDK_INT),
                    null,
                    () -> h.navigateToSubPage(new CompanionMatrixFragment(),
                            "Companion APK Matrix", "Tailored to " + Build.MODEL));

            PreferenceCategory builtIn = addCategory(screen, "Built-in Zero-Reboot Modules");
            boolean xmlActive = device != null && device.floatingXmlMounted;
            addBadgeNavigationPref(builtIn,
                    R.drawable.ic_oui_labs_outline,
                    getString(R.string.ui_live_galaxy_ai_xml_patcher),
                    xmlActive
                            ? "Active \u00b7 Live bind-mounted (" + FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() + " safe tags)"
                            : getString(R.string.ui_zero_reboot_keeps_temporary_root_dirtyfrag_intact),
                    xmlActive ? getString(R.string.gemma_badge_installed) : getString(R.string.proactive_tile_off),
                    xmlActive ? R.color.oneui_success : R.color.oneui_primary,
                    xmlActive ? R.color.oneui_success_container : R.color.oneui_surface_variant,
                    () -> h.navigateToSubPage(new AiXmlPatchSubFragment(),
                            "Live AI XML Patcher", FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() + " safe tags \u00b7 zero reboot"));
            boolean torchActive = device != null && (device.torchBindMounted || device.torchFlagPresent);
            addBadgeNavigationPref(builtIn,
                    R.drawable.ic_oui_flashlight,
                    getString(R.string.ui_built_in_camera_assistant_torch_fix),
                    torchActive
                            ? getString(R.string.ui_active_on_this_phone)
                            : getString(R.string.ui_zero_reboot_keeps_temporary_root_dirtyfrag_intact),
                    torchActive ? getString(R.string.gemma_badge_installed) : getString(R.string.proactive_tile_off),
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
            h.showToast(getString(R.string.ui_open_the_manager_from_your_apps_screen));
        }

        private void addDownloadRow(PreferenceCategory cat, SettingsHost h,
                                    String title, String desc, String ver, String url) {
            boolean installed = ver != null && !ver.trim().isEmpty();
            String sum = installed ? ("Version " + ver + " \u00b7 " + desc) : (desc + " \u00b7 Official HTTPS link");
            addBadgeNavigationPref(cat,
                    R.drawable.ic_oui_download_circle_outline,
                    title,
                    sum,
                    installed ? getString(R.string.gemma_badge_installed) : getString(R.string.ui_missing),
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
                    hasPending ? getString(R.string.ui_apply_pending_restarts) : getString(R.string.ui_restart_managed_apps),
                    hasPending
                            ? HomeUiState.formatPendingCardSummary(plan.packagesToForceStop.size(), plan.needsSystemUiRestart)
                            : getString(R.string.ui_force_stop_active_target_apps_and_reload),
                    hasPending ? getString(R.string.ui_pending) : getString(R.string.ui_ready),
                    hasPending ? R.color.oneui_warning : R.color.oneui_success,
                    hasPending ? R.color.oneui_warning_container : R.color.oneui_success_container,
                    () -> {
                        if (hasPending) h.openPendingRestartSheet();
                        else h.promptRestartAllOrPending(true);
                    });

            PreferenceCategory verifyCat = addCategory(screen, "Verify & Troubleshoot");
            addNavigationPref(verifyCat,
                    R.drawable.ic_oui_security_outline,
                    getString(R.string.ui_verify_module_spoof_check),
                    getString(R.string.ui_check_live_one_ui_10_ai_20271),
                    R.color.oneui_success,
                    () -> startActivity(new Intent(ctx, SpoofTestActivity.class)));
            boolean hasGeminiKey = CollectionsKeyStore.hasApiKey(ctx, CollectionsKeyStore.PROVIDER_GEMINI);
            addNavigationPref(verifyCat,
                    R.drawable.ic_oui_star_outline,
                    getString(R.string.ui_gemini_setup_helper),
                    hasGeminiKey ? getString(R.string.ui_ask_gemini_for_tailored_setup_and_troubleshooting)
                            : getString(R.string.ui_add_a_gemini_key_for_tailored_help),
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
                    getString(R.string.ui_replay_6_step_installation_tour),
                    getString(R.string.ui_interactive_walkthrough_covering_root_vector_scope_safe),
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
                    getString(R.string.ui_check_bakasu_onesu_kernelsu_or_magisk_and),
                    getString(R.string.ui_open_download_modules_tools_for_official_https),
                    R.color.oneui_primary,
                    () -> h.navigateToSubPage(new SetupDownloadsFragment(),
                            "Download Modules & Tools", "Official HTTPS links only"));

            PreferenceCategory step2 = addCategory(screen, "Step 2 of 3 \u00b7 Enable & Tick Scope");
            addActionPref(step2,
                    getString(R.string.ui_auto_set_up_for_my_phone),
                    "Enables only compatible, safe switches for " + Build.MODEL,
                    R.color.oneui_primary,
                    h::runOneTapAutoSetup);
            addActionPref(step2,
                    getString(R.string.ui_open_managed_apps_scope_checklist),
                    getString(R.string.ui_tick_the_matching_installed_apps_inside_vector),
                    null,
                    () -> h.navigateToSubPage(new ScopeChecklistFragment(),
                            "Managed Apps", "Installed apps to tick"));

            PreferenceCategory step3 = addCategory(screen, "Step 3 of 3 \u00b7 Restart Apps & Verify");
            addActionPref(step3,
                    getString(R.string.ui_apply_restart_scoped_apps),
                    getString(R.string.ui_stop_apps_with_root_or_shizuku_reopen),
                    R.color.oneui_primary,
                    () -> h.promptRestartAllOrPending(false));
            addActionPref(step3,
                    getString(R.string.ui_open_built_in_spoof_check),
                    getString(R.string.ui_verify_one_ui_10_ai_20271_values),
                    R.color.oneui_success,
                    () -> startActivity(new Intent(requireContext(), SpoofTestActivity.class)));
        }
    }
}
