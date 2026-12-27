package uk.localresearch.oneuimodule2;

import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.os.Bundle;
import android.os.Parcelable;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.CalendarContract;
import android.widget.Toast;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Handles suggestion notification buttons. Everything stays on device. */
public final class SuggestionActionReceiver extends BroadcastReceiver {

    static final String ACTION = BuildConfig.APPLICATION_ID + ".SUGGESTION_ACTION";
    static final String EXTRA_KIND = "kind";
    static final String EXTRA_DATA = "data";
    static final String EXTRA_NID = "nid";
    static final String EXTRA_SOURCE_KEY = "source_key";

    /** Chip on a reply card. Sends only when the user taps it. */
    static PendingIntent pendingReply(Context c, SuggestionStore.Entry e, int idx, String text, String kind) {
        Intent i = new Intent(c, SuggestionActionReceiver.class);
        i.setAction(ACTION);
        i.setData(Uri.parse("suggest:" + e.id + "/r" + idx + "/" + kind));
        i.putExtra(EXTRA_KIND, kind);
        i.putExtra(EXTRA_DATA, text);
        i.putExtra(EXTRA_NID, e.id);
        // Only a key travels in the Intent. The PendingIntent itself must not be re-parcelled through our extras:
        // that copy loses the notification allowlist token and Android blocks the app's reply service.
        if (e.sourceKey != null) i.putExtra(EXTRA_SOURCE_KEY, e.sourceKey);
        return PendingIntent.getBroadcast(c, e.id * 8 + idx + 1, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static PendingIntent pending(Context c, int req, String kind, String data, int nid) {
        Intent i = new Intent(c, SuggestionActionReceiver.class);
        i.setAction(ACTION);
        i.setData(Uri.parse("suggest:" + nid + "/a" + req + "/" + kind));
        i.putExtra(EXTRA_KIND, kind);
        i.putExtra(EXTRA_DATA, data == null ? "" : data);
        i.putExtra(EXTRA_NID, nid);
        return PendingIntent.getBroadcast(c, req, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static final ExecutorService SEND_EXEC = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "suggest-send");
        t.setDaemon(true);
        return t;
    });

    /** Sends on a bounded daemon background pool and reports back on the main thread. User tap only. */
    static void sendAsync(final Context c, final SuggestionStore.Entry e, final String sourceKey, final String text,
                          final Runnable done) {
        final Context app = c.getApplicationContext();
        SEND_EXEC.execute(() -> {
            ReplySender.Result res = ReplySender.Result.FAILED;
            try {
                res = ReplySender.send(app, sourceKey != null ? sourceKey : (e == null ? null : e.sourceKey),
                        e == null ? null : e.replyIntent, e == null ? null : e.remoteInputs, text);
            } catch (Throwable ignored) {
            } finally {
                final ReplySender.Result finalRes = res;
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                    try {
                        if (finalRes == ReplySender.Result.CONFIRMED) {
                            toast(app, c.getString(R.string.ui_sent));
                        } else {
                            ClipboardManager cm = (ClipboardManager) app.getSystemService(Context.CLIPBOARD_SERVICE);
                            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Reply", text));
                            toast(app, finalRes == ReplySender.Result.UNCONFIRMED
                                    ? c.getString(R.string.ui_passed_to_the_app_but_not_confirmed)
                                    : c.getString(R.string.ui_couldn_t_send_directly_copied_instead));
                        }
                    } finally {
                        if (done != null) done.run();
                    }
                });
            }
        });
    }

    static PendingIntent pending(Context c, int nid, String kind, String data) {
        Intent i = new Intent(c, SuggestionActionReceiver.class);
        i.setAction(ACTION);
        i.setData(Uri.parse("suggest:" + nid + "/" + kind)); // unique
        i.putExtra(EXTRA_KIND, kind);
        i.putExtra(EXTRA_DATA, data == null ? "" : data);
        i.putExtra(EXTRA_NID, nid);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, nid, i, flags);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !ACTION.equals(intent.getAction())) return;
        String kind = intent.getStringExtra(EXTRA_KIND);
        String data = intent.getStringExtra(EXTRA_DATA);
        int nid = intent.getIntExtra(EXTRA_NID, 0);
        if (kind == null) kind = "";
        if (data == null) data = "";
        try {
            switch (kind) {
                case "send": {
                    final PendingResult pr = goAsync();
                    final int fnid = nid;
                    sendAsync(context, SuggestionStore.get(nid), intent.getStringExtra(EXTRA_SOURCE_KEY), data, () -> {
                        SuggestionStore.remove(fnid);
                        pr.finish();
                    });
                    break;
                }
                case "copy":
                    ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Suggestion", data));
                    toast(context, "Copied");
                    break;
                case "dial": {
                    Intent dial = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + data));
                    dial.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(dial);
                    break;
                }
                case "view_url": {
                    Uri u = Uri.parse(data);
                    String scheme = u.getScheme();
                    if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) break;
                    Intent view = new Intent(Intent.ACTION_VIEW, u);
                    view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(view);
                    break;
                }
                case "navigate": {
                    Uri u = Uri.parse("geo:0,0?q=" + Uri.encode(data));
                    Intent maps = new Intent(Intent.ACTION_VIEW, u);
                    maps.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(maps);
                    break;
                }
                case "calendar": {
                    String[] parts = data.split("\n", 2);
                    Intent cal = new Intent(Intent.ACTION_INSERT);
                    cal.setData(CalendarContract.Events.CONTENT_URI);
                    cal.putExtra(CalendarContract.Events.TITLE, parts[0]);
                    if (parts.length > 1) cal.putExtra(CalendarContract.Events.DESCRIPTION, parts[1]);
                    cal.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(cal);
                    break;
                }
                case "reminder":
                    setReminder(context, data);
                    break;
                case "share": { // v2.9: pick who to message (e.g. "Running a bit late")
                    Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, data);
                    Intent chooser = Intent.createChooser(send, "Send message");
                    chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(chooser);
                    break;
                }
                default:
                    break;
            }
        } catch (Throwable t) {
            toast(context, context.getString(R.string.ui_could_not_run_that_action));
        }
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && nid != 0) nm.cancel(nid);
        } catch (Throwable ignored) {}
    }

    private static void setReminder(Context context, String title) {
        long when = System.currentTimeMillis() + 60 * 60 * 1000L; // one hour from now
        try {
            Intent cal = new Intent(Intent.ACTION_INSERT);
            cal.setData(CalendarContract.Events.CONTENT_URI);
            cal.putExtra(CalendarContract.Events.TITLE, title);
            cal.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, when);
            cal.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, when + 30 * 60 * 1000L);
            cal.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(cal);
            return;
        } catch (Throwable ignored) {}
        try {
            // Fallback: open the clock app if calendar is missing
            Intent clock = context.getPackageManager().getLaunchIntentForPackage("com.sec.android.app.clockpackage");
            if (clock != null) {
                clock.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(clock);
                toast(context, "Open Clock to set a reminder for: " + title);
            } else {
                toast(context, context.getString(R.string.ui_no_calendar_app_to_set_a_reminder));
            }
        } catch (Throwable t) {
            toast(context, context.getString(R.string.ui_could_not_set_a_reminder));
        }
    }

    private static void toast(Context c, String s) {
        try { Toast.makeText(c, s, Toast.LENGTH_SHORT).show(); } catch (Throwable ignored) {}
    }
}
