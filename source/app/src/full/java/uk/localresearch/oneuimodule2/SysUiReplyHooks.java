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
import android.os.HandlerThread;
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
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.IXposedHookZygoteInit;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * System UI side (needs com.android.systemui ticked in Vector).
 * 1. Optional Samsung Headline enablement: hooks persist.debug.sysui.headline and AI version 20271 inside System UI only,
 *    never modifying real system properties or spoofing One UI version / device model in System UI.
 * 2. Optional Now Bar & Headline pill AGSL glow (Music 16.2.47.3 shaders) and native ZZLF Gemini/Google animations
 *    (AutomationEnergyEffectView / GOOGLE_SHADER, NotiRune agent/presence flags, AllowedOngoingActivityListManager).
 * 3. Gemma's replies in the source app's own notification, in Samsung's smart reply pills (the Highlights / priority card uses the same SmartReplyView):
 *    - thinking: Ranking nudge status 1, so Samsung shows its own Galaxy AI loading chip;
 *    - ready: Ranking smart replies become the Gemma replies, and each pill gets a sparkle that shimmers briefly.
 * System UI sends the reply itself through the app's RemoteInput, exactly as for Samsung's own chips.
 * Every hook is wrapped: on any error it leaves System UI's own values untouched.
 */
public final class SysUiReplyHooks implements IXposedHookZygoteInit, IXposedHookLoadPackage {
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
    static final int MAX_MAP_ENTRIES = 24;
    static final long INVALIDATE_DEBOUNCE_MS = 150L;
    static final long INVALIDATE_MIN_INTERVAL_MS = 500L;
    private static final int MAX_SPARKLE_FRAMES = 6;
    private static volatile Object prepCoord;
    private static volatile Handler main;
    private static volatile Handler rxHandler;
    private static final AtomicBoolean REGISTERED = new AtomicBoolean(false);
    private static final AtomicBoolean RUNE_FLAGS_APPLIED = new AtomicBoolean(false);
    private static final AtomicBoolean NUDGE_GOOGLE_HIT_LOGGED = new AtomicBoolean(false);
    private static final AtomicLong LAST_INVALIDATE_MS = new AtomicLong(0L);
    private static volatile boolean sysuiSummaryLogged;
    private static final ConcurrentHashMap<String, Boolean> GEMINI_LIVE_HIT_LOGGED = new ConcurrentHashMap<>();
    private static volatile Bitmap[] frames;
    private static volatile int cachedAndroidTextId = Integer.MIN_VALUE;

    @Override
    public void initZygote(StartupParam startupParam) {
        try {
            if (startupParam != null && startupParam.modulePath != null) {
                NowBarGlowHooks.setModulePath(startupParam.modulePath);
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        // v2.8: Vector instantiates this class in every scoped process (Good Lock, Lockstar, ...). Do nothing there.
        if (!ConversationGate.isSystemUiProcess(lp.packageName, lp.processName)) return;
        final ClassLoader cl = lp.classLoader;

        XSharedPreferences p = new XSharedPreferences(Config.PKG, Config.PREFS);
        try { p.reload(); } catch (Throwable ignored) {}
        boolean enabled = p.getBoolean(Config.K_ENABLED, Config.D_ENABLED);
        if (!enabled) {
            Log.i(TAG, "master switch off; installing zero System UI hooks.");
            return;
        }
        boolean headlineOn = p.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE);
        boolean nowSuiteOn = p.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE)
                || p.getBoolean(Config.K_PRESET_PREFIX + "now_suite",
                        Boolean.TRUE.equals(Config.PRESET_DEFAULTS.get("now_suite")));
        boolean edgePanelOn = p.getBoolean(Config.K_EDGE_PANEL, Config.D_EDGE_PANEL)
                || p.getBoolean(Config.K_PRESET_PREFIX + "edge_panel",
                        Boolean.TRUE.equals(Config.PRESET_DEFAULTS.get("edge_panel")))
                || p.getBoolean(Config.K_FF_EDGE_PANEL_BOOST, Config.D_FF_EDGE_PANEL_BOOST);
        boolean inlineRepliesOn = p.getBoolean(Config.K_SYSUI_INLINE_REPLIES, Config.D_SYSUI_INLINE_REPLIES);
        boolean gusTestOn = p.getBoolean(Config.K_SYSUI_NUDGE_GUS_TEST, Config.D_SYSUI_NUDGE_GUS_TEST);
        String gusType = Config.normalizeGusNudgeType(
                p.getString(Config.K_SYSUI_NUDGE_GUS_TYPE, Config.D_SYSUI_NUDGE_GUS_TYPE));
        boolean geminiLiveOn = p.getBoolean(Config.K_HEADLINE_GEMINI_LIVE, Config.D_HEADLINE_GEMINI_LIVE);
        boolean nowBarGlowOn = p.getBoolean(Config.K_NOW_BAR_AGSL_GLOW, Config.D_NOW_BAR_AGSL_GLOW);
        boolean headlineAgslOn = p.getBoolean(Config.K_HEADLINE_AGSL_GLOW, Config.D_HEADLINE_AGSL_GLOW);
        boolean headlineGoogleEnergyOn = p.getBoolean(Config.K_HEADLINE_GOOGLE_ENERGY, Config.D_HEADLINE_GOOGLE_ENERGY);
        boolean proactiveOn = p.getBoolean(Config.K_PROACTIVE_ASSISTANCE, Config.D_PROACTIVE_ASSISTANCE);
        boolean verbose = p.getBoolean(Config.K_VERBOSE, Config.D_VERBOSE);

        if (!Config.anySysUiFeatureEnabled(headlineOn, nowSuiteOn, edgePanelOn, inlineRepliesOn,
                proactiveOn, gusTestOn, geminiLiveOn, nowBarGlowOn, headlineAgslOn, headlineGoogleEnergyOn)) {
            Log.i(TAG, "no System UI features enabled; installing zero System UI hooks.");
            return;
        }
        if (SysUiCrashGuard.recordAndCheckBypass(new java.io.File(SysUiCrashGuard.STATE_PATH), System.currentTimeMillis())) {
            Log.w(TAG, "System UI hooks auto-paused after repeated System UI restarts (safe mode).");
            return;
        }

        Log.w(TAG, "loading in System UI pid " + android.os.Process.myPid()
                + " (headline=" + headlineOn + ", nowBrief=" + nowSuiteOn
                + ", edgePanel=" + edgePanelOn + ", geminiLive=" + geminiLiveOn
                + ", inlineReplies=" + inlineRepliesOn
                + ", gusTest=" + gusTestOn
                + ", nowBarGlow=" + nowBarGlowOn
                + ", headlineAgsl=" + headlineAgslOn
                + ", headlineGoogleEnergy=" + headlineGoogleEnergyOn
                + ", proactive=" + proactiveOn + ")");

        if (headlineOn || nowSuiteOn || edgePanelOn || geminiLiveOn || headlineGoogleEnergyOn) {
            setupHeadline(cl, p, headlineOn, nowSuiteOn, edgePanelOn, geminiLiveOn,
                    headlineGoogleEnergyOn, verbose);
        }

        if (gusTestOn) {
            installGusNudgeTestHooks(gusType);
        }

        if (Config.shouldForceNudgeGoogleColors(headlineGoogleEnergyOn, gusTestOn)) {
            installNudgeGoogleColorsHook(cl);
        }

        if (nowBarGlowOn) {
            try { NowBarGlowHooks.install(cl, p); } catch (Throwable t) {
                Log.w(TAG, "Now Bar glow skipped: " + t.getClass().getSimpleName());
            }
        }

        if (headlineAgslOn || headlineGoogleEnergyOn) {
            try {
                NowBarGlowHooks.installHeadlineEffects(cl, p, geminiLiveOn, headlineAgslOn, headlineGoogleEnergyOn);
            } catch (Throwable t) {
                Log.w(TAG, "Headline glow skipped: " + t.getClass().getSimpleName());
            }
        }

        if (!inlineRepliesOn && !proactiveOn) return;

        if (inlineRepliesOn) {
        safe("appOnCreate", () -> XposedHelpers.findAndHookMethod(Instrumentation.class, "callApplicationOnCreate",
                Application.class, new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p2) {
                        try { register((Application) p2.args[0]); } catch (Throwable t) { Log.w(TAG, "register: " + t); }
                    }
                }));

