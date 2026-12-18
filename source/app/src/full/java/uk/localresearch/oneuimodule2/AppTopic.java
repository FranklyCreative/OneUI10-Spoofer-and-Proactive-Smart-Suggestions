package uk.localresearch.oneuimodule2;

import java.util.Locale;

/** Static, local search terms. Never index device summaries, credentials or user content. */
enum AppTopic {
    SELECT("AI Select", "ask bixby smart capture screenshot"),
    CALLS("Calls, Browser & Video", "samsung phone dialer call assist live translate internet "
            + "interpreter media studio video editor player"),
    GALLERY("Gallery", "photo assist editor shorts galaxy labs object eraser zoom enhancer "
            + "live effect 3d wallpaper remaster creative studio expert raw"),
    GEMINI("Gemini Live", "google samsung headline status bar pill ongoing notification now bar"),
    WRITING("Keyboard & Voice Recorder", "writing assist transcripts transcription bixby"),
    COLLECTION("My Collection", "collections ai provider api key"),
    BRIEF("Now Brief", "now nudge ambient suggestions widgets"),
    HEALTH("Samsung Health", "health assist"),
    SETTINGS("Galaxy AI settings", "all switches target software effects version"),
    OTHER("Other apps", "clock weather good lock quickstar home up multistar lockstar samsung apps "
            + "tips notes members soundalive smart view cast edge panel clipboard spoof check");

    final String title;
    private final String index;

    AppTopic(String title, String terms) {
        this.title = title;
        index = normalize(title + " " + terms);
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    boolean matches(String query, boolean selectedOnly, boolean selected) {
        if (selectedOnly && !selected) return false;
        String words = normalize(query);
        if (words.isEmpty()) return true;
        for (String word : words.split(" ")) {
            if (!index.contains(word)) return false;
        }
        return true;
    }
}
