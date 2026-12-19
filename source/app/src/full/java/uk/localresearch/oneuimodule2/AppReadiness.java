package uk.localresearch.oneuimodule2;

/** Read-only summaries. A saved choice is not proof of a working runtime hook. */
final class AppReadiness {
    private AppReadiness() {}

    static String feature(boolean available, boolean selected, boolean running) {
        if (!available) return selected ? "Unavailable · saved" : "Unavailable";
        if (!selected) return "Off";
        return running ? "On" : "Paused";
    }

    static String gallery(boolean gallery, boolean editor, boolean photoAssist,
                          boolean galleryPreset, boolean editorPreset, boolean running) {
        if (!gallery) return "Gallery unavailable";
        if (!editor) return "Photo Editor unavailable";
        if (!photoAssist) return "Photo Assist off";
        if (!galleryPreset || !editorPreset) return "Check app selection";
        return running ? "Photo Assist on" : "Photo Assist paused";
    }

    static String galleryButtons(String state, boolean genVideo, boolean shorts) {
        if (state.endsWith("unavailable") || state.startsWith("Check")) return state;
        return state + " · " + (genVideo ? "Gen video on" : "Gen video off")
                + " · " + (shorts ? "Shorts on" : "Shorts off");
    }

    static String shorts(boolean gallery, boolean studio, boolean labs) {
        if (!gallery) return "Check that Samsung Gallery is enabled.";
        if (!studio) return "Check that Samsung Studio is installed and enabled.";
        if (!labs) return "Galaxy Labs is unavailable. Check the Shorts button in OneUi Pro, then select 5–30 items in Gallery.";
        return "Gallery → Discover → Shorts → Create. If missing, open Photo Editor in Galaxy Labs, "
                + "enable Shorts and reopen Gallery. OneUi Pro cannot verify the Galaxy Labs switch.";
    }

    static String shortsHelp() {
        return "If creation fails, try five different local photos and check Samsung Studio.";
    }

    static String shortsSettings(boolean storyService) {
        return storyService
                ? "Open Galaxy AI settings for Shorts."
                : "Samsung Story Service is missing or disabled. Check Gallery → Discover for Shorts.";
    }

    static String genVideo(boolean editor, boolean pageAccessible) {
        if (!editor) return "Check that Samsung Photo Editor is enabled.";
        if (!pageAccessible) return "This editor has no accessible Gen video settings page. Check Galaxy Labs → Gen video.";
        return "Generation depends on Samsung’s video service.";
    }

    static String headline(boolean supported, boolean google, boolean enabled, boolean requested) {
        if (!supported) return "Headline unavailable";
        if (!google) return "Check Google app";
        if (enabled) return "Headline enabled";
        if (requested) return "Hook selected";
        return "Check Headline settings";
    }
}
