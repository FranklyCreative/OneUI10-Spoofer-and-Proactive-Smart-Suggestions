package uk.localresearch.oneuimodule2;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Local, rules-only suggestions used until Gemma 4 inference is wired in.
 * Never sends text off the device. Conservative, to avoid noisy cards.
 */
final class SuggestionRules {
    private SuggestionRules() {}

    private static final Pattern OTP = Pattern.compile(
            "(?i)(?:\\b(?:code|otp|pin|passcode|verification code|security code)\\b[^0-9]{0,24})(\\d{4,8})\\b");
    private static final Pattern OTP_IS = Pattern.compile(
            "(?i)\\b(\\d{4,8})\\b[^a-z0-9]{0,12}(?:is your|is the)\\b[^\\n]{0,24}\\b(?:code|otp|pin)\\b");
    private static final Pattern PHONE = Pattern.compile(
            "(?:\\+|\\b)(?:(?:00)?44|0)[\\d\\s().-]{8,16}\\d\\b");
    private static final Pattern URL = Pattern.compile(
            "(?i)\\bhttps?://[^\\s<>\"']+");
    private static final Pattern TRACKING = Pattern.compile(
            "\\b(?:1Z[A-Z0-9]{16}|[A-Z]{2}\\d{9}GB|(?:CT|CP|RR|EE)\\d{9}GB|\\d{12,22})\\b");
    private static final Pattern UK_POSTCODE = Pattern.compile(
            "\\b([A-Z]{1,2}\\d[A-Z\\d]?\\s*\\d[A-Z]{2})\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIME = Pattern.compile(
            "\\b((?:[01]?\\d|2[0-3])[:.][0-5]\\d)\\b|\\b((?:[1-9]|1[0-2])\\s?(?:am|pm))\\b",
            Pattern.CASE_INSENSITIVE);

    static List<Suggestion> fromNotification(String pkg, String title, String text) {
        List<Suggestion> out = new ArrayList<>();
        if (pkg == null) pkg = "";
        if (SuggestionsConfig.isSystemNoise(pkg, null, title, text, false)) return out;
        if (CalendarGate.isCalendarSource(pkg, null)) return out; // v2.9: listener handles the few useful cases
        String t = safe(title);
        String b = safe(text);
        String all = (t + "\n" + b).trim();
        if (all.length() == 0) return out;
        String lower = all.toLowerCase(Locale.UK);

        String otp = firstGroup(OTP, all);
        if (otp == null) otp = firstGroup(OTP_IS, all);
        if (otp != null) {
            out.add(new Suggestion(
                    "otp",
                    "Copy verification code",
                    otp,
                    "Copy code",
                    "copy",
                    otp,
                    pkg,
                    pkg + "|otp|" + otp));
            return out; // an OTP card is enough for this notification
        }

        if (looksLikeDelivery(lower)) {
            String url = firstMatch(URL, all);
            String track = firstMatch(TRACKING, all);
            String data = url != null ? url : (track != null ? track : all);
            String kind = url != null ? "view_url" : "copy";
            String label = url != null ? "Open tracking" : "Copy details";
            out.add(new Suggestion(
                    "parcel",
                    "Parcel update",
                    clip(all, 180),
                    label,
                    kind,
                    data,
                    pkg,
                    pkg + "|parcel|" + (track != null ? track : Integer.toHexString(all.hashCode()))));
        }

        if (looksLikeCalendar(lower) || (TIME.matcher(all).find() && looksLikeEventWord(lower))) {
            out.add(new Suggestion(
                    "calendar",
                    "Add to calendar",
                    clip(all, 180),
                    "Add event",
                    "calendar",
                    clip(t.length() > 0 ? t : all, 80) + "\n" + clip(b, 200),
                    pkg,
                    pkg + "|cal|" + Integer.toHexString(all.hashCode())));
        }

        if (looksLikeMissedCall(lower) || (looksLikeCallWord(lower) && PHONE.matcher(all).find())) {
            String phone = normalisePhone(firstMatch(PHONE, all));
            if (phone != null) {
                out.add(new Suggestion(
                        "call",
                        "Call back",
                        phone,
                        "Call",
                        "dial",
                        phone,
                        pkg,
                        pkg + "|dial|" + phone));
            }
        }

        Matcher post = UK_POSTCODE.matcher(all);
        Matcher street = STREET.matcher(all);
        boolean hasStreet = street.find();
        if (post.find() && validPostcode(post.group(1)) && (looksLikeAddress(lower) || hasStreet)) {
            String pc = post.group(1).toUpperCase(Locale.UK).replaceAll("\\s+", " ");
            if (hasStreet && street.start() < post.start()) {
                String full = all.substring(street.start(), post.end()).replaceAll("\\s+", " ").trim();
                if (full.length() <= 90) pc = full;
            }
            out.add(new Suggestion(
                    "navigate",
                    "Navigate to address",
                    pc,
                    "Open Maps",
                    "navigate",
                    pc,
                    pkg,
                    pkg + "|nav|" + pc));
        }

        if (out.isEmpty() && looksLikeReminder(lower)) {
            out.add(new Suggestion(
                    "reminder",
                    "Set a reminder",
                    clip(all, 180),
                    "Remind me",
                    "reminder",
                    clip(t.length() > 0 ? t : all, 80),
                    pkg,
                    pkg + "|rem|" + Integer.toHexString(all.hashCode())));
        }

        // At most two cards from one notification
        if (out.size() > 2) return out.subList(0, 2);
        return out;
    }

