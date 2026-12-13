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
import java.util.Locale;

/**
 * HTTP client for optional ChatGPT / OpenAI Responses API fallback (`/v1/responses`).
 * Never logs raw prompt content or Bearer credentials.
 */
final class ChatGptFallbackClient {
    private ChatGptFallbackClient() {}

    static final String RESPONSES_ENDPOINT = "https://api.openai.com/v1/responses";
    static final String MODELS_ENDPOINT = "https://api.openai.com/v1/models";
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

    /** Pure-Java JSON builder for `/v1/responses` (`store=false`, `stream=true` required for OAuth tokens). */
    static String buildResponsesPayload(String model, String system, String prompt) {
        try {
            JSONObject obj = new JSONObject();
            obj.put("model", ChatGptAuthStore.normalizeModel(model));
            if (system != null && !system.trim().isEmpty()) {
                obj.put("instructions", system);
            }
            obj.put("input", prompt == null ? "" : prompt);
            obj.put("store", false);
            obj.put("stream", true);
            return obj.toString();
        } catch (Throwable ignored) {
            return "{}";
        }
    }

    /** Pure-Java extractor supporting both SSE `text/event-stream` deltas and non-stream JSON `/v1/responses`. */
    static String extractTextFromResponsesBody(String rawBody) {
        if (rawBody == null || rawBody.trim().isEmpty()) return "";
        String trimmed = rawBody.trim();
        if (trimmed.startsWith("{")) {
            return extractFromSingleResponseJson(trimmed);
        }
        StringBuilder deltas = new StringBuilder();
        String completedFallback = "";
        String[] lines = trimmed.split("\\r?\\n");
        for (String line : lines) {
            if (line == null) continue;
            String s = line.trim();
            if (!s.startsWith("data:")) continue;
            String data = s.substring(5).trim();
            if (data.isEmpty() || "[DONE]".equals(data)) continue;
            try {
                JSONObject ev = new JSONObject(data);
                String type = ev.optString("type", "");
                if ("response.output_text.delta".equals(type)) {
                    deltas.append(ev.optString("delta", ""));
                } else if ("response.output_text.done".equals(type) && deltas.length() == 0) {
                    String t = ev.optString("text", "");
                    if (!t.isEmpty()) completedFallback = t;
                } else if ("response.completed".equals(type) && deltas.length() == 0) {
                    JSONObject resp = ev.optJSONObject("response");
                    if (resp != null) {
                        String fromResp = extractFromResponseObject(resp);
                        if (!fromResp.isEmpty()) completedFallback = fromResp;
                    }
                } else if (deltas.length() == 0 && ev.has("output_text")) {
                    String direct = ev.optString("output_text", "");
                    if (!direct.isEmpty()) completedFallback = direct;
                }
            } catch (Throwable ignored) {}
        }
        String out = deltas.length() > 0 ? deltas.toString().trim() : completedFallback.trim();
        return out;
    }

