package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Iterator;

/** Debounce per key and cap suggestions per hour. State is local only. */
final class RateLimiter {
    private RateLimiter() {}

    private static final String K_HITS = "rate_hits_json";
    private static final String K_LAST = "rate_last_json";

    static synchronized boolean allow(Context c, String debounceKey) {
        return allow(c, debounceKey, -1);
    }

    /** debounceOverrideSec >= 0 replaces the user's debounce for this key (chats need a short one). */
    static synchronized boolean allow(Context c, String debounceKey, int debounceOverrideSec) {
        SharedPreferences p = SuggestionsConfig.prefs(c);
        long now = System.currentTimeMillis();
        int debounceSec = debounceOverrideSec >= 0 ? debounceOverrideSec
                : p.getInt(SuggestionsConfig.K_DEBOUNCE_SEC, SuggestionsConfig.D_DEBOUNCE_SEC);
        int maxPerHour = p.getInt(SuggestionsConfig.K_MAX_PER_HOUR, SuggestionsConfig.D_MAX_PER_HOUR);
        if (debounceSec < 0) debounceSec = 0;
        if (maxPerHour < 1) maxPerHour = 1;

        JSONObject last = readObj(p, K_LAST);
        if (debounceKey != null && last.has(debounceKey)) {
            long prev = last.optLong(debounceKey, 0);
            if (now - prev < debounceSec * 1000L) return false;
        }

        JSONArray hits = readArr(p, K_HITS);
        JSONArray kept = new JSONArray();
        int hourCount = 0;
        long hourAgo = now - 60 * 60 * 1000L;
        for (int i = 0; i < hits.length(); i++) {
            long t = hits.optLong(i, 0);
            if (t >= hourAgo) {
                kept.put(t);
                hourCount++;
            }
        }
        if (hourCount >= maxPerHour) return false;

        kept.put(now);
        if (debounceKey != null) {
            pruneOld(last, now - 24 * 60 * 60 * 1000L);
            try { last.put(debounceKey, now); } catch (Throwable ignored) {}
        }
        p.edit().putString(K_HITS, kept.toString()).putString(K_LAST, last.toString()).apply();
        return true;
    }

    /** v2.8: chats are debounced per conversation only (Gemma keeps its own hourly inference budget). */
    static synchronized boolean allowChat(Context c, String debounceKey, int debounceSec) {
        SharedPreferences p = SuggestionsConfig.prefs(c);
        long now = System.currentTimeMillis();
        JSONObject last = readObj(p, K_LAST);
        if (debounceKey != null && last.has(debounceKey) && now - last.optLong(debounceKey, 0) < Math.max(0, debounceSec) * 1000L) return false;
        pruneOld(last, now - 24 * 60 * 60 * 1000L);
        try { last.put(debounceKey, now); } catch (Throwable ignored) {}
        p.edit().putString(K_LAST, last.toString()).apply();
        return true;
    }

    private static void pruneOld(JSONObject last, long cutoff) {
        Iterator<String> it = last.keys();
        java.util.ArrayList<String> drop = new java.util.ArrayList<>();
        while (it.hasNext()) {
            String k = it.next();
            if (last.optLong(k, 0) < cutoff) drop.add(k);
        }
        for (String k : drop) last.remove(k);
    }

    private static JSONObject readObj(SharedPreferences p, String key) {
        try { return new JSONObject(p.getString(key, "{}")); } catch (Throwable t) { return new JSONObject(); }
    }

    private static JSONArray readArr(SharedPreferences p, String key) {
        try { return new JSONArray(p.getString(key, "[]")); } catch (Throwable t) { return new JSONArray(); }
    }
}
