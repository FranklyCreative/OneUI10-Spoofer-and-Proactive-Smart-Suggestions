package uk.localresearch.oneuimodule2;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Pure validation for the app to System UI reply bridge. No Android types, so it is unit tested on the JVM. */
final class SysUiPayload {
    private SysUiPayload() {}

    static final String STATE_THINKING = "thinking";
    static final String STATE_READY = "ready";
    static final String STATE_CLEAR = "clear";
    static final String STATE_PING = "ping";

    static final int NUDGE_LOADING = 1; // Samsung Ranking nudge status: loading chip with Galaxy AI presence
    static final int NUDGE_READY = 2;   // Samsung Ranking nudge status: replies ready

    static final long THINKING_TTL_MS = 30_000;
    static final long READY_TTL_MS = 15 * 60_000L;

    /** StatusBarNotification keys look like "0|com.whatsapp|1|tag|10517". */
    static boolean validKey(String key) {
        if (key == null || key.length() < 5 || key.length() > 400) return false;
        String[] p = key.split("\\|", -1);
        if (p.length < 4) return false;
        if (!p[0].matches("-?\\d{1,6}")) return false;
        if (!p[1].matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+")) return false;
        return !p[1].equals(Config.PKG);
    }

    static boolean validState(String s) {
        return STATE_THINKING.equals(s) || STATE_READY.equals(s) || STATE_CLEAR.equals(s) || STATE_PING.equals(s);
    }

    /** 1 to 3 single-line replies of 1 to 140 characters, de-duplicated. Empty list if nothing usable. */
    static List<String> clean(String[] in) {
        List<String> out = new ArrayList<>();
        if (in == null) return out;
        Set<String> seen = new HashSet<>();
        for (String r : in) {
            if (r == null) continue;
            String s = r.replaceAll("[\\r\\n\\t]+", " ").replaceAll("\\s+", " ").trim();
            if (s.isEmpty() || s.length() > 140) continue;
            if (!seen.add(s.toLowerCase(Locale.ROOT))) continue;
            out.add(s);
            if (out.size() == 3) break;
        }
        return out;
    }

    /** Shortest first, so more pills fit on Samsung's chip rows. Stable for equal lengths. */
    static List<String> forPills(List<String> replies) {
        List<String> out = new ArrayList<>(replies);
        out.sort((a, b) -> Integer.compare(a.length(), b.length()));
        return out;
    }

    static int nudgeStatusFor(String state) {
        return STATE_THINKING.equals(state) ? NUDGE_LOADING : NUDGE_READY;
    }

    static boolean expired(long untilMs, long nowMs) { return nowMs > untilMs; }
}
