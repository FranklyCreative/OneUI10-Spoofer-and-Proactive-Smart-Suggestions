package uk.localresearch.oneuimodule2;

import static org.junit.Assert.*;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.os.PowerManager;
import android.view.ViewGroup;
import android.view.MotionEvent;
import android.view.View;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowChoreographer;

@Config(sdk=35, application=Application.class, qualifiers="w384dp-h824dp-mdpi")
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NewYearFireworksTest {
    private static Clock holiday() {
        return Clock.fixed(Instant.parse("2027-01-01T01:00:00Z"), ZoneOffset.UTC);
    }

    @Test public void sevenLocalDatesAndNoAnnualReplay() {
        LocalDate first = LocalDate.of(2026, 12, 31);
        for (int day = -2; day <= 9; day++) {
            assertEquals(day >= 0 && day < 7, NewYearFireworks.inWeek(first.plusDays(day)));
        }
        Instant end = Instant.parse("2027-01-07T00:30:00Z");
        assertFalse(NewYearFireworks.inWeek(end.atZone(ZoneOffset.UTC).toLocalDate()));
        assertTrue(NewYearFireworks.inWeek(end.atZone(ZoneId.of("America/New_York")).toLocalDate()));
        assertFalse(NewYearFireworks.inWeek(first.plusYears(1)));
        assertFalse(NewYearFireworks.inWeek(first.minusYears(1)));
    }

    @Test public void oneDecorationPerVisitNoTouchTargetOrPersistenceAfterStop() {
        try (var controller = Robolectric.buildActivity(Activity.class).setup().visible()) {
            Activity a = controller.get();
            ViewGroup root = a.findViewById(android.R.id.content);
            int count = root.getChildCount();
            NewYearFireworks.show(a, holiday());
            NewYearFireworks.show(a, holiday());
            NewYearFireworks layer = NewYearFireworks.find(root);
            assertNotNull(layer);
            assertEquals(count + 1, root.getChildCount());
            assertFalse(layer.isFocusable());
            assertFalse(layer.isClickable());
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, layer.getImportantForAccessibility());
            MotionEvent ev = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 30, 40, 0);
            assertFalse(layer.dispatchTouchEvent(ev));
            ev.recycle();
            NewYearFireworks.stop(a);
            assertEquals(count, root.getChildCount());
            NewYearFireworks.show(a, holiday());
            assertNotSame(layer, NewYearFireworks.find(root));
            assertNotNull(NewYearFireworks.find(root));
            boolean snow = DecemberSnow.enabled(a);
            NewYearFireworks.setEnabled(a, false);
            assertEquals(snow, DecemberSnow.enabled(a));
            NewYearFireworks.show(a, holiday());
            assertNull(NewYearFireworks.find(root));
            NewYearFireworks.setEnabled(a, true);
            NewYearFireworks.stop(a);
            NewYearFireworks.show(a, Clock.fixed(Instant.parse("2027-01-07T00:00:00Z"), ZoneOffset.UTC));
            assertNull(NewYearFireworks.find(root));
            PowerManager power = (PowerManager) a.getSystemService(Context.POWER_SERVICE);
            Shadows.shadowOf(power).setIsPowerSaveMode(true);
            try {
                NewYearFireworks.show(a, holiday());
                assertNull(NewYearFireworks.find(root));
            } finally {
                Shadows.shadowOf(power).setIsPowerSaveMode(false);
            }
        }
    }

    @Test public void waitsForFocusAndRemovesItselfAfterLastFrame() {
        try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity a = controller.get();
            ShadowChoreographer.setPaused(true);
            ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
            controller.windowFocusChanged(false);
            ViewGroup root = a.findViewById(android.R.id.content);
            NewYearFireworks.show(a, holiday());
            NewYearFireworks layer = NewYearFireworks.find(root);
            assertNotNull(layer);
            layer.layout(0, 0, 384, 824);
            Bitmap bitmap = Bitmap.createBitmap(384, 824, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            layer.draw(canvas);
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(5));
            assertSame(root, layer.getParent());
            controller.windowFocusChanged(true);
            layer.draw(canvas);
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(NewYearFireworks.DURATION_MS + 50));
            layer.draw(canvas);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            assertNull(layer.getParent());
            bitmap.recycle();
        }
    }

    @Test public void fadesAwayFromButtonsWithoutHidingTheRestOfTheBurst() {
        try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity a = controller.get();
            ShadowChoreographer.setPaused(true);
            ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
            ViewGroup root = a.findViewById(android.R.id.content);
            android.widget.Button button = new android.widget.Button(a);
            android.widget.FrameLayout.LayoutParams params = new android.widget.FrameLayout.LayoutParams(168, 72);
            params.topMargin = 236;
            root.addView(button, params);
            NewYearFireworks.show(a, holiday());
            controller.windowFocusChanged(true);
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(80));
            NewYearFireworks layer = NewYearFireworks.find(root);
            assertNotNull(layer);
            assertEquals(168, button.getWidth());
            Bitmap b = Bitmap.createBitmap(layer.getWidth(),layer.getHeight(),Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            layer.draw(c);
            int[] pixels = new int[b.getWidth()*b.getHeight()];
            int visible = 0;
            for (int ms=350;ms<4280;ms+=125) {
                b.eraseColor(0);
                layer.drawAt(c,ms);
                b.getPixels(pixels,0,b.getWidth(),0,0,b.getWidth(),b.getHeight());
                for (int k=0; k<pixels.length; k++) {
                    if (pixels[k] == 0) continue;
                    visible++;
                    int x=k%b.getWidth(), y=k/b.getWidth();
                    assertFalse(x < button.getRight() && y >= button.getTop() && y < button.getBottom());
                }
            }
            assertTrue(visible > 100);
            b.recycle();
        }
    }

    @Test public void finaleFillsBothSidesAndTheCentreWithoutExtendingTheVisit() {
        try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
            NewYearFireworks v = new NewYearFireworks(controller.get(), holiday());
            assertEquals(4280, NewYearFireworks.DURATION_MS);
            v.layout(0, 0, 384, 824);
            Bitmap bitmap = Bitmap.createBitmap(384, 824, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            int[] pixels = new int[384 * 824];
            for (int age : new int[]{2920, 3070, 3220}) {
                bitmap.eraseColor(0);
                v.drawAt(canvas, age);
                bitmap.getPixels(pixels, 0, 384, 0, 0, 384, 824);
                int[] lit = new int[3];
                for (int i = 0; i < pixels.length; i++) {
                    if ((pixels[i] >>> 24) >= 96) lit[(i % 384) / 128]++;
                }
                for (int column : lit) assertTrue("Missing finale at " + age, column > 80);
            }
            bitmap.recycle();
        }
    }

    @Test public void canvasIsTransparentAroundToolbarAndNavigationOnCoverOpenAndLandscape() {
        try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
            NewYearFireworks v = new NewYearFireworks(controller.get(), holiday());
            for (int[] size : new int[][]{{320,714},{768,824},{824,360},{430,342}}) {
                int w = size[0], h = size[1];
                v.layout(0,0,w,h);
                Bitmap b = Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(b);
                int[] pixels = new int[w*h];
                for (int ms : new int[]{0,310,790,1530,2450,3170,4280}) {
                    b.eraseColor(0);
                    v.drawAt(c,ms);
                    b.getPixels(pixels,0,w,0,0,w,h);
                    int painted = 0;
                    for (int k=0;k<pixels.length;k++) {
                        if (pixels[k] != 0) {
                            assertTrue(k/w >= 68 && k/w < h - 80);
                            painted++;
                        }
                    }
                    if (ms == 0 || ms == 4280) assertEquals(0,painted);
                    else assertTrue("No particles at " + ms + " for " + w, painted > 0 && painted < w*h/10);
                }
                b.recycle();
            }
        }
    }
}
