package uk.localresearch.oneuimodule2;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Person;
import android.app.RemoteInput;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.StatusBarNotification;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Snapshot of one notification, taken on the binder thread. Stays in memory only. */
final class NotifContext {
    static final class Msg {
        final String sender; // null = the phone owner
        final String text;
        final long time;
        final String mime;   // non-null for photos/media
        Msg(String sender, String text, long time, String mime) {
            this.sender = sender; this.text = text; this.time = time; this.mime = mime;
        }
    }

    String pkg = "";
    String key;                 // StatusBarNotification key of the source notification
    String appLabel = "";
    String title = "";
    String text = "";
    String category;
    String channel;
    String convTitle;
    boolean isGroup;
    String selfName;
    boolean ongoing;
    int flags;
    final List<Msg> messages = new ArrayList<>();
    PendingIntent replyIntent;
    PendingIntent contentIntent;   // opens the conversation (used by the sheet's pencil button)
    RemoteInput[] remoteInputs;
    String replyResultKey;
    boolean messagingStyle;        // v2.8: template is MessagingStyle (or it carries EXTRA_MESSAGES)
    boolean updateOfLive;          // v2.8: the app updated a notification that was already showing

    /** v2.8: only real conversations get replies (see ConversationGate). */
    boolean isMessage() { return conversationReason() == null; }

    /** Null for a real conversation, else a short reason code (no content) for the log. */
    String conversationReason() {
        return ConversationGate.conversationReason(messagingStyle || !messages.isEmpty(),
                Notification.CATEGORY_MESSAGE.equals(category), canDirectReply(),
                (flags & Notification.FLAG_GROUP_SUMMARY) != 0, title, convTitle, text, messages.size());
    }

    boolean lastIsMine() { return !messages.isEmpty() && messages.get(messages.size() - 1).sender == null; }

    boolean canDirectReply() { return replyIntent != null && remoteInputs != null && replyResultKey != null; }

    /** Name shown on the card, e.g. "Lisa Jayne" or the group name. */
    String who() {
        if (convTitle != null && convTitle.length() > 0) return convTitle;
        if (!messages.isEmpty()) {
            for (int i = messages.size() - 1; i >= 0; i--) if (messages.get(i).sender != null) return messages.get(i).sender;
        }
        return title;
    }

    /** Newest message from someone else, for the sheet headline. */
    String lastIncomingText() {
        for (int i = messages.size() - 1; i >= 0; i--) {
            Msg m = messages.get(i);
            if (m.sender != null) return describe(m);
        }
        return text == null ? "" : clip(text.replaceAll("\\s+", " ").trim(), 300);
    }

    String convKey() {
        return pkg + "|" + (convTitle != null && convTitle.length() > 0 ? convTitle : title);
    }

    /** All visible text, for hallucination checks. */
    String allText() {
        StringBuilder sb = new StringBuilder();
        sb.append(title).append('\n').append(text).append('\n');
        if (convTitle != null) sb.append(convTitle).append('\n');
        for (Msg m : messages) sb.append(m.sender == null ? "" : m.sender).append(": ").append(m.text).append('\n');
        return sb.toString();
    }

    /** Conversation lines for the reply prompt, newest last, at most 8. */
    String transcript() {
        SimpleDateFormat f = new SimpleDateFormat("HH:mm", Locale.UK);
        StringBuilder sb = new StringBuilder();
        int from = Math.max(0, messages.size() - 8);
        for (int i = from; i < messages.size(); i++) {
            Msg m = messages.get(i);
            String who = m.sender == null ? "Me" : m.sender;
            String body = describe(m);
            sb.append(who);
            if (m.time > 0) sb.append(" (").append(f.format(new Date(m.time))).append(")");
            sb.append(": ").append(body).append('\n');
        }
        if (sb.length() == 0) sb.append(title).append(": ").append(describe(new Msg(title, text, 0, null))).append('\n');
        return sb.toString();
    }

