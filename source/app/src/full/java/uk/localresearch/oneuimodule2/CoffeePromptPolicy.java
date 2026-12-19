package uk.localresearch.oneuimodule2;

/**
 * Pure-Java startup eligibility policy for the Full-edition Buy Me a Coffee prompt.
 * Kept separate from DialogFragment so JVM tests run without AndroidX dependencies.
 */
final class CoffeePromptPolicy {
    static final long COOLDOWN_MS = 3L * 24L * 60L * 60L * 1000L;

    private CoffeePromptPolicy() {}

    static boolean shouldShowOnStartup(boolean dismissedForever, boolean shownInSession,
                                       long lastShownMs, long nowMs) {
        if (dismissedForever || shownInSession) return false;
        if (lastShownMs <= 0L) return true;
        if (nowMs < lastShownMs) return false;
        return (nowMs - lastShownMs) >= COOLDOWN_MS;
    }
}
