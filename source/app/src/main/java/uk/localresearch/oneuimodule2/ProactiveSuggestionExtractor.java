package uk.localresearch.oneuimodule2;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure-Java on-device suggestion extractor for Proactive Assistance (OneUi Pro).
 * Reads notification text only. Never talks to a network, never stores secrets,
 * and never treats this as Samsung cloud AI.
 */
final class ProactiveSuggestionExtractor {
    private ProactiveSuggestionExtractor() {}

    static final String LABEL_PLAN_ROUTE = "Plan route";
    static final String LABEL_REVIEW_LINK = "Review link";
    static final String LABEL_ADD_EVENT = "Add event";
    static final String LABEL_ADD_REMINDER = "Add reminder";

    static final String KIND_ROUTE = "route";
    static final String KIND_LINK = "link";
    static final String KIND_EVENT = "event";
    static final String KIND_REMINDER = "reminder";

    static final class Suggestion {
        final String kind;
        final String label;
        final String payload;

        Suggestion(String kind, String label, String payload) {
            this.kind = kind;
            this.label = label;
            this.payload = payload;
        }
    }

    static final Set<String> HARD_DENY = Collections.unmodifiableSet(new LinkedHashSet<String>(Arrays.asList(
            "com.android.settings",
            "com.samsung.android.settings",
            "com.sec.android.app.samsungapps",
            "com.samsung.android.spay",
            "com.samsung.android.samsungpay.gear",
            "com.samsung.android.spayfw",
            "com.samsung.android.wallet",
            "com.samsung.android.samsungpass",
            "com.android.vending",
            "com.google.android.gms",
            "com.google.android.gsf"
    )));

    static final String[] DEFAULT_MESSAGING_APPS = {
            "com.whatsapp",
            "org.telegram.messenger",
            "org.thoughtcrime.securesms",
            "com.facebook.orca",
            "com.instagram.android",
            "com.google.android.apps.messaging",
            "com.samsung.android.messaging",
            "com.android.mms",
            "com.discord",
            "com.skype.raider",
            "com.viber.voip"
    };

    private static final Pattern URL = Pattern.compile("(?i)\\b((?:https?)://[^\\s<>\"']+)");
    private static final Pattern UNSAFE_SCHEME = Pattern.compile("(?i)\\b(?:javascript|intent|file|content|data):");
    private static final Pattern UK_POSTCODE = Pattern.compile(
            "\\b([A-Z]{1,2}[0-9][0-9A-Z]?\\s*[0-9][A-Z]{2})\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIME = Pattern.compile(
            "\\b(?:[01]?\\d|2[0-3])[:.][0-5]\\d\\b|\\b(?:[1-9]|1[0-2])\\s*(?:am|pm)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DATE_WORD = Pattern.compile(
            "(?i)\\b(today|tonight|tomorrow|monday|tuesday|wednesday|thursday|friday|saturday|sunday|"
                    + "\\d{1,2}[/-]\\d{1,2}(?:[/-]\\d{2,4})?)\\b");
    private static final Pattern ROUTE_WORD = Pattern.compile(
            "(?i)\\b(route|directions?|navigate|meet at|meeting at|at the |address|postcode|post code|"
                    + "located at|pick(?: me)? up at|drop(?: me)? off at)\\b");
    private static final Pattern REMINDER_WORD = Pattern.compile(
            "(?i)\\b(remind me|reminder|don't forget|do not forget|remember to)\\b");
    private static final Pattern EVENT_WORD = Pattern.compile(
            "(?i)\\b(meeting|appointment|calendar|event|schedule|interview|call at)\\b");

    static boolean isHardDenied(String pkg) {
        if (pkg == null || pkg.isEmpty()) return true;
        if (HARD_DENY.contains(pkg)) return true;
        String lower = pkg.toLowerCase(Locale.ROOT);
        if (lower.contains("samsungpass") || lower.contains("samsungpay") || lower.contains(".spay")
                || lower.endsWith(".wallet") || lower.contains("wallet")) {
            return true;
        }
        if (lower.contains("bank") || lower.contains("banking") || lower.contains("banque")
                || lower.contains("paypal") || lower.contains("revolut") || lower.contains("monzo")
                || lower.contains("starling") || lower.contains("barclays") || lower.contains("hsbc")
                || lower.contains("lloyds") || lower.contains("natwest") || lower.contains("santander")
                || lower.contains("chase") || lower.contains("wellsfargo") || lower.contains("capitalone")) {
            return true;
        }
        return lower.startsWith("com.android.settings")
                || "com.sec.android.app.samsungapps".equals(pkg);
    }

    static Set<String> defaultAllowlist() {
        return new LinkedHashSet<String>(Arrays.asList(DEFAULT_MESSAGING_APPS));
    }

    static boolean isAllowedPackage(String pkg, Set<String> allowlist) {
        if (isHardDenied(pkg)) return false;
        if (allowlist == null || allowlist.isEmpty()) return false;
        return allowlist.contains(pkg);
    }

