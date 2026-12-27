package uk.localresearch.oneuimodule2;

import static org.junit.Assert.*;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ScrollView;

import androidx.activity.ComponentActivity;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35, application=Application.class, qualifiers="w360dp-h800dp-notnight-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SnowCapsTest {
    ActivityController<ComponentActivity> ctl;
    ComponentActivity host;
    FrameLayout root, page;
    Button button;
    ScrollView scroll;
    DecemberSnow overlay;
    SnowCaps caps;

    @Before public void setUp() {
        ctl = Robolectric.buildActivity(ComponentActivity.class).setup();
        host = ctl.get();
        root = new FrameLayout(host);
        scroll = new ScrollView(host);
        page = new FrameLayout(host);
        scroll.addView(page, new ScrollView.LayoutParams(360, 1400));
        page.setMinimumHeight(1400);
        root.addView(scroll, new FrameLayout.LayoutParams(360, 800));
        button = new Button(host);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(220, 56);
        lp.leftMargin = 68;
        lp.topMargin = 214;
        page.addView(button, lp);
        overlay = new DecemberSnow(host, root, new int[0]);
        root.addView(overlay, new FrameLayout.LayoutParams(360, 800));
        root.measure(View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 360, 800);
        overlay.fitWindow(360,800,Insets.NONE,0);
        caps = new SnowCaps(root, overlay, new int[0], false);
        caps.fit(new Rect(0, 24, 360, 776), 776);
        caps.refresh(0, false);
        assertEquals(1, caps.count());
        assertEquals(214f, caps.shelf(0).top, .1f);
    }

    @After public void release() { ctl.pause().stop().destroy(); }

    @Test public void onlyDownwardContactLandsAndBrushingReleasesThePatch() {
        SnowCaps.Shelf shelf = caps.shelf(0);
        shelf.size = 0;
        assertFalse(caps.catchFlake(175, 220, 175, 210, 2, 2, 0));
        assertFalse(caps.catchFlake(175, 209, 175, 211, 2, 2, 0));
        assertFalse(caps.catchFlake(35, 210, 35, 216, 2, 2, 0));
        assertTrue(caps.catchFlake(175, 211, 175, 212.3f, 2, 2, 0));
        assertEquals(1, shelf.size);
        assertTrue(shelf.heightAt(107f) > 0);
        assertEquals(0, caps.brush(68, 214, 25, 1), .001f);
        assertTrue(caps.brush(175, 214, 25, 1) > .5f);
        assertEquals(0, shelf.size);
        caps.refresh(300, true);
        assertEquals("Do not reseed after brushing", 0, caps.shelf(0).size);
    }

    @Test public void tiltCarriesSnowToTheEdgeAndDropsIt() {
        SnowCaps.Shelf shelf = caps.shelf(0);
        shelf.size = 0;
        assertTrue(shelf.add(110, 2.5f));
        float original = shelf.x[0];
        int[] drops = {0};
        SnowCaps.Spill spill = (x, y, tilt) -> {
            assertTrue(x > 240 && y >= shelf.top && tilt > 0);
            drops[0]++;
        };
        caps.slide(.03f, spill);
        assertEquals(original, shelf.x[0], .001f);
        caps.slide(.8f, spill);
        assertTrue(shelf.x[0] > original);
        for (int i = 0; i < 200; i++) caps.slide(.85f, spill);
        assertEquals(1, drops[0]);
        assertEquals(0, shelf.size);
    }

    @Test public void scrollMovesTheSameSnowAndClippedEdgesStayClear() {
        SnowCaps.Shelf s = caps.shelf(0);
        s.size = 0;
        s.add(110, 4);
        float position = s.x[0];
        Bitmap frame = Bitmap.createBitmap(360, 800, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(frame);
        try {
            caps.draw(canvas);
            assertNotEquals(0, frame.getPixel(178, 212));
            scroll.scrollTo(0, 76);
            assertEquals("content=" + page.getHeight(),76, scroll.getScrollY());
            caps.onScrollChanged();
            caps.refresh(1, true);
            assertSame(s, caps.shelf(0));
            assertEquals(position, s.x[0], .0001f);
            assertEquals(138f, s.top, .1f);
            frame.eraseColor(0);
            caps.draw(canvas);
            assertNotEquals(0, frame.getPixel(178, 136));
            assertEquals(0, frame.getPixel(178, 212));
            caps.fit(new Rect(0, 24, 360, 776), 136);
            caps.refresh(2, false);
            assertEquals("No caps under keyboard", 0, caps.count());
            caps.fit(new Rect(0, 24, 360, 776), 776);
            scroll.scrollTo(0, 226);
            caps.refresh(3, false);
            assertEquals("No caps pinned to clipped rows", 0, caps.count());
            scroll.scrollTo(0, 0);
            caps.refresh(301, true);
            assertEquals(1, caps.count());
            button.setVisibility(View.GONE);
            caps.onGlobalLayout();
            caps.refresh(302, true);
            assertEquals(0, caps.count());
        } finally { frame.recycle(); }
    }

    @Test public void cappedSnowNeverResizesViewsBlocksTapsOrDrawsASolidBar() {
        int[] taps = {0};
        button.setOnClickListener(v -> taps[0]++);
        // ScrollView queues button clicks on the window's handler.
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        host.setContentView(root);
        ctl.visible();
        assertTrue(button.isAttachedToWindow());
        Rect bounds = new Rect();
        assertTrue(button.getGlobalVisibleRect(bounds));
        for (int i = 0; i < 600; i++) caps.shelf(0).add(15f + (i * 37 % 190), 4f);
        Bitmap frame = Bitmap.createBitmap(360, 800, Bitmap.Config.ARGB_8888);
        try {
            caps.draw(new Canvas(frame));
            int longest = 0;
            for (int y=202; y<226; y++) {
                int run = 0;
                for (int x=0; x<360; x++) {
                    run = Color.alpha(frame.getPixel(x,y)) == 0 ? 0 : run + 1;
                    longest = Math.max(longest, run);
                }
            }
            assertTrue("No long line through controls", longest > 0 && longest < 110);
        } finally { frame.recycle(); }
        scroll.setSmoothScrollingEnabled(false);
        long now = android.os.SystemClock.uptimeMillis();
        for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent ev = MotionEvent.obtain(now, now + action * 32, action, 178f, 241f, 0);
            assertFalse(overlay.dispatchTouchEvent(ev));
            try { overlay.handleTouch(ev); assertTrue(root.dispatchTouchEvent(ev)); }
            finally { ev.recycle(); }
        }
        android.os.Looper main = android.os.Looper.getMainLooper();
        org.robolectric.Shadows.shadowOf(main).idleFor(100, java.util.concurrent.TimeUnit.MILLISECONDS);
        Rect after = new Rect();
        assertTrue(button.getGlobalVisibleRect(after));
        assertEquals(bounds, after);
        assertFalse(overlay.isClickable());
        assertEquals(1, taps[0]);
    }

    @Test public void flakesHaveAWhiteCoreAndSubtleNeutralOutlineOnBothSides() {
        SnowField field = SnowField.forActivity(host);
        for (int i=0; i<field.count; i++) field.py[i] = -60;
        // 8 * 37 % 100 = 96, the near plane. Isolate it over white.
        field.px[8] = 180.5f;
        field.py[8] = 350.5f;
        overlay.fitWindow(0, 0, Insets.NONE, 0);
        overlay.fitWindow(360, 800, Insets.NONE, 0);
        Bitmap frame = Bitmap.createBitmap(360, 800, Bitmap.Config.ARGB_8888);
        frame.eraseColor(Color.WHITE);
        try {
            overlay.onDraw(new Canvas(frame));
            assertTrue("White centre", Color.red(frame.getPixel(180, 350)) > 235);
            for (int i : new int[]{-2, 2}) {
                int edge = frame.getPixel(180, 350+i);
                assertTrue("Faint grey rim", Color.red(edge) > 150 && Color.red(edge) < 248);
                assertTrue(Math.abs(Color.red(edge) - Color.blue(edge)) < 10);
            }
        } finally { frame.recycle(); }
    }
}
