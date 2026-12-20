package uk.localresearch.oneuimodule2;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Gemini Interactions REST schema and safe error classifier.
 *
 * Verified against official Google Gemini API docs:
 * - Model: gemini-omni-1.2-flash (GA; Paid Tier only)
 * - Endpoint: POST https://generativelanguage.googleapis.com/v1beta/interactions
 * - Responses use the canonical steps[] schema with inline base64 data or a Google Files API uri.
 * - Pending jobs (in_progress/requires_action) are polled via GET /v1beta/interactions/{id}.
 *
 * Keep provider requests independent of Samsung and Gallery. Never include raw server
 * error messages, prompts, media, or API keys in returned user messages.
 */
final class VideoRequest {
    static final String MODEL = "gemini-omni-1.2-flash";
    static final String ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/interactions";
    static final String FILES_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/files/";
    static final int MAX_PROMPT = 1200;
    static final int MAX_RESPONSE = 32 * 1024 * 1024;
    static final long MAX_VIDEO_BYTES = 64L * 1024L * 1024L;
    static final int MAX_ERROR_SNIPPET = 8 * 1024;

    private static final String API_HOST = "generativelanguage.googleapis.com";
    private static final Pattern INTERACTION_ID = Pattern.compile("^[A-Za-z0-9._-]{1,128}$");
    private static final Pattern FILE_ID = Pattern.compile("^[A-Za-z0-9_-]{1,128}$");

    enum Stage {
        PREPARE,
        REQUEST,
        RESPONSE,
        POLLING,
        DOWNLOAD,
        DECODE,
        VALIDATE,
        SAVE
    }

    enum Outcome {
        INLINE_VIDEO,
        FILE_URI,
        PENDING,
        INVALID_KEY,
        UNAVAILABLE_MODEL,
        QUOTA,
        INVALID_SCHEMA,
        BLOCKED,
        MALFORMED_RESPONSE,
        TIMEOUT,
        OVERSIZED,
        FAILED_SAVE,
        SERVER_ERROR,
        NETWORK_ERROR
    }

    static final class ParsedResponse {
        final Outcome outcome;
        final Stage stage;
        final String videoBase64;
        final String fileId;
        final String interactionId;
        final String userMessage;

        ParsedResponse(Outcome outcome, Stage stage, String videoBase64,
                       String fileId, String interactionId, String userMessage) {
            this.outcome = outcome;
            this.stage = stage;
            this.videoBase64 = videoBase64;
            this.fileId = fileId;
            this.interactionId = interactionId;
            this.userMessage = userMessage;
        }
    }

    private VideoRequest() {}

    static JSONObject body(String prompt, String jpeg, boolean portrait) throws Exception {
        if (prompt == null || prompt.trim().isEmpty() || prompt.length() > MAX_PROMPT) {
            throw new IllegalArgumentException("Enter a description");
        }
        JSONArray parts = new JSONArray();
        if (jpeg != null) {
            if (jpeg.isEmpty() || jpeg.length() > 4 * 1024 * 1024) {
                throw new IllegalArgumentException("Choose a smaller image");
            }
            parts.put(new JSONObject().put("type", "image").put("data", jpeg).put("mime_type", "image/jpeg"));
        }
        parts.put(new JSONObject().put("type", "text").put("text", prompt.trim()));
        return new JSONObject().put("model", MODEL).put("store", false).put("input", parts)
                .put("response_format", new JSONObject().put("type", "video")
                        .put("duration", "5s").put("aspect_ratio", portrait ? "9:16" : "16:9"));
    }

    static String validInteractionId(String id) {
        if (id == null) return null;
        String trimmed = id.trim();
        if (trimmed.contains("..") || !INTERACTION_ID.matcher(trimmed).matches()) return null;
        return trimmed;
    }

    static String interactionUrl(String id) {
        String valid = validInteractionId(id);
        return valid == null ? null : ENDPOINT + "/" + valid;
    }

    static String validFileId(String fileId) {
        if (fileId == null) return null;
        String trimmed = fileId.trim();
        if (trimmed.contains("..") || !FILE_ID.matcher(trimmed).matches()) return null;
        return trimmed;
    }

