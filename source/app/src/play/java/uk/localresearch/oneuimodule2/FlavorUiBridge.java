package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Build;
import android.view.Menu;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.SeslLinearLayoutCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Dedicated non-root Google Play flavor UI coordinator.
 * Delivers a clean 3-tab experience:
 *   1. Home: read-only Galaxy AI & One UI Compatibility Checker + Companion APK Matrix
 *   2. Smart Replies: on-device Gemma 4 Proactive Smart Replies with prominent in-app
 *      NotificationListenerService disclosure before opening Notification Access settings
 *   3. Tools: Compatibility Guide, Diagnostics, Live App Logs (sandbox only), Privacy Policy,
 *      Opt-in Crash Reports, Backup/Restore, Edge Glow + Haptics, and About.
 * Contains ZERO root, ZERO system-modification hooks, and ZERO off-Play APK update links.
 */
final class FlavorUiBridge {

    private static final String TAG_HOME = "tab_home";
    private static final String TAG_REPLIES = "tab_smart_replies";
    private static final String TAG_TOOLS = "tab_tools";
    private static final Set<String> TOP_TAB_TAGS = new HashSet<>(
            Arrays.asList(TAG_HOME, TAG_REPLIES, TAG_TOOLS));

    private static final String[][] PLAY_COMPAT_ROWS = {
            {"Galaxy S26 series (One UI 9.5, Android 17)",
                    "Full Galaxy AI companion suite compatibility and smooth on-device Gemma 4 E2B Proactive Smart Replies."},
            {"Galaxy S25 / S24 / S23 / Z Fold & Flip (One UI 7.0 - 9.0, Android 15 - 16)",
                    "Compatible with core Samsung companion apps, Companion APK Matrix diagnostics, and local Gemma 4 / rules Smart Replies (8 GB+ RAM recommended for Gemma 4)."},
            {"Galaxy S23 / S22 / S21 / A-series (One UI 6.1, Android 14)",
                    "Read-only One UI & Galaxy AI companion diagnostics and local deterministic Proactive Smart Replies run cleanly without special permissions."},
            {"Galaxy S21 / S20 / Note 20 / A-series (One UI 3.1 - 5.1, Android 11 - 13)",
                    "Supported from Android 11 (SDK 30). Companion version inspection and lightweight rules-based Smart Replies run locally on-device."},
            {"Other Android 11+ devices",
                    "Local Proactive Smart Replies (deterministic rules + optional on-device Gemma 4 E2B) and read-only Android/SDK diagnostics work cleanly on any Android 11+ device."}
    };

    private FlavorUiBridge() {}

    static boolean isTopTabId(int id) {
        return id == R.id.nav_home || id == R.id.nav_smart_replies || id == R.id.nav_tools;
    }

    static String tagForTab(int navId) {
        if (navId == R.id.nav_smart_replies) return TAG_REPLIES;
        if (navId == R.id.nav_tools) return TAG_TOOLS;
        return TAG_HOME;
    }

    static Set<String> topTabTags() {
        return TOP_TAB_TAGS;
    }

    static Fragment createTabFragment(int navId) {
        if (navId == R.id.nav_smart_replies) return new PlaySmartRepliesTabFragment();
        if (navId == R.id.nav_tools) return new ToolsPrefsFragment();
        return new HomeFragment();
    }

    static boolean shouldShowMasterSwitchBar(int currentTabId, boolean inSubPage) {
        return !inSubPage && currentTabId == R.id.nav_smart_replies;
    }

    static boolean getMasterSwitchChecked(Context ctx, SharedPreferences spoofPrefs, int currentTabId) {
        return SuggestionsConfig.prefs(ctx).getBoolean(SuggestionsConfig.K_ENABLED, SuggestionsConfig.D_ENABLED);
    }

    static void onMasterSwitchChanged(SettingsActivity act, SharedPreferences spoofPrefs,
                                      int currentTabId, boolean checked) {
        SuggestionsConfig.prefs(act).edit().putBoolean(SuggestionsConfig.K_ENABLED, checked).commit();
        act.pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
        act.refreshHeaderAndChrome();
        act.refreshCurrentFragmentPublic();
        if (checked && !PlaySmartRepliesTabFragment.hasListenerAccess(act)) {
            act.showToast("Turned on. Tap Notification access below to review the privacy disclosure and grant access.");
        }
    }

    static String buildMainSubtitle(Context ctx, SharedPreferences prefs,
                                    CompatChecker.DeviceSnapshot device,
                                    boolean worldReadable, boolean moduleActive) {
        String oneUiPart = (device != null && device.realOneUiInt > 0)
                ? ("One UI " + Config.pretty(device.realOneUiInt))
                : ("Android " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")");
        boolean repliesOn = SuggestionsConfig.enabled(ctx);
        if (repliesOn && PlaySmartRepliesTabFragment.hasListenerAccess(ctx)) {
            return oneUiPart + " \u00b7 Smart Replies active";
        }
        return oneUiPart + " \u00b7 Compatibility & Smart Replies";
    }

