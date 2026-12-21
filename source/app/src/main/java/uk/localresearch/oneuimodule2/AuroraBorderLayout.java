package uk.localresearch.oneuimodule2;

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
import android.widget.FrameLayout;

/**
 * Pure-Java Android FrameLayout port of ScreenRig's One UI 9.5 Twidget ocean-wave aurora border.
 * Uses AGSL RuntimeShader on Android 13+ (API 33+) and SweepGradient fallback on Android 11-12.
 * Completely idle (zero CPU/GPU work) when inactive or under Reduce Motion.
 */
final class AuroraBorderLayout extends FrameLayout {

    private static final String TWIDGET_AURORA_AGSL =
            "uniform float2 resolution;\n"
            + "uniform float time;\n"
            + "uniform float intensity;\n"
            + "half4 main(float2 fragCoord) {\n"
            + "    float2 res = max(resolution, float2(1.0, 1.0));\n"
            + "    float2 uv = (fragCoord / res) * 2.0 - 1.0;\n"
            + "    float angle = atan(uv.y, uv.x);\n"
            + "    float phase = angle + time * 0.85 + sin(uv.x * 1.8 - time * 0.55) * 0.32 + cos(uv.y * 1.8 + time * 0.45) * 0.24;\n"
            + "    float w1 = 0.5 + 0.5 * sin(phase);\n"
            + "    float w2 = 0.5 + 0.5 * sin(phase + 2.094395);\n"
            + "    float w3 = 0.5 + 0.5 * sin(phase + 4.188790);\n"
            + "    half3 seslBlue = half3(0.220, 0.478, 1.000);\n"
            + "    half3 calmSky  = half3(0.220, 0.741, 0.973);\n"
            + "    half3 softAqua = half3(0.176, 0.831, 0.749);\n"
            + "    half3 iceCrest = half3(0.729, 0.902, 0.992);\n"
            + "    half3 mixA = mix(seslBlue, calmSky, half(w1));\n"
            + "    half3 mixB = mix(softAqua, iceCrest, half(w2 * 0.55));\n"
            + "    half3 col = mix(mixA, mixB, half(w3 * 0.62 + 0.14));\n"
            + "    float crest = pow(max(0.0, 0.5 + 0.5 * cos(phase * 1.2 - time * 0.65)), 3.0);\n"
            + "    col = clamp(col + half3(0.12, 0.18, 0.22) * half(crest), 0.0, 1.0);\n"
            + "    float a = clamp(intensity, 0.0, 1.0);\n"
            + "    return half4(col * half(a), half(a));\n"
            + "}\n";

    private static final int[] SWEEP_COLORS = {
            0xFF387AFF, 0xFF38BDF8, 0xFF2DD4BF, 0xFFBAE6FD, 0xFF387AFF
    };

    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rimRect = new RectF();
    private final RectF glowRect = new RectF();
    private final Matrix sweepMatrix = new Matrix();

    private final float cornerRadiusPx;
    private final float borderWidthPx;
    private Object runtimeShaderObj; // android.graphics.RuntimeShader on API 33+
    private SweepGradient fallbackSweep;
    private ValueAnimator animator;
    private float phaseRad = 0f;
    private boolean active = false;

    AuroraBorderLayout(Context ctx, float cornerRadiusDp, float borderWidthDp) {
        super(ctx);
        float d = ctx.getResources().getDisplayMetrics().density;
        this.cornerRadiusPx = cornerRadiusDp * d;
        this.borderWidthPx = borderWidthDp * d;
        setWillNotDraw(false);
        setForceDarkAllowed(false);

        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(borderWidthPx);
        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeWidth(borderWidthPx * 2.4f);

        if (Build.VERSION.SDK_INT >= 33) {
            try {
                runtimeShaderObj = new RuntimeShader(TWIDGET_AURORA_AGSL);
            } catch (Throwable ignored) {
                runtimeShaderObj = null;
            }
        }
    }

    void setAuroraActive(boolean active) {
        if (this.active == active) return;
        this.active = active;
        syncAnimator();
        invalidate();
    }

    private boolean reduced;

    private void syncAnimator() {
        reduced = OneUiSparkleView.isReduceMotion(getContext());
        boolean shouldRun = active && isAttachedToWindow() && isShown()
                && getWindowVisibility() == View.VISIBLE && !reduced;
        if (shouldRun) {
            if (animator == null) {
                animator = ValueAnimator.ofFloat(0f, (float) (2.0 * Math.PI));
                animator.setDuration(4200L);
                animator.setRepeatCount(ValueAnimator.INFINITE);
                animator.setInterpolator(new LinearInterpolator());
                animator.addUpdateListener(a -> {
                    phaseRad = (Float) a.getAnimatedValue();
                    invalidate();
                });
            }
            if (!animator.isRunning()) animator.start();
        } else {
            if (animator != null && animator.isRunning()) animator.cancel();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) {
            fallbackSweep = new SweepGradient(w / 2f, h / 2f, SWEEP_COLORS, null);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        syncAnimator();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        if (visible) syncAnimator();
        else if (animator != null) animator.cancel();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (!active) return;
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float halfRim = borderWidthPx / 2f;
        rimRect.set(halfRim, halfRim, w - halfRim, h - halfRim);

        if (reduced) {
            rimPaint.setShader(null);
            rimPaint.setColor(0xD8387AFF);
            canvas.drawRoundRect(rimRect, cornerRadiusPx, cornerRadiusPx, rimPaint);
            return;
        }

        float halfGlow = glowPaint.getStrokeWidth() / 2f;
        glowRect.set(halfGlow, halfGlow, w - halfGlow, h - halfGlow);

        if (Build.VERSION.SDK_INT >= 33 && runtimeShaderObj instanceof RuntimeShader) {
            try {
                RuntimeShader shader = (RuntimeShader) runtimeShaderObj;
                shader.setFloatUniform("resolution", (float) w, (float) h);
                shader.setFloatUniform("time", phaseRad);

                shader.setFloatUniform("intensity", 0.22f);
                glowPaint.setShader(shader);
                canvas.drawRoundRect(glowRect, cornerRadiusPx, cornerRadiusPx, glowPaint);

                shader.setFloatUniform("intensity", 0.85f);
                rimPaint.setShader(shader);
                canvas.drawRoundRect(rimRect, cornerRadiusPx, cornerRadiusPx, rimPaint);
                return;
            } catch (Throwable ignored) {
                runtimeShaderObj = null;
            }
        }

        if (fallbackSweep != null) {
            float deg = (float) (phaseRad * 180.0 / Math.PI);
            sweepMatrix.setRotate(deg, w / 2f, h / 2f);
            fallbackSweep.setLocalMatrix(sweepMatrix);

            glowPaint.setShader(fallbackSweep);
            glowPaint.setAlpha(60);
            canvas.drawRoundRect(glowRect, cornerRadiusPx, cornerRadiusPx, glowPaint);

            rimPaint.setShader(fallbackSweep);
            rimPaint.setAlpha(215);
            canvas.drawRoundRect(rimRect, cornerRadiusPx, cornerRadiusPx, rimPaint);
        }
    }
}