    static boolean isSafeHttpUrl(String raw) {
        if (raw == null) return false;
        String trimmed = trimUrl(raw);
        if (trimmed.isEmpty()) return false;
        if (UNSAFE_SCHEME.matcher(trimmed).find()) return false;
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null) return false;
            String s = scheme.toLowerCase(Locale.ROOT);
            if (!"http".equals(s) && !"https".equals(s)) return false;
            String host = uri.getHost();
            return host != null && !host.isEmpty();
        } catch (Throwable ignored) {
            return false;
        }
    }

    static String firstSafeHttpUrl(String text) {
        if (text == null || text.isEmpty()) return null;
        Matcher m = URL.matcher(text);
        while (m.find()) {
            String candidate = trimUrl(m.group(1));
            if (isSafeHttpUrl(candidate)) return candidate;
        }
        return null;
    }

    static String extractRouteQuery(String text) {
        if (text == null) return null;
        String src = text.trim();
        if (src.isEmpty()) return null;
        Matcher post = UK_POSTCODE.matcher(src);
        String postcode = post.find() ? post.group(1).replaceAll("\\s+", " ").toUpperCase(Locale.ROOT) : null;
        if (!ROUTE_WORD.matcher(src).find() && postcode == null) return null;
        String query = src.replaceAll("(?i)https?://\\S+", " ").replaceAll("\\s+", " ").trim();
        if (query.length() > 120) query = query.substring(0, 120).trim();
        if (postcode != null && !query.toUpperCase(Locale.ROOT).contains(postcode)) {
            query = (query + " " + postcode).trim();
        }
        return query.isEmpty() ? postcode : query;
    }

    static List<Suggestion> extract(String title, String text) {
        String combined = join(title, text);
        List<Suggestion> out = new ArrayList<Suggestion>(3);
        if (combined.isEmpty()) return out;

        String route = extractRouteQuery(combined);
        if (route != null) {
            out.add(new Suggestion(KIND_ROUTE, LABEL_PLAN_ROUTE, route));
        }

        String url = firstSafeHttpUrl(combined);
        if (url != null) {
            out.add(new Suggestion(KIND_LINK, LABEL_REVIEW_LINK, url));
        }

        boolean reminder = REMINDER_WORD.matcher(combined).find();
        boolean eventish = EVENT_WORD.matcher(combined).find()
                || DATE_WORD.matcher(combined).find()
                || TIME.matcher(combined).find();
        if (reminder) {
            out.add(new Suggestion(KIND_REMINDER, LABEL_ADD_REMINDER, combined));
        } else if (eventish && (DATE_WORD.matcher(combined).find() || TIME.matcher(combined).find()
                || EVENT_WORD.matcher(combined).find())) {
            out.add(new Suggestion(KIND_EVENT, LABEL_ADD_EVENT, combined));
        }
        return out;
    }

    static boolean nudgeActionsEmpty(Object nudgeActions) {
        if (nudgeActions == null) return true;
        if (nudgeActions instanceof List) return ((List<?>) nudgeActions).isEmpty();
        if (nudgeActions instanceof Object[]) return ((Object[]) nudgeActions).length == 0;
        if (nudgeActions instanceof CharSequence) return ((CharSequence) nudgeActions).length() == 0;
        try {
            Object size = nudgeActions.getClass().getMethod("size").invoke(nudgeActions);
            if (size instanceof Integer) return ((Integer) size).intValue() <= 0;
        } catch (Throwable ignored) {}
        try {
            Object length = nudgeActions.getClass().getMethod("length").invoke(nudgeActions);
            if (length instanceof Integer) return ((Integer) length).intValue() <= 0;
        } catch (Throwable ignored) {}
        return false;
    }

    static boolean looksLikeMessaging(String category, boolean messagingStyle, String title, String text) {
        if (messagingStyle) return true;
        if (category != null && "msg".equalsIgnoreCase(category.trim())) return true;
        String combined = join(title, text);
        return !combined.isEmpty() && (ROUTE_WORD.matcher(combined).find()
                || firstSafeHttpUrl(combined) != null
                || REMINDER_WORD.matcher(combined).find()
                || EVENT_WORD.matcher(combined).find());
    }

    static String geoUri(String query) {
        if (query == null || query.trim().isEmpty()) return null;
        return "geo:0,0?q=" + urlEncode(query.trim());
    }

    static String mapsDirectionsUri(String query) {
        if (query == null || query.trim().isEmpty()) return null;
        return "https://www.google.com/maps/dir/?api=1&destination=" + urlEncode(query.trim());
    }

    static boolean apiVersionAtLeast(String raw, int min) {
        if (raw == null) return false;
        String t = raw.trim();
        if (t.isEmpty()) return false;
        try {
            if (t.contains(".")) t = t.substring(0, t.indexOf('.'));
            return Integer.parseInt(t) >= min;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    static String allowedWebAutomationMode() {
        return "allowed";
    }

    static boolean isGooglePacProvider(String name) {
        if (name == null) return false;
        String n = name.trim().toUpperCase(Locale.ROOT);
        return "GOOGLE".equals(n) || "GOOGLE_OPENAI".equals(n);
    }

    static boolean isKnownPacProvider(String name) {
        if (name == null) return false;
        String n = name.trim().toUpperCase(Locale.ROOT);
        return "SCS_AI".equals(n) || "ARCANE".equals(n) || isGooglePacProvider(n);
    }

    private static String join(String title, String text) {
        String a = title == null ? "" : title.trim();
        String b = text == null ? "" : text.trim();
        if (a.isEmpty()) return b;
        if (b.isEmpty()) return a;
        return a + " " + b;
    }

    private static String trimUrl(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        while (s.length() > 0) {
            char c = s.charAt(s.length() - 1);
            if (c == '.' || c == ',' || c == ')' || c == ']' || c == ';' || c == '!' || c == '?') {
                s = s.substring(0, s.length() - 1);
            } else {
                break;
            }
        }
        return s;
    }

    private static String urlEncode(String value) {
        StringBuilder sb = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '-' || c == '_' || c == '.' || c == '~') {
                sb.append(c);
            } else if (c == ' ') {
                sb.append("%20");
            } else {
                byte[] bytes = String.valueOf(c).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                for (byte b : bytes) {
                    sb.append('%');
                    String hex = Integer.toHexString(b & 0xff).toUpperCase(Locale.ROOT);
                    if (hex.length() == 1) sb.append('0');
                    sb.append(hex);
                }
            }
        }
        return sb.toString();
    }
}
