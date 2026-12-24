package uk.localresearch.oneuimodule2;

import android.content.ComponentName;
import android.content.SharedPreferences;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.util.Collections;

/**
 * Dedicated SESL9 sub-page for Samsung Headline System UI Pill with One UI 9.5 guard
 * and SysUiCrashGuard circuit-breaker status & recovery.
 */
public final class HeadlineSubFragment extends BaseSeslPrefsFragment {
    static final String GOOGLE = "com.google.android.googlequicksearchbox";
    static final String GEMINI = "com.google.android.apps.bard";
    private static final String[] LIGHTING_KEYS = {"off", "nudge", "nowbar", "google_headline"};
    private static final String[] LIGHTING_LABELS = {
            "Off", "Now Nudge", "Now Bar", "Google Headline (approx.)"
    };
    private Boolean saved;
    private boolean checking;
    private Boolean liveNotificationPresent;
    private Boolean mobileControlPresent;
    private boolean listenerGranted;

    @Override public void onResume() {
        super.onResume();
        SettingsHost h = host();
        if (h == null || checking) return;
        checking = true;
        android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
        h.runBackground(() -> {
            boolean enabled = PermanentSettings.headlineSaved();
            boolean granted = false;
            Boolean livePresent = null;
            Boolean mobilePresent = null;
            try {
                granted = requireContext().getSystemService(android.app.NotificationManager.class)
                        .isNotificationListenerAccessGranted(
                                new ComponentName(requireContext(), SuggestionsListenerService.class));
                if (granted) {
                    livePresent = SuggestionsListenerService.geminiLiveHeadlineNotificationPresent();
                    mobilePresent = SuggestionsListenerService.geminiMobileControlNotificationPresent();
                }
            } catch (Throwable ignored) {
                granted = false;
                livePresent = null;
                mobilePresent = null;
            }
            final boolean finalGranted = granted;
            final Boolean finalLive = livePresent;
            final Boolean finalMobile = mobilePresent;
            ui.post(() -> {
                checking = false;
                saved = enabled;
                listenerGranted = finalGranted;
                liveNotificationPresent = finalLive;
                mobileControlPresent = finalMobile;
                if (isAdded() && getView() != null) reloadScreen();
            });
        });
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
            if (host() != null) host().showToast("This shortcut is unavailable on your phone.");
        }
    }

    private void promptLightingPreset(SharedPreferences prefs, SettingsHost h) {
        String current = Config.normalizeHeadlineLightingPreset(
                prefs.getString(Config.K_HEADLINE_LIGHTING_PRESET, Config.D_HEADLINE_LIGHTING_PRESET));
        int idx = 0;
        for (int i = 0; i < LIGHTING_KEYS.length; i++) {
            if (LIGHTING_KEYS[i].equals(current)) { idx = i; break; }
        }
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle("Headline lighting")
                .setSingleChoiceItems(LIGHTING_LABELS, idx, (dialog, which) -> {
                    prefs.edit().putString(Config.K_HEADLINE_LIGHTING_PRESET, LIGHTING_KEYS[which]).commit();
                    if (getListView() != null) OneUiHaptics.play(getListView(), OneUiHaptics.Effect.CONFIRM);
                    dialog.dismiss();
                    h.onPrefChanged();
                    reloadScreen();
                })
                .setNegativeButton("Cancel", null));
    }

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        final SettingsHost h = host();
        if (h == null) return;
        final SharedPreferences prefs = h.getSpoofPrefs();
        final boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_HEADLINE);

        if (SysUiCrashGuard.isPaused(requireContext())) {
            PreferenceCategory guardCat = addCategory(screen, "Crash-Loop Protection");
            addActionPref(guardCat,
                    "Headline automatically paused",
                    "System UI restarted 3+ times within 30 seconds, so Headline entered safe-mode bypass to keep your phone safe.",
                    R.color.oneui_error,
                    null);
            addActionPref(guardCat,
                    "Clear crash-loop pause & retry",
                    "Removes the safe-mode lock file so Headline can activate on next System UI restart",
                    R.color.oneui_primary,
                    () -> {
                        if (!h.runExclusiveAsync(() -> {
                            SysUiCrashGuard.clearPause(requireContext().getApplicationContext());
                            if (getActivity() != null) {
                                getActivity().runOnUiThread(() -> {
                                    if (!isAdded()) return;
                                    if (getListView() != null) OneUiHaptics.play(getListView(), OneUiHaptics.Effect.CONFIRM);
                                    h.showToast("Safe-mode pause cleared. Restart System UI when ready.");
                                    reloadScreen();
                                });
                            }
                        })) return;
                        h.showToast("Clearing safe-mode pause...");
                    });
        }

        boolean google = h.pkgVersion(GOOGLE) != null && !CompatChecker.isPackageDisabled(requireContext(), GOOGLE);
        boolean selected = prefs.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE);
        boolean geminiLiveOn = prefs.getBoolean(Config.K_HEADLINE_GEMINI_LIVE, Config.D_HEADLINE_GEMINI_LIVE);
        String lightingKey = Config.normalizeHeadlineLightingPreset(
                prefs.getString(Config.K_HEADLINE_LIGHTING_PRESET, Config.D_HEADLINE_LIGHTING_PRESET));
        AiPresenceEffectView.Preset lightingPreset = AiPresenceEffectView.parsePreset(lightingKey);

        PreferenceCategory live = addCategory(screen, "Gemini Live");
        String state = saved == null ? "Checking Headline…" : AppReadiness.headline(
                h.isCategoryAvailable(CompatChecker.CAT_HEADLINE), google, saved, selected);
        Intent launch = h.safeLaunchIntent(GEMINI);
        addActionPref(live, state,
                "Start Live in Gemini, then switch apps. Samsung needs an ongoing Live notification to show a pill. "
                        + "The small assistant panel alone does not confirm a Live session.",
                null, launch == null ? null : () -> open(launch));
        if (lightingPreset != AiPresenceEffectView.Preset.OFF) {
            live.addPreference(new HeadlineLightingPreviewPreference(requireContext(), lightingPreset, true));
        }
        addSwitchPref(live,
                "Gemini Live in Headline",
                "Off by default. When this and the Headline hook are both on, System UI is asked for SEC_FLOATING_FEATURE_COMMON_SUPPORT_AI_AGENT, NotiRune Gemini demo flags, and the Google Live ongoing-activity match. Restart System UI after changing it. This does not draw a custom pill.",
                geminiLiveOn,
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_HEADLINE_GEMINI_LIVE, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        addActionPref(live,
                "Gemini Live in Headline readiness",
                Config.describeGeminiLiveHeadlineReadiness(selected, geminiLiveOn, listenerGranted, liveNotificationPresent),
                null,
                null);
        addActionPref(live,
                "Google mobile control channel",
                Config.describeGeminiMobileControlDiagnostic(listenerGranted, mobileControlPresent),
                null,
                null);
        if (!listenerGranted) {
            addNavigationPref(live, R.drawable.ic_oui_notification_outline,
                    "Notification access",
                    "Grant access so OneUi Pro can check the Google Live notification",
                    null, () -> open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        }
        if (google) {
            boolean allowed = android.os.Build.VERSION.SDK_INT < 33 ||
                    requireContext().getPackageManager().checkPermission(
                            "android.permission.POST_NOTIFICATIONS", GOOGLE) == PackageManager.PERMISSION_GRANTED;
            addNavigationPref(live, R.drawable.ic_oui_notification_outline,
                    "Google notifications", allowed ? "Check Live and ongoing updates" : "Notifications are blocked",
                    null, () -> open(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, GOOGLE)));
        }
        addNavigationPref(live, R.drawable.ic_oui_settings_outline,
                "Saved Headline setting", Boolean.TRUE.equals(saved)
                        ? "On · No extra hook needed" : "Review the phone setting",
                null, () -> h.navigateToSubPage(new PermanentUnlocksFragment(), "Permanent unlocks", "Samsung Headline"));

        PreferenceCategory lighting = addCategory(screen, "Headline lighting preview");
        lighting.addPreference(new HeadlineLightingPreviewPreference(requireContext(), lightingPreset, false));
        addActionPref(lighting,
                "Lighting preset",
                AiPresenceEffectView.labelOf(lightingPreset)
                        + ". Default is Off. This preview stays inside OneUi Pro.",
                null,
                () -> promptLightingPreset(prefs, h));
        addActionPref(lighting,
                "About this preview",
                "Now Nudge uses travelling colour blobs. Now Bar uses a sweeping border trail. Google Headline (approx.) is an approximation of the Gemini Live pill glow. System UI Headline pills are Compose-hosted, and Samsung already draws its own effect when AI version is 20271 or later.",
                null,
                null);

        CompatChecker.DeviceSnapshot snap = h.getDeviceSnapshot();
        PreferenceCategory understander = addCategory(screen, "Gemini Understander");
        addActionPref(understander,
                snap != null && snap.agentUnderstanderStub ? "Stub-only install"
                        : (snap != null && snap.agentUnderstanderVer != null ? "Installed package" : "Readiness check"),
                CompatChecker.describeAgentUnderstander(snap),
                null,
                null);
        addSwitchPref(understander,
                "Google app model spoof",
                "Off by default. When on, the Google app can receive the SM-S958B model spoof if identity spoof is also on. One UI 10 and SEP version spoofing stay skipped. This does not make a stub Understander run Gemini.",
                h.isPresetOn(Config.PRESET_GEMINI_AGENT),
                google,
                checked -> {
                    h.togglePresetWithFeatureSync(Config.PRESET_GEMINI_AGENT, checked);
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        addActionPref(understander,
                "Scope the Google app only",
                "Tick com.google.android.googlequicksearchbox in Vector if you enable the switch. Do not scope Gemini Understander for Samsung floating features. Samsung Pass stays unhooked.",
                null,
                null);

        PreferenceCategory ctl = addCategory(screen, "Advanced");
        addSwitchPref(ctl,
                "Enable Samsung Headline hook",
                "Forces the pill on while the module is active. Manage the saved phone setting under Permanent unlocks.",
                prefs.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE),
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_SYSUI_HEADLINE, checked).commit();
                    h.onPrefChanged();
                });

        PreferenceCategory act = addCategory(screen, "Actions & Requirements");
        addActionPref(act,
                "Restart System UI now",
                "Reloads System UI once (status bar flashes ~2 seconds; never soft-reboots)",
                R.color.oneui_primary,
                () -> h.promptRestartPackages(Collections.emptyList(), true));
        addActionPref(act,
                "If a pill is missing",
                "Check that Google shows a Live notification and QuickStar allows ongoing status chips. "
                        + "If the saved Headline setting is on, leave the optional hook off. "
                        + "A normal Gemini notification may have no corresponding pill.",
                null,
                null);
        addActionPref(act,
                "View technical flags",
                "Inspect exact System UI properties and SemFloatingFeature keys",
                null,
                () -> h.showMonospaceDialog(
                        "Samsung Headline Flags",
                        "Package: com.android.systemui\n"
                                + Config.PROP_SYSUI_HEADLINE + " = true\n"
                                + Config.PROP_BLOCK_BIXBY_EFFECT + " = false\n"
                                + Config.FF_AI_VERSION + " = 20271\n"
                                + Config.FF_SYSUI_BRIEF_NOTIF + " = TRUE\n"
                                + Config.FF_COMMON_AI_AGENT + " = "
                                + (Config.shouldOverrideSysUiAiAgent(selected, geminiLiveOn) ? "TRUE (requested)" : "unchanged"),
                        "Headline Flags"));
    }
}
