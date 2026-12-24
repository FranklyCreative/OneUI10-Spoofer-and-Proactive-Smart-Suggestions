package uk.localresearch.oneuimodule2;

import android.content.SharedPreferences;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.provider.Settings;

import androidx.annotation.NonNull;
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
    private Boolean saved;
    private boolean checking;

    @Override public void onResume() {
        super.onResume();
        SettingsHost h = host();
        if (h == null || checking) return;
        checking = true;
        android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
        h.runBackground(() -> {
            boolean enabled = PermanentSettings.headlineSaved();
            ui.post(() -> {
                checking = false;
                saved = enabled;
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
        PreferenceCategory live = addCategory(screen, "Gemini Live");
        String state = saved == null ? "Checking Headline…" : AppReadiness.headline(
                h.isCategoryAvailable(CompatChecker.CAT_HEADLINE), google, saved, selected);
        Intent launch = h.safeLaunchIntent(GEMINI);
        addActionPref(live, state,
                "Start Live in Gemini, then switch apps. Samsung needs an ongoing Live notification to show a pill. "
                        + "The small assistant panel alone does not confirm a Live session.",
                null, launch == null ? null : () -> open(launch));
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
                                + Config.FF_SYSUI_BRIEF_NOTIF + " = TRUE",
                        "Headline Flags"));
    }
}
