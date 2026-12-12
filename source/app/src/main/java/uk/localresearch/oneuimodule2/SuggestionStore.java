package uk.localresearch.oneuimodule2;

import android.app.PendingIntent;
import android.app.RemoteInput;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** In-memory state shared by the card, the sheet and the action receiver. Never written to disk. */
final class SuggestionStore {
    private SuggestionStore() {}

    static final int THINKING = 0, READY = 1, FAILED = 2;

    static final class Entry {
        final int id;
        volatile int state = THINKING;
        String title = "";
        String subtitle = "";
        String sourceLabel = "";   // e.g. "WhatsApp", shown once in the header
        String who = "";           // e.g. "Lisa Jayne"
        String preview = "";       // newest incoming message (kept in memory only)
        boolean isMessage;
        PendingIntent contentIntent;
        String source = "";        // "gemma" or "rules"
        long latencyMs;
        final List<String> replies = new ArrayList<>();
        final List<Suggestion> actions = new ArrayList<>();
        String sourceKey;          // key of the source notification (e.g. the WhatsApp chat)
        PendingIntent replyIntent; // original object from the listener, never a re-parcelled copy
        RemoteInput[] remoteInputs;
        long updated = System.currentTimeMillis();
        Entry(int id) { this.id = id; }
        boolean canSend() { return replyIntent != null && remoteInputs != null; }
    }

    private static final Map<Integer, Entry> MAP = new LinkedHashMap<>();

    static synchronized Entry put(Entry e) {
        MAP.remove(e.id);
        MAP.put(e.id, e);
        while (MAP.size() > 20) {
            Iterator<Integer> it = MAP.keySet().iterator();
            it.next(); it.remove();
        }
        return e;
    }

    static synchronized Entry get(int id) { return MAP.get(id); }

    static synchronized void remove(int id) { MAP.remove(id); }
}
