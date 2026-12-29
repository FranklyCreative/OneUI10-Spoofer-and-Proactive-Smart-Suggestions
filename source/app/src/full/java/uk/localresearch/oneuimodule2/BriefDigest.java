package uk.localresearch.oneuimodule2;

import android.app.Notification;
import android.app.Person;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.StatusBarNotification;
import java.util.*;
import java.util.regex.Pattern;

/** Extractive highlights. No network, notification history, storage or logging. */
final class BriefDigest {
    static final String WA = "com.whatsapp", TG = "org.telegram.messenger";
    private static final Pattern PRIVATE = Pattern.compile(
            "(?iu)\\b(?:otp|pin|passcode|password|2fa|mfa|verification|security code|login code|sign.in code|one.time|authentication|auth code|reset code|do not share|don't share)\\b|(?<!\\d)(?:\\d[ -]?){4,8}(?!\\d)");
    private static final Pattern ACTION = Pattern.compile(
            "(?iu)\\b(?:please|can you|could you|need you|let me know|reply|confirm|deadline|due|urgent|remind|rescheduled|cancelled|delayed|delivery|arrives?|meeting)\\b|[?？]");
    private static final Pattern WHEN = Pattern.compile(
            "(?iu)\\b(?:today|tomorrow|tonight|morning|evening|monday|tuesday|wednesday|thursday|friday|saturday|sunday|\\d{1,2}(?::\\d{2}|\\s?(?:am|pm)))\\b");
    private static final Pattern SPACE = Pattern.compile("[\\s\\p{Z}\\p{Cc}\\u202a-\\u202e\\u2066-\\u2069]+");
    private static final Pattern HIDDEN = Pattern.compile("(?iu)^(?:\\d+ )?(?:new |unread )?(?:messages?|notifications?|content hidden|new messages? received|hidden content)(?: from \\d+ chats?)?[.!]?$");

    static boolean allowed(String pkg) {
        if (pkg == null || pkg.isEmpty() || pkg.equals(Config.PKG) || Config.isBlocked(pkg,pkg)) return false;
        String lower = pkg.toLowerCase(Locale.ROOT);
        return !lower.contains("bank") && !lower.contains("wallet") && !lower.contains("authenticator")
                && !lower.contains("password") && !lower.contains("barclays") && !lower.contains("paypal")
                && !lower.contains("revolut") && !lower.contains("monzo") && !lower.contains("starling")
                && !lower.contains("samsungpass") && !lower.contains("shealth") && !lower.contains("google.android.apps.auth");
    }

    static String clean(CharSequence in) {
        if (in == null) return "";
        return SPACE.matcher(in.subSequence(0, Math.min(in.length(), 1600))).replaceAll(" ").trim();
    }

    static String clip(String s, int length) {
        if (s.codePointCount(0,s.length()) <= length) return s;
        int end = s.offsetByCodePoints(0,length-1);
        int space = s.lastIndexOf(' ',end);
        return s.substring(0,space > end*2/3 ? space : end) + "…";
    }

    static final class ThreadSummary {
        final String pkg, title;
        long latest;
        private final Set<String> seen = new HashSet<>();
        private int filtered;
        String recent = "", highlight = "";
        int score = -1;
        long highlightTime;
        ThreadSummary(String pkg,String title) { this.pkg=pkg; this.title=title; }
        int count() { return seen.size(); }
        void accept(String body, String author, long time) {
            if (body.isEmpty() || HIDDEN.matcher(body).matches() || PRIVATE.matcher(body).find()
                    || PRIVATE.matcher(author).find()) { filtered++; return; }
            if (!seen.add(author+"\n"+body)) return;
            String prefix = author.isEmpty() || title.equals(author) ? "" : clip(author,24)+" · ";
            String last = "";
            for (String part : body.split("(?<=[.!?。！？])\\s+", 12)) {
                if (part.isEmpty()) continue;
                last = prefix+part;
                int rank = (ACTION.matcher(part).find()?3:0) + (WHEN.matcher(part).find()?2:0);
                if (rank > score || (rank == score && time >= highlightTime)) {
                    score=rank; highlight=last; highlightTime=time;
                }
            }
            if (time>=latest) { recent=last; latest=time; }
        }
        String summary() {
            if (score <= 0 || highlight.equals(recent) || recent.isEmpty()) return clip(highlight,150);
            return clip(highlight,105)+"\n"+clip(recent,85);
        }
    }

    // Keep only reason counts for the last explicit scan, never notification content or identifiers.
    private static volatile String lastCount;
    static String exclusionSummary() {
        return lastCount==null ? "Open a summary to check active notifications. Only selected apps in this profile are included."
                : "Last check of selected apps\n"+lastCount;
    }

