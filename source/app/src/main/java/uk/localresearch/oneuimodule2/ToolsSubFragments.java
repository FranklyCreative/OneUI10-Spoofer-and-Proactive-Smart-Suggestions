package uk.localresearch.oneuimodule2;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/**
 * Shared dedicated SESL9 PreferenceFragmentCompat sub-pages available across both full & play flavors:
 * CompatGuideFragment and AboutFragment (flavor-specific content delegated cleanly via FlavorUiBridge).
 */
final class ToolsSubFragments {
    private ToolsSubFragments() {}

    /** Device Compatibility Guide backed by flavor-appropriate compatibility rows. */
    public static final class CompatGuideFragment extends BaseSeslPrefsFragment {
        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
            PreferenceCategory cat = addCategory(screen, "Verified Galaxy & One UI Matrix");
            for (String[] row : FlavorUiBridge.compatGuideRows()) {
                if (row != null && row.length >= 2) {
                    addActionPref(cat, row[0], row[1], null, null);
                }
            }
        }
    }

    /** About screen delegated cleanly per flavor (full vs play). */
    public static final class AboutFragment extends BaseSeslPrefsFragment {
        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
            SettingsHost h = host();
            if (h == null) return;
            FlavorUiBridge.buildAboutPreferences(this, screen, h);
        }
    }
}
