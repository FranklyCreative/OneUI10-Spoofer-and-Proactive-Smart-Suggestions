package uk.localresearch.oneuimodule2;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Pure validation for the app to System UI reply and proactive chip bridge. No Android types, so it is unit tested on the JVM. */
final class SysUiPayload {
    private SysUiPayload() {}

    static final String STATE_THINKING = "thinking";
    static final String STATE_READY = "ready";
    static final String STATE_PROACTIVE = "proactive";
    static final String STATE_CLEAR = "clear";
    static final String STATE_PING = "ping";

    static final String KIND_ROUTE = "route";
    static final String KIND_LINK = "link";
    static final String KIND_EVENT = "event";
    static final String KIND_REMINDER = "reminder";
    static final String KIND_COPY = "copy";
    static final String KIND_DIAL = "dial";
    static final String KIND_REPLY = "reply";

    static final int MAX_PROACTIVE_CHIPS = 3;
    static final int MAX_PROACTIVE_LABEL_LEN = 40;
    static final int MAX_PROACTIVE_PAYLOAD_LEN = 180;
    static final int MAX_PROACTIVE_REPLY_LEN = 140;
    static final int MAX_PROACTIVE_DEDUPE_ENTRIES = 64;

    private static final Pattern UNSAFE_SCHEME = Pattern.compile(
            "(?i)(?:^|[^a-z0-9+.-])(?:javascript|file|content|data|intent):");
    private static final Pattern DIAL_ALLOWED = Pattern.compile("^[0-9+() -]{3,24}$");

    static final class ProactiveChip {
        final String kind;
        final String label;
        final String payload;

        ProactiveChip(String kind, String label, String payload) {
            this.kind = kind;
            this.label = label;
            this.payload = payload;
        }
    }

    /** Bounded per-notification content-hash cache so identical re-posts never burn duplicate Gemini calls. */
    static final class ProactiveDedupeCache {
        private final LinkedHashMap<String, String> seen =
                new LinkedHashMap<String, String>(MAX_PROACTIVE_DEDUPE_ENTRIES, 0.75f, true) {
                    @Override
                    protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
                        return size() > MAX_PROACTIVE_DEDUPE_ENTRIES;
                    }
                };

        synchronized boolean isDuplicate(String key, String title, String text) {
            if (key == null || key.isEmpty()) return false;
            String hash = proactiveContentHash(key, title, text);
            return hash.equals(seen.get(key));
        }

        synchronized boolean shouldProcess(String key, String title, String text) {
            if (key == null || key.isEmpty()) return false;
            String hash = proactiveContentHash(key, title, text);
            if (hash.equals(seen.get(key))) return false;
            seen.put(key, hash);
            return true;
        }

        synchronized void forget(String key) {
            if (key != null) seen.remove(key);
        }

        synchronized int size() {
            return seen.size();
        }

