package uk.localresearch.oneuimodule2;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceScreen;
import androidx.preference.TwoStatePreference;

/** Add context to affected feature switches without changing any switch listener or grant. */
abstract class ReviewablePrefs extends BaseSeslPrefsFragment {
    protected abstract void buildChoices(@NonNull PreferenceScreen screen);

    @Override protected final void buildPreferences(@NonNull PreferenceScreen screen) {
        buildChoices(screen);
        if (!isAdded() || host()==null) return;
        annotate(screen,null);
    }

    private GalaxyLabsOverlapHelper.OverlapReport annotate(PreferenceGroup group,GalaxyLabsOverlapHelper.OverlapReport report) {
        for (int i=0;i<group.getPreferenceCount();i++) {
            Preference row=group.getPreference(i);
            if (row instanceof PreferenceGroup) {
                report=annotate((PreferenceGroup)row,report);
                continue;
            }
            if (!(row instanceof TwoStatePreference) || row.getTitle()==null || row.getSummaryProvider()!=null) continue;
            String title=row.getTitle().toString();
            String summary=row.getSummary()==null?"":row.getSummary().toString();
            String key=key(title);
            if (key==null && title.equals(getString(R.string.ai_target_software))) key=Config.K_AI_VERSION_ON;
            if (key==null) continue;
            if (wallet(key) && !summary.contains("Wallet"))
                summary+="\nMay affect Google Wallet and other integrity checks.";
            String labs=FeatureReadiness.labKey(key);
            if (labs!=null && !summary.contains("Galaxy Labs")) {
                if (report==null) report=GalaxyLabsOverlapHelper.detect(requireContext());
                if (report.galaxyLabsInstalled && (!report.prefsReadable || report.overlapsKey(labs)))
                    summary+=report.prefsReadable ? "\nAlso selected in Galaxy Labs. Choose one module."
                            : "\nGalaxy Labs settings are private. Check for overlap.";
            }
            row.setSummary(summary);
        }
        return report;
    }

    static boolean wallet(String key) {
        return Config.K_AI_VERSION_ON.equals(key) || Config.K_GETPROP.equals(key)
                || Config.K_FEATURES.equals(key) || Config.K_MODEL_ON.equals(key);
    }

    static String key(String title) {
        for (FeatureSearch item:FeatureSearch.all()) {
            if (item.key!=null && (item.title.equals(title) || title.startsWith(item.title+" (AI "))) return item.key;
        }
        if (title.contains("Proactive Assistance")) return Config.K_PROACTIVE_ASSISTANCE;
        if (title.contains("Health Assist")) return Config.K_HEALTH_ASSIST;
        if (title.contains("Scheduled recording")) return Config.AppGate.SCHEDULE.key;
        if (title.contains("Zoom Enhancer")) return Config.K_GALLERY_ZOOM_ENHANCER;
        return null;
    }
}
