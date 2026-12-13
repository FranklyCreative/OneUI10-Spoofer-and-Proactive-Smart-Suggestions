package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Private AES-256-GCM Keystore-backed storage for the optional ChatGPT fallback.
 *
 * Strictly off by default, never included in XSharedPreferences, JSON backups, or bug reports,
 * and configured to prefer on-device Gemma 4 first before any ChatGPT network fallback runs.
 */
final class ChatGptAuthStore {
    private ChatGptAuthStore() {}

    static final String VAULT_PREFS = "chatgpt_ai_vault_v1";
    static final String KEY_ALIAS = "fu_chatgpt_ai_aes256_v1";
    private static final String KEYSTORE_PROVIDER = "AndroidKeyStore";
    private static final String CIPHER_TRANSFORM = "AES/GCM/NoPadding";
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    static final String MODE_OAUTH = "oauth";
    static final String MODE_API_KEY = "api_key";

    static final String DEFAULT_MODEL = "gpt-5.4-mini";
    static final List<String> MODEL_PRESETS = Collections.unmodifiableList(Arrays.asList(
            "gpt-5.4-mini",
            "gpt-5.4",
            "gpt-4.1-mini",
            "gpt-4o-mini"
    ));

    private static final String K_FALLBACK_ENABLED = "fallback_enabled";
    private static final String K_GEMMA_FIRST = "gemma_first";
    private static final String K_PRIVACY_ACK = "privacy_ack";
    private static final String K_AUTH_MODE = "auth_mode";
    private static final String K_MODEL = "model";
    private static final String K_OAUTH_ACCESS_ENC = "oauth_access_enc";
    private static final String K_OAUTH_REFRESH_ENC = "oauth_refresh_enc";
    private static final String K_OAUTH_CLIENT_ID = "oauth_client_id";
    private static final String K_OAUTH_EXPIRES_AT_MS = "oauth_expires_at_ms";
    private static final String K_OAUTH_ACCOUNT_LABEL = "oauth_account_label";
    private static final String K_API_KEY_ENC = "api_key_enc";
    private static final String K_API_KEY_LAST4 = "api_key_last4";
    private static final String K_LAST_STATUS = "last_status";

