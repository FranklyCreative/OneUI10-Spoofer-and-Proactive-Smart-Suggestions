package uk.localresearch.oneuimodule2;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Minimal synthetic HTTPS connectivity checker for My Collections AI (Full edition only).
 *
 * Sends zero personal collection data: checks model metadata / models listing endpoint over HTTPS
 * with the user's configured provider credential, classifies real HTTP status codes honestly,
 * and never simulates successful connectivity.
 */
final class CollectionsAiClient {
    private CollectionsAiClient() {}

    enum TestState {
        NEED_KEY,
        NOT_TESTED,
        CONNECTING,
        VERIFIED,
        REJECTED,
        MODEL_UNAVAILABLE,
        QUOTA_REACHED,
        NETWORK_UNAVAILABLE,
        CONFIG_CHANGED
    }

    enum ConflictState {
        NONE,
        INSTALLED_ONLY,
        CONFIRMED_ACTIVE,
        UNABLE_TO_VERIFY
    }

    /** Pure-Java conflict classifier distinguishing installed advisory, confirmed active overlap, and unknown manager state. */
    static ConflictState resolveConflictState(boolean moduleInstalled, Boolean confirmedActiveInManager) {
        if (!moduleInstalled) return ConflictState.NONE;
        if (Boolean.TRUE.equals(confirmedActiveInManager)) return ConflictState.CONFIRMED_ACTIVE;
        if (Boolean.FALSE.equals(confirmedActiveInManager)) return ConflictState.INSTALLED_ONLY;
        return ConflictState.UNABLE_TO_VERIFY;
    }

    static final class TestResult {
        final TestState state;
        final int httpCode;
        final String detail;

        TestResult(TestState state, int httpCode, String detail) {
            this.state = state;
            this.httpCode = httpCode;
            this.detail = detail == null ? "" : detail;
        }
    }

    private static final int TIMEOUT_MS = 10_000;

    /**
     * Executes a minimal synthetic HTTPS metadata check against the selected provider.
     * Must be called on a background thread. Never logs credentials.
     */
    static TestResult testConnection(String providerId, String modelId,
                                     String customEndpoint, String apiKey) {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            return new TestResult(TestState.NEED_KEY, 0, "Add an API key first.");
        }
        String p = CollectionsKeyStore.normalizeProvider(providerId);
        String model = modelId == null ? "" : modelId.trim();
        if (model.isEmpty()) {
            return new TestResult(TestState.MODEL_UNAVAILABLE, 0, "Select or enter a model ID first.");
        }

        HttpURLConnection conn = null;
        try {
            String targetUrl = buildProbeUrl(p, model, customEndpoint);
            if (targetUrl == null) {
                return new TestResult(TestState.NETWORK_UNAVAILABLE, 0,
                        "Enter a valid HTTPS endpoint URL.");
            }
            conn = (HttpURLConnection) new URL(targetUrl).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setUseCaches(false);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "FeaturesUnlocker/4.3.0");

            if (CollectionsKeyStore.PROVIDER_GEMINI.equals(p)) {
                conn.setRequestProperty("x-goog-api-key", apiKey.trim());
            } else if (CollectionsKeyStore.PROVIDER_CLAUDE.equals(p)) {
                conn.setRequestProperty("x-api-key", apiKey.trim());
                conn.setRequestProperty("anthropic-version", "2023-06-01");
            } else {
                conn.setRequestProperty("Authorization", "Bearer " + apiKey.trim());
            }

