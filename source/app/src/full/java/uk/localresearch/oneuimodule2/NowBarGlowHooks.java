package uk.localresearch.oneuimodule2;

import android.animation.ValueAnimator;
import android.app.Application;
import android.app.Instrumentation;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.AssetManager;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RenderEffect;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Log;
import android.view.Choreographer;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Opt-in System UI AGSL glow engine for BOTH:
 * 1. Lock-screen Now Bar ({@link Config#K_NOW_BAR_AGSL_GLOW}, off by default) inside
 *    {@code now_bar_rootview} ({@code 0x7e0a0943}).
 * 2. Status-bar Headline pills ({@link Config#K_HEADLINE_AGSL_GLOW} /
 *    {@link Config#K_HEADLINE_GOOGLE_ENERGY}, off by default) via One UI 10 ZZLF's native Compose
 *    {@code HeadlineEffect} slot on {@code HeadlineItemViewModel$HeadlineChipItemViewModel}.
 *
 * Shares Pass 1 {@code uniform shader composable} stripping, crisp Pass 2 hardware blur
 * (never compiling Pass 2 AGSL when radius is 0, never using the washed-out 45 px blob),
 * screen-off / AoD / hidden-host / Reduce-Motion pausing, touch pass-through, and fatal auto-disable.
 */
final class NowBarGlowHooks {
    private static final String TAG = "OneUI10NowBarGlow";

    private static final AtomicBoolean COMMON_INSTALLED = new AtomicBoolean(false);
    private static final AtomicBoolean NOW_BAR_INSTALLED = new AtomicBoolean(false);
    private static final AtomicBoolean HEADLINE_INSTALLED = new AtomicBoolean(false);
    private static final AtomicBoolean FATAL = new AtomicBoolean(false);

    private static volatile boolean sDozing;
    private static volatile boolean sNowBarVisible = true;
    private static volatile boolean sSquircle;
    private static volatile boolean sBlur = true;
    private static volatile boolean sHeadlineSquircle;
    private static volatile boolean sHeadlineBlur = true;

    private static volatile String sModulePath;
    private static volatile Context sSysUiContext;
    private static volatile WeakReference<NowBarGlowOverlayView> sOverlayRef = new WeakReference<>(null);
    private static final CopyOnWriteArrayList<WeakReference<HeadlinePillGlowView>> sHeadlineViews =
            new CopyOnWriteArrayList<>();
    private static final ConcurrentHashMap<String, String> ASSET_CACHE = new ConcurrentHashMap<>();
    private static volatile Object sCachedHeadlineAgslEffect;
    private static volatile Object sCachedGoogleHeadlineEffect;
    private static volatile boolean sGoogleHeadlineEffectResolved;

    private NowBarGlowHooks() {}

    static void setModulePath(String path) {
        if (path != null && !path.isEmpty()) sModulePath = path;
    }

    private static void ensureCommonHooks(ClassLoader cl) {
        if (FATAL.get()) return;
        if (!COMMON_INSTALLED.compareAndSet(false, true)) return;

        safe("appOnCreate", () -> XposedHelpers.findAndHookMethod(Instrumentation.class,
                "callApplicationOnCreate", Application.class, new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p) {
                        try {
                            if (p.args != null && p.args.length > 0 && p.args[0] instanceof Application) {
                                sSysUiContext = (Application) p.args[0];
                            }
                        } catch (Throwable ignored) {}
                    }
                }));

        Class<?> npvc = XposedHelpers.findClassIfExists(
                "com.android.systemui.shade.NotificationPanelViewController", cl);
        if (npvc != null) {
            safe("setDozing", () -> XposedBridge.hookAllMethods(npvc, "setDozing",
                    new XC_MethodHook() {
                        @Override protected void afterHookedMethod(MethodHookParam p) {
                            try {
                                if (p.args != null && p.args.length > 0 && p.args[0] instanceof Boolean) {
                                    sDozing = (Boolean) p.args[0];
                                }
                                syncAllOverlays();
                            } catch (Throwable t) {
                                Log.w(TAG, "setDozing: " + t.getClass().getSimpleName());
                            }
                        }
                    }));
        }

        Class<?> sbsc = XposedHelpers.findClassIfExists(
                "com.android.systemui.statusbar.StatusBarStateControllerImpl", cl);
        if (sbsc != null) {
            safe("setIsDozing", () -> XposedBridge.hookAllMethods(sbsc, "setIsDozing",
                    new XC_MethodHook() {
                        @Override protected void afterHookedMethod(MethodHookParam p) {
                            try {
                                if (p.args != null && p.args.length > 0 && p.args[0] instanceof Boolean) {
                                    sDozing = (Boolean) p.args[0];
                                }
                                syncAllOverlays();
                            } catch (Throwable t) {
                                Log.w(TAG, "setIsDozing: " + t.getClass().getSimpleName());
                            }
                        }
                    }));
        }
    }

    /** Installs opt-in Lock-screen Now Bar AGSL glow hooks. */
    static void install(ClassLoader cl, XSharedPreferences prefs) {
        if (FATAL.get()) return;
        if (!NOW_BAR_INSTALLED.compareAndSet(false, true)) return;
        try {
            if (prefs != null) {
                try { prefs.reload(); } catch (Throwable ignored) {}
                sSquircle = prefs.getBoolean(Config.K_NOW_BAR_AGSL_SQUIRCLE, Config.D_NOW_BAR_AGSL_SQUIRCLE);
                sBlur = prefs.getBoolean(Config.K_NOW_BAR_AGSL_BLUR, Config.D_NOW_BAR_AGSL_BLUR);
            }
            if (!NowBarGlowMath.shaderSupported(Build.VERSION.SDK_INT)) {
                Log.w(TAG, "RuntimeShader needs SDK 33; Now Bar glow skipped.");
                return;
            }

            ensureCommonHooks(cl);

            Class<?> npvc = XposedHelpers.findClassIfExists(
                    "com.android.systemui.shade.NotificationPanelViewController", cl);
            if (npvc == null) {
                Log.w(TAG, "NotificationPanelViewController missing; Now Bar glow skipped.");
                return;
            }

            // Primary attach point: initDependencies() stores mNowBarContainer (0x7e0a0943).
            safe("initDependencies", () -> XposedBridge.hookAllMethods(npvc, "initDependencies",
                    new XC_MethodHook() {
                        @Override protected void afterHookedMethod(MethodHookParam p) {
                            try {
                                tryAttachFromController(p.thisObject);
                            } catch (Throwable t) {
                                Log.w(TAG, "initDependencies attach: " + t.getClass().getSimpleName());
                            }
                        }
                    }));

            // Secondary attach point: FaceWidget asks for the Now Bar container.
            safe("provideFaceWidgetNowBarContainer", () -> XposedHelpers.findAndHookMethod(npvc,
                    "provideFaceWidgetNowBarContainer", new XC_MethodHook() {
                        @Override protected void afterHookedMethod(MethodHookParam p) {
                            try {
                                attachFromResult(p.getResult());
                            } catch (Throwable t) {
                                Log.w(TAG, "provideFaceWidgetNowBarContainer attach: " + t.getClass().getSimpleName());
                            }
                        }
                    }));

            // Fallback attach point: controller construction.
            safe("npvcCtor", () -> XposedBridge.hookAllConstructors(npvc, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        tryAttachFromController(p.thisObject);
                    } catch (Throwable t) {
                        Log.w(TAG, "ctor attach: " + t.getClass().getSimpleName());
                    }
                }
            }));

            Class<?> bottom = XposedHelpers.findClassIfExists(
                    "com.android.systemui.statusbar.phone.KeyguardSecBottomAreaViewController", cl);
            if (bottom != null) {
                safe("setNowBarVisibility", () -> XposedHelpers.findAndHookMethod(bottom,
                        "setNowBarVisibility", boolean.class, new XC_MethodHook() {
                            @Override protected void afterHookedMethod(MethodHookParam p) {
                                try {
                                    if (p.args != null && p.args.length > 0) {
                                        sNowBarVisible = Boolean.TRUE.equals(p.args[0]);
                                    }
                                    syncAllOverlays();
                                } catch (Throwable t) {
                                    Log.w(TAG, "setNowBarVisibility: " + t.getClass().getSimpleName());
                                }
                            }
                        }));
            }
            Log.i(TAG, "Now Bar AGSL glow hooks installed (squircle=" + sSquircle + ", blur=" + sBlur + ")");
        } catch (Throwable t) {
            disableFatal("install", t);
        }
    }

    /**
     * Installs opt-in Status-bar Headline pill hooks via ZZLF's native Compose {@code HeadlineEffect}
     * slot on {@code HeadlineItemViewModel$HeadlineChipItemViewModel}.
     * Preserves native Gemini Live / Bixby effects when already present on a chip.
     */
    static void installHeadlineEffects(ClassLoader cl, XSharedPreferences prefs,
                                       final boolean geminiLiveOn,
                                       final boolean headlineAgslOn,
                                       final boolean headlineGoogleEnergyOn) {
        if (FATAL.get()) return;
        if (!headlineAgslOn && !headlineGoogleEnergyOn) return;
        if (!HEADLINE_INSTALLED.compareAndSet(false, true)) return;
        try {
            if (prefs != null) {
                try { prefs.reload(); } catch (Throwable ignored) {}
                sHeadlineSquircle = prefs.getBoolean(Config.K_HEADLINE_AGSL_SQUIRCLE, Config.D_HEADLINE_AGSL_SQUIRCLE);
                sHeadlineBlur = prefs.getBoolean(Config.K_HEADLINE_AGSL_BLUR, Config.D_HEADLINE_AGSL_BLUR);
            }
            if (headlineAgslOn && !NowBarGlowMath.shaderSupported(Build.VERSION.SDK_INT)) {
                Log.w(TAG, "RuntimeShader needs SDK 33; Headline AGSL glow skipped.");
                if (!headlineGoogleEnergyOn) return;
            }

            ensureCommonHooks(cl);

            final Class<?> chipVmClass = XposedHelpers.findClassIfExists(Config.SYSUI_HEADLINE_CHIP_VM, cl);
            final Class<?> headlineEffectClass = XposedHelpers.findClassIfExists(Config.SYSUI_HEADLINE_EFFECT, cl);
            if (chipVmClass == null || headlineEffectClass == null) {
                Log.w(TAG, "HeadlineChipItemViewModel or HeadlineEffect missing; Headline glow skipped.");
                return;
            }

            final boolean allowAgsl = headlineAgslOn && NowBarGlowMath.shaderSupported(Build.VERSION.SDK_INT);
            safe("HeadlineChipItemViewModelCtor", () -> XposedBridge.hookAllConstructors(chipVmClass,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                if (FATAL.get() || param == null || param.args == null) return;
                                if (!(param.method instanceof Constructor)) return;
                                Class<?>[] pTypes = ((Constructor<?>) param.method).getParameterTypes();
                                // Skip Kotlin synthetic default-argument constructors (delegate to canonical 19-arg ctor).
                                if (pTypes.length > 0 && pTypes[pTypes.length - 1].getName().endsWith("DefaultConstructorMarker")) {
                                    return;
                                }
                                int effectIdx = findEffectParamIndex(pTypes, headlineEffectClass);
                                if (effectIdx < 0 || effectIdx >= param.args.length) return;

                                boolean hasExisting = param.args[effectIdx] != null;
                                if (hasExisting) return;

                                String keyText = extractHeadlineKeyText(pTypes, param.args);
                                String appPkg = extractHeadlineAppPackage(pTypes, param.args);
                                boolean isMedia = extractHeadlineIsMedia(pTypes, param.args);
                                NowBarGlowMath.HeadlineChipKind chipKind =
                                        NowBarGlowMath.classifyHeadlineChip(keyText, appPkg, isMedia);
                                NowBarGlowMath.HeadlineEffectMode mode = NowBarGlowMath.chooseHeadlineEffectMode(
                                        allowAgsl, headlineGoogleEnergyOn, false, geminiLiveOn, chipKind);
                                if (mode == NowBarGlowMath.HeadlineEffectMode.KEEP_EXISTING
                                        || mode == NowBarGlowMath.HeadlineEffectMode.NONE) {
                                    return;
                                }
                                Object effect = null;
                                if (mode == NowBarGlowMath.HeadlineEffectMode.MUSIC_AGSL) {
                                    effect = getOrCreateHeadlineAgslEffect(
                                            cl, headlineEffectClass, sHeadlineSquircle, sHeadlineBlur);
                                } else if (mode == NowBarGlowMath.HeadlineEffectMode.GOOGLE_ENERGY) {
                                    effect = getNativeGoogleHeadlineEffect(cl, headlineEffectClass);
                                }
                                if (effect != null && headlineEffectClass.isInstance(effect)) {
                                    param.args[effectIdx] = effect;
                                }
                            } catch (Throwable t) {
                                Log.w(TAG, "HeadlineChipItemViewModel hook err: " + t.getClass().getSimpleName());
                            }
                        }
                    }));

            Log.i(TAG, "Headline pill glow hooks installed (agslTest=" + allowAgsl
                    + ", squircle=" + sHeadlineSquircle + ", blur=" + sHeadlineBlur
                    + ", googleEnergy=" + headlineGoogleEnergyOn + ")");
        } catch (Throwable t) {
            disableFatal("installHeadlineEffects", t);
        }
    }

    private static int findEffectParamIndex(Class<?>[] pTypes, Class<?> headlineEffectClass) {
        if (pTypes == null || headlineEffectClass == null) return -1;
        for (int i = 0; i < pTypes.length; i++) {
            if (headlineEffectClass.equals(pTypes[i])) return i;
        }
        return pTypes.length == 19 ? 14 : -1;
    }

    private static String extractHeadlineKeyText(Class<?>[] pTypes, Object[] args) {
        Object keyObj = null;
        if (args != null && args.length > 0) {
            for (int i = 0; i < args.length && i < pTypes.length; i++) {
                if (pTypes[i] != null && pTypes[i].getName().contains("HeadlineChipItemKey")) {
                    keyObj = args[i];
                    break;
                }
            }
            if (keyObj == null) keyObj = args[0];
        }
        if (keyObj == null) return "";
        try {
            Object t = XposedHelpers.callMethod(keyObj, "getType");
            if (t instanceof String && !((String) t).isEmpty()) return (String) t;
        } catch (Throwable ignored) {}
        try {
            Object t = XposedHelpers.getObjectField(keyObj, "type");
            if (t instanceof String && !((String) t).isEmpty()) return (String) t;
        } catch (Throwable ignored) {}
        try {
            return String.valueOf(keyObj);
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static boolean extractHeadlineIsMedia(Class<?>[] pTypes, Object[] args) {
        if (pTypes != null && args != null && pTypes.length == 19 && args.length == 19
                && pTypes[8] == boolean.class && args[8] instanceof Boolean) {
            return (Boolean) args[8];
        }
        return false;
    }

    private static String extractHeadlineAppPackage(Class<?>[] pTypes, Object[] args) {
        Object identity = null;
        if (pTypes != null && args != null) {
            for (int i = 0; i < args.length && i < pTypes.length; i++) {
                if (pTypes[i] != null && pTypes[i].getName().contains("AppIdentity")) {
                    identity = args[i];
                    break;
                }
            }
            if (identity == null && pTypes.length == 19 && args.length > 15) {
                identity = args[15];
            }
        }
        if (identity == null) return "";
        for (String getter : new String[]{"getPackageName", "getPkgName"}) {
            try {
                Object v = XposedHelpers.callMethod(identity, getter);
                if (v instanceof String && !((String) v).isEmpty()) return (String) v;
            } catch (Throwable ignored) {}
        }
        for (String field : new String[]{"packageName", "pkgName"}) {
            try {
                Object v = XposedHelpers.getObjectField(identity, field);
                if (v instanceof String && !((String) v).isEmpty()) return (String) v;
            } catch (Throwable ignored) {}
        }
        try {
            return String.valueOf(identity);
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static Object getNativeGoogleHeadlineEffect(ClassLoader cl, Class<?> headlineEffectClass) {
        if (sGoogleHeadlineEffectResolved) return sCachedGoogleHeadlineEffect;
        synchronized (NowBarGlowHooks.class) {
            if (sGoogleHeadlineEffectResolved) return sCachedGoogleHeadlineEffect;
            Object resolved = null;
            try {
                Class<?> gs = XposedHelpers.findClassIfExists(Config.SYSUI_GOOGLE_SHADER, cl);
                if (gs != null) {
                    try {
                        Object raw = XposedHelpers.getStaticObjectField(gs, "headlineEffect");
                        if (headlineEffectClass.isInstance(raw)) resolved = raw;
                    } catch (Throwable ignored) {}
                    if (resolved == null) {
                        try {
                            Object inst = XposedHelpers.getStaticObjectField(gs, "INSTANCE");
                            if (inst != null) {
                                Object raw = XposedHelpers.callMethod(inst, "getHeadlineEffect");
                                if (headlineEffectClass.isInstance(raw)) resolved = raw;
                            }
                        } catch (Throwable ignored) {}
                    }
                }
            } catch (Throwable t) {
                Log.w(TAG, "GoogleShader headlineEffect lookup skipped: " + t.getClass().getSimpleName());
            }
            sCachedGoogleHeadlineEffect = resolved;
            sGoogleHeadlineEffectResolved = true;
            return resolved;
        }
    }

    private static Object getOrCreateHeadlineAgslEffect(final ClassLoader cl,
                                                        final Class<?> headlineEffectClass,
                                                        final boolean squircle,
                                                        final boolean blur) {
        Object cached = sCachedHeadlineAgslEffect;
        if (cached != null) return cached;
        synchronized (NowBarGlowHooks.class) {
            if (sCachedHeadlineAgslEffect != null) return sCachedHeadlineAgslEffect;
            try {
                Class<?> fn1 = XposedHelpers.findClass("kotlin.jvm.functions.Function1", cl);
                Class<?> fn2 = XposedHelpers.findClass("kotlin.jvm.functions.Function2", cl);
                Class<?> unitClass = XposedHelpers.findClass("kotlin.Unit", cl);
                final Object unitInstance = XposedHelpers.getStaticObjectField(unitClass, "INSTANCE");

                Object playFn = Proxy.newProxyInstance(cl, new Class<?>[]{fn1}, (proxy, method, args) -> {
                    String name = method != null ? method.getName() : "";
                    if ("toString".equals(name)) return "OneUI10HeadlineAgslPlay";
                    if ("hashCode".equals(name)) return System.identityHashCode(proxy);
                    if ("equals".equals(name)) return proxy == (args != null && args.length > 0 ? args[0] : null);
                    try {
                        if (args != null && args.length > 0 && args[0] instanceof HeadlinePillGlowView) {
                            ((HeadlinePillGlowView) args[0]).startEffect();
                        }
                    } catch (Throwable t) {
                        Log.w(TAG, "headline play err: " + t.getClass().getSimpleName());
                    }
                    return unitInstance;
                });

                Object stopFn = Proxy.newProxyInstance(cl, new Class<?>[]{fn1}, (proxy, method, args) -> {
                    String name = method != null ? method.getName() : "";
                    if ("toString".equals(name)) return "OneUI10HeadlineAgslStop";
                    if ("hashCode".equals(name)) return System.identityHashCode(proxy);
                    if ("equals".equals(name)) return proxy == (args != null && args.length > 0 ? args[0] : null);
                    try {
                        if (args != null && args.length > 0 && args[0] instanceof HeadlinePillGlowView) {
                            ((HeadlinePillGlowView) args[0]).stopEffect();
                        }
                    } catch (Throwable t) {
                        Log.w(TAG, "headline stop err: " + t.getClass().getSimpleName());
                    }
                    return unitInstance;
                });

                Object createViewFn = Proxy.newProxyInstance(cl, new Class<?>[]{fn2}, (proxy, method, args) -> {
                    String name = method != null ? method.getName() : "";
                    if ("toString".equals(name)) return "OneUI10HeadlineAgslCreateView";
                    if ("hashCode".equals(name)) return System.identityHashCode(proxy);
                    if ("equals".equals(name)) return proxy == (args != null && args.length > 0 ? args[0] : null);
                    Context ctx = null;
                    float cornerRadiusPx = 0f;
                    try {
                        if (args != null && args.length > 0 && args[0] instanceof Context) {
                            ctx = (Context) args[0];
                        }
                        if (args != null && args.length > 1 && args[1] instanceof Number) {
                            cornerRadiusPx = ((Number) args[1]).floatValue();
                        }
                    } catch (Throwable ignored) {}
                    if (ctx == null) ctx = sSysUiContext;
                    try {
                        if (!FATAL.get() && ctx != null) {
                            HeadlinePillGlowView view = new HeadlinePillGlowView(ctx, cornerRadiusPx, squircle, blur);
                            registerHeadlineView(view);
                            return view;
                        }
                    } catch (Throwable t) {
                        disableFatal("headline createView", t);
                    }
                    return makeInertFallbackView(ctx);
                });

                Constructor<?> ctor = headlineEffectClass.getDeclaredConstructor(
                        boolean.class, Object.class, fn1, fn1, fn2);
                ctor.setAccessible(true);
                String effectKey = "oneui10_headline_agsl_" + (squircle ? "squircle" : "roundrect")
                        + (blur ? "_blur" : "_sharp");
                // overContents=false matches Samsung's AgentAutomationEffect$GoogleShader.headlineEffect:
                // renders above the black pill background and BEHIND HeadlineItemContents (icon + text)
                // inside clip(RoundedCornerShape) while receiving Compose's real measured cornerRadiusPx.
                Object instance = ctor.newInstance(Boolean.FALSE, effectKey, playFn, stopFn, createViewFn);
                sCachedHeadlineAgslEffect = instance;
                return instance;
            } catch (Throwable t) {
                Log.w(TAG, "HeadlineEffect construction failed: " + t.getClass().getSimpleName());
                return null;
            }
        }
    }

    private static View makeInertFallbackView(Context ctx) {
        View v = new View(ctx);
        v.setClickable(false);
        v.setFocusable(false);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        v.setVisibility(View.GONE);
        return v;
    }

    private static void registerHeadlineView(HeadlinePillGlowView view) {
        if (view == null) return;
        pruneDeadHeadlineViews();
        sHeadlineViews.add(new WeakReference<>(view));
    }

    private static void pruneDeadHeadlineViews() {
        for (WeakReference<HeadlinePillGlowView> ref : sHeadlineViews) {
            if (ref == null || ref.get() == null) sHeadlineViews.remove(ref);
        }
    }

    private static void tryAttachFromController(Object npvc) {
        if (npvc == null || FATAL.get()) return;
        Object container = null;
        try { container = XposedHelpers.getObjectField(npvc, "mNowBarContainer"); } catch (Throwable ignored) {}
        if (container == null) {
            try { container = XposedHelpers.callMethod(npvc, "provideFaceWidgetNowBarContainer"); } catch (Throwable ignored) {}
        }
        if (container instanceof View) {
            attachFromResult(container);
            return;
        }
        View panel = null;
        try {
            Object v = XposedHelpers.callMethod(npvc, "getView");
            if (v instanceof View) panel = (View) v;
        } catch (Throwable ignored) {}
        if (panel == null) {
            try {
                Object v = XposedHelpers.getObjectField(npvc, "mView");
                if (v instanceof View) panel = (View) v;
            } catch (Throwable ignored) {}
        }
        if (panel == null) return;
        View root = panel.getRootView() != null ? panel.getRootView() : panel;
        View tagged = root.findViewWithTag(NowBarGlowMath.NOW_BAR_ROOT_TAG);
        if (tagged == null) {
            try { tagged = root.findViewById(NowBarGlowMath.NOW_BAR_ROOT_ID); } catch (Throwable ignored) {}
        }
        attachFromResult(tagged);
    }

    private static void attachFromResult(Object res) {
        if (!(res instanceof ViewGroup) || FATAL.get()) return;
        ViewGroup root = (ViewGroup) res;
        root.post(() -> {
            try { attachOverlayIfNeeded(root); } catch (Throwable t) { disableFatal("attachOverlay", t); }
        });
    }

    private static void attachOverlayIfNeeded(ViewGroup root) {
        if (root == null || FATAL.get()) return;
        View existing = root.findViewWithTag(NowBarGlowMath.OVERLAY_TAG);
        if (existing instanceof NowBarGlowOverlayView) {
            sOverlayRef = new WeakReference<>((NowBarGlowOverlayView) existing);
            ((NowBarGlowOverlayView) existing).postSync();
            return;
        }
        root.setClipChildren(false);
        root.setClipToPadding(false);
        unclipParentChain(root, 2);
        NowBarGlowOverlayView overlay = new NowBarGlowOverlayView(root.getContext(), root, sSquircle, sBlur);
        overlay.setTag(NowBarGlowMath.OVERLAY_TAG);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(1, 1, Gravity.TOP | Gravity.START);
        root.addView(overlay, 0, lp);
        sOverlayRef = new WeakReference<>(overlay);
        overlay.postSync();
    }

    private static void syncAllOverlays() {
        try {
            NowBarGlowOverlayView overlay = sOverlayRef.get();
            if (overlay != null) overlay.postSync();
        } catch (Throwable ignored) {}
        try {
            for (WeakReference<HeadlinePillGlowView> ref : sHeadlineViews) {
                HeadlinePillGlowView v = ref != null ? ref.get() : null;
                if (v != null) v.postSync();
                else sHeadlineViews.remove(ref);
            }
        } catch (Throwable ignored) {}
    }

    static void disableFatal(String where, Throwable t) {
        if (FATAL.compareAndSet(false, true)) {
            String msg = TAG + ": disabled after " + where + ": " + t;
            Log.w(TAG, msg);
            try { XposedBridge.log(msg); } catch (Throwable ignored) {}
        }
        try {
            NowBarGlowOverlayView overlay = sOverlayRef.get();
            if (overlay != null) overlay.failSafeHide();
        } catch (Throwable ignored) {}
        try {
            for (WeakReference<HeadlinePillGlowView> ref : sHeadlineViews) {
                HeadlinePillGlowView v = ref != null ? ref.get() : null;
                if (v != null) v.failSafeHide();
            }
        } catch (Throwable ignored) {}
    }

    private interface Hook { void run() throws Throwable; }

    private static void safe(String name, Hook h) {
        try { h.run(); } catch (Throwable t) {
            Log.w(TAG, "hook " + name + " skipped: " + t.getClass().getSimpleName());
        }
    }

    /**
     * Loads a Full-edition JSON shader asset from inside System UI with layered fallbacks:
     * 1) createPackageContext(Config.PKG / MODULE_NAMESPACE)
     * 2) XModuleResources (reflection)
     * 3) direct ZipFile read from module APK path (captured in initZygote or guessed from ClassLoader).
     */
    static String loadModuleAsset(Context sysUi, String name) {
        if (name == null || name.isEmpty()) return "";
        String cached = ASSET_CACHE.get(name);
        if (cached != null && !cached.isEmpty()) return cached;

        String loaded = loadViaPackageContext(sysUi, name);
        if (loaded.isEmpty()) {
            String path = sModulePath;
            if (path == null || path.isEmpty()) {
                path = guessModulePath();
                if (path != null && !path.isEmpty()) sModulePath = path;
            }
            if (path != null && !path.isEmpty()) {
                loaded = loadViaXModuleResources(path, name);
                if (loaded.isEmpty()) {
                    loaded = loadViaZipFile(path, "assets/" + name);
                }
            }
        }
        if (!loaded.isEmpty()) {
            ASSET_CACHE.put(name, loaded);
        }
        return loaded;
    }

    private static String loadViaPackageContext(Context sysUi, String name) {
        if (sysUi == null) return "";
        for (String pkg : new String[]{Config.PKG, Config.MODULE_NAMESPACE}) {
            try {
                Context module = sysUi.createPackageContext(pkg, Context.CONTEXT_IGNORE_SECURITY);
                if (module == null) continue;
                AssetManager am = module.getAssets();
                if (am == null) continue;
                try (InputStream in = am.open(name)) {
                    return readAllUtf8(in);
                }
            } catch (Throwable ignored) {}
        }
        return "";
    }

    private static String loadViaXModuleResources(String path, String assetName) {
        try {
            Class<?> cls = Class.forName("android.content.res.XModuleResources");
            Class<?> xres = Class.forName("android.content.res.XResources");
            Method create = cls.getMethod("createInstance", String.class, xres);
            Object res = create.invoke(null, path, null);
            if (res == null) return "";
            AssetManager am = (AssetManager) res.getClass().getMethod("getAssets").invoke(res);
            if (am == null) return "";
            try (InputStream in = am.open(assetName)) {
                return readAllUtf8(in);
            }
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static String loadViaZipFile(String path, String entryName) {
        try (ZipFile zip = new ZipFile(path)) {
            ZipEntry entry = zip.getEntry(entryName);
            if (entry == null) return "";
            try (InputStream in = zip.getInputStream(entry)) {
                return readAllUtf8(in);
            }
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static String readAllUtf8(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream(32 * 1024);
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toString(StandardCharsets.UTF_8.name());
    }

    private static String guessModulePath() {
        try {
            java.security.CodeSource cs = NowBarGlowHooks.class.getProtectionDomain().getCodeSource();
            if (cs != null && cs.getLocation() != null) {
                String p = cs.getLocation().getPath();
                if (p != null && p.endsWith(".apk")) return p;
            }
        } catch (Throwable ignored) {}
        try {
            String s = String.valueOf(NowBarGlowHooks.class.getClassLoader());
            int i = s.indexOf("/data/app/");
            if (i < 0) i = s.indexOf("/data/");
            if (i >= 0) {
                int j = s.indexOf(".apk", i);
                if (j > 0) return s.substring(i, j + 4);
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static void unclipParentChain(View start, int levels) {
        try {
            Object p = start != null ? start.getParent() : null;
            for (int i = 0; i < levels && p instanceof ViewGroup; i++) {
                ViewGroup g = (ViewGroup) p;
                g.setClipChildren(false);
                g.setClipToPadding(false);
                p = g.getParent();
            }
        } catch (Throwable ignored) {}
    }

    static boolean isDisplayStateOn(View v) {
        if (v == null) return false;
        try {
            Display d = v.getDisplay();
            return d == null || NowBarGlowMath.isDisplayAwake(d.getState());
        } catch (Throwable ignored) {
            return true;
        }
    }

    static boolean hostChainVisible(View v) {
        if (v == null) return false;
        try {
            View cur = v;
            int depth = 0;
            while (cur != null && depth < 40) {
                if (cur.getVisibility() != View.VISIBLE || cur.getAlpha() <= 0.01f) return false;
                Object p = cur.getParent();
                cur = (p instanceof View) ? (View) p : null;
                depth++;
            }
            return v.getWindowVisibility() == View.VISIBLE;
        } catch (Throwable ignored) {
            return false;
        }
    }

    static boolean isReduceMotion(Context ctx) {
        try {
            if (!ValueAnimator.areAnimatorsEnabled()) return true;
            if (ctx != null) {
                PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
                if (pm != null && pm.isPowerSaveMode()) return true;
                float scale = Settings.Global.getFloat(
                        ctx.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
                if (scale == 0f) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    /** Applies Samsung's exported JSON Pass 1 uniform defaults, skipping iTime/iResolution. */
    private static void applyJsonDefaults(RuntimeShader s, JSONArray uniforms, boolean squircle) {
        boolean appliedAny = false;
        if (uniforms != null) {
            for (int i = 0; i < uniforms.length(); i++) {
                try {
                    JSONObject u = uniforms.optJSONObject(i);
                    if (u == null) continue;
                    String name = u.optString("name", "");
                    if (name.isEmpty() || "iTime".equals(name) || "iResolution".equals(name)) continue;
                    Object v = u.opt("value");
                    if (v instanceof Number) {
                        s.setFloatUniform(name, ((Number) v).floatValue());
                        appliedAny = true;
                    } else if (v instanceof JSONArray) {
                        JSONArray a = (JSONArray) v;
                        if (a.length() == 2) {
                            s.setFloatUniform(name, (float) a.optDouble(0), (float) a.optDouble(1));
                            appliedAny = true;
                        } else if (a.length() == 3) {
                            s.setFloatUniform(name, (float) a.optDouble(0), (float) a.optDouble(1),
                                    (float) a.optDouble(2));
                            appliedAny = true;
                        } else if (a.length() == 4) {
                            s.setFloatUniform(name, (float) a.optDouble(0), (float) a.optDouble(1),
                                    (float) a.optDouble(2), (float) a.optDouble(3));
                            appliedAny = true;
                        }
                    }
                } catch (Throwable ignored) {}
            }
        }
        if (!appliedAny) {
            applyStaticFallbackUniforms(s, squircle);
        }
    }

    private static void applyStaticFallbackUniforms(RuntimeShader s, boolean squircle) {
        s.setFloatUniform("uSpeed", 0.4f);
        s.setFloatUniform("uMarginHorizontal", 0.0f);
        s.setFloatUniform("uMarginVertical", 0.0f);
        s.setFloatUniform("uThickness", NowBarGlowMath.THICKNESS);
        s.setFloatUniform("uTailLength", 0.5f);
        s.setFloatUniform("uFeather", 0.2f);
        s.setFloatUniform("uSegments", 30.0f);
        s.setFloatUniform("uColor1", 1.0f, 0.55294f, 0.47843f);
        s.setFloatUniform("uColor2", 0.76078f, 0.69804f, 1.0f);
        s.setFloatUniform("uColor1Weight", 1.0f);
        s.setFloatUniform("uColor2Weight", 1.0f);
        s.setFloatUniform("uAlpha", 1.0f);
        s.setFloatUniform("uColorBlend", 0.2f);
        s.setFloatUniform("uBrightness", 0.0f);
        s.setFloatUniform("uContrast", 1.0f);
        s.setFloatUniform("uSaturation", 1.0f);
        s.setFloatUniform("uHeadThin", 0.2f);
        s.setFloatUniform("uTailThin", 0.0f);
        s.setFloatUniform("uTailFadePow", 0.5f);
        s.setFloatUniform("u2Color1", 0.54510f, 0.74118f, 1.0f);
        s.setFloatUniform("u2Color2", 0.53333f, 0.90196f, 0.89020f);
        s.setFloatUniform("u2Color1Weight", 1.0f);
        s.setFloatUniform("u2Color2Weight", 1.0f);
        s.setFloatUniform("u2Alpha", 1.2f);
        if (squircle) s.setFloatUniform("uSquirclePower", 5.2f);
    }

    private static RuntimeShader compilePass1Shader(Context ctx, boolean squircle, String[] jsonOut) {
        Context assetCtx = sSysUiContext != null ? sSysUiContext : ctx;
        String json = loadModuleAsset(assetCtx, NowBarShaderSource.assetName(squircle));
        if (jsonOut != null && jsonOut.length > 0) jsonOut[0] = json;
        String agsl = NowBarShaderSource.pass1CanvasAgsl(json);
        if (agsl.isEmpty() || NowBarGlowMath.hasComposableUniform(agsl)) {
            throw new IllegalStateException("Now Bar AGSL missing or still declares composable");
        }
        if (squircle && !NowBarShaderSource.looksLikeSquircle(agsl)) {
            throw new IllegalStateException("squircle AGSL mismatch");
        }
        if (!squircle && !NowBarShaderSource.looksLikeRoundRect(agsl)) {
            throw new IllegalStateException("roundrect AGSL mismatch");
        }
        RuntimeShader shader = new RuntimeShader(agsl);
        applyJsonDefaults(shader, NowBarShaderSource.pass1Uniforms(json), squircle);
        return shader;
    }

    private static void applySafeHardwareBlur(View target, boolean blurEnabled, float bx, float by) {
        try {
            if (Build.VERSION.SDK_INT >= 31 && NowBarGlowMath.shouldApplyBlurPx(blurEnabled, bx, by)) {
                target.setRenderEffect(RenderEffect.createBlurEffect(bx, by, Shader.TileMode.CLAMP));
            } else {
                target.setRenderEffect(null);
            }
        } catch (Throwable t) {
            try {
                if (Build.VERSION.SDK_INT >= 31) target.setRenderEffect(null);
            } catch (Throwable ignored) {}
            Log.w(TAG, "blur setup skipped: " + t.getClass().getSimpleName());
        }
    }

    /**
     * Lock-screen Now Bar touch-through overlay mounted at index 0 of {@code now_bar_rootview}.
     * Uses negative margins + translation so wrap_content height is never shifted, updates
     * geometry outside onDraw, and pauses cleanly on screen off / AoD / hidden pill / Reduce Motion.
     */
    static final class NowBarGlowOverlayView extends View implements Choreographer.FrameCallback {
        private final ViewGroup mHost;
        private final PowerManager mPowerManager;
        private final DisplayManager mDisplayManager;
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final boolean mSquircle;
        private final boolean mBlur;
        private final float mDensity;
        private final float mPadPx;

        private RuntimeShader mShader;
        private boolean mRunning;
        private boolean mFatal;
        private long mLastFrameNs;
        private float mTimeSec;

        private float mPillW = -1f;
        private float mPillH = -1f;
        private float mPillX = Float.NaN;
        private float mPillY = Float.NaN;
        private int mLastLeft = Integer.MIN_VALUE;
        private int mLastTop = Integer.MIN_VALUE;
        private WeakReference<View> mTrackedPillRef = new WeakReference<>(null);
        private boolean mGeometryDirty = true;
        private boolean mSyncPosted;
        private boolean mReceiverRegistered;
        private boolean mDisplayListenerRegistered;

        private final BroadcastReceiver mScreenReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                try { postSync(); } catch (Throwable t) { failSafeHide(); }
            }
        };

        private final DisplayManager.DisplayListener mDisplayListener = new DisplayManager.DisplayListener() {
            @Override public void onDisplayAdded(int displayId) {}
            @Override public void onDisplayRemoved(int displayId) {}
            @Override public void onDisplayChanged(int displayId) {
                try { postSync(); } catch (Throwable t) { failSafeHide(); }
            }
        };

        private final OnLayoutChangeListener mHostLayout = (v, a, b, c, d, e, f, g, h) -> {
            try {
                mGeometryDirty = true;
                postSync();
            } catch (Throwable t) {
                failSafeHide();
            }
        };

        private final Runnable mSyncRunnable = () -> {
            mSyncPosted = false;
            try { syncRunningState(); } catch (Throwable t) { disableFatal("nowBar sync", t); }
        };

        NowBarGlowOverlayView(Context context, ViewGroup host, boolean squircle, boolean blur) {
            super(context);
            mHost = host;
            mSquircle = squircle;
            mBlur = blur;
            mDensity = context.getResources().getDisplayMetrics().density;
            mPadPx = NowBarGlowMath.PAD_DP * mDensity;
            PowerManager pm = null;
            try { pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE); } catch (Throwable ignored) {}
            mPowerManager = pm;
            DisplayManager dm = null;
            try { dm = (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE); } catch (Throwable ignored) {}
            mDisplayManager = dm;

            setClickable(false);
            setLongClickable(false);
            setFocusable(false);
            setFocusableInTouchMode(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            setWillNotDraw(false);
            setVisibility(INVISIBLE);

            try {
                String[] jsonHolder = new String[1];
                mShader = compilePass1Shader(context, mSquircle, jsonHolder);
                mPaint.setShader(mShader);
                String json = jsonHolder[0];
                float rx = NowBarShaderSource.pass2RadiusX(json);
                float ry = NowBarShaderSource.pass2RadiusY(json);
                if (NowBarGlowMath.shouldApplyBlur(mBlur, rx, ry)) {
                    float bx = NowBarGlowMath.nowBarBlurPx(rx, mDensity);
                    float by = NowBarGlowMath.nowBarBlurPx(ry, mDensity);
                    applySafeHardwareBlur(this, true, bx, by);
                } else {
                    applySafeHardwareBlur(this, false, 0f, 0f);
                }
            } catch (Throwable t) {
                mFatal = true;
                setVisibility(GONE);
                disableFatal("nowBar shader compile", t);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            return false;
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            return false;
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            try {
                IntentFilter f = new IntentFilter();
                f.addAction(Intent.ACTION_SCREEN_ON);
                f.addAction(Intent.ACTION_SCREEN_OFF);
                f.addAction(Intent.ACTION_USER_PRESENT);
                if (Build.VERSION.SDK_INT >= 33) {
                    getContext().registerReceiver(mScreenReceiver, f, Context.RECEIVER_NOT_EXPORTED);
                } else {
                    getContext().registerReceiver(mScreenReceiver, f);
                }
                mReceiverRegistered = true;
            } catch (Throwable ignored) {}
            try {
                mHost.addOnLayoutChangeListener(mHostLayout);
            } catch (Throwable ignored) {}
            if (mDisplayManager != null && !mDisplayListenerRegistered) {
                try {
                    mDisplayManager.registerDisplayListener(mDisplayListener, new Handler(Looper.getMainLooper()));
                    mDisplayListenerRegistered = true;
                } catch (Throwable ignored) {}
            }
            postSync();
        }

        @Override
        protected void onDetachedFromWindow() {
            stopLoop();
            untrackPillLayout();
            try { mHost.removeOnLayoutChangeListener(mHostLayout); } catch (Throwable ignored) {}
            if (mDisplayListenerRegistered && mDisplayManager != null) {
                try { mDisplayManager.unregisterDisplayListener(mDisplayListener); } catch (Throwable ignored) {}
                mDisplayListenerRegistered = false;
            }
            if (mReceiverRegistered) {
                try { getContext().unregisterReceiver(mScreenReceiver); } catch (Throwable ignored) {}
                mReceiverRegistered = false;
            }
            super.onDetachedFromWindow();
        }

        @Override
        protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            try {
                if (visibility != VISIBLE) stopLoop();
                postSync();
            } catch (Throwable t) {
                failSafeHide();
            }
        }

        @Override
        protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            try {
                if (visibility != VISIBLE) stopLoop();
                postSync();
            } catch (Throwable t) {
                failSafeHide();
            }
        }

        @Override
        public void onVisibilityAggregated(boolean isVisible) {
            super.onVisibilityAggregated(isVisible);
            try {
                if (!isVisible) stopLoop();
                postSync();
            } catch (Throwable t) {
                failSafeHide();
            }
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            mGeometryDirty = true;
            // Re-apply translation immediately after negative-margin layout so no frame shifts by padPx.
            if (mPillW > 0f && Float.isFinite(mPillX) && Float.isFinite(mPillY)) {
                setTranslationX(mPillX - mPadPx - l);
                setTranslationY(mPillY - mPadPx - t);
                mLastLeft = l;
                mLastTop = t;
            }
            if (changed && mPillW > 0f) {
                postSync();
            }
        }

        void postSync() {
            if (mSyncPosted || mFatal || FATAL.get()) return;
            mSyncPosted = true;
            post(mSyncRunnable);
        }

        private void trackPillLayout(View pill) {
            View prev = mTrackedPillRef.get();
            if (prev == pill) return;
            if (prev != null) {
                try { prev.removeOnLayoutChangeListener(mHostLayout); } catch (Throwable ignored) {}
            }
            mTrackedPillRef = new WeakReference<>(pill);
            if (pill != null && pill != mHost) {
                try { pill.addOnLayoutChangeListener(mHostLayout); } catch (Throwable ignored) {}
            }
        }

        private void untrackPillLayout() {
            View prev = mTrackedPillRef.get();
            if (prev != null) {
                try { prev.removeOnLayoutChangeListener(mHostLayout); } catch (Throwable ignored) {}
            }
            mTrackedPillRef = new WeakReference<>(null);
        }

        private static String viewIdName(View v) {
            if (v == null) return "";
            int id = v.getId();
            if (id == View.NO_ID || id == 0) return "";
            try {
                return v.getResources().getResourceEntryName(id);
            } catch (Throwable ignored) {
                return "";
            }
        }

        private void scanPillDescendants(ViewGroup parent, int depth, float hostW, float hostH,
                                         View[] bestView, int[] bestPri, float[] bestArea) {
            if (parent == null || depth > NowBarGlowMath.MAX_PILL_SEARCH_DEPTH) return;
            int count = parent.getChildCount();
            for (int i = 0; i < count; i++) {
                View c = parent.getChildAt(i);
                if (c == null || c == this) continue;
                if (NowBarGlowMath.OVERLAY_TAG.equals(c.getTag())) continue;
                if (c.getVisibility() != VISIBLE || c.getAlpha() <= 0.01f) continue;

                String idName = viewIdName(c);
                String clsName = c.getClass().getName();
                float w = c.getWidth() * Math.abs(c.getScaleX());
                float h = c.getHeight() * Math.abs(c.getScaleY());
                int pri = NowBarGlowMath.pillCandidatePriority(idName, clsName, w, h, hostW, hostH, mDensity);
                if (pri > 0) {
                    float area = w * h;
                    boolean better;
                    if (pri != bestPri[0]) {
                        better = pri > bestPri[0];
                    } else if (pri < 300) {
                        // Fallback unnamed descendants: prefer the narrowest valid pill over wider wrappers.
                        better = bestArea[0] <= 0f || area < bestArea[0];
                    } else {
                        better = area > bestArea[0];
                    }
                    if (better) {
                        bestPri[0] = pri;
                        bestArea[0] = area;
                        bestView[0] = c;
                    }
                }
                if (c instanceof ViewGroup && depth < NowBarGlowMath.MAX_PILL_SEARCH_DEPTH) {
                    // Never descend into fullscreen expanded overlays or square clipped shader containers.
                    String idLow = idName.toLowerCase(java.util.Locale.ROOT);
                    if (!idLow.contains("fullscreen_now_bar")
                            && !idLow.contains("expanded_now_bar")
                            && !idLow.contains("background_shader_parent")) {
                        scanPillDescendants((ViewGroup) c, depth + 1, hostW, hostH, bestView, bestPri, bestArea);
                    }
                }
            }
        }

        private View findActivePillChild() {
            View[] bestView = new View[1];
            int[] bestPri = new int[1];
            float[] bestArea = new float[1];
            try {
                float hostW = mHost.getWidth();
                float hostH = mHost.getHeight();
                scanPillDescendants(mHost, 1, hostW, hostH, bestView, bestPri, bestArea);
            } catch (Throwable ignored) {}
            return bestView[0];
        }

        /** Computes (left, top, width, height) of a descendant pill relative to {@code mHost}. */
        private boolean measurePillInHost(View pill, float[] outRect) {
            if (pill == null || outRect == null || outRect.length < 4) return false;
            float left = 0f;
            float top = 0f;
            float width = pill.getWidth();
            float height = pill.getHeight();
            if (width <= 0f || height <= 0f) return false;

            View cur = pill;
            int steps = 0;
            while (cur != null && cur != mHost && steps <= NowBarGlowMath.MAX_PILL_SEARCH_DEPTH + 2) {
                if (cur.getVisibility() != VISIBLE || cur.getAlpha() <= 0.01f) return false;
                float sx = Math.abs(cur.getScaleX());
                float sy = Math.abs(cur.getScaleY());
                float pivotX = cur.getPivotX();
                float pivotY = cur.getPivotY();
                left = cur.getX() + pivotX + (left - pivotX) * sx;
                top = cur.getY() + pivotY + (top - pivotY) * sy;
                width *= sx;
                height *= sy;
                Object p = cur.getParent();
                cur = (p instanceof View) ? (View) p : null;
                steps++;
            }
            if (cur != mHost || width <= 1f || height <= 1f) return false;
            outRect[0] = left;
            outRect[1] = top;
            outRect[2] = width;
            outRect[3] = height;
            return true;
        }

        private static void applyNegativeMargins(ViewGroup.LayoutParams lp, float pad) {
            if (lp instanceof ViewGroup.MarginLayoutParams) {
                int m = -Math.round(pad);
                ViewGroup.MarginLayoutParams mp = (ViewGroup.MarginLayoutParams) lp;
                mp.leftMargin = m;
                mp.topMargin = m;
                mp.rightMargin = m;
                mp.bottomMargin = m;
            }
        }

        private static boolean marginsNeedUpdate(ViewGroup.LayoutParams lp, float pad) {
            if (!(lp instanceof ViewGroup.MarginLayoutParams)) return false;
            return ((ViewGroup.MarginLayoutParams) lp).topMargin != -Math.round(pad);
        }

        private void updateGeometry(View pill) {
            if (pill == null) return;
            trackPillLayout(pill);
            float[] rect = new float[4];
            if (!measurePillInHost(pill, rect)) return;
            float px = rect[0];
            float py = rect[1];
            float pw = rect[2];
            float ph = rect[3];
            int curLeft = getLeft();
            int curTop = getTop();
            if (!mGeometryDirty && pw == mPillW && ph == mPillH && px == mPillX && py == mPillY
                    && curLeft == mLastLeft && curTop == mLastTop) {
                return;
            }
            mGeometryDirty = false;
            mPillW = pw;
            mPillH = ph;
            mPillX = px;
            mPillY = py;
            mLastLeft = curLeft;
            mLastTop = curTop;

            int wantW = Math.max(1, Math.round(NowBarGlowMath.overlayWidth(pw, mPadPx)));
            int wantH = Math.max(1, Math.round(NowBarGlowMath.overlayHeight(ph, mPadPx)));
            ViewGroup.LayoutParams lp = getLayoutParams();
            if (lp == null) {
                FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(wantW, wantH, Gravity.TOP | Gravity.START);
                applyNegativeMargins(flp, mPadPx);
                setLayoutParams(flp);
            } else if (lp.width != wantW || lp.height != wantH || marginsNeedUpdate(lp, mPadPx)) {
                lp.width = wantW;
                lp.height = wantH;
                applyNegativeMargins(lp, mPadPx);
                setLayoutParams(lp);
            }
            setTranslationX(px - mPadPx - curLeft);
            setTranslationY(py - mPadPx - curTop);

            RuntimeShader s = mShader;
            if (s == null || wantW <= 1 || wantH <= 1) return;
            try {
                float vw = wantW;
                float vh = wantH;
                float normW = NowBarGlowMath.normSize(pw, vw);
                float normH = NowBarGlowMath.normSize(ph, vh);
                s.setFloatUniform("iResolution", vw, vh);
                s.setFloatUniform("uRectWidth", normW);
                s.setFloatUniform("uRectHeight", normH);
                s.setFloatUniform("uThickness", NowBarGlowMath.THICKNESS);
                if (mSquircle) {
                    s.setFloatUniform("uSquirclePower", 5.2f);
                } else {
                    s.setFloatUniform("uCornerRadius", NowBarGlowMath.cornerRadius(normH));
                }
            } catch (Throwable t) {
                Log.w(TAG, "nowBar uniform update: " + t.getClass().getSimpleName());
            }
        }

        private boolean isDisplayInteractive() {
            boolean pmOn = mPowerManager == null || mPowerManager.isInteractive();
            return pmOn && isDisplayStateOn(this);
        }

        void syncRunningState() {
            if (mFatal || FATAL.get() || mShader == null) {
                failSafeHide();
                return;
            }
            boolean interactive = isDisplayInteractive();
            boolean hostVis = hostChainVisible(mHost);
            View pill = (interactive && !sDozing && hostVis) ? findActivePillChild() : null;
            boolean reduceMotion = isReduceMotion(getContext());

            boolean canDisplay = isAttachedToWindow() && interactive && !sDozing
                    && sNowBarVisible && hostVis && pill != null
                    && NowBarGlowMath.shaderSupported(Build.VERSION.SDK_INT);
            boolean shouldRun = NowBarGlowMath.shouldAnimate(
                    true, mFatal || FATAL.get(), isAttachedToWindow(), interactive, sDozing,
                    sNowBarVisible, hostVis, pill != null, reduceMotion, Build.VERSION.SDK_INT);

            if (shouldRun) {
                updateGeometry(pill);
                if (getVisibility() != VISIBLE) setVisibility(VISIBLE);
                if (!mRunning) {
                    mRunning = true;
                    mLastFrameNs = 0L;
                    Choreographer.getInstance().postFrameCallback(this);
                }
            } else if (canDisplay && reduceMotion) {
                stopLoop();
                updateGeometry(pill);
                if (mTimeSec == 0f) mTimeSec = 0.25f;
                if (getVisibility() != VISIBLE) setVisibility(VISIBLE);
                invalidate();
            } else {
                stopLoop();
                if (getVisibility() == VISIBLE) setVisibility(INVISIBLE);
            }
        }

        void failSafeHide() {
            mFatal = true;
            stopLoop();
            untrackPillLayout();
            try { setVisibility(GONE); } catch (Throwable ignored) {}
        }

        private void stopLoop() {
            if (mRunning) {
                mRunning = false;
                try { Choreographer.getInstance().removeFrameCallback(this); } catch (Throwable ignored) {}
            }
        }

        @Override
        public void doFrame(long frameTimeNanos) {
            if (!mRunning || mFatal || FATAL.get()) return;
            try {
                boolean interactive = isDisplayInteractive();
                boolean hostVis = hostChainVisible(mHost);
                View pill = (interactive && !sDozing && hostVis) ? findActivePillChild() : null;
                boolean reduceMotion = isReduceMotion(getContext());
                if (!NowBarGlowMath.shouldAnimate(true, mFatal || FATAL.get(), isAttachedToWindow(),
                        interactive, sDozing, sNowBarVisible, hostVis, pill != null,
                        reduceMotion, Build.VERSION.SDK_INT)) {
                    syncRunningState();
                    return;
                }
                if (!NowBarGlowMath.shouldSkipFrame(mLastFrameNs, frameTimeNanos)) {
                    mTimeSec = NowBarGlowMath.advanceTimeSec(mTimeSec, mLastFrameNs, frameTimeNanos);
                    mLastFrameNs = frameTimeNanos;
                    updateGeometry(pill);
                    invalidate();
                }
                if (mRunning) Choreographer.getInstance().postFrameCallback(this);
            } catch (Throwable t) {
                disableFatal("nowBar doFrame", t);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (mFatal || FATAL.get() || mShader == null) return;
            try {
                if (sDozing || !isDisplayInteractive()) {
                    stopLoop();
                    setVisibility(INVISIBLE);
                    return;
                }
                View pill = findActivePillChild();
                if (pill == null) {
                    stopLoop();
                    setVisibility(INVISIBLE);
                    return;
                }
                float vw = getWidth();
                float vh = getHeight();
                if (vw <= 1f || vh <= 1f) return;
                mShader.setFloatUniform("iTime", mTimeSec);
                canvas.drawRect(0f, 0f, vw, vh, mPaint);
            } catch (Throwable t) {
                disableFatal("nowBar onDraw", t);
            }
        }
    }

    /**
     * Walks up from a Compose-hosted tracker view past AndroidComposeView / ComposeView to find
     * the nearest safe enclosing FrameLayout / RelativeLayout / ConstraintLayout where an outer
     * overlay can be mounted at index 0 behind the pill without shifting LinearLayout siblings.
     */
    private static ViewGroup findHeadlineOuterHost(View tracker) {
        if (tracker == null) return null;
        boolean passedCompose = false;
        ViewGroup fallback = null;
        Object cur = tracker.getParent();
        for (int depth = 0; depth < 24 && cur instanceof View; depth++) {
            View v = (View) cur;
            String name = v.getClass().getName();
            boolean isCompose = name.contains("ComposeView")
                    || name.contains("AndroidComposeView")
                    || name.contains("AbstractComposeView");
            if (isCompose) {
                passedCompose = true;
            } else if (passedCompose && v instanceof ViewGroup) {
                if (v instanceof FrameLayout
                        || v instanceof android.widget.RelativeLayout
                        || name.contains("ConstraintLayout")) {
                    return (ViewGroup) v;
                }
                if (fallback == null && !(v instanceof android.widget.LinearLayout)) {
                    fallback = (ViewGroup) v;
                }
            }
            cur = v.getParent();
        }
        return fallback;
    }

    /**
     * Unclipped Status-Bar Headline outer-halo overlay mounted at index 0 (BEHIND ComposeView)
     * in the enclosing status-bar FrameLayout. Tracks the live pill rect via getLocationInWindow()
     * so the coral/lavender/cyan/blue Music AGSL halo wraps cleanly OUTSIDE all 4 sides of the
     * 32dp black pill (including outside left album art) within the 149px Status Bar window.
     */
    static final class HeadlineOuterGlowOverlayView extends View implements Choreographer.FrameCallback {
        private final WeakReference<HeadlinePillGlowView> mTrackerRef;
        private final ViewGroup mHost;
        private final PowerManager mPowerManager;
        private final DisplayManager mDisplayManager;
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final boolean mSquircle;
        private final boolean mBlur;
        private final float mDensity;
        private final float mPadPx;
        private final int[] mPillWin = new int[2];
        private final int[] mHostWin = new int[2];

        private RuntimeShader mShader;
        private boolean mRunning;
        private boolean mFatal;
        private boolean mDetachedByOwner;
        private long mLastFrameNs;
        private float mTimeSec;
        private float mPillW = -1f;
        private float mPillH = -1f;
        private float mRelX = Float.NaN;
        private float mRelY = Float.NaN;
        private int mLastLeft = Integer.MIN_VALUE;
        private int mLastTop = Integer.MIN_VALUE;
        private boolean mGeometryDirty = true;
        private boolean mSyncPosted;
        private boolean mReceiverRegistered;
        private boolean mDisplayListenerRegistered;

        private final BroadcastReceiver mScreenReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                try { postSync(); } catch (Throwable t) { failSafeHide(); }
            }
        };

        private final DisplayManager.DisplayListener mDisplayListener = new DisplayManager.DisplayListener() {
            @Override public void onDisplayAdded(int displayId) {}
            @Override public void onDisplayRemoved(int displayId) {}
            @Override public void onDisplayChanged(int displayId) {
                try { postSync(); } catch (Throwable t) { failSafeHide(); }
            }
        };

        private final Runnable mSyncRunnable = () -> {
            mSyncPosted = false;
            try { syncRunningState(); } catch (Throwable t) { disableFatal("headlineOuter sync", t); }
        };

        HeadlineOuterGlowOverlayView(Context context, ViewGroup host, HeadlinePillGlowView tracker,
                                     boolean squircle, boolean blur) {
            super(context);
            mHost = host;
            mTrackerRef = new WeakReference<>(tracker);
            mSquircle = squircle;
            mBlur = blur;
            mDensity = context.getResources().getDisplayMetrics().density;
            mPadPx = NowBarGlowMath.HEADLINE_OUTER_PAD_DP * mDensity;
            PowerManager pm = null;
            try { pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE); } catch (Throwable ignored) {}
            mPowerManager = pm;
            DisplayManager dm = null;
            try { dm = (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE); } catch (Throwable ignored) {}
            mDisplayManager = dm;

            setTag(NowBarGlowMath.HEADLINE_OVERLAY_TAG + "_outer");
            setClickable(false);
            setLongClickable(false);
            setFocusable(false);
            setFocusableInTouchMode(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            setWillNotDraw(false);
            setVisibility(INVISIBLE);

            try {
                String[] jsonHolder = new String[1];
                mShader = compilePass1Shader(context, mSquircle, jsonHolder);
                mPaint.setShader(mShader);
                String json = jsonHolder[0];
                float rx = NowBarShaderSource.pass2RadiusX(json);
                float ry = NowBarShaderSource.pass2RadiusY(json);
                if (NowBarGlowMath.shouldApplyBlur(mBlur, rx, ry)) {
                    float bx = NowBarGlowMath.headlineOuterBlurPx(rx, mDensity);
                    float by = NowBarGlowMath.headlineOuterBlurPx(ry, mDensity);
                    applySafeHardwareBlur(this, true, bx, by);
                } else {
                    applySafeHardwareBlur(this, false, 0f, 0f);
                }
            } catch (Throwable t) {
                mFatal = true;
                setVisibility(GONE);
                disableFatal("headlineOuter shader compile", t);
            }
        }

        boolean isMounted() {
            return !mFatal && !mDetachedByOwner && getParent() == mHost;
        }

        void detachFromHost() {
            mDetachedByOwner = true;
            stopLoop();
            try {
                if (getVisibility() == VISIBLE) setVisibility(INVISIBLE);
            } catch (Throwable ignored) {}
            try {
                if (getParent() instanceof ViewGroup) {
                    ((ViewGroup) getParent()).removeView(this);
                }
            } catch (Throwable ignored) {}
        }

        @Override public boolean onTouchEvent(MotionEvent event) { return false; }
        @Override public boolean dispatchTouchEvent(MotionEvent event) { return false; }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            try {
                IntentFilter f = new IntentFilter();
                f.addAction(Intent.ACTION_SCREEN_ON);
                f.addAction(Intent.ACTION_SCREEN_OFF);
                f.addAction(Intent.ACTION_USER_PRESENT);
                if (Build.VERSION.SDK_INT >= 33) {
                    getContext().registerReceiver(mScreenReceiver, f, Context.RECEIVER_NOT_EXPORTED);
                } else {
                    getContext().registerReceiver(mScreenReceiver, f);
                }
                mReceiverRegistered = true;
            } catch (Throwable ignored) {}
            if (mDisplayManager != null && !mDisplayListenerRegistered) {
                try {
                    mDisplayManager.registerDisplayListener(mDisplayListener, new Handler(Looper.getMainLooper()));
                    mDisplayListenerRegistered = true;
                } catch (Throwable ignored) {}
            }
            postSync();
        }

        @Override
        protected void onDetachedFromWindow() {
            stopLoop();
            if (mDisplayListenerRegistered && mDisplayManager != null) {
                try { mDisplayManager.unregisterDisplayListener(mDisplayListener); } catch (Throwable ignored) {}
                mDisplayListenerRegistered = false;
            }
            if (mReceiverRegistered) {
                try { getContext().unregisterReceiver(mScreenReceiver); } catch (Throwable ignored) {}
                mReceiverRegistered = false;
            }
            super.onDetachedFromWindow();
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            mGeometryDirty = true;
            if (mPillW > 0f && Float.isFinite(mRelX) && Float.isFinite(mRelY)) {
                setTranslationX(mRelX - mPadPx - l);
                setTranslationY(mRelY - mPadPx - t);
                mLastLeft = l;
                mLastTop = t;
            }
        }

        void postSync() {
            if (mSyncPosted || mFatal || mDetachedByOwner || FATAL.get()) return;
            mSyncPosted = true;
            post(mSyncRunnable);
        }

        private static void applyNegativeMargins(ViewGroup.LayoutParams lp, float pad) {
            if (lp instanceof ViewGroup.MarginLayoutParams) {
                int m = -Math.round(pad);
                ViewGroup.MarginLayoutParams mp = (ViewGroup.MarginLayoutParams) lp;
                mp.leftMargin = m;
                mp.topMargin = m;
                mp.rightMargin = m;
                mp.bottomMargin = m;
            }
        }

        private static boolean marginsNeedUpdate(ViewGroup.LayoutParams lp, float pad) {
            if (!(lp instanceof ViewGroup.MarginLayoutParams)) return false;
            return ((ViewGroup.MarginLayoutParams) lp).topMargin != -Math.round(pad);
        }

        private boolean updateGeometryFromTracker(HeadlinePillGlowView tracker) {
            if (tracker == null || !tracker.isAttachedToWindow()) return false;
            float pw = tracker.getWidth();
            float ph = tracker.getHeight();
            if (pw <= 1f || ph <= 1f) return false;
            tracker.getLocationInWindow(mPillWin);
            mHost.getLocationInWindow(mHostWin);
            float rx = mPillWin[0] - mHostWin[0];
            float ry = mPillWin[1] - mHostWin[1];
            int curLeft = getLeft();
            int curTop = getTop();
            if (!mGeometryDirty && pw == mPillW && ph == mPillH
                    && rx == mRelX && ry == mRelY && curLeft == mLastLeft && curTop == mLastTop) {
                return true;
            }
            mGeometryDirty = false;
            mPillW = pw;
            mPillH = ph;
            mRelX = rx;
            mRelY = ry;
            mLastLeft = curLeft;
            mLastTop = curTop;

            int wantW = Math.max(1, Math.round(NowBarGlowMath.overlayWidth(pw, mPadPx)));
            int wantH = Math.max(1, Math.round(NowBarGlowMath.overlayHeight(ph, mPadPx)));
            ViewGroup.LayoutParams lp = getLayoutParams();
            if (lp == null) {
                FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(wantW, wantH, Gravity.TOP | Gravity.START);
                applyNegativeMargins(flp, mPadPx);
                setLayoutParams(flp);
            } else if (lp.width != wantW || lp.height != wantH || marginsNeedUpdate(lp, mPadPx)) {
                lp.width = wantW;
                lp.height = wantH;
                applyNegativeMargins(lp, mPadPx);
                setLayoutParams(lp);
            }
            setTranslationX(rx - mPadPx - curLeft);
            setTranslationY(ry - mPadPx - curTop);

            RuntimeShader s = mShader;
            if (s == null || wantW <= 1 || wantH <= 1) return true;
            try {
                float vw = wantW;
                float vh = wantH;
                float normW = NowBarGlowMath.normSize(pw, vw);
                float normH = NowBarGlowMath.normSize(ph, vh);
                s.setFloatUniform("iResolution", vw, vh);
                s.setFloatUniform("uRectWidth", normW);
                s.setFloatUniform("uRectHeight", normH);
                s.setFloatUniform("uThickness", NowBarGlowMath.HEADLINE_OUTER_THICKNESS);
                if (mSquircle) {
                    s.setFloatUniform("uSquirclePower", 5.2f);
                } else {
                    s.setFloatUniform("uCornerRadius", NowBarGlowMath.cornerRadius(normH));
                }
            } catch (Throwable t) {
                Log.w(TAG, "headlineOuter uniform update: " + t.getClass().getSimpleName());
            }
            return true;
        }

        void syncRunningState() {
            if (mFatal || mDetachedByOwner || FATAL.get() || mShader == null) {
                failSafeHide();
                return;
            }
            HeadlinePillGlowView tracker = mTrackerRef.get();
            if (tracker == null || !tracker.isAttachedToWindow()) {
                detachFromHost();
                return;
            }
            boolean interactive = (mPowerManager == null || mPowerManager.isInteractive())
                    && isDisplayStateOn(this);
            Object trackerParent = tracker.getParent();
            boolean hostVis = trackerParent instanceof View
                    && hostChainVisible((View) trackerParent)
                    && tracker.getWindowVisibility() == VISIBLE
                    && getWindowVisibility() == VISIBLE;
            boolean playing = tracker.isEffectPlaying();
            boolean hasSize = tracker.getWidth() > 1 && tracker.getHeight() > 1;
            boolean reduceMotion = isReduceMotion(getContext());

            boolean canDisplay = isAttachedToWindow() && playing && interactive && !sDozing
                    && hostVis && hasSize && NowBarGlowMath.shaderSupported(Build.VERSION.SDK_INT);
            boolean shouldRun = NowBarGlowMath.shouldAnimateHeadline(
                    true, mFatal || FATAL.get(), isAttachedToWindow(), playing, interactive,
                    sDozing, hostVis && hasSize, reduceMotion, Build.VERSION.SDK_INT);

            if (shouldRun) {
                if (updateGeometryFromTracker(tracker)) {
                    if (getVisibility() != VISIBLE) setVisibility(VISIBLE);
                    if (!mRunning) {
                        mRunning = true;
                        mLastFrameNs = 0L;
                        Choreographer.getInstance().postFrameCallback(this);
                    }
                }
            } else if (canDisplay && reduceMotion) {
                stopLoop();
                if (updateGeometryFromTracker(tracker)) {
                    if (mTimeSec == 0f) mTimeSec = 0.25f;
                    if (getVisibility() != VISIBLE) setVisibility(VISIBLE);
                    invalidate();
                }
            } else {
                stopLoop();
                if (getVisibility() == VISIBLE) setVisibility(INVISIBLE);
            }
        }

        void failSafeHide() {
            mFatal = true;
            stopLoop();
            try { setVisibility(GONE); } catch (Throwable ignored) {}
        }

        private void stopLoop() {
            if (mRunning) {
                mRunning = false;
                try { Choreographer.getInstance().removeFrameCallback(this); } catch (Throwable ignored) {}
            }
        }

        @Override
        public void doFrame(long frameTimeNanos) {
            if (!mRunning || mFatal || mDetachedByOwner || FATAL.get()) return;
            try {
                HeadlinePillGlowView tracker = mTrackerRef.get();
                if (tracker == null || !tracker.isAttachedToWindow()) {
                    detachFromHost();
                    return;
                }
                boolean interactive = (mPowerManager == null || mPowerManager.isInteractive())
                        && isDisplayStateOn(this);
                Object trackerParent = tracker.getParent();
                boolean hostVis = trackerParent instanceof View
                        && hostChainVisible((View) trackerParent)
                        && tracker.getWindowVisibility() == VISIBLE
                        && getWindowVisibility() == VISIBLE;
                boolean hasSize = tracker.getWidth() > 1 && tracker.getHeight() > 1;
                boolean reduceMotion = isReduceMotion(getContext());
                if (!NowBarGlowMath.shouldAnimateHeadline(true, mFatal || FATAL.get(),
                        isAttachedToWindow(), tracker.isEffectPlaying(), interactive, sDozing,
                        hostVis && hasSize, reduceMotion, Build.VERSION.SDK_INT)) {
                    syncRunningState();
                    return;
                }
                if (!NowBarGlowMath.shouldSkipFrame(mLastFrameNs, frameTimeNanos)) {
                    mTimeSec = NowBarGlowMath.advanceTimeSec(mTimeSec, mLastFrameNs, frameTimeNanos);
                    mLastFrameNs = frameTimeNanos;
                    updateGeometryFromTracker(tracker);
                    invalidate();
                }
                if (mRunning) Choreographer.getInstance().postFrameCallback(this);
            } catch (Throwable t) {
                disableFatal("headlineOuter doFrame", t);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (mFatal || mDetachedByOwner || FATAL.get() || mShader == null) return;
            try {
                if (sDozing || !isDisplayStateOn(this)) {
                    stopLoop();
                    setVisibility(INVISIBLE);
                    return;
                }
                HeadlinePillGlowView tracker = mTrackerRef.get();
                if (tracker == null || !tracker.isEffectPlaying() || !tracker.isAttachedToWindow()) {
                    stopLoop();
                    setVisibility(INVISIBLE);
                    return;
                }
                int w = getWidth();
                int h = getHeight();
                if (w <= 1 || h <= 1) return;
                mShader.setFloatUniform("iTime", mTimeSec);
                canvas.drawRect(0f, 0f, w, h, mPaint);
            } catch (Throwable t) {
                disableFatal("headlineOuter onDraw", t);
            }
        }
    }

    /**
     * Compose-hosted Status-bar Headline pill lifecycle & geometry tracker created by ZZLF's
     * {@code HeadlineEffect} ({@code overContents = false}). Mounts an unclipped
     * {@link HeadlineOuterGlowOverlayView} BEHIND ComposeView in the enclosing status-bar
     * FrameLayout; falls back cleanly to inner-rim draw only if no outer host exists.
     */
    static final class HeadlinePillGlowView extends View implements Choreographer.FrameCallback {
        private final PowerManager mPowerManager;
        private final DisplayManager mDisplayManager;
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final float mCornerRadiusPx;
        private final boolean mSquircle;
        private final boolean mBlur;
        private final float mDensity;

        private HeadlineOuterGlowOverlayView mOuterOverlay;
        private RuntimeShader mShader;
        private boolean mPlaying = true;
        private boolean mRunning;
        private boolean mFatal;
        private long mLastFrameNs;
        private float mTimeSec;
        private int mLastW = -1;
        private int mLastH = -1;
        private boolean mSyncPosted;
        private boolean mReceiverRegistered;
        private boolean mDisplayListenerRegistered;

        private final BroadcastReceiver mScreenReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                try { postSync(); } catch (Throwable t) { failSafeHide(); }
            }
        };

        private final DisplayManager.DisplayListener mDisplayListener = new DisplayManager.DisplayListener() {
            @Override public void onDisplayAdded(int displayId) {}
            @Override public void onDisplayRemoved(int displayId) {}
            @Override public void onDisplayChanged(int displayId) {
                try { postSync(); } catch (Throwable t) { failSafeHide(); }
            }
        };

        private final Runnable mSyncRunnable = () -> {
            mSyncPosted = false;
            try { syncRunningState(); } catch (Throwable t) { disableFatal("headline sync", t); }
        };

        HeadlinePillGlowView(Context context, float cornerRadiusPx, boolean squircle, boolean blur) {
            super(context);
            mCornerRadiusPx = cornerRadiusPx;
            mSquircle = squircle;
            mBlur = blur;
            mDensity = context.getResources().getDisplayMetrics().density;
            PowerManager pm = null;
            try { pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE); } catch (Throwable ignored) {}
            mPowerManager = pm;
            DisplayManager dm = null;
            try { dm = (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE); } catch (Throwable ignored) {}
            mDisplayManager = dm;

            setTag(NowBarGlowMath.HEADLINE_OVERLAY_TAG);
            setClickable(false);
            setLongClickable(false);
            setFocusable(false);
            setFocusableInTouchMode(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            setWillNotDraw(false);
            setVisibility(INVISIBLE);

            try {
                String[] jsonHolder = new String[1];
                mShader = compilePass1Shader(context, mSquircle, jsonHolder);
                mPaint.setShader(mShader);
                String json = jsonHolder[0];
                float rx = NowBarShaderSource.pass2RadiusX(json);
                float ry = NowBarShaderSource.pass2RadiusY(json);
                if (NowBarGlowMath.shouldApplyBlur(mBlur, rx, ry)) {
                    float bx = NowBarGlowMath.headlineBlurPx(rx, mDensity);
                    float by = NowBarGlowMath.headlineBlurPx(ry, mDensity);
                    applySafeHardwareBlur(this, true, bx, by);
                } else {
                    applySafeHardwareBlur(this, false, 0f, 0f);
                }
            } catch (Throwable t) {
                mFatal = true;
                setVisibility(GONE);
                disableFatal("headline shader compile", t);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            return false;
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            return false;
        }

        boolean isEffectPlaying() {
            return mPlaying && !mFatal && !FATAL.get();
        }

        private boolean ensureOuterOverlayAttached() {
            if (mFatal || FATAL.get() || !isAttachedToWindow()) return false;
            if (mOuterOverlay != null && mOuterOverlay.isMounted()) {
                return true;
            }
            if (mOuterOverlay != null) {
                mOuterOverlay.detachFromHost();
                mOuterOverlay = null;
            }
            try {
                ViewGroup host = findHeadlineOuterHost(this);
                if (host == null) return false;
                host.setClipChildren(false);
                host.setClipToPadding(false);
                unclipParentChain(host, 6);
                HeadlineOuterGlowOverlayView overlay = new HeadlineOuterGlowOverlayView(
                        host.getContext(), host, this, mSquircle, mBlur);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(1, 1, Gravity.TOP | Gravity.START);
                host.addView(overlay, 0, lp);
                mOuterOverlay = overlay;
                overlay.postSync();
                return true;
            } catch (Throwable t) {
                Log.w(TAG, "headlineOuter attach fallback to inner: " + t.getClass().getSimpleName());
                return false;
            }
        }

        private void detachOuterOverlay() {
            HeadlineOuterGlowOverlayView o = mOuterOverlay;
            mOuterOverlay = null;
            if (o != null) {
                o.detachFromHost();
            }
        }

        void startEffect() {
            if (mFatal || FATAL.get()) return;
            mPlaying = true;
            postSync();
        }

        void stopEffect() {
            mPlaying = false;
            stopLoop();
            detachOuterOverlay();
            try {
                if (getVisibility() == VISIBLE) setVisibility(INVISIBLE);
            } catch (Throwable ignored) {}
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            try {
                IntentFilter f = new IntentFilter();
                f.addAction(Intent.ACTION_SCREEN_ON);
                f.addAction(Intent.ACTION_SCREEN_OFF);
                f.addAction(Intent.ACTION_USER_PRESENT);
                if (Build.VERSION.SDK_INT >= 33) {
                    getContext().registerReceiver(mScreenReceiver, f, Context.RECEIVER_NOT_EXPORTED);
                } else {
                    getContext().registerReceiver(mScreenReceiver, f);
                }
                mReceiverRegistered = true;
            } catch (Throwable ignored) {}
            if (mDisplayManager != null && !mDisplayListenerRegistered) {
                try {
                    mDisplayManager.registerDisplayListener(mDisplayListener, new Handler(Looper.getMainLooper()));
                    mDisplayListenerRegistered = true;
                } catch (Throwable ignored) {}
            }
            postSync();
        }

        @Override
        protected void onDetachedFromWindow() {
            stopLoop();
            detachOuterOverlay();
            if (mDisplayListenerRegistered && mDisplayManager != null) {
                try { mDisplayManager.unregisterDisplayListener(mDisplayListener); } catch (Throwable ignored) {}
                mDisplayListenerRegistered = false;
            }
            if (mReceiverRegistered) {
                try { getContext().unregisterReceiver(mScreenReceiver); } catch (Throwable ignored) {}
                mReceiverRegistered = false;
            }
            super.onDetachedFromWindow();
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            try {
                updateUniformsForSize(w, h);
                postSync();
            } catch (Throwable t) {
                failSafeHide();
            }
        }

        @Override
        protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            try {
                if (visibility != VISIBLE) stopLoop();
                postSync();
            } catch (Throwable t) {
                failSafeHide();
            }
        }

        @Override
        protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            try {
                if (visibility != VISIBLE) stopLoop();
                postSync();
            } catch (Throwable t) {
                failSafeHide();
            }
        }

        @Override
        public void onVisibilityAggregated(boolean isVisible) {
            super.onVisibilityAggregated(isVisible);
            try {
                if (!isVisible) stopLoop();
                postSync();
            } catch (Throwable t) {
                failSafeHide();
            }
        }

        void postSync() {
            if (mSyncPosted || mFatal || FATAL.get()) return;
            mSyncPosted = true;
            post(mSyncRunnable);
        }

        private void updateUniformsForSize(int w, int h) {
            RuntimeShader s = mShader;
            if (s == null || w <= 1 || h <= 1) return;
            if (w == mLastW && h == mLastH) return;
            mLastW = w;
            mLastH = h;
            try {
                float vw = w;
                float vh = h;
                float inset = NowBarGlowMath.HEADLINE_INSET_DP * mDensity;
                float rw = NowBarGlowMath.headlineRectDim(vw, inset);
                float rh = NowBarGlowMath.headlineRectDim(vh, inset);
                float normW = NowBarGlowMath.normSize(rw, vw);
                float normH = NowBarGlowMath.normSize(rh, vh);
                s.setFloatUniform("iResolution", vw, vh);
                s.setFloatUniform("uRectWidth", normW);
                s.setFloatUniform("uRectHeight", normH);
                s.setFloatUniform("uThickness", NowBarGlowMath.HEADLINE_THICKNESS);
                if (mSquircle) {
                    s.setFloatUniform("uSquirclePower", 5.2f);
                } else {
                    s.setFloatUniform("uCornerRadius",
                            NowBarGlowMath.headlineCornerRadius(mCornerRadiusPx, vh, normH));
                }
            } catch (Throwable t) {
                Log.w(TAG, "headline uniform update: " + t.getClass().getSimpleName());
            }
        }

        void syncRunningState() {
            if (mFatal || FATAL.get() || mShader == null) {
                failSafeHide();
                return;
            }
            // Prefer true unclipped outer halo BEHIND ComposeView; tracker draws nothing when active.
            if (mPlaying && ensureOuterOverlayAttached()) {
                stopLoop();
                if (getVisibility() == VISIBLE) setVisibility(INVISIBLE);
                if (mOuterOverlay != null) mOuterOverlay.postSync();
                return;
            }
            if (mOuterOverlay != null) {
                mOuterOverlay.postSync();
            }

            boolean interactive = (mPowerManager == null || mPowerManager.isInteractive())
                    && isDisplayStateOn(this);
            Object parent = getParent();
            boolean hostVis = parent instanceof View && hostChainVisible((View) parent)
                    && getWindowVisibility() == VISIBLE;
            boolean hasSize = getWidth() > 1 && getHeight() > 1;
            boolean reduceMotion = isReduceMotion(getContext());

            boolean canDisplay = isAttachedToWindow() && mPlaying && interactive && !sDozing
                    && hostVis && hasSize && NowBarGlowMath.shaderSupported(Build.VERSION.SDK_INT);
            boolean shouldRun = NowBarGlowMath.shouldAnimateHeadline(
                    true, mFatal || FATAL.get(), isAttachedToWindow(), mPlaying, interactive,
                    sDozing, hostVis && hasSize, reduceMotion, Build.VERSION.SDK_INT);

            if (shouldRun) {
                updateUniformsForSize(getWidth(), getHeight());
                if (getVisibility() != VISIBLE) setVisibility(VISIBLE);
                if (!mRunning) {
                    mRunning = true;
                    mLastFrameNs = 0L;
                    Choreographer.getInstance().postFrameCallback(this);
                }
            } else if (canDisplay && reduceMotion) {
                stopLoop();
                updateUniformsForSize(getWidth(), getHeight());
                if (mTimeSec == 0f) mTimeSec = 0.25f;
                if (getVisibility() != VISIBLE) setVisibility(VISIBLE);
                invalidate();
            } else {
                stopLoop();
                if (getVisibility() == VISIBLE) setVisibility(INVISIBLE);
            }
        }

        void failSafeHide() {
            mFatal = true;
            mPlaying = false;
            stopLoop();
            detachOuterOverlay();
            try { setVisibility(GONE); } catch (Throwable ignored) {}
        }

        private void stopLoop() {
            if (mRunning) {
                mRunning = false;
                try { Choreographer.getInstance().removeFrameCallback(this); } catch (Throwable ignored) {}
            }
        }

        @Override
        public void doFrame(long frameTimeNanos) {
            if (!mRunning || mFatal || FATAL.get()) return;
            try {
                boolean interactive = (mPowerManager == null || mPowerManager.isInteractive())
                        && isDisplayStateOn(this);
                Object parent = getParent();
                boolean hostVis = parent instanceof View && hostChainVisible((View) parent)
                        && getWindowVisibility() == VISIBLE;
                boolean hasSize = getWidth() > 1 && getHeight() > 1;
                boolean reduceMotion = isReduceMotion(getContext());
                if (!NowBarGlowMath.shouldAnimateHeadline(true, mFatal || FATAL.get(),
                        isAttachedToWindow(), mPlaying, interactive, sDozing, hostVis && hasSize,
                        reduceMotion, Build.VERSION.SDK_INT)) {
                    syncRunningState();
                    return;
                }
                if (!NowBarGlowMath.shouldSkipFrame(mLastFrameNs, frameTimeNanos)) {
                    mTimeSec = NowBarGlowMath.advanceTimeSec(mTimeSec, mLastFrameNs, frameTimeNanos);
                    mLastFrameNs = frameTimeNanos;
                    invalidate();
                }
                if (mRunning) Choreographer.getInstance().postFrameCallback(this);
            } catch (Throwable t) {
                disableFatal("headline doFrame", t);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (mFatal || FATAL.get() || mShader == null || !mPlaying) return;
            if (mOuterOverlay != null && mOuterOverlay.isMounted()) return;
            try {
                if (sDozing || !isDisplayStateOn(this)) {
                    stopLoop();
                    setVisibility(INVISIBLE);
                    return;
                }
                int w = getWidth();
                int h = getHeight();
                if (w <= 1 || h <= 1) return;
                updateUniformsForSize(w, h);
                mShader.setFloatUniform("iTime", mTimeSec);
                canvas.drawRect(0f, 0f, w, h, mPaint);
            } catch (Throwable t) {
                disableFatal("headline onDraw", t);
            }
        }
    }
}
