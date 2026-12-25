package uk.localresearch.oneuimodule2;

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
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Opt-in lock-screen Now Bar AGSL glow. Off unless {@link Config#K_NOW_BAR_AGSL_GLOW} is on.
 * Draws the extracted Samsung {@code agsl_now_bar_roundrect} (or squircle) Pass 1 shader on a
 * touch-through overlay inside {@code now_bar_rootview}. Every hook and draw path is guarded.
 */
final class NowBarGlowHooks {
    private static final String TAG = "OneUI10NowBarGlow";

    private static final AtomicBoolean INSTALLED = new AtomicBoolean(false);
    private static final AtomicBoolean FATAL = new AtomicBoolean(false);
    private static volatile boolean sDozing;
    private static volatile boolean sNowBarVisible = true;
    private static volatile boolean sSquircle;
    private static volatile boolean sBlur = true;
    private static volatile WeakReference<NowBarGlowOverlayView> sOverlayRef = new WeakReference<>(null);
    private static volatile Context sSysUiContext;

    private NowBarGlowHooks() {}

    static void install(ClassLoader cl, XSharedPreferences prefs) {
        if (FATAL.get()) return;
        if (!INSTALLED.compareAndSet(false, true)) return;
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

            safe("appOnCreate", () -> XposedHelpers.findAndHookMethod(Instrumentation.class,
                    "callApplicationOnCreate", Application.class, new XC_MethodHook() {
                        @Override protected void afterHookedMethod(MethodHookParam p) {
                            try { sSysUiContext = (Application) p.args[0]; } catch (Throwable ignored) {}
                        }
                    }));

            Class<?> npvc = XposedHelpers.findClassIfExists(
                    "com.android.systemui.shade.NotificationPanelViewController", cl);
            if (npvc == null) {
                Log.w(TAG, "NotificationPanelViewController missing; Now Bar glow skipped.");
                return;
            }

            safe("setDozing", () -> XposedHelpers.findAndHookMethod(npvc, "setDozing",
                    boolean.class, boolean.class, new XC_MethodHook() {
                        @Override protected void afterHookedMethod(MethodHookParam p) {
                            try {
                                sDozing = Boolean.TRUE.equals(p.args[0]);
                                syncOverlay();
                            } catch (Throwable t) {
                                Log.w(TAG, "setDozing: " + t.getClass().getSimpleName());
                            }
                        }
                    }));

            safe("provideFaceWidgetNowBarContainer", () -> XposedHelpers.findAndHookMethod(npvc,
                    "provideFaceWidgetNowBarContainer", new XC_MethodHook() {
                        @Override protected void afterHookedMethod(MethodHookParam p) {
                            try {
                                attachFromResult(p.getResult());
                            } catch (Throwable t) {
                                Log.w(TAG, "attach: " + t.getClass().getSimpleName());
                            }
                        }
                    }));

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
                                    sNowBarVisible = Boolean.TRUE.equals(p.args[0]);
                                    syncOverlay();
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

    private static void tryAttachFromController(Object npvc) {
        if (npvc == null || FATAL.get()) return;
        Object container = null;
        try { container = XposedHelpers.callMethod(npvc, "provideFaceWidgetNowBarContainer"); } catch (Throwable ignored) {}
        if (container == null) {
            try { container = XposedHelpers.getObjectField(npvc, "mNowBarContainer"); } catch (Throwable ignored) {}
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
        View tagged = panel.findViewWithTag(NowBarGlowMath.NOW_BAR_ROOT_TAG);
        if (tagged == null) {
            try { tagged = panel.findViewById(NowBarGlowMath.NOW_BAR_ROOT_ID); } catch (Throwable ignored) {}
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
            ((NowBarGlowOverlayView) existing).syncRunningState();
            return;
        }
        if (root instanceof FrameLayout) {
            ((FrameLayout) root).setClipChildren(false);
            ((FrameLayout) root).setClipToPadding(false);
        } else {
            root.setClipChildren(false);
            root.setClipToPadding(false);
        }
        NowBarGlowOverlayView overlay = new NowBarGlowOverlayView(root.getContext(), root, sSquircle, sBlur);
        overlay.setTag(NowBarGlowMath.OVERLAY_TAG);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(1, 1, Gravity.TOP | Gravity.START);
        root.addView(overlay, 0, lp);
        sOverlayRef = new WeakReference<>(overlay);
        overlay.syncRunningState();
    }

    private static void syncOverlay() {
        NowBarGlowOverlayView overlay = sOverlayRef.get();
        if (overlay != null) overlay.syncRunningState();
    }

    static void disableFatal(String where, Throwable t) {
        if (FATAL.compareAndSet(false, true)) {
            String msg = TAG + ": disabled after " + where + ": " + t;
            Log.w(TAG, msg);
            try { XposedBridge.log(msg); } catch (Throwable ignored) {}
        }
        NowBarGlowOverlayView overlay = sOverlayRef.get();
        if (overlay != null) overlay.failSafeHide();
    }

    private interface Hook { void run() throws Throwable; }

    private static void safe(String name, Hook h) {
        try { h.run(); } catch (Throwable t) {
            Log.w(TAG, "hook " + name + " skipped: " + t.getClass().getSimpleName());
        }
    }

    static String loadModuleAsset(Context sysUi, String name) {
        if (sysUi == null || name == null) return "";
        Context module = null;
        try {
            module = sysUi.createPackageContext(Config.PKG, Context.CONTEXT_IGNORE_SECURITY);
        } catch (Throwable ignored) {}
        if (module == null) {
            try {
                module = sysUi.createPackageContext(Config.MODULE_NAMESPACE, Context.CONTEXT_IGNORE_SECURITY);
            } catch (Throwable ignored) {}
        }
        if (module == null) return "";
        try {
            AssetManager am = module.getAssets();
            try (InputStream in = am.open(name); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                return out.toString(StandardCharsets.UTF_8.name());
            }
        } catch (Throwable t) {
            Log.w(TAG, "asset " + name + ": " + t.getClass().getSimpleName());
            return "";
        }
    }

    static final class NowBarGlowOverlayView extends View implements Choreographer.FrameCallback {
        private final ViewGroup mHost;
        private final PowerManager mPowerManager;
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean mSquircle;
        private final boolean mBlur;
        private RuntimeShader mShader;
        private boolean mRunning;
        private boolean mFatal;
        private long mStartTimeMs = SystemClock.uptimeMillis();
        private long mLastFrameNs;
        private final float mPadPx;
        private float mPillW;
        private float mPillH;
        private boolean mReceiverRegistered;

        private final BroadcastReceiver mScreenReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                try { syncRunningState(); } catch (Throwable t) { failSafeHide(); }
            }
        };

        NowBarGlowOverlayView(Context context, ViewGroup host, boolean squircle, boolean blur) {
            super(context);
            mHost = host;
            mSquircle = squircle;
            mBlur = blur;
            mPowerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            mPadPx = NowBarGlowMath.PAD_DP * context.getResources().getDisplayMetrics().density;
            setClickable(false);
            setFocusable(false);
            setFocusableInTouchMode(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            setWillNotDraw(false);
            try {
                Context assetCtx = sSysUiContext != null ? sSysUiContext : context;
                String json = loadModuleAsset(assetCtx, NowBarShaderSource.assetName(mSquircle));
                String agsl = NowBarShaderSource.pass1CanvasAgsl(json);
                if (agsl.isEmpty() || NowBarGlowMath.hasComposableUniform(agsl)) {
                    throw new IllegalStateException("Now Bar AGSL missing or still declares composable");
                }
                if (mSquircle && !NowBarShaderSource.looksLikeSquircle(agsl)) {
                    throw new IllegalStateException("squircle AGSL mismatch");
                }
                if (!mSquircle && !NowBarShaderSource.looksLikeRoundRect(agsl)) {
                    throw new IllegalStateException("roundrect AGSL mismatch");
                }
                mShader = new RuntimeShader(agsl);
                applyStaticUniforms(mShader, mSquircle);
                mPaint.setShader(mShader);
                applyBlur(json);
            } catch (Throwable t) {
                mFatal = true;
                setVisibility(GONE);
                disableFatal("shader compile", t);
            }
        }

        private void applyBlur(String json) {
            float rx = NowBarShaderSource.pass2RadiusX(json);
            float ry = NowBarShaderSource.pass2RadiusY(json);
            if (NowBarGlowMath.shouldApplyBlur(mBlur, rx, ry) && Build.VERSION.SDK_INT >= 31) {
                float bx = NowBarGlowMath.blurPx(rx);
                float by = NowBarGlowMath.blurPx(ry);
                setRenderEffect(RenderEffect.createBlurEffect(bx, by, Shader.TileMode.CLAMP));
            } else {
                setRenderEffect(null);
            }
        }

        private static void applyStaticUniforms(RuntimeShader s, boolean squircle) {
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
            syncRunningState();
        }

        private final OnLayoutChangeListener mHostLayout = (v, a, b, c, d, e, f, g, h) -> {
            try { syncRunningState(); } catch (Throwable t) { failSafeHide(); }
        };

        @Override
        protected void onDetachedFromWindow() {
            stopLoop();
            try { mHost.removeOnLayoutChangeListener(mHostLayout); } catch (Throwable ignored) {}
            if (mReceiverRegistered) {
                try { getContext().unregisterReceiver(mScreenReceiver); } catch (Throwable ignored) {}
                mReceiverRegistered = false;
            }
            super.onDetachedFromWindow();
        }

        @Override
        protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            try { syncRunningState(); } catch (Throwable t) { failSafeHide(); }
        }

        private View findActivePillChild() {
            try {
                for (int i = 0; i < mHost.getChildCount(); i++) {
                    View c = mHost.getChildAt(i);
                    if (c != this && c.getVisibility() == VISIBLE && c.getWidth() > 0 && c.getHeight() > 0
                            && c.isShown()) {
                        return c;
                    }
                }
            } catch (Throwable ignored) {}
            return null;
        }

        void syncRunningState() {
            if (mFatal || FATAL.get()) {
                failSafeHide();
                return;
            }
            boolean interactive = mPowerManager == null || mPowerManager.isInteractive();
            View pill = findActivePillChild();
            boolean shouldRun = NowBarGlowMath.shouldAnimate(
                    true, mFatal || FATAL.get(), isAttachedToWindow(), interactive, sDozing,
                    sNowBarVisible, mHost.getVisibility() == VISIBLE && mHost.isShown(),
                    pill != null, Build.VERSION.SDK_INT);
            if (shouldRun) {
                layoutToPill(pill);
                setVisibility(VISIBLE);
                if (!mRunning) {
                    mRunning = true;
                    mStartTimeMs = SystemClock.uptimeMillis();
                    mLastFrameNs = 0L;
                    Choreographer.getInstance().postFrameCallback(this);
                }
            } else {
                stopLoop();
                setVisibility(GONE);
            }
        }

        void failSafeHide() {
            mFatal = true;
            stopLoop();
            try { setVisibility(GONE); } catch (Throwable ignored) {}
        }

        private void layoutToPill(View pill) {
            if (pill == null) return;
            int w = Math.round(NowBarGlowMath.overlayWidth(pill.getWidth(), mPadPx));
            int h = Math.round(NowBarGlowMath.overlayHeight(pill.getHeight(), mPadPx));
            int left = Math.round(pill.getX() - mPadPx);
            int top = Math.round(pill.getY() - mPadPx);
            ViewGroup.LayoutParams raw = getLayoutParams();
            if (!(raw instanceof FrameLayout.LayoutParams)) return;
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) raw;
            if (lp.width != w || lp.height != h || lp.leftMargin != left || lp.topMargin != top) {
                lp.width = Math.max(1, w);
                lp.height = Math.max(1, h);
                lp.leftMargin = left;
                lp.topMargin = top;
                lp.gravity = Gravity.TOP | Gravity.START;
                setLayoutParams(lp);
            }
        }

        private void stopLoop() {
            mRunning = false;
            try { Choreographer.getInstance().removeFrameCallback(this); } catch (Throwable ignored) {}
        }

        @Override
        public void doFrame(long frameTimeNanos) {
            if (!mRunning || mFatal || FATAL.get()) return;
            try {
                if (!NowBarGlowMath.shouldSkipFrame(mLastFrameNs, frameTimeNanos)) {
                    mLastFrameNs = frameTimeNanos;
                    invalidate();
                }
                if (mRunning) Choreographer.getInstance().postFrameCallback(this);
            } catch (Throwable t) {
                disableFatal("doFrame", t);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (mFatal || FATAL.get() || mShader == null) return;
            try {
                View pill = findActivePillChild();
                if (pill == null) {
                    stopLoop();
                    return;
                }
                layoutToPill(pill);
                float vw = getWidth();
                float vh = getHeight();
                if (vw <= 1f || vh <= 1f) return;
                float pw = pill.getWidth();
                float ph = pill.getHeight();
                if (pw != mPillW || ph != mPillH) {
                    mPillW = pw;
                    mPillH = ph;
                    mShader.setFloatUniform("iResolution", vw, vh);
                    float normW = NowBarGlowMath.normSize(pw, vw);
                    float normH = NowBarGlowMath.normSize(ph, vh);
                    mShader.setFloatUniform("uRectWidth", normW);
                    mShader.setFloatUniform("uRectHeight", normH);
                    if (!mSquircle) {
                        mShader.setFloatUniform("uCornerRadius", NowBarGlowMath.cornerRadius(normH));
                    }
                }
                float tSec = (SystemClock.uptimeMillis() - mStartTimeMs) / 1000f;
                mShader.setFloatUniform("iTime", tSec);
                canvas.drawRect(0f, 0f, vw, vh, mPaint);
            } catch (Throwable t) {
                disableFatal("onDraw", t);
            }
        }
    }
}
