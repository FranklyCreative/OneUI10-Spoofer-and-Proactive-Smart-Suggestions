package uk.localresearch.oneuimodule2;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;

/** Local release notes, separate from the module settings and optional update alerts. */
public final class WhatsNew {
    private static final String TAG = "whats_new";
    private static final String SEEN = "seen_version";
    // Advance this alongside the copy. Never show an older release's notes under a new title.
    static final int NOTES_VERSION = 69;

    private WhatsNew() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(TAG, Context.MODE_PRIVATE);
    }

    // Keep the eligibility rules independent of Android's dialog and activity classes.
    static final class Policy {
        static boolean shouldShow(int version, int seen, long installed, long updated) {
            return version == NOTES_VERSION && seen < version && installed > 0 && updated > installed;
        }
    }

    static boolean showIfUpdated(SettingsActivity activity) {
        FragmentManager fm = activity.getSupportFragmentManager();
        if (fm.findFragmentByTag(TAG) != null) return true;
        if (activity.isFinishing() || fm.isStateSaved()
                || !Intent.ACTION_MAIN.equals(activity.getIntent().getAction())
                || BuildConfig.VERSION_CODE != NOTES_VERSION) return false;
        SharedPreferences state = prefs(activity);
        int seen = state.getInt(SEEN, 0);
        if (seen >= NOTES_VERSION || CrashReporter.hasPendingCrash(activity)) return false;
        try {
            PackageInfo info = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
            if (!Policy.shouldShow(BuildConfig.VERSION_CODE, seen, info.firstInstallTime, info.lastUpdateTime)) {
                // A first install gets the welcome tour. Reinstalling the same APK isn't an update.
                if (info.firstInstallTime > 0 && info.firstInstallTime == info.lastUpdateTime) {
                    state.edit().putInt(SEEN, NOTES_VERSION).apply();
                }
                return false;
            }
        } catch (PackageManager.NameNotFoundException ignored) {
            return false;
        }
        new NotesDialog().show(fm, TAG);
        return true;
    }

    public static final class NotesDialog extends DialogFragment {
        @NonNull @Override public Dialog onCreateDialog(Bundle savedInstanceState) {
            return new AlertDialog.Builder(requireContext())
                    .setTitle(getString(R.string.whats_new_title, BuildConfig.VERSION_NAME))
                    .setMessage(R.string.whats_new_body)
                    .setPositiveButton(R.string.whats_new_close, (dialog, which) -> acknowledge())
                    .create();
        }

        @Override public void onStart() {
            super.onStart();
            SeslGlassHelper.styleDialog(requireDialog());
        }

        @Override public void onCancel(@NonNull DialogInterface dialog) {
            acknowledge();
            super.onCancel(dialog);
        }

        // onDismiss also runs during recreation. Only Close, Back and outside taps count.
        private void acknowledge() {
            SettingsActivity activity = (SettingsActivity) requireActivity();
            prefs(activity).edit().putInt(SEEN, NOTES_VERSION).apply();
            // Replay if the animation ended while the notes were open. Live snow is left alone.
            if (!activity.isFinishing()) activity.startLaunchSnow(false);
        }
    }
}
