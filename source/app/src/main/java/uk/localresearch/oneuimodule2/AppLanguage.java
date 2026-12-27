package uk.localresearch.oneuimodule2;

import android.content.Context;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import java.util.Locale;

/** Uses the same Android per-app language setting as the system Settings page. */
final class AppLanguage {
    private AppLanguage() {}

    // The empty tag follows the device. Display each language in its own script.
    static final String[] TAGS = {"", "en", "fa", "ar", "hi", "bn", "mr", "te", "ta"};

    static String label(Context context, String tag) {
        if (tag.isEmpty()) return context.getString(R.string.follow_device_language);
        Locale locale = Locale.forLanguageTag(tag);
        return locale.getDisplayName(locale);
    }

    private static String currentTag() {
        LocaleListCompat current = AppCompatDelegate.getApplicationLocales();
        Locale locale = current.isEmpty() ? null : current.get(0);
        return locale == null ? "" : locale.getLanguage();
    }

    static String currentLabel(Context context) {
        return label(context, currentTag());
    }

    static void show(Context context) {
        String active = currentTag();
        String[] names = new String[TAGS.length];
        int checked = 0;
        for (int i = 0; i < TAGS.length; i++) {
            names[i] = label(context, TAGS[i]);
            if (TAGS[i].equals(active)) checked = i;
        }
        AlertDialog chooser = new AlertDialog.Builder(context)
                .setTitle(R.string.app_language)
                .setSingleChoiceItems(names, checked, (dialog, position) -> {
                    dialog.dismiss();
                    String tag = TAGS[position];
                    if (!active.equals(tag)) {
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag));
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
        SeslGlassHelper.styleDialog(chooser);
    }
}
