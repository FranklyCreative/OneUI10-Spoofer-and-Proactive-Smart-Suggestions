package uk.localresearch.oneuimodule2;

import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.util.Collections;

/**
 * Dedicated SESL9 sub-page for Samsung Headline System UI Pill with One UI 9.5 guard
 * and SysUiCrashGuard circuit-breaker status & recovery.
 */
public final class HeadlineSubFragment extends BaseSeslPrefsFragment {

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

        PreferenceCategory ctl = addCategory(screen, "Samsung Headline");
        addSwitchPref(ctl,
                "Enable Samsung Headline in System UI",
                "Shows the live One UI 9.5 Headline pill in the status bar without changing your One UI version",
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
                "Setup checklist",
                "1. Tick System UI in Vector or LSPosed scope.\n2. Enable Samsung Headline above and restart System UI once.\n3. Check Good Lock > QuickStar so ongoing status chips are not hidden.",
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
