package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.AnimationDrawable;
import android.graphics.drawable.Drawable;
import android.provider.Settings;
import android.view.View;
import android.widget.ImageView;

/**
 * Displays the extracted 45-frame One UI 9.5 Galaxy AI sparkle animation (R.drawable.sparkle_anim).
 * Supports full-color mode (blue-to-mint One UI 9.5 stars) and crisp white-on-gradient mode
 * (for inside the Galaxy AI blue-to-teal squircle). Honors Android Reduce Motion and pauses when detached.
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
        if (isReduceMotion(getContext())) {
            setImageResource(R.drawable.sparkle_f00);
        } else {
            setImageResource(R.drawable.sparkle_anim);
        }
        if (mode == Mode.WHITE_ON_GRADIENT) {
            setColorFilter(new PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN));
        } else {
            clearColorFilter();
        }
        syncAnimation();
    }

    private void syncAnimation() {
        Drawable d = getDrawable();
        if (!(d instanceof AnimationDrawable)) return;
        AnimationDrawable ad = (AnimationDrawable) d;
        boolean shouldRun = animateEnabled && isAttachedToWindow()
                && getWindowVisibility() == View.VISIBLE && !isReduceMotion(getContext());
        if (shouldRun) {
            if (!ad.isRunning()) {
                post(() -> {
                    if (isAttachedToWindow() && getWindowVisibility() == View.VISIBLE && !ad.isRunning()) {
                        ad.start();
                    }
                });
            }
        } else {
            if (ad.isRunning()) ad.stop();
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
        if (d instanceof AnimationDrawable) {
            ((AnimationDrawable) d).stop();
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