    private static SharedPreferences vault(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE);
    }

    static boolean defaultFallbackEnabled() {
        return false;
    }

    static boolean defaultGemmaFirst() {
        return true;
    }

    static boolean isConsentAndFallbackEnabled(boolean enabled, boolean privacyAck) {
        return enabled && privacyAck;
    }

    static String normalizeModel(String raw) {
        if (raw == null) return DEFAULT_MODEL;
        String clean = raw.trim();
        return clean.isEmpty() ? DEFAULT_MODEL : clean;
    }

    static String maskSecret(String secret) {
        if (secret == null) return "";
        String t = secret.trim();
        if (t.isEmpty()) return "";
        if (t.length() <= 6) return "••••";
        if (t.length() <= 10) return t.substring(0, 2) + "••••" + t.substring(t.length() - 2);
        return t.substring(0, Math.min(5, t.length())) + "••••" + t.substring(t.length() - 4);
    }

    static String maskEmail(String email) {
        if (email == null) return "";
        String t = email.trim();
        int at = t.indexOf('@');
        if (at <= 0) return "";
        String local = t.substring(0, at);
        String domain = t.substring(at);
        return local.charAt(0) + "***" + domain;
    }

    static String extractJwtEmailOrLabel(String idToken) {
        if (idToken == null || idToken.trim().isEmpty()) return "";
        try {
            String[] parts = idToken.trim().split("\\.");
            if (parts.length < 2) return "";
            byte[] decoded = java.util.Base64.getUrlDecoder().decode(parts[1]);
            JSONObject obj = new JSONObject(new String(decoded, StandardCharsets.UTF_8));
            String email = obj.optString("email", "").trim();
            if (!email.isEmpty()) return maskEmail(email);
            String sub = obj.optString("sub", "").trim();
            if (!sub.isEmpty()) return maskSecret(sub);
        } catch (Throwable ignored) {}
        return "";
    }

    static boolean isTokenExpired(long expiresAtMs, long nowMs, long skewMs) {
        return expiresAtMs > 0L && (nowMs + Math.max(0L, skewMs)) >= expiresAtMs;
    }

    static boolean isFallbackEnabled(Context ctx) {
        if (ctx == null) return false;
        return vault(ctx).getBoolean(K_FALLBACK_ENABLED, defaultFallbackEnabled());
    }

    static void setFallbackEnabled(Context ctx, boolean enabled) {
        if (ctx == null) return;
        vault(ctx).edit().putBoolean(K_FALLBACK_ENABLED, enabled).apply();
    }

    static boolean isGemmaFirst(Context ctx) {
        if (ctx == null) return true;
        return vault(ctx).getBoolean(K_GEMMA_FIRST, defaultGemmaFirst());
    }

    static void setGemmaFirst(Context ctx, boolean gemmaFirst) {
        if (ctx == null) return;
        vault(ctx).edit().putBoolean(K_GEMMA_FIRST, gemmaFirst).apply();
    }

    static boolean isPrivacyAcknowledged(Context ctx) {
        if (ctx == null) return false;
        return vault(ctx).getBoolean(K_PRIVACY_ACK, false);
    }

    static void setPrivacyAcknowledged(Context ctx, boolean ack) {
        if (ctx == null) return;
        vault(ctx).edit().putBoolean(K_PRIVACY_ACK, ack).apply();
    }

    static String getAuthMode(Context ctx) {
        if (ctx == null) return MODE_OAUTH;
        String m = vault(ctx).getString(K_AUTH_MODE, MODE_OAUTH);
        return MODE_API_KEY.equals(m) ? MODE_API_KEY : MODE_OAUTH;
    }

    static void setAuthMode(Context ctx, String mode) {
        if (ctx == null) return;
        String clean = MODE_API_KEY.equals(mode) ? MODE_API_KEY : MODE_OAUTH;
        vault(ctx).edit().putString(K_AUTH_MODE, clean).apply();
    }

    static String getModel(Context ctx) {
        if (ctx == null) return DEFAULT_MODEL;
        return normalizeModel(vault(ctx).getString(K_MODEL, DEFAULT_MODEL));
    }

    static void setModel(Context ctx, String model) {
        if (ctx == null) return;
        vault(ctx).edit().putString(K_MODEL, normalizeModel(model)).apply();
    }

    static String getLastStatus(Context ctx) {
        if (ctx == null) return "";
        String s = vault(ctx).getString(K_LAST_STATUS, "");
        return s == null ? "" : s;
    }

    static void setLastStatus(Context ctx, String status) {
        if (ctx == null) return;
        vault(ctx).edit().putString(K_LAST_STATUS, status == null ? "" : status).apply();
    }

    static boolean saveOAuthTokens(Context ctx, String accessToken, String refreshToken,
                                   String clientId, long expiresAtMs, String accountLabel) {
        if (ctx == null || accessToken == null || accessToken.trim().isEmpty()) return false;
        String encAccess = encryptString(accessToken.trim());
        if (encAccess == null) return false;
        SharedPreferences.Editor ed = vault(ctx).edit();
        ed.putString(K_OAUTH_ACCESS_ENC, encAccess);
        if (refreshToken != null && !refreshToken.trim().isEmpty()) {
            String encRefresh = encryptString(refreshToken.trim());
            if (encRefresh != null) {
                ed.putString(K_OAUTH_REFRESH_ENC, encRefresh);
            }
        }
        String cid = (clientId == null || clientId.trim().isEmpty())
                ? ChatGptOAuthHelper.DEFAULT_CLIENT_ID : clientId.trim();
        ed.putString(K_OAUTH_CLIENT_ID, cid);
        ed.putLong(K_OAUTH_EXPIRES_AT_MS, expiresAtMs);
        if (accountLabel != null && !accountLabel.trim().isEmpty()) {
            ed.putString(K_OAUTH_ACCOUNT_LABEL, accountLabel.trim());
        }
        ed.putString(K_AUTH_MODE, MODE_OAUTH);
        ed.putString(K_LAST_STATUS, "Signed in with ChatGPT account");
        return ed.commit();
    }

    static String getOAuthAccessToken(Context ctx) {
        if (ctx == null) return "";
        String enc = vault(ctx).getString(K_OAUTH_ACCESS_ENC, "");
        if (enc == null || enc.isEmpty()) return "";
        String dec = decryptString(enc);
        return dec == null ? "" : dec;
    }

    static String getOAuthRefreshToken(Context ctx) {
        if (ctx == null) return "";
        String enc = vault(ctx).getString(K_OAUTH_REFRESH_ENC, "");
        if (enc == null || enc.isEmpty()) return "";
        String dec = decryptString(enc);
        return dec == null ? "" : dec;
    }

    static String getOAuthClientId(Context ctx) {
        if (ctx == null) return ChatGptOAuthHelper.DEFAULT_CLIENT_ID;
        String cid = vault(ctx).getString(K_OAUTH_CLIENT_ID, ChatGptOAuthHelper.DEFAULT_CLIENT_ID);
        return (cid == null || cid.trim().isEmpty())
                ? ChatGptOAuthHelper.DEFAULT_CLIENT_ID : cid.trim();
    }

    static long getOAuthExpiresAtMs(Context ctx) {
        if (ctx == null) return 0L;
        return vault(ctx).getLong(K_OAUTH_EXPIRES_AT_MS, 0L);
    }

    static String getOAuthAccountLabel(Context ctx) {
        if (ctx == null) return "";
        String label = vault(ctx).getString(K_OAUTH_ACCOUNT_LABEL, "");
        return label == null ? "" : label;
    }

    static boolean hasOAuthSession(Context ctx) {
        return !getOAuthAccessToken(ctx).isEmpty() || !getOAuthRefreshToken(ctx).isEmpty();
    }

    static boolean saveApiKey(Context ctx, String apiKey) {
        if (ctx == null || apiKey == null || apiKey.trim().isEmpty()) return false;
        String clean = apiKey.trim();
        String enc = encryptString(clean);
        if (enc == null) return false;
        String last4 = clean.length() >= 4 ? clean.substring(clean.length() - 4) : "****";
        return vault(ctx).edit()
                .putString(K_API_KEY_ENC, enc)
                .putString(K_API_KEY_LAST4, last4)
                .putString(K_AUTH_MODE, MODE_API_KEY)
                .putString(K_LAST_STATUS, "OpenAI API key saved (•••" + last4 + ")")
                .commit();
    }

    static String getApiKey(Context ctx) {
        if (ctx == null) return "";
        String enc = vault(ctx).getString(K_API_KEY_ENC, "");
        if (enc == null || enc.isEmpty()) return "";
        String dec = decryptString(enc);
        return dec == null ? "" : dec;
    }

    static String getApiKeyLast4(Context ctx) {
        if (ctx == null) return "";
        String s = vault(ctx).getString(K_API_KEY_LAST4, "");
        return s == null ? "" : s;
    }

    static boolean hasApiKey(Context ctx) {
        return !getApiKey(ctx).isEmpty();
    }

    static boolean hasUsableCredential(Context ctx) {
        if (ctx == null) return false;
        String mode = getAuthMode(ctx);
        if (MODE_API_KEY.equals(mode)) {
            return hasApiKey(ctx) || hasOAuthSession(ctx);
        }
        return hasOAuthSession(ctx) || hasApiKey(ctx);
    }

    /** True only when user explicitly opted in, acknowledged privacy notice, and stored a credential. */
    static boolean isFallbackActive(Context ctx) {
        return ctx != null
                && isConsentAndFallbackEnabled(isFallbackEnabled(ctx), isPrivacyAcknowledged(ctx))
                && hasUsableCredential(ctx);
    }

    static String activeCredentialLabel(Context ctx) {
        if (ctx == null) return "Not signed in";
        String mode = getAuthMode(ctx);
        if (MODE_API_KEY.equals(mode) && hasApiKey(ctx)) {
            String last4 = getApiKeyLast4(ctx);
            return "API key (•••" + (last4.isEmpty() ? "saved" : last4) + ")";
        }
        if (hasOAuthSession(ctx)) {
            String acct = getOAuthAccountLabel(ctx);
            return acct.isEmpty() ? "ChatGPT account signed in" : "ChatGPT (" + acct + ")";
        }
        if (hasApiKey(ctx)) {
            String last4 = getApiKeyLast4(ctx);
            return "API key (•••" + (last4.isEmpty() ? "saved" : last4) + ")";
        }
        return "Not signed in";
    }

    static void clearCredentials(Context ctx) {
        if (ctx == null) return;
        vault(ctx).edit()
                .remove(K_OAUTH_ACCESS_ENC)
                .remove(K_OAUTH_REFRESH_ENC)
                .remove(K_OAUTH_CLIENT_ID)
                .remove(K_OAUTH_EXPIRES_AT_MS)
                .remove(K_OAUTH_ACCOUNT_LABEL)
                .remove(K_API_KEY_ENC)
                .remove(K_API_KEY_LAST4)
                .remove(K_LAST_STATUS)
                .apply();
    }

    static void clearOAuthOnly(Context ctx) {
        if (ctx == null) return;
        vault(ctx).edit()
                .remove(K_OAUTH_ACCESS_ENC)
                .remove(K_OAUTH_REFRESH_ENC)
                .remove(K_OAUTH_CLIENT_ID)
                .remove(K_OAUTH_EXPIRES_AT_MS)
                .remove(K_OAUTH_ACCOUNT_LABEL)
                .apply();
    }

    private static SecretKey getOrCreateKey() throws Exception {
        KeyStore ks = KeyStore.getInstance(KEYSTORE_PROVIDER);
        ks.load(null);
        if (ks.containsAlias(KEY_ALIAS)) {
            KeyStore.Entry entry = ks.getEntry(KEY_ALIAS, null);
            if (entry instanceof KeyStore.SecretKeyEntry) {
                return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
            }
        }
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER);
        kg.init(new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build());
        return kg.generateKey();
    }

    private static String encryptString(String plain) {
        try {
            SecretKey key = getOrCreateKey();
            Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORM);
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] iv = cipher.getIV();
            if (iv == null || iv.length != GCM_IV_BYTES) return null;
            byte[] ct = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] packed = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, packed, 0, iv.length);
            System.arraycopy(ct, 0, packed, iv.length, ct.length);
            return "enc1:" + Base64.encodeToString(packed, Base64.NO_WRAP);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String decryptString(String blob) {
        try {
            if (blob == null || !blob.startsWith("enc1:")) return null;
            byte[] packed = Base64.decode(blob.substring(5), Base64.NO_WRAP);
            if (packed.length <= GCM_IV_BYTES) return null;
            byte[] iv = Arrays.copyOfRange(packed, 0, GCM_IV_BYTES);
            byte[] ct = Arrays.copyOfRange(packed, GCM_IV_BYTES, packed.length);
            KeyStore ks = KeyStore.getInstance(KEYSTORE_PROVIDER);
            ks.load(null);
            KeyStore.Entry entry = ks.getEntry(KEY_ALIAS, null);
            if (!(entry instanceof KeyStore.SecretKeyEntry)) return null;
            Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORM);
            cipher.init(Cipher.DECRYPT_MODE, ((KeyStore.SecretKeyEntry) entry).getSecretKey(),
                    new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(ct), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
