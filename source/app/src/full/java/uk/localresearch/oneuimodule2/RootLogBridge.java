package uk.localresearch.oneuimodule2;

import java.util.List;
import java.util.Locale;

/**
 * Full-flavor opt-in root log & Ask Bixby probe helper.
 * Invoked ONLY when the user explicitly taps an opt-in root log button. Never called automatically.
 */
final class RootLogBridge {
    private static final long ROOT_CHECK_TIMEOUT_SEC = 15L;
    private static final long LOGCAT_TIMEOUT_SEC = 10L;

    private RootLogBridge() {}

    static boolean isRootLogSupported() {
        return true;
    }

    static String probeIssue(int code, List<String> lines) {
        if (code == -2) return "Root check timed out. Check your manager for a pending request.";
        if (code == -1) return "Android could not start su. Check that the root service is running.";
        if (code != 0) return "Root command exited with code " + code + ". Check the app grant and current root session.";
        return RestartHelper.verifiedRoot(String.join("\n", lines)) ? null : "The command ran without a verified root identity.";
    }

    static String rootIssue() {
        BugReportCollector.ProcResult result = BugReportCollector.runBoundedLines(
                new String[]{"su", "-c", "id -u"}, 16, ROOT_CHECK_TIMEOUT_SEC, false);
        return probeIssue(result.exitCode, result.lines);
    }

    static boolean hasRootAccess() { return rootIssue() == null; }

    static List<String> readRootRawLogs(String filter, int maxLines) {
        int cap = Math.max(1, Math.min(maxLines, BugReportCollector.MAX_FILTERED_LOG_LINES));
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
        return BugReportCollector.runBoundedLines(
                new String[]{"su", "-c", logcatCmd}, cap, LOGCAT_TIMEOUT_SEC, true).lines;
    }

    static String collectRootLogs() {
        String issue = rootIssue();
        if (issue != null) {
            return "Root check incomplete\n" + issue
                    + "\n\nBixby setup remains unverified. No root logs were collected."
                    + "\n\nOpen your active root manager and check " + Config.PKG
                    + ". Return to AI Select and tap Check root access. Shizuku cannot run this check.\n";
        }
        List<String> lines = BugReportCollector.collectFilteredLogs("all", true);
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

    private static String runSanitizedRootProbe(String cmd) {
        BugReportCollector.ProcResult r = BugReportCollector.runBoundedLines(
                new String[]{"su", "-c", cmd}, 8, 5L, true);
        if (r.exitCode == -2) return "(timed out)";
        if (r.lines.isEmpty()) return "(no output, exit=" + r.exitCode + ")";
        StringBuilder sb = new StringBuilder();
        for (String line : r.lines) {
            String clean = BugReportCollector.sanitizeLogLine(line).trim();
            if (clean.isEmpty()) continue;
            if (sb.length() > 0) sb.append(" | ");
            sb.append(clean);
        }
        return sb.length() == 0 ? "(empty, exit=" + r.exitCode + ")" : sb.toString();
    }
}
