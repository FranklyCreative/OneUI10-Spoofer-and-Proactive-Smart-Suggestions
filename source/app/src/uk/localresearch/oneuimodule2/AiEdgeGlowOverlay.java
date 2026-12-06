package uk.localresearch.oneuimodule2;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.RuntimeShader;
import android.graphics.SweepGradient;
import android.os.Build;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Full-screen non-interactive Samsung Galaxy AI screen-edge aurora glow overlay.
 * Uses a single-pass premultiplied AGSL RuntimeShader on Android 13+ (API 33+)
 * and a 4-layer hardware-accelerated SweepGradient rounded-rect fallback on Android 11-12 (API 30-32).
 * Completely idle (View.GONE, zero CPU/GPU cost) when not pulsing or under Reduce Motion.
 */
final class AiEdgeGlowOverlay extends View {

    enum PulseKind {
        OPEN,
        SAVE,
        APPLY
    }

    private static final String GALAXY_AI_EDGE_AGSL =
            "uniform float2 resolution;\n"
            + "uniform float time;\n"
            + "uniform float intensity;\n"
            + "uniform float cornerRadius;\n"
            + "uniform float bloomWidth;\n"
            + "uniform float rimWidth;\n"
            + "uniform float isDark;\n"
            + "float sdRoundBox(float2 p, float2 b, float r) {\n"
            + "    float2 q = abs(p) - b + float2(r, r);\n"
            + "    return length(max(q, float2(0.0, 0.0))) + min(max(q.x, q.y), 0.0) - r;\n"
            + "}\n"
            + "half4 main(float2 fragCoord) {\n"
            + "    float2 res = max(resolution, float2(1.0, 1.0));\n"
            + "    float2 halfSize = res * 0.5;\n"
            + "    float2 p = fragCoord - halfSize;\n"
            + "    float d = sdRoundBox(p, halfSize, cornerRadius);\n"
            + "    if (d < -bloomWidth * 2.6) {\n"
            + "        return half4(0.0, 0.0, 0.0, 0.0);\n"
            + "    }\n"
            + "    float distIn = max(0.0, -d);\n"
            + "    float bloom = exp(-distIn / max(bloomWidth * 0.42, 1.0));\n"
            + "    float rim = 1.0 - smoothstep(0.0, max(rimWidth, 1.0), distIn);\n"
            + "    float2 uv = p / halfSize;\n"
            + "    float angle = atan(uv.y, uv.x);\n"
            + "    float wave = angle * 1.35 + time * 2.25 + sin(uv.x * 2.4 - time * 1.4) * 0.45 + cos(uv.y * 2.2 + time * 1.2) * 0.35;\n"
            + "    float w1 = 0.5 + 0.5 * sin(wave);\n"
            + "    float w2 = 0.5 + 0.5 * sin(wave + 2.094395);\n"
            + "    float w3 = 0.5 + 0.5 * sin(wave + 4.188790);\n"
            + "    half3 cobalt = half3(0.220, 0.478, 1.000);\n"
            + "    half3 sky    = half3(0.220, 0.741, 0.973);\n"
            + "    half3 aqua   = half3(0.176, 0.831, 0.749);\n"
            + "    half3 violet = half3(0.486, 0.361, 1.000);\n"
            + "    half3 ice    = half3(0.729, 0.902, 0.992);\n"
            + "    half3 cA = mix(cobalt, sky, half(w1));\n"
            + "    half3 cB = mix(aqua, violet, half(w2));\n"
            + "    half3 col = mix(cA, cB, half(w3 * 0.65 + 0.12));\n"
            + "    float crest = pow(max(0.0, 0.5 + 0.5 * cos(wave * 1.4 - time * 1.6)), 3.0);\n"
            + "    col = mix(col, ice, half(crest * (0.28 + rim * 0.35)));\n"
            + "    float bloomGain = mix(0.36, 0.48, isDark);\n"
            + "    float rimGain = mix(0.88, 0.96, isDark);\n"
            + "    float a = clamp((bloom * bloomGain + rim * rimGain) * intensity, 0.0, 1.0);\n"
            + "    return half4(col * half(a), half(a));\n"
            + "}\n";

    private static final int[] SWEEP_COLORS = {
            0xFF387AFF, 0xFF38BDF8, 0xFF2DD4BF, 0xFF7C5CFF, 0xFFBAE6FD, 0xFF387AFF
    };

    private final boolean dark;
    private final float cornerRadiusPx;
    private final float bloomWidthPx;
    private final float rimWidthPx;
    private final float[] fallbackWidthsPx;
    private final float[] fallbackAlphas;

    private final Paint shaderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fallbackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF fallbackRect = new RectF();
    private final Matrix sweepMatrix = new Matrix();

    private Object runtimeShaderObj; // android.graphics.RuntimeShader on API 33+
    private SweepGradient fallbackSweep;
    private ValueAnimator animator;
    private float phaseBase = 0f;
    private float currentPhase = 0f;
    private float currentIntensity = 0f;
    private float kindBoost = 1.0f;

