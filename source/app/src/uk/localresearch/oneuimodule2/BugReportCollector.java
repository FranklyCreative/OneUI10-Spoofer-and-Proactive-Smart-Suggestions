package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Opt-in, zero-PII diagnostic and installed-APK version collector to help troubleshoot
 * device differences and plan module updates. Never runs or uploads automatically.
 */
final class BugReportCollector {
    private static final Pattern EMAIL_RE = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern IPV4_RE = Pattern.compile("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b");
    private static final Pattern LONG_NUM_RE = Pattern.compile("\\b\\d{9,}\\b");
    private static final int MAX_LOG_LINES = 60;
    private static final int MAX_ISSUE_URL_BODY = 3500;

    private BugReportCollector() {}

    /** Redacts emails, IPv4 addresses, and 9+ digit sequences from log lines before display or sharing. */
    static String sanitizeLogLine(String line) {
        if (line == null) return "";
        String s = EMAIL_RE.matcher(line).replaceAll("<redacted-email>");
        s = IPV4_RE.matcher(s).replaceAll("<redacted-ip>");
        s = LONG_NUM_RE.matcher(s).replaceAll("<redacted-num>");
        return s;
    }

    /** Builds a pre-filled GitHub Issue URL with bounded body length so browsers always open it cleanly. */
    static String buildGitHubIssueUrl(String title, String body) {
        String safeTitle = title == null ? "Bug / APK Compatibility Report" : title;
        String safeBody = body == null ? "" : body;
        if (safeBody.length() > MAX_ISSUE_URL_BODY) {
            safeBody = safeBody.substring(0, MAX_ISSUE_URL_BODY) + "\n\n... (truncated for URL; paste full copied report here)";
        }
        try {
            return Config.URL_NEW_ISSUE
                    + "?title=" + URLEncoder.encode(safeTitle, StandardCharsets.UTF_8.name())
                    + "&body=" + URLEncoder.encode(safeBody, StandardCharsets.UTF_8.name());
        } catch (Throwable t) {
            return Config.URL_NEW_ISSUE;
        }
    }

    /** Collects device, module settings, installed target APK versions, and recent sanitized module logs. */
    static String collect(Context ctx, String installedVer, long installedCode,
                          boolean worldReadable, boolean moduleActive, SharedPreferences prefs) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Features Unlocker Diagnostic & APK Report ===\n");
        sb.append("Module: ").append(Config.PKG).append(" v").append(installedVer)
                .append(" (code ").append(installedCode).append(")\n");
        sb.append("Settings sharing (XSharedPreferences): ").append(worldReadable ? "OK" : "NOT_AVAILABLE").append("\n");
        sb.append("Self isModuleActive(): ").append(moduleActive).append("\n\n");

