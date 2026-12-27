package uk.localresearch.oneuimodule2;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.hardware.SensorManager;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.Surface;
import android.widget.FrameLayout;

import androidx.activity.ComponentActivity;

import java.util.Calendar;
import java.util.TimeZone;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.Config(sdk = 35, application = Application.class,
        qualifiers = "w360dp-h800dp-notnight-mdpi")
public class DecemberSnowTest {
    private ActivityController<ComponentActivity> controller;

    private DecemberSnow view() {
        if (controller == null) controller = Robolectric.buildActivity(ComponentActivity.class).setup();
        ComponentActivity host = controller.get();
        return new DecemberSnow(host, new FrameLayout(host), new int[0]);
    }

    @After public void release() {
        if (controller != null) controller.pause().stop().destroy();
    }

    @Test public void saverCanSuppressFrameworkAnimationButNeverOverridesReducedMotion() {
        assertTrue(DecemberSnow.allowsMotion(1f, false, true));
        assertFalse(DecemberSnow.allowsMotion(1f, false, false));
        assertFalse(DecemberSnow.allowsMotion(0f, true, true));
        assertFalse(DecemberSnow.allowsMotion(0f, false, true));
        assertTrue(DecemberSnow.SAVER_FRAME_MS >= 34L && DecemberSnow.SAVER_FRAME_MS <= 41L);
        assertEquals(126, DecemberSnow.flakeCount(360, true));
        assertEquals(250, DecemberSnow.flakeCount(800, true));
    }

    @Test public void simulatedSaverRetainsAnInteractiveBankAndRespectsTheSystemScale() {
        DecemberSnow normal = view();
        ComponentActivity host = controller.get();
        SnowField field = SnowField.forActivity(host);
        normal.fitWindow(360, 800, Insets.NONE, 0);
        assertEquals(252, field.count);
        field.floor.clear();
        field.floor.deposit(.5f, 2f);
        float peak = field.floor.surface(.5f);
        Shadows.shadowOf(host.getSystemService(PowerManager.class)).setIsPowerSaveMode(true);
        Settings.Global.putFloat(host.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        assertTrue(DecemberSnow.motionAllowed(host));
        DecemberSnow reduced = view();
        reduced.fitWindow(360, 800, Insets.NONE, 0);
        assertEquals(126, field.count);
        assertEquals(peak, field.floor.surface(.5f), .001f);
        MotionEvent tap = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, 180f, 797f, 0);
        try { reduced.handleTouch(tap); } finally { tap.recycle(); }
        assertTrue(field.floor.surface(.5f) < peak);
        Settings.Global.putFloat(host.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 0f);
        assertFalse(DecemberSnow.motionAllowed(host));
    }

    @Test public void snowExpiresAtLocalJanuaryMidnight() {
        Calendar local = Calendar.getInstance(TimeZone.getTimeZone("Pacific/Auckland"));
        local.clear();
        local.set(2026, Calendar.DECEMBER, 31, 23, 59, 59);
        local.set(Calendar.MILLISECOND, 950);
        assertEquals(50L, DecemberSnow.seasonCheckDelay(local));
        local.add(Calendar.MILLISECOND, 50);
        assertEquals(0L, DecemberSnow.seasonCheckDelay(local));
        local.set(2027, Calendar.DECEMBER, 1, 0, 0, 0);
        assertEquals(60_000L, DecemberSnow.seasonCheckDelay(local));
    }

    @Test public void repeatResizesDoNotReseedOrMoveAFlakeRandomly() {
        DecemberSnow snow = view();
        snow.fitWindow(360, 800, Insets.NONE, 0);
        SnowField field = SnowField.forActivity(controller.get());
        assertEquals(252, field.count);
        field.px[0] = 90f;
        field.py[0] = 200f;
        field.floor.clear();
        field.floor.deposit(.5f, 1.2f);
        float peak = field.floor.surface(.5f);
        for (int i = 0; i < 8; i++) {
            snow.fitWindow(360, 799, Insets.NONE, 0);
            snow.fitWindow(360, 800, Insets.NONE, 0);
            snow.fitWindow(360, 800, Insets.NONE, 360);
        }
        assertEquals(peak, field.floor.surface(.5f), .001f);
        snow.fitWindow(0, 0, Insets.NONE, 0);
        controller.recreate();
        DecemberSnow inside = view();
        inside.fitWindow(750, 840, Insets.of(12, 10, 18, 30), 0);
        assertSame(field, SnowField.forActivity(controller.get()));
        assertEquals(500, field.count);
        assertEquals(192f, field.px[0], .01f);
        assertEquals(210f, field.py[0], .01f);
        assertEquals(peak, field.floor.surface(.5f), .001f);
        inside.fitWindow(360, 800, Insets.NONE, 0);
        assertEquals(peak, field.floor.surface(.5f), .001f);
        MotionEvent tap = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, 180f, 797f, 0);
        try { inside.handleTouch(tap); } finally { tap.recycle(); }
        assertTrue(field.floor.surface(.5f) < peak);
        field.floor.clear();
        inside.fitWindow(720, 360, Insets.NONE, 0);
        assertTrue(field.floor.isEmpty());
    }

    @Test public void tiltFollowsAllFourRotationsAndRejectsBadSamples() {
        float g = SensorManager.GRAVITY_EARTH;
        assertEquals(-1f, DecemberSnow.projectedTilt(g, 0, Surface.ROTATION_0), .001f);
        assertEquals(1f, DecemberSnow.projectedTilt(0, g, Surface.ROTATION_90), .001f);
        assertEquals(1f, DecemberSnow.projectedTilt(g, 0, Surface.ROTATION_180), .001f);
        assertEquals(-1f, DecemberSnow.projectedTilt(0, g, Surface.ROTATION_270), .001f);
        assertEquals(0f, DecemberSnow.projectedTilt(Float.NaN, 0, Surface.ROTATION_0), .001f);
        assertTrue(DecemberSnow.bankHeight(9, .5f) != DecemberSnow.bankHeight(9, .25f));
    }

    @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void settledPowderNeverPaintsALineAlongTheKeyboard() {
        DecemberSnow snow = view();
        Insets bars = Insets.of(0, 24, 0, 24);
        snow.fitWindow(360, 800, bars, 0);
        SnowField field = SnowField.forActivity(controller.get());
        for (int i = 1; i < 180; i++) field.floor.deposit(i / 180f, 3f);
        for (int i = 0; i < field.count; i++) field.py[i] = 100f;
        snow.fitWindow(0, 0, Insets.NONE, 0);
        snow.fitWindow(360, 800, bars, 0);
        Bitmap frame = Bitmap.createBitmap(360, 800, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(frame);
        snow.onDraw(canvas);
        assertNotEquals(0, frame.getPixel(180, 774));
        frame.eraseColor(0);
        snow.fitWindow(360, 800, bars, 320);
        snow.onDraw(canvas);
        for (int x = 0; x < 360; x++) {
            assertEquals(0, frame.getPixel(x, 479));
            assertEquals(0, frame.getPixel(x, 774));
        }
        assertEquals(776, field.bounds.bottom);
    }
}
