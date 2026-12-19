package uk.localresearch.oneuimodule2;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;

/** One explicit request from the unlocked app. Never read the clipboard or Samsung app data. */
final class ManualPrompt {
    private ManualPrompt() {}

    static String endpoint(String provider, String model) {
        if (model == null || !model.matches("[A-Za-z0-9._-]{1,128}")) return null;
        if ("gemini".equals(provider)) return "https://generativelanguage.googleapis.com/v1beta/models/"
                + model + ":generateContent";
        if ("claude".equals(provider)) return "https://api.anthropic.com/v1/messages";
        if ("openai".equals(provider)) return "https://api.openai.com/v1/responses";
        return null;
    }

    static String parse(String provider, String body) throws Exception {
        JSONObject root = new JSONObject(body);
        if ("gemini".equals(provider)) {
            JSONArray parts = root.getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts");
            return text(parts);
        }
        if ("claude".equals(provider)) return text(root.getJSONArray("content"));
        JSONArray items = root.getJSONArray("output");
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.getJSONObject(i);
            if ("message".equals(item.optString("type"))) return text(item.getJSONArray("content"));
        }
        return "";
    }

    private static String text(JSONArray parts) throws Exception {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < parts.length(); i++) {
            JSONObject part = parts.getJSONObject(i);
            if (!part.optBoolean("thought", false)) result.append(part.optString("text", ""));
        }
        return result.toString().trim();
    }

    static String generate(String provider, String model, String key, String prompt) {
        String dest = endpoint(provider, model);
        if (dest == null || key == null || key.trim().isEmpty()) return "Select a model and save its API key.";
        HttpURLConnection conn = null;
        try {
            JSONObject body = new JSONObject();
            conn = (HttpURLConnection) new URL(dest).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setUseCaches(false);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(60000);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            if ("gemini".equals(provider)) {
                conn.setRequestProperty("x-goog-api-key", key.trim());
                JSONArray parts = new JSONArray().put(new JSONObject().put("text", prompt));
                body.put("contents", new JSONArray().put(new JSONObject().put("parts", parts)));
                body.put("generationConfig", new JSONObject().put("maxOutputTokens", 2048));
            } else if ("claude".equals(provider)) {
                conn.setRequestProperty("x-api-key", key.trim());
                conn.setRequestProperty("anthropic-version", "2023-06-01");
                body.put("model", model).put("max_tokens", 1200).put("messages",
                        new JSONArray().put(new JSONObject().put("role", "user").put("content", prompt)));
            } else {
                conn.setRequestProperty("Authorization", "Bearer " + key.trim());
                body.put("model", model).put("input", prompt).put("store", false).put("max_output_tokens", 2048);
            }
            try (OutputStream out = conn.getOutputStream()) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            if (code == 401 || code == 403) return "Access denied. Check this provider’s API key and project permissions.";
            if (code == 429) return "Quota or rate limit reached. Check the project’s billing and limits.";
            if (code == 404) return "Model unavailable. Select another model and retry.";
            if (code / 100 != 2) return "Generation failed (HTTP " + code + "). Check the model and key.";
            try (InputStream in = conn.getInputStream()) {
                java.io.BufferedReader reader = new java.io.BufferedReader(
                        new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
                StringBuilder json = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    if (json.length() + line.length() > 1024 * 1024) return "Response too large.";
                    json.append(line);
                }
                String result = parse(provider, json.toString());
                return result.isEmpty() ? "No text returned." : result;
            }
        } catch (Exception ex) {
            return "Could not complete the request. Check your network and model settings.";
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
