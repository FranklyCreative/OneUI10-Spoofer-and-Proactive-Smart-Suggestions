package uk.localresearch.oneuimodule2;

import java.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;

/** Only a selected, re-encoded image and a user-entered prompt are sent. */
final class GalleryImage {
    static final String MODEL = "gemini-2.5-flash-image";
    static final String URL = "https://generativelanguage.googleapis.com/v1beta/models/"+MODEL+":generateContent";
    static final int MAX_REPLY = 16 * 1024 * 1024;
    private GalleryImage() {}

    static boolean validPrompt(String text) {
        return text != null && !text.trim().isEmpty() && text.length() <= VideoRequest.MAX_PROMPT
                && !java.util.regex.Pattern.compile("(?:AIza|AQ\\.|sk-)[a-zA-Z0-9_-]{18,}").matcher(text).find();
    }

    static JSONObject request(String prompt, String jpeg) throws Exception {
        if (!validPrompt(prompt) || jpeg == null || jpeg.isEmpty() || jpeg.length() > 4 * 1024 * 1024)
            throw new IllegalArgumentException("Check the photo and description.");
        JSONObject inline = new JSONObject().put("mimeType","image/jpeg").put("data",jpeg);
        JSONArray parts = new JSONArray().put(new JSONObject().put("text",prompt.trim()))
                .put(new JSONObject().put("inlineData",inline));
        return new JSONObject().put("contents",new JSONArray().put(new JSONObject().put("parts",parts)))
                .put("generationConfig",new JSONObject().put("candidateCount",1)
                        .put("responseModalities",new JSONArray().put("IMAGE")));
    }

    static byte[] result(String json) throws Exception {
        if (json == null || json.length() > MAX_REPLY) return null;
        JSONObject root = new JSONObject(json);
        JSONArray candidates = root.optJSONArray("candidates");
        if (candidates == null || root.has("error")) return null;
        for (int i=0; i<candidates.length(); i++) {
            JSONObject item = candidates.optJSONObject(i);
            if (item == null || !"STOP".equals(item.optString("finishReason","STOP"))) continue;
            JSONObject content = item.optJSONObject("content");
            JSONArray parts = content == null ? null : content.optJSONArray("parts");
            if (parts == null) continue;
            for (int j=0; j<parts.length(); j++) {
                JSONObject part = parts.optJSONObject(j);
                if (part == null || part.optBoolean("thought",false)) continue;
                JSONObject image = part.optJSONObject("inlineData");
                if (image == null) image = part.optJSONObject("inline_data");
                if (image == null) continue;
                String type = image.optString("mimeType", image.optString("mime_type",""));
                if (!("image/png".equals(type) || "image/jpeg".equals(type) || "image/webp".equals(type))) continue;
                String data = image.optString("data","");
                if (!data.isEmpty()) {
                    try { return Base64.getDecoder().decode(data); }
                    catch (IllegalArgumentException invalid) { return null; }
                }
            }
        }
        return null;
    }

    static String problem(int code) {
        switch (code) {
            case 400: return "Gemini rejected this request. Check the photo, prompt and API key.";
            case 401: case 403: return "Check your Gemini key and image model permissions in OneUi Pro.";
            case 404: return "Gemini 2.5 Flash Image is unavailable for this project.";
            case 429: return "Gemini reached a usage limit. Check your Google project quota.";
            default: return "Google could not complete the edit (HTTP " + code + "). Check usage before trying again.";
        }
    }
}