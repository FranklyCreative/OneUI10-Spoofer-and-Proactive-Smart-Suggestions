package uk.localresearch.oneuimodule2;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Choreographer;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/**
 * Reusable SESL9 outer-aura glow container for primary in-app pill buttons.
 *
 * <ul>
 *   <li>{@link Style#GEMINI}: Soft, diffuse, luminous Gemini blue / icy cyan / lavender-violet
 *       outer aura matching Google's live Ask Gemini glow (original AGSL + blur, 100% Play-safe).</li>
 *   <li>{@link Style#MUSIC}: Delegates to flavor-specific {@link InAppButtonGlowProvider}
 *       (real Samsung Music 16.2.47.3 roundrect AGSL in Full; original {@link AiPresenceEffectView}
 *       in Play with zero Samsung assets).</li>
 * </ul>
 *
 * Respects {@link Config#K_EDGE_GLOW} and automatically pauses on detach, invisibility,
 * screen-off / non-ON display state, Reduce Motion, and Battery Saver.
 */
final class AiGlowButtonFrame extends FrameLayout {

    enum Style {
        GEMINI,
        MUSIC
    }

    interface GlowLayer {
        void setGlowEnabled(boolean enabled);
    }

    static final float DEFAULT_GLOW_PAD_DP = 7f;
    static final float COMPACT_GLOW_PAD_DP = 5f;
    static final float GEMINI_BLUR_DP = 3.0f;
    static final float MAX_GEMINI_BLUR_PX = 13f;
    static final int DISPLAY_STATE_ON = 2; // Display.STATE_ON

    /** Diffuse Ask Gemini blue / icy cyan / soft lavender-violet outer-aura palette. */
    static final int[] GEMINI_AURA_PALETTE = {
            0xFF4285F4, // Google Blue
            0xFF669DF6, // Soft Sky Blue
            0xFF4DDBF0, // Icy Cyan
            0xFF8AB4F8, // Pale Ice Blue
            0xFF9378FF, // Soft Lavender-Violet
            0xFFB7D5FF  // Luminous White-Blue Peak
    };

    private Style style;
    private final float padPx;
    private View glowView;
    private View wrappedButton;

    AiGlowButtonFrame(Context context, Style style, float padDp) {
        super(context);
        this.style = style == null ? Style.GEMINI : style;
        float d = context.getResources().getDisplayMetrics().density;
        this.padPx = Math.max(0f, padDp) * d;
        int padInt = Math.round(this.padPx);
        setPadding(padInt, padInt, padInt, padInt);
        setClipChildren(false);
        setClipToPadding(false);
        mountGlowView();
    }

    /** Pure-Java animation gate shared by Gemini and Music in-app button glow views. */
    static boolean shouldAnimateGlow(boolean edgeGlowEnabled, boolean attached, boolean visible,
                                     boolean interactive, boolean displayAwake,
                                     boolean reduceMotion, boolean powerSave) {
        return edgeGlowEnabled && attached && visible && interactive && displayAwake
                && !reduceMotion && !powerSave;
    }

    /** Pure-Java visibility gate (allows a calm static aura under Reduce Motion / Battery Saver). */
    static boolean shouldShowGlow(boolean edgeGlowEnabled, boolean attached, boolean visible) {
        return edgeGlowEnabled && attached && visible;
    }

    static float geminiBlurPx(float density) {
        float d = (Float.isFinite(density) && density > 0f) ? density : 2.5f;
        float px = GEMINI_BLUR_DP * d;
        if (px < 3f) return 3f;
        if (px > MAX_GEMINI_BLUR_PX) return MAX_GEMINI_BLUR_PX;
        return px;
    }

