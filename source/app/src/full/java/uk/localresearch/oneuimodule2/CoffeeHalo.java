package uk.localresearch.oneuimodule2;

import android.animation.ValueAnimator;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;

final class CoffeeHalo extends Drawable implements View.OnAttachStateChangeListener,
        SharedPreferences.OnSharedPreferenceChangeListener, DefaultLifecycleObserver {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final SettingsActivity owner;
    private final View button;
    private final ValueAnimator glow = ValueAnimator.ofFloat(.06f, .99f, .06f);
    private int opacity = 255;
    CoffeeHalo(SettingsActivity owner, View button) {
        this.owner = owner;
        this.button = button;
        glow.setDuration(3800);
        glow.setRepeatCount(ValueAnimator.INFINITE);
        glow.addUpdateListener(a -> invalidateSelf());
        button.addOnAttachStateChangeListener(this);
    }
    @Override public void onViewAttachedToWindow(View v) {
        DecemberSnow.preferences(owner).registerOnSharedPreferenceChangeListener(this);
        owner.getLifecycle().addObserver(this);
        update();
    }
    @Override public void onViewDetachedFromWindow(View v) {
        DecemberSnow.preferences(owner).unregisterOnSharedPreferenceChangeListener(this);
        owner.getLifecycle().removeObserver(this);
        glow.cancel();
    }
    @Override public void onResume(LifecycleOwner o) { update(); }
    @Override public void onPause(LifecycleOwner o) { glow.cancel(); invalidateSelf(); }
    @Override public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        if (key == null || key.equals("coffee_glow")) update();
    }
    private void update() {
        boolean play = owner.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)
                && button.isAttachedToWindow() && DecemberSnow.preferences(owner).getBoolean("coffee_glow", true)
                && !OneUiSparkleView.isReduceMotion(owner);
        if (play && !glow.isStarted()) glow.start();
        if (!play) glow.cancel();
        invalidateSelf();
    }
    @Override protected void onBoundsChange(Rect r) {
        float radius = Math.min(r.width(), r.height()) * .5f;
        if (radius > 0) paint.setShader(new RadialGradient(r.exactCenterX(), r.exactCenterY(), radius,
            new int[]{0xffffdf1a,0xffffd51b,0xb8ffbd04,0x00ffb808},
            new float[]{0f,.68f,.79f,1f},Shader.TileMode.CLAMP));
    }
    @Override public void draw(Canvas canvas) {
        if (!glow.isStarted() || paint.getShader() == null) return;
        Rect r = getBounds();
        paint.setAlpha(Math.round(opacity * (Float)glow.getAnimatedValue()));
        canvas.drawCircle(r.exactCenterX(), r.exactCenterY(), Math.min(r.width(),r.height()) * .5f, paint);
    }
    @Override public void setAlpha(int a) { opacity = a; invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); invalidateSelf(); }
    @Override public int getOpacity() {return PixelFormat.TRANSLUCENT;}
}
