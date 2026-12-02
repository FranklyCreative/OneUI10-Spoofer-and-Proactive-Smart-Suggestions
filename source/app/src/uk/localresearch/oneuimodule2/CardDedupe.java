package uk.localresearch.oneuimodule2;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** v2.9: one card per identical suggestion set. Pure Java, unit tested. */
final class CardDedupe {
    private CardDedupe() {}

    static final long TTL_MS = 30 * 60_000L;
    private static final Map<String, long[]> SEEN = new LinkedHashMap<>(); // sig -> {cardId, time}

    static String signature(String pkg, List<Suggestion> list) {
        StringBuilder sb = new StringBuilder(pkg == null ? "" : pkg);
        if (list != null) for (Suggestion s : list) {
            sb.append('|').append(s.actionKind).append(':')
              .append(s.actionData == null ? "" : s.actionData.replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT));
        }
        return sb.toString();
    }

    /** The id of an earlier live card with the same content, or -1 (and this card is recorded). */
    static synchronized int duplicateOf(String sig, int cardId, long now) {
        for (Iterator<Map.Entry<String, long[]>> it = SEEN.entrySet().iterator(); it.hasNext(); ) {
            if (now - it.next().getValue()[1] > TTL_MS) it.remove();
        }
        long[] prev = SEEN.get(sig);
        if (prev != null && prev[0] != cardId) return (int) prev[0];
        SEEN.put(sig, new long[]{cardId, now});
        if (SEEN.size() > 200) SEEN.remove(SEEN.keySet().iterator().next());
        return -1;
    }

    /** Call when a card is dismissed or cancelled so the same content may show again later. */
    static synchronized void forget(int cardId) {
        SEEN.values().removeIf(v -> v[0] == cardId);
    }

    static synchronized void clear() { SEEN.clear(); }
}