        sb.append("[Device & Firmware]\n");
        sb.append("Manufacturer / Model: ").append(safe(Build.MANUFACTURER)).append(" / ").append(safe(Build.MODEL)).append("\n");
        sb.append("Device / Product: ").append(safe(Build.DEVICE)).append(" / ").append(safe(Build.PRODUCT)).append("\n");
        sb.append("Build Display: ").append(safe(Build.DISPLAY)).append("\n");
        sb.append("Android: ").append(safe(Build.VERSION.RELEASE)).append(" (SDK ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("Real One UI / SEP: ").append(prop("ro.build.version.oneui"))
                .append(" / ").append(prop("ro.build.version.sep"))
                .append(" (SEM_PLATFORM_INT=").append(semPlatformInt()).append(")\n");
        sb.append("Real SemFloatingFeature AI_VERSION: ").append(realAiVersion()).append("\n");
        sb.append("Real persist.debug.sysui.headline: ").append(prop(Config.PROP_SYSUI_HEADLINE)).append("\n\n");

        sb.append("[Saved Module Settings]\n");
        if (prefs != null) {
            sb.append("enabled=").append(prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED))
                    .append(", oneui=").append(prefs.getInt(Config.K_ONEUI, Config.D_ONEUI))
                    .append(", sep=").append(prefs.getInt(Config.K_SEP, Config.D_SEP))
                    .append(", features=").append(prefs.getBoolean(Config.K_FEATURES, Config.D_FEATURES))
                    .append(", getprop=").append(prefs.getBoolean(Config.K_GETPROP, Config.D_GETPROP)).append("\n");
            sb.append("aiVersionOn=").append(prefs.getBoolean(Config.K_AI_VERSION_ON, Config.D_AI_VERSION_ON))
                    .append(", aiVersion=").append(prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION))
                    .append(", sysuiHeadline=").append(prefs.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE))
                    .append(", modelOn=").append(prefs.getBoolean(Config.K_MODEL_ON, Config.D_MODEL_ON))
                    .append(", anyScoped=").append(prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED))
                    .append(", verbose=").append(prefs.getBoolean(Config.K_VERBOSE, Config.D_VERBOSE)).append("\n");
            List<String> enabledPresets = new ArrayList<>();
            for (Map.Entry<String, Boolean> e : Config.PRESET_DEFAULTS.entrySet()) {
                if (prefs.getBoolean(Config.K_PRESET_PREFIX + e.getKey(), Boolean.TRUE.equals(e.getValue()))) {
                    enabledPresets.add(e.getKey());
                }
            }
            sb.append("enabledPresets=").append(String.join(", ", enabledPresets)).append("\n\n");
        } else {
            sb.append("prefs unavailable\n\n");
        }

        sb.append("[Installed Target APKs]\n");
        PackageManager pm = ctx != null ? ctx.getPackageManager() : null;
        if (pm != null) {
            for (String pkg : Config.DIAGNOSTIC_PACKAGES) {
                try {
                    PackageInfo pi = pm.getPackageInfo(pkg, 0);
                    int tSdk = pi.applicationInfo != null ? pi.applicationInfo.targetSdkVersion : -1;
                    sb.append(pkg).append(": v").append(safe(pi.versionName))
                            .append(" (code ").append(pi.getLongVersionCode())
                            .append(", targetSdk ").append(tSdk).append(")\n");
                } catch (Throwable t) {
                    sb.append(pkg).append(": not installed\n");
                }
            }
        }
        sb.append("\n[Recent Sanitized Module Logs]\n");
        List<String> logs = readRecentModuleLogs();
        if (logs.isEmpty()) {
            sb.append("(no recent module log lines in app logcat buffer)\n");
        } else {
            for (String line : logs) {
                sb.append(line).append("\n");
            }
        }
        return sb.toString();
    }

    private static List<String> readRecentModuleLogs() {
        List<String> out = new ArrayList<>();
        Process p = null;
        try {
            p = new ProcessBuilder(
                    "logcat", "-d", "-t", String.valueOf(MAX_LOG_LINES),
                    "-s", "OneUI10Spoof:V", "OneUI10SysUiReplies:V", "OneUI10Gemma:V", "OneUI10Suggest:V"
            ).redirectErrorStream(true).start();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = br.readLine()) != null && out.size() < MAX_LOG_LINES) {
                    if (line.startsWith("--------- beginning of")) continue;
                    out.add(sanitizeLogLine(line));
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (p != null) { try { p.destroy(); } catch (Throwable ignored) {} }
        }
        return out;
    }

    private static String safe(String s) {
        return (s == null || s.trim().isEmpty()) ? "unset" : s.trim();
    }

    private static String prop(String key) {
        Process p = null;
        try {
            p = new ProcessBuilder("/system/bin/getprop", key).start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String s = r.readLine();
                return s == null || s.trim().isEmpty() ? "unset" : s.trim();
            }
        } catch (Throwable t) {
            return "?";
        } finally {
            if (p != null) { try { p.destroy(); } catch (Throwable ignored) {} }
        }
    }

    private static String semPlatformInt() {
        try { return String.valueOf(Build.VERSION.class.getField("SEM_PLATFORM_INT").getInt(null)); }
        catch (Throwable t) { return "n/a"; }
    }

    private static String realAiVersion() {
        try {
            Class<?> cls = Class.forName("com.samsung.android.feature.SemFloatingFeature");
            Object inst = cls.getMethod("getInstance").invoke(null);
            Object v = cls.getMethod("getInt", String.class).invoke(inst, Config.FF_AI_VERSION);
            return String.valueOf(v);
        } catch (Throwable t) {
            return "n/a";
        }
    }
}
