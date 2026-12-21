package uk.localresearch.oneuimodule2;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Now Brief style loading bar: a rounded grey bar with a soft light band sweeping across. */
final class ShimmerBarView extends View {
    private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Matrix m = new Matrix();
    private LinearGradient grad;
    private float phase;
    private ValueAnimator va;
    private final long delay;

    ShimmerBarView(Context c, long delayMs) {
        super(c);
        delay = delayMs;
        base.setColor(0x33FFFFFF);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        grad = new LinearGradient(0, 0, w * 0.45f, 0,
                new int[]{0x00FFFFFF, 0x4DFFFFFF, 0x4031AFFF, 0x00FFFFFF}, new float[]{0f, 0.45f, 0.6f, 1f}, Shader.TileMode.CLAMP);
        band.setShader(grad);
    }

    @Override public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        if (!visible || OneUiSparkleView.isReduceMotion(getContext())) {
            if (va != null) va.cancel();
            va = null;
            phase = -0.5f;
            invalidate();
            return;
        }
        if (va != null && va.isStarted()) return;
        va = ValueAnimator.ofFloat(-0.5f, 1.2f);
        va.setDuration(1300);
        va.setStartDelay(delay);
        va.setRepeatCount(ValueAnimator.INFINITE);
        va.setInterpolator(new LinearInterpolator());
        va.addUpdateListener(a -> { phase = (float) a.getAnimatedValue(); invalidate(); });
        va.start();
    }

    @Override protected void onDetachedFromWindow() {
        if (va != null) va.cancel();
        va = null;
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas c) {
        float rad = getHeight() / 2f;
        r.set(0, 0, getWidth(), getHeight());
        c.drawRoundRect(r, rad, rad, base);
        if (grad != null) {
            m.setTranslate(phase * getWidth(), 0);
            grad.setLocalMatrix(m);
            c.drawRoundRect(r, rad, rad, band);
        }
    }
}
