package uk.localresearch.oneuimodule2;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * v2.9: calendar, reminder and alarm notifications get no suggestion card, because the source app already
 * shows the event. The only exceptions are genuinely useful ones:
 *  - the event names a person and implies coordinating with them ("Meet Lisa", "Call Mum", "Dinner with Josh"):
 *    at most two message actions ("Message Lisa: running late", "Remind Lisa");
 *  - the event starts soon and has a location: "Navigate".
 * Never "Add to calendar" / "Add event" for something that already comes from a calendar.
 * Pure Java (no Android types) so it is unit tested on the JVM.
 */
final class CalendarGate {
    private CalendarGate() {}

    static final Set<String> CALENDAR_PACKAGES = new HashSet<>(Arrays.asList(
            "com.samsung.android.calendar",
            "com.google.android.calendar",
            "com.android.calendar",
            "com.samsung.android.app.reminder",
            "com.google.android.apps.tasks",
            "com.microsoft.todos",
            "com.sec.android.app.clockpackage",
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.samsung.android.app.alarm"));
    static final String OUTLOOK = "com.microsoft.office.outlook";

    /** Null if not a calendar/reminder/alarm source, else the log reason. */
    static String sourceReason(String pkg, String category) {
        String c = category == null ? "" : category.toLowerCase(Locale.ROOT);
        if (pkg != null && CALENDAR_PACKAGES.contains(pkg)) return "calendar-app";
        // Outlook mixes mail and calendar: mail and chat stay, everything else is treated as calendar.
        if (OUTLOOK.equals(pkg) && !c.equals("email") && !c.equals("msg")) return "calendar-app";
        if (c.equals("event") || c.equals("reminder") || c.equals("alarm")) return "category-" + c;
        return null;
    }

    static boolean isCalendarSource(String pkg, String category) { return sourceReason(pkg, category) != null; }

    // ---- the exceptions ----

    private static final Pattern DOSE = Pattern.compile("(?i)\\b\\d+(?:[.,]\\d+)?\\s?(?:mg|mcg|µg|ml|iu|units?|tabs?|tablets?|pills?|caps?)\\b");
    private static final String FAMILY = "mum|mom|mummy|mam|dad|daddy|nan|nana|nanna|gran|granny|grandma|grandad|grandpa|auntie|aunty|uncle";
    // Verb (any case) followed by a capitalised name or a family word.
    private static final Pattern COORD = Pattern.compile(
            "(?:^|[^\\p{L}])(?i:(meet(?:ing)?(?:\\s+up)?(?:\\s+with)?|call|ring|phone|facetime|video\\s+call|text|message"
            + "|catch\\s+up\\s+with|(?:dinner|lunch|breakfast|brunch|coffee|drinks|tea|date|walk|gym)\\s+with|pick\\s+up|collect|drop\\s+off"
            + "|visit|see|with))\\s+((?i:" + FAMILY + ")\\b|\\p{Lu}[\\p{L}'’-]+)");
    private static final Set<String> NOT_NAMES = new HashSet<>(Arrays.asList(
            "the", "a", "an", "my", "our", "your", "work", "office", "team", "everyone", "all", "client", "clients",
            "dentist", "doctor", "doctors", "gp", "vet", "bank", "zoom", "teams", "google", "meet", "today", "tomorrow",
            "tonight", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday", "home", "back",
            "up", "in", "out", "me", "us", "them", "him", "her", "it", "this", "that", "kids", "school", "parcel", "car"));
    private static final Pattern CALL_VERB = Pattern.compile("(?i)^(call|ring|phone|facetime|video\\s+call|text|message)$");
    private static final Pattern TIME = Pattern.compile("\\b((?:[01]?\\d|2[0-3])[:.][0-5]\\d)\\b");
    private static final Pattern SOON = Pattern.compile(
            "(?i)\\b(starting now|starts now|starting soon|starts soon|now|in\\s+(?:[1-9]|[1-5]\\d|60)\\s*(?:min|mins|minutes)|in\\s+(?:an|1)\\s+hour)\\b");
    private static final Pattern LOCATION_TAG = Pattern.compile("(?i)(?:\\bLocation:\\s*|📍\\s*|\\s@\\s*)([^\\n·|]{3,80})");

    /** The person to coordinate with, or null. A dose-style title ("Take pill 1mg Sam 0.5") never counts. */
    static String person(String title, String text) {
        String t = title == null ? "" : title.trim();
        if (t.isEmpty() || DOSE.matcher(t).find()) return null;
        Matcher m = COORD.matcher(t);
        while (m.find()) {
            String name = m.group(2).replaceAll("['’]s$", "");
            if (NOT_NAMES.contains(name.toLowerCase(Locale.ROOT))) continue;
            if (name.matches("(?i)" + FAMILY)) name = Character.toUpperCase(name.charAt(0)) + name.substring(1).toLowerCase(Locale.ROOT);
            return name;
        }
        return null;
    }

    static boolean isCallStyle(String title) {
        if (title == null) return false;
        Matcher m = COORD.matcher(title);
        return m.find() && CALL_VERB.matcher(m.group(1).trim()).matches();
    }

    /** Location literally in the notification: a UK address/postcode, or a "Location:" / "📍" / "@" tag. */
    static String location(String text) {
        if (text == null) return null;
        String a = SuggestionRules.addressIn(text);
        if (a != null) return a.trim();
        Matcher m = LOCATION_TAG.matcher(text);
        if (m.find()) {
            String l = m.group(1).trim();
            if (!l.matches("(?i).*\\b(zoom|teams|meet\\.google|https?://).*") && l.matches(".*\\p{L}.*")) return l;
        }
        return null;
    }

    /** Starts within two hours: an explicit cue, or a time today in [now-10 min, now+120 min]. */
    static boolean startsSoon(String title, String text, int nowMinuteOfDay) {
        String all = ((title == null ? "" : title) + "\n" + (text == null ? "" : text));
        String lower = all.toLowerCase(Locale.ROOT);
        if (lower.contains("tomorrow")) return false;
        if (SOON.matcher(all).find()) return true;
        if (nowMinuteOfDay < 0) return false;
        Matcher m = TIME.matcher(all);
        if (m.find()) {
            String[] hm = m.group(1).split("[:.]");
            int mins = Integer.parseInt(hm[0]) * 60 + Integer.parseInt(hm[1]);
            int d = mins - nowMinuteOfDay;
            return d >= -10 && d <= 120;
        }
        return false;
    }

    /** Useful actions for a calendar/reminder notification (0 to 2). Empty means: post nothing. */
    static List<Suggestion> usefulActions(String pkg, String title, String text, int nowMinuteOfDay) {
        List<Suggestion> out = new ArrayList<>();
        String t = title == null ? "" : title.trim();
        if (t.isEmpty() || DOSE.matcher(t).find()) return out;
        String who = person(t, text);
        String evt = NotifContext.clip(t, 60);
        String time = firstTime((text == null ? "" : text) + " " + t);
        if (who != null) {
            if (isCallStyle(t)) {
                out.add(new Suggestion("message", "Message " + who, evt, "Message " + who + ": free for a call?",
                        "share", "Are you free for a quick call?", pkg, pkg + "|calmsg|" + who));
            } else {
                out.add(new Suggestion("message", "Message " + who, evt, "Message " + who + ": running late",
                        "share", "Running a bit late, be there soon", pkg, pkg + "|late|" + who));
                out.add(new Suggestion("message", "Remind " + who, evt, "Remind " + who,
                        "share", "Just a reminder: " + evt + (time != null ? " at " + time : ""), pkg, pkg + "|remind|" + who));
            }
        }
        if (out.size() < 2) {
            String loc = location(text);
            if (loc != null && startsSoon(t, text, nowMinuteOfDay)) {
                out.add(new Suggestion("navigate", "Navigate", loc, "Navigate", "navigate", loc, pkg, pkg + "|calnav|" + loc));
            }
        }
        return out.size() > 2 ? new ArrayList<>(out.subList(0, 2)) : out;
    }

    private static String firstTime(String s) {
        Matcher m = TIME.matcher(s);
        return m.find() ? m.group(1).replace('.', ':') : null;
    }

    /** True for actions that add an event; never offered for calendar sources. */
    static boolean isAddEvent(Suggestion s) {
        return s != null && ("calendar".equals(s.type) || "calendar".equals(s.actionKind));
    }
}
