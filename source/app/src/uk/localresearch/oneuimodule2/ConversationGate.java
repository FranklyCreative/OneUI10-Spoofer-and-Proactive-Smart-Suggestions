package uk.localresearch.oneuimodule2;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * v2.8: decides whether a notification is a real conversation worth reply suggestions.
 * Pure Java (no Android types) so it is unit tested on the JVM.
 *
 * A conversation is: a MessagingStyle notification with a free-form RemoteInput reply action, or a
 * CATEGORY_MESSAGE notification with a free-form reply action. Like / follow / repost / reaction alerts
 * and summaries are never conversations, even when the app (X does this) wraps them in MessagingStyle
 * with a reply action.
 */
final class ConversationGate {
    private ConversationGate() {}

    static final String OK = null;

    // Title-level engagement alerts: "Liked by Lisajayne", "Reposted by Frank", "Aaron and 3 others liked your post".
    private static final Pattern TITLE_ALERT = Pattern.compile(
            "(?iu)^\\W*(liked|reposted|retweeted|quoted|bookmarked|followed|viewed|shared) by\\b"
            + "|\\b(liked|likes|reposted|reposts|retweeted|reshared|quoted|bookmarked) (your|you)\\b"
            + "|\\b(started following|followed|follows) you\\b"
            + "|\\bnew followers?\\b"
            + "|\\band \\d+ others?\\b"
            + "|^\\W*(new )?(posts?|tweets?|videos?) from\\b"
            + "|^\\W*\\d+\\s+new (messages|notifications|posts|alerts)\\b"
            + "|\\b(trending|recommended for you|in case you missed it|top posts|daily digest|weekly digest|recap|highlights for you)\\b"
            + "|\\bsummary\\b");

    // Body-level alert lines, only checked when the notification carries at most one message.
    private static final Pattern BODY_ALERT = Pattern.compile(
            "(?iu)^\\W*\\S.{0,60}?\\b(liked|reposted|retweeted|quoted|bookmarked|reacted to|shared) your "
            + "(post|tweet|reply|comment|photo|video|reel|story|message|status|note)\\b"
            + "|^\\W*\\S.{0,60}?\\b(started following|followed) you\\b"
            + "|^\\W*\\S.{0,60}?\\blikes? your (post|tweet|reply|comment|photo|video|reel|story)\\b");

    /** Null if this looks like a like/follow/repost/summary alert; otherwise the reason it was rejected. */
    static String engagementReason(String title, String convTitle, String text, int messageCount) {
        if (matches(TITLE_ALERT, title)) return "alert-title";
        if (matches(TITLE_ALERT, convTitle)) return "alert-convtitle";
        if (messageCount <= 1 && matches(BODY_ALERT, firstLine(text))) return "alert-body";
        return null;
    }

    static boolean isEngagementAlert(String title, String convTitle, String text, int messageCount) {
        return engagementReason(title, convTitle, text, messageCount) != null;
    }

    /**
     * Null (OK) if this is a real conversation; otherwise a short reason code for the log (no content).
     * @param messagingStyle  template is Notification$MessagingStyle (or EXTRA_MESSAGES present)
     * @param categoryMessage category == CATEGORY_MESSAGE
     * @param freeFormReply   has a non-contextual reply action with a free-form RemoteInput
     */
    static String conversationReason(boolean messagingStyle, boolean categoryMessage, boolean freeFormReply,
                                     boolean groupSummary, String title, String convTitle, String text, int messageCount) {
        if (groupSummary) return "summary";
        if (!freeFormReply) return "no-reply-action";
        if (!messagingStyle && !categoryMessage) return "not-chat";
        String alert = engagementReason(title, convTitle, text, messageCount);
        if (alert != null) return alert;
        return OK;
    }

    static boolean isConversation(boolean messagingStyle, boolean categoryMessage, boolean freeFormReply,
                                  boolean groupSummary, String title, String convTitle, String text, int messageCount) {
        return conversationReason(messagingStyle, categoryMessage, freeFormReply, groupSummary, title, convTitle, text, messageCount) == null;
    }

    /**
     * Whether a chat whose newest message is mine should be skipped ("I've already replied").
     * Only when the app updated a notification that was already showing (it appended my reply).
     * A freshly posted notification is a new incoming message even if the app's history ends oddly.
     */
    static boolean skipSelfLast(boolean lastIsMine, boolean updateOfLiveNotification) {
        return lastIsMine && updateOfLiveNotification;
    }

    /** Vector loads every xposed_init class in every scoped process; the System UI hooks run only in System UI itself. */
    static boolean isSystemUiProcess(String packageName, String processName) {
        if (!"com.android.systemui".equals(packageName)) return false;
        return processName == null || "com.android.systemui".equals(processName);
    }

    private static boolean matches(Pattern p, String s) {
        return s != null && !s.isEmpty() && p.matcher(s).find();
    }

    private static String firstLine(String s) {
        if (s == null) return "";
        String t = s.trim();
        int nl = t.indexOf('\n');
        return (nl >= 0 ? t.substring(0, nl) : t).toLowerCase(Locale.ROOT);
    }
}
