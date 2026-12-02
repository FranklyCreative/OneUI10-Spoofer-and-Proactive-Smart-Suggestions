package uk.localresearch.oneuimodule2;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/** Tiny on-disk log of recent suggestions, auto-pruned. Not encrypted (Room/SQLCipher is still to come). */
final class SuggestionLog {
    private SuggestionLog() {}

    private static final String FILE = "suggestion-log.json";

    static synchronized void record(Context c, Suggestion s) {
        try {
            JSONArray arr = read(c);
            JSONObject o = new JSONObject();
            o.put("t", System.currentTimeMillis());
            o.put("type", s.type);
            o.put("title", s.title);
            o.put("pkg", s.sourcePkg);
            arr.put(o);
            write(c, prune(c, arr));
        } catch (Throwable ignored) {}
    }

    static synchronized int size(Context c) {
        try { return prune(c, read(c)).length(); } catch (Throwable t) { return 0; }
    }

    private static JSONArray prune(Context c, JSONArray arr) {
        int days = SuggestionsConfig.prefs(c).getInt(
                SuggestionsConfig.K_RETENTION_DAYS, SuggestionsConfig.D_RETENTION_DAYS);
        if (days < 1) days = 1;
        long cutoff = System.currentTimeMillis() - days * 24L * 60 * 60 * 1000;
        JSONArray kept = new JSONArray();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && o.optLong("t", 0) >= cutoff) kept.put(o);
        }
        return kept;
    }

    private static JSONArray read(Context c) {
        File f = new File(c.getFilesDir(), FILE);
        if (!f.isFile()) return new JSONArray();
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[(int) f.length()];
            int n = in.read(buf);
            return new JSONArray(new String(buf, 0, Math.max(0, n), StandardCharsets.UTF_8));
        } catch (Throwable t) {
            return new JSONArray();
        }
    }

    private static void write(Context c, JSONArray arr) throws Exception {
        File f = new File(c.getFilesDir(), FILE);
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(arr.toString().getBytes(StandardCharsets.UTF_8));
        }
    }
}
