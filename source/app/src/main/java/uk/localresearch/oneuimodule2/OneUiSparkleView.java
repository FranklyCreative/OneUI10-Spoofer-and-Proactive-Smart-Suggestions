package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.provider.Settings;
import android.view.View;
import android.widget.ImageView;

/**
 * Displays the Galaxy AI sparkle indicator.
 * In full flavor, delegates to SparkleFlavor for the extracted 45-frame One UI 9.5 sparkle animation;
 * in play flavor, delegates to SparkleFlavor for pure-Canvas procedural 4-point sparkles.
 * Honors Android Reduce Motion and pauses when detached.
 */
final class OneUiSparkleView extends ImageView {

    enum Mode {
        FULL_COLOR,
        WHITE_ON_GRADIENT
    }

    private Mode mode = Mode.FULL_COLOR;
    private boolean animateEnabled = true;

    OneUiSparkleView(Context ctx, Mode mode) {
        super(ctx);
        this.mode = mode == null ? Mode.FULL_COLOR : mode;
        setScaleType(ScaleType.FIT_CENTER);
        setForceDarkAllowed(false);
        bindDrawable();
    }

    void setAnimateEnabled(boolean enabled) {
        this.animateEnabled = enabled;
        syncAnimation();
    }

    private void bindDrawable() {
        SparkleFlavor.bindSparkleView(this, mode, isReduceMotion(getContext()));
        syncAnimation();
    }

    private void syncAnimation() {
        Drawable d = getDrawable();
        if (!(d instanceof Animatable)) return;
        Animatable anim = (Animatable) d;
        boolean shouldRun = animateEnabled && isAttachedToWindow()
                && getWindowVisibility() == View.VISIBLE && !isReduceMotion(getContext());
        if (shouldRun) {
            if (!anim.isRunning()) {
                post(() -> {
                    if (isAttachedToWindow() && getWindowVisibility() == View.VISIBLE && !anim.isRunning()) {
                        anim.start();
                    }
                });
            }
        } else {
            if (anim.isRunning()) anim.stop();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        syncAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        Drawable d = getDrawable();
        if (d instanceof Animatable) {
            ((Animatable) d).stop();
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        syncAnimation();
    }

    static boolean isReduceMotion(Context ctx) {
        try {
            return Settings.Global.getFloat(
                    ctx.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f) == 0f;
        } catch (Throwable t) {
            return false;
        }
    }
}
