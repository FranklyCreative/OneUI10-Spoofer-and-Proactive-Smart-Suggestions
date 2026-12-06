package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Opt-in diagnostic and installed-APK version collector to help troubleshoot
 * device differences and plan module updates. Never runs or uploads automatically,
 * and never calls su unless the user explicitly invokes an opt-in root log method.
 */
final class BugReportCollector {
    private static final Pattern EMAIL_RE = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern WIN_USER_PATH_RE = Pattern.compile("(?i)[A-Z]:[\\\\/]Users[\\\\/][^\\s\"'<>|]+");
    private static final Pattern MAC_USER_PATH_RE = Pattern.compile("(?<![A-Za-z0-9_.-])/Users/[^\\s\"'<>|]+");
    private static final Pattern MAC_ADDR_RE = Pattern.compile("\\b(?:[0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}\\b");
    private static final Pattern INTL_PHONE_RE = Pattern.compile("(?<![A-Za-z0-9_+])\\+\\d{1,3}[\\s-]?(?:\\d[\\s-]?){5,}\\d\\b");
    private static final Pattern SERIAL_KV_RE = Pattern.compile("(?i)\\b(ro\\.(?:boot\\.)?serialno|serial(?:no|number)?)(\\s*[:=]\\s*)[A-Za-z0-9_-]{6,24}\\b");
    private static final Pattern IPV4_RE = Pattern.compile("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b");
    private static final Pattern LONG_NUM_RE = Pattern.compile("\\b\\d{9,}\\b");
    private static final int MAX_LOG_LINES = 60;
    private static final int MAX_FILTERED_LOG_LINES = 200;
    private static final int MAX_ISSUE_URL_BODY = 3500;
    private static final long LOGCAT_TIMEOUT_SEC = 10L;
    private static final long ROOT_CHECK_TIMEOUT_SEC = 15L;
    private static final long GETPROP_TIMEOUT_SEC = 5L;

    private BugReportCollector() {}