    static String fileMetadataUrl(String fileId) {
        String valid = validFileId(fileId);
        return valid == null ? null : FILES_ENDPOINT + valid;
    }

    static String fileDownloadUrl(String fileId) {
        String valid = validFileId(fileId);
        return valid == null ? null : FILES_ENDPOINT + valid + ":download?alt=media";
    }

    static String parseFileId(String uri) {
        if (uri == null) return null;
        String trimmed = uri.trim();
        if (trimmed.isEmpty() || trimmed.contains("..") || trimmed.contains("@")) return null;
        if (trimmed.startsWith("files/")) {
            return validFileId(trimmed.substring("files/".length()));
        }
        if (!trimmed.startsWith("https://")) return null;
        try {
            URI parsed = new URI(trimmed);
            if (!"https".equalsIgnoreCase(parsed.getScheme()) || parsed.getRawUserInfo() != null) return null;
            int port = parsed.getPort();
            if (port != -1 && port != 443) return null;
            String host = parsed.getHost();
            if (host == null || !API_HOST.equals(host.toLowerCase(Locale.US))) return null;
            if (parsed.getRawFragment() != null) return null;
            String query = parsed.getRawQuery();
            if (query != null && !"alt=media".equals(query)) return null;
            String path = parsed.getRawPath();
            String prefix = "/v1beta/files/";
            if (path == null || !path.startsWith(prefix)) return null;
            String tail = path.substring(prefix.length());
            if (tail.endsWith(":download")) {
                tail = tail.substring(0, tail.length() - ":download".length());
            } else if (query != null) {
                return null;
            }
            return validFileId(tail);
        } catch (Exception invalid) {
            return null;
        }
    }

    static boolean isSafeDownloadRedirect(String location) {
        if (location == null || location.trim().isEmpty()) return false;
        try {
            URI parsed = new URI(location.trim());
            if (!"https".equalsIgnoreCase(parsed.getScheme()) || parsed.getRawUserInfo() != null) return false;
            int port = parsed.getPort();
            if (port != -1 && port != 443) return false;
            String host = parsed.getHost();
            if (host == null) return false;
            String lower = host.toLowerCase(Locale.US);
            return API_HOST.equals(lower)
                    || lower.endsWith(".googleapis.com")
                    || lower.endsWith(".googleusercontent.com");
        } catch (Exception invalid) {
            return false;
        }
    }

    static boolean shouldSendApiKey(String url) {
        if (url == null || url.trim().isEmpty()) return false;
        try {
            URI parsed = new URI(url.trim());
            if (!"https".equalsIgnoreCase(parsed.getScheme()) || parsed.getRawUserInfo() != null) return false;
            int port = parsed.getPort();
            if (port != -1 && port != 443) return false;
            String host = parsed.getHost();
            return host != null && API_HOST.equals(host.toLowerCase(Locale.US));
        } catch (Exception invalid) {
            return false;
        }
    }

    private static boolean isBlockedToken(String token) {
        if (token == null) return false;
        String lower = token.trim().toLowerCase(Locale.US);
        return "safety".equals(lower)
                || "jailbreak".equals(lower)
                || "prohibited_content".equals(lower)
                || "blocklist".equals(lower)
                || "content_filter".equals(lower)
                || "blocked".equals(lower);
    }

    private static boolean isInvalidKeyToken(String token) {
        if (token == null) return false;
        String lower = token.trim().toLowerCase(Locale.US);
        return "api_key_invalid".equals(lower)
                || "unauthenticated".equals(lower)
                || "invalid_api_key".equals(lower);
    }

    private static boolean isQuotaToken(String token) {
        if (token == null) return false;
        String lower = token.trim().toLowerCase(Locale.US);
        return "resource_exhausted".equals(lower)
                || "rate_limit_exceeded".equals(lower)
                || "quota_exceeded".equals(lower);
    }

    private static boolean isNotFoundToken(String token) {
        if (token == null) return false;
        String lower = token.trim().toLowerCase(Locale.US);
        return "not_found".equals(lower) || "model_not_found".equals(lower);
    }