        synchronized void clear() {
            seen.clear();
        }
    }

    static final int NUDGE_LOADING = 1; // Samsung Ranking nudge status: loading chip with Galaxy AI presence
    static final int NUDGE_READY = 2;   // Samsung Ranking nudge status: replies ready

    static final long THINKING_TTL_MS = 30_000;
    static final long READY_TTL_MS = 15 * 60_000L;

    /** StatusBarNotification keys look like "0|com.whatsapp|1|tag|10517". */
    static boolean validKey(String key) {
        if (key == null || key.length() < 5 || key.length() > 400) return false;
        String[] p = key.split("\\|", -1);
        if (p.length < 4) return false;
        if (!p[0].matches("-?\\d{1,6}")) return false;
        if (!p[1].matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+")) return false;
        return !p[1].equals(Config.PKG);
    }

    static String extractPackageFromKey(String key) {
        if (key == null) return "";
        String[] p = key.split("\\|", -1);
        return p.length >= 2 ? p[1] : "";
    }

    /** Enforces validKey plus hard-deny exclusions (Settings, Store, Pay/Wallet, Pass, banking). */
    static boolean shouldServeProactiveKey(String key) {
        if (!validKey(key)) return false;
        String pkg = extractPackageFromKey(key);
        if (pkg.isEmpty() || Config.PKG.equals(pkg) || Config.PKG_PLAY.equals(pkg)) return false;
        return !ProactiveSuggestionExtractor.isHardDenied(pkg);
    }

    static boolean validState(String s) {
        return STATE_THINKING.equals(s) || STATE_READY.equals(s)
                || STATE_PROACTIVE.equals(s)
                || STATE_CLEAR.equals(s) || STATE_PING.equals(s);
    }

    static boolean hasUnsafeScheme(String raw) {
        return raw != null && UNSAFE_SCHEME.matcher(raw).find();
    }

    /** Whitelists and normalizes proactive chip kinds. Unknown kinds return null. */
    static String normalizeProactiveKind(String raw) {
        if (raw == null) return null;
        String k = raw.trim().toLowerCase(Locale.ROOT);
        switch (k) {
            case KIND_ROUTE:
            case "navigate":
                return KIND_ROUTE;
            case KIND_LINK:
            case "view_url":
                return KIND_LINK;
            case KIND_EVENT:
            case "calendar":
                return KIND_EVENT;
            case KIND_REMINDER:
                return KIND_REMINDER;
            case KIND_COPY:
                return KIND_COPY;
            case KIND_DIAL:
                return KIND_DIAL;
            case KIND_REPLY:
                return KIND_REPLY;
            default:
                return null;
        }
    }

    /** Validates and normalizes payload for a normalized proactive chip kind. Null means reject. */
    static String cleanProactivePayload(String normalizedKind, String rawPayload) {
        if (normalizedKind == null || rawPayload == null) return null;
        if (hasUnsafeScheme(rawPayload)) return null;
        switch (normalizedKind) {
            case KIND_LINK: {
                if (rawPayload.indexOf('\r') >= 0 || rawPayload.indexOf('\n') >= 0 || rawPayload.indexOf('\t') >= 0) {
                    return null;
                }
                String url = rawPayload.trim();
                if (url.isEmpty() || url.length() > MAX_PROACTIVE_PAYLOAD_LEN) return null;
                return ProactiveSuggestionExtractor.isSafeHttpUrl(url) ? url : null;
            }
            case KIND_DIAL: {
                String num = rawPayload.replaceAll("[\\r\\n\\t]+", " ").replaceAll("\\s+", " ").trim();
                if (!DIAL_ALLOWED.matcher(num).matches()) return null;
                String digits = num.replaceAll("[^0-9]", "");
                if (digits.length() < 3 || digits.length() > 24) return null;
                return num;
            }
            case KIND_EVENT: {
                String normalized = rawPayload.replace("\r\n", "\n").replace('\r', '\n');
                String[] rawLines = normalized.split("\n");
                StringBuilder sb = new StringBuilder();
                int kept = 0;
                for (String line : rawLines) {
                    String cleanLine = line.replace('\t', ' ').replaceAll("\\s+", " ").trim();
                    if (cleanLine.isEmpty()) continue;
                    if (kept > 0) sb.append('\n');
                    sb.append(cleanLine);
                    kept++;
                    if (kept == 2) break;
                }
                String out = sb.toString().trim();
                if (out.isEmpty() || out.length() > MAX_PROACTIVE_PAYLOAD_LEN) return null;
                return hasUnsafeScheme(out) ? null : out;
            }
            case KIND_ROUTE:
            case KIND_REMINDER:
            case KIND_COPY: {
                String out = rawPayload.replaceAll("[\\r\\n\\t]+", " ").replaceAll("\\s+", " ").trim();
                if (out.isEmpty() || out.length() > MAX_PROACTIVE_PAYLOAD_LEN) return null;
                return hasUnsafeScheme(out) ? null : out;
            }
            case KIND_REPLY: {
                String out = rawPayload.replaceAll("[\\r\\n\\t]+", " ").replaceAll("\\s+", " ").trim();
                if (out.isEmpty() || out.length() > MAX_PROACTIVE_REPLY_LEN) return null;
                return hasUnsafeScheme(out) ? null : out;
            }
            default:
                return null;
        }
    }

    /**
     * Validates and deduplicates up to 3 proactive chips: whitelisted kind, single-line trimmed label
     * of 1..40 characters, case-insensitive label dedupe, and per-kind safe payload validation.
     */
    static List<ProactiveChip> cleanProactiveChips(String[] kinds, String[] labels, String[] payloads) {
        List<ProactiveChip> out = new ArrayList<>();
        if (kinds == null || labels == null || payloads == null) return out;
        int n = Math.min(kinds.length, Math.min(labels.length, payloads.length));
        Set<String> seenLabels = new HashSet<>();
        Set<String> seenActions = new HashSet<>();
        for (int i = 0; i < n; i++) {
            String kind = normalizeProactiveKind(kinds[i]);
            if (kind == null) continue;
            String rawLabel = labels[i];
            if (rawLabel == null) continue;
            String label = rawLabel.replaceAll("[\\r\\n\\t]+", " ").replaceAll("\\s+", " ").trim();
            if (label.isEmpty() || label.length() > MAX_PROACTIVE_LABEL_LEN) continue;
            if (hasUnsafeScheme(label)) continue;
            String payload = cleanProactivePayload(kind, payloads[i]);
            if (payload == null) continue;
            String labelKey = label.toLowerCase(Locale.ROOT);
            String actionKey = kind + "|" + payload.toLowerCase(Locale.ROOT);
            if (!seenLabels.add(labelKey) || !seenActions.add(actionKey)) continue;
            out.add(new ProactiveChip(kind, label, payload));
            if (out.size() == MAX_PROACTIVE_CHIPS) break;
        }
        return out;
    }

    /** Converts app-side Suggestion objects into validated ProactiveChips for System UI. */
    static List<ProactiveChip> fromSuggestions(List<Suggestion> actions) {
        if (actions == null || actions.isEmpty()) return new ArrayList<>();
        int n = actions.size();
        String[] kinds = new String[n];
        String[] labels = new String[n];
        String[] payloads = new String[n];
        for (int i = 0; i < n; i++) {
            Suggestion s = actions.get(i);
            if (s == null) continue;
            String kind = normalizeProactiveKind(s.actionKind);
            if (kind == null) continue;
            String label = pickChipLabel(s);
            String payload = prepareChipPayload(kind, s.actionData);
            kinds[i] = kind;
            labels[i] = label;
            payloads[i] = payload;
        }
        return cleanProactiveChips(kinds, labels, payloads);
    }

    /** Converts offline ProactiveSuggestionExtractor items into Suggestions for unified bridge dispatch. */
    static List<Suggestion> extractorToSuggestions(String pkg, List<ProactiveSuggestionExtractor.Suggestion> extracted) {
        List<Suggestion> out = new ArrayList<>();
        if (extracted == null || extracted.isEmpty()) return out;
        String safePkg = pkg == null ? "" : pkg;
        for (ProactiveSuggestionExtractor.Suggestion s : extracted) {
            if (s == null || s.kind == null || s.label == null || s.payload == null) continue;
            String kind = normalizeProactiveKind(s.kind);
            if (kind == null) continue;
            out.add(new Suggestion(kind, s.label, s.payload, s.label, kind, s.payload,
                    safePkg, safePkg + "|pro|" + kind + "|" + s.payload.hashCode()));
        }
        return out;
    }

    /** Converts Gemini / Gemma reply drafts into Suggestion items of kind "reply" (shortest first). */
    static List<Suggestion> repliesToSuggestions(String pkg, List<String> replies) {
        List<Suggestion> out = new ArrayList<>();
        if (replies == null || replies.isEmpty()) return out;
        List<String> cleaned = forPills(clean(replies.toArray(new String[0])));
        String safePkg = pkg == null ? "" : pkg;
        for (String r : cleaned) {
            if (hasUnsafeScheme(r)) continue;
            String label = clipChipLabel(r);
            if (label.isEmpty()) continue;
            out.add(new Suggestion(KIND_REPLY, label, r, label, KIND_REPLY, r,
                    safePkg, safePkg + "|reply|" + r.hashCode()));
            if (out.size() == MAX_PROACTIVE_CHIPS) break;
        }
        return out;
    }

    /**
     * Merges concrete proactive actions (route/link/event/reminder/copy/dial) and Gemini reply
     * drafts into at most 3 suggestions total, preserving up to 2 concrete actions when replies
     * are also present so at least one direct Gemini reply pill fits in the row.
     */
    static List<Suggestion> mergeProactiveActionsAndReplies(List<Suggestion> actions, List<Suggestion> replyActions) {
        List<Suggestion> merged = new ArrayList<>(MAX_PROACTIVE_CHIPS);
        boolean hasReplies = replyActions != null && !replyActions.isEmpty();
        int maxActions = hasReplies ? Math.min(2, MAX_PROACTIVE_CHIPS) : MAX_PROACTIVE_CHIPS;
        if (actions != null) {
            for (Suggestion s : actions) {
                if (s == null) continue;
                String norm = normalizeProactiveKind(s.actionKind);
                if (norm == null || KIND_REPLY.equals(norm)) continue;
                merged.add(s);
                if (merged.size() >= maxActions) break;
            }
        }
        if (replyActions != null) {
            for (Suggestion r : replyActions) {
                if (r == null) continue;
                if (!KIND_REPLY.equals(normalizeProactiveKind(r.actionKind))) continue;
                merged.add(r);
                if (merged.size() >= MAX_PROACTIVE_CHIPS) break;
            }
        }
        return merged;
    }

    static boolean hasReplyChip(List<ProactiveChip> chips) {
        if (chips == null || chips.isEmpty()) return false;
        for (ProactiveChip c : chips) {
            if (c != null && KIND_REPLY.equals(c.kind)) return true;
        }
        return false;
    }

    static String clipChipLabel(String raw) {
        if (raw == null) return "";
        String single = raw.replaceAll("[\\r\\n\\t]+", " ").replaceAll("\\s+", " ").trim();
        if (single.length() <= MAX_PROACTIVE_LABEL_LEN) return single;
        int limit = MAX_PROACTIVE_LABEL_LEN - 1;
        int sp = single.lastIndexOf(' ', limit);
        if (sp >= 16) {
            return single.substring(0, sp).trim() + "\u2026";
        }
        return single.substring(0, limit).trim() + "\u2026";
    }

    private static String pickChipLabel(Suggestion s) {
        String primary;
        if ("otp".equals(s.type)) {
            primary = s.actionLabel;
        } else if (KIND_REPLY.equals(s.type) || KIND_REPLY.equals(s.actionKind)) {
            primary = s.actionLabel != null && !s.actionLabel.trim().isEmpty() ? s.actionLabel : s.actionData;
        } else if (s.title != null && !s.title.trim().isEmpty() && !isGenericRuleTitle(s.title)) {
            primary = s.title;
        } else {
            primary = s.actionLabel != null && !s.actionLabel.trim().isEmpty() ? s.actionLabel : s.title;
        }
        return clipChipLabel(primary);
    }

    private static boolean isGenericRuleTitle(String title) {
        String t = title.trim();
        return "Navigate to address".equalsIgnoreCase(t)
                || "Add to calendar".equalsIgnoreCase(t)
                || "Set a reminder".equalsIgnoreCase(t)
                || "Parcel update".equalsIgnoreCase(t)
                || "Copy verification code".equalsIgnoreCase(t)
                || "Call back".equalsIgnoreCase(t);
    }

    private static String prepareChipPayload(String kind, String raw) {
        if (raw == null) return null;
        if (KIND_ROUTE.equals(kind) || KIND_REMINDER.equals(kind)) {
            String single = raw.replaceAll("[\\r\\n\\t]+", " ").replaceAll("\\s+", " ").trim();
            return single.length() > MAX_PROACTIVE_PAYLOAD_LEN
                    ? single.substring(0, MAX_PROACTIVE_PAYLOAD_LEN).trim() : single;
        }
        if (KIND_EVENT.equals(kind)) {
            String norm = raw.replace("\r\n", "\n").replace('\r', '\n').trim();
            return norm.length() > MAX_PROACTIVE_PAYLOAD_LEN
                    ? norm.substring(0, MAX_PROACTIVE_PAYLOAD_LEN).trim() : norm;
        }
        return raw;
    }

    /** Deterministic content digest for (key, title, text) notification dedupe. */
    static String proactiveContentHash(String key, String title, String text) {
        String k = key == null ? "" : key.trim();
        String t = title == null ? "" : title.replaceAll("\\s+", " ").trim();
        String b = text == null ? "" : text.replaceAll("\\s+", " ").trim();
        String joined = k + "\0" + t + "\0" + b;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(joined.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(dig.length * 2);
            for (byte x : dig) {
                int v = x & 0xff;
                if (v < 16) hex.append('0');
                hex.append(Integer.toHexString(v));
            }
            return hex.toString();
        } catch (Throwable ignored) {
            return Integer.toHexString(joined.hashCode()) + ":" + joined.length();
        }
    }

    /** 1 to 3 single-line replies of 1 to 140 characters, de-duplicated. Empty list if nothing usable. */
    static List<String> clean(String[] in) {
        List<String> out = new ArrayList<>();
        if (in == null) return out;
        Set<String> seen = new HashSet<>();
        for (String r : in) {
            if (r == null) continue;
            String s = r.replaceAll("[\\r\\n\\t]+", " ").replaceAll("\\s+", " ").trim();
            if (s.isEmpty() || s.length() > 140) continue;
            if (!seen.add(s.toLowerCase(Locale.ROOT))) continue;
            out.add(s);
            if (out.size() == 3) break;
        }
        return out;
    }

    /** Shortest first, so more pills fit on Samsung's chip rows. Stable for equal lengths. */
    static List<String> forPills(List<String> replies) {
        List<String> out = new ArrayList<>(replies);
        out.sort((a, b) -> Integer.compare(a.length(), b.length()));
        return out;
    }

    static int nudgeStatusFor(String state) {
        return STATE_THINKING.equals(state) ? NUDGE_LOADING : NUDGE_READY;
    }

    static boolean expired(long untilMs, long nowMs) { return nowMs > untilMs; }

    static final String GUS_NUDGE_EXTRA = "nudge_type";
    static final String GUS_ACTION = "nudge_action_gus";
    static final String GUS_RECALL = "nudge_recall_gus";
    static final int GUS_SELF_TEST_ID = 4815;
    static final String GUS_SELF_TEST_TAG = "gus_nudge_test";
    static final String GUS_SELF_TEST_TITLE = "GUS nudge test";
    static final String GUS_SELF_TEST_TEXT = "Sam: in-app GUS chip test";
    static final int PROACTIVE_POPUP_TEST_ID = 4820;
    static final String PROACTIVE_POPUP_TEST_TAG = "proactive_popup_test";
    static final String PROACTIVE_POPUP_TEST_KEY =
            "0|" + Config.PKG + "|" + PROACTIVE_POPUP_TEST_ID + "|" + PROACTIVE_POPUP_TEST_TAG + "|0";
    static final int MAX_POPUP_TITLE_LEN = 48;
    static final int MAX_POPUP_PREVIEW_LEN = 96;
    static final int PHISHING_SEMANTIC_ACTION = 12;

    static String normalizeGusNudgeType(String raw) {
        return Config.normalizeGusNudgeType(raw);
    }

    static boolean isGusNudgeType(String raw) {
        return Config.isGusNudgeType(raw);
    }

    /** True for the dedicated OneUi Pro self-test notification. Reply-bridge validKey still rejects this package. */
    static boolean isGusSelfTestKey(String key) {
        if (key == null || key.length() < 5 || key.length() > 400) return false;
        String[] p = key.split("\\|", -1);
        if (p.length < 4) return false;
        if (!p[0].matches("-?\\d{1,6}")) return false;
        if (!Config.PKG.equals(p[1])) return false;
        return String.valueOf(GUS_SELF_TEST_ID).equals(p[2]) || GUS_SELF_TEST_TAG.equals(p[3]);
    }

    static boolean isGusSelfTestNotification(String pkg, int id, String tag) {
        if (!Config.PKG.equals(pkg)) return false;
        return id == GUS_SELF_TEST_ID || GUS_SELF_TEST_TAG.equals(tag);
    }

    static boolean isProactivePopupTestKey(String key) {
        if (key == null || key.length() < 5 || key.length() > 400) return false;
        String[] p = key.split("\\|", -1);
        if (p.length < 4) return false;
        if (!p[0].matches("-?\\d{1,6}")) return false;
        if (!Config.PKG.equals(p[1])) return false;
        return String.valueOf(PROACTIVE_POPUP_TEST_ID).equals(p[2])
                || PROACTIVE_POPUP_TEST_TAG.equals(p[3]);
    }

    static String cleanPopupTitle(String raw) {
        return cleanPopupLine(raw, MAX_POPUP_TITLE_LEN);
    }

    static String cleanPopupPreview(String raw) {
        return cleanPopupLine(raw, MAX_POPUP_PREVIEW_LEN);
    }

    private static String cleanPopupLine(String raw, int maxLen) {
        if (raw == null) return "";
        String s = raw.replaceAll("[\\r\\n\\t]+", " ").replaceAll("\\s+", " ").trim();
        if (s.isEmpty() || hasUnsafeScheme(s)) return "";
        return s.length() > maxLen ? s.substring(0, maxLen).trim() : s;
    }

    /**
     * Inject GUS test chips ONLY onto OneUi Pro's dedicated self-test notification (4815),
     * never onto arbitrary third-party or ongoing notifications.
     */
    static boolean shouldInjectGusNudges(boolean testOn, String key, boolean existingEmpty,
                                         boolean phishing, String pkg) {
        return testOn && existingEmpty && !phishing && isGusSelfTestKey(key);
    }

    static String gusChipLabel(String nudgeType) {
        return GUS_RECALL.equals(normalizeGusNudgeType(nudgeType)) ? "Recall" : "Reply";
    }
}
