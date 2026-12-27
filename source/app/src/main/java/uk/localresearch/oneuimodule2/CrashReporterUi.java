package uk.localresearch.oneuimodule2;

import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * SESL9 frosted-glass UI coordinator for CrashReporter.
 * Kept separate from CrashReporter.java so CrashReporter's pure-Java sanitization, hashing,
 * JSON builder, and HTTPS upload helpers run cleanly on a plain JVM without AndroidX classes.
 */
final class CrashReporterUi {

    private static final AtomicBoolean LAUNCH_CHECKED = new AtomicBoolean(false);

    private CrashReporterUi() {}

    /**
     * Checks cacheDir/pending_crash.json on SettingsActivity launch.
     * - If opted in AND endpoint configured: uploads silently on bgExec and deletes on HTTP 2xx.
     * - Otherwise if a pending crash exists: displays a frosted-glass SESL9 AlertDialog asking
     *   "Send once" / "Always send" / "Dismiss".
     */
    static void checkPendingCrashOnLaunch(
            @NonNull final SettingsActivity activity,
            @NonNull final SharedPreferences prefs,
            @NonNull final ExecutorService bgExec) {
        if (!LAUNCH_CHECKED.compareAndSet(false, true)) return;
        final String payload = CrashReporter.readPendingCrashJson(activity);
        if (payload == null) return;

        final boolean autoOptIn = prefs.getBoolean(Config.K_AUTO_CRASH_REPORTS, Config.D_AUTO_CRASH_REPORTS);
        final String endpoint = CrashReporter.getConfiguredEndpoint();
        if (autoOptIn && CrashReporter.isValidHttpsEndpoint(endpoint)) {
            sendAsync(activity, payload, endpoint, bgExec, false);
            return;
        }

        activity.runOnUiThread(() -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            final boolean hasEndpoint = CrashReporter.isValidHttpsEndpoint(endpoint);
            String msg = "OneUi Pro closed unexpectedly last time. A privacy-sanitized crash report "
                    + "was saved locally (app version, Android/One UI version, device model, stack hash, and "
                    + "redacted stack trace only — zero serials, IPs, file paths, accounts, or notification text)."
                    + (hasEndpoint
                    ? "\n\nWould you like to send this report to help fix the issue?"
                    : "\n\nNo upload endpoint is configured in this build. You can copy the sanitized report or dismiss it.");

            AlertDialog.Builder b = new AlertDialog.Builder(activity)
                    .setTitle(activity.getString(R.string.ui_app_crashed_last_time))
                    .setMessage(msg);

            if (hasEndpoint) {
                b.setPositiveButton(activity.getString(R.string.ui_send_once), (d, w) ->
                        sendAsync(activity, payload, endpoint, bgExec, true));
                b.setNeutralButton(activity.getString(R.string.ui_always_send), (d, w) -> {
                    prefs.edit().putBoolean(Config.K_AUTO_CRASH_REPORTS, true).commit();
                    sendAsync(activity, payload, endpoint, bgExec, true);
                });
                b.setNegativeButton(activity.getString(R.string.ui_dismiss), (d, w) -> {
                    CrashReporter.deletePendingCrash(activity);
                    CrashReporter.recordStatus(activity, "Pending crash dismissed by user");
                });
            } else {
                b.setPositiveButton(activity.getString(R.string.ui_copy_report), (d, w) -> {
                    activity.copyToClipboard("Sanitized Crash Report", payload, "Sanitized crash report copied.");
                    CrashReporter.deletePendingCrash(activity);
                });
                b.setNegativeButton(activity.getString(R.string.ui_dismiss), (d, w) -> {
                    CrashReporter.deletePendingCrash(activity);
                    CrashReporter.recordStatus(activity, "Pending crash dismissed by user");
                });
            }
            SeslGlassHelper.showGlassDialog(b);
        });
    }

    private static void sendAsync(
            final SettingsActivity activity,
            final String payload,
            final String endpoint,
            final ExecutorService bgExec,
            final boolean notifyUser) {
        final android.content.Context appCtx = activity.getApplicationContext();
        try {
            bgExec.execute(() -> {
                final CrashReporter.UploadResult res = CrashReporter.uploadPayload(endpoint, payload);
                if (res.ok) {
                    CrashReporter.deletePendingCrash(appCtx);
                }
                CrashReporter.recordStatus(appCtx, res.message);
                if (notifyUser) {
                    activity.runOnUiThread(() -> {
                        if (activity.isFinishing() || activity.isDestroyed()) return;
                        activity.showToast(res.ok ? activity.getString(R.string.ui_anonymous_crash_report_sent_thank_you) : res.message);
                    });
                }
            });
        } catch (Throwable ignored) {}
    }
}