    private static boolean isPermissionToken(String token) {
        if (token == null) return false;
        String lower = token.trim().toLowerCase(Locale.US);
        return "permission_denied".equals(lower) || "billing_disabled".equals(lower);
    }

    private static boolean isInvalidSchemaToken(String token) {
        if (token == null) return false;
        String lower = token.trim().toLowerCase(Locale.US);
        return "invalid_argument".equals(lower) || "invalid_request".equals(lower);
    }

    private static final class ErrorSignals {
        boolean blocked;
        boolean invalidKey;
        boolean quota;
        boolean notFound;
        boolean permission;
        boolean invalidSchema;

        void absorbToken(String token) {
            if (isBlockedToken(token)) blocked = true;
            if (isInvalidKeyToken(token)) invalidKey = true;
            if (isQuotaToken(token)) quota = true;
            if (isNotFoundToken(token)) notFound = true;
            if (isPermissionToken(token)) permission = true;
            if (isInvalidSchemaToken(token)) invalidSchema = true;
        }

        void absorbObject(JSONObject obj) {
            if (obj == null) return;
            Object codeObj = obj.opt("code");
            if (codeObj instanceof String) absorbToken((String) codeObj);
            if (obj.opt("status") instanceof String) absorbToken(obj.optString("status"));
            if (obj.opt("reason") instanceof String) absorbToken(obj.optString("reason"));
            // Check message strictly as a boolean signal; never surface raw message text.
            if (obj.opt("message") instanceof String) {
                String lower = obj.optString("message").toLowerCase(Locale.US);
                if (lower.contains("api_key_invalid") || lower.contains("api key not valid")) {
                    invalidKey = true;
                }
            }
            JSONArray details = obj.optJSONArray("details");
            if (details != null) {
                for (int i = 0; i < details.length(); i++) {
                    JSONObject detail = details.optJSONObject(i);
                    if (detail != null && detail.opt("reason") instanceof String) {
                        absorbToken(detail.optString("reason"));
                    }
                }
            }
        }
    }

    private static ErrorSignals extractSignals(String rawBody) {
        ErrorSignals signals = new ErrorSignals();
        if (rawBody == null) return signals;
        String trimmed = rawBody.trim();
        if (!trimmed.startsWith("{")) return signals;
        try {
            JSONObject root = new JSONObject(trimmed);
            Object err = root.opt("error");
            if (err instanceof JSONObject) {
                signals.absorbObject((JSONObject) err);
            } else if (err instanceof String) {
                signals.absorbToken((String) err);
            }
            JSONArray errors = root.optJSONArray("errors");
            if (errors != null) {
                for (int i = 0; i < errors.length(); i++) {
                    Object entry = errors.opt(i);
                    if (entry instanceof JSONObject) signals.absorbObject((JSONObject) entry);
                    else if (entry instanceof String) signals.absorbToken((String) entry);
                }
            }
        } catch (JSONException ignored) {
            // Non-JSON or truncated error payload; fall back to HTTP status only.
        }
        return signals;
    }

    static ParsedResponse classifyHttpError(int httpCode, String rawBody) {
        ErrorSignals s = extractSignals(rawBody);
        if (s.blocked) {
            return new ParsedResponse(Outcome.BLOCKED, Stage.REQUEST, null, null, null,
                    "Request blocked by Google content rules. Edit the description or photo before trying again.");
        }
        if (httpCode == 401 || s.invalidKey) {
            return new ParsedResponse(Outcome.INVALID_KEY, Stage.REQUEST, null, null, null,
                    "Request failed (invalid key): Check your Gemini API key under My Collection.");
        }
        if (httpCode == 429 || s.quota) {
            return new ParsedResponse(Outcome.QUOTA, Stage.REQUEST, null, null, null,
                    "Request failed (quota): Google\u2019s usage limit was reached. Check your project quota and billing.");
        }
        if (httpCode == 404 || s.notFound) {
            return new ParsedResponse(Outcome.UNAVAILABLE_MODEL, Stage.REQUEST, null, null, null,
                    "Request failed (model unavailable): Gemini Omni Flash is unavailable for this key or project.");
        }
        if (httpCode == 403 || s.permission) {
            return new ParsedResponse(Outcome.UNAVAILABLE_MODEL, Stage.REQUEST, null, null, null,
                    "Request failed (access denied): Check project billing and Gemini Omni Flash access (paid tier required).");
        }
        if (httpCode == 400 || s.invalidSchema) {
            return new ParsedResponse(Outcome.INVALID_SCHEMA, Stage.REQUEST, null, null, null,
                    "Request rejected (invalid schema): Check the prompt, photo size, and aspect ratio.");
        }
        return new ParsedResponse(Outcome.SERVER_ERROR, Stage.REQUEST, null, null, null,
                "Request failed (HTTP " + httpCode + "): Check Google API usage before retrying.");
    }