    @SuppressWarnings("deprecation")
    static boolean isEdgeGlowEnabled(Context ctx) {
        if (ctx == null) return Config.D_EDGE_GLOW;
        try {
            SharedPreferences sp;
            if (BuildConfig.IS_PLAY_FLAVOR) {
                sp = ctx.getSharedPreferences(Config.PREFS, Context.MODE_PRIVATE);
            } else {
                try {
                    sp = ctx.getSharedPreferences(Config.PREFS, Context.MODE_WORLD_READABLE);
                } catch (SecurityException se) {
                    sp = ctx.getSharedPreferences(Config.PREFS, Context.MODE_PRIVATE);
                }
            }
            return sp.getBoolean(Config.K_EDGE_GLOW, Config.D_EDGE_GLOW);
        } catch (Throwable ignored) {
            return Config.D_EDGE_GLOW;
        }
    }

    static boolean isPowerSaveOrReduceMotion(Context ctx) {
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

    static boolean isDisplayAwakeAndInteractive(View v) {
        if (v == null) return false;
        try {
            PowerManager pm = (PowerManager) v.getContext().getSystemService(Context.POWER_SERVICE);
            if (pm != null && !pm.isInteractive()) return false;
        } catch (Throwable ignored) {}
        try {
            Display d = v.getDisplay();
            if (d != null && d.getState() != DISPLAY_STATE_ON) return false;
        } catch (Throwable ignored) {}
        return true;
    }

    static boolean isHostShown(View glowLayer) {
        if (glowLayer == null) return false;
        if (glowLayer.getParent() instanceof View) {
            View parent = (View) glowLayer.getParent();
            if (!parent.isShown()) return false;
            if (parent instanceof AiGlowButtonFrame) {
                View btn = ((AiGlowButtonFrame) parent).wrappedButton;
                if (btn != null && btn.getVisibility() != VISIBLE) return false;
            }
            return true;
        }
        return glowLayer.isShown();
    }

    /** Wraps an existing pill button in-place inside its parent ViewGroup. Idempotent. */
    static AiGlowButtonFrame wrap(View button, Style style) {
        return wrap(button, style, DEFAULT_GLOW_PAD_DP);
    }

    static AiGlowButtonFrame wrap(View button, Style style, float padDp) {
        if (button == null) return null;
        if (button.getParent() instanceof AiGlowButtonFrame) {
            AiGlowButtonFrame existing = (AiGlowButtonFrame) button.getParent();
            existing.setStyle(style);
            existing.syncWithButtonState();
            return existing;
        }
        if (!(button.getParent() instanceof ViewGroup)) return null;
        ViewGroup parent = (ViewGroup) button.getParent();
        int idx = parent.indexOfChild(button);
        if (idx < 0) return null;
        ViewGroup.LayoutParams origLp = button.getLayoutParams();
        int origWidth = origLp != null ? origLp.width : ViewGroup.LayoutParams.WRAP_CONTENT;

        parent.removeViewAt(idx);
        AiGlowButtonFrame frame = new AiGlowButtonFrame(button.getContext(), style, padDp);
        if (origLp != null) {
            if (origLp instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams mp = (ViewGroup.MarginLayoutParams) origLp;
                int shrink = Math.round(frame.padPx);
                if (mp.topMargin > 0) mp.topMargin = Math.max(0, mp.topMargin - shrink);
                if (mp.bottomMargin > 0) mp.bottomMargin = Math.max(0, mp.bottomMargin - shrink);
            }
            frame.setLayoutParams(origLp);
        }
        FrameLayout.LayoutParams childLp = new FrameLayout.LayoutParams(
                origWidth == ViewGroup.LayoutParams.MATCH_PARENT
                        ? ViewGroup.LayoutParams.MATCH_PARENT
                        : ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        frame.wrappedButton = button;
        frame.addView(button, childLp);
        parent.setClipChildren(false);
        parent.setClipToPadding(false);
        parent.addView(frame, idx);
        frame.syncWithButtonState();
        return frame;
    }

    void setStyle(Style nextStyle) {
        Style target = nextStyle == null ? Style.GEMINI : nextStyle;
        if (this.style == target && glowView != null) {
            refreshGlowEnabled();
            return;
        }
        this.style = target;
        if (glowView != null) {
            removeView(glowView);
            glowView = null;
        }
        mountGlowView();
    }

    Style getStyle() {
        return style;
    }

    void setWrappedButton(View button, FrameLayout.LayoutParams lp) {
        if (wrappedButton != null && wrappedButton.getParent() == this) {
            removeView(wrappedButton);
        }
        wrappedButton = button;
        if (button != null) {
            addView(button, lp != null ? lp : new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        }
        syncWithButtonState();
    }

    void syncWithButtonState() {
        if (wrappedButton != null) {
            int vis = wrappedButton.getVisibility();
            if (getVisibility() != vis) {
                setVisibility(vis);
            }
        }
        refreshGlowEnabled();
    }

    void refreshGlowEnabled() {
        boolean on = isEdgeGlowEnabled(getContext())
                && (wrappedButton == null || wrappedButton.getVisibility() == VISIBLE);
        if (glowView instanceof GlowLayer) {
            ((GlowLayer) glowView).setGlowEnabled(on);
        } else if (glowView != null) {
            glowView.setVisibility(on ? VISIBLE : INVISIBLE);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        try {
            if (getParent() instanceof ViewGroup) {
                ViewGroup p = (ViewGroup) getParent();
                p.setClipChildren(false);
                p.setClipToPadding(false);
            }
        } catch (Throwable ignored) {}
        refreshGlowEnabled();
    }

    private void mountGlowView() {
        Context ctx = getContext();
        View v = (style == Style.MUSIC)
                ? InAppButtonGlowProvider.createMusicGlowView(ctx, padPx)
                : new GeminiAuraGlowView(ctx, padPx);
        v.setClickable(false);
        v.setFocusable(false);
        v.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        int neg = -Math.round(padPx);
        lp.setMargins(neg, neg, neg, neg);
        glowView = v;
        addView(v, 0, lp);
        refreshGlowEnabled();
    }

    /**
     * Original AGSL Ask Gemini outer-aura view: soft, diffuse, luminous Gemini blue / icy cyan /
     * lavender-violet bloom radiating cleanly outside the wrapped stadium pill button.
     */
    static final class GeminiAuraGlowView extends View implements GlowLayer, Choreographer.FrameCallback {
        private static final long LOOP_MS = 4600L;
        private static final long MIN_FRAME_NS = 16_000_000L;

        private static final String GEMINI_AURA_AGSL =
                "uniform float2 iResolution;\n"
                + "uniform float iTime;\n"
                + "uniform float uPad;\n"
                + "float sdRoundBox(float2 p, float2 b, float r) {\n"
                + "    float2 q = abs(p) - b + float2(r, r);\n"
                + "    return length(max(q, float2(0.0, 0.0))) + min(max(q.x, q.y), 0.0) - r;\n"
                + "}\n"
                + "float3 geminiPalette(float t) {\n"
                + "    float u = fract(t) * 6.0;\n"
                + "    float i = floor(u);\n"
                + "    float f = smoothstep(0.0, 1.0, fract(u));\n"
                + "    float3 c0 = float3(0.259, 0.522, 0.957);\n" // #4285F4 Google Blue
                + "    float3 c1 = float3(0.400, 0.616, 0.965);\n" // #669DF6 Soft Sky
                + "    float3 c2 = float3(0.302, 0.859, 0.941);\n" // #4DDBF0 Icy Cyan
                + "    float3 c3 = float3(0.541, 0.706, 0.973);\n" // #8AB4F8 Pale Ice Blue
                + "    float3 c4 = float3(0.576, 0.471, 1.000);\n" // #9378FF Soft Lavender
                + "    float3 c5 = float3(0.718, 0.835, 1.000);\n" // #B7D5FF White-Blue Peak
                + "    float3 a = c0; float3 b = c1;\n"
                + "    if (i >= 1.0) { a = c1; b = c2; }\n"
                + "    if (i >= 2.0) { a = c2; b = c3; }\n"
                + "    if (i >= 3.0) { a = c3; b = c4; }\n"
                + "    if (i >= 4.0) { a = c4; b = c5; }\n"
                + "    if (i >= 5.0) { a = c5; b = c0; }\n"
                + "    return mix(a, b, f);\n"
                + "}\n"
                + "half4 main(float2 fragCoord) {\n"
                + "    float2 res = max(iResolution, float2(2.0, 2.0));\n"
                + "    float2 halfRes = res * 0.5;\n"
                + "    float2 p = fragCoord - halfRes;\n"
                + "    float pad = max(uPad, 2.0);\n"
                + "    float2 pillHalf = max(halfRes - float2(pad, pad), float2(4.0, 4.0));\n"
                + "    float pillR = min(pillHalf.x, pillHalf.y);\n"
                + "    float d = sdRoundBox(p, pillHalf, pillR);\n"
                + "    float angle = atan(p.y, p.x) / 6.2831853 + 0.5;\n"
                + "    float wave1 = 0.5 + 0.5 * sin((angle - iTime) * 6.2831853);\n"
                + "    float wave2 = 0.5 + 0.5 * sin((angle * 2.0 + iTime * 1.35) * 6.2831853);\n"
                + "    float breathe = 0.86 + 0.14 * sin(iTime * 6.2831853);\n"
                + "    float3 col = geminiPalette(angle - iTime * 0.85);\n"
                + "    float3 peak = float3(0.84, 0.93, 1.00);\n"
                + "    col = mix(col, peak, pow(wave1, 3.0) * 0.38);\n"
                + "    // Diffuse outer bloom peaking just outside the pill edge and fading smoothly to 0.\n"
                + "    float core = exp(-pow((d - pad * 0.08) / (pad * 0.34), 2.0));\n"
                + "    float aura = exp(-max(d, 0.0) / (pad * 0.42)) * smoothstep(-pad * 0.35, 0.5, d);\n"
                + "    float edgeFade = 1.0 - smoothstep(pad * 0.62, pad * 0.98, d);\n"
                + "    float intensity = (core * 0.85 + aura * (0.48 + 0.28 * wave2)) * edgeFade * breathe;\n"
                + "    float a = clamp(intensity * 0.92, 0.0, 1.0);\n"
                + "    return half4(half3(col * a), half(a));\n"
                + "}\n";

        private final float padPx;
        private final float density;
        private final Paint shaderPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint fallbackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF fallbackRect = new RectF();
        private final Matrix sweepMatrix = new Matrix();

        private RuntimeShader runtimeShader;
        private SweepGradient fallbackSweep;
        private boolean glowEnabled = true;
        private boolean running;
        private long startMs;
        private long lastFrameNs;
        private float phase = 0.18f;

        GeminiAuraGlowView(Context context, float padPx) {
            super(context);
            this.padPx = padPx;
            this.density = context.getResources().getDisplayMetrics().density;
            setForceDarkAllowed(false);
            setWillNotDraw(false);
            fallbackPaint.setStyle(Paint.Style.STROKE);

            if (Build.VERSION.SDK_INT >= 33) {
                try {
                    runtimeShader = new RuntimeShader(GEMINI_AURA_AGSL);
                    shaderPaint.setShader(runtimeShader);
                } catch (Throwable ignored) {
                    runtimeShader = null;
                }
            }
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    float blur = geminiBlurPx(density);
                    setRenderEffect(RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP));
                } catch (Throwable ignored) {}
            }
        }

        @Override
        public void setGlowEnabled(boolean enabled) {
            glowEnabled = enabled;
            syncState();
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            rebuildFallback(w, h);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            syncState();
        }

        @Override
        protected void onDetachedFromWindow() {
            stopLoop();
            super.onDetachedFromWindow();
        }

        @Override
        protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            syncState();
        }

        @Override
        protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            syncState();
        }

