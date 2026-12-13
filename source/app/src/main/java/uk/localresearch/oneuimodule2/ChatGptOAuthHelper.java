package uk.localresearch.oneuimodule2;

import android.content.Context;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * OpenAI ChatGPT Subscription OAuth 2.0 + PKCE (S256) + localhost loopback helper.
 *
 * Strictly opt-in: runs only when the user taps "Sign in with ChatGPT".
 */
final class ChatGptOAuthHelper {
    private ChatGptOAuthHelper() {}

    static final String AUTHORIZE_ENDPOINT = "https://auth.openai.com/api/accounts/authorize";
    static final String TOKEN_ENDPOINT = "https://auth.openai.com/api/accounts/oauth/token";
    static final String DEFAULT_CLIENT_ID = "dynamic_agent_client";
    static final String DEFAULT_SCOPE =
            "openid profile email offline_access resource.invoke chatgpt.tokens.use.direct";
    static final String DEFAULT_RESOURCE = "https://api.openai.com/v1";

    private static final int CALLBACK_TIMEOUT_MS = 180_000;
    private static final int HTTP_TIMEOUT_MS = 15_000;
    private static final SecureRandom RNG = new SecureRandom();

    static final class TokenResult {
        final boolean ok;
        final String accessToken;
        final String refreshToken;
        final String clientId;
        final long expiresAtMs;
        final String accountLabel;
        final String errorMessage;

        TokenResult(boolean ok, String accessToken, String refreshToken, String clientId,
                    long expiresAtMs, String accountLabel, String errorMessage) {
            this.ok = ok;
            this.accessToken = accessToken == null ? "" : accessToken;
            this.refreshToken = refreshToken == null ? "" : refreshToken;
            this.clientId = (clientId == null || clientId.isEmpty()) ? DEFAULT_CLIENT_ID : clientId;
            this.expiresAtMs = expiresAtMs;
            this.accountLabel = accountLabel == null ? "" : accountLabel;
            this.errorMessage = errorMessage == null ? "" : errorMessage;
        }
    }

    interface SignInCallback {
        void onAuthorizeUrlReady(String url);
        void onCompleted(boolean ok, String message);
    }

