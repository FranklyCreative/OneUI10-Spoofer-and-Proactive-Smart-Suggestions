package uk.localresearch.oneuimodule2;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Shared by the app's windows on the main thread. No disk, network or Activity access. */
final class CoffeeVerification {
    static final long DAY = 24L * 60 * 60 * 1000;
    private final Map<String, Boolean> checking = new HashMap<>();

    static boolean due(boolean verified, boolean pending, long lastSuccess, long lastAttempt, long now) {
        // A browser handoff gets one check on return. If checkout was abandoned,
        // keep the code for explicit retries without resubmitting it on every launch.
        if (!verified) return pending && lastAttempt == 0L;
        long last = Math.max(lastSuccess, lastAttempt);
        return last <= 0L || (now >= last && now - last >= DAY);
    }

    // Coalesce taps and simultaneous resumes, retaining a request for user feedback.
    boolean begin(String code, boolean manual) {
        Boolean previous = checking.get(code);
        checking.put(code, manual || Boolean.TRUE.equals(previous));
        return previous == null;
    }

    boolean finish(String code) {
        return Boolean.TRUE.equals(checking.remove(code));
    }

    boolean busy() { return !checking.isEmpty(); }

    static boolean handoff(Runnable copyReference, Runnable openBrowser, Runnable markPending) {
        try {
            copyReference.run();
            openBrowser.run();
        } catch (RuntimeException blocked) {
            // Missing browser, unavailable clipboard, or a managed device restriction.
            return false;
        }
        markPending.run();
        return true;
    }

    // A long or truncated reply cannot confirm a purchase or revoke an existing one.
    static String readReply(InputStream in) throws IOException {
        byte[] reply = new byte[32];
        int size = 0;
        for (int b; (b = in.read()) >= 0;) {
            if (size == reply.length || b > 127) return "";
            reply[size++] = (byte) b;
        }
        String text = new String(reply, 0, size, StandardCharsets.US_ASCII);
        if (text.endsWith("\r\n")) return text.substring(0, size - 2);
        if (text.endsWith("\n")) return text.substring(0, size - 1);
        return text;
    }

    enum Outcome { ACTIVATE, REVOKE, PENDING, UNAVAILABLE, STALE }

    static Outcome outcome(String response, String requested, String before, String current, boolean manual) {
        boolean same = requested.equals(current);
        // Restore can replace a saved code only on explicit success, and only
        // if a newer checkout or restore has not superseded this request.
        if (!same && (!manual || !before.equals(current))) return Outcome.STALE;
        if ("active".equals(response)) return Outcome.ACTIVATE;
        if ("refunded".equals(response) && same) return Outcome.REVOKE;
        if ("pending".equals(response)) return Outcome.PENDING;
        return Outcome.UNAVAILABLE;
    }
}
