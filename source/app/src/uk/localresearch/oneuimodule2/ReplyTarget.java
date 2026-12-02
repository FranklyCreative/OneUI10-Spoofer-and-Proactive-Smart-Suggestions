package uk.localresearch.oneuimodule2;

/**
 * Pure logic (no Android types) for picking the reply action and the PendingIntent to fire.
 * Kept separate so it can be unit tested on the JVM.
 */
final class ReplyTarget {
    private ReplyTarget() {}

    static final int SEMANTIC_REPLY = 1; // Notification.Action.SEMANTIC_ACTION_REPLY

    /**
     * Index of the action to reply through, or -1.
     * Prefers a non-contextual REPLY action with a free-form RemoteInput, then any non-contextual
     * action with a free-form RemoteInput. Contextual (system generated) actions are never used.
     */
    static int chooseAction(int[] semantic, boolean[] hasFreeForm, boolean[] contextual) {
        if (semantic == null || hasFreeForm == null || contextual == null) return -1;
        int n = Math.min(semantic.length, Math.min(hasFreeForm.length, contextual.length));
        for (int i = 0; i < n; i++) if (hasFreeForm[i] && !contextual[i] && semantic[i] == SEMANTIC_REPLY) return i;
        for (int i = 0; i < n; i++) if (hasFreeForm[i] && !contextual[i]) return i;
        return -1;
    }

    enum Source { FRESH_FROM_LISTENER, ORIGINAL_IN_MEMORY, NONE }

    /**
     * Which PendingIntent to fire. Never a copy that was re-parcelled through our own Intent extras:
     * that copy loses the notification's allowlist token, so Android refuses the background service start
     * ("Background start not allowed: service ... DirectReplyService").
     */
    static Source pick(boolean haveFresh, boolean haveOriginal) {
        if (haveFresh) return Source.FRESH_FROM_LISTENER;
        if (haveOriginal) return Source.ORIGINAL_IN_MEMORY;
        return Source.NONE;
    }

    /** True when the source notification changed (updated or removed) after we fired the reply. */
    static boolean confirmed(Long lastChangeMs, long sentAtMs) {
        return lastChangeMs != null && lastChangeMs >= sentAtMs;
    }
}