    static String generateCodeVerifier() {
        byte[] b = new byte[32];
        RNG.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    static String generateState() {
        byte[] b = new byte[24];
        RNG.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    static String computeCodeChallengeS256(String codeVerifier) {
        if (codeVerifier == null || codeVerifier.isEmpty()) return "";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(codeVerifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (Throwable ignored) {
            return "";
        }
    }

    static String redirectUriForPort(int port) {
        return "http://127.0.0.1:" + port + "/callback";
    }

    static String buildAuthorizeUrl(int port, String state, String codeChallenge) {
        try {
            return AUTHORIZE_ENDPOINT
                    + "?response_type=code"
                    + "&client_id=" + enc(DEFAULT_CLIENT_ID)
                    + "&redirect_uri=" + enc(redirectUriForPort(port))
                    + "&scope=" + enc(DEFAULT_SCOPE)
                    + "&code_challenge=" + enc(codeChallenge)
                    + "&code_challenge_method=S256"
                    + "&state=" + enc(state)
                    + "&resource=" + enc(DEFAULT_RESOURCE);
        } catch (Throwable t) {
            return "";
        }
    }

    /** Pure-Java query parser for either raw HTTP request lines (`GET /callback?... HTTP/1.1`) or bare queries. */
    static Map<String, String> parseCallbackQuery(String rawRequestLineOrQuery) {
        Map<String, String> out = new LinkedHashMap<>();
        if (rawRequestLineOrQuery == null) return out;
        String s = rawRequestLineOrQuery.trim();
        if (s.isEmpty()) return out;
        if (s.startsWith("GET ") || s.startsWith("POST ")) {
            int sp1 = s.indexOf(' ');
            int sp2 = s.indexOf(' ', sp1 + 1);
            s = sp2 > sp1 ? s.substring(sp1 + 1, sp2) : s.substring(sp1 + 1);
        }
        int q = s.indexOf('?');
        if (q >= 0) s = s.substring(q + 1);
        int hash = s.indexOf('#');
        if (hash >= 0) s = s.substring(0, hash);
        if (s.isEmpty()) return out;
        for (String pair : s.split("&")) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            String k = eq >= 0 ? pair.substring(0, eq) : pair;
            String v = eq >= 0 ? pair.substring(eq + 1) : "";
            try {
                k = URLDecoder.decode(k, "UTF-8");
                v = URLDecoder.decode(v, "UTF-8");
            } catch (Throwable ignored) {}
            out.put(k, v);
        }
        return out;
    }

    /** Pure-Java OAuth token JSON parser that extracts tokens, dynamic client_id, and masked identity. */
    static TokenResult parseTokenResponse(int httpCode, String body, String fallbackClientId, long nowMs) {
        String safeCid = (fallbackClientId == null || fallbackClientId.trim().isEmpty())
                ? DEFAULT_CLIENT_ID : fallbackClientId.trim();
        if (body == null || body.trim().isEmpty()) {
            return new TokenResult(false, "", "", safeCid, 0L, "", "Empty response (HTTP " + httpCode + ").");
        }
        try {
            JSONObject json = new JSONObject(body.trim());
            if (httpCode < 200 || httpCode >= 300) {
                String err = json.optString("error_description", json.optString("error", "")).trim();
                if (err.isEmpty()) err = "HTTP " + httpCode;
                return new TokenResult(false, "", "", safeCid, 0L, "", err);
            }
            String access = json.optString("access_token", "").trim();
            if (access.isEmpty()) {
                return new TokenResult(false, "", "", safeCid, 0L, "", "Missing access_token in response.");
            }
            String refresh = json.optString("refresh_token", "").trim();
            String cid = json.optString("client_id", safeCid).trim();
            if (cid.isEmpty()) cid = safeCid;
            long expiresInSec = json.optLong("expires_in", 3600L);
            long expiresAtMs = expiresInSec > 0 ? nowMs + expiresInSec * 1000L : 0L;
            String idToken = json.optString("id_token", "");
            String label = ChatGptAuthStore.extractJwtEmailOrLabel(idToken);
            return new TokenResult(true, access, refresh, cid, expiresAtMs, label, "");
        } catch (Throwable t) {
            return new TokenResult(false, "", "", safeCid, 0L, "", "Invalid JSON token response (HTTP " + httpCode + ").");
        }
    }

    /** Starts an asynchronous localhost OAuth callback listener and returns a handle that can cancel it. */
    static AutoCloseable startSignInSession(final Context ctx, final SignInCallback callback) {
        final ServerSocket[] holder = new ServerSocket[1];
        Thread t = new Thread(() -> {
            ServerSocket ss = null;
            try {
                InetAddress lo = InetAddress.getByAddress(new byte[]{127, 0, 0, 1});
                ss = new ServerSocket(0, 2, lo);
                ss.setSoTimeout(CALLBACK_TIMEOUT_MS);
                holder[0] = ss;

                int port = ss.getLocalPort();
                String verifier = generateCodeVerifier();
                String state = generateState();
                String challenge = computeCodeChallengeS256(verifier);
                String redirectUri = redirectUriForPort(port);
                String authUrl = buildAuthorizeUrl(port, state, challenge);
                callback.onAuthorizeUrlReady(authUrl);

                while (true) {
                    Socket sock = ss.accept();
                    try {
                        sock.setSoTimeout(5_000);
                        BufferedReader br = new BufferedReader(
                                new InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8));
                        String reqLine = br.readLine();
                        Map<String, String> q = parseCallbackQuery(reqLine);
                        if (reqLine == null || (!reqLine.contains("/callback") && q.isEmpty())) {
                            writeHttpResponse(sock, 404, "Not found");
                            continue;
                        }
                        String err = q.get("error");
                        if (err != null && !err.isEmpty()) {
                            writeHttpResponse(sock, 200, "Sign-in cancelled. Return to Features Unlocker.");
                            String desc = q.get("error_description");
                            callback.onCompleted(false, "Sign-in cancelled: " + (desc != null && !desc.isEmpty() ? desc : err));
                            return;
                        }
                        String gotState = q.get("state");
                        String code = q.get("code");
                        if (!state.equals(gotState) || code == null || code.isEmpty()) {
                            writeHttpResponse(sock, 400, "Invalid OAuth state or missing code.");
                            callback.onCompleted(false, "Sign-in verification failed (state mismatch). Please try again.");
                            return;
                        }
                        writeHttpResponse(sock, 200,
                                "ChatGPT sign-in received. You can return to Features Unlocker now.");
                        TokenResult tr = exchangeAuthorizationCode(code, verifier, redirectUri);
                        if (!tr.ok) {
                            callback.onCompleted(false, "Token exchange failed: " + tr.errorMessage);
                            return;
                        }
                        boolean saved = ChatGptAuthStore.saveOAuthTokens(
                                ctx, tr.accessToken, tr.refreshToken, tr.clientId, tr.expiresAtMs, tr.accountLabel);
                        if (!saved) {
                            callback.onCompleted(false, "Could not encrypt and store token in Android Keystore.");
                            return;
                        }
                        callback.onCompleted(true, "Signed in" + (tr.accountLabel.isEmpty() ? "" : " as " + tr.accountLabel) + ".");
                        return;
                    } finally {
                        try { sock.close(); } catch (Throwable ignored) {}
                    }
                }
            } catch (SocketTimeoutException te) {
                callback.onCompleted(false, "Sign-in timed out before the browser returned a code.");
            } catch (Throwable e) {
                callback.onCompleted(false, "Sign-in stopped: " + e.getClass().getSimpleName());
            } finally {
                if (ss != null) {
                    try { ss.close(); } catch (Throwable ignored) {}
                }
            }
        }, "chatgpt-oauth");
        t.setDaemon(true);
        t.start();
        return () -> {
            ServerSocket s = holder[0];
            if (s != null) {
                try { s.close(); } catch (Throwable ignored) {}
            }
        };
    }

    /** Exchanges the OAuth authorization code + PKCE verifier for access/refresh tokens. */
    private static TokenResult exchangeAuthorizationCode(String code, String verifier, String redirectUri) {
        try {
            String form = "grant_type=authorization_code"
                    + "&client_id=" + enc(DEFAULT_CLIENT_ID)
                    + "&code=" + enc(code)
                    + "&redirect_uri=" + enc(redirectUri)
                    + "&code_verifier=" + enc(verifier)
                    + "&resource=" + enc(DEFAULT_RESOURCE);
            return postTokenForm(form, DEFAULT_CLIENT_ID);
        } catch (Throwable t) {
            return new TokenResult(false, "", "", DEFAULT_CLIENT_ID, 0L, "", t.getClass().getSimpleName());
        }
    }

    /** Ensures the stored OAuth access token is valid, refreshing it cleanly if expired or within 2 minutes of expiry. */
    static boolean refreshIfNeeded(Context ctx) {
        if (ctx == null) return false;
        String access = ChatGptAuthStore.getOAuthAccessToken(ctx);
        long exp = ChatGptAuthStore.getOAuthExpiresAtMs(ctx);
        if (!access.isEmpty() && !ChatGptAuthStore.isTokenExpired(exp, System.currentTimeMillis(), 120_000L)) {
            return true;
        }
        String refresh = ChatGptAuthStore.getOAuthRefreshToken(ctx);
        if (refresh.isEmpty()) return !access.isEmpty();
        String clientId = ChatGptAuthStore.getOAuthClientId(ctx);
        try {
            String form = "grant_type=refresh_token"
                    + "&client_id=" + enc(clientId)
                    + "&refresh_token=" + enc(refresh)
                    + "&resource=" + enc(DEFAULT_RESOURCE);
            TokenResult tr = postTokenForm(form, clientId);
            if (tr.ok) {
                return ChatGptAuthStore.saveOAuthTokens(
                        ctx,
                        tr.accessToken,
                        tr.refreshToken.isEmpty() ? refresh : tr.refreshToken,
                        tr.clientId,
                        tr.expiresAtMs,
                        tr.accountLabel);
            }
        } catch (Throwable ignored) {}
        return !access.isEmpty() && (exp <= 0L || System.currentTimeMillis() < exp);
    }

    private static TokenResult postTokenForm(String formBody, String fallbackClientId) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(TOKEN_ENDPOINT).openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(HTTP_TIMEOUT_MS);
            conn.setReadTimeout(HTTP_TIMEOUT_MS);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            conn.setRequestProperty("Accept", "application/json");
            byte[] payload = formBody.getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload);
            }
            int code = conn.getResponseCode();
            String body = readStream(code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream());
            return parseTokenResponse(code, body, fallbackClientId, System.currentTimeMillis());
        } catch (Throwable t) {
            return new TokenResult(false, "", "", fallbackClientId, 0L, "", t.getClass().getSimpleName());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static void writeHttpResponse(Socket sock, int status, String msg) {
        try {
            String html = "<!doctype html><html><body style=\"font-family:sans-serif;padding:24px\">"
                    + "<h3>Features Unlocker</h3><p>" + msg + "</p></body></html>";
            byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
            String hdr = "HTTP/1.1 " + status + (status == 200 ? " OK" : " Error") + "\r\n"
                    + "Content-Type: text/html; charset=utf-8\r\n"
                    + "Content-Length: " + bytes.length + "\r\n"
                    + "Connection: close\r\n\r\n";
            OutputStream os = sock.getOutputStream();
            os.write(hdr.getBytes(StandardCharsets.US_ASCII));
            os.write(bytes);
            os.flush();
        } catch (Throwable ignored) {}
    }

    private static String readStream(InputStream is) {
        if (is == null) return "";
        try (InputStream in = is; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            int total = 0;
            while ((n = in.read(buf)) > 0 && total < 262_144) {
                out.write(buf, 0, n);
                total += n;
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static String enc(String v) throws Exception {
        return URLEncoder.encode(v == null ? "" : v, "UTF-8");
    }
}
