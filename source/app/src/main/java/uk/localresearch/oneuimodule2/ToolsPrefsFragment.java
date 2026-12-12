package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/**
 * Authentic SESL9 PreferenceFragmentCompat for the Tools tab.
 * Delegates flavor-specific tool sets cleanly to FlavorUiBridge while sharing
 * opt-in Crash Reporting, Settings Backup/Restore, and HD Haptics across both flavors.
 */
public final class ToolsPrefsFragment extends BaseSeslPrefsFragment {

    @Override
    protected boolean isTopLevelTab() {
        return true;
    }

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        final SettingsHost h = host();
        if (h == null) return;
        FlavorUiBridge.buildToolsPreferences(this, screen, h);
    }

    void addCrashReportSection(@NonNull PreferenceScreen screen,
                               @NonNull final SharedPreferences prefs,
                               @NonNull final SettingsHost h) {
        final Context ctx = requireContext();
        PreferenceCategory crashCat = addCategory(screen, "Crash Reports & Privacy");

        boolean autoCrash = prefs.getBoolean(Config.K_AUTO_CRASH_REPORTS, Config.D_AUTO_CRASH_REPORTS);
        addSwitchPref(crashCat,
                R.drawable.ic_oui_security_outline,
                "Automatic crash reports",
                "Off by default \u00b7 Sends anonymous, PII-redacted crash traces only after an app crash (zero GMS)",
                autoCrash,
                true,
                checked -> {
                    prefs.edit().putBoolean(Config.K_AUTO_CRASH_REPORTS, checked).commit();
                    h.pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 160L);
                });

        addActionPref(crashCat,
                R.drawable.ic_oui_info_outline,
                "Report status / Privacy",
                CrashReporter.formatStatusSummary(ctx, prefs),
                CrashReporter.hasPendingCrash(ctx) ? R.color.oneui_warning : null,
                () -> showCrashPrivacyDialog(ctx, prefs, h));
    }

    private void showCrashPrivacyDialog(@NonNull Context ctx,
                                        @NonNull SharedPreferences prefs,
                                        @NonNull SettingsHost h) {
        AlertDialog.Builder b = new AlertDialog.Builder(ctx)
                .setTitle("Crash Report Status & Privacy")
                .setMessage(CrashReporter.buildPrivacyStatusBody(ctx, prefs))
                .setPositiveButton("Close", null)
                .setNeutralButton("Privacy Policy", (d, w) -> h.openUrl(Config.URL_PRIVACY_POLICY));
        if (CrashReporter.hasPendingCrash(ctx)) {
            b.setNegativeButton("Delete pending", (d, w) -> {
                CrashReporter.deletePendingCrash(ctx);
                h.showToast("Pending crash report deleted.");
                reloadScreen();
            });
        }
        SeslGlassHelper.showGlassDialog(b);
    }

    void addBackupSection(@NonNull PreferenceScreen screen, @NonNull final SettingsHost h) {
        PreferenceCategory backupCat = addCategory(screen, "Settings Backup & Restore");
        addActionPref(backupCat,
                R.drawable.ic_oui_accounts_backup,
                "Backup settings (JSON)",
                "Export your preferences via Android file picker",
                R.color.oneui_primary,
                h::startSettingsBackup);
        addActionPref(backupCat,
                R.drawable.ic_oui_import,
                "Restore settings (JSON)",
                "Import a previously saved Features Unlocker JSON backup",
                null,
                h::startSettingsRestore);
        addActionPref(backupCat,
                R.drawable.ic_oui_delete_outline,
                "Reset to safe defaults",
                "Restores default settings cleanly",
                R.color.oneui_error,
                h::promptResetDefaults);
    }

    void addHapticsSection(@NonNull PreferenceScreen screen, @NonNull final SharedPreferences prefs) {
        PreferenceCategory hapticsCat = addCategory(screen, "Haptics");
        addHapticsPreferencesInto(hapticsCat, prefs);
    }

    void addHapticsPreferencesInto(@NonNull PreferenceCategory cat, @NonNull final SharedPreferences prefs) {
        addSwitchPref(cat,
                R.drawable.ic_oui_vibrate,
                "HD linear-motor haptics",
                "Crisp Samsung tactile primitives on switches, taps, and aurora pulses",
                prefs.getBoolean(Config.K_HAPTICS, Config.D_HAPTICS),
                true,
                checked -> {
                    OneUiHaptics.setEnabledCache(checked);
                    prefs.edit().putBoolean(Config.K_HAPTICS, checked).commit();
                    View rv = getListView();
                    if (checked && rv != null) {
                        OneUiHaptics.playForce(rv, OneUiHaptics.Effect.TOGGLE_ON);
                    }
                });
        addActionPref(cat,
                R.drawable.ic_oui_sound_vibrate,
                "Test haptics showcase",
                "Feel tap, toggle, aurora pulse, and confirmation primitives",
                R.color.oneui_primary,
                () -> {
                    View rv = getListView();
                    if (rv != null) OneUiHaptics.playShowcase(rv);
                });
    }
}
