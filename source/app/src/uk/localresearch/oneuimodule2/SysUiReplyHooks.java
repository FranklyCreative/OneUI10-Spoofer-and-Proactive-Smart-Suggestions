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
import android.graphics.Rect;
import android.graphics.drawable.AnimationDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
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
import java.util.WeakHashMap;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * System UI side (needs com.android.systemui ticked in Vector).
 * 1. Optional Samsung Headline enablement: hooks persist.debug.sysui.headline and AI version 20271 inside System UI only,
 *    never modifying real system properties or spoofing One UI version / device model in System UI.
 * 2. Gemma's replies in the source app's own notification, in Samsung's smart reply pills (the Highlights / priority card uses the same SmartReplyView):
 *    - thinking: Ranking nudge status 1, so Samsung shows its own Galaxy AI loading chip;
 *    - ready: Ranking smart replies become the Gemma replies, and each pill gets a sparkle that shimmers briefly.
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

        setupHeadline(cl);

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

    /**
     * Enables Samsung Headline and its 20271 Ongoing Activity look inside System UI when opted in via settings.
     * Hooks only headline-specific keys and never spoofs One UI version, SEP, or Build.MODEL inside System UI.
     */
    private static void setupHeadline(ClassLoader cl) {
        try {
            XSharedPreferences p = new XSharedPreferences(Config.PKG, Config.PREFS);
            try { p.reload(); } catch (Throwable ignored) {}
            boolean enabled = p.getBoolean(Config.K_ENABLED, Config.D_ENABLED);
            boolean headlineOn = enabled && p.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE);
            if (!headlineOn) {
                Log.w(TAG, "Samsung Headline hook off in settings.");
                return;
            }
            if (SysUiCrashGuard.recordAndCheckBypass(new java.io.File(SysUiCrashGuard.STATE_PATH), System.currentTimeMillis())) {
                Log.w(TAG, "Samsung Headline auto-paused after repeated System UI restarts (safe mode).");
                return;
            }
            int aiVersion = p.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION);
            if (!Config.validAiVersion(aiVersion) || aiVersion < Config.D_AI_VERSION) {
                aiVersion = Config.D_AI_VERSION;
            }
            final int finalAi = aiVersion;

            int pn = 0;
            XC_MethodHook propHook = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        if (param.args == null || param.args.length == 0 || !(param.args[0] instanceof String)) return;
                        Object out = Config.resolveHeadlineProp(param.method.getName(), (String) param.args[0], true);
                        if (out != null) param.setResult(out);
                    } catch (Throwable ignored) {}
                }
            };
            for (String clsName : new String[]{
                    "android.os.SystemProperties",
                    "android.os.SemSystemProperties",
                    "com.samsung.android.os.SemSystemProperties"}) {
                Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
                if (cls == null) continue;
                for (String m : new String[]{"get", "getBoolean"}) {
                    try { pn += XposedBridge.hookAllMethods(cls, m, propHook).size(); } catch (Throwable ignored) {}
                }
            }

            int fn = 0;
            XC_MethodHook ffHook = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        if (param.args == null || param.args.length == 0 || !(param.args[0] instanceof String)) return;
                        Object out = Config.resolveHeadlineFloatingFeature(param.method.getName(), (String) param.args[0], true, finalAi);
                        if (out != null) param.setResult(out);
                    } catch (Throwable ignored) {}
                }
            };
            for (String clsName : new String[]{
                    "com.samsung.android.feature.SemFloatingFeature",
                    "com.samsung.android.feature.FloatingFeature"}) {
                Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
                if (cls == null) continue;
                for (String m : new String[]{"getInt", "getString"}) {
                    try { fn += XposedBridge.hookAllMethods(cls, m, ffHook).size(); } catch (Throwable ignored) {}
                }
            }

            safe("StatusBarHeadline", () -> {
                Class<?> sbh = XposedHelpers.findClassIfExists("com.android.systemui.headline.shared.StatusBarHeadline", cl);
                if (sbh == null) return;
                try {
                    XposedBridge.hookAllMethods(sbh, "isEnabled", new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            param.setResult(Boolean.TRUE);
                        }
                    });
                } catch (Throwable ignored) {}
                Class<?> factory = XposedHelpers.findClassIfExists("com.android.systemui.SystemUIAppComponentFactoryBase", cl);
                if (factory != null) {
                    XposedBridge.hookAllMethods(factory, "instantiateApplicationCompat", new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try { XposedHelpers.setStaticBooleanField(sbh, "STATUS_BAR_HEADLINE", true); } catch (Throwable ignored) {}
                        }
                    });
                }
            });

            Log.w(TAG, "Samsung Headline active in System UI (prop=" + Config.PROP_SYSUI_HEADLINE
                    + "=true, AI=" + finalAi + ", propHooks=" + pn + ", ffHooks=" + fn + ")");
        } catch (Throwable t) {
            Log.w(TAG, "headline setup skipped: " + t.getClass().getSimpleName());
        }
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
        IntentFilter filter = new IntentFilter(SysUiBridge.ACTION);
        if (Build.VERSION.SDK_INT >= 33) {
            app.registerReceiver(r, filter, SysUiBridge.PERM, main, Context.RECEIVER_EXPORTED);
        } else {
            app.registerReceiver(r, filter, SysUiBridge.PERM, main);
        }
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
        View holderContainer = null;
        for (Class<?> c = holder.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                f.setAccessible(true);
                Object v = f.get(holder);
                if (v instanceof View) {
                    View vw = (View) v;
                    if (holderContainer == null && vw.getClass().getName().contains("SmartReplyView")) {
                        holderContainer = vw;
                    }
                    collect(vw, buttons);
                } else if (v instanceof List) {
                    for (Object o : (List<?>) v) if (o instanceof View) collect((View) o, buttons);
                }
            }
        }
        List<Button> ours = new ArrayList<>();
        for (Button b : buttons) {
            CharSequence t = b.getText();
            if (t != null && s.replies.contains(t.toString())) {
                sparkle(b);
                ours.add(b);
            }
        }
        if (!ours.isEmpty()) scheduleAlign(holderContainer, ours);
    }

    private static void collect(View v, List<Button> out) {
        if (v instanceof Button) { if (!out.contains(v)) out.add((Button) v); return; }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }


    // ---- align all three reply pills' rounded start edge with the notification text column ----

    /**
     * Pure geometry for the pill shift. translationX is always in absolute X:
     * a negative value moves left. In RTL the same formula aligns start edges.
     */
    static final class Align {
        static int startEdge(int locX, int width, int startPad, boolean rtl) {
            return rtl ? locX + width - startPad : locX + startPad;
        }

        static int iconStartEdge(int pillLocX, int pillWidth, int padStart, int iconWidth, boolean rtl) {
            // Kept for tests documenting inner sparkle inset.
            if (iconWidth < 0) iconWidth = 0;
            return startEdge(pillLocX, pillWidth, padStart, rtl);
        }

        /** Visible rounded start edge of a pill, accounting for any horizontal background inset. */
        static int pillEdge(int pillLocX, int pillWidth, int visualInset, boolean rtl) {
            if (visualInset < 0) visualInset = 0;
            return startEdge(pillLocX, pillWidth, visualInset, rtl);
        }

        /** Never shift a single pill when multiple pills are present. */
        static boolean holdsAll(int matchedCount, int totalPills) {
            return totalPills > 0 && matchedCount == totalPills;
        }

        static int translationX(int textStart, int edgeStart, int currentTx) {
            return textStart - (edgeStart - currentTx);
        }

        static int clampTx(int tx, int maxAbs) {
            if (maxAbs < 0) maxAbs = 0;
            if (tx > maxAbs) return maxAbs;
            if (tx < -maxAbs) return -maxAbs;
            return tx;
        }
    }

    private static final WeakHashMap<View, Boolean> ALIGN_WATCHED = new WeakHashMap<>();

    /**
     * InflatedSmartReplyViewHolder returns buttons BEFORE System UI adds them to SmartReplyView,
     * so parent lookup and unclipping MUST wait until window attachment and layout.
     */
    private static void scheduleAlign(final View holderContainer, final List<Button> pills) {
        final Button first = pills.get(0);
        final View watch = holderContainer != null ? holderContainer : first;
        final Runnable bindAndAlign = () -> {
            try {
                View target = resolveContainer(holderContainer, pills);
                if (target == null) return;
                View row = findNotificationRow(target);
                unclipUpTo(target, row);
                synchronized (ALIGN_WATCHED) {
                    if (ALIGN_WATCHED.put(target, Boolean.TRUE) == null) {
                        View.OnLayoutChangeListener l = (v, a, b, c, d, e, f, g, h) -> {
                            try { applyAlign(target, pills); } catch (Throwable ignored) {}
                        };
                        target.addOnLayoutChangeListener(l);
                        if (row != null && row != target) row.addOnLayoutChangeListener(l);
                    }
                }
                applyAlign(target, pills);
            } catch (Throwable ignored) {}
        };
        watch.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { v.post(bindAndAlign); }
            @Override public void onViewDetachedFromWindow(View v) {}
        });
        if (watch.isAttachedToWindow()) watch.post(bindAndAlign);
    }

    private static void applyAlign(View container, List<Button> pills) {
        Button first = firstVisibleButton(pills, container);
        if (first == null || first.getWidth() <= 0) return;
        boolean rtl = first.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int[] pLoc = new int[2];
        first.getLocationInWindow(pLoc);
        int inset = bgInsetStart(first, rtl);
        int pillStart = Align.pillEdge(pLoc[0], first.getWidth(), inset, rtl);
        View text = findMessageText(first, container);
        if (text == null || text.getWidth() <= 0) return;
        int[] tLoc = new int[2];
        text.getLocationInWindow(tLoc);
        int pad = text instanceof TextView
                ? ((TextView) text).getTotalPaddingStart()
                : text.getPaddingStart();
        boolean textRtl = text.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int textStart = Align.startEdge(tLoc[0], text.getWidth(), pad, textRtl);
        int max = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 24, first.getResources().getDisplayMetrics()));
        int tx = Align.clampTx(Align.translationX(textStart, pillStart, Math.round(container.getTranslationX())), max);
        container.setTranslationX(tx);
    }

    private static int bgInsetStart(Button b, boolean rtl) {
        try {
            Drawable bg = b.getBackground();
            if (bg instanceof RippleDrawable && ((RippleDrawable) bg).getNumberOfLayers() > 0) {
                Drawable layer = ((RippleDrawable) bg).getDrawable(0);
                if (layer instanceof InsetDrawable) {
                    Drawable inner = ((InsetDrawable) layer).getDrawable();
                    if (inner != null) {
                        Rect r = inner.getBounds();
                        int w = b.getWidth();
                        if (w > 0 && r.width() > 0) {
                            int inset = rtl ? (w - r.right) : r.left;
                            if (inset >= 0 && inset <= w / 4) return inset;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
        return 0;
    }

    private static Button firstVisibleButton(List<Button> pills, View root) {
        if (pills != null) {
            for (Button b : pills) {
                if (b != null && b.getVisibility() == View.VISIBLE && b.getWidth() > 0) return b;
            }
        }
        List<Button> out = new ArrayList<>();
        collect(root, out);
        for (Button b : out) {
            if (b.getVisibility() == View.VISIBLE && b.getWidth() > 0) return b;
        }
        return out.isEmpty() ? null : out.get(0);
    }

    /**
     * Resolve the single ViewGroup holding all of our pills once attached.
     * Prefer holder.smartReplyView directly; fall back to post-attach LCA.
     * Never return a single pill button when multiple pills exist.
     */
    private static View resolveContainer(View holderContainer, List<Button> pills) {
        int total = pills.size();
        if (holderContainer != null) {
            int held = countDescendants(holderContainer, pills);
            if (Align.holdsAll(held, total)) return holderContainer;
            if (holderContainer instanceof ViewGroup && ((ViewGroup) holderContainer).getChildCount() > 0 && held > 0) {
                return holderContainer;
            }
        }
        View lca = findSmartReplyContainer(pills);
        if (lca == null) return null;
        if (total > 1 && !Align.holdsAll(countDescendants(lca, pills), total)) return null;
        return lca;
    }

    private static int countDescendants(View anc, List<Button> pills) {
        int n = 0;
        for (Button b : pills) if (b != null && isAncestor(anc, b)) n++;
        return n;
    }

    private static View findSmartReplyContainer(List<Button> pills) {
        View named = findSmartReplyContainer(pills.get(0));
        if (pills.size() < 2) return named;
        View lca = pills.get(0).getParent() instanceof View ? (View) pills.get(0).getParent() : null;
        while (lca != null) {
            if (Align.holdsAll(countDescendants(lca, pills), pills.size())) break;
            lca = lca.getParent() instanceof View ? (View) lca.getParent() : null;
        }
        if (lca == null) return null;
        if (named != null && named.getClass().getName().contains("SmartReplyView")
                && Align.holdsAll(countDescendants(named, pills), pills.size())) return named;
        return lca;
    }

    private static boolean isAncestor(View anc, View v) {
        for (Object p = v.getParent(); p instanceof View; p = ((View) p).getParent()) if (p == anc) return true;
        return false;
    }

    /** Unclip the container itself and ancestors up to the notification row so rounded ends never clip flat. */
    private static void unclipUpTo(View container, View row) {
        if (container instanceof ViewGroup) {
            ViewGroup self = (ViewGroup) container;
            try { self.setClipChildren(false); self.setClipToPadding(false); } catch (Throwable ignored) {}
        }
        Object p = container.getParent();
        for (int i = 0; i < 8 && p instanceof ViewGroup; i++) {
            ViewGroup g = (ViewGroup) p;
            try { g.setClipChildren(false); g.setClipToPadding(false); } catch (Throwable ignored) {}
            if (g == row) break;
            p = g.getParent();
        }
    }

    private static View findSmartReplyContainer(View start) {
        View v = start;
        for (int i = 0; i < 12 && v != null; i++) {
            if (v.getClass().getName().contains("SmartReplyView")) return v;
            if (!(v.getParent() instanceof View)) break;
            v = (View) v.getParent();
        }
        return start.getParent() instanceof View ? (View) start.getParent() : start;
    }

    private static View findNotificationRow(View start) {
        View v = start;
        View withText = null;
        for (int i = 0; i < 16 && v != null; i++) {
            String n = v.getClass().getName();
            if (n.contains("ExpandableNotificationRow")) return v;
            if (withText == null && (hasDescendantId(v, android.R.id.title)
                    || hasDescendantId(v, androidId(v, "text"))
                    || hasDescendantId(v, android.R.id.text1)
                    || hasDescendantId(v, android.R.id.message))) {
                withText = v;
            }
            if (!(v.getParent() instanceof View)) break;
            v = (View) v.getParent();
        }
        return withText;
    }

    private static boolean hasDescendantId(View v, int id) {
        if (id == 0) return false;
        try { return v.findViewById(id) != null; } catch (Throwable t) { return false; }
    }

    private static View findMessageText(View start, View exclude) {
        View row = findNotificationRow(start);
        View root = row != null ? row : (start.getRootView() != null ? start.getRootView() : start);
        View title = findVisibleById(root, android.R.id.title, exclude);
        if (title != null) return title;
        int textId = androidId(root, "text");
        if (textId != 0) {
            View text = findVisibleById(root, textId, exclude);
            if (text != null) return text;
        }
        View text1 = findVisibleById(root, android.R.id.text1, exclude);
        if (text1 != null) return text1;
        View msg = findVisibleById(root, android.R.id.message, exclude);
        if (msg != null) return msg;
        return findVisibleByName(root, exclude, "title", "header_text", "notification_title", "text", "text1", "message");
    }

    private static int androidId(View v, String name) {
        if (v == null) return 0;
        try {
            return v.getResources().getIdentifier(name, "id", "android");
        } catch (Throwable t) {
            return 0;
        }
    }

    private static View findVisibleById(View root, int id, View exclude) {
        return walkVisible(root, exclude, v -> v.getId() == id);
    }

    private static View findVisibleByName(View root, View exclude, String... names) {
        return walkVisible(root, exclude, v -> {
            if (v.getId() == View.NO_ID) return false;
            try {
                String n = v.getResources().getResourceEntryName(v.getId());
                if (n == null) return false;
                for (String want : names) if (want.equals(n)) return true;
            } catch (Throwable ignored) {}
            return false;
        });
    }

    private interface ViewPred { boolean test(View v); }

    private static View walkVisible(View v, View exclude, ViewPred pred) {
        if (v == null || v == exclude) return null;
        if (!visible(v)) return null;
        if (pred.test(v)) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = walkVisible(g.getChildAt(i), exclude, pred);
                if (r != null) return r;
            }
        }
        return null;
    }

    private static boolean visible(View v) {
        try {
            return v.getVisibility() == View.VISIBLE && v.getWidth() > 0 && v.getHeight() > 0 && v.isShown();
        } catch (Throwable t) {
            return v.getVisibility() == View.VISIBLE;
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
        int targetStartPad = Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 12, b.getResources().getDisplayMetrics()));
        if (b.getPaddingStart() > targetStartPad) {
            b.setPaddingRelative(targetStartPad, b.getPaddingTop(), b.getPaddingEnd(), b.getPaddingBottom());
        }
        // Subtle: two passes of the Galaxy AI sparkle, then rest on a still frame.
        b.post(() -> { try { ad.start(); } catch (Throwable ignored) {} });
        b.postDelayed(() -> { try { ad.stop(); ad.selectDrawable(Math.min(2, f.length - 1)); b.invalidate(); } catch (Throwable ignored) {} }, 3000);
    }
}
