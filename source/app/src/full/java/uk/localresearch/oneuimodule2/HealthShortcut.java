package uk.localresearch.oneuimodule2;

/** Public Samsung Health actions only. No recorded data or Health permissions. */
enum HealthShortcut {
    MOOD("Open Mood summary", "com.samsung.android.app.shealth.action.MOOD_LAUNCH_MAIN_SCREEN",
            "See your check-ins in Samsung Health.", "Mindfulness → Mood", "diary mindfulness"),
    CHECK_IN("Check in", "com.samsung.android.app.shealth.action.MOOD_CHECK_IN",
            "Record your mood in Samsung Health.", "Mindfulness → Mood → Check in", "mood mindfulness"),
    SETTINGS("Samsung Health settings", "com.samsung.android.app.shealth.intent.action.SETTINGS",
            "Choose Health assist → Mood analysis if available.",
            "More options → Settings → Health assist → Mood analysis", "find mood analysis diary");

    static final String PACKAGE = "com.sec.android.app.shealth";
    final String title, action, summary, path, searchTerms;

    HealthShortcut(String title, String action, String summary, String path, String searchTerms) {
        this.title = title;
        this.action = action;
        this.summary = summary;
        this.path = path;
        this.searchTerms = searchTerms;
    }

    String directions() {
        return "Open Samsung Health → " + path + ".";
    }
}