        safe("getSmartReplies", () -> XposedHelpers.findAndHookMethod(NotificationListenerService.Ranking.class,
                "getSmartReplies", new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p2) {
                        try {
                            St s = live(((NotificationListenerService.Ranking) p2.thisObject).getKey());
                            if (s != null && s.status == SysUiPayload.NUDGE_READY && !s.replies.isEmpty()) {
                                p2.setResult(new ArrayList<>(s.replies));
                            }
                        } catch (Throwable ignored) {}
                    }
                }));

        // Samsung-only method; skipped quietly if this build doesn't have it.
        safe("getNotificationNudgeStatus", () -> XposedBridge.hookAllMethods(NotificationListenerService.Ranking.class,
                "getNotificationNudgeStatus", new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p2) {
                        try {
                            St s = live(((NotificationListenerService.Ranking) p2.thisObject).getKey());
                            if (s != null) p2.setResult(s.status);
                        } catch (Throwable ignored) {}
                    }
                }));

        safe("PreparationCoordinator", () -> {
            Class<?> c = XposedHelpers.findClassIfExists(
                    "com.android.systemui.statusbar.notification.collection.coordinator.PreparationCoordinator", cl);
            if (c != null) XposedBridge.hookAllMethods(c, "attach", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p2) { prepCoord = p2.thisObject; }
            });
        });

        } // inline Gemma reply hooks

        if (inlineRepliesOn || proactiveOn) {
        safe("inflateSmartReplyViewHolder", () -> {
            Class<?> c = XposedHelpers.findClassIfExists("com.android.systemui.statusbar.policy.SmartReplyStateInflaterImpl", cl);
            if (c != null) XposedBridge.hookAllMethods(c, "inflateSmartReplyViewHolder", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p2) {
                    try {
                        Object entry = p2.args.length > 2 ? p2.args[2] : null;
                        if (inlineRepliesOn) decorate(entry, p2.getResult());
                    } catch (Throwable ignored) {}
                    try {
                        if (proactiveOn) {
                            ProactiveSysUiChips.maybeAttach(
                                    p2.args.length > 2 ? p2.args[2] : null, p2.getResult());
                        }
                    } catch (Throwable ignored) {}
                }
            });
        });
        }
    }

    private static void installGusNudgeTestHooks(final String gusType) {
        final String type = Config.normalizeGusNudgeType(gusType);
        if (Config.gusInjectsActionNudges(type)) {
            safe("getNudgeActions", () -> XposedBridge.hookAllMethods(NotificationListenerService.Ranking.class,
                    "getNudgeActions", new XC_MethodHook() {
                        @Override protected void afterHookedMethod(MethodHookParam p2) {
                            try {
                                NotificationListenerService.Ranking ranking =
                                        (NotificationListenerService.Ranking) p2.thisObject;
                                String key = ranking.getKey();
                                boolean empty = ProactiveSuggestionExtractor.nudgeActionsEmpty(p2.getResult());
                                if (!SysUiPayload.shouldInjectGusNudges(true, key, empty, phishingRanking(ranking), pkgFromKey(key))) {
                                    return;
                                }
                                Object injected = buildGusActions(ranking, type);
                                if (injected != null) {
                                    p2.setResult(injected);
                                    Log.i("SmartReplyNudge", "GUS test nudge_type=" + type + " key=" + safeKey(key));
                                }
                            } catch (Throwable ignored) {}
                        }
                    }));
        }
        if (Config.gusInjectsTextNudges(type)) {
            // ZZLF NotificationRowContentBinderImpl casts every getTextNudges() item to Notification.Action.
            safe("getTextNudges", () -> XposedBridge.hookAllMethods(NotificationListenerService.Ranking.class,
                    "getTextNudges", new XC_MethodHook() {
                        @Override protected void afterHookedMethod(MethodHookParam p2) {
                            try {
                                NotificationListenerService.Ranking ranking =
                                        (NotificationListenerService.Ranking) p2.thisObject;
                                String key = ranking.getKey();
                                boolean empty = ProactiveSuggestionExtractor.nudgeActionsEmpty(p2.getResult());
                                if (!SysUiPayload.shouldInjectGusNudges(true, key, empty, phishingRanking(ranking), pkgFromKey(key))) {
                                    return;
                                }
                                Object injected = buildGusActions(ranking, type);
                                if (injected != null) {
                                    p2.setResult(injected);
                                    Log.i("SmartReplyNudge", "GUS recall test nudge_type=" + type + " key=" + safeKey(key));
                                }
                            } catch (Throwable ignored) {}
                        }
                    }));
        }
    }

    /**
     * Switches ZZLF's native NudgeEnergyEffectView from Samsung pastel SUS gradient to Google's
     * native 16-stop GoogleColors AGSL shader on real Proactive Assistance / Now Nudge chips.
     */
    private static void installNudgeGoogleColorsHook(ClassLoader cl) {
        safe("NudgeEnergyEffectView.configure", () -> {
            Class<?> nudgeView = XposedHelpers.findClassIfExists(Config.SYSUI_NUDGE_ENERGY_VIEW, cl);
            if (nudgeView == null) return;
            XposedBridge.hookAllMethods(nudgeView, "configure", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        if (param == null || param.thisObject == null) return;
                        if (XposedHelpers.findFieldIfExists(param.thisObject.getClass(), "gus") != null) {
                            XposedHelpers.setBooleanField(param.thisObject, "gus", true);
                            if (NUDGE_GOOGLE_HIT_LOGGED.compareAndSet(false, true)) {
                                Log.i(TAG, "NudgeEnergyEffectView switched to native Google/Gemini GoogleColors AGSL");
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            });
            Log.i(TAG, "NudgeEnergyEffectView Google/Gemini colours hook installed");
        });
    }

    private static boolean phishingRanking(NotificationListenerService.Ranking ranking) {
        try {
            Object v = XposedHelpers.callMethod(ranking, "getSemanticAction");
            return v instanceof Integer && ((Integer) v) == SysUiPayload.PHISHING_SEMANTIC_ACTION;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String pkgFromKey(String key) {
        if (key == null) return "";
        String[] p = key.split("\\|", -1);
        return p.length >= 2 ? p[1] : "";
    }

    private static String safeKey(String key) {
        if (key == null) return "";
        return key.length() > 80 ? key.substring(0, 80) : key;
    }

    private static Object buildGusActions(NotificationListenerService.Ranking ranking, String type) {
        try {
            android.content.Context ctx = currentSysUiContext();
            android.app.PendingIntent pi = dummyIntent(ctx);
            if (pi == null) return null;
            android.os.Bundle extras = new android.os.Bundle();
            extras.putString(SysUiPayload.GUS_NUDGE_EXTRA, Config.normalizeGusNudgeType(type));
            android.app.Notification.Action action = new android.app.Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource("android", android.R.drawable.ic_dialog_info),
                    SysUiPayload.gusChipLabel(type),
                    pi)
                    .addExtras(extras)
                    .build();
            ArrayList<android.app.Notification.Action> list = new ArrayList<>();
            list.add(action);
            return list;
        } catch (Throwable t) {
            Log.w(TAG, "GUS action build skipped: " + t.getClass().getSimpleName());
            return null;
        }
    }

    private static android.content.Context currentSysUiContext() {
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Object thread = at.getMethod("currentActivityThread").invoke(null);
            Object app = at.getMethod("getApplication").invoke(thread);
            if (app instanceof android.content.Context) return (android.content.Context) app;
        } catch (Throwable ignored) {}
        return null;
    }

    private static android.app.PendingIntent dummyIntent(android.content.Context ctx) {
        if (ctx == null) return null;
        try {
            android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_MAIN);
            i.addCategory(android.content.Intent.CATEGORY_HOME);
            return android.app.PendingIntent.getActivity(ctx, SysUiPayload.GUS_SELF_TEST_ID, i,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private interface Hook { void run() throws Throwable; }

    private static void safe(String name, Hook h) {
        try { h.run(); } catch (Throwable t) { Log.w(TAG, "hook " + name + " skipped: " + t.getClass().getSimpleName()); }
    }

    /**
     * Hardened pure-Java argument guard for 1-arg and 2-arg SemFloatingFeature / FloatingFeature
     * calls inside System UI. Rejects null/empty keys without disturbing defaults.
     */
    static Object resolveSysUiFloatingFeatureArgs(String methodName, Object[] args,
                                                  boolean headlineEnabled, boolean nowSuiteEnabled,
                                                  int aiVersion) {
        return resolveSysUiFloatingFeatureArgs(methodName, args, headlineEnabled, nowSuiteEnabled, false, aiVersion, null);
    }

    /** Complete pure-Java argument guard inside System UI including Edge panel flags. */
    static Object resolveSysUiFloatingFeatureArgs(String methodName, Object[] args,
                                                  boolean headlineEnabled, boolean nowSuiteEnabled,
                                                  boolean edgePanelEnabled, int aiVersion,
                                                  Object realResult) {
        if (methodName == null || methodName.isEmpty()) return null;
        if (args == null || args.length < 1 || args.length > 2) return null;
        if (!(args[0] instanceof String)) return null;
        String key = (String) args[0];
        if (key.isEmpty()) return null;
        return resolveSysUiFloatingFeatureArgs(methodName, args, headlineEnabled, nowSuiteEnabled,
                edgePanelEnabled, aiVersion, realResult, false);
    }

    /** Complete pure-Java argument guard inside System UI including the opt-in Gemini Live AI agent flag. */
    static Object resolveSysUiFloatingFeatureArgs(String methodName, Object[] args,
                                                  boolean headlineEnabled, boolean nowSuiteEnabled,
                                                  boolean edgePanelEnabled, int aiVersion,
                                                  Object realResult, boolean geminiLiveEnabled) {
        if (methodName == null || methodName.isEmpty()) return null;
        if (args == null || args.length < 1 || args.length > 2) return null;
        if (!(args[0] instanceof String)) return null;
        String key = (String) args[0];
        if (key.isEmpty()) return null;
        return Config.resolveHeadlineFloatingFeature(methodName, key, headlineEnabled, nowSuiteEnabled,
                edgePanelEnabled, aiVersion, realResult, geminiLiveEnabled);
    }

    /**
     * Enables Samsung Headline (20271 Ongoing Activity look), Now Brief notification flag,
     * and/or safe Edge panel flags inside System UI when opted in via settings.
     * Hooks only targeted keys and never spoofs One UI version, SEP, or Build.MODEL inside System UI.
     */
    private static void setupHeadline(ClassLoader cl, XSharedPreferences p,
                                      boolean headlineOn, boolean nowSuiteOn,
                                      boolean edgePanelOn, boolean geminiLiveOn,
                                      boolean googleEnergyOn, boolean verbose) {
        try {
            int aiVersion = p.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION);
            if (!Config.validAiVersion(aiVersion) || aiVersion < Config.D_AI_VERSION) {
                aiVersion = Config.D_AI_VERSION;
            }
            final int finalAi = aiVersion;
            final boolean finalHeadlineOn = headlineOn;
            final boolean finalNowSuiteOn = nowSuiteOn;
            final boolean finalEdgePanelOn = edgePanelOn;
            final boolean finalGeminiLiveOn = geminiLiveOn;
            final boolean finalGoogleEnergyOn = googleEnergyOn;

            int pn = 0;
            if (finalHeadlineOn) {
                XC_MethodHook propHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            if (param == null || param.hasThrowable() || param.method == null) return;
                            if (param.args == null || param.args.length < 1 || param.args.length > 2) return;
                            if (!(param.args[0] instanceof String)) return;
                            String key = (String) param.args[0];
                            if (key.isEmpty()) return;
                            Object out = Config.resolveHeadlineProp(param.method.getName(), key, true);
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
            }

            int fn = 0;
            if (finalHeadlineOn || finalNowSuiteOn || finalEdgePanelOn || finalGeminiLiveOn) {
                XC_MethodHook ffHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            if (param == null || param.hasThrowable() || param.method == null) return;
                            Object out = resolveSysUiFloatingFeatureArgs(
                                    param.method.getName(), param.args,
                                    finalHeadlineOn, finalNowSuiteOn, finalEdgePanelOn, finalAi, param.getResult(),
                                    finalGeminiLiveOn);
                            if (out != null) param.setResult(out);
                        } catch (Throwable ignored) {}
                    }
                };
                for (String clsName : new String[]{
                        "com.samsung.android.feature.SemFloatingFeature",
                        "com.samsung.android.feature.FloatingFeature"}) {
                    Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
                    if (cls == null) continue;
                    for (String m : new String[]{"getInt", "getString", "getBoolean"}) {
                        try { fn += XposedBridge.hookAllMethods(cls, m, ffHook).size(); } catch (Throwable ignored) {}
                    }
                }
            }

            boolean forceAgentEffects = Config.shouldForceSysUiAgentEffects(
                    finalHeadlineOn, finalGeminiLiveOn, finalGoogleEnergyOn);
            if (forceAgentEffects) {
                safe("StatusBarHeadline", () -> {
                    Class<?> sbh = XposedHelpers.findClassIfExists("com.android.systemui.headline.shared.StatusBarHeadline", cl);
                    if (sbh != null) {
                        try {
                            XposedBridge.hookAllMethods(sbh, "isEnabled", new XC_MethodHook() {
                                @Override
                                protected void afterHookedMethod(MethodHookParam param) {
                                    if (param.hasThrowable()) return;
                                    param.setResult(Boolean.TRUE);
                                }
                            });
                        } catch (Throwable ignored) {}
                    }
                    // StatusBarHeadline.<clinit> has zero *Rune / DeviceType references and stock
                    // instantiateApplicationCompat writes STATUS_BAR_HEADLINE here. NEVER touch
                    // BarRune / NotiRune here because ActivityThread.mInitialApplication is still null.
                    Class<?> factory = XposedHelpers.findClassIfExists("com.android.systemui.SystemUIAppComponentFactoryBase", cl);
                    if (factory != null && sbh != null) {
                        XposedBridge.hookAllMethods(factory, "instantiateApplicationCompat", new XC_MethodHook() {
                            @Override
                            protected void afterHookedMethod(MethodHookParam param) {
                                try { XposedHelpers.setStaticBooleanField(sbh, "STATUS_BAR_HEADLINE", true); } catch (Throwable ignored) {}
                            }
                        });
                    }
                });
                setupNotiRuneFlags(cl, finalHeadlineOn, finalGeminiLiveOn, finalGoogleEnergyOn);
            }
            if (Config.shouldForceSysUiGeminiDemo(finalHeadlineOn, finalGeminiLiveOn) || finalGoogleEnergyOn) {
                setupGeminiLiveHeadline(cl, finalGeminiLiveOn, finalGoogleEnergyOn);
            }

            Log.w(TAG, "System UI AI hooks active (headline=" + finalHeadlineOn
                    + ", nowBrief=" + finalNowSuiteOn
                    + ", edgePanel=" + finalEdgePanelOn
                    + ", geminiLive=" + finalGeminiLiveOn
                    + ", googleEnergy=" + finalGoogleEnergyOn
                    + ", AI=" + finalAi + ", propHooks=" + pn + ", ffHooks=" + fn + ")");
            if (verbose && !sysuiSummaryLogged) {
                sysuiSummaryLogged = true;
                Log.i(TAG, SpoofHooks.TELEMETRY_PREFIX + "summary pkg=com.android.systemui mode=sysui-safe"
                        + " headline=" + finalHeadlineOn + " now_suite=" + finalNowSuiteOn
                        + " edgePanel=" + finalEdgePanelOn
                        + " geminiLive=" + finalGeminiLiveOn
                        + " googleEnergy=" + finalGoogleEnergyOn
                        + " ai=" + finalAi + " propHooks=" + pn + " ffHooks=" + fn);
            }
        } catch (Throwable t) {
            Log.e(TAG, SpoofHooks.TELEMETRY_PREFIX + "com.android.systemui: ERROR headline setup skipped: " + t.getClass().getSimpleName());
        }
    }

    /**
     * Defers all System UI *Rune static field checks/writes until AFTER SystemUIInitializer.init()
     * (and Dependency.start()) completes in Samsung's native order (BasicRune -> ScRune -> QpRune
     * -> NotiRune -> BarRune). Touching BarRune before BasicRune initializes causes a JLS 12.4.2
     * <clinit> cycle NPE at NotiRune.<clinit>:2 (BarRune.INSTANCE == null).
     */
    private static void setupNotiRuneFlags(final ClassLoader cl, final boolean headlineOn,
                                           final boolean geminiLiveOn, final boolean googleEnergyOn) {
        // Primary ZZLF hook point: afterHookedMethod runs strictly AFTER Dependency.start() finishes
        // initializing BasicRune..BarRune cleanly and BEFORE SystemUIService starts CoreStartables.
        safe("NotiRuneSystemUIInitializer", () -> {
            Class<?> initCls = XposedHelpers.findClassIfExists(Config.SYSUI_INITIALIZER, cl);
            if (initCls == null) return;
            XposedBridge.hookAllMethods(initCls, "init", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    applyDeferredRuneFlags(cl, headlineOn, geminiLiveOn, googleEnergyOn, "SystemUIInitializer.init");
                }
            });
        });
        // Fallback 1: SystemUIApplicationImpl.onCreate() afterHookedMethod.
        safe("NotiRuneSystemUIAppOnCreate", () -> {
            Class<?> appCls = XposedHelpers.findClassIfExists(Config.SYSUI_APPLICATION_IMPL, cl);
            if (appCls == null) return;
            XposedBridge.hookAllMethods(appCls, "onCreate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    applyDeferredRuneFlags(cl, headlineOn, geminiLiveOn, googleEnergyOn, "SystemUIApplicationImpl.onCreate");
                }
            });
        });
        // Fallback 2: Instrumentation.callApplicationOnCreate afterHookedMethod for non-ZZLF System UI builds.
        safe("NotiRuneAppCreate", () -> XposedHelpers.findAndHookMethod(Instrumentation.class,
                "callApplicationOnCreate", Application.class, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        applyDeferredRuneFlags(cl, headlineOn, geminiLiveOn, googleEnergyOn, "Instrumentation.callApplicationOnCreate");
                    }
                }));
    }

    static boolean hasBoundSystemUiApplication() {
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Object app = at.getMethod("currentApplication").invoke(null);
            if (!(app instanceof Application)) return false;
            Object thread = at.getMethod("currentActivityThread").invoke(null);
            if (thread == null) return false;
            Object threadApp = at.getMethod("getApplication").invoke(thread);
            return threadApp instanceof Application;
        } catch (Throwable ignored) {}
        return false;
    }

    static boolean applyDeferredRuneFlags(ClassLoader cl, boolean headlineOn,
                                          boolean geminiLiveOn, boolean googleEnergyOn,
                                          String source) {
        try {
            if (!Config.canTouchSystemUiRunes(hasBoundSystemUiApplication())) {
                return false;
            }
            if (!RUNE_FLAGS_APPLIED.compareAndSet(false, true)) return true;
            applyNotiRuneFlags(cl, headlineOn, geminiLiveOn, googleEnergyOn);
            Log.i(TAG, "applied deferred *Rune flags via " + source);
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "deferred *Rune flags skipped at " + source + ": " + t.getClass().getSimpleName());
            return false;
        }
    }

    private static void setupGeminiLiveHeadline(ClassLoader cl, boolean geminiLiveOn, boolean googleEnergyOn) {
        if (geminiLiveOn) {
            safe("isExceptionalOngoingActivity", () -> {
                Class<?> helper = XposedHelpers.findClassIfExists(Config.SYSUI_ONGOING_ACTIVITY_DATA_HELPER, cl);
                if (helper == null) return;
                XposedBridge.hookAllMethods(helper, Config.SYSUI_IS_EXCEPTIONAL_ONGOING_ACTIVITY, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            if (param == null || param.hasThrowable()) return;
                            if (Boolean.TRUE.equals(param.getResult())) return;
                            Object entry = (param.args != null && param.args.length > 0) ? param.args[0] : null;
                            if (matchesGeminiLiveEntry(entry)) {
                                param.setResult(Boolean.TRUE);
                                logGeminiLiveHit(entry);
                            }
                        } catch (Throwable ignored) {}
                    }
                });
            });
        }

        if (geminiLiveOn || googleEnergyOn) {
            // Guarantees AgentAutomationEffect.typeOf resolves Google / Gemini packages to GOOGLE_SHADER
            // (AutomationEnergyEffectView) even if a firmware lacks them in getRONAgentAppList().
            safe("AllowedOngoingActivityListManager.isRonAgentApp", () -> {
                Class<?> mgr = XposedHelpers.findClassIfExists(Config.SYSUI_ALLOWED_ONGOING_LIST_MGR, cl);
                if (mgr == null) return;
                XposedHelpers.findAndHookMethod(mgr, Config.SYSUI_IS_RON_AGENT_APP, String.class,
                        new XC_MethodHook() {
                            @Override
                            protected void afterHookedMethod(MethodHookParam param) {
                                try {
                                    if (param == null || param.hasThrowable()) return;
                                    if (Boolean.TRUE.equals(param.getResult())) return;
                                    Object arg = (param.args != null && param.args.length > 0) ? param.args[0] : null;
                                    if (arg instanceof String && Config.isGeminiRonAgentPackage((String) arg)) {
                                        param.setResult(Boolean.TRUE);
                                    }
                                } catch (Throwable ignored) {}
                            }
                        });
            });
        }
    }

    private static void setStaticBooleanIfNeeded(Class<?> cls, String fieldName, boolean desired) {
        if (cls == null || fieldName == null) return;
        try {
            if (XposedHelpers.getStaticBooleanField(cls, fieldName) != desired) {
                XposedHelpers.setStaticBooleanField(cls, fieldName, desired);
            }
        } catch (Throwable ignored) {}
    }

    private static void applyNotiRuneFlags(ClassLoader cl, boolean headlineOn,
                                           boolean geminiLiveOn, boolean googleEnergyOn) {
        if (!Config.canTouchSystemUiRunes(hasBoundSystemUiApplication())) return;
        boolean forceAgentEffects = Config.shouldForceSysUiAgentEffects(headlineOn, geminiLiveOn, googleEnergyOn);
        if (forceAgentEffects) {
            // Ensure StatusBarHeadline.STATUS_BAR_HEADLINE is true before any *Rune init.
            Class<?> sbh = XposedHelpers.findClassIfExists("com.android.systemui.headline.shared.StatusBarHeadline", cl);
            setStaticBooleanIfNeeded(sbh, "STATUS_BAR_HEADLINE", true);
        }
        // Belt-and-suspenders: ALWAYS prime BasicRune FIRST so BasicRune -> ScRune -> QpRune ->
        // NotiRune -> BarRune runs in Samsung's exact order and BarRune can never init before BasicRune.
        try {
            Class.forName(Config.SYSUI_BASIC_RUNE, true, cl);
        } catch (Throwable ignored) {}

        if (forceAgentEffects) {
            Class<?> barRune = XposedHelpers.findClassIfExists(Config.SYSUI_BAR_RUNE, cl);
            setStaticBooleanIfNeeded(barRune, Config.SYSUI_BAR_STATUS_BAR_HEADLINE, true);
        }
        Class<?> rune = XposedHelpers.findClassIfExists(Config.SYSUI_NOTI_RUNE, cl);
        if (rune == null) return;
        if (Config.shouldForceSysUiGeminiDemo(headlineOn, geminiLiveOn)) {
            setStaticBooleanIfNeeded(rune, Config.SYSUI_NOTI_ONGOING_GEMINI_DEMO, true);
            setStaticBooleanIfNeeded(rune, Config.SYSUI_NOTI_ONGOING_ACTIVITY_20271_LOOK, true);
        }
        if (forceAgentEffects) {
            // Verified ZZLF field (replaces NOTI_ONGOING_ACTIVITY_BIXBY_AUTOMATION_EFFECT).
            // Leave NOTI_ONGOING_ACTIVITY_AUTOMATION_USING_PRESENCE_EFFECT at its natural value
            // (mutually exclusive fallback when Headline V2 is off) so GOOGLE_SHADER stays primary.
            setStaticBooleanIfNeeded(rune, Config.SYSUI_NOTI_ONGOING_ACTIVITY_AGENT_EFFECT, true);
        }
        if (Config.shouldForceSysUiBixbyAutomationEffect(headlineOn)) {
            // Harmless fallback for pre-ZZLF One UI 9.5 builds.
            setStaticBooleanIfNeeded(rune, Config.SYSUI_NOTI_ONGOING_ACTIVITY_BIXBY_AUTOMATION_EFFECT, true);
        }
    }

    /** Null-safe NotificationEntry matcher. Never throws into System UI. */
    static boolean matchesGeminiLiveEntry(Object entry) {
        if (entry == null) return false;
        try {
            Object sbnObj = XposedHelpers.getObjectField(entry, "mSbn");
            if (!(sbnObj instanceof android.service.notification.StatusBarNotification)) return false;
            android.service.notification.StatusBarNotification sbn =
                    (android.service.notification.StatusBarNotification) sbnObj;
            Object rankingObj = XposedHelpers.getObjectField(entry, "mRanking");
            if (!(rankingObj instanceof NotificationListenerService.Ranking)) return false;
            NotificationListenerService.Ranking ranking = (NotificationListenerService.Ranking) rankingObj;
            android.app.NotificationChannel channel = ranking.getChannel();
            if (channel == null) return false;
            return Config.isGeminiLiveExceptionalOngoing(
                    true, sbn.getPackageName(), sbn.getId(), true, true, channel.getId());
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void logGeminiLiveHit(Object entry) {
        try {
            String key = "gemini-live";
            try {
                Object rawKey = XposedHelpers.getObjectField(entry, "key");
                if (rawKey instanceof String && !((String) rawKey).isEmpty()) key = (String) rawKey;
            } catch (Throwable ignored) {}
            if (GEMINI_LIVE_HIT_LOGGED.putIfAbsent(key, Boolean.TRUE) != null) return;
            if (GEMINI_LIVE_HIT_LOGGED.size() > 24) GEMINI_LIVE_HIT_LOGGED.clear();
            Log.i(TAG, "Gemini Live Headline match for Google notification id "
                    + Config.GEMINI_LIVE_NOTIFICATION_ID + " on " + Config.GEMINI_LIVE_CHANNEL_ID);
        } catch (Throwable ignored) {}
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

    /** Lazily prunes expired entries and enforces MAX_MAP_ENTRIES cap before storing a new key. */
    static void putBounded(String key, St entry, long nowMs) {
        if (key == null || entry == null) return;
        pruneMap(nowMs);
        while (MAP.size() >= MAX_MAP_ENTRIES && !MAP.containsKey(key)) {
            String oldestKey = null;
            long earliestUntil = Long.MAX_VALUE;
            for (Map.Entry<String, St> e : MAP.entrySet()) {
                if (e.getValue().until < earliestUntil) {
                    earliestUntil = e.getValue().until;
                    oldestKey = e.getKey();
                }
            }
            if (oldestKey == null) break;
            MAP.remove(oldestKey);
        }
        MAP.put(key, entry);
    }

    static void pruneMap(long nowMs) {
        Iterator<Map.Entry<String, St>> it = MAP.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, St> e = it.next();
            if (SysUiPayload.expired(e.getValue().until, nowMs)) it.remove();
        }
    }

    private static void register(Application app) {
        if (app == null || !SYSUI.equals(app.getPackageName())) return;
        if (!REGISTERED.compareAndSet(false, true)) return;
        main = new Handler(Looper.getMainLooper());
        HandlerThread ht = new HandlerThread("oneui10-sysui-rx", android.os.Process.THREAD_PRIORITY_BACKGROUND);
        ht.setDaemon(true);
        ht.start();
        Handler rx = new Handler(ht.getLooper());
        rxHandler = rx;
        final Context appCtx = app.getApplicationContext() != null ? app.getApplicationContext() : app;
        rx.post(() -> preloadFramesAsync(appCtx));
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
        // Deliver off the main thread on oneui10-sysui-rx so onReceive can never trigger a broadcast ANR.
        IntentFilter filter = new IntentFilter(SysUiBridge.ACTION);
        if (Build.VERSION.SDK_INT >= 33) {
            app.registerReceiver(r, filter, SysUiBridge.PERM, rx, Context.RECEIVER_EXPORTED);
        } else {
            app.registerReceiver(r, filter, SysUiBridge.PERM, rx);
        }
        Log.w(TAG, "bridge registered on background thread");
    }

    private static void handle(Intent in) {
        String state = in.getStringExtra(SysUiBridge.EXTRA_STATE);
        if (!SysUiPayload.validState(state) || SysUiPayload.STATE_PING.equals(state)) return;
        String key = in.getStringExtra(SysUiBridge.EXTRA_KEY);
        if (!SysUiPayload.validKey(key)) return;
        long now = System.currentTimeMillis();
        if (SysUiPayload.STATE_CLEAR.equals(state)) {
            MAP.remove(key);
            pruneMap(now);
        } else if (SysUiPayload.STATE_THINKING.equals(state)) {
            putBounded(key, new St(SysUiPayload.NUDGE_LOADING, new ArrayList<>(), now + SysUiPayload.THINKING_TTL_MS), now);
        } else {
            List<String> r = SysUiPayload.forPills(SysUiPayload.clean(in.getStringArrayExtra(SysUiBridge.EXTRA_REPLIES)));
            if (r.isEmpty()) {
                MAP.remove(key);
                pruneMap(now);
            } else {
                putBounded(key, new St(SysUiPayload.NUDGE_READY, r, now + SysUiPayload.READY_TTL_MS), now);
            }
        }
        invalidate();
    }

    private static final Runnable INVALIDATE_RUNNABLE = () -> {
        LAST_INVALIDATE_MS.set(SystemClock.elapsedRealtime());
        try {
            Object pc = prepCoord;
            if (pc == null) return;
            Object filter = XposedHelpers.getObjectField(pc, "mNotifInflatingFilter");
            if (filter != null) {
                XposedHelpers.callMethod(filter, "invalidateList", "oneui10-gemma-replies");
            }
        } catch (Throwable t) {
            Log.w(TAG, "invalidate: " + t.getClass().getSimpleName());
        }
    };

    /** Coalesced, throttled notification-list invalidation (150ms debounce, 500ms min interval). */
    private static void invalidate() {
        Handler h = main;
        if (h == null) return;
        h.removeCallbacks(INVALIDATE_RUNNABLE);
        long now = SystemClock.elapsedRealtime();
        long sinceLast = now - LAST_INVALIDATE_MS.get();
        long waitForInterval = sinceLast < INVALIDATE_MIN_INTERVAL_MS ? (INVALIDATE_MIN_INTERVAL_MS - sinceLast) : 0L;
        long delay = Math.max(INVALIDATE_DEBOUNCE_MS, waitForInterval);
        h.postDelayed(INVALIDATE_RUNNABLE, delay);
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

    /**
     * Runs at most ONE lightweight bounded post-attach alignment pass.
     * Never registers persistent layout-change listeners on recycled System UI notification rows.
     */
    private static void scheduleAlign(final View holderContainer, final List<Button> pills) {
        final Button first = pills.get(0);
        final View watch = holderContainer != null ? holderContainer : first;
        final AtomicBoolean scheduled = new AtomicBoolean(false);
        final Runnable alignOnce = () -> {
            try {
                View target = resolveContainer(holderContainer, pills);
                if (target == null) return;
                View row = findNotificationRow(target);
                unclipUpTo(target, row);
                applyAlign(target, pills);
            } catch (Throwable ignored) {}
        };
        if (watch.isAttachedToWindow()) {
            if (scheduled.compareAndSet(false, true)) watch.post(alignOnce);
            return;
        }
        watch.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {
                v.removeOnAttachStateChangeListener(this);
                if (scheduled.compareAndSet(false, true)) v.post(alignOnce);
            }
            @Override public void onViewDetachedFromWindow(View v) {
                v.removeOnAttachStateChangeListener(this);
            }
        });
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
                    || hasDescendantId(v, cachedTextId(v))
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
        int textId = cachedTextId(root);
        if (textId != 0) {
            View text = findVisibleById(root, textId, exclude);
            if (text != null) return text;
        }
        View text1 = findVisibleById(root, android.R.id.text1, exclude);
        if (text1 != null) return text1;
        return findVisibleById(root, android.R.id.message, exclude);
    }

    private static int cachedTextId(View v) {
        int id = cachedAndroidTextId;
        if (id != Integer.MIN_VALUE) return id;
        if (v == null) return 0;
        try {
            id = v.getResources().getIdentifier("text", "id", "android");
        } catch (Throwable t) {
            id = 0;
        }
        cachedAndroidTextId = id;
        return id;
    }

    private static View findVisibleById(View root, int id, View exclude) {
        return walkVisible(root, exclude, v -> v.getId() == id, new int[]{64});
    }

    private interface ViewPred { boolean test(View v); }

    private static View walkVisible(View v, View exclude, ViewPred pred, int[] budget) {
        if (v == null || v == exclude || budget[0] <= 0) return null;
        budget[0]--;
        if (!visible(v)) return null;
        if (pred.test(v)) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount() && budget[0] > 0; i++) {
                View r = walkVisible(g.getChildAt(i), exclude, pred, budget);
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

    /** Pre-loads at most 6 lightweight sparkle frames off the UI thread on oneui10-sysui-rx. */
    private static void preloadFramesAsync(Context sys) {
        if (frames != null || sys == null) return;
        try {
            Context pc = sys.createPackageContext(Config.PKG, Context.CONTEXT_IGNORE_SECURITY);
            Resources r = pc.getResources();
            List<Bitmap> list = new ArrayList<>(MAX_SPARKLE_FRAMES);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 4; // 36 px, lightweight for a 16 dp icon
            for (int i = 0; i < 45 && list.size() < MAX_SPARKLE_FRAMES; i += 6) {
                int id = r.getIdentifier(String.format(java.util.Locale.ROOT, "sparkle_f%02d", i), "drawable", Config.PKG);
                if (id == 0) continue;
                Bitmap b = BitmapFactory.decodeResource(r, id, o);
                if (b != null) list.add(b);
            }
            if (!list.isEmpty()) frames = list.toArray(new Bitmap[0]);
        } catch (Throwable t) {
            Log.w(TAG, "preloadFramesAsync: " + t.getClass().getSimpleName());
        }
    }

    private static void sparkle(final TextView b) {
        // Never decode bitmaps on System UI's UI/inflation thread; skip gracefully if async preload isn't ready yet.
        Bitmap[] f = frames;
        if (f == null || f.length == 0) return;
        final AnimationDrawable ad = new AnimationDrawable();
        for (Bitmap bm : f) ad.addFrame(new BitmapDrawable(b.getResources(), bm), 120);
        ad.setOneShot(false);
        int px = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 16, b.getResources().getDisplayMetrics());
        ad.setBounds(0, 0, px, px);
        Drawable[] cur = b.getCompoundDrawablesRelative();
        b.setCompoundDrawablesRelative(ad, cur[1], cur[2], cur[3]);
        if (b.getCompoundDrawablePadding() == 0) {
            b.setCompoundDrawablePadding((int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 6, b.getResources().getDisplayMetrics()));
        }
        // Subtle: short Galaxy AI sparkle pass, then rest on a still frame.
        b.post(() -> { try { ad.start(); } catch (Throwable ignored) {} });
        b.postDelayed(() -> { try { ad.stop(); ad.selectDrawable(Math.min(2, f.length - 1)); b.invalidate(); } catch (Throwable ignored) {} }, 2500);
    }
}
