package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.animation.ValueAnimator;
import android.os.PowerManager;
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

    private final Mode mode;
    private boolean animateEnabled = true;
    private boolean reduced;
    private boolean played;
    private boolean scheduled;
    private final Runnable finishAccent = () -> {
        played = true;
        stopAccent();
    };

    OneUiSparkleView(Context ctx, Mode mode) {
        super(ctx);
        this.mode = mode == null ? Mode.FULL_COLOR : mode;
        setScaleType(ScaleType.FIT_CENTER);
        setForceDarkAllowed(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        reduced = isReduceMotion(ctx);
        SparkleFlavor.bindSparkleView(this, this.mode, reduced);
    }

    void setAnimateEnabled(boolean enabled) {
        if (animateEnabled == enabled) return;
        animateEnabled = enabled;
        played = false;
        syncAnimation();
    }

    private void stopAccent() {
        removeCallbacks(finishAccent);
        scheduled = false;
        Drawable d = getDrawable();
        if (d instanceof Animatable) ((Animatable) d).stop();
    }

    private void syncAnimation() {
        if (!isAttachedToWindow() || !isShown() || getWindowVisibility() != View.VISIBLE) {
            stopAccent();
            return;
        }
        boolean nowReduced = isReduceMotion(getContext());
        if (reduced != nowReduced) {
            stopAccent();
            reduced = nowReduced;
            SparkleFlavor.bindSparkleView(this, mode, reduced);
        }
        if (!animateEnabled || reduced || played) {
            stopAccent();
            return;
        }
        Drawable d = getDrawable();
        if (d instanceof Animatable && !scheduled) {
            // Two passes on entry. Only an actual generation task needs a continuous glow.
            ((Animatable) d).start();
            scheduled = postDelayed(finishAccent, 4500L);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        syncAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAccent();
        super.onDetachedFromWindow();
    }

    @Override
    public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        if (visible) syncAnimation();
        else stopAccent();
    }

    static boolean isReduceMotion(Context ctx) {
        try {
            PowerManager pm = ctx.getSystemService(PowerManager.class);
            if (!ValueAnimator.areAnimatorsEnabled() || (pm != null && pm.isPowerSaveMode())) return true;
            return Settings.Global.getFloat(
                    ctx.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f) == 0f;
        } catch (Throwable t) {
            return false;
        }
    }
}
