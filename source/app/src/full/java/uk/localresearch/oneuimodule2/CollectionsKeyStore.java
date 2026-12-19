package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Protected app-private credential and configuration store for My Collections AI (Full edition only).
 *
 * Security boundaries:
 * - Stored strictly in app-private MODE_PRIVATE SharedPreferences ("collections_ai_vault_v1"),
 *   completely separate from world-readable Config.PREFS and excluded from JSON backups, logs,
 *   diagnostics, and crash reports.
 * - API keys are encrypted at rest with an Android Keystore AES-256-GCM SecretKey (hardware-backed
 *   when supported by the device). If Keystore cannot initialize on a device, saving refuses rather
 *   than silently falling back to plaintext.
 * - Provider configurations (Gemini, OpenAI, Claude, Custom) are isolated per provider ID so
 *   credentials are never silently copied across providers or endpoints.
 */
final class CollectionsKeyStore {
    private CollectionsKeyStore() {}

    static final String VAULT_PREFS = "collections_ai_vault_v1";
    private static final String KEYSTORE_PROVIDER = "AndroidKeyStore";
    private static final String KEY_ALIAS = "fu_collections_ai_aes256_v1";
    private static final String CIPHER_TRANSFORM = "AES/GCM/NoPadding";
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    static final String PROVIDER_GEMINI = "gemini";
    static final String PROVIDER_CHATGPT_OAUTH = "chatgpt_oauth";
    static final String PROVIDER_OPENAI = "openai";
    static final String PROVIDER_CLAUDE = "claude";
    static final String PROVIDER_CUSTOM = "custom";

    static final String[] ALL_PROVIDERS = {
            PROVIDER_GEMINI, PROVIDER_CHATGPT_OAUTH, PROVIDER_OPENAI, PROVIDER_CLAUDE, PROVIDER_CUSTOM
    };

    private static final String K_BRIDGE_ENABLED = "bridge_enabled";
    private static final String K_PRIVACY_ACK = "privacy_acknowledged";
    private static final String K_ACTIVE_PROVIDER = "active_provider";
    private static final String K_FEAT_EXTRACT = "feat_extract";
    private static final String K_FEAT_INSIGHTS = "feat_insights";
    private static final String K_FEAT_ASK = "feat_ask";
    private static final String K_FEAT_AUTO = "feat_auto";

    private static final String K_MODEL_PREFIX = "model_";
    private static final String K_ENDPOINT_CUSTOM = "endpoint_custom";
    private static final String K_KEY_ENC_PREFIX = "key_enc_";
    private static final String K_KEY_LAST4_PREFIX = "key_last4_";
    private static final String K_KEY_GEN_PREFIX = "key_gen_";
    private static final String K_VERIFIED_FP_PREFIX = "verified_fp_";
    private static final String K_VERIFIED_AT_PREFIX = "verified_at_";
    private static final String K_LAST_STATE_PREFIX = "last_state_";

    private static final Map<String, List<String>> PRESET_MODELS = new LinkedHashMap<>();
    static {
        PRESET_MODELS.put(PROVIDER_GEMINI, Collections.unmodifiableList(Arrays.asList(
                "gemini-flash-latest",
                "gemini-flash-lite-latest",
                "gemini-2.5-flash",
                "gemini-2.5-pro",
                "gemini-2.0-flash"
        )));
        PRESET_MODELS.put(PROVIDER_CHATGPT_OAUTH, Collections.unmodifiableList(Arrays.asList(
                "gpt-5.4-mini",
                "gpt-5.4",
                "gpt-4.1-mini"
        )));
        PRESET_MODELS.put(PROVIDER_OPENAI, Collections.unmodifiableList(Arrays.asList(
                "gpt-5.4-mini",
                "gpt-5.4",
                "gpt-4.1-mini",
                "gpt-4.1",
                "gpt-4o-mini"
        )));
        PRESET_MODELS.put(PROVIDER_CLAUDE, Collections.unmodifiableList(Arrays.asList(
                "claude-haiku-4-5",
                "claude-sonnet-4-6",
                "claude-sonnet-4-20250514",
                "claude-3-7-sonnet-20250219",
                "claude-3-5-haiku-20241022"
        )));
        PRESET_MODELS.put(PROVIDER_CUSTOM, Collections.emptyList());
    }