    AiEdgeGlowOverlay(Context ctx, boolean dark) {
        super(ctx);
        this.dark = dark;
        float d = ctx.getResources().getDisplayMetrics().density;
        this.cornerRadiusPx = 34f * d;
        this.bloomWidthPx = 28f * d;
        this.rimWidthPx = 3.2f * d;
        this.fallbackWidthsPx = new float[]{32f * d, 20f * d, 10f * d, 3.2f * d};
        this.fallbackAlphas = dark
                ? new float[]{0.14f, 0.24f, 0.42f, 0.92f}
                : new float[]{0.11f, 0.20f, 0.36f, 0.85f};

        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setForceDarkAllowed(false);
        setVisibility(View.GONE);

        fallbackPaint.setStyle(Paint.Style.STROKE);

        if (Build.VERSION.SDK_INT >= 33) {
            try {
                runtimeShaderObj = new RuntimeShader(GALAXY_AI_EDGE_AGSL);
            } catch (Throwable ignored) {
                runtimeShaderObj = null;
            }
        }
    }

    /** Pure-Java pulse duration table (ms). */
    static long durationMs(PulseKind kind) {
        if (kind == null) return 1100L;
        switch (kind) {
            case OPEN: return 1550L;
            case APPLY: return 1850L;
            case SAVE:
            default:
                return 1100L;
        }
    }

    /**
     * Pure-Java luminous intensity envelope for progress in [0, 1].
     * Fast cubic rise to 1.0 on [0, 0.16], bright breathing crest on [0.16, 0.42],
     * and smooth cosine fade-out to 0.0 on [0.42, 1.0].
     */
    static float envelope(float progress) {
        if (progress <= 0f || progress >= 1f) return 0f;
        if (progress < 0.16f) {
            float t = progress / 0.16f;
            float inv = 1f - t;
            return 1f - inv * inv * inv;
        }
        if (progress < 0.42f) {
            float t = (progress - 0.16f) / 0.26f;
            return 1f - 0.06f * (float) Math.sin(t * Math.PI);
        }
        float t = (progress - 0.42f) / 0.58f;
        return 0.5f * (1f + (float) Math.cos(t * Math.PI));
    }

    void pulseIfEnabled(PulseKind kind, boolean enabled) {
        if (!enabled) {
            stopImmediately();
            return;
        }
        pulse(kind);
    }

    void pulse(PulseKind kind) {
        if (OneUiSparkleView.isReduceMotion(getContext())) return;
        PulseKind effective = kind == null ? PulseKind.SAVE : kind;
        long dur = durationMs(effective);
        kindBoost = effective == PulseKind.APPLY ? 1.15f : (effective == PulseKind.OPEN ? 1.05f : 0.95f);
        phaseBase = currentPhase;

        if (animator != null) {
            animator.cancel();
        }
        setVisibility(View.VISIBLE);
        final float sweepSpan = effective == PulseKind.APPLY ? 5.6f : (effective == PulseKind.OPEN ? 4.4f : 3.6f);
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(dur);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            float p = (Float) a.getAnimatedValue();
            currentPhase = phaseBase + p * sweepSpan;
            currentIntensity = Math.min(1f, envelope(p) * kindBoost);
            invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled = false;
            @Override
            public void onAnimationCancel(Animator animation) {
                cancelled = true;
            }
            @Override
            public void onAnimationEnd(Animator animation) {
                if (!cancelled) {
                    currentIntensity = 0f;
                    setVisibility(View.GONE);
                }
            }
        });
        animator.start();
    }

    private void stopImmediately() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        currentIntensity = 0f;
        setVisibility(View.GONE);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) {
            fallbackSweep = new SweepGradient(w * 0.5f, h * 0.5f, SWEEP_COLORS, null);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stopImmediately();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != View.VISIBLE) {
            stopImmediately();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (currentIntensity <= 0.002f) return;
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        if (Build.VERSION.SDK_INT >= 33 && runtimeShaderObj instanceof RuntimeShader) {
            try {
                RuntimeShader shader = (RuntimeShader) runtimeShaderObj;
                shader.setFloatUniform("resolution", (float) w, (float) h);
                shader.setFloatUniform("time", currentPhase);
                shader.setFloatUniform("intensity", currentIntensity);
                shader.setFloatUniform("cornerRadius", cornerRadiusPx);
                shader.setFloatUniform("bloomWidth", bloomWidthPx);
                shader.setFloatUniform("rimWidth", rimWidthPx);
                shader.setFloatUniform("isDark", dark ? 1.0f : 0.0f);
                shaderPaint.setShader(shader);
                canvas.drawRect(0f, 0f, (float) w, (float) h, shaderPaint);
                return;
            } catch (Throwable ignored) {
                runtimeShaderObj = null;
            }
        }

        if (fallbackSweep != null) {
            float deg = (float) (currentPhase * 57.29578);
            sweepMatrix.setRotate(deg, w * 0.5f, h * 0.5f);
            fallbackSweep.setLocalMatrix(sweepMatrix);
            fallbackPaint.setShader(fallbackSweep);
            for (int i = 0; i < fallbackWidthsPx.length; i++) {
                float sw = fallbackWidthsPx[i];
                float half = sw * 0.5f;
                fallbackRect.set(half, half, w - half, h - half);
                fallbackPaint.setStrokeWidth(sw);
                int alpha = Math.max(0, Math.min(255, Math.round(fallbackAlphas[i] * currentIntensity * 255f)));
                fallbackPaint.setAlpha(alpha);
                canvas.drawRoundRect(fallbackRect, cornerRadiusPx, cornerRadiusPx, fallbackPaint);
            }
        }
    }
}
