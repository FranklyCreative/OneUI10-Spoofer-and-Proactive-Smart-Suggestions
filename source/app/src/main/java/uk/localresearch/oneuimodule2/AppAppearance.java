package uk.localresearch.oneuimodule2;

import android.content.Context;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;

/** Only affects this app. Never change the phone theme or export it with module settings. */
final class AppAppearance {
    private AppAppearance() {}

    private static final String FILE = "ui_appearance";
    private static final String KEY = "theme";
    private static final int[] MODES = {
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
            AppCompatDelegate.MODE_NIGHT_NO,
            AppCompatDelegate.MODE_NIGHT_YES
    };

    static int selected(Context context) {
        int mode = context.getSharedPreferences(FILE, 0).getInt(KEY, MODES[0]);
        for (int i = 0; i < MODES.length; i++) if (mode == MODES[i]) return i;
        return 0;
    }

    static void restore(Context context) {
        int mode = MODES[selected(context)];
        if (AppCompatDelegate.getDefaultNightMode() != mode) {
            AppCompatDelegate.setDefaultNightMode(mode);
        }
    }

    private static String[] labels(Context context) {
        return new String[] {context.getString(R.string.ui_theme_auto),
                context.getString(R.string.ui_theme_light), context.getString(R.string.ui_theme_dark)};
    }

    static String label(Context context) {
        return labels(context)[selected(context)];
    }

    static void show(Context context, Runnable onChange) {
        int checked = selected(context);
        AlertDialog chooser = new AlertDialog.Builder(context)
                .setTitle(R.string.ui_theme)
                .setSingleChoiceItems(labels(context), checked, (dialog, index) -> {
                    dialog.dismiss();
                    if (index == checked) return;
                    context.getSharedPreferences(FILE, 0).edit().putInt(KEY, MODES[index]).apply();
                    // A matching system theme may not recreate the activity.
                    onChange.run();
                    restore(context);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
        SeslGlassHelper.styleDialog(chooser);
    }
}
