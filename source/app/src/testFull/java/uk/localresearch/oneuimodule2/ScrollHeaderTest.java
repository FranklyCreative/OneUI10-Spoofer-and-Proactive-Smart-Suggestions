package uk.localresearch.oneuimodule2;

import static org.junit.Assert.*;

import android.app.Activity;
import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.ContextThemeWrapper;
import android.view.MenuItem;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import androidx.appcompat.widget.Toolbar;
import androidx.core.widget.NestedScrollView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 35, application = Application.class, qualifiers = "en-rGB-w384dp-h832dp-xhdpi")
public class ScrollHeaderTest {
    private static void layout(View root, int width) {
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1536, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, 1536);
    }

    @Test public void toolbarKeepsItsControlsAndListRange() { exercise(768, false); }

    @Test @Config(qualifiers = "ar-rEG-ldrtl-w320dp-h748dp-night-xhdpi")
    public void rtlCoverAndReversingMidSwipe() { exercise(640, true); }

    @Test @Config(qualifiers = "en-rGB-w740dp-h768dp-xhdpi")
    public void unfoldedHeaderKeepsItsCentreOpaque() { exercise(1480, false); }

    private static void assertToolbarIsSolid(ScrollHeader header) {
        // A bright row must never show in the space between the title and the menu.
        int w = header.getWidth(), h = header.getHeight();
        View title = header.getChildAt(0), actions = header.getChildAt(1);
        int x = title.getLeft() < actions.getLeft()
                ? (title.getRight() + actions.getLeft()) / 2
                : (actions.getRight() + title.getLeft()) / 2;
        Bitmap probe = Bitmap.createBitmap(w, h + 2, Bitmap.Config.ARGB_8888);
        try {
            probe.eraseColor(Color.MAGENTA);
            header.draw(new Canvas(probe));
            for (int y : new int[] {1, h / 2, h - 2}) {
                assertEquals("A row leaked through the fixed toolbar at " + y,
                        header.getContext().getColor(R.color.oneui_background), probe.getPixel(x, y));
            }
            assertEquals(Color.MAGENTA, probe.getPixel(x, h + 1));
        } finally { probe.recycle(); }
    }

    @Test public void shortPageReversalMenuChangesAndReducedMotion() {
        var host = Robolectric.buildActivity(Activity.class).setup();
        try {
            var activity = host.get();
            var ctx = new ContextThemeWrapper(activity, R.style.Theme_FeaturesUnlocker);
            LinearLayout root = new LinearLayout(ctx);
            root.setOrientation(LinearLayout.VERTICAL);
            FrameLayout slot = new FrameLayout(ctx);
            root.addView(slot, new LinearLayout.LayoutParams(-1, 128));
            Toolbar toolbar = new Toolbar(ctx);
            toolbar.setTitle("AI");
            var menu = toolbar.getMenu().add("Menu");
            menu.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
            ScrollHeader header = new ScrollHeader(ctx, null);
            slot.addView(header, new FrameLayout.LayoutParams(-1, -1));
            slot.addView(toolbar, new FrameLayout.LayoutParams(-1, -1));
            header.track(toolbar);
            NestedScrollView list = new NestedScrollView(ctx);
            // Just 24px of scrollable content. The normal transition spans 80px at xhdpi.
            View content = new View(ctx);
            content.setMinimumHeight(1536 - 128 + 24);
            list.addView(content, new FrameLayout.LayoutParams(-1, -2));
            root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1f));
            activity.setContentView(root);
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            assertTrue(header.isAttachedToWindow());
            header.bind(list);
            layout(root, 740);
            View leading = header.getChildAt(0), actions = header.getChildAt(1);
            int initialWidth = leading.getWidth();
            list.scrollTo(0, 12);
            assertEquals(12, list.getScrollY());
            assertEquals(.5f, leading.getAlpha(), .01f);
            assertEquals(leading.getAlpha(), actions.getAlpha(), .001f);
            list.scrollTo(0, 24);
            assertEquals(1f, leading.getAlpha(), .001f);
            assertEquals(0f, leading.getTranslationY(), .001f);
            assertEquals(View.VISIBLE, actions.getVisibility());
            menu.setVisible(false);
            layout(root, 740);
            assertEquals(View.GONE, actions.getVisibility());
            menu.setVisible(true);
            layout(root, 740);
            assertEquals(View.VISIBLE, actions.getVisibility());
            toolbar.setTitle("Einstellungen");
            layout(root, 740);
            assertTrue(leading.getWidth() > initialWidth);
            assertEquals(0f, toolbar.getTranslationY(), .001f);
            layout(root, 540);
            assertTrue(leading.getLeft() >= 0 && leading.getRight() <= 540);
            assertTrue(actions.getVisibility() == View.GONE || actions.getLeft() > leading.getRight());
            list.scrollTo(0, 12);
            assertEquals(.5f, leading.getAlpha(), .01f);
            org.robolectric.util.ReflectionHelpers.callStaticMethod(android.animation.ValueAnimator.class,
                    "setDurationScale", org.robolectric.util.ReflectionHelpers.ClassParameter.from(float.class, 0f));
            list.scrollTo(0, 1);
            assertEquals(1f, leading.getAlpha(), .001f);
            assertEquals(0f, leading.getTranslationY(), .001f);
            list.scrollTo(0, 0);
            assertEquals(0f, leading.getAlpha(), .001f);
            assertFalse(header.isClickable());
            assertFalse(leading.isClickable());
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,
                    header.getImportantForAccessibility());
        } finally {
            org.robolectric.util.ReflectionHelpers.callStaticMethod(android.animation.ValueAnimator.class,
                    "setDurationScale", org.robolectric.util.ReflectionHelpers.ClassParameter.from(float.class, 1f));
            host.pause().stop().destroy();
        }
    }

    private static int distanceFromMagenta(int color) {
        // Light canvas adds green, OLED black removes red.
        return Math.max(Color.green(color), 255 - Color.red(color));
    }

    // Probe the actual pixels after scrolling a saturated row, including reversal.
    private void assertEdgeFade(View root, int w, boolean scrolled) {
        Bitmap probe = Bitmap.createBitmap(w, 256, Bitmap.Config.ARGB_8888);
        try {
            root.draw(new Canvas(probe));
            int x = w / 2;
            assertEquals("Fully visible below the fade", Color.MAGENTA, probe.getPixel(x, 207));
            if (!scrolled) {
                assertEquals("Unfaded first row", Color.MAGENTA, probe.getPixel(x, 144));
                return;
            }
            int previous = distanceFromMagenta(probe.getPixel(x, 129));
            int steps = 0;
            for (int y = 130; y < 198; y++) {
                int next = distanceFromMagenta(probe.getPixel(x, y));
                assertTrue("Fade reversed at " + y + " from " + previous + " to " + next, next <= previous + 1);
                assertTrue("Hard edge at " + y, previous - next <= 10);
                if (next < previous) steps++;
                previous = next;
            }
            assertTrue("No gradual edge, steps = " + steps, steps >= 8);
        } finally { probe.recycle(); }
    }

    private void exercise(int w, boolean rtl) {
        var controller = Robolectric.buildActivity(Activity.class).setup();
        try {
            Activity activity = controller.get();
            var ctx = new ContextThemeWrapper(activity, R.style.Theme_FeaturesUnlocker);
            LinearLayout root = new LinearLayout(ctx);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
            FrameLayout slot = new FrameLayout(ctx);
            root.addView(slot, new LinearLayout.LayoutParams(-1, 128));
            Toolbar toolbar = new Toolbar(ctx);
            toolbar.setTitle("Editor");
            toolbar.getMenu().add("Menu").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
            toolbar.setLayoutDirection(root.getLayoutDirection());
            ScrollHeader header = new ScrollHeader(ctx, null);
            slot.addView(header, new FrameLayout.LayoutParams(-1, -1));
            slot.addView(toolbar, new FrameLayout.LayoutParams(-1, -1));
            View pinned = new View(ctx);
            pinned.setVisibility(View.GONE);
            root.addView(pinned, new LinearLayout.LayoutParams(-1, 150));
            NestedScrollView list = new NestedScrollView(ctx);
            list.setPadding(16, 12, 16, 48);
            list.setClipToPadding(false);
            View content = new View(ctx);
            content.setBackgroundColor(Color.MAGENTA);
            content.setMinimumHeight(3100);
            list.addView(content, new FrameLayout.LayoutParams(-1, 3100));
            root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1f));
            int[] contentEvents = {0};
            list.setOnScrollChangeListener((NestedScrollView.OnScrollChangeListener)
                    (v, x, y, oldX, oldY) -> contentEvents[0]++);
            activity.setContentView(root);
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            assertTrue(header.isAttachedToWindow());
            layout(root, w);
            int range = 3100 + list.getPaddingTop() + list.getPaddingBottom() - list.getHeight();
            int restingTop = list.getTop() + list.getPaddingTop();
            header.track(toolbar);
            for (int i = 0; i < 3; i++) {
                header.bind(list);
                layout(root, w);
            }
            assertEquals(restingTop, list.getTop() + list.getPaddingTop());
            assertEquals(1536, list.getBottom());
            assertEquals(slot.getBottom(), list.getTop());
            assertEquals(0f, header.getChildAt(0).getAlpha(), .001f);
            // A parent can leave its clip open so shadows extend beyond the bar.
            Bitmap canvas = Bitmap.createBitmap(w, 512, Bitmap.Config.ARGB_8888);
            try {
                canvas.eraseColor(Color.MAGENTA);
                header.draw(new Canvas(canvas));
                assertNotEquals(Color.MAGENTA, canvas.getPixel(w / 2, 24));
                assertEquals("The header must never paint over the first card",
                        Color.MAGENTA, canvas.getPixel(w / 2, 182));
            } finally {
                canvas.recycle();
            }
            // Every travel pixel must produce exactly the same frame on return,
            // including immediate changes of direction before a queued frame.
            View caption = header.getChildAt(0), controls = header.getChildAt(1);
            int end = Math.round(40f * ctx.getResources().getDisplayMetrics().density);
            for (int i = 0; i <= 2 * end; i++) {
                int distance = end - Math.abs(i - end);
                list.scrollTo(0, distance);
                double progress = distance / (double) end;
                double expected = progress * progress * (3.0 - 2.0 * progress);
                assertEquals("Title at " + distance, expected, caption.getAlpha(), 0.00001);
                assertEquals("Actions at " + distance, expected, controls.getAlpha(), 0.00001);
                assertEquals("Translation at " + distance, (1.0 - expected) * 6.0,
                        caption.getTranslationY() / ctx.getResources().getDisplayMetrics().density, 0.00001);
            }
            int menuLeft = toolbar.seslGetMenuView().getLeft();
            int menuTop = toolbar.seslGetMenuView().getTop();
            View leading = header.getChildAt(0);
            View actions = header.getChildAt(1);
            list.scrollTo(0, 40);
            assertEquals(40, list.getScrollY());
            assertEquals(View.VISIBLE, header.getVisibility());
            assertEquals(.5f, actions.getAlpha(), .01f);
            assertToolbarIsSolid(header);
            float mid = leading.getTranslationY();
            assertTrue(mid > 0);
            list.scrollTo(0, 120);
            assertEdgeFade(root, w, true);
            assertEquals(1f, actions.getAlpha(), .001f);
            assertToolbarIsSolid(header);
            assertEquals(0f, leading.getTranslationY(), .001f);
            assertEquals(View.VISIBLE, actions.getVisibility());
            assertTrue(leading.getWidth() > 0 && actions.getWidth() > 0);
            assertTrue(rtl ? actions.getRight() < leading.getLeft() : leading.getRight() < actions.getLeft());
            assertEquals(menuLeft, toolbar.seslGetMenuView().getLeft());
            assertEquals(menuTop, toolbar.seslGetMenuView().getTop());
            list.scrollTo(0, 40);
            assertEquals(mid, leading.getTranslationY(), .001f);
            assertToolbarIsSolid(header);
            list.scrollTo(0, 10000);
            assertEquals(range, list.getScrollY());
            list.scrollTo(0, 0);
            assertEdgeFade(root, w, false);
            assertTrue(contentEvents[0] >= 5);
            assertEquals(0f, leading.getAlpha(), .001f);
            pinned.setVisibility(View.VISIBLE);
            layout(root, w);
            layout(root, w);
            assertEquals(pinned.getBottom(), list.getTop());
            assertEquals(12, list.getPaddingTop());
            pinned.setVisibility(View.GONE);
            layout(root, w);
            layout(root, w);
            assertEquals(slot.getBottom(), list.getTop());
            assertEquals(1536, list.getBottom());
            header.bind(null);
            list.scrollTo(0, 100);
            assertEquals(View.INVISIBLE, header.getVisibility());
        } finally {
            controller.pause().stop().destroy();
        }
    }
}
