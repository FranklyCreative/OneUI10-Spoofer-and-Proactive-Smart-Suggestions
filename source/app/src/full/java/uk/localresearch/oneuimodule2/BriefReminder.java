package uk.localresearch.oneuimodule2;

import android.app.*;
import android.content.*;
import java.util.Calendar;

/** A local alarm. No notification contents or listener calls are used to send it. */
public final class BriefReminder extends BroadcastReceiver {
    private static final int ID = 54828;
    private static final String CHANNEL = "local_brief_reminder";
    private static final String TICK = "uk.localresearch.oneuimodule2.BRIEF_TICK";
    static final String OPEN = "uk.localresearch.oneuimodule2.OPEN_LOCAL_BRIEF";

    static boolean enabled(Context c) { return BriefPage.prefs(c).getBoolean("daily",false); }
    static int minute(Context c) { return BriefPage.prefs(c).getInt("minute",18*60); }
    static boolean allowed(Context c) {
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        NotificationChannel channel=nm.getNotificationChannel(CHANNEL);
        return nm.areNotificationsEnabled() && (channel==null || channel.getImportance()!=NotificationManager.IMPORTANCE_NONE);
    }
    static Calendar next(Calendar now,int minute) {
        Calendar time=(Calendar)now.clone();
        time.set(Calendar.HOUR_OF_DAY,minute/60);
        time.set(Calendar.MINUTE,minute%60);
        time.set(Calendar.SECOND,0);
        time.set(Calendar.MILLISECOND,0);
        if(!time.after(now)) time.add(Calendar.DAY_OF_YEAR,1);
        return time;
    }
    static Calendar nextScheduled(Context c) {
        return SummarySchedule.next(BriefPage.prefs(c),Calendar.getInstance());
    }
    static void sync(Context c) {
        AlarmManager alarms=c.getSystemService(AlarmManager.class);
        PendingIntent tick=PendingIntent.getBroadcast(c,ID,new Intent(c,BriefReminder.class).setAction(TICK),
                PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        if(!enabled(c)) {
            alarms.cancel(tick);
            c.getSystemService(NotificationManager.class).cancel(ID);
            return;
        }
        alarms.setWindow(AlarmManager.RTC_WAKEUP,nextScheduled(c).getTimeInMillis(),
                15*60*1000L,tick);
    }
    @Override public void onReceive(Context c,Intent intent) {
        if(!enabled(c)) return;
        sync(c);
        if(!TICK.equals(intent.getAction()) || !allowed(c) || SummarySchedule.quiet(BriefPage.prefs(c),Calendar.getInstance())) return;
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Daily summary reminder",NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open=PendingIntent.getActivity(c,ID,new Intent(c,SettingsActivity.class).setAction(OPEN),
                PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        try {
            nm.notify(ID,new Notification.Builder(c,CHANNEL)
                    .setSmallIcon(R.drawable.ic_oui_notification_outline)
                    .setContentTitle("Notification summaries")
                    .setContentText("Open OneUi Pro to catch up on your selected apps.")
                    .setContentIntent(open).setAutoCancel(true).setLocalOnly(true)
                    .setVisibility(Notification.VISIBILITY_PRIVATE).build());
        } catch(SecurityException ignored) { /* Notification permission was revoked. */ }
    }
}