    /** Real UK postcode shape only (outward code letters + digits, inward digit + two letters). */
    static boolean validPostcode(String pc) {
        if (pc == null) return false;
        return pc.toUpperCase(Locale.UK).replaceAll("\\s+", "")
                .matches("(GIR0AA|[A-PR-UWYZ][0-9]{1,2}[0-9ABEHJKMNPRSTUVWXY]?[0-9][ABD-HJLNP-UW-Z]{2}|[A-PR-UWYZ][A-HK-Y][0-9]{1,2}[0-9ABEHJKMNPRSTUVWXY]?[0-9][ABD-HJLNP-UW-Z]{2})")
                && pc.toUpperCase(Locale.UK).replaceAll("\\s+", "").length() >= 5;
    }

    private static final Pattern STREET = Pattern.compile(
            "(?i)\\b\\d{1,4}[a-z]?\\s+[a-z][a-z' -]{2,40}\\s(road|rd|street|st|avenue|ave|lane|ln|close|drive|dr|way|place|pl|crescent|court|ct|grove|gardens|terrace|square|hill|parade|row|mews)\\b");

    /** Address or postcode literally present in the text, or null. */
    static String addressIn(String s) {
        if (s == null) return null;
        Matcher p = UK_POSTCODE.matcher(s);
        while (p.find()) if (validPostcode(p.group(1))) return p.group(1).toUpperCase(Locale.UK);
        Matcher st = STREET.matcher(s);
        return st.find() ? st.group() : null;
    }

    private static boolean looksLikeDelivery(String lower) {
        return containsAny(lower, "out for delivery", "delivered", "parcel", "package",
                "your order", "tracking number", "track your", "courier", "shipment", "royal mail",
                "evri", "yodel", "dpd", "amazon");
    }

    private static boolean looksLikeCalendar(String lower) {
        return containsAny(lower, "tomorrow", "tonight", "this afternoon", "this evening",
                "meeting", "appointment", "calendar", "invite", "zoom", "teams call", "scheduled");
    }

    private static boolean looksLikeEventWord(String lower) {
        return containsAny(lower, "meeting", "appointment", "call at", "visit", "reservation", "booking");
    }

    private static boolean looksLikeMissedCall(String lower) {
        return containsAny(lower, "missed call", "called you", "voicemail", "left a message");
    }

    private static boolean looksLikeCallWord(String lower) {
        return containsAny(lower, "call me", "call back", "ring me", "phone me", "callback");
    }

    private static boolean looksLikeAddress(String lower) {
        return containsAny(lower, "address", "postcode", "post code", "navigate", "directions",
                "located at", "we are at", "we're at", "meet at");
    }

    private static boolean looksLikeReminder(String lower) {
        return containsAny(lower, "remind me", "don't forget", "do not forget", "reminder");
    }

    private static boolean containsAny(String lower, String... needles) {
        for (String n : needles) if (lower.contains(n)) return true;
        return false;
    }

    private static String firstGroup(Pattern p, String s) {
        Matcher m = p.matcher(s);
        return m.find() ? m.group(1) : null;
    }

    private static String firstMatch(Pattern p, String s) {
        Matcher m = p.matcher(s);
        return m.find() ? m.group() : null;
    }

    private static String normalisePhone(String raw) {
        if (raw == null) return null;
        String d = raw.replaceAll("[^0-9+]", "");
        if (d.startsWith("00")) d = "+" + d.substring(2);
        if (d.length() < 10) return null;
        return d;
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private static String clip(String s, int n) {
        if (s == null) return "";
        String t = s.replaceAll("\\s+", " ").trim();
        return t.length() <= n ? t : t.substring(0, n - 1) + "…";
    }
}
