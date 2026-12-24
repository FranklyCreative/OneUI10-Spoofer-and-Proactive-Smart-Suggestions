package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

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
 * Private AES-256-GCM Keystore-backed storage for the optional Gemini API fallback.
 *
 * Strictly off by default. The user types their own key on the phone. Keys are never
 * included in XSharedPreferences, JSON backups, bug reports, or logs.
 */
final class GeminiAuthStore {
    private GeminiAuthStore() {}

    static final String VAULT_PREFS = "gemini_ai_vault_v1";
    static final String KEY_ALIAS = "fu_gemini_ai_aes256_v1";
    private static final String KEYSTORE_PROVIDER = "AndroidKeyStore";
    private static final String CIPHER_TRANSFORM = "AES/GCM/NoPadding";
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    static final String DEFAULT_MODEL = "gemini-2.5-flash";
    static final List<String> MODEL_PRESETS = Collections.unmodifiableList(Arrays.asList(
            "gemini-2.5-flash",
            "gemini-2.5-pro",
            "gemini-flash-latest",
            "gemini-2.0-flash"
    ));

    private static final String K_FALLBACK_ENABLED = "fallback_enabled";
    private static final String K_PRIVACY_ACK = "privacy_ack";
    private static final String K_MODEL = "model";
    private static final String K_API_KEY_ENC = "api_key_enc";
    private static final String K_API_KEY_LAST4 = "api_key_last4";
    private static final String K_LAST_STATUS = "last_status";

    private static SharedPreferences vault(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE);
    }

    static boolean defaultFallbackEnabled() {
        return false;
    }

    static boolean isConsentAndFallbackEnabled(boolean enabled, boolean privacyAck) {
        return enabled && privacyAck;
    }

    static String normalizeModel(String raw) {
        if (raw == null) return DEFAULT_MODEL;
        String clean = raw.trim();
        if (clean.isEmpty() || !clean.matches("[A-Za-z0-9._-]{1,128}")) return DEFAULT_MODEL;
        return clean;
    }

    static String maskSecret(String secret) {
        return ChatGptAuthStore.maskSecret(secret);
    }

    static boolean isFallbackEnabled(Context ctx) {
        if (ctx == null) return false;
        return vault(ctx).getBoolean(K_FALLBACK_ENABLED, defaultFallbackEnabled());
    }

    static void setFallbackEnabled(Context ctx, boolean enabled) {
        if (ctx == null) return;
        vault(ctx).edit().putBoolean(K_FALLBACK_ENABLED, enabled).apply();
    }

    static boolean isPrivacyAcknowledged(Context ctx) {
        if (ctx == null) return false;
        return vault(ctx).getBoolean(K_PRIVACY_ACK, false);
    }

    static void setPrivacyAcknowledged(Context ctx, boolean ack) {
        if (ctx == null) return;
        vault(ctx).edit().putBoolean(K_PRIVACY_ACK, ack).apply();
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

    static boolean saveApiKey(Context ctx, String apiKey) {
        if (ctx == null || apiKey == null || apiKey.trim().isEmpty()) return false;
        String clean = apiKey.trim();
        String enc = encryptString(clean);
        if (enc == null) return false;
        String last4 = clean.length() >= 4 ? clean.substring(clean.length() - 4) : "****";
        return vault(ctx).edit()
                .putString(K_API_KEY_ENC, enc)
                .putString(K_API_KEY_LAST4, last4)
                .putString(K_LAST_STATUS, "Gemini API key saved (•••" + last4 + ")")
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

    /** True only when the user opted in, acknowledged privacy, and stored a key. */
    static boolean isFallbackActive(Context ctx) {
        return ctx != null
                && isConsentAndFallbackEnabled(isFallbackEnabled(ctx), isPrivacyAcknowledged(ctx))
                && hasApiKey(ctx);
    }

    static String activeCredentialLabel(Context ctx) {
        if (ctx == null || !hasApiKey(ctx)) return "No Gemini key saved";
        String last4 = getApiKeyLast4(ctx);
        return "API key (•••" + (last4.isEmpty() ? "saved" : last4) + ")";
    }

    static void clearCredentials(Context ctx) {
        if (ctx == null) return;
        vault(ctx).edit()
                .remove(K_API_KEY_ENC)
                .remove(K_API_KEY_LAST4)
                .remove(K_LAST_STATUS)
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
