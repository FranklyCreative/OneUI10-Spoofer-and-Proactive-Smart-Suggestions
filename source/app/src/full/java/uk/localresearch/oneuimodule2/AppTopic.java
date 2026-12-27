package uk.localresearch.oneuimodule2;

import java.util.Locale;

/** Static, local search terms. Never index device summaries, credentials or user content. */
enum AppTopic {
    SELECT("AI Select", "ask bixby smart capture screenshot"),
    CALLS("Calls, Browser & Video", "samsung phone dialer call assist call recording record calls "
            + "other apps voip live translate internet developer menu debug settings interpreter media studio video editor player"),
    CAMERA("Camera", "proscan pro scan document scanner pdf open gate opengate 4:3 1920 1440 30 fps portrait video 24 fps cinematic look"),
    GALLERY("Gallery", "photo assist editor shorts galaxy labs galaxy ai selection menu gen video tab genvideo generative video object eraser zoom enhancer "
            + "smart lasso search summary create movie story editor "
            + "recompose move adjust live effect 3d wallpaper gemini omni offline vertical slideshow remaster creative studio expert raw"),
    GEMINI("Gemini Live", "google samsung headline status bar pill ongoing notification now bar"),
    WRITING("Keyboard & Voice Recorder", "writing assist transcripts transcription scheduled recording bixby"),
    COLLECTION("My Collection", "collections ai provider api key share memory"),
    BRIEF("Now Brief", "now nudge ambient audio brief weather pde personal data engine widget suggestions widgets"),
    HEALTH("Samsung Health", "health assist mood analysis summary check in"),
    MODULES("Feature sources", "galaxy labs unlocker overlap module status compare who handles ownership conflicts"),
    BETA("One UI 9.5", "galaxy labs camera cinematic look portrait video 24 fps proactive assistance wallpaper s27 dex infinity"),
    SETTINGS("Galaxy AI settings", "targets effects version model edge glow"),
    SYSTEM("System", "system settings"),
    TOOLS("Tools", "setup support"),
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
        return value.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}]+", " ").trim();
    }

    boolean matches(String query, boolean selectedOnly, boolean selected) {
        return matches(null, query, selectedOnly, selected);
    }

    boolean matches(android.content.Context context, String query, boolean selectedOnly, boolean selected) {
        if (selectedOnly && !selected) return false;
        String words = normalize(query);
        if (words.isEmpty()) return true;
        // A query for the named assistant should not match Gemini video plus Gallery's Live effect.
        if (this == GALLERY && (" " + words + " ").contains(" gemini ")
                && (" " + words + " ").contains(" live ")) return false;
        String translated = context == null ? "" : " " + normalize(UiLabels.text(context, title));
        for (String word : words.split(" ")) {
            if (translated.contains(" " + word)) continue;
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
