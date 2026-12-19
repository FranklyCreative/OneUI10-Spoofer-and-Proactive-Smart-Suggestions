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
import android.view.RoundedCorner;
import android.view.View;
import android.view.WindowInsets;
import android.view.animation.LinearInterpolator;

/**
 * Full-screen non-interactive Samsung Galaxy AI screen-edge aurora glow overlay.
 * Queries physical display corner radii via WindowInsets.getRoundedCorner (API 31+, fallback 34dp)
 * so the outer specular filament and breathing halo hug the real device bezel tightly.
 * Synchronizes delicate twinkling sparkles along travelling aurora crests (extracted One UI 9.5
 * sprites in full flavor; pure-Canvas procedural 4-point sparkles in play flavor).
 * Completely idle (View.GONE, zero CPU/GPU cost) when not pulsing or under Reduce Motion.
 */
final class AiEdgeGlowOverlay extends View {

    enum PulseKind {
        OPEN,
        SETUP,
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
            + "    float r = clamp(cornerRadius, 0.0, min(halfSize.x, halfSize.y) - 1.0);\n"
            + "    float d = sdRoundBox(p, halfSize, r);\n"
            + "    if (d < -bloomWidth * 2.8) {\n"
            + "        return half4(0.0, 0.0, 0.0, 0.0);\n"
            + "    }\n"
            + "    float distIn = max(0.0, -d);\n"
            + "    float2 uv = p / halfSize;\n"
            + "    float angle = atan(uv.y, uv.x);\n"
            + "    float harmonic1 = angle * 1.25 + time * 1.95 + sin(uv.x * 2.1 - time * 1.15) * 0.42;\n"
            + "    float harmonic2 = angle * 2.0 - time * 1.85 + cos(uv.y * 2.4 + time * 1.05) * 0.38;\n"
            + "    float harmonic3 = angle * 3.0 + time * 1.35;\n"
            + "    float pocket = pow(clamp(0.5 + 0.5 * cos(harmonic2 + sin(harmonic3) * 0.32), 0.0, 1.0), 2.1);\n"
            + "    float edgeBreath = 0.78 + 0.22 * (0.5 + 0.5 * sin(uv.y * 2.0 - time * 1.1) * cos(uv.x * 1.8 + time * 0.85));\n"
            + "    float localBloomW = bloomWidth * (0.82 + 0.34 * pocket);\n"
            + "    float softFade = 1.0 - smoothstep(localBloomW * 0.25, bloomWidth * 2.65, distIn);\n"
            + "    float bloom = exp(-distIn / max(localBloomW * 0.36, 1.0)) * softFade * (0.68 + 0.48 * pocket) * edgeBreath;\n"
            + "    float rim = (1.0 - smoothstep(0.0, max(rimWidth, 1.0), distIn)) * (0.72 + 0.28 * pocket);\n"
            + "    float w1 = 0.5 + 0.5 * sin(harmonic1);\n"
            + "    float w2 = 0.5 + 0.5 * sin(harmonic1 + 2.094395);\n"
            + "    float w3 = 0.5 + 0.5 * sin(harmonic1 + 4.188790);\n"
            + "    half3 cobalt = half3(0.215, 0.485, 1.000);\n"
            + "    half3 sky    = half3(0.220, 0.745, 0.980);\n"
            + "    half3 aqua   = half3(0.165, 0.845, 0.765);\n"
            + "    half3 violet = half3(0.490, 0.375, 1.000);\n"
            + "    half3 pearl  = half3(0.845, 0.945, 1.000);\n"
            + "    half3 cA = mix(cobalt, sky, half(w1));\n"
            + "    half3 cB = mix(aqua, violet, half(w2));\n"
            + "    half3 col = mix(cA, cB, half(w3 * 0.62 + 0.14));\n"
            + "    float highlight = pocket * (0.24 + rim * 0.42) + rim * mix(0.26, 0.16, isDark);\n"
            + "    col = mix(col, pearl, half(clamp(highlight, 0.0, 0.78)));\n"
            + "    float bloomGain = mix(0.27, 0.42, isDark);\n"
            + "    float rimGain = mix(0.78, 0.92, isDark);\n"
            + "    float a = clamp((bloom * bloomGain + rim * rimGain) * intensity, 0.0, 1.0);\n"
            + "    return half4(col * half(a), half(a));\n"
            + "}\n";