    private static SharedPreferences vault(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE);
    }

    static String providerDisplayName(String providerId) {
        if (PROVIDER_CHATGPT_OAUTH.equals(providerId)) return "ChatGPT account (Sign in)";
        if (PROVIDER_OPENAI.equals(providerId)) return "OpenAI";
        if (PROVIDER_CLAUDE.equals(providerId)) return "Claude";
        if (PROVIDER_CUSTOM.equals(providerId)) return "Custom OpenAI-compatible";
        return "Gemini";
    }

    static List<String> presetModelsFor(String providerId) {
        List<String> list = PRESET_MODELS.get(normalizeProvider(providerId));
        return list != null ? list : Collections.emptyList();
    }

    static String normalizeProvider(String providerId) {
        if (PROVIDER_CHATGPT_OAUTH.equals(providerId) || PROVIDER_OPENAI.equals(providerId)
                || PROVIDER_CLAUDE.equals(providerId) || PROVIDER_CUSTOM.equals(providerId)) {
            return providerId;
        }
        return PROVIDER_GEMINI;
    }

    static boolean isBridgeEnabled(Context ctx) {
        return vault(ctx).getBoolean(K_BRIDGE_ENABLED, false);
    }

    static void setBridgeEnabled(Context ctx, boolean enabled) {
        vault(ctx).edit().putBoolean(K_BRIDGE_ENABLED, enabled).commit();
    }

    static boolean isPrivacyAcknowledged(Context ctx) {
        return vault(ctx).getBoolean(K_PRIVACY_ACK, false);
    }

    static void setPrivacyAcknowledged(Context ctx, boolean ack) {
        vault(ctx).edit().putBoolean(K_PRIVACY_ACK, ack).commit();
    }

    static String getActiveProvider(Context ctx) {
        return normalizeProvider(vault(ctx).getString(K_ACTIVE_PROVIDER, PROVIDER_GEMINI));
    }

    static void setActiveProvider(Context ctx, String providerId) {
        vault(ctx).edit().putString(K_ACTIVE_PROVIDER, normalizeProvider(providerId)).commit();
    }

    static String getModel(Context ctx, String providerId) {
        String p = normalizeProvider(providerId);
        return vault(ctx).getString(K_MODEL_PREFIX + p, "");
    }

    static void setModel(Context ctx, String providerId, String modelId) {
        String p = normalizeProvider(providerId);
        String clean = modelId == null ? "" : modelId.trim();
        vault(ctx).edit()
                .putString(K_MODEL_PREFIX + p, clean)
                .apply();
    }

    static String getCustomEndpoint(Context ctx) {
        return vault(ctx).getString(K_ENDPOINT_CUSTOM, "");
    }

    static void setCustomEndpoint(Context ctx, String url) {
        String clean = url == null ? "" : url.trim();
        vault(ctx).edit()
                .putString(K_ENDPOINT_CUSTOM, clean)
                .apply();
    }

    static boolean getFeatureExtract(Context ctx) {
        return vault(ctx).getBoolean(K_FEAT_EXTRACT, true);
    }

    static void setFeatureExtract(Context ctx, boolean on) {
        vault(ctx).edit().putBoolean(K_FEAT_EXTRACT, on).apply();
    }

    static boolean getFeatureInsights(Context ctx) {
        return vault(ctx).getBoolean(K_FEAT_INSIGHTS, true);
    }

    static void setFeatureInsights(Context ctx, boolean on) {
        vault(ctx).edit().putBoolean(K_FEAT_INSIGHTS, on).apply();
    }

    static boolean getFeatureAsk(Context ctx) {
        return vault(ctx).getBoolean(K_FEAT_ASK, true);
    }

    static void setFeatureAsk(Context ctx, boolean on) {
        vault(ctx).edit().putBoolean(K_FEAT_ASK, on).apply();
    }

    /** Automatic collections defaults strictly to OFF for new configurations. */
    static boolean getFeatureAutoCollections(Context ctx) {
        return vault(ctx).getBoolean(K_FEAT_AUTO, false);
    }

    static void setFeatureAutoCollections(Context ctx, boolean on) {
        vault(ctx).edit().putBoolean(K_FEAT_AUTO, on).apply();
    }

    static boolean isKeystoreAvailable() {
        try {
            KeyStore ks = KeyStore.getInstance(KEYSTORE_PROVIDER);
            ks.load(null);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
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
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build();
        kg.init(spec);
        return kg.generateKey();
    }

    /**
     * Encrypts and stores an API key for one specific provider using Android Keystore AES-256-GCM.
     * Increments the provider key generation so any prior verification is immediately invalidated.
     */
    static boolean saveApiKey(Context ctx, String providerId, String rawKey) {
        if (ctx == null || rawKey == null) return false;
        String trimmed = rawKey.trim();
        if (trimmed.isEmpty()) return false;
        String p = normalizeProvider(providerId);
        try {
            SecretKey key = getOrCreateKey();
            Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORM);
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] iv = cipher.getIV();
            byte[] ct = cipher.doFinal(trimmed.getBytes(StandardCharsets.UTF_8));
            if (iv == null || iv.length != GCM_IV_BYTES) return false;
            byte[] combined = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(ct, 0, combined, iv.length, ct.length);
            String encoded = Base64.encodeToString(combined, Base64.NO_WRAP);

            SharedPreferences sp = vault(ctx);
            int nextGen = sp.getInt(K_KEY_GEN_PREFIX + p, 0) + 1;
            sp.edit()
                    .putString(K_KEY_ENC_PREFIX + p, encoded)
                    .putString(K_KEY_LAST4_PREFIX + p, extractLast4(trimmed))
                    .putInt(K_KEY_GEN_PREFIX + p, nextGen)
                    .remove(K_VERIFIED_FP_PREFIX + p)
                    .remove(K_VERIFIED_AT_PREFIX + p)
                    .remove(K_LAST_STATE_PREFIX + p)
                    .commit();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Decrypts the stored API key strictly in-memory for a live connection test. Never log this value. */
    static String readApiKey(Context ctx, String providerId) {
        if (ctx == null) return null;
        String p = normalizeProvider(providerId);
        if (PROVIDER_CHATGPT_OAUTH.equals(p)) {
            ChatGptOAuthHelper.refreshIfNeeded(ctx);
            String tok = ChatGptAuthStore.getOAuthAccessToken(ctx);
            return tok.isEmpty() ? null : tok;
        }
        String encoded = vault(ctx).getString(K_KEY_ENC_PREFIX + p, null);
        if (encoded == null || encoded.isEmpty()) return null;
        try {
            byte[] combined = Base64.decode(encoded, Base64.NO_WRAP);
            if (combined.length <= GCM_IV_BYTES + 16) return null;
            byte[] iv = Arrays.copyOfRange(combined, 0, GCM_IV_BYTES);
            byte[] ct = Arrays.copyOfRange(combined, GCM_IV_BYTES, combined.length);
            SecretKey key = getOrCreateKey();
            Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORM);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] pt = cipher.doFinal(ct);
            return new String(pt, StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return null;
        }
    }

    static boolean hasApiKey(Context ctx, String providerId) {
        String p = normalizeProvider(providerId);
        if (PROVIDER_CHATGPT_OAUTH.equals(p)) {
            return ctx != null && ChatGptAuthStore.hasOAuthSession(ctx);
        }
        String enc = vault(ctx).getString(K_KEY_ENC_PREFIX + p, null);
        return enc != null && !enc.isEmpty();
    }

    static String getMaskedKeySummary(Context ctx, String providerId) {
        String p = normalizeProvider(providerId);
        if (PROVIDER_CHATGPT_OAUTH.equals(p)) {
            return (ctx != null && ChatGptAuthStore.hasOAuthSession(ctx))
                    ? ChatGptAuthStore.activeCredentialLabel(ctx) : "Not signed in";
        }
        if (!hasApiKey(ctx, providerId)) return "Not added";
        String last4 = vault(ctx).getString(K_KEY_LAST4_PREFIX + p, "");
        return formatSavedMask(last4);
    }

    static void removeApiKey(Context ctx, String providerId) {
        String p = normalizeProvider(providerId);
        if (PROVIDER_CHATGPT_OAUTH.equals(p) && ctx != null) {
            ChatGptAuthStore.clearOAuthOnly(ctx);
        }
        vault(ctx).edit()
                .remove(K_KEY_ENC_PREFIX + p)
                .remove(K_KEY_LAST4_PREFIX + p)
                .remove(K_VERIFIED_FP_PREFIX + p)
                .remove(K_VERIFIED_AT_PREFIX + p)
                .remove(K_LAST_STATE_PREFIX + p)
                .commit();
    }

    static void removeAllCredentials(Context ctx) {
        if (ctx != null) ChatGptAuthStore.clearOAuthOnly(ctx);
        SharedPreferences.Editor ed = vault(ctx).edit();
        for (String p : ALL_PROVIDERS) {
            ed.remove(K_KEY_ENC_PREFIX + p);
            ed.remove(K_KEY_LAST4_PREFIX + p);
            ed.remove(K_VERIFIED_FP_PREFIX + p);
            ed.remove(K_VERIFIED_AT_PREFIX + p);
            ed.remove(K_LAST_STATE_PREFIX + p);
        }
        ed.putBoolean(K_BRIDGE_ENABLED, false);
        ed.commit();
    }

    static int countSavedCredentials(Context ctx) {
        int n = 0;
        for (String p : ALL_PROVIDERS) {
            if (hasApiKey(ctx, p)) n++;
        }
        return n;
    }

    static String currentFingerprint(Context ctx, String providerId) {
        String p = normalizeProvider(providerId);
        String model = getModel(ctx, p);
        String endpoint = PROVIDER_CUSTOM.equals(p) ? getCustomEndpoint(ctx) : "";
        String last4 = vault(ctx).getString(K_KEY_LAST4_PREFIX + p, "");
        int gen = vault(ctx).getInt(K_KEY_GEN_PREFIX + p, 0);
        if (PROVIDER_CHATGPT_OAUTH.equals(p)) {
            last4 = (ctx != null && ChatGptAuthStore.hasOAuthSession(ctx)) ? "oauth" : "";
        }
        return computeConfigFingerprint(p, model, endpoint, last4, gen);
    }

    static void recordVerificationSuccess(Context ctx, String providerId) {
        String p = normalizeProvider(providerId);
        vault(ctx).edit()
                .putString(K_VERIFIED_FP_PREFIX + p, currentFingerprint(ctx, p))
                .putLong(K_VERIFIED_AT_PREFIX + p, System.currentTimeMillis())
                .putString(K_LAST_STATE_PREFIX + p, CollectionsAiClient.TestState.VERIFIED.name())
                .apply();
    }

    static void recordTestFailure(Context ctx, String providerId, CollectionsAiClient.TestState state) {
        String p = normalizeProvider(providerId);
        vault(ctx).edit()
                .remove(K_VERIFIED_FP_PREFIX + p)
                .putString(K_LAST_STATE_PREFIX + p, state != null ? state.name() : "")
                .apply();
    }

    static CollectionsAiClient.TestState resolveStoredState(Context ctx, String providerId) {
        String p = normalizeProvider(providerId);
        if (!hasApiKey(ctx, p)) {
            return CollectionsAiClient.TestState.NEED_KEY;
        }
        SharedPreferences sp = vault(ctx);
        String verifiedFp = sp.getString(K_VERIFIED_FP_PREFIX + p, null);
        String currentFp = currentFingerprint(ctx, p);
        if (verifiedFp != null && !verifiedFp.isEmpty()) {
            return verifiedFp.equals(currentFp)
                    ? CollectionsAiClient.TestState.VERIFIED
                    : CollectionsAiClient.TestState.CONFIG_CHANGED;
        }
        String last = sp.getString(K_LAST_STATE_PREFIX + p, null);
        if (last != null && !last.isEmpty()) {
            try {
                CollectionsAiClient.TestState st = CollectionsAiClient.TestState.valueOf(last);
                if (st != CollectionsAiClient.TestState.CONNECTING
                        && st != CollectionsAiClient.TestState.VERIFIED) {
                    return st;
                }
            } catch (Throwable ignored) {}
        }
        return CollectionsAiClient.TestState.NOT_TESTED;
    }

    static long getVerifiedAtMs(Context ctx, String providerId) {
        return vault(ctx).getLong(K_VERIFIED_AT_PREFIX + normalizeProvider(providerId), 0L);
    }

    /** Calm compact entry summary shown on the Galaxy AI tab. */
    static String buildEntrySummary(Context ctx) {
        if (ctx == null) return "Connect an AI provider";
        String provider = getActiveProvider(ctx);
        String label = providerDisplayName(provider);
        if (!hasApiKey(ctx, provider)) {
            return "Connect your own AI provider (optional)";
        }
        CollectionsAiClient.TestState st = resolveStoredState(ctx, provider);
        if (st == CollectionsAiClient.TestState.VERIFIED) {
            return label + " \u00b7 Connection verified";
        }
        if (st == CollectionsAiClient.TestState.CONFIG_CHANGED) {
            return label + " \u00b7 Test connection again";
        }
        return label + " \u00b7 " + getMaskedKeySummary(ctx, provider);
    }

    // ---- Pure-Java testable helpers ----

    static String extractLast4(String rawKey) {
        if (rawKey == null) return "";
        String t = rawKey.trim();
        if (t.length() <= 4) return t;
        return t.substring(t.length() - 4);
    }

    static String formatSavedMask(String last4) {
        if (last4 == null || last4.trim().isEmpty()) return "Saved";
        return "Saved \u00b7 ending " + last4.trim();
    }

    static String maskKeyLast4(String rawKey) {
        if (rawKey == null || rawKey.trim().isEmpty()) return "Not added";
        return formatSavedMask(extractLast4(rawKey));
    }

    /**
     * Pure-Java fingerprint over provider, model, custom endpoint, and key generation.
     * Any change to those fields produces a different fingerprint and invalidates prior verification.
     */
    static String computeConfigFingerprint(String provider, String model, String endpoint,
                                           String last4, int keyGeneration) {
        String joined = (provider == null ? "" : provider.trim().toLowerCase(Locale.ROOT))
                + "|" + (model == null ? "" : model.trim())
                + "|" + (endpoint == null ? "" : endpoint.trim())
                + "|" + (last4 == null ? "" : last4.trim())
                + "|" + keyGeneration;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(joined.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(16);
            for (int i = 0; i < 8 && i < hash.length; i++) {
                sb.append(String.format(Locale.ROOT, "%02x", hash[i] & 0xff));
            }
            return sb.toString();
        } catch (Throwable ignored) {
            return Integer.toHexString(joined.hashCode());
        }
    }

    /** Validates HTTPS custom OpenAI-compatible base URLs strictly (rejects plaintext HTTP, whitespace, or blank hosts). */
    static boolean isValidHttpsEndpoint(String url) {
        if (url == null) return false;
        String t = url.trim();
        if (!t.startsWith("https://")) return false;
        if (t.contains(" ") || t.contains("\n") || t.contains("\r") || t.contains("\t")) return false;
        String rest = t.substring("https://".length());
        int slash = rest.indexOf('/');
        String hostPort = slash >= 0 ? rest.substring(0, slash) : rest;
        if (hostPort.isEmpty() || hostPort.startsWith(".") || hostPort.endsWith(".")) return false;
        int colon = hostPort.indexOf(':');
        String host = colon >= 0 ? hostPort.substring(0, colon) : hostPort;
        return !host.isEmpty() && host.contains(".");
    }
}
