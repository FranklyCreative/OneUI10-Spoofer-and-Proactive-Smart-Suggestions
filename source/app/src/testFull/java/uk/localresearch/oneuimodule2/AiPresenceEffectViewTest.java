package uk.localresearch.oneuimodule2;

import static org.junit.Assert.*;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.Choreographer;
import android.view.View;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 35, application = Application.class)
public class AiPresenceEffectViewTest {
    private static int[] colors(AiPresenceEffectView view) {
        return ReflectionHelpers.getField(view, "activePalette");
    }

    @Test public void framesReuseColorsButNewAccentPresetAndBoundsRefreshThePaints() {
        AiPresenceEffectView view = new AiPresenceEffectView(RuntimeEnvironment.getApplication());
        view.setPreset(AiPresenceEffectView.Preset.GOOGLE_HEADLINE);
        view.layout(0, 0, 300, 90);
        Bitmap bitmap = Bitmap.createBitmap(360, 90, Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas = new Canvas(bitmap);
            int[] original = colors(view);
            Object sweep = ReflectionHelpers.getField(view, "fallbackSweep");
            assertNotNull(sweep);
            view.draw(canvas);
            view.draw(canvas);
            view.setDynamicAccent(0);
            assertSame(original, colors(view));
            assertSame(sweep, ReflectionHelpers.getField(view, "fallbackSweep"));
            view.layout(0, 0, 360, 90);
            assertSame(original, colors(view));
            assertNotSame(sweep, ReflectionHelpers.getField(view, "fallbackSweep"));
            view.setDynamicAccent(0xff884411);
            assertNotSame(original, colors(view));
            assertEquals(0xff884411, colors(view)[5]);
            view.setPreset(AiPresenceEffectView.Preset.NOWBAR);
            int[] fixed = colors(view);
            assertArrayEquals(AiPresenceEffectView.NOWBAR_PALETTE, fixed);
            view.setDynamicAccent(0xff55aa11);
            assertSame(fixed, colors(view));
            view.setPreset(AiPresenceEffectView.Preset.GOOGLE_HEADLINE);
            assertEquals(0xff55aa11, colors(view)[5]);
            view.setPreset(AiPresenceEffectView.Preset.OFF);
            assertNull(colors(view));
            assertNull(ReflectionHelpers.getField(view, "fallbackSweep"));
        } finally {
            bitmap.recycle();
        }
    }

    private static void durationScale(float scale) {
        ReflectionHelpers.callStaticMethod(ValueAnimator.class, "setDurationScale",
                ReflectionHelpers.ClassParameter.from(float.class, scale));
    }

    private static boolean running(AiPresenceEffectView view) {
        return ReflectionHelpers.getField(view, "choreographerRunning");
    }

    @Test public void liveLoopStopsWhenMotionIsDisabledEvenBetweenDraws() {
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        float saved = ValueAnimator.getDurationScale();
        try (var host = Robolectric.buildActivity(Activity.class).setup().visible()) {
            durationScale(1f);
            AiPresenceEffectView view = new AiPresenceEffectView(host.get());
            view.setPreset(AiPresenceEffectView.Preset.NUDGE);
            host.get().setContentView(view);
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(40, TimeUnit.MILLISECONDS);
            assertTrue(running(view));
            durationScale(0f);
            Choreographer.FrameCallback callback = ReflectionHelpers.getField(view, "frameCallback");
            callback.doFrame(System.nanoTime());
            assertFalse(running(view));
            assertEquals(.22f, (Float) ReflectionHelpers.getField(view, "phase"), .001f);
            view.setStillPreview(true);
            durationScale(1f);
            view.onWindowFocusChanged(true);
            assertFalse("Local pause takes precedence", running(view));
            view.setStillPreview(false);
            assertTrue(running(view));
            view.setVisibility(View.GONE);
            assertFalse(running(view));
        } finally {
            durationScale(saved);
        }
    }
}