    private static String extractFromSingleResponseJson(String jsonText) {
        try {
            return extractFromResponseObject(new JSONObject(jsonText)).trim();
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static String extractFromResponseObject(JSONObject resp) {
        if (resp == null) return "";
        String top = resp.optString("output_text", "").trim();
        if (!top.isEmpty()) return top;
        JSONArray output = resp.optJSONArray("output");
        if (output == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < output.length(); i++) {
            JSONObject item = output.optJSONObject(i);
            if (item == null) continue;
            JSONArray content = item.optJSONArray("content");
            if (content == null) continue;
            for (int j = 0; j < content.length(); j++) {
                JSONObject part = content.optJSONObject(j);
                if (part == null) continue;
                String txt = part.optString("text", "");
                if (!txt.isEmpty()) sb.append(txt);
            }
        }
        return sb.toString();
    }

    static String redactSensitive(String s) {
        if (s == null) return "";
        String clean = s.replaceAll("sk-[A-Za-z0-9_-]{8,}", "sk-***")
                .replaceAll("eyJ[A-Za-z0-9_=-]+\\.[A-Za-z0-9_=-]+(\\.[A-Za-z0-9_=-]+)?", "jwt-***");
        return clean.length() > 260 ? clean.substring(0, 260) : clean;
    }

    /** Resolves an active Bearer token (respecting selected auth mode, refreshing OAuth tokens when due). */
    static String resolveBearerToken(Context ctx) {
        if (ctx == null) return "";
        String mode = ChatGptAuthStore.getAuthMode(ctx);
        if (ChatGptAuthStore.MODE_API_KEY.equals(mode)) {
            String key = ChatGptAuthStore.getApiKey(ctx);
            if (!key.isEmpty()) return key;
        }
        if (ChatGptAuthStore.hasOAuthSession(ctx)) {
            ChatGptOAuthHelper.refreshIfNeeded(ctx);
            String tok = ChatGptAuthStore.getOAuthAccessToken(ctx);
            if (!tok.isEmpty()) return tok;
        }
        return ChatGptAuthStore.getApiKey(ctx);
    }

    static Result generateText(Context ctx, String system, String prompt) {
        String token = resolveBearerToken(ctx);
        if (token.isEmpty()) {
            return new Result(false, "", "No active ChatGPT session or OpenAI API key.");
        }
        String model = ChatGptAuthStore.getModel(ctx);
        String body = buildResponsesPayload(model, system, prompt);
        Result r = postResponses(token, body);
        if (!r.ok && r.message.contains("HTTP 401") && ChatGptAuthStore.hasOAuthSession(ctx)
                && ChatGptAuthStore.MODE_OAUTH.equals(ChatGptAuthStore.getAuthMode(ctx))) {
            ChatGptOAuthHelper.refreshIfNeeded(ctx);
            String refreshed = ChatGptAuthStore.getOAuthAccessToken(ctx);
            if (!refreshed.isEmpty() && !refreshed.equals(token)) {
                r = postResponses(refreshed, body);
            }
        }
        return r;
    }

    static Result testConnection(Context ctx) {
        String token = resolveBearerToken(ctx);
        if (token.isEmpty()) {
            return new Result(false, "", "Sign in with your ChatGPT account or save an API key first.");
        }
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(MODELS_ENDPOINT).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("Authorization", "Bearer " + token);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "FeaturesUnlocker/4.3.0");
            int code = conn.getResponseCode();
            if (code >= 200 && code < 300) {
                ChatGptAuthStore.setLastStatus(ctx, "Verified OK (" + ChatGptAuthStore.getModel(ctx) + ")");
                return new Result(true, "", "Connected cleanly using " + ChatGptAuthStore.activeCredentialLabel(ctx)
                        + " (model: " + ChatGptAuthStore.getModel(ctx) + ").");
            }
            if (code == 403 || code == 404) {
                Result ping = postResponses(token,
                        buildResponsesPayload(ChatGptAuthStore.getModel(ctx), "", "Reply with one word: OK"));
                if (ping.ok) {
                    ChatGptAuthStore.setLastStatus(ctx, "Verified OK (" + ChatGptAuthStore.getModel(ctx) + ")");
                    return new Result(true, ping.text, "Connected cleanly via /v1/responses (model: "
                            + ChatGptAuthStore.getModel(ctx) + ").");
                }
                return ping;
            }
            String errBody = redactSensitive(readStream(conn.getErrorStream()));
            String msg = "HTTP " + code + (errBody.isEmpty() ? "" : ": " + extractApiError(errBody));
            ChatGptAuthStore.setLastStatus(ctx, "Check failed (HTTP " + code + ")");
            return new Result(false, "", msg);
        } catch (Throwable t) {
            String msg = redactSensitive(t.getClass().getSimpleName()
                    + (t.getMessage() == null ? "" : ": " + t.getMessage()));
            ChatGptAuthStore.setLastStatus(ctx, "Check error");
            return new Result(false, "", msg);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static Result postResponses(String bearerToken, String jsonBody) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(RESPONSES_ENDPOINT).openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setDoOutput(true);
            conn.setRequestProperty("Authorization", "Bearer " + bearerToken);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "text/event-stream, application/json");
            conn.setRequestProperty("User-Agent", "FeaturesUnlocker/4.3.0");
            byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bytes);
            }
            int code = conn.getResponseCode();
            String respBody = readStream(code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream());
            if (code >= 200 && code < 300) {
                String text = extractTextFromResponsesBody(respBody);
                if (text.isEmpty()) {
                    return new Result(false, "", "Empty text in ChatGPT response.");
                }
                return new Result(true, text, "ok");
            }
            return new Result(false, "", "HTTP " + code + ": " + redactSensitive(extractApiError(respBody)));
        } catch (Throwable t) {
            return new Result(false, "", redactSensitive(t.getClass().getSimpleName()
                    + (t.getMessage() == null ? "" : ": " + t.getMessage())));
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String extractApiError(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "unknown error";
        try {
            JSONObject o = new JSONObject(raw.trim());
            JSONObject e = o.optJSONObject("error");
            if (e != null) {
                String m = e.optString("message", "").trim();
                if (!m.isEmpty()) return m;
            }
        } catch (Throwable ignored) {}
        String single = raw.replaceAll("\\s+", " ").trim();
        return single.length() > 160 ? single.substring(0, 160) : single;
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
