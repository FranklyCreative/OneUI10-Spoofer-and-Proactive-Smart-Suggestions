package uk.localresearch.oneuimodule2;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import java.text.DateFormat;
import java.util.Date;
import java.util.concurrent.TimeUnit;

/** Full only. Never reads module settings, notifications, credentials or user content. */
public final class ReleaseAlertJob extends JobService {
    private static final int JOB = 44001;
    static final int REQUEST = 4402;
    private static final String CHANNEL = "release_alerts";
    private JobParameters running;

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("release_alert_settings", MODE_PRIVATE);
    }

    static boolean enabled(Context c) {
        return prefs(c).getBoolean("enabled",false);
    }

    private static boolean allowed(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel channel = nm.getNotificationChannel(CHANNEL);
        return nm.areNotificationsEnabled() &&
                (channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE);
    }

    static String summary(Context c) {
        if (!enabled(c)) return c.getString(R.string.alert_daily);
        if (!allowed(c)) return c.getString(R.string.alert_blocked);
        long time = prefs(c).getLong("checked",0);
        return time == 0 ? c.getString(R.string.alert_daily) :
                c.getString(R.string.alert_checked, DateFormat.getDateTimeInstance(
                        DateFormat.SHORT,DateFormat.SHORT).format(new Date(time)));
    }

    static boolean resume(SettingsActivity a) {
        if (enabled(a)) {
            if (a.getSystemService(JobScheduler.class).getPendingJob(JOB)==null) schedule(a);
            return false;
        }
        if (prefs(a).getBoolean("asked",false) || a.isFinishing() || a.isDestroyed()) return false;
        prefs(a).edit().putBoolean("asked",true).apply();
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(a)
                .setTitle(R.string.alert_prompt).setMessage(R.string.alert_detail)
                .setNegativeButton(R.string.alert_no,null)
                .setPositiveButton(R.string.alert_yes,(d,w)->change(a,true)));
        return true;
    }

    private static void schedule(SettingsActivity a) {
        JobScheduler scheduler = a.getSystemService(JobScheduler.class);
        JobInfo job = new JobInfo.Builder(JOB,new ComponentName(a,ReleaseAlertJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true).setPeriodic(TimeUnit.DAYS.toMillis(1)).build();
        try {
            if (scheduler.schedule(job)==JobScheduler.RESULT_SUCCESS) return;
        } catch (RuntimeException ignored) { }
        prefs(a).edit().putBoolean("enabled",false).apply();
        Toast.makeText(a,R.string.alert_failed,Toast.LENGTH_LONG).show();
    }

    static void permissionResult(SettingsActivity a,int[] result) {
        if (result.length>0 && result[0]==PackageManager.PERMISSION_GRANTED) change(a,true);
        else a.refreshCurrentFragmentPublic();
    }

    static void change(SettingsActivity a,boolean on) {
        NotificationManager nm = a.getSystemService(NotificationManager.class);
        if (!on) {
            prefs(a).edit().putBoolean("enabled",false).apply();
            a.getSystemService(JobScheduler.class).cancel(JOB);
            nm.cancel(JOB);
        } else {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,a.getString(R.string.alert_title),
                    NotificationManager.IMPORTANCE_DEFAULT));
            if (Build.VERSION.SDK_INT>=33 && a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                    !=PackageManager.PERMISSION_GRANTED && !prefs(a).getBoolean("requested",false)) {
                prefs(a).edit().putBoolean("requested",true).apply();
                a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},REQUEST);
                return;
            }
            if (!allowed(a)) {
                boolean app = !nm.areNotificationsEnabled();
                a.startActivity(new Intent(app ? Settings.ACTION_APP_NOTIFICATION_SETTINGS :
                        Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE,a.getPackageName())
                        .putExtra(Settings.EXTRA_CHANNEL_ID,CHANNEL));
            } else {
                prefs(a).edit().putBoolean("enabled",true).apply();
                schedule(a);
            }
        }
        a.getWindow().getDecorView().post(a::refreshCurrentFragmentPublic);
    }

    @Override public boolean onStartJob(JobParameters params) {
        if (!enabled(this) || !allowed(this)) return false;
        running = params;
        new Thread(() -> {
            UpdateChecker.CheckResult result = UpdateChecker.fetchLatestRelease();
            getMainExecutor().execute(() -> {
                if (running != params) return;
                running = null;
                try {
                    if (enabled(this) && allowed(this) && result.info != null) publish(result.info);
                } finally {
                    jobFinished(params,false);
                }
            });
        },"ReleaseCheck").start();
        return true;
    }

    private void publish(UpdateChecker.ReleaseInfo info) {
        SharedPreferences settings = prefs(this);
        settings.edit().putLong("checked",System.currentTimeMillis()).apply();
        if (!UpdateChecker.shouldNotify(BuildConfig.VERSION_NAME,info,settings.getString("last",""))) {
            if (!UpdateChecker.isNewer(BuildConfig.VERSION_NAME,info.tagName))
                getSystemService(NotificationManager.class).cancel(JOB);
            return;
        }
        Intent view = new Intent(Intent.ACTION_VIEW,Uri.parse(info.htmlUrl));
        PendingIntent open = PendingIntent.getActivity(this,JOB,view,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification alert = new Notification.Builder(this,CHANNEL)
                .setSmallIcon(R.drawable.ic_oui_download_circle_outline)
                .setContentTitle(getString(R.string.alert_version,info.tagName))
                .setContentText(getString(R.string.alert_body))
                .setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(true).build();
        try {
            getSystemService(NotificationManager.class).notify(JOB,alert);
            settings.edit().putString("last",info.tagName).apply();
        } catch (SecurityException ignored) { /* Notification access changed mid-check. */ }
    }

    @Override public boolean onStopJob(JobParameters params) {
        if (running==params) running=null;
        return false;
    }
}
