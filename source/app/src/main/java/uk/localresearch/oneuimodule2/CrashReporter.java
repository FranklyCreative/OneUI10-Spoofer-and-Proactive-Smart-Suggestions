package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Build;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

import javax.net.ssl.HttpsURLConnection;

/**
 * Privacy-first, zero-GMS, opt-in crash reporter backed by an optional Cloudflare Worker endpoint.
 * Zero secrets are embedded in the APK. Uncaught exceptions write a strictly sanitized JSON file
 * to cacheDir/pending_crash.json containing ONLY technical crash metadata (never serials, IPs,
 * file paths, emails, account names, or notification content).
 */
final class CrashReporter {

    static final String PENDING_FILE_NAME = "pending_crash.json";
    static final int MAX_STACK_CHARS = 8192;
    static final int MAX_PAYLOAD_BYTES = 16 * 1024;
    private static final int CONNECT_TIMEOUT_MS = 6000;
    private static final int READ_TIMEOUT_MS = 6000;
    private static final int MAX_RESPONSE_BYTES = 8 * 1024;
    private static final long MAX_PENDING_AGE_MS = 7L * 24L * 60L * 60L * 1000L;
    private static final String PREF_META = "crash_reporter_meta";
    private static final String K_LAST_STATUS = "last_status";
    private static final String K_LAST_AT = "last_at_ms";

    // Strict PII redaction patterns (pure Java for deterministic JVM unit tests)
    private static final Pattern EMAIL_RE = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern WIN_PATH_RE = Pattern.compile("(?i)[A-Z]:[\\\\/][^\\s\"'<>|:,;)]+");
    private static final Pattern UNIX_PATH_RE = Pattern.compile(
            "(?<![A-Za-z0-9_.-])/(?:Users|home|storage|sdcard|mnt|data/user(?:_de)?|data/data|data/app|data/local)/[^\\s\"'<>|:,;)]+");
    private static final Pattern MAC_ADDR_RE = Pattern.compile("\\b(?:[0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}\\b");
    private static final Pattern INTL_PHONE_RE = Pattern.compile("(?<![A-Za-z0-9_+])\\+\\d{1,3}[\\s-]?(?:\\d[\\s-]?){5,}\\d\\b");
    private static final Pattern SERIAL_KV_RE = Pattern.compile(
            "(?i)\\b(ro\\.(?:boot\\.)?serialno|serial(?:no|number)?|imei|imsi|android_id)(\\s*[:=]\\s*)[^\\s,;\\]})\"'<>]+");
    private static final Pattern SECRET_KV_RE = Pattern.compile(
            "(?i)\\b(bearer|token|authorization|password|passwd|secret|apikey|api_key|account(?:Name)?|user(?:name)?)(\\s*[:=]\\s*)[^\\s,;\\]})\"'<>]+");
    private static final Pattern NOTIF_KV_RE = Pattern.compile(
            "(?i)\\b(android\\.(?:title|text|subText|bigText|conversationTitle|messages)|tickerText|notif(?:ication)?Text|messageBody)(\\s*[:=]\\s*)[^\\r\\n]+");
    private static final Pattern IPV4_RE = Pattern.compile("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b");
    private static final Pattern IPV6_RE = Pattern.compile("(?i)\\b(?:[0-9a-f]{1,4}:){2,7}[0-9a-f]{1,4}\\b");
    private static final Pattern LONG_NUM_RE = Pattern.compile("\\b\\d{9,}\\b");
    private static final Pattern OBJ_HEX_RE = Pattern.compile("@[0-9a-fA-F]{4,16}\\b");
    private static final Pattern SAFE_MODEL_RE = Pattern.compile("[^A-Za-z0-9 _./+-]");

    private static final AtomicBoolean INSTALLED = new AtomicBoolean(false);

    private CrashReporter() {}

    static final class UploadResult {
        final boolean ok;
        final int httpCode;
        final String message;

        UploadResult(boolean ok, int httpCode, String message) {
            this.ok = ok;
            this.httpCode = httpCode;
            this.message = message;
        }
    }

