package uk.localresearch.oneuimodule2;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * HTTP client for the optional Gemini generateContent fallback.
 * Uses only a user-supplied key stored on the phone. Never logs the key or prompt text.
 */
final class GeminiFallbackClient {
    private GeminiFallbackClient() {}

    static final String HOST = "https://generativelanguage.googleapis.com/v1beta/models/";
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 25_000;

    static final class Result {
        final boolean ok;
        final String text;
        final String message;

        Result(boolean ok, String text, String message) {
            this.ok = ok;
            this.text = text == null ? "" : text;
            this.message = message == null ? "" : message;
        }
    }

    static String endpoint(String model) {
        String clean = GeminiAuthStore.normalizeModel(model);
        if (clean == null || !clean.matches("[A-Za-z0-9._-]{1,128}")) return null;
        return HOST + clean + ":generateContent";
    }

    static String missingKeyMessage() {
        return "Save a Gemini API key in Smart Replies first. OneUi Pro never ships a key.";
    }

    static String classifyHttp(int code) {
        switch (code) {
            case 400: return "Gemini rejected this request. Check the model and API key.";
            case 401:
            case 403: return "Check your Gemini API key and model permissions.";
            case 404: return "That Gemini model is unavailable for this project.";
            case 429: return "Gemini reached a usage limit. Check your Google project quota.";
            default: return "Gemini could not complete the request (HTTP " + code + ").";
        }
    }

    /** Pure-Java JSON builder for generateContent. */
    static String buildPayload(String system, String prompt) {
        try {
            JSONObject body = new JSONObject();
            String user = prompt == null ? "" : prompt;
            if (system != null && !system.trim().isEmpty()) {
                JSONArray sysParts = new JSONArray().put(new JSONObject().put("text", system.trim()));
                body.put("systemInstruction", new JSONObject().put("parts", sysParts));
            }
            JSONArray parts = new JSONArray().put(new JSONObject().put("text", user));
            body.put("contents", new JSONArray().put(new JSONObject().put("parts", parts)));
            body.put("generationConfig", new JSONObject().put("maxOutputTokens", 2048));
            return body.toString();
        } catch (Throwable ignored) {
            return "{}";
        }
    }

    /** Pure-Java extractor that skips thought parts. */
    static String extractText(String rawBody) {
        if (rawBody == null || rawBody.trim().isEmpty()) return "";
        try {
            JSONObject root = new JSONObject(rawBody.trim());
            if (root.has("error")) return "";
            JSONArray candidates = root.optJSONArray("candidates");
            if (candidates == null || candidates.length() == 0) return "";
            JSONObject first = candidates.optJSONObject(0);
            if (first == null) return "";
            JSONObject content = first.optJSONObject("content");
            JSONArray parts = content == null ? null : content.optJSONArray("parts");
            if (parts == null) return "";
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) {
                JSONObject part = parts.optJSONObject(i);
                if (part == null || part.optBoolean("thought", false)) continue;
                sb.append(part.optString("text", ""));
            }
            return sb.toString().trim();
        } catch (Throwable ignored) {
            return "";
        }
    }

    static String redactSensitive(String s) {
        if (s == null) return "";
        String clean = s.replaceAll("AIza[A-Za-z0-9_-]{8,}", "AIza***")
                .replaceAll("AQ\\.[A-Za-z0-9_-]{8,}", "AQ.***")
                .replaceAll("sk-[A-Za-z0-9_-]{8,}", "sk-***");
        return clean.length() > 260 ? clean.substring(0, 260) : clean;
    }

    static Result generateText(Context ctx, String system, String prompt) {
        if (ctx == null) return new Result(false, "", "Gemini runtime unavailable.");
        String key = GeminiAuthStore.getApiKey(ctx);
        if (key.isEmpty()) return new Result(false, "", missingKeyMessage());
        return postGenerate(key, GeminiAuthStore.getModel(ctx), system, prompt);
    }

    static Result testConnection(Context ctx) {
        if (ctx == null) return new Result(false, "", "Gemini runtime unavailable.");
        String key = GeminiAuthStore.getApiKey(ctx);
        if (key.isEmpty()) return new Result(false, "", missingKeyMessage());
        String model = GeminiAuthStore.getModel(ctx);
        HttpURLConnection conn = null;
        try {
            String url = HOST + model;
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setUseCaches(false);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("x-goog-api-key", key);
            conn.setRequestProperty("User-Agent", "FeaturesUnlocker/4.8.18");
            int code = conn.getResponseCode();
            if (code >= 200 && code < 300) {
                GeminiAuthStore.setLastStatus(ctx, "Verified OK (" + model + ")");
                return new Result(true, "", "Connected cleanly using "
                        + GeminiAuthStore.activeCredentialLabel(ctx) + " (model: " + model + ").");
            }
            String msg = classifyHttp(code);
            GeminiAuthStore.setLastStatus(ctx, "Check failed (HTTP " + code + ")");
            return new Result(false, "", msg);
        } catch (Throwable t) {
            GeminiAuthStore.setLastStatus(ctx, "Check error");
            return new Result(false, "", redactSensitive(t.getClass().getSimpleName()));
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static Result postGenerate(String apiKey, String model, String system, String prompt) {
        String dest = endpoint(model);
        if (dest == null) return new Result(false, "", "Select a valid Gemini model ID.");
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(dest).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setDoOutput(true);
            conn.setUseCaches(false);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("x-goog-api-key", apiKey);
            conn.setRequestProperty("User-Agent", "FeaturesUnlocker/4.8.18");
            byte[] bytes = buildPayload(system, prompt).getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bytes);
            }
            int code = conn.getResponseCode();
            String respBody = readStream(code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream());
            if (code >= 200 && code < 300) {
                String text = extractText(respBody);
                if (text.isEmpty()) {
                    return new Result(false, "", "Empty text in Gemini response.");
                }
                return new Result(true, text, "ok");
            }
            return new Result(false, "", classifyHttp(code));
        } catch (Throwable t) {
            return new Result(false, "", redactSensitive(t.getClass().getSimpleName()));
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String readStream(InputStream is) {
        if (is == null) return "";
        try (InputStream in = is; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            int total = 0;
            while ((n = in.read(buf)) > 0 && total < 524_288) {
                out.write(buf, 0, n);
                total += n;
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return "";
        }
    }
}
