package uk.localresearch.oneuimodule2;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * Posts a dedicated OneUi Pro notification so the opt-in GUS test hook can attach
 * nudge_action_gus / nudge_recall_gus chips. The reply bridge still rejects this package
 * through SysUiPayload.validKey. This path uses SysUiPayload.isGusSelfTestKey instead.
 */
final class GusNudgeSelfTest {
    private GusNudgeSelfTest() {}

    static final String CHANNEL_ID = "gus_nudge_test";

    static boolean post(Context ctx) {
        if (ctx == null) return false;
        try {
            NotificationManager nm = ctx.getSystemService(NotificationManager.class);
            if (nm == null) return false;
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID, ctx.getString(R.string.ui_gus_nudge_test), NotificationManager.IMPORTANCE_DEFAULT);
                ch.setDescription(ctx.getString(R.string.ui_opt_in_system_ui_gus_chip_self));
                nm.createNotificationChannel(ch);
            }
            Intent open = new Intent(ctx, SettingsActivity.class);
            PendingIntent pi = PendingIntent.getActivity(ctx, SysUiPayload.GUS_SELF_TEST_ID, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(ctx, CHANNEL_ID)
                    : new Notification.Builder(ctx);
            Notification n = b.setSmallIcon(R.drawable.sparkle_small)
                    .setContentTitle(SysUiPayload.GUS_SELF_TEST_TITLE)
                    .setContentText(SysUiPayload.GUS_SELF_TEST_TEXT)
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .setCategory(Notification.CATEGORY_MESSAGE)
                    .build();
            nm.notify(SysUiPayload.GUS_SELF_TEST_TAG, SysUiPayload.GUS_SELF_TEST_ID, n);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    static void cancel(Context ctx) {
        if (ctx == null) return;
        try {
            NotificationManager nm = ctx.getSystemService(NotificationManager.class);
            if (nm != null) nm.cancel(SysUiPayload.GUS_SELF_TEST_TAG, SysUiPayload.GUS_SELF_TEST_ID);
        } catch (Throwable ignored) {}
    }
}