    static void prepareToolbarMenu(SettingsActivity act, Menu menu) {
        // No dynamic restart badges in Play flavor
    }

    static boolean handleToolbarOptionsItem(SettingsActivity act, int itemId) {
        if (itemId == R.id.action_bug_report) {
            act.runBugReport();
            return true;
        }
        if (itemId == R.id.action_privacy_policy) {
            act.openUrl(Config.URL_PRIVACY_POLICY);
            return true;
        }
        return false;
    }

    static void openXposedManager(SettingsActivity act) {
        // Not used in non-root Play flavor
    }

    /**
     * Google Play prominent in-app NotificationListenerService disclosure shown BEFORE
     * opening Android Notification Access settings.
     */
    static void openNotificationAccessWithDisclosure(final Context ctx,
                                                     boolean alreadyGranted,
                                                     final Runnable openSystemSettings) {
        if (alreadyGranted || ctx == null) {
            if (openSystemSettings != null) openSystemSettings.run();
            return;
        }
        String disclosure = "Features Unlocker requests Notification Access strictly to power "
                + "on-device Proactive Smart Replies for messaging apps you explicitly allowlist.\n\n"
                + "What is accessed:\n"
                + "\u2022 Incoming notification sender names, message text, and direct-reply actions from your chosen apps.\n\n"
                + "How it is used:\n"
                + "\u2022 Suggests quick replies and helpful actions locally on your device using deterministic rules or an optional local Gemma 4 model.\n\n"
                + "Privacy guarantee:\n"
                + "\u2022 100% on-device processing. Notification content is NEVER uploaded, shared with third parties, or included in crash reports.\n"
                + "\u2022 You can turn off Smart Replies or revoke Notification Access at any time in Android Settings.";
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                .setTitle("Notification access disclosure")
                .setMessage(disclosure)
                .setPositiveButton("Continue to Settings", (d, w) -> {
                    if (openSystemSettings != null) openSystemSettings.run();
                })
                .setNegativeButton("Cancel", null));
    }

    static String[][] compatGuideRows() {
        return PLAY_COMPAT_ROWS;
    }

    static void refreshExtraFragment(@Nullable Fragment f) {
        // No extra Play-specific custom fragments beyond BaseSeslPrefsFragment & CompanionMatrixFragment
    }

    static void bindHomeFragment(final HomeFragment frag, final View rootView, final SettingsHost host) {
        final Context ctx = frag.requireContext();
        final CompatChecker.DeviceSnapshot device = host.getDeviceSnapshot();
        final List<CompatChecker.CompanionRequirement> reqs = CompatChecker.companionRequirements(device);

        int compatCount = 0;
        int installedCount = 0;
        for (CompatChecker.CompanionRequirement r : reqs) {
            if (r.compatibleWithDevice) compatCount++;
            if (r.installed) installedCount++;
        }

        TextView devTitle = rootView.findViewById(R.id.home_device_title);
        TextView devSub = rootView.findViewById(R.id.home_device_sub);
        TextView badge = rootView.findViewById(R.id.home_status_badge);
        TextView headline = rootView.findViewById(R.id.home_summary_headline);
        TextView detail = rootView.findViewById(R.id.home_summary_detail);
        AppCompatButton btnPrimary = rootView.findViewById(R.id.btn_auto_setup);
        AppCompatButton btnSecondary = rootView.findViewById(R.id.btn_apply_restart);

        String oneUiPretty = (device != null && device.realOneUiInt > 0)
                ? (" \u00b7 One UI " + Config.pretty(device.realOneUiInt))
                : "";
        devTitle.setText(Build.MODEL);
        devSub.setText("Android " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")" + oneUiPretty);

        boolean repliesReady = SuggestionsConfig.enabled(ctx)
                && PlaySmartRepliesTabFragment.hasListenerAccess(ctx);
        badge.setText(repliesReady ? "Ready" : "Companion");
        badge.setTextColor(ContextCompat.getColor(ctx,
                repliesReady ? R.color.oneui_success : R.color.oneui_primary));
        badge.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx,
                repliesReady ? R.color.oneui_success_container : R.color.oneui_surface_variant)));

        String aiVerLabel = (device != null && device.realAiInt > 0)
                ? ("Galaxy AI " + device.realAiInt)
                : "On-device AI companion";
        headline.setText(aiVerLabel + " \u00b7 " + installedCount + " of " + reqs.size() + " Samsung companions detected");
        headline.setTextColor(SeslDesignHelper.accentColor(ctx));
        detail.setText(compatCount + " of " + reqs.size()
                + " Samsung Galaxy AI companion packages match Android SDK " + Build.VERSION.SDK_INT
                + ". Explore read-only compatibility details or enable 100% local Gemma 4 Proactive Smart Replies.");

        btnPrimary.setText("Open Smart Replies");
        SeslDesignHelper.applyPrimaryPill(btnPrimary);
        btnPrimary.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            host.selectTab(R.id.nav_smart_replies);
        });

        btnSecondary.setText("Companion APK Matrix");
        SeslDesignHelper.applySecondaryPill(btnSecondary);
        btnSecondary.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            host.navigateToSubPage(new CompanionMatrixFragment(),
                    "Companion APK Matrix", "Tailored to " + Build.MODEL);
        });

        // Hide root/module warning cards completely in Play flavor
        View incFsCard = rootView.findViewById(R.id.home_incfs_card);
        View inactiveCard = rootView.findViewById(R.id.home_inactive_card);
        LinearLayout tipsContainer = rootView.findViewById(R.id.home_tips_container);
        incFsCard.setVisibility(View.GONE);
        inactiveCard.setVisibility(View.GONE);
        tipsContainer.removeAllViews();
        tipsContainer.setVisibility(View.GONE);

        SeslLinearLayoutCompat quickCard = rootView.findViewById(R.id.home_quick_card);
        quickCard.removeAllViews();

        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_apps_outline,
                "Companion APK Matrix",
                installedCount + " installed \u00b7 Recommended versions for Android SDK " + Build.VERSION.SDK_INT,
                "SDK " + Build.VERSION.SDK_INT,
                R.color.oneui_primary, R.color.oneui_surface_variant,
                () -> host.navigateToSubPage(new CompanionMatrixFragment(),
                        "Companion APK Matrix", "Tailored to " + Build.MODEL),
                true);

        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_message_bot,
                "Proactive Smart Replies",
                repliesReady
                        ? "Active \u00b7 Running 100% locally on this device"
                        : "Configure local Gemma 4 & rules quick replies",
                repliesReady ? "On" : "Local AI",
                repliesReady ? R.color.oneui_success : R.color.oneui_primary,
                repliesReady ? R.color.oneui_success_container : R.color.oneui_surface_variant,
                () -> frag.startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)),
                true);

        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_device_outline,
                "Device Compatibility Guide",
                "Galaxy S, Z, and A-series support from One UI 3.1 to 9.5",
                null, 0, 0,
                () -> host.navigateToSubPage(new ToolsSubFragments.CompatGuideFragment(),
                        "Compatibility Guide", "One UI 3.1 to 9.5 matrix"),
                true);

        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_security_outline,
                "Privacy Policy",
                "Zero ads, zero tracking, 100% on-device notification processing",
                null, 0, 0,
                () -> host.openUrl(Config.URL_PRIVACY_POLICY),
                false);
    }

    static void buildToolsPreferences(@NonNull final ToolsPrefsFragment frag,
                                      @NonNull PreferenceScreen screen,
                                      @NonNull final SettingsHost h) {
        final SharedPreferences prefs = h.getSpoofPrefs();
        final CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
        final String ver = h.installedVersionName();

        // Category 1: Compatibility & Diagnostics
        PreferenceCategory compatCat = frag.addCategory(screen, "Compatibility & Diagnostics");
        int sdk = device != null ? device.sdkInt : Build.VERSION.SDK_INT;
        frag.addActionPref(compatCat,
                R.drawable.ic_oui_apps_outline,
                "Companion APK Matrix",
                "Read-only Samsung companion version check for Android SDK " + sdk,
                R.color.oneui_primary,
                () -> h.navigateToSubPage(new CompanionMatrixFragment(),
                        "Companion APK Matrix", "Tailored to " + Build.MODEL));

        frag.addActionPref(compatCat,
                R.drawable.ic_oui_device_outline,
                "Device Compatibility Guide",
                "Galaxy S, Z, and A-series One UI 3.1 to 9.5 compatibility overview",
                null,
                () -> h.navigateToSubPage(new ToolsSubFragments.CompatGuideFragment(),
                        "Compatibility Guide", "One UI 3.1 to 9.5 matrix"));

        frag.addActionPref(compatCat,
                R.drawable.ic_oui_report,
                "Device Diagnostics Report",
                "Privacy-sanitized read-only device & companion report (Copy / Share)",
                null,
                h::runBugReport);

        frag.addActionPref(compatCat,
                R.drawable.ic_oui_document_outline,
                "Live App Logs",
                "Searchable local app-sandbox logs (redacted)",
                null,
                () -> h.navigateToSubPage(new LiveLogsFragment(),
                        "Live App Logs", "Sanitized app logs"));

        // Category 2: Opt-in Crash Reports & Privacy
        frag.addCrashReportSection(screen, prefs, h);

        // Category 3: Settings Backup & Restore
        frag.addBackupSection(screen, h);

        // Category 4: Appearance & Haptics
        PreferenceCategory feelCat = frag.addCategory(screen, "Appearance & Haptics");
        frag.addSwitchPref(feelCat,
                R.drawable.ic_oui_edge_light,
                "Screen-Edge Aurora Glow",
                "Subtle screen-edge pulse when opening or saving preferences",
                prefs.getBoolean(Config.K_EDGE_GLOW, Config.D_EDGE_GLOW),
                true,
                checked -> {
                    prefs.edit().putBoolean(Config.K_EDGE_GLOW, checked).commit();
                    h.pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                });
        frag.addActionPref(feelCat,
                R.drawable.ic_oui_star,
                "Preview Edge Glow",
                "Play the bezel-hugging aurora edge glow once",
                R.color.oneui_primary,
                h::previewEdgeGlow);
        frag.addHapticsPreferencesInto(feelCat, prefs);

        // Category 5: About & Privacy Policy
        PreferenceCategory aboutCat = frag.addCategory(screen, "About");
        frag.addActionPref(aboutCat,
                R.drawable.ic_oui_security_outline,
                "Privacy Policy",
                "Read how Features Unlocker keeps notifications and diagnostics private",
                R.color.oneui_primary,
                () -> h.openUrl(Config.URL_PRIVACY_POLICY));
        frag.addActionPref(aboutCat,
                R.drawable.ic_oui_info_outline,
                "About Features Unlocker v" + ver,
                "Device firmware status, SESL9 & Gemma 4 open-source credits",
                null,
                () -> h.navigateToSubPage(new ToolsSubFragments.AboutFragment(),
                        "About", "Features Unlocker v" + ver));
    }

    static void buildAboutPreferences(@NonNull final ToolsSubFragments.AboutFragment frag,
                                      @NonNull PreferenceScreen screen,
                                      @NonNull final SettingsHost h) {
        CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
        String ver = h.installedVersionName();

        PreferenceCategory verCat = frag.addCategory(screen, "Features Unlocker");
        frag.addActionPref(verCat,
                "Features Unlocker v" + ver + " (Google Play Edition)",
                "Non-root Samsung One UI & Galaxy AI compatibility companion and on-device Gemma 4 Proactive Smart Replies.",
                R.color.oneui_primary,
                null);

        PreferenceCategory statCat = frag.addCategory(screen, "Device Status");
        frag.addActionPref(statCat,
                "Firmware & Android",
                Build.MODEL + " \u00b7 One UI " + (device != null ? Config.pretty(device.realOneUiInt) : "?")
                        + " (Android " + Build.VERSION.RELEASE + ", SDK " + Build.VERSION.SDK_INT + ") \u00b7 AI "
                        + (device != null && device.realAiInt > 0 ? device.realAiInt : "n/a"),
                R.color.oneui_primary,
                null);

        PreferenceCategory creditsCat = frag.addCategory(screen, "Open-Source Credits");
        frag.addActionPref(creditsCat,
                "Samsung One UI 9 UI (SESL9)",
                "Built with tribalfs/sesl-androidx and tribalfs/sesl-material-components-android.",
                null,
                () -> h.openUrl("https://github.com/tribalfs/sesl-androidx"));
        frag.addActionPref(creditsCat,
                "On-Device AI (LiteRT-LM & Gemma 4)",
                "Optional local Proactive Smart Replies powered by Google AI Edge LiteRT-LM & Gemma 4 E2B (Apache 2.0).",
                null,
                () -> h.openUrl(Config.URL_GEMMA_MODEL));

        PreferenceCategory linksCat = frag.addCategory(screen, "Privacy & Community");
        frag.addActionPref(linksCat,
                "Privacy Policy",
                Config.URL_PRIVACY_POLICY,
                R.color.oneui_primary,
                () -> h.openUrl(Config.URL_PRIVACY_POLICY));
        frag.addActionPref(linksCat,
                "Follow @frankonedigital on X",
                "Release news, One UI guides, and updates",
                null,
                () -> h.openUrl(Config.URL_X_PROFILE));
        frag.addActionPref(linksCat,
                "FrankOneDigital.com",
                "Guides and projects",
                null,
                () -> h.openUrl(Config.URL_WEBSITE));
    }

    static void openSetupDownloads(@NonNull SettingsHost host) {}
    static void startSpoofCheck(@NonNull Context ctx) {}
    static void openAiXmlPatcher(@NonNull SettingsHost host) {}
    static void openTorchFix(@NonNull SettingsHost host) {}
}
