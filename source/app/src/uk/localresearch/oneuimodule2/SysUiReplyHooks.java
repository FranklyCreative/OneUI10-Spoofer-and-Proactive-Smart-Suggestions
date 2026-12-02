package uk.localresearch.oneuimodule2;

import android.app.Application;
import android.app.Instrumentation;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.AnimationDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.notification.NotificationListenerService;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * System UI side (needs com.android.systemui ticked in Vector). Puts Gemma's replies into the source app's own
 * notification, in Samsung's smart reply pills (the Highlights / priority card uses the same SmartReplyView):
 *  - thinking: Ranking nudge status 1, so Samsung shows its own Galaxy AI loading chip;
 *  - ready: Ranking smart replies become the Gemma replies, and each pill gets a sparkle that shimmers briefly.
 * System UI sends the reply itself through the app's RemoteInput, exactly as for Samsung's own chips.
 * Every hook is wrapped: on any error it leaves System UI's own values untouched.
 */
public final class SysUiReplyHooks implements IXposedHookLoadPackage {
    private static final String TAG = "OneUI10SysUiReplies";
    private static final String SYSUI = "com.android.systemui";

    static final class St {
        final int status;
        final ArrayList<CharSequence> replies;
        final long until;
        St(int status, List<String> r, long until) {
            this.status = status;
            this.replies = new ArrayList<>(r);
            this.until = until;
        }
    }

    static final ConcurrentHashMap<String, St> MAP = new ConcurrentHashMap<>();
    private static volatile Object prepCoord;
    private static volatile Handler main;
    private static volatile boolean registered;
    private static volatile Bitmap[] frames;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        // v2.8: Vector instantiates this class in every scoped process (Good Lock, Lockstar, ...). Do nothing there.
        if (!ConversationGate.isSystemUiProcess(lp.packageName, lp.processName)) return;
        final ClassLoader cl = lp.classLoader;
        Log.w(TAG, "loading in System UI pid " + android.os.Process.myPid());

