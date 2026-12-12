package uk.localresearch.oneuimodule2;

import android.app.ActivityOptions;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;
import android.util.Log;

/** Sends a reply through the source app's own RemoteInput reply action. Only ever called after a user tap. */
final class ReplySender {
    private ReplySender() {}

    enum Result { CONFIRMED, UNCONFIRMED, FAILED }

    /** Picks the reply action from a live notification. Null if it has none. */
    static Notification.Action replyAction(Notification n) {
        if (n == null || n.actions == null) return null;
        int len = n.actions.length;
        int[] sem = new int[len];
        boolean[] free = new boolean[len], ctx = new boolean[len];
        for (int i = 0; i < len; i++) {
            Notification.Action a = n.actions[i];
            if (a == null || a.actionIntent == null) continue;
            sem[i] = a.getSemanticAction();
            ctx[i] = a.isContextual();
            RemoteInput[] ris = a.getRemoteInputs();
            if (ris != null) for (RemoteInput ri : ris) if (ri != null && ri.getAllowFreeFormInput()) free[i] = true;
        }
        int idx = ReplyTarget.chooseAction(sem, free, ctx);
        return idx < 0 ? null : n.actions[idx];
    }

    /** Fill-in intent exactly as System UI builds it for its own smart replies. */
    static Intent fillIntent(RemoteInput[] inputs, String text) {
        Bundle results = new Bundle();
        for (RemoteInput ri : inputs) {
            if (ri != null && ri.getAllowFreeFormInput()) results.putCharSequence(ri.getResultKey(), text);
        }
        Intent fill = new Intent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        RemoteInput.addResultsToIntent(inputs, fill, results);
        RemoteInput.setResultsSource(fill, RemoteInput.SOURCE_CHOICE);
        return fill;
    }

    /**
     * Blocking (up to ~5 s): call off the main thread. Uses the live notification's own PendingIntent (fresh from
     * the listener, so it still carries the notification allowlist token), else the original in-memory object.
     */
    static Result send(Context c, String sourceKey, PendingIntent storedPi, RemoteInput[] storedInputs, String text) {
        long t0 = SystemClock.elapsedRealtime();
        if (text == null || text.trim().isEmpty()) return Result.FAILED;
        PendingIntent pi = null;
        RemoteInput[] inputs = null;
        StatusBarNotification live = SuggestionsListenerService.findActive(sourceKey);
        Notification.Action a = live == null ? null : replyAction(live.getNotification());
        ReplyTarget.Source src = ReplyTarget.pick(a != null, storedPi != null && storedInputs != null);
        if (src == ReplyTarget.Source.FRESH_FROM_LISTENER) {
            pi = a.actionIntent;
            inputs = a.getRemoteInputs();
        } else if (src == ReplyTarget.Source.ORIGINAL_IN_MEMORY) {
            pi = storedPi;
            inputs = storedInputs;
        }
        if (pi == null || inputs == null || inputs.length == 0) {
            GemmaRuntime.record(c, "send", "no-reply-action", 0);
            return Result.FAILED;
        }
        long sentAt = SystemClock.elapsedRealtime();
        try {
            Bundle opts = null;
            if (Build.VERSION.SDK_INT >= 34) {
                ActivityOptions ao = ActivityOptions.makeBasic();
                ao.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                opts = ao.toBundle();
            }
            Context sender = SuggestionsListenerService.instanceOr(c);
            pi.send(sender, 0, fillIntent(inputs, text.trim()), null, null, null, opts);
        } catch (Throwable t) {
            GemmaRuntime.record(c, "send", "error:" + t.getClass().getSimpleName(), 0);
            Log.w(SuggestionsConfig.TAG, "reply send failed: " + t.getClass().getSimpleName());
            return Result.FAILED;
        }
        // The source app updates or removes its notification once it has taken the reply.
        while (SystemClock.elapsedRealtime() - sentAt < 5000) {
            if (ReplyTarget.confirmed(SuggestionsListenerService.lastChange(sourceKey), sentAt)) {
                GemmaRuntime.record(c, "send", "confirmed:" + src, SystemClock.elapsedRealtime() - t0);
                return Result.CONFIRMED;
            }
            SystemClock.sleep(150);
        }
        GemmaRuntime.record(c, "send", "unconfirmed:" + src, SystemClock.elapsedRealtime() - t0);
        return Result.UNCONFIRMED;
    }
}