    static ParsedResponse parseResponse(String rawJson) {
        if (rawJson == null || rawJson.trim().isEmpty()) {
            return new ParsedResponse(Outcome.MALFORMED_RESPONSE, Stage.RESPONSE, null, null, null,
                    "Response failed (malformed): Google returned an empty response.");
        }
        try {
            return parseResponse(new JSONObject(rawJson));
        } catch (JSONException invalid) {
            return new ParsedResponse(Outcome.MALFORMED_RESPONSE, Stage.RESPONSE, null, null, null,
                    "Response failed (malformed): Google returned unreadable data.");
        }
    }

    static ParsedResponse parseResponse(JSONObject response) {
        if (response == null) {
            return new ParsedResponse(Outcome.MALFORMED_RESPONSE, Stage.RESPONSE, null, null, null,
                    "Response failed (malformed): Google returned unreadable data.");
        }
        String interactionId = validInteractionId(response.optString("id", null));

        if (response.has("error") && !response.isNull("error")) {
            ErrorSignals errSignals = new ErrorSignals();
            Object err = response.opt("error");
            if (err instanceof JSONObject) errSignals.absorbObject((JSONObject) err);
            else if (err instanceof String) errSignals.absorbToken((String) err);
            if (errSignals.blocked) {
                return new ParsedResponse(Outcome.BLOCKED, Stage.RESPONSE, null, null, interactionId,
                        "Request blocked by Google content rules. Edit the description or photo before trying again.");
            }
            return new ParsedResponse(Outcome.SERVER_ERROR, Stage.RESPONSE, null, null, interactionId,
                    "Generation failed at Google. Check your API usage before retrying.");
        }

        JSONArray errors = response.optJSONArray("errors");
        if (errors != null && errors.length() > 0) {
            ErrorSignals errSignals = new ErrorSignals();
            for (int i = 0; i < errors.length(); i++) {
                Object entry = errors.opt(i);
                if (entry instanceof JSONObject) errSignals.absorbObject((JSONObject) entry);
                else if (entry instanceof String) errSignals.absorbToken((String) entry);
            }
            if (errSignals.blocked) {
                return new ParsedResponse(Outcome.BLOCKED, Stage.RESPONSE, null, null, interactionId,
                        "Request blocked by Google content rules. Edit the description or photo before trying again.");
            }
            String st = response.optString("status", "failed");
            if ("failed".equals(st) || "cancelled".equals(st)) {
                return new ParsedResponse(Outcome.SERVER_ERROR, Stage.RESPONSE, null, null, interactionId,
                        "Generation failed at Google. Check your API usage before retrying.");
            }
        }

        String status = response.optString("status", "completed");
        if ("in_progress".equals(status) || "requires_action".equals(status) || "incomplete".equals(status)) {
            if (interactionId == null) {
                return new ParsedResponse(Outcome.PENDING, Stage.POLLING, null, null, null,
                        "Generation pending with no job ID. Check Google API usage before retrying.");
            }
            return new ParsedResponse(Outcome.PENDING, Stage.POLLING, null, null, interactionId,
                    "Generation still pending at Google. Tap Check pending video later \u2014 no new request will be sent.");
        }
        if ("failed".equals(status) || "cancelled".equals(status)) {
            return new ParsedResponse(Outcome.SERVER_ERROR, Stage.RESPONSE, null, null, interactionId,
                    "Generation failed at Google. Check your API usage before retrying.");
        }
        if (!"completed".equals(status)) {
            return new ParsedResponse(Outcome.MALFORMED_RESPONSE, Stage.RESPONSE, null, null, interactionId,
                    "Response failed (unexpected status): Check your API usage before retrying.");
        }

        JSONArray steps = response.optJSONArray("steps");
        if (steps == null) {
            return new ParsedResponse(Outcome.MALFORMED_RESPONSE, Stage.RESPONSE, null, null, interactionId,
                    "Response failed (malformed): Missing output steps from Google.");
        }

        for (int i = steps.length() - 1; i >= 0; i--) {
            JSONObject step = steps.optJSONObject(i);
            if (step == null || !"model_output".equals(step.optString("type"))) continue;
            if (step.has("error") && !step.isNull("error")) {
                ErrorSignals stepSignals = new ErrorSignals();
                Object err = step.opt("error");
                if (err instanceof JSONObject) stepSignals.absorbObject((JSONObject) err);
                else if (err instanceof String) stepSignals.absorbToken((String) err);
                if (stepSignals.blocked) {
                    return new ParsedResponse(Outcome.BLOCKED, Stage.RESPONSE, null, null, interactionId,
                            "Request blocked by Google content rules. Edit the description or photo before trying again.");
                }
                return new ParsedResponse(Outcome.SERVER_ERROR, Stage.RESPONSE, null, null, interactionId,
                        "Generation failed at Google. Check your API usage before retrying.");
            }
            JSONArray content = step.optJSONArray("content");
            if (content == null) continue;
            for (int j = 0; j < content.length(); j++) {
                JSONObject part = content.optJSONObject(j);
                if (part == null || !"video".equals(part.optString("type"))) continue;
                String mime = part.optString("mime_type", "").trim().toLowerCase(Locale.US);
                if (!mime.isEmpty() && !"video/mp4".equals(mime) && !mime.startsWith("video/mp4;")) continue;
                if (part.opt("data") instanceof String && !part.optString("data").isEmpty()) {
                    return new ParsedResponse(Outcome.INLINE_VIDEO, Stage.RESPONSE,
                            part.optString("data"), null, interactionId, null);
                }
                if (part.opt("uri") instanceof String && !part.optString("uri").isEmpty()) {
                    String fid = parseFileId(part.optString("uri"));
                    if (fid != null) {
                        return new ParsedResponse(Outcome.FILE_URI, Stage.RESPONSE,
                                null, fid, interactionId, null);
                    }
                    return new ParsedResponse(Outcome.MALFORMED_RESPONSE, Stage.RESPONSE, null, null, interactionId,
                            "Response failed (invalid media link): Untrusted or malformed video link.");
                }
            }
        }
        return new ParsedResponse(Outcome.MALFORMED_RESPONSE, Stage.RESPONSE, null, null, interactionId,
                "Response failed (no video): Google completed the request without returning a video.");
    }

    static String parseFileState(String rawJson) {
        if (rawJson == null || rawJson.trim().isEmpty()) return null;
        try {
            JSONObject root = new JSONObject(rawJson);
            String state = root.optString("state", "");
            if (state.isEmpty()) {
                JSONObject nested = root.optJSONObject("file");
                if (nested != null) state = nested.optString("state", "");
            }
            String upper = state.trim().toUpperCase(Locale.US);
            if ("ACTIVE".equals(upper) || "PROCESSING".equals(upper) || "FAILED".equals(upper)) {
                return upper;
            }
            return null;
        } catch (JSONException invalid) {
            return null;
        }
    }

    static String video(JSONObject response) {
        ParsedResponse parsed = parseResponse(response);
        return parsed.outcome == Outcome.INLINE_VIDEO ? parsed.videoBase64 : null;
    }

    static String failure(int code) {
        return classifyHttpError(code, null).userMessage;
    }
}
