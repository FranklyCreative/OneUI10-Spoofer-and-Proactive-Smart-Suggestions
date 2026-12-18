package uk.localresearch.oneuimodule2;

import java.util.Locale;

/** Static, local search terms. Never index device summaries, credentials or user content. */
enum AppTopic {
    SELECT("AI Select", "ask bixby smart capture screenshot"),
    CALLS("Calls, Browser & Video", "samsung phone dialer call assist call recording record calls "
            + "other apps voip live translate internet developer menu debug settings interpreter media studio video editor player"),
    GALLERY("Gallery", "photo assist editor shorts galaxy labs galaxy ai selection menu gen video tab genvideo generative video object eraser zoom enhancer "
            + "smart lasso search summary pro scan document scan create movie story editor "
            + "recompose move adjust live effect 3d wallpaper remaster creative studio expert raw"),
    GEMINI("Gemini Live", "google samsung headline status bar pill ongoing notification now bar"),
    WRITING("Keyboard & Voice Recorder", "writing assist transcripts transcription scheduled recording bixby"),
    COLLECTION("My Collection", "collections ai provider api key"),
    BRIEF("Now Brief", "now nudge ambient audio brief weather pde personal data engine widget suggestions widgets"),
    HEALTH("Samsung Health", "health assist mood analysis"),
    SETTINGS("Galaxy AI settings", "targets effects version model edge glow"),
    OTHER("Other apps", "clock weather good lock quickstar home up multistar lockstar samsung apps "
            + "tips notes members soundalive smart view cast edge panel clipboard camera open gate torch spoof check");

    final String title;
    private final String[] tokens;

    AppTopic(String title, String terms) {
        this.title = title;
        String norm = normalize(title + " " + terms);
        this.tokens = norm.isEmpty() ? new String[0] : norm.split(" ");
    }

    private static String normalize(String value) {
        if (value == null) return "";
        return value.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    boolean matches(String query, boolean selectedOnly, boolean selected) {
        if (selectedOnly && !selected) return false;
        String words = normalize(query);
        if (words.isEmpty()) return true;
        for (String word : words.split(" ")) {
            boolean matched = false;
            for (String token : tokens) {
                if (token.startsWith(word)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) return false;
        }
        return true;
    }
}