        @Override
        public void onVisibilityAggregated(boolean isVisible) {
            super.onVisibilityAggregated(isVisible);
            syncState();
        }

        private void rebuildFallback(int w, int h) {
            if (w <= 0 || h <= 0) {
                fallbackSweep = null;
                return;
            }
            int[] closed = new int[GEMINI_AURA_PALETTE.length + 1];
            System.arraycopy(GEMINI_AURA_PALETTE, 0, closed, 0, GEMINI_AURA_PALETTE.length);
            closed[GEMINI_AURA_PALETTE.length] = GEMINI_AURA_PALETTE[0];
            fallbackSweep = new SweepGradient(w * 0.5f, h * 0.5f, closed, null);
        }

        private void syncState() {
            boolean attached = isAttachedToWindow();
            boolean vis = isHostShown(this) && getWindowVisibility() == VISIBLE;
            boolean show = shouldShowGlow(glowEnabled, attached, vis);
            if (!show) {
                stopLoop();
                if (getVisibility() == VISIBLE) setVisibility(INVISIBLE);
                return;
            }
            if (getVisibility() != VISIBLE) setVisibility(VISIBLE);
            boolean awake = isDisplayAwakeAndInteractive(this);
            boolean pausedMotion = isPowerSaveOrReduceMotion(getContext());
            boolean animate = shouldAnimateGlow(glowEnabled, attached, vis, awake, awake, pausedMotion, pausedMotion);
            if (animate) {
                startLoop();
            } else {
                stopLoop();
                invalidate();
            }
        }