            int code = conn.getResponseCode();
            String body = readBoundedBody(code >= 200 && code < 400
                    ? conn.getInputStream() : conn.getErrorStream());
            if (CollectionsKeyStore.PROVIDER_CHATGPT_OAUTH.equals(p) && (code == 403 || code == 404)) {
                TestResult ping = pingChatGptResponses(apiKey.trim(), model);
                if (ping != null) return ping;
            }
            TestState state = classifyHttpStatus(code, body);
            return new TestResult(state, code, shortDetail(state, code));
        } catch (Throwable t) {
            return new TestResult(TestState.NETWORK_UNAVAILABLE, 0,
                    t.getClass().getSimpleName());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** Pure-Java URL builder for minimal synthetic metadata checks. */
    static String buildProbeUrl(String providerId, String modelId, String customEndpoint) {
        String p = CollectionsKeyStore.normalizeProvider(providerId);
        String encodedModel;
        try {
            encodedModel = URLEncoder.encode(modelId.trim(), "UTF-8");
        } catch (Throwable ignored) {
            encodedModel = modelId.trim();
        }
        if (CollectionsKeyStore.PROVIDER_CHATGPT_OAUTH.equals(p)) {
            return ChatGptFallbackClient.MODELS_ENDPOINT;
        }
        if (CollectionsKeyStore.PROVIDER_GEMINI.equals(p)) {
            return "https://generativelanguage.googleapis.com/v1beta/models/" + encodedModel;
        }
        if (CollectionsKeyStore.PROVIDER_OPENAI.equals(p)) {
            return "https://api.openai.com/v1/models/" + encodedModel;
        }
        if (CollectionsKeyStore.PROVIDER_CLAUDE.equals(p)) {
            return "https://api.anthropic.com/v1/models/" + encodedModel;
        }
        if (!CollectionsKeyStore.isValidHttpsEndpoint(customEndpoint)) {
            return null;
        }
        String base = customEndpoint.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        if (base.endsWith("/chat/completions")) {
            base = base.substring(0, base.length() - "/chat/completions".length());
        } else if (base.endsWith("/responses")) {
            base = base.substring(0, base.length() - "/responses".length());
        }
        if (base.endsWith("/models")) {
            return base;
        }
        return base + "/models";
    }

    /** Pure-Java HTTP status classifier matching Section 10 inline connection states. */
    static TestState classifyHttpStatus(int httpCode, String responseSnippet) {
        if (httpCode >= 200 && httpCode < 300) {
            return TestState.VERIFIED;
        }
        String lower = responseSnippet == null ? "" : responseSnippet.toLowerCase(Locale.ROOT);
        if (httpCode == 401) {
            return TestState.REJECTED;
        }
        if (httpCode == 403) {
            if (lower.contains("quota") || lower.contains("billing") || lower.contains("credit")) {
                return TestState.QUOTA_REACHED;
            }
            return TestState.REJECTED;
        }
        if (httpCode == 404) {
            return TestState.MODEL_UNAVAILABLE;
        }
        if (httpCode == 429) {
            return TestState.QUOTA_REACHED;
        }
        if (httpCode == 400) {
            if (lower.contains("api key") || lower.contains("api_key") || lower.contains("invalid key")
                    || lower.contains("unauthorized")) {
                return TestState.REJECTED;
            }
            if (lower.contains("model")) {
                return TestState.MODEL_UNAVAILABLE;
            }
        }
        return TestState.NETWORK_UNAVAILABLE;
    }

    private static TestResult pingChatGptResponses(String token, String model) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(ChatGptFallbackClient.RESPONSES_ENDPOINT).openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setDoOutput(true);
            conn.setRequestProperty("Authorization", "Bearer " + token);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "text/event-stream, application/json");
            conn.setRequestProperty("User-Agent", "FeaturesUnlocker/4.3.0");
            byte[] payload = ChatGptFallbackClient.buildResponsesPayload(model, "", "Reply OK")
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8);
            try (java.io.OutputStream os = conn.getOutputStream()) {
                os.write(payload);
            }
            int code = conn.getResponseCode();
            String body = readBoundedBody(code >= 200 && code < 400 ? conn.getInputStream() : conn.getErrorStream());
            TestState state = classifyHttpStatus(code, body);
            return new TestResult(state, code, shortDetail(state, code));
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String shortDetail(TestState state, int code) {
        if (state == TestState.VERIFIED) return "HTTP " + code;
        if (code > 0) return "HTTP " + code;
        return "";
    }

    private static String readBoundedBody(InputStream in) {
        if (in == null) return "";
        try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder(512);
            char[] buf = new char[256];
            int n;
            while ((n = br.read(buf)) > 0 && sb.length() < 1024) {
                sb.append(buf, 0, Math.min(n, 1024 - sb.length()));
            }
            return sb.toString();
        } catch (Throwable ignored) {
            return "";
        }
    }
}
