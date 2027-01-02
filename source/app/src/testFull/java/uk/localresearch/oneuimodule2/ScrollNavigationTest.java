package uk.localresearch.oneuimodule2;

import static org.junit.Assert.*;

import android.app.Activity;
import android.app.Application;
import android.graphics.Color;
import android.os.Looper;
import android.view.ContextThemeWrapper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;
import androidx.core.widget.NestedScrollView;

import uk.localresearch.oneuimodule2.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = Application.class, qualifiers = "w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ScrollNavigationTest {
    @Test public void floatingTabsAndActionUseTheSeslShadow() {
        verifyFloatingSurfaces();
    }

    @Test @Config(qualifiers = "+night")
    public void floatingSurfacesKeepTheirOutlineAtNight() {
        verifyFloatingSurfaces();
    }

    private void verifyFloatingSurfaces() {
        var ctx = new ContextThemeWrapper(org.robolectric.RuntimeEnvironment.getApplication(),
                R.style.Theme_FeaturesUnlocker);
        View tabs = new com.google.android.material.bottomnavigation.BottomNavigationView(ctx);
        View action = new View(ctx);
        action.setId(R.id.feature_search_dock);
        float elevation = ctx.getResources().getDimension(
                com.google.android.material.R.dimen.sesl_bottom_navigation_floating_elevation);
        assertTrue(elevation > 0);
        for (View control : new View[]{tabs, action}) {
            SeslGlassHelper.applyFloatingPillGlass(control);
            assertEquals(elevation, control.getElevation(), 0.001f);
            assertTrue(control.getClipToOutline());
            assertEquals(Color.BLACK, control.getOutlineAmbientShadowColor());
            assertEquals(Color.BLACK, control.getOutlineSpotShadowColor());
            android.graphics.Outline outline = new android.graphics.Outline();
            for (int w : control == tabs ? new int[]{246, 188} : new int[]{54}) {
                control.layout(0, 0, w, 54);
                control.getOutlineProvider().getOutline(control, outline);
                android.graphics.Rect bounds = new android.graphics.Rect();
                assertTrue(outline.getRect(bounds));
                assertEquals(new android.graphics.Rect(0, 0, w, 54), bounds);
                assertEquals(27f, outline.getRadius(), 0.001f);
                assertEquals(1f, outline.getAlpha(), 0f);
            }
        }

    }

    @Test @Config(qualifiers = "+night")
    public void supportBadgeKeepsItsYellowBackgroundAndCupArtwork() {
        var ctx = new ContextThemeWrapper(org.robolectric.RuntimeEnvironment.getApplication(),
                R.style.Theme_FeaturesUnlocker);
        var row = new androidx.preference.Preference(ctx);
        FlavorUiBridge.applyCoffeeBadge(row);
        assertTrue(row.isIconSpaceReserved());
        var icon = row.getIcon();
        assertNotNull(icon);
        var pixels = android.graphics.Bitmap.createBitmap(68, 68, android.graphics.Bitmap.Config.ARGB_8888);
        icon.setBounds(0, 0, 68, 68);
        icon.draw(new android.graphics.Canvas(pixels));
        assertEquals(0xffffdd00, pixels.getPixel(8, 34));
        assertEquals(0, pixels.getPixel(0, 0));
        int ink = 0;
        for (int y = 6; y < 62; y++) {
            for (int x = 6; x < 62; x++) {
                if (pixels.getPixel(x, y) == 0xff0d0c22) ink++;
            }
        }
        assertTrue("The brand cup should remain visible", ink > 20);
    }

    private static void touch(ScrollNavigation dock, int type, int x, int y) {
        MotionEvent e = MotionEvent.obtain(0, 16, type, x, y, 0);
        try { dock.touch(e); } finally { e.recycle(); }
    }

    private static void advanceFrames(int count) {
        for (int i = 0; i < count; i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(16, TimeUnit.MILLISECONDS);
        }
    }

    // A paused Robolectric display may skip vsyncs across test configurations.
    // Complete only an animation that the actual scroll listener has started.
    private static void finishSlide(ScrollNavigation dock) {
        android.animation.ValueAnimator slide =
                org.robolectric.util.ReflectionHelpers.getField(dock, "travelAnimator");
        if (slide.isStarted()) slide.end();
    }

    private static void motionScale(float scale) {
        org.robolectric.util.ReflectionHelpers.callStaticMethod(android.animation.ValueAnimator.class,
                "setDurationScale", org.robolectric.util.ReflectionHelpers.ClassParameter.from(float.class, scale));
    }

    @Test public void interruptionsDuringHideAndReturnKeepTheEntireRowReachable() {
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        try (var host = Robolectric.buildActivity(Activity.class).setup().visible()) {
            Activity activity = host.get();
            var ctx = new ContextThemeWrapper(activity, R.style.Theme_FeaturesUnlocker);
            var power = Shadows.shadowOf(activity.getSystemService(android.os.PowerManager.class));
            FrameLayout page = new FrameLayout(ctx);
            FrameLayout container = new FrameLayout(ctx);
            FrameLayout row = new FrameLayout(ctx);
            View tabs = new View(ctx);
            View action = new View(ctx);
            NestedScrollView list = new NestedScrollView(ctx);
            View content = new View(ctx);
            content.setMinimumHeight(6000);
            list.addView(content, new FrameLayout.LayoutParams(-1, 6000));
            page.addView(list, new FrameLayout.LayoutParams(-1, -1));
            container.setId(R.id.bottom_chrome_container);
            container.setBackgroundColor(Color.BLACK);
            row.addView(tabs, new FrameLayout.LayoutParams(260, 56));
            row.addView(action, new FrameLayout.LayoutParams(56, 56, android.view.Gravity.END));
            container.addView(row, new FrameLayout.LayoutParams(320, 56));
            page.addView(container, new FrameLayout.LayoutParams(-1, 68, android.view.Gravity.BOTTOM));
            ScrollNavigation dock = new ScrollNavigation(container, tabs, () -> false);
            activity.setContentView(page);
            ScrollNavigation.setEndPadding(list, 76);
            list.setOnScrollChangeListener((View.OnScrollChangeListener)
                    (v, x, y, oldX, oldY) -> ScrollNavigation.onScroll(v, y - oldY));
            advanceFrames(10);
            android.animation.ValueAnimator slide =
                    org.robolectric.util.ReflectionHelpers.getField(dock, "travelAnimator");
            try {
                for (int pass = 0; pass < 5; pass++) {
                    touch(dock, MotionEvent.ACTION_DOWN, 90, 700);
                    touch(dock, MotionEvent.ACTION_MOVE, 90, 180);
                    list.scrollBy(0, 450);
                    assertTrue("Slide " + pass, slide.isStarted());
                    slide.setCurrentFraction(.35f);
                    if (pass == 1) {
                        list.scrollBy(0, -18); // reversing before the hide finishes
                        slide.setCurrentFraction(.25f);
                    }
                    assertTrue(row.getTranslationY() > 0 && row.getTranslationY() < 68);
                    if (pass < 2) {
                        power.setIsPowerSaveMode(true);
                        slide.setCurrentFraction(.6f);
                        assertFalse(ScrollNavigation.canAnimate(ctx));
                    } else if (pass == 2) {
                        motionScale(0f);
                        slide.setCurrentFraction(.7f);
                        assertFalse(ScrollNavigation.canAnimate(ctx));
                        motionScale(1f);
                    } else if (pass == 3) {
                        container.layout(0, 0, 300, 80);
                    } else {
                        page.removeView(container);
                    }
                    assertFalse(slide.isStarted());
                    assertEquals(0f, row.getTranslationY(), 0f);
                    assertEquals(255, container.getBackground().getAlpha());
                    if (pass < 2) {
                        touch(dock, MotionEvent.ACTION_DOWN, 90, 700);
                        touch(dock, MotionEvent.ACTION_MOVE, 90, 180);
                        list.scrollBy(0, 430);
                        assertFalse(slide.isStarted());
                        power.setIsPowerSaveMode(false);
                    }
                    advanceFrames(24);
                    assertEquals(0f, row.getTranslationY(), 0f);
                    assertEquals(128, list.getPaddingBottom());
                }
            } finally {
                motionScale(1f);
                power.setIsPowerSaveMode(false);
            }
        }
    }

    @Test public void longSwipeReturnsAtRestAndReversalWithoutResizingOrMovingTheLastRow() {
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        try (var host = Robolectric.buildActivity(Activity.class).setup().visible()) {
            Activity activity = host.get();
            var ctx = new ContextThemeWrapper(activity, R.style.Theme_FeaturesUnlocker);
            FrameLayout page = new FrameLayout(ctx);
            FrameLayout container = new FrameLayout(ctx);
            FrameLayout row = new FrameLayout(ctx);
            View tabs = new View(ctx);
            NestedScrollView list = new NestedScrollView(ctx);
            View content = new View(ctx);
            content.setMinimumHeight(3400);
            list.addView(content, new FrameLayout.LayoutParams(-1, 3400));
            page.addView(list, new FrameLayout.LayoutParams(-1, -1));
            container.setId(R.id.bottom_chrome_container);
            container.setBackgroundColor(Color.BLACK);
            row.addView(tabs, new FrameLayout.LayoutParams(260, 56));
            container.addView(row, new FrameLayout.LayoutParams(320, 56));
            page.addView(container, new FrameLayout.LayoutParams(-1, 68, android.view.Gravity.BOTTOM));
            boolean[] hold = {false};
            ScrollNavigation dock = new ScrollNavigation(container, tabs, () -> hold[0]);
            activity.setContentView(page);
            ScrollNavigation.setEndPadding(list, 76);
            list.setOnScrollChangeListener((View.OnScrollChangeListener)
                    (v, x, y, oldX, oldY) -> ScrollNavigation.onScroll(v, y - oldY));
            advanceFrames(10);
            assertEquals("Measured viewport " + list.getHeight() + " and child " + content.getHeight(),
                    128, list.getPaddingBottom());
            assertEquals(76, list.seslGetGoToTopBottomPadding());
            int fixed = container.getTop();
            list.scrollBy(0, 510); // restoration and search
            finishSlide(dock);
            assertEquals(0f, row.getTranslationY(), 0f);
            touch(dock, MotionEvent.ACTION_DOWN, 90, 700);
            touch(dock, MotionEvent.ACTION_MOVE, 310, 670); // horizontal slider
            list.scrollBy(0, 420);
            finishSlide(dock);
            assertEquals(0f, row.getTranslationY(), 0f);
            touch(dock, MotionEvent.ACTION_CANCEL, 310, 670);
            list.scrollTo(0, 510);
            touch(dock, MotionEvent.ACTION_DOWN, 90, 700);
            touch(dock, MotionEvent.ACTION_MOVE, 90, 490);
            list.scrollBy(0, 225); // a short swipe keeps the tabs
            finishSlide(dock);
            assertEquals(0f, row.getTranslationY(), 0f);
            touch(dock, MotionEvent.ACTION_UP, 90, 490);

            for (int pass = 0; pass < 3; pass++) {
                hold[0] = pass == 0;
                touch(dock, MotionEvent.ACTION_DOWN, 90, 700);
                touch(dock, MotionEvent.ACTION_MOVE, 90, 180);
                // On a phone, 300 dp must be enough travel before the end of the list.
                // Also keep covering long swipes and the pinned state.
                list.scrollBy(0, pass == 1 ? 300 : 450);
                touch(dock, MotionEvent.ACTION_UP, 90, 180);
                advanceFrames(14);
                finishSlide(dock);
                assertEquals(fixed, container.getTop());
                assertEquals(128, list.getPaddingBottom());
                if (hold[0]) assertEquals(0f, row.getTranslationY(), 0f);
                else assertTrue("A long swipe should move the full row below the viewport",
                        row.getTranslationY() >= container.getHeight() - row.getTop());
                assertEquals(hold[0] ? 255 : 0, container.getBackground().getAlpha());
                if (pass == 1) list.scrollBy(0, -18);
                advanceFrames(pass == 1 ? 14 : 32);
                finishSlide(dock);
                assertEquals(0f, row.getTranslationY(), .01f);
                assertEquals(255, container.getBackground().getAlpha());
            }
            list.scrollTo(0, content.getHeight());
            advanceFrames(45);
            assertTrue(content.getBottom() - list.getScrollY() <= list.getHeight() - 128);
            ScrollNavigation.setEndPadding(list, 76);
            assertEquals("Clearance must not accumulate", 128, list.getPaddingBottom());
            content.setMinimumHeight(96);
            content.setLayoutParams(new FrameLayout.LayoutParams(-1, 96));
            advanceFrames(10);
            assertEquals("A short list has no empty slot", 76, list.getPaddingBottom());
        }
    }

    @Test public void navigationTintAndDialogTextRemainLegible() {
        Application app = org.robolectric.RuntimeEnvironment.getApplication();
        for (boolean dark : new boolean[]{true, false}) {
            for (boolean action : new boolean[]{true, false}) {
                int fallback = NavigationGlass.surface(app.getResources(), dark, false, action).getColor().getDefaultColor();
                assertEquals(255, Color.alpha(fallback));
                var glass = NavigationGlass.surface(app.getResources(), dark, true, action);
                int live = glass.getColor().getDefaultColor();
                int width = action ? 54 : 246;
                var pixels = android.graphics.Bitmap.createBitmap(width, 54, android.graphics.Bitmap.Config.ARGB_8888);
                glass.setBounds(0, 0, width, 54);
                glass.draw(new android.graphics.Canvas(pixels));
                assertEquals(0, Color.alpha(pixels.getPixel(0, 0)));
                assertTrue(Color.alpha(pixels.getPixel(width / 2, 0)) > Color.alpha(live));
                assertEquals(Color.alpha(live), Color.alpha(pixels.getPixel(width / 2, 27)));
                // At a circle's outermost pixel Android antialiases the fill. Compare it to
                // an unlit control of the same shape, including any partial coverage.
                var plain = new android.graphics.drawable.GradientDrawable();
                plain.setCornerRadius(10000f);
                plain.setColor(live);
                plain.setBounds(glass.getBounds());
                var reference = android.graphics.Bitmap.createBitmap(width, 54, android.graphics.Bitmap.Config.ARGB_8888);
                plain.draw(new android.graphics.Canvas(reference));
                for (int x = 0; x < width; x++) {
                    assertEquals(reference.getPixel(x, 53), pixels.getPixel(x, 53));
                }
                assertTrue(Color.alpha(live) < 255);
                int worst = ColorUtils.compositeColors(live, dark ? Color.WHITE : Color.BLACK);
                assertTrue(ColorUtils.calculateContrast(dark ? 0xfff1f1f3 : 0xff242426, worst) >= 4.5);
            }
        }
        TextView message = new TextView(app);
        message.setTextSize(12);
        NavigationGlass.spaceMessage(message);
        assertTrue(message.getLineHeight() >= 21);
        message.setTextSize(34);
        int natural = message.getLineHeight();
        NavigationGlass.spaceMessage(message);
        assertEquals(natural, message.getLineHeight());
    }
}