    /**
     * Redacts emails, local Windows/macOS user paths, MAC addresses, international phone numbers,
     * device serial key/value fields, IPv4 addresses, and 9+ digit sequences from log lines before display or sharing.
     */
    static String sanitizeLogLine(String line) {
        if (line == null) return "";
        String s = EMAIL_RE.matcher(line).replaceAll("<redacted-email>");
        s = WIN_USER_PATH_RE.matcher(s).replaceAll("<redacted-path>");
        s = MAC_USER_PATH_RE.matcher(s).replaceAll("<redacted-path>");
        s = MAC_ADDR_RE.matcher(s).replaceAll("<redacted-mac>");
        s = INTL_PHONE_RE.matcher(s).replaceAll("<redacted-phone>");
        s = SERIAL_KV_RE.matcher(s).replaceAll("$1$2<redacted-serial>");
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

    /** Collects device, module settings, installed target APK versions, and recent sanitized module logs (zero su). */
    static String collect(Context ctx, String installedVer, long installedCode,
                          boolean worldReadable, boolean moduleActive, SharedPreferences prefs) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Features Unlocker Diagnostic & APK Report ===\n");
        sb.append("Module: ").append(Config.PKG).append(" v").append(installedVer)
                .append(" (code ").append(installedCode).append(")\n");
        sb.append("Settings sharing check: ").append(worldReadable ? "available" : "unavailable").append(" (does not verify access in target processes)\n");
        sb.append("Module hook in this process: ").append(moduleActive).append(" (does not verify target scope)\n\n");

        sb.append("[Device & Firmware]\n");
        sb.append("Manufacturer / Model: ").append(safe(Build.MANUFACTURER)).append(" / ").append(safe(Build.MODEL)).append("\n");
        sb.append("Device / Product: ").append(safe(Build.DEVICE)).append(" / ").append(safe(Build.PRODUCT)).append("\n");
        sb.append("Build Display: ").append(safe(Build.DISPLAY)).append("\n");
        sb.append("Android: ").append(safe(Build.VERSION.RELEASE)).append(" (SDK ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("System properties release / SDK: ").append(prop("ro.build.version.release"))
                .append(" / ").append(prop("ro.build.version.sdk"))
                .append(" (values can be changed by other modules)\n");
        sb.append("Real One UI / SEP: ").append(prop("ro.build.version.oneui"))
                .append(" / ").append(prop("ro.build.version.sep"))
                .append(" (SEM_PLATFORM_INT=").append(semPlatformInt()).append(")\n");
        sb.append("SemFloatingFeature COMMON AI_VERSION: ").append(realAiVersion(Config.FF_AI_VERSION)).append("\n");
        sb.append("SemFloatingFeature FRAMEWORK AI_VERSION: ").append(realAiVersion(Config.FF_FRAMEWORK_AI_VERSION)).append("\n");
        sb.append("SemFloatingFeature COMMON_SUPPORT_BIXBY: ").append(realFloatingFeatureString(Config.FF_COMMON_SUPPORT_BIXBY)).append("\n");
        sb.append("SemFloatingFeature COMMON_CONFIG_SEP_CATEGORY: ").append(realFloatingFeatureString(Config.FF_COMMON_SEP_CATEGORY)).append("\n");
        sb.append("SemFloatingFeature COMMON_CONFIG_AWESOME_INTELLIGENCE: ").append(realFloatingFeatureString(Config.FF_COMMON_AWESOME_INTEL)).append("\n");
        sb.append("SemFloatingFeature FRAMEWORK_SUPPORT_PERSONALIZED_DATA_CORE: ").append(realFloatingFeatureString(Config.FF_FRAMEWORK_PDC)).append("\n");
        sb.append("SemFloatingFeature NOW_NUDGE_VERSION: ").append(realFloatingFeatureString(Config.FF_FRAMEWORK_NOW_NUDGE)).append("\n");
        sb.append("Floating feature XML status: ").append(FloatingFeaturePatchHelper.probeReadOnly().shortLabel()).append("\n");
        sb.append("Real persist.debug.sysui.headline: ").append(prop(Config.PROP_SYSUI_HEADLINE)).append("\n\n");

        sb.append(collectAskBixbyGateSection(ctx)).append("\n");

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
            sb.append("writingTranscriptBixby=").append(prefs.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE))
                    .append(", photoAssist=").append(prefs.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER))
                    .append(", healthAssist=").append(prefs.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST))
                    .append(", nowSuite=").append(prefs.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE))
                    .append(", edgeGlow=").append(prefs.getBoolean(Config.K_EDGE_GLOW, Config.D_EDGE_GLOW)).append("\n");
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
                } catch (PackageManager.NameNotFoundException t) {
                    sb.append(pkg).append(": not installed\n");
                } catch (Throwable t) {
                    sb.append(pkg).append(": lookup failed (installation unknown)\n");
                }
            }
        }
        sb.append("\n[Recent Sanitized Module Logs]\n");
        sb.append("These are module log lines visible to this app, not target-app crash traces. ")
                .append("An empty list does not prove that no crash occurred.\n");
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

    /**
     * Pure-Java sanitizer and filter for log lines (capped at MAX_FILTERED_LOG_LINES = 200).
     * Supports filter values: "all", "spoof", "errors".
     */
    static List<String> filterLogLines(List<String> rawLines, String filter) {
        List<String> out = new ArrayList<>();
        if (rawLines == null || rawLines.isEmpty()) return out;
        String mode = filter == null ? "all" : filter.trim().toLowerCase(Locale.ROOT);
        for (String raw : rawLines) {
            if (out.size() >= MAX_FILTERED_LOG_LINES) break;
            if (raw == null) continue;
            if (raw.startsWith("--------- beginning of")) continue;
            String clean = sanitizeLogLine(raw).trim();
            if (clean.isEmpty()) continue;
            if ("spoof".equals(mode)) {
                String lo = clean.toLowerCase(Locale.ROOT);
                if (clean.contains("[FeaturesUnlocker]")
                        || clean.contains("OneUI10Spoof") || clean.contains("OneUI10SysUiReplies")
                        || lo.contains("spoof") || lo.contains("floatingfeature")
                        || clean.contains("Xposed") || clean.contains("LSPosed")) {
                    out.add(clean);
                }
            } else if ("errors".equals(mode)) {
                String lo = clean.toLowerCase(Locale.ROOT);
                if (clean.contains(" E ") || clean.contains(" E/") || clean.contains(" F ") || clean.contains(" F/")
                        || clean.contains("FATAL EXCEPTION") || clean.contains("AndroidRuntime")
                        || lo.contains("exception") || lo.contains("error") || lo.contains("crash")
                        || lo.contains("failed")) {
                    out.add(clean);
                }
            } else {
                out.add(clean);
            }
        }
        return out;
    }

    /**
     * Collects sanitized logs filtered by "all", "spoof", or "errors" (capped at 200 lines).
     * Only passes through su when useRoot == true (strictly opt-in via user tap!).
     */
    static List<String> collectFilteredLogs(String filterMode, boolean useRoot) {
        return collectFilteredLogs(useRoot, filterMode);
    }

    /**
     * Collects sanitized logs filtered by "all", "spoof", or "errors" (capped at 200 lines).
     * Only passes through su when useRoot == true (strictly opt-in via user tap!).
     */
    static List<String> collectFilteredLogs(boolean useRoot, String filter) {
        List<String> raw = useRoot
                ? readRootRawLogs(filter, MAX_FILTERED_LOG_LINES)
                : readAppRawLogs(MAX_FILTERED_LOG_LINES);
        return filterLogLines(raw, filter);
    }

    /**
     * Opt-in root log collector invoked ONLY when the user explicitly taps "Include root crash logs (su)".
     * Never called automatically during collect() or startup.
     */
    static String collectRootLogs() {
        if (!hasRootAccess()) {
            return "[Opt-in Root Crash & Hook Logs]\n"
                    + "Root permission was not granted. Grant root in KernelSU or Magisk to include system-wide crash and hook logs.\n";
        }
        List<String> lines = collectFilteredLogs("all", true);
        StringBuilder sb = new StringBuilder();
        sb.append("[Ask Bixby Live Root Probes (su)]\n");
        sb.append("Live LaunchBixbyProvider getVersion (su): ").append(runSanitizedRootProbe(
                "content call --uri content://com.samsung.android.bixby.agent.launchbixbyprovider --method getVersion")).append("\n");
        sb.append("Live bixby_provision_completed (su): ").append(runSanitizedRootProbe(
                "content query --uri content://com.samsung.android.bixby.agent.common.settings.public/bixby_provision_completed")).append("\n\n");
        sb.append("[Opt-in Root Crash & Hook Logs (Sanitized)]\n");
        if (lines.isEmpty()) {
            sb.append("(no matching module, Xposed, or crash lines in system logcat buffer)\n");
        } else {
            for (String line : lines) {
                sb.append(line).append("\n");
            }
        }
        return sb.toString();
    }

    private static List<String> readRecentModuleLogs() {
        List<String> filtered = filterLogLines(readAppRawLogs(MAX_LOG_LINES), "all");
        return filtered.size() > MAX_LOG_LINES ? filtered.subList(0, MAX_LOG_LINES) : filtered;
    }

    private static final class ProcResult {
        final int exitCode;
        final List<String> lines;
        ProcResult(int exitCode, List<String> lines) {
            this.exitCode = exitCode;
            this.lines = lines;
        }
    }

    private static ProcResult runBoundedLines(String[] argv, final int maxLines, long timeoutSec, boolean mergeErr) {
        final int cap = Math.max(1, maxLines);
        final List<String> out = new ArrayList<>();
        Process p = null;
        try {
            ProcessBuilder pb = new ProcessBuilder(argv);
            if (mergeErr) pb.redirectErrorStream(true);
            p = pb.start();
            final Process proc = p;
            try { proc.getOutputStream().close(); } catch (Throwable ignored) {}
            Thread reader = new Thread(() -> {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (out.size() < cap) {
                            out.add(line);
                        }
                    }
                } catch (Throwable ignored) {}
            }, "bugreport-exec");
            reader.setDaemon(true);
            reader.start();

            boolean finished = proc.waitFor(timeoutSec, TimeUnit.SECONDS);
            if (!finished) {
                proc.destroyForcibly();
                try { reader.join(1000L); } catch (InterruptedException ignored) {}
                return new ProcResult(-2, out);
            }
            try { reader.join(1500L); } catch (InterruptedException ignored) {}
            return new ProcResult(proc.exitValue(), out);
        } catch (Throwable ignored) {
            if (p != null) { try { p.destroyForcibly(); } catch (Throwable ignored2) {} }
            return new ProcResult(-1, out);
        } finally {
            if (p != null) {
                try { p.getInputStream().close(); } catch (Throwable ignored) {}
                try { p.getOutputStream().close(); } catch (Throwable ignored) {}
                try { p.getErrorStream().close(); } catch (Throwable ignored) {}
                if (p.isAlive()) { try { p.destroyForcibly(); } catch (Throwable ignored) {} }
            }
        }
    }

    private static List<String> readAppRawLogs(int maxLines) {
        int cap = Math.max(1, Math.min(maxLines, MAX_FILTERED_LOG_LINES));
        return runBoundedLines(new String[]{
                "logcat", "-d", "-t", String.valueOf(cap),
                "-s", "OneUI10Spoof:V", "OneUI10SysUiReplies:V", "OneUI10Gemma:V", "OneUI10Suggest:V"
        }, cap, LOGCAT_TIMEOUT_SEC, true).lines;
    }

    private static boolean hasRootAccess() {
        ProcResult r = runBoundedLines(new String[]{"su", "-c", "id"}, 16, ROOT_CHECK_TIMEOUT_SEC, true);
        if (r.exitCode != 0) return false;
        for (String line : r.lines) {
            if (line != null && line.contains("uid=0")) return true;
        }
        return false;
    }

    private static List<String> readRootRawLogs(String filter, int maxLines) {
        int cap = Math.max(1, Math.min(maxLines, MAX_FILTERED_LOG_LINES));
        String mode = filter == null ? "all" : filter.trim().toLowerCase(Locale.ROOT);
        String logcatCmd;
        if ("errors".equals(mode)) {
            logcatCmd = "logcat -d -t " + cap
                    + " -s AndroidRuntime:E OneUI10Spoof:W OneUI10SysUiReplies:W OneUI10Gemma:W OneUI10Suggest:W LSPosed-Bridge:E";
        } else if ("spoof".equals(mode)) {
            logcatCmd = "logcat -d -t " + cap
                    + " -s OneUI10Spoof:V OneUI10SysUiReplies:V LSPosed:I LSPosed-Bridge:I Xposed:I BixbyUtils:V LaunchBixbyProvider:V";
        } else {
            logcatCmd = "logcat -d -t " + cap
                    + " -s OneUI10Spoof:V OneUI10SysUiReplies:V OneUI10Gemma:V OneUI10Suggest:V AndroidRuntime:E LSPosed-Bridge:W BixbyUtils:V LaunchBixbyProvider:V";
        }
        return runBoundedLines(new String[]{"su", "-c", logcatCmd}, cap, LOGCAT_TIMEOUT_SEC, true).lines;
    }

    private static String safe(String s) {
        return (s == null || s.trim().isEmpty()) ? "unset" : s.trim();
    }

    private static String prop(String key) {
        ProcResult r = runBoundedLines(new String[]{"/system/bin/getprop", key}, 1, GETPROP_TIMEOUT_SEC, false);
        if (r.exitCode < 0) return "?";
        if (r.lines.isEmpty()) return "unset";
        String s = r.lines.get(0);
        return s == null || s.trim().isEmpty() ? "unset" : s.trim();
    }

    private static String semPlatformInt() {
        try { return String.valueOf(Build.VERSION.class.getField("SEM_PLATFORM_INT").getInt(null)); }
        catch (Throwable t) { return "n/a"; }
    }

    static String formatAiVersion(int value) {
        return value < 0 ? "unavailable or unset" : String.valueOf(value);
    }

    private static String realAiVersion(String key) {
        try {
            Class<?> cls = Class.forName("com.samsung.android.feature.SemFloatingFeature");
            Object inst = cls.getMethod("getInstance").invoke(null);
            Object v = cls.getMethod("getInt", String.class, int.class).invoke(inst, key, -1);
            return v instanceof Integer ? formatAiVersion((Integer) v) : "unavailable";
        } catch (Throwable t) {
            return "n/a";
        }
    }

    private static String realFloatingFeatureString(String key) {
        try {
            Class<?> cls = Class.forName("com.samsung.android.feature.SemFloatingFeature");
            Object inst = cls.getMethod("getInstance").invoke(null);
            Object v;
            try {
                v = cls.getMethod("getString", String.class, String.class).invoke(inst, key, "");
            } catch (NoSuchMethodException e) {
                v = cls.getMethod("getString", String.class).invoke(inst, key);
            }
            if (v == null) return "unset";
            String s = v.toString().trim();
            return s.isEmpty() ? "(empty)" : s;
        } catch (Throwable t) {
            return "n/a";
        }
    }

    /** Classifies an installed package's system/priv-app vs user install tier without leaking full paths. */
    static String classifyInstallTier(int appFlags, String sourceDir) {
        boolean isSystem = (appFlags & ApplicationInfo.FLAG_SYSTEM) != 0;
        boolean isUpdatedSystem = (appFlags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
        String path = sourceDir == null ? "" : sourceDir.trim();
        boolean isPrivPath = path.startsWith("/system/priv-app/")
                || path.startsWith("/product/priv-app/")
                || path.startsWith("/system_ext/priv-app/")
                || path.startsWith("/vendor/priv-app/");
        boolean isSystemAppPath = path.startsWith("/system/app/")
                || path.startsWith("/product/app/")
                || path.startsWith("/system_ext/app/")
                || path.startsWith("/vendor/app/");
        if (isPrivPath) {
            return isUpdatedSystem ? "system/priv-app (updated)" : "system/priv-app";
        }
        if (isSystemAppPath) {
            return isUpdatedSystem ? "system/app (updated)" : "system/app";
        }
        if (isUpdatedSystem) {
            return "system/priv-app (updated)";
        }
        if (isSystem) {
            return "system/app";
        }
        return "user /data/app (missing priv-app permissions)";
    }

    /** Pure-Java formatter for the Ask Bixby 3-Gate Diagnostics section. */
    static String summarizeAskBixbyGate(int realAiVersion, boolean xmlPatchedOrMounted, String sepCategory,
                                        String bixbyTier, boolean launchProviderFound, boolean settingsProviderFound,
                                        boolean sigMatch, boolean launchPermGranted, boolean readPubPermGranted) {
        StringBuilder sb = new StringBuilder();
        sb.append("[Ask Bixby 3-Gate Diagnostics]\n");
        String gate1State;
        if (realAiVersion >= 20271) {
            gate1State = "OK (real=" + realAiVersion + ")";
        } else if (xmlPatchedOrMounted) {
            gate1State = "Live XML patch active (real=" + formatAiVersion(realAiVersion) + ")";
        } else {
            gate1State = "real=" + formatAiVersion(realAiVersion) + " -> needs Live XML Patcher or SmartCapture hook";
        }
        sb.append("Gate 1 (AI_VERSION >= 20271): ").append(gate1State).append("\n");

        String tierLabel = (bixbyTier == null || bixbyTier.trim().isEmpty()) ? "not installed" : bixbyTier.trim();
        sb.append("Gate 2 (Bixby install tier): ").append(tierLabel).append("\n");
        sb.append("Gate 2 (Providers): LaunchBixbyProvider=").append(launchProviderFound ? "found" : "missing")
                .append(", SettingsPublicProvider=").append(settingsProviderFound ? "found" : "missing")
                .append(", SmartCapture/Bixby sig=").append(sigMatch ? "MATCH" : "MISMATCH").append("\n");
        sb.append("Gate 2 (SmartCapture perms): LAUNCH_BIXBY_VOICE=").append(launchPermGranted ? "GRANTED" : "DENIED")
                .append(", READ_PUBLIC_SETTINGS=").append(readPubPermGranted ? "GRANTED" : "DENIED").append("\n");

        String sepClean = (sepCategory == null || sepCategory.trim().isEmpty()) ? "unset" : sepCategory.trim();
        boolean sepLite = CompatChecker.isSepLiteCategory(sepClean);
        sb.append("Gate 3 (SEP category): ").append(sepClean)
                .append(sepLite ? " -> A-series sep_lite detected (enable sep_basic boost in Live XML Patcher)" : "")
                .append("\n");
        sb.append("Gate 3 (Onboarding): tap Include root crash logs (su) to probe getVersion and bixby_provision_completed live.\n");
        return sb.toString();
    }

    private static String collectAskBixbyGateSection(Context ctx) {
        int realAi = CompatChecker.readRealAiVersion();
        FloatingFeaturePatchHelper.PatchStatus ff = FloatingFeaturePatchHelper.probeReadOnly();
        boolean xmlReady = ff.aiPatched || ff.bindMounted;
        String sepCat = realFloatingFeatureString(Config.FF_COMMON_SEP_CATEGORY);

        String bixbyTier = "not installed";
        boolean launchProv = false;
        boolean settingsProv = false;
        boolean sigMatch = false;
        boolean launchPerm = false;
        boolean readPubPerm = false;
        PackageManager pm = ctx != null ? ctx.getPackageManager() : null;
        if (pm != null) {
            try {
                ApplicationInfo ai = pm.getApplicationInfo("com.samsung.android.bixby.agent", 0);
                if (ai != null) {
                    bixbyTier = classifyInstallTier(ai.flags, ai.sourceDir);
                }
            } catch (Throwable ignored) {}
            try {
                launchProv = pm.resolveContentProvider("com.samsung.android.bixby.agent.launchbixbyprovider", 0) != null;
            } catch (Throwable ignored) {}
            try {
                settingsProv = pm.resolveContentProvider("com.samsung.android.bixby.agent.common.settings.public", 0) != null;
            } catch (Throwable ignored) {}
            try {
                sigMatch = pm.checkSignatures("com.samsung.android.app.smartcapture", "com.samsung.android.bixby.agent")
                        == PackageManager.SIGNATURE_MATCH;
            } catch (Throwable ignored) {}
            try {
                launchPerm = pm.checkPermission(
                        "com.samsung.android.bixby.agent.permission.LAUNCH_BIXBY_VOICE",
                        "com.samsung.android.app.smartcapture") == PackageManager.PERMISSION_GRANTED;
            } catch (Throwable ignored) {}
            try {
                readPubPerm = pm.checkPermission(
                        "com.samsung.android.bixby.agent.permission.READ_PUBLIC_SETTINGS",
                        "com.samsung.android.app.smartcapture") == PackageManager.PERMISSION_GRANTED;
            } catch (Throwable ignored) {}
        }
        return summarizeAskBixbyGate(realAi, xmlReady, sepCat, bixbyTier,
                launchProv, settingsProv, sigMatch, launchPerm, readPubPerm);
    }

    private static String runSanitizedRootProbe(String cmd) {
        ProcResult r = runBoundedLines(new String[]{"su", "-c", cmd}, 8, 5L, true);
        if (r.exitCode == -2) return "(timed out)";
        if (r.lines.isEmpty()) return "(no output, exit=" + r.exitCode + ")";
        StringBuilder sb = new StringBuilder();
        for (String line : r.lines) {
            String clean = sanitizeLogLine(line).trim();
            if (clean.isEmpty()) continue;
            if (sb.length() > 0) sb.append(" | ");
            sb.append(clean);
        }
        return sb.length() == 0 ? "(empty, exit=" + r.exitCode + ")" : sb.toString();
    }
}