        private void startLoop() {
            if (running) return;
            running = true;
            startMs = SystemClock.uptimeMillis() - Math.round(phase * LOOP_MS);
            lastFrameNs = 0L;
            Choreographer.getInstance().postFrameCallback(this);
        }

        private void stopLoop() {
            if (!running) return;
            running = false;
            try { Choreographer.getInstance().removeFrameCallback(this); } catch (Throwable ignored) {}
        }

        @Override
        public void doFrame(long frameTimeNanos) {
            if (!running) return;
            if (!isAttachedToWindow() || !isHostShown(this) || getWindowVisibility() != VISIBLE
                    || !glowEnabled || !isDisplayAwakeAndInteractive(this)
                    || isPowerSaveOrReduceMotion(getContext())) {
                syncState();
                return;
            }
            if (lastFrameNs == 0L || frameTimeNanos - lastFrameNs >= MIN_FRAME_NS) {
                lastFrameNs = frameTimeNanos;
                long elapsed = SystemClock.uptimeMillis() - startMs;
                phase = (elapsed % LOOP_MS) / (float) LOOP_MS;
                invalidate();
            }
            if (running) Choreographer.getInstance().postFrameCallback(this);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (!glowEnabled) return;
            int w = getWidth();
            int h = getHeight();
            if (w <= 2 || h <= 2) return;
            if (Build.VERSION.SDK_INT >= 33 && runtimeShader != null) {
                try {
                    runtimeShader.setFloatUniform("iResolution", (float) w, (float) h);
                    runtimeShader.setFloatUniform("iTime", phase);
                    runtimeShader.setFloatUniform("uPad", Math.max(2f, padPx));
                    canvas.drawRect(0f, 0f, w, h, shaderPaint);
                    return;
                } catch (Throwable ignored) {
                    runtimeShader = null;
                }
            }
            if (fallbackSweep != null) {
                sweepMatrix.setRotate(phase * 360f, w * 0.5f, h * 0.5f);
                fallbackSweep.setLocalMatrix(sweepMatrix);
                fallbackPaint.setShader(fallbackSweep);
                float r = Math.max(4f, (h - 2f * padPx) * 0.5f);
                fallbackRect.set(padPx * 0.7f, padPx * 0.7f, w - padPx * 0.7f, h - padPx * 0.7f);
                fallbackPaint.setStrokeWidth(Math.max(3f * density, padPx * 0.55f));
                fallbackPaint.setAlpha(180);
                canvas.drawRoundRect(fallbackRect, r, r, fallbackPaint);
            }
        }
    }
}