    /** Installs a chained Thread.UncaughtExceptionHandler once per process. Zero network calls. */
    static void install(Context ctx) {
        if (ctx == null) return;
        if (!INSTALLED.compareAndSet(false, true)) return;
        final Context appCtx = ctx.getApplicationContext();
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            try {
                savePendingCrash(appCtx, throwable);
            } catch (Throwable ignored) {
                // Never mask or replace the original crash
            }
            if (prev != null) {
                prev.uncaughtException(thread, throwable);
            }
        });
    }

    /** Saves a strictly sanitized crash JSON payload to cacheDir/pending_crash.json. */
    static void savePendingCrash(Context ctx, Throwable throwable) {
        if (ctx == null || throwable == null) return;
        try {
            String appVer = BuildConfig.VERSION_NAME;
            long verCode = BuildConfig.VERSION_CODE;
            try {
                PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
                if (pi != null) {
                    if (pi.versionName != null && !pi.versionName.trim().isEmpty()) {
                        appVer = pi.versionName.trim();
                    }
                    verCode = pi.getLongVersionCode();
                }
            } catch (Throwable ignored) {}

            String flavor = BuildConfig.IS_PLAY_FLAVOR ? "play" : "full";
            int oneUiInt = parseIntSafe(CompatChecker.readProp("ro.build.version.oneui"));
            boolean sysUiGuard = SysUiCrashGuard.isPaused(ctx);
            String rawStack = formatThrowable(throwable);
            String payload = buildCrashPayloadJson(
                    appVer, verCode, flavor, Build.VERSION.SDK_INT, oneUiInt,
                    Build.MODEL, rawStack, sysUiGuard);

            File out = pendingFile(ctx);
            if (out == null) return;
            File tmp = new File(out.getParentFile(), PENDING_FILE_NAME + ".tmp");
            try (FileOutputStream fos = new FileOutputStream(tmp, false)) {
                fos.write(payload.getBytes(StandardCharsets.UTF_8));
                fos.flush();
            }
            if (!tmp.renameTo(out)) {
                try (FileOutputStream fos = new FileOutputStream(out, false)) {
                    fos.write(payload.getBytes(StandardCharsets.UTF_8));
                    fos.flush();
                }
                tmp.delete();
            }
        } catch (Throwable ignored) {}
    }

    /** Pure-Java privacy sanitizer removing emails, IPs, paths, serials, phones, tokens, and notification text. */
    static String sanitizeStackTrace(String rawStack) {
        if (rawStack == null || rawStack.isEmpty()) return "";
        String s = rawStack.replace("\r\n", "\n").replace('\r', '\n');
        s = NOTIF_KV_RE.matcher(s).replaceAll("$1$2<redacted-notif>");
        s = EMAIL_RE.matcher(s).replaceAll("<redacted-email>");
        s = WIN_PATH_RE.matcher(s).replaceAll("<redacted-path>");
        s = UNIX_PATH_RE.matcher(s).replaceAll("<redacted-path>");
        s = MAC_ADDR_RE.matcher(s).replaceAll("<redacted-mac>");
        s = INTL_PHONE_RE.matcher(s).replaceAll("<redacted-phone>");
        s = SERIAL_KV_RE.matcher(s).replaceAll("$1$2<redacted-serial>");
        s = SECRET_KV_RE.matcher(s).replaceAll("$1$2<redacted>");
        s = IPV4_RE.matcher(s).replaceAll("<redacted-ip>");
        s = IPV6_RE.matcher(s).replaceAll("<redacted-ip>");
        s = LONG_NUM_RE.matcher(s).replaceAll("<redacted-num>");
        if (s.length() > MAX_STACK_CHARS) {
            s = s.substring(0, MAX_STACK_CHARS - 16) + "\n...(truncated)";
        }
        return s.trim();
    }

    /**
     * Pure-Java deterministic SHA-256 hash of the normalized crash signature (exception class + stack frames,
     * stripping volatile object identity hex codes so identical crashes deduplicate cleanly).
     */
    static String computeStackHash(String sanitizedStack) {
        String norm = sanitizedStack == null ? "" : sanitizedStack.trim();
        norm = OBJ_HEX_RE.matcher(norm).replaceAll("@<hex>");
        StringBuilder sig = new StringBuilder();
        String[] lines = norm.split("\n");
        int frameCount = 0;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;
            if (i == 0 || line.startsWith("Caused by:")) {
                int colon = line.indexOf(':');
                sig.append(colon > 0 ? line.substring(0, colon) : line).append('\n');
            } else if (line.startsWith("at ") && frameCount < 12) {
                sig.append(line).append('\n');
                frameCount++;
            }
        }
        String input = sig.length() > 0 ? sig.toString() : norm;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(String.format(Locale.ROOT, "%02x", b & 0xFF));
            }
            return hex.toString();
        } catch (Throwable t) {
            return String.format(Locale.ROOT, "%016x", (long) input.hashCode() & 0xFFFFFFFFL);
        }
    }

    /**
     * Pure-Java crash JSON payload builder matching the Cloudflare Worker schema.
     * Guarantees UTF-8 encoded size <= MAX_PAYLOAD_BYTES (16 KB) and zero PII fields.
     */
    static String buildCrashPayloadJson(
            String appVersion,
            long versionCode,
            String flavor,
            int sdkInt,
            int oneUiInt,
            String model,
            String rawStack,
            boolean sysUiGuardTriggered) {
        String safeVer = sanitizeShortField(appVersion, "unknown", 32);
        String safeFlavor = "play".equalsIgnoreCase(flavor) ? "play" : "full";
        String safeModel = sanitizeModel(model);
        String cleanStack = sanitizeStackTrace(rawStack);
        String stackHash = computeStackHash(cleanStack);

        String json = serializePayload(safeVer, versionCode, safeFlavor, sdkInt, oneUiInt,
                safeModel, stackHash, cleanStack, sysUiGuardTriggered);
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_PAYLOAD_BYTES) {
            int excess = bytes.length - MAX_PAYLOAD_BYTES + 256;
            int keep = Math.max(256, cleanStack.length() - excess);
            String trimmed = cleanStack.substring(0, Math.min(cleanStack.length(), keep)) + "\n...(trimmed)";
            json = serializePayload(safeVer, versionCode, safeFlavor, sdkInt, oneUiInt,
                    safeModel, stackHash, trimmed, sysUiGuardTriggered);
        }
        return json;
    }

    private static String serializePayload(
            String appVersion, long versionCode, String flavor, int sdkInt, int oneUiInt,
            String model, String stackHash, String sanitizedStack, boolean sysUiGuardTriggered) {
        try {
            JSONObject obj = new JSONObject();
            obj.put("appVersion", appVersion);
            obj.put("versionCode", versionCode);
            obj.put("flavor", flavor);
            obj.put("sdkInt", sdkInt);
            obj.put("oneUiInt", Math.max(0, oneUiInt));
            obj.put("model", model);
            obj.put("stackHash", stackHash);
            obj.put("sanitizedStack", sanitizedStack);
            obj.put("sysUiGuardTriggered", sysUiGuardTriggered);
            return obj.toString();
        } catch (Throwable t) {
            return "{\"appVersion\":\"unknown\",\"versionCode\":0,\"flavor\":\"full\",\"sdkInt\":0,\"oneUiInt\":0,\"model\":\"unknown\",\"stackHash\":\"0000000000000000\",\"sanitizedStack\":\"\",\"sysUiGuardTriggered\":false}";
        }
    }

    static boolean isValidHttpsEndpoint(String url) {
        if (url == null) return false;
        String t = url.trim();
        if (t.isEmpty() || !t.toLowerCase(Locale.ROOT).startsWith("https://")) return false;
        try {
            URL u = new URL(t);
            String host = u.getHost();
            return "https".equalsIgnoreCase(u.getProtocol())
                    && host != null && !host.trim().isEmpty()
                    && u.getUserInfo() == null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    static String getConfiguredEndpoint() {
        String raw = BuildConfig.CRASH_REPORT_URL;
        return raw == null ? "" : raw.trim();
    }

    static File pendingFile(Context ctx) {
        if (ctx == null) return null;
        File dir = ctx.getCacheDir();
        return dir == null ? null : new File(dir, PENDING_FILE_NAME);
    }

    static boolean hasPendingCrash(Context ctx) {
        File f = pendingFile(ctx);
        return f != null && f.isFile() && f.length() > 2L;
    }

    static void deletePendingCrash(Context ctx) {
        File f = pendingFile(ctx);
        if (f != null && f.exists()) {
            try { f.delete(); } catch (Throwable ignored) {}
        }
    }

    static String readPendingCrashJson(Context ctx) {
        File f = pendingFile(ctx);
        if (f == null || !f.isFile() || f.length() <= 2L) return null;
        if (System.currentTimeMillis() - f.lastModified() > MAX_PENDING_AGE_MS) {
            deletePendingCrash(ctx);
            return null;
        }
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[2048];
            int total = 0;
            int n;
            while ((n = fis.read(buf)) > 0 && total < MAX_PAYLOAD_BYTES) {
                int take = Math.min(n, MAX_PAYLOAD_BYTES - total);
                bos.write(buf, 0, take);
                total += take;
            }
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Uploads a sanitized JSON payload once over HTTPS. Call ONLY from a background thread. */
    static UploadResult uploadPayload(String endpointUrl, String jsonPayload) {
        if (!isValidHttpsEndpoint(endpointUrl)) {
            return new UploadResult(false, 0, "Crash report endpoint is not configured in this build.");
        }
        if (jsonPayload == null || jsonPayload.trim().isEmpty()) {
            return new UploadResult(false, 0, "No pending crash report to send.");
        }
        byte[] body = jsonPayload.getBytes(StandardCharsets.UTF_8);
        if (body.length > MAX_PAYLOAD_BYTES) {
            return new UploadResult(false, 0, "Crash report exceeded 16 KB limit.");
        }
        HttpsURLConnection conn = null;
        try {
            URL url = new URL(endpointUrl.trim());
            conn = (HttpsURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setInstanceFollowRedirects(false);
            conn.setDoOutput(true);
            conn.setFixedLengthStreamingMode(body.length);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "FeaturesUnlocker/" + BuildConfig.VERSION_NAME);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(body);
                os.flush();
            }

            int code = conn.getResponseCode();
            drainBounded(code >= 200 && code < 400 ? conn.getInputStream() : conn.getErrorStream());
            if (code >= 200 && code < 300) {
                return new UploadResult(true, code, "Crash report sent (HTTP " + code + ").");
            }
            return new UploadResult(false, code, "Server returned HTTP " + code + ".");
        } catch (Throwable t) {
            String msg = t.getMessage();
            return new UploadResult(false, 0, "Upload failed: "
                    + (msg != null && !msg.isEmpty() ? msg : t.getClass().getSimpleName()));
        } finally {
            if (conn != null) {
                try { conn.disconnect(); } catch (Throwable ignored) {}
            }
        }
    }

    /** Human-readable status summary for the Tools > Privacy & Crash Reports row. */
    static String formatStatusSummary(Context ctx, SharedPreferences prefs) {
        boolean autoOn = prefs != null && prefs.getBoolean(Config.K_AUTO_CRASH_REPORTS, Config.D_AUTO_CRASH_REPORTS);
        boolean pending = hasPendingCrash(ctx);
        boolean endpointSet = isValidHttpsEndpoint(getConfiguredEndpoint());
        if (pending) {
            return "1 pending report saved locally \u00b7 Tap to inspect privacy & status";
        }
        if (!endpointSet) {
            return (autoOn ? "Opt-in enabled" : "Off by default") + " \u00b7 Local-only build (no server URL)";
        }
        return autoOn
                ? "Auto-send enabled \u00b7 Zero PII, zero GMS"
                : "Ask before sending \u00b7 Zero PII, zero GMS";
    }

    /** Detailed status + privacy breakdown displayed in Tools > Report status / Privacy dialog. */
    static String buildPrivacyStatusBody(Context ctx, SharedPreferences prefs) {
        boolean autoOn = prefs != null && prefs.getBoolean(Config.K_AUTO_CRASH_REPORTS, Config.D_AUTO_CRASH_REPORTS);
        boolean pending = hasPendingCrash(ctx);
        String endpoint = getConfiguredEndpoint();
        boolean endpointSet = isValidHttpsEndpoint(endpoint);

        String lastStatus = "No crash reports sent yet.";
        if (ctx != null) {
            SharedPreferences meta = ctx.getSharedPreferences(PREF_META, Context.MODE_PRIVATE);
            String st = meta.getString(K_LAST_STATUS, null);
            long at = meta.getLong(K_LAST_AT, 0L);
            if (st != null && !st.isEmpty()) {
                String time = at > 0L
                        ? new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(at))
                        : "";
                lastStatus = time.isEmpty() ? st : (st + " (" + time + ")");
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Automatic upload: ").append(autoOn ? "Enabled (opt-in)" : "Off (asks before sending)").append("\n");
        sb.append("Pending local crash report: ").append(pending ? "1 waiting in cache" : "None").append("\n");
        sb.append("Upload endpoint: ").append(endpointSet ? "Configured (HTTPS Cloudflare Worker)" : "Not configured in this build").append("\n");
        sb.append("Last status: ").append(lastStatus).append("\n\n");
        sb.append("What is included ONLY after an uncaught app crash:\n");
        sb.append("\u2022 App version, versionCode, and flavor (full/play)\n");
        sb.append("\u2022 Android SDK level, One UI version, and device model\n");
        sb.append("\u2022 Stack hash, redacted stack trace, and System UI guard flag\n\n");
        sb.append("NEVER collected or transmitted:\n");
        sb.append("\u2022 Zero serial numbers, IMEI, IP addresses, or MAC addresses\n");
        sb.append("\u2022 Zero file paths, emails, account names, or tokens\n");
        sb.append("\u2022 Zero notification content, messages, or Gemma prompts\n");
        sb.append("\u2022 Zero Google Mobile Services (GMS), analytics, or ad IDs");
        return sb.toString();
    }

    static void recordStatus(Context ctx, String status) {
        if (ctx == null) return;
        try {
            ctx.getSharedPreferences(PREF_META, Context.MODE_PRIVATE)
                    .edit()
                    .putString(K_LAST_STATUS, status)
                    .putLong(K_LAST_AT, System.currentTimeMillis())
                    .apply();
        } catch (Throwable ignored) {}
    }

    private static void drainBounded(InputStream in) {
        if (in == null) return;
        try (InputStream s = in) {
            byte[] buf = new byte[1024];
            int total = 0;
            int n;
            while ((n = s.read(buf)) > 0 && total < MAX_RESPONSE_BYTES) {
                total += n;
            }
        } catch (Throwable ignored) {}
    }

    private static String formatThrowable(Throwable t) {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        t.printStackTrace(pw);
        pw.flush();
        return sw.toString();
    }

    private static String sanitizeModel(String model) {
        if (model == null) return "unknown";
        String s = SAFE_MODEL_RE.matcher(model.trim()).replaceAll("");
        if (s.isEmpty()) return "unknown";
        return s.length() > 48 ? s.substring(0, 48).trim() : s;
    }

    private static String sanitizeShortField(String val, String fallback, int maxLen) {
        if (val == null) return fallback;
        String s = val.trim();
        if (s.isEmpty()) return fallback;
        return s.length() > maxLen ? s.substring(0, maxLen) : s;
    }

    private static int parseIntSafe(String s) {
        if (s == null) return 0;
        try {
            return Integer.parseInt(s.trim());
        } catch (Throwable ignored) {
            return 0;
        }
    }
}
