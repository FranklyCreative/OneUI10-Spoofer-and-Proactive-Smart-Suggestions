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
 * Delivers a clean 3-tab experience: Home, Smart Replies, and Tools.
 * Contains ZERO root, ZERO system-modification hooks, and ZERO off-Play APK update links.
 */
final class FlavorUiBridge {
    static void installUpdate(SettingsActivity activity, UpdateChecker.ReleaseInfo info) {
        // Updates for this edition are managed by the store.
    }

    static void resumeAlerts(SettingsActivity activity) {}
    static void alertPermissionResult(SettingsActivity activity,int code,int[] results) {}

    private static final String TAG_HOME = "tab_home";
    private static final String TAG_REPLIES = "tab_smart_replies";
    private static final String TAG_TOOLS = "tab_tools";
    private static final Set<String> TOP_TAB_TAGS = new HashSet<>(
            Arrays.asList(TAG_HOME, TAG_REPLIES, TAG_TOOLS));

    private static final String[][] PLAY_COMPAT_ROWS = {
            {"Galaxy S26 series (One UI 9.5, Android 17)",
                    "Full Galaxy AI companion compatibility and smooth on-device Gemma 4 E2B Smart Replies."},
            {"Galaxy S25 / S24 / S23 / Z Fold & Flip (One UI 7.0 - 9.0, Android 15 - 16)",
                    "Compatible with core Samsung companion diagnostics and local Gemma 4 or rules Smart Replies (8 GB+ RAM recommended for Gemma 4)."},
            {"Galaxy S23 / S22 / S21 / A-series (One UI 6.1, Android 14)",
                    "Read-only One UI and Galaxy AI companion diagnostics and local deterministic Smart Replies run cleanly."},
            {"Galaxy S21 / S20 / Note 20 / A-series (One UI 3.1 - 5.1, Android 11 - 13)",
                    "Supported from Android 11 (SDK 30). Companion inspection and lightweight rules-based Smart Replies run locally on-device."},
            {"Other Android 11+ devices",
                    "Local Smart Replies (deterministic rules plus optional on-device Gemma 4 E2B) and read-only Android diagnostics work cleanly."}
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

    static int getMasterSwitchOnTextRes(int currentTabId) {
        return R.string.switchbar_smart_replies_on;
    }

    static int getMasterSwitchOffTextRes(int currentTabId) {
        return R.string.switchbar_smart_replies_off;
    }

    static boolean getMasterSwitchChecked(Context ctx, SharedPreferences spoofPrefs, int currentTabId) {
        return SuggestionsConfig.prefs(ctx).getBoolean(SuggestionsConfig.K_ENABLED, SuggestionsConfig.D_ENABLED);
    }

    static void onMasterSwitchChanged(SettingsActivity act, SharedPreferences spoofPrefs,
                                      int currentTabId, boolean checked) {
        SuggestionsConfig.prefs(act).edit().putBoolean(SuggestionsConfig.K_ENABLED, checked).commit();
        act.refreshHeaderAndChrome();
        act.refreshCurrentFragmentPublic();
        if (checked && !PlaySmartRepliesTabFragment.hasListenerAccess(act)) {
            act.showToast("Turned on. Tap Notification access below to review the privacy disclosure and grant access.");
        }
    }

    static String buildTabTitle(Context ctx, int navId) {
        if (navId == R.id.nav_smart_replies) return ctx.getString(R.string.dest_smart_replies);
        if (navId == R.id.nav_tools) return ctx.getString(R.string.dest_tools);
        return ctx.getString(R.string.dest_home);
    }

    static String buildTabSubtitle(Context ctx, int navId, SharedPreferences prefs,
                                   CompatChecker.DeviceSnapshot device,
                                   boolean worldReadable, boolean moduleActive) {
        if (navId == R.id.nav_smart_replies) {
            boolean on = SuggestionsConfig.enabled(ctx);
            if (!on) return ctx.getString(R.string.sub_smart_replies_short);
            if (!PlaySmartRepliesTabFragment.hasListenerAccess(ctx)) return "Notification access needed";
            return GemmaRuntime.usable(ctx) ? "Active \u00b7 Gemma 4 on-device" : "Active \u00b7 On-device rules";
        }
        if (navId == R.id.nav_tools) {
            return ctx.getString(R.string.sub_tools);
        }
        String osPart = (device != null && device.realOneUiInt > 0)
                ? ("One UI " + Config.pretty(device.realOneUiInt))
                : ("Android " + Build.VERSION.RELEASE);
        boolean repliesOn = SuggestionsConfig.enabled(ctx) && PlaySmartRepliesTabFragment.hasListenerAccess(ctx);
        return repliesOn ? ("Ready \u00b7 " + osPart) : osPart;
    }

    static void prepareToolbarMenu(SettingsActivity act, Menu menu) {
        // Standard Play overflow menu only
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

    static void openXposedManager(SettingsActivity act) {}

    static void openNotificationAccessWithDisclosure(final Context ctx,
                                                     boolean alreadyGranted,
                                                     final Runnable openSystemSettings) {
        if (alreadyGranted || ctx == null) {
            if (openSystemSettings != null) openSystemSettings.run();
            return;
        }
        String disclosure = "OneUi Pro requests Notification Access strictly to power "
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

    static void refreshExtraFragment(@Nullable Fragment f) {}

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

        // Hide Full-only cards completely
        View blockerCard = rootView.findViewById(R.id.home_blocker_card);
        View pendingCard = rootView.findViewById(R.id.home_pending_card);
        View setupCard = rootView.findViewById(R.id.home_setup_card);
        LinearLayout tipsContainer = rootView.findViewById(R.id.home_tips_container);
        if (blockerCard != null) blockerCard.setVisibility(View.GONE);
        if (pendingCard != null) pendingCard.setVisibility(View.GONE);
        if (setupCard != null) setupCard.setVisibility(View.GONE);
        if (tipsContainer != null) {
            tipsContainer.removeAllViews();
            tipsContainer.setVisibility(View.GONE);
        }

        TextView devTitle = rootView.findViewById(R.id.home_device_title);
        TextView devSub = rootView.findViewById(R.id.home_device_sub);
        TextView badge = rootView.findViewById(R.id.home_status_badge);
        TextView headline = rootView.findViewById(R.id.home_summary_headline);
        TextView detail = rootView.findViewById(R.id.home_summary_detail);
        View heroActions = rootView.findViewById(R.id.home_hero_actions);
        AppCompatButton btnPrimary = rootView.findViewById(R.id.btn_auto_setup);
        AppCompatButton btnSecondary = rootView.findViewById(R.id.btn_apply_restart);
        View compatDivider = rootView.findViewById(R.id.home_compat_divider);
        View compatRow = rootView.findViewById(R.id.home_compat_row);
        TextView scopeCountView = rootView.findViewById(R.id.home_scope_count);

        devTitle.setText(SeslDesignHelper.friendlyCurrentDeviceName());
        String osText = (device != null && device.realOneUiInt > 0)
                ? ("One UI " + Config.pretty(device.realOneUiInt) + " \u00b7 Android " + Build.VERSION.RELEASE)
                : ("Android " + Build.VERSION.RELEASE + " \u00b7 SDK " + Build.VERSION.SDK_INT);
        devSub.setText(osText);

        boolean repliesReady = SuggestionsConfig.enabled(ctx)
                && PlaySmartRepliesTabFragment.hasListenerAccess(ctx);
        badge.setText(repliesReady ? "Ready" : "Companion");
        int bg = ContextCompat.getColor(ctx,
                repliesReady ? R.color.oneui_success_container : R.color.oneui_surface_variant);
        int fg = repliesReady
                ? ContextCompat.getColor(ctx, R.color.oneui_success)
                : ContextCompat.getColor(ctx, R.color.oneui_text_secondary);
        badge.setTextColor(fg);
        badge.setBackgroundTintList(ColorStateList.valueOf(bg));

        headline.setText(installedCount + " of " + reqs.size() + " Samsung companions detected");
        detail.setText(compatCount + " companion packages match Android " + Build.VERSION.RELEASE
                + ". Smart Replies and optional Gemma 4 run locally on your phone.");

        if (!repliesReady) {
            heroActions.setVisibility(View.VISIBLE);
            btnPrimary.setVisibility(View.VISIBLE);
            btnPrimary.setText("Set up Smart Replies");
            SeslDesignHelper.applyPrimaryPill(btnPrimary);
            btnPrimary.setOnClickListener(v -> {
                OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                host.selectTab(R.id.nav_smart_replies);
            });
            btnSecondary.setVisibility(View.GONE);
            compatDivider.setVisibility(View.VISIBLE);
            compatRow.setVisibility(View.VISIBLE);
        } else {
            heroActions.setVisibility(View.GONE);
            compatDivider.setVisibility(View.VISIBLE);
            compatRow.setVisibility(View.VISIBLE);
        }

        if (scopeCountView != null) {
            scopeCountView.setText(compatCount + " compatible");
        }
        compatRow.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            host.navigateToSubPage(new CompanionMatrixFragment(),
                    "Companion apps", SeslDesignHelper.friendlyCurrentDeviceName());
        });

        SeslLinearLayoutCompat quickCard = rootView.findViewById(R.id.home_quick_card);
        quickCard.removeAllViews();

        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_apps_outline,
                "Companion apps",
                installedCount + " installed \u00b7 Recommended versions for Android " + Build.VERSION.RELEASE,
                null, 0, 0,
                () -> host.navigateToSubPage(new CompanionMatrixFragment(),
                        "Companion apps", SeslDesignHelper.friendlyCurrentDeviceName()),
                true);

        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_message_bot,
                "Smart Replies",
                repliesReady
                        ? "Running locally on this device"
                        : "Private suggestions generated on your phone",
                null, 0, 0,
                () -> frag.startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)),
                true);

        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_device_outline,
                "Device compatibility",
                "Galaxy S, Z, and A-series support from One UI 3.1 to 9.5",
                null, 0, 0,
                () -> host.navigateToSubPage(new ToolsSubFragments.CompatGuideFragment(),
                        "Device compatibility", "One UI 3.1 to 9.5 matrix"),
                true);

        frag.addQuickRow(quickCard,
                R.drawable.ic_oui_security_outline,
                "Privacy Policy",
                "Zero ads, zero tracking, on-device notification processing",
                null, 0, 0,
                () -> host.openUrl(Config.URL_PRIVACY_POLICY),
                false);
    }

    static void addReviewLinks(ToolsPrefsFragment frag, PreferenceCategory links, SettingsHost host) {
        // The local module workspace and GitHub installer tour are specific to Full.
    }

    static void buildToolsPreferences(@NonNull final ToolsPrefsFragment frag,
                                      @NonNull PreferenceScreen screen,
                                      @NonNull final SettingsHost h) {
        final SharedPreferences prefs = h.getSpoofPrefs();
        final String ver = h.installedVersionName();

        PreferenceCategory compatCat = frag.addCategory(screen, "Compatibility & diagnostics");
        frag.addNavigationPref(compatCat,
                R.drawable.ic_oui_apps_outline,
                "Companion apps",
                "Read-only Samsung companion version check for Android " + Build.VERSION.RELEASE,
                null,
                () -> h.navigateToSubPage(new CompanionMatrixFragment(),
                        "Companion apps", SeslDesignHelper.friendlyCurrentDeviceName()));

        frag.addNavigationPref(compatCat,
                R.drawable.ic_oui_device_outline,
                "Device compatibility",
                "Galaxy S, Z, and A-series One UI 3.1 to 9.5 overview",
                null,
                () -> h.navigateToSubPage(new ToolsSubFragments.CompatGuideFragment(),
                        "Device compatibility", "One UI 3.1 to 9.5 matrix"));

        frag.addNavigationPref(compatCat,
                R.drawable.ic_oui_report,
                "Device diagnostics report",
                "Privacy-sanitised read-only device and companion report",
                null,
                h::runBugReport);

        frag.addNavigationPref(compatCat,
                R.drawable.ic_oui_document_outline,
                "App logs",
                "Structured local app-sandbox logs (sanitised)",
                null,
                () -> h.navigateToSubPage(new LiveLogsFragment(),
                        "App logs", "Sanitised app logs"));

        frag.addCrashReportSection(screen, prefs, h);
        frag.addBackupSection(screen, h);

        PreferenceCategory feelCat = frag.addCategory(screen, "Appearance & haptics");
        frag.addSwitchPref(feelCat,
                R.drawable.ic_oui_edge_light,
                "Screen-edge aurora glow",
                "Subtle bezel pulse on launch and major actions",
                prefs.getBoolean(Config.K_EDGE_GLOW, Config.D_EDGE_GLOW),
                true,
                checked -> prefs.edit().putBoolean(Config.K_EDGE_GLOW, checked).commit());
        frag.addActionPref(feelCat,
                R.drawable.ic_oui_star,
                "Preview edge glow",
                "Play the screen-edge aurora animation once",
                null,
                h::previewEdgeGlow);
        frag.addHapticsPreferencesInto(feelCat, prefs);

        PreferenceCategory aboutCat = frag.addCategory(screen, "About");
        frag.addNavigationPref(aboutCat,
                R.drawable.ic_oui_security_outline,
                "Privacy Policy",
                "How OneUi Pro keeps notifications and diagnostics private",
                null,
                () -> h.openUrl(Config.URL_PRIVACY_POLICY));
        frag.addNavigationPref(aboutCat,
                R.drawable.ic_oui_info_outline,
                "About OneUi Pro",
                "Version " + ver + " \u00b7 Firmware details and open-source credits",
                null,
                () -> h.navigateToSubPage(new ToolsSubFragments.AboutFragment(),
                        "About", "Version " + ver));
    }

    static void buildAboutPreferences(@NonNull final ToolsSubFragments.AboutFragment frag,
                                      @NonNull PreferenceScreen screen,
                                      @NonNull final SettingsHost h) {
        CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
        String ver = h.installedVersionName();

        PreferenceCategory verCat = frag.addCategory(screen, "OneUi Pro");
        frag.addValuePref(verCat, 0, "Version", "Google Play edition", "v" + ver, null);
        frag.addValuePref(verCat, 0, "Developer", null, "FrankOneDigital", null);

        PreferenceCategory statCat = frag.addCategory(screen, "Device status");
        frag.addValuePref(statCat, 0, "Device", Build.MODEL, SeslDesignHelper.friendlyCurrentDeviceName(), null);
        String osText = (device != null && device.realOneUiInt > 0)
                ? ("One UI " + Config.pretty(device.realOneUiInt) + " \u00b7 Android " + Build.VERSION.RELEASE)
                : ("Android " + Build.VERSION.RELEASE + " \u00b7 SDK " + Build.VERSION.SDK_INT);
        frag.addValuePref(statCat, 0, "Device software", "SDK " + Build.VERSION.SDK_INT, osText, null);

        ContributorLinks.addTo(frag, screen, h);

        PreferenceCategory creditsCat = frag.addCategory(screen, "Open-source credits");
        frag.addNavigationPref(creditsCat, 0,
                "Samsung One UI 9 UI (SESL9)",
                "tribalfs/sesl-androidx and sesl-material-components-android",
                null,
                () -> h.openUrl("https://github.com/tribalfs/sesl-androidx"));
        frag.addNavigationPref(creditsCat, 0,
                "On-device AI (LiteRT-LM & Gemma 4)",
                "Google AI Edge LiteRT-LM and Gemma 4 E2B (Apache 2.0)",
                null,
                () -> h.openUrl(Config.URL_GEMMA_MODEL));

        PreferenceCategory linksCat = frag.addCategory(screen, "Privacy & community");
        frag.addNavigationPref(linksCat, 0,
                "Privacy Policy",
                Config.URL_PRIVACY_POLICY,
                null,
                () -> h.openUrl(Config.URL_PRIVACY_POLICY));
        frag.addNavigationPref(linksCat, 0,
                "Follow @frankonedigital on X",
                "Release news and One UI guides",
                null,
                () -> h.openUrl(Config.URL_X_PROFILE));
        frag.addNavigationPref(linksCat, 0,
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