    static List<ThreadSummary> collect(StatusBarNotification[] active, Set<String> selected) {
        return collect(null,active,selected);
    }

    static List<ThreadSummary> collect(android.content.Context context, StatusBarNotification[] active, Set<String> selected) {
        int background=0, muted=0, privateContent=0, answered=0, unreadable=0, duplicate=0;
        Map<String,ThreadSummary> result = new LinkedHashMap<>();
        for (StatusBarNotification sbn : active) {
            if (sbn==null || !selected.contains(sbn.getPackageName()) || !allowed(sbn.getPackageName())
                    || !android.os.Process.myUserHandle().equals(sbn.getUser())) continue;
            try {
                Notification n=sbn.getNotification();
                if (n==null || n.extras==null || sbn.isOngoing() || n.visibility==Notification.VISIBILITY_SECRET
                        || (n.flags & (Notification.FLAG_GROUP_SUMMARY | Notification.FLAG_FOREGROUND_SERVICE))!=0
                        || Notification.CATEGORY_CALL.equals(n.category) || Notification.CATEGORY_TRANSPORT.equals(n.category)
                        || Notification.CATEGORY_PROGRESS.equals(n.category) || Notification.CATEGORY_SERVICE.equals(n.category)) {
                    if (n!=null && n.visibility==Notification.VISIBILITY_SECRET) privateContent++;
                    else background++;
                    continue;
                }
                Bundle e=n.extras;
                String title=clean(e.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE));
                if(title.isEmpty()) title=clean(e.getCharSequence(Notification.EXTRA_TITLE));
                if(PRIVATE.matcher(title).find()) { privateContent++; continue; }
                if (context!=null && SummarySchedule.paused(context,sbn.getPackageName(),clip(title,60))) {
                    muted++;
                    continue;
                }
                String key=sbn.getPackageName()+"\n"+(n.getShortcutId()!=null?n.getShortcutId():title);
                ThreadSummary t=result.get(key);
                if(t==null) {
                    t=new ThreadSummary(sbn.getPackageName(),clip(title,60));
                    result.put(key,t);
                }
                int before=t.count(), filtered=t.filtered;
                boolean replied=false;
                Parcelable[] messages=e.getParcelableArray(Notification.EXTRA_MESSAGES);
                if(messages!=null && messages.length!=0) {
                    for(int j=messages.length-1;j>=Math.max(0,messages.length-25);j--) {
                        if(!(messages[j] instanceof Bundle)) continue;
                        Bundle msg=(Bundle)messages[j];
                        Person sender=msg.getParcelable("sender_person");
                        String from=clean(sender==null ? msg.getCharSequence("sender") : sender.getName());
                        // A null sender is our own reply. Don't surface messages already answered.
                        if(from.isEmpty()) { replied=true; break; }
                        t.accept(clean(msg.getCharSequence("text")),from,msg.getLong("time",sbn.getPostTime())+j);
                    }
                } else {
                    CharSequence[] lines=e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
                    if(lines!=null && lines.length>0) {
                        for(int j=0;j<Math.min(25,lines.length);j++) t.accept(clean(lines[j]),"",sbn.getPostTime()-j);
                    } else {
                        String body=clean(e.getCharSequence(Notification.EXTRA_BIG_TEXT));
                        if(body.isEmpty()) body=clean(e.getCharSequence(Notification.EXTRA_TEXT));
                        t.accept(body,"",sbn.getPostTime());
                    }
                }
                if (t.count()==before) {
                    if (t.filtered>filtered) privateContent++;
                    else if (replied) answered++;
                    else if (before>0) duplicate++;
                    else unreadable++;
                }
            } catch (RuntimeException ignored) { unreadable++; }
        }
        if (context!=null) lastCount="Group, call or ongoing alerts  "+background
                +"\nHidden, empty or sensitive text  "+privateContent
                +"\nPaused conversations  "+muted+"\nAlready answered  "+answered
                +"\nRepeated items  "+duplicate+"\nUnreadable  "+unreadable;
        List<ThreadSummary> rows=new ArrayList<>(result.values());
        rows.removeIf(row -> row.count()==0);
        rows.sort(Comparator.comparingLong((ThreadSummary row)->row.latest).reversed());
        return rows;
    }

    static List<ThreadSummary> sample() {
        ThreadSummary a=new ThreadSummary(WA,"Sam");
        a.accept("The train is delayed. Can we meet at 5:30 instead?", "",1);
        a.accept("I’ll wait by the station entrance.", "",2);
        ThreadSummary b=new ThreadSummary(TG,"Design group");
        b.accept("The new mockups are ready.", "Kit",3);
        b.accept("Please pick a layout by Friday.", "Sam",4);
        return Arrays.asList(b,a);
    }
}