        safe("appOnCreate", () -> XposedHelpers.findAndHookMethod(Instrumentation.class, "callApplicationOnCreate",
                Application.class, new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p) {
                        try { register((Application) p.args[0]); } catch (Throwable t) { Log.w(TAG, "register: " + t); }
                    }
                }));

        safe("getSmartReplies", () -> XposedHelpers.findAndHookMethod(NotificationListenerService.Ranking.class,
                "getSmartReplies", new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p) {
                        try {
                            St s = live(((NotificationListenerService.Ranking) p.thisObject).getKey());
                            if (s != null && s.status == SysUiPayload.NUDGE_READY && !s.replies.isEmpty()) {
                                p.setResult(new ArrayList<>(s.replies));
                            }
                        } catch (Throwable ignored) {}
                    }
                }));

        // Samsung-only method; skipped quietly if this build doesn't have it.
        safe("getNotificationNudgeStatus", () -> XposedBridge.hookAllMethods(NotificationListenerService.Ranking.class,
                "getNotificationNudgeStatus", new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p) {
                        try {
                            St s = live(((NotificationListenerService.Ranking) p.thisObject).getKey());
                            if (s != null) p.setResult(s.status);
                        } catch (Throwable ignored) {}
                    }
                }));

        safe("PreparationCoordinator", () -> {
            Class<?> c = XposedHelpers.findClassIfExists(
                    "com.android.systemui.statusbar.notification.collection.coordinator.PreparationCoordinator", cl);
            if (c != null) XposedBridge.hookAllMethods(c, "attach", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) { prepCoord = p.thisObject; }
            });
        });

        safe("inflateSmartReplyViewHolder", () -> {
            Class<?> c = XposedHelpers.findClassIfExists("com.android.systemui.statusbar.policy.SmartReplyStateInflaterImpl", cl);
            if (c != null) XposedBridge.hookAllMethods(c, "inflateSmartReplyViewHolder", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    try { decorate(p.args.length > 2 ? p.args[2] : null, p.getResult()); } catch (Throwable ignored) {}
                }
            });
        });
    }

    private interface Hook { void run() throws Throwable; }

    private static void safe(String name, Hook h) {
        try { h.run(); } catch (Throwable t) { Log.w(TAG, "hook " + name + " skipped: " + t.getClass().getSimpleName()); }
    }

    static St live(String key) {
        if (key == null) return null;
        St s = MAP.get(key);
        if (s == null) return null;
        if (SysUiPayload.expired(s.until, System.currentTimeMillis())) {
            MAP.remove(key);
            return null;
        }
        return s;
    }

    private static void register(Application app) {
        if (registered || app == null || !SYSUI.equals(app.getPackageName())) return;
        registered = true;
        main = new Handler(Looper.getMainLooper());
        BroadcastReceiver r = new BroadcastReceiver() {
            @Override public void onReceive(Context ctx, Intent in) {
                try {
                    handle(in);
                    if (isOrderedBroadcast()) setResultCode(SysUiBridge.ACK);
                } catch (Throwable t) {
                    Log.w(TAG, "receive: " + t.getClass().getSimpleName());
                }
            }
        };
        // Only senders holding our signature permission (this app, same key) can reach it.
        app.registerReceiver(r, new IntentFilter(SysUiBridge.ACTION), SysUiBridge.PERM, main, Context.RECEIVER_EXPORTED);
        Log.w(TAG, "bridge registered");
    }

    private static void handle(Intent in) {
        String state = in.getStringExtra(SysUiBridge.EXTRA_STATE);
        if (!SysUiPayload.validState(state) || SysUiPayload.STATE_PING.equals(state)) return;
        String key = in.getStringExtra(SysUiBridge.EXTRA_KEY);
        if (!SysUiPayload.validKey(key)) return;
        long now = System.currentTimeMillis();
        if (SysUiPayload.STATE_CLEAR.equals(state)) {
            MAP.remove(key);
        } else if (SysUiPayload.STATE_THINKING.equals(state)) {
            MAP.put(key, new St(SysUiPayload.NUDGE_LOADING, new ArrayList<>(), now + SysUiPayload.THINKING_TTL_MS));
            if (main != null) main.postDelayed(SysUiReplyHooks::invalidate, SysUiPayload.THINKING_TTL_MS + 500);
        } else {
            List<String> r = SysUiPayload.forPills(SysUiPayload.clean(in.getStringArrayExtra(SysUiBridge.EXTRA_REPLIES)));
            if (r.isEmpty()) MAP.remove(key);
            else MAP.put(key, new St(SysUiPayload.NUDGE_READY, r, now + SysUiPayload.READY_TTL_MS));
            if (main != null) main.postDelayed(SysUiReplyHooks::invalidate, SysUiPayload.READY_TTL_MS + 500);
        }
        invalidate();
    }

    /** Asks the notification pipeline to re-check adjustments, so the row re-inflates its reply pills. */
    private static void invalidate() {
        Handler h = main;
        if (h == null) return;
        h.post(() -> {
            try {
                Object pc = prepCoord;
                if (pc == null) return;
                Object filter = XposedHelpers.getObjectField(pc, "mNotifInflatingFilter");
                XposedHelpers.callMethod(filter, "invalidateList", "oneui10-gemma-replies");
            } catch (Throwable t) {
                Log.w(TAG, "invalidate: " + t.getClass().getSimpleName());
            }
        });
    }

    // ---- sparkle on our pills ----

    private static void decorate(Object entry, Object holder) throws Exception {
        if (entry == null || holder == null) return;
        Object k = XposedHelpers.getObjectField(entry, "key");
        St s = live(k == null ? null : k.toString());
        if (s == null || s.status != SysUiPayload.NUDGE_READY) return;
        List<Button> buttons = new ArrayList<>();
        for (Class<?> c = holder.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                f.setAccessible(true);
                Object v = f.get(holder);
                if (v instanceof View) collect((View) v, buttons);
                else if (v instanceof List) for (Object o : (List<?>) v) if (o instanceof View) collect((View) o, buttons);
            }
        }
        for (Button b : buttons) {
            CharSequence t = b.getText();
            if (t != null && s.replies.contains(t.toString())) sparkle(b);
        }
    }

    private static void collect(View v, List<Button> out) {
        if (v instanceof Button) { if (!out.contains(v)) out.add((Button) v); return; }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private static Bitmap[] frames(Context sys) {
        Bitmap[] f = frames;
        if (f != null) return f;
        try {
            Context pc = sys.createPackageContext(Config.PKG, Context.CONTEXT_IGNORE_SECURITY);
            Resources r = pc.getResources();
            List<Bitmap> list = new ArrayList<>();
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 2; // 72 px, plenty for a 16 dp icon
            for (int i = 0; i < 45; i += 3) {
                int id = r.getIdentifier(String.format(java.util.Locale.ROOT, "sparkle_f%02d", i), "drawable", Config.PKG);
                if (id == 0) continue;
                Bitmap b = BitmapFactory.decodeResource(r, id, o);
                if (b != null) list.add(b);
            }
            if (!list.isEmpty()) frames = f = list.toArray(new Bitmap[0]);
        } catch (Throwable t) {
            Log.w(TAG, "frames: " + t.getClass().getSimpleName());
        }
        return f;
    }

    private static void sparkle(final TextView b) {
        Bitmap[] f = frames(b.getContext());
        if (f == null || f.length == 0) return;
        final AnimationDrawable ad = new AnimationDrawable();
        for (Bitmap bm : f) ad.addFrame(new BitmapDrawable(b.getResources(), bm), 100);
        ad.setOneShot(false);
        int px = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 16, b.getResources().getDisplayMetrics());
        ad.setBounds(0, 0, px, px);
        Drawable[] cur = b.getCompoundDrawablesRelative();
        b.setCompoundDrawablesRelative(ad, cur[1], cur[2], cur[3]);
        if (b.getCompoundDrawablePadding() == 0) {
            b.setCompoundDrawablePadding((int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 6, b.getResources().getDisplayMetrics()));
        }
        // Subtle: two passes of the Galaxy AI sparkle, then rest on a still frame.
        b.post(() -> { try { ad.start(); } catch (Throwable ignored) {} });
        b.postDelayed(() -> { try { ad.stop(); ad.selectDrawable(Math.min(2, f.length - 1)); b.invalidate(); } catch (Throwable ignored) {} }, 3000);
    }
}