    private static final int[] SWEEP_COLORS = {
            0xFF377BFF, 0xFF38BEFA, 0xFF2AD7C3, 0xFF7D5FFF, 0xFFD7F1FF, 0xFF377BFF
    };

    private final boolean dark;
    private final float density;
    private final float fallbackCornerRadiusPx;
    private float cornerRadiusPx;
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
        this.density = ctx.getResources().getDisplayMetrics().density;
        this.fallbackCornerRadiusPx = 34f * density;
        this.cornerRadiusPx = fallbackCornerRadiusPx;
        this.bloomWidthPx = 24f * density;
        this.rimWidthPx = 1.8f * density;
        this.fallbackWidthsPx = new float[]{24f * density, 14f * density, 6.5f * density, 1.8f * density};
        this.fallbackAlphas = dark
                ? new float[]{0.12f, 0.22f, 0.38f, 0.90f}
                : new float[]{0.08f, 0.15f, 0.28f, 0.78f};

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

    private void updateDisplayCornerRadius(WindowInsets insets) {
        if (Build.VERSION.SDK_INT < 31 || insets == null) return;
        try {
            int r = 0;
            RoundedCorner tl = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT);
            if (tl != null && tl.getRadius() > 0) {
                r = tl.getRadius();
            } else {
                int[] positions = {
                        RoundedCorner.POSITION_TOP_RIGHT,
                        RoundedCorner.POSITION_BOTTOM_LEFT,
                        RoundedCorner.POSITION_BOTTOM_RIGHT
                };
                for (int pos : positions) {
                    RoundedCorner rc = insets.getRoundedCorner(pos);
                    if (rc != null && rc.getRadius() > 0) {
                        r = rc.getRadius();
                        break;
                    }
                }
            }
            cornerRadiusPx = r > 0 ? (float) r : fallbackCornerRadiusPx;
        } catch (Throwable ignored) {
            cornerRadiusPx = fallbackCornerRadiusPx;
        }
    }

    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        updateDisplayCornerRadius(insets);
        return super.onApplyWindowInsets(insets);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (Build.VERSION.SDK_INT >= 31) {
            updateDisplayCornerRadius(getRootWindowInsets());
        }
    }

    /** Pure-Java pulse duration table (ms), restrained One UI 9.5 choreography. */
    static long durationMs(PulseKind kind) {
        if (kind == null) return 1350L;
        switch (kind) {
            case OPEN: return 1500L;
            case SETUP: return 1350L;
            case APPLY: return 1950L;
            case SAVE:
            default:
                return 1350L;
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
        kindBoost = effective == PulseKind.APPLY ? 1.08f : (effective == PulseKind.OPEN ? 1.0f : 0.92f);
        phaseBase = currentPhase;

        if (Build.VERSION.SDK_INT >= 31) {
            updateDisplayCornerRadius(getRootWindowInsets());
        }

        if (animator != null) {
            animator.cancel();
        }
        setVisibility(View.VISIBLE);
        final float sweepSpan = effective == PulseKind.APPLY ? 4.6f : (effective == PulseKind.OPEN ? 3.8f : 3.2f);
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
        if (Build.VERSION.SDK_INT >= 31) {
            updateDisplayCornerRadius(getRootWindowInsets());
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

        boolean drewShader = false;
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
                drewShader = true;
            } catch (Throwable ignored) {
                runtimeShaderObj = null;
            }
        }

        if (!drewShader && fallbackSweep != null) {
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

        // Synchronized twinkling sparkles riding the travelling aurora crests along the outer edge
        SparkleFlavor.drawEdgeSparkles(
                canvas, getContext(), w, h, cornerRadiusPx, currentPhase, currentIntensity, dark, density);
    }
}