    static String describe(Msg m) {
        String t = m.text == null ? "" : m.text.replaceAll("\\s+", " ").trim();
        String lower = t.toLowerCase(Locale.ROOT);
        String media = null;
        if (m.mime != null) {
            if (m.mime.startsWith("image/")) media = "[sent a photo]";
            else if (m.mime.startsWith("video/")) media = "[sent a video]";
            else if (m.mime.startsWith("audio/")) media = "[sent a voice note]";
            else media = "[sent a file]";
        } else if (lower.matches("^(📷|🖼|photo|image)\\b.*") || lower.equals("photo")) media = "[sent a photo]";
        else if (lower.startsWith("🎥") || lower.equals("video")) media = "[sent a video]";
        else if (lower.startsWith("🎤") || lower.contains("voice message") || lower.contains("voice note")) media = "[sent a voice note]";
        else if (lower.equals("sticker") || lower.startsWith("sticker")) media = "[sent a sticker]";
        else if (lower.equals("gif")) media = "[sent a GIF]";
        else if (lower.startsWith("reacted ") || lower.matches(".*\\breacted\\b.*\\bto\\b.*")) media = "[reaction] " + t;
        if (media == null) return clip(t, 300);
        String caption = t.replaceAll("^(📷|🎥|🎤|🖼)\\s*", "");
        if (caption.equalsIgnoreCase("photo") || caption.equalsIgnoreCase("video") || caption.equalsIgnoreCase("sticker")
                || caption.equalsIgnoreCase("gif") || caption.toLowerCase(Locale.ROOT).contains("voice message") || media.startsWith("[reaction]")) {
            return media;
        }
        return media + (caption.length() > 0 ? " with caption: " + clip(caption, 200) : "");
    }

    @SuppressWarnings("deprecation")
    static NotifContext from(Context c, StatusBarNotification sbn) {
        NotifContext x = new NotifContext();
        x.pkg = sbn.getPackageName();
        x.key = sbn.getKey();
        Notification n = sbn.getNotification();
        x.ongoing = sbn.isOngoing();
        if (n == null) return x;
        x.flags = n.flags;
        x.contentIntent = n.contentIntent;
        x.category = n.category;
        x.channel = n.getChannelId();
        Bundle e = n.extras;
        if (e != null) {
            x.title = str(e.getCharSequence(Notification.EXTRA_TITLE));
            x.text = firstNonEmpty(str(e.getCharSequence(Notification.EXTRA_BIG_TEXT)),
                    str(e.getCharSequence(Notification.EXTRA_TEXT)), str(e.getCharSequence(Notification.EXTRA_SUB_TEXT)));
            x.convTitle = str(e.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE));
            x.isGroup = e.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false);
            String tpl = e.getString(Notification.EXTRA_TEMPLATE);
            x.messagingStyle = tpl != null && tpl.endsWith("MessagingStyle");
            try {
                Person me = e.getParcelable(Notification.EXTRA_MESSAGING_PERSON);
                if (me != null && me.getName() != null) x.selfName = me.getName().toString();
            } catch (Throwable ignored) {}
            if (x.selfName == null) x.selfName = str(e.getCharSequence(Notification.EXTRA_SELF_DISPLAY_NAME));
            try {
                Parcelable[] arr = e.getParcelableArray(Notification.EXTRA_MESSAGES);
                if (arr != null) {
                    int from = Math.max(0, arr.length - 8);
                    for (int i = from; i < arr.length; i++) {
                        if (!(arr[i] instanceof Bundle)) continue;
                        Bundle b = (Bundle) arr[i];
                        String sender = null;
                        try {
                            Person p = b.getParcelable("sender_person");
                            if (p != null && p.getName() != null) sender = p.getName().toString();
                        } catch (Throwable ignored) {}
                        if (sender == null && b.getCharSequence("sender") != null) sender = b.getCharSequence("sender").toString();
                        String body = str(b.getCharSequence("text"));
                        String mime = b.getString("type");
                        x.messages.add(new Msg(sender, body, b.getLong("time", 0), mime));
                    }
                }
            } catch (Throwable ignored) {}
            try {
                ApplicationInfo ai = e.getParcelable("android.appInfo");
                if (ai != null) x.appLabel = String.valueOf(c.getPackageManager().getApplicationLabel(ai));
            } catch (Throwable ignored) {}
        }
        if (x.appLabel == null || x.appLabel.length() == 0) {
            try {
                PackageManager pm = c.getPackageManager();
                x.appLabel = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(x.pkg, 0)));
            } catch (Throwable t) {
                x.appLabel = x.pkg;
            }
        }
        Notification.Action a = ReplySender.replyAction(n);
        if (a != null) {
            // Keep the original objects: they carry the notification's allowlist token.
            x.replyIntent = a.actionIntent;
            x.remoteInputs = a.getRemoteInputs();
            if (x.remoteInputs != null) for (RemoteInput ri : x.remoteInputs) {
                if (ri != null && ri.getAllowFreeFormInput()) { x.replyResultKey = ri.getResultKey(); break; }
            }
        }
        return x;
    }

    private static String str(CharSequence cs) { return cs == null ? "" : cs.toString(); }

    private static String firstNonEmpty(String... p) {
        for (String s : p) if (s != null && s.trim().length() > 0) return s;
        return "";
    }

    static String clip(String s, int n) {
        if (s == null) return "";
        String t = s.replaceAll("\\s+", " ").trim();
        return t.length() <= n ? t : t.substring(0, n - 1) + "…";
    }
}
