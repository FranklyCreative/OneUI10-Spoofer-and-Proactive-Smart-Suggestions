package uk.localresearch.oneuimodule2;

import org.json.JSONArray;
import org.json.JSONObject;

/** Gemini Interactions REST schema. Keep provider requests independent of Samsung and Gallery. */
final class VideoRequest {
    static final String MODEL = "gemini-omni-1.2-flash";
    static final String ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/interactions";
    static final int MAX_PROMPT = 1200;
    static final int MAX_RESPONSE = 32 * 1024 * 1024;

    private VideoRequest() {}

    static JSONObject body(String prompt, String jpeg, boolean portrait) throws Exception {
        if (prompt == null || prompt.trim().isEmpty() || prompt.length() > MAX_PROMPT)
            throw new IllegalArgumentException("Enter a description");
        JSONArray parts = new JSONArray();
        if (jpeg != null) {
            if (jpeg.isEmpty() || jpeg.length() > 4 * 1024 * 1024)
                throw new IllegalArgumentException("Choose a smaller image");
            parts.put(new JSONObject().put("type","image").put("data",jpeg).put("mime_type","image/jpeg"));
        }
        parts.put(new JSONObject().put("type","text").put("text",prompt.trim()));
        return new JSONObject().put("model", MODEL).put("store",false).put("input",parts)
                .put("response_format",new JSONObject().put("type","video")
                        .put("duration","5s").put("aspect_ratio",portrait ? "9:16" : "16:9"));
    }

    static String video(JSONObject response) {
        if (response == null || response.has("error") && !response.isNull("error")
                || !"completed".equals(response.optString("status", "completed"))) return null;
        JSONArray steps = response.optJSONArray("steps");
        if (steps == null) return null;
        for (int i = steps.length() - 1; i >= 0; i--) {
            JSONObject step = steps.optJSONObject(i);
            if (step == null || !"model_output".equals(step.optString("type"))) continue;
            JSONArray content = step.optJSONArray("content");
            if (content == null) continue;
            for (int j = 0; j < content.length(); j++) {
                JSONObject part = content.optJSONObject(j);
                if (part != null && "video".equals(part.optString("type"))
                        && "video/mp4".equals(part.optString("mime_type"))
                        && part.opt("data") instanceof String && !part.optString("data").isEmpty())
                    return part.optString("data");
            }
        }
        return null;
    }

    static String failure(int code) {
        switch (code) {
            case 400: return "Google declined the input. Check your key, prompt and image.";
            case 401: case 403: return "Check the Gemini key, project billing and access to Gemini Omni Flash.";
            case 404: return "Gemini Omni Flash is unavailable for this project.";
            case 429: return "Google’s usage limit was reached. Check your project quota.";
            default: return "Google returned HTTP " + code + ". Check your account activity before retrying.";
        }
    }
}
