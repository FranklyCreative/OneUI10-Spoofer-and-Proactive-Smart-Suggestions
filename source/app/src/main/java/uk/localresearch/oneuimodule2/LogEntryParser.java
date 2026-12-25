package uk.localresearch.oneuimodule2;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure-Java parser turning raw Android logcat lines into calm, structured UI entries
 * while retaining the exact original sanitised line for tap-to-inspect and export.
 */
final class LogEntryParser {
    private LogEntryParser() {}

    // Matches threadtime format: "12-13 07:08:12.345  1234  5678 I TagName : Message"
    private static final Pattern THREADTIME_RE = Pattern.compile(
            "^\\d{2}-\\d{2}\\s+(\\d{2}:\\d{2}:\\d{2})(?:\\.\\d+)?\\s+\\d+\\s+\\d+\\s+([VDIWEAF])\\s+([^:]+?)\\s*:\\s*(.*)$");

    // Matches brief/tag format: "I/TagName( 1234): Message"
    private static final Pattern BRIEF_RE = Pattern.compile(
            "^([VDIWEAF])/([^(:\\s]+)(?:\\(\\s*\\d+\\))?\\s*:\\s*(.*)$");

    static final class Entry {
        final String timestamp;
        final String level;
        final String source;
        final String summary;
        final String rawLine;

        Entry(String timestamp, String level, String source, String summary, String rawLine) {
            this.timestamp = timestamp;
            this.level = level;
            this.source = source;
            this.summary = summary;
            this.rawLine = rawLine;
        }

        boolean isError() {
            return "E".equals(level) || "F".equals(level) || "A".equals(level);
        }

        boolean isWarning() {
            return "W".equals(level);
        }
    }

    static Entry parseLine(String rawLine) {
        if (rawLine == null) {
            return new Entry("", "I", "System", "", "");
        }
        String trimmed = rawLine.trim();
        Matcher m = THREADTIME_RE.matcher(trimmed);
        if (m.matches()) {
            String ts = m.group(1);
            String lvl = m.group(2);
            String tag = m.group(3).trim();
            String msg = cleanMessage(m.group(4));
            return new Entry(ts, lvl, friendlySource(tag), msg, trimmed);
        }
        Matcher b = BRIEF_RE.matcher(trimmed);
        if (b.matches()) {
            String lvl = b.group(1);
            String tag = b.group(2).trim();
            String msg = cleanMessage(b.group(3));
            return new Entry("", lvl, friendlySource(tag), msg, trimmed);
        }
        String level = inferLevel(trimmed);
        return new Entry("", level, "Log", cleanMessage(trimmed), trimmed);
    }

    static List<Entry> parseAll(List<String> lines) {
        List<Entry> out = new ArrayList<>();
        if (lines == null) return out;
        for (String line : lines) {
            if (line == null || line.trim().isEmpty()) continue;
            out.add(parseLine(line));
        }
        return out;
    }

    static String friendlySource(String rawTag) {
        if (rawTag == null || rawTag.trim().isEmpty()) return "System";
        String t = rawTag.trim();
        if ("OneUI10Spoof".equals(t) || "LSPosed-Bridge".equals(t) || "Xposed".equals(t)) {
            return "Module hooks";
        }
        if ("OneUI10SysUiReplies".equals(t) || "SysUiReplyHooks".equals(t)) {
            return "Smart Replies";
        }
        if ("OneUI10NowBarGlow".equals(t) || "NowBarGlowHooks".equals(t)) {
            return "Now Bar glow";
        }
        if ("GemmaRuntime".equals(t) || "LiteRtLm".equals(t)) {
            return "Gemma 4";
        }
        if ("CrashReporter".equals(t)) {
            return "Crash reporter";
        }
        if ("AndroidRuntime".equals(t)) {
            return "App runtime";
        }
        return t;
    }

    private static String cleanMessage(String msg) {
        if (msg == null) return "";
        String s = msg.trim();
        if (s.startsWith("[FeaturesUnlocker] ")) {
            s = s.substring("[FeaturesUnlocker] ".length()).trim();
        }
        if (s.startsWith("[OneUI10Spoof] ")) {
            s = s.substring("[OneUI10Spoof] ".length()).trim();
        }
        return s;
    }

    private static String inferLevel(String line) {
        String lo = line.toLowerCase(java.util.Locale.ROOT);
        if (lo.contains("fatal exception") || lo.contains(" error") || lo.contains("exception")) {
            return "E";
        }
        if (lo.contains("warn")) {
            return "W";
        }
        return "I";
    }
}
