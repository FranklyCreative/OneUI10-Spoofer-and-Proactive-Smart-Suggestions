package uk.localresearch.oneuimodule2;

import static org.junit.Assert.*;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.Looper;
import android.view.View;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowChoreographer;

/** Exercise both real SESL layouts, including the selected navigation item and pinned bar. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 35, application = Application.class)
public class FoldNavigationLayoutTest {
    @Test @Config(qualifiers = "en-rGB-w320dp-h748dp-notnight-xhdpi")
    public void coverKeepsBottomTabsBelowThePinnedToolbar() {
        checkFeatures(false);
    }

    @Test @Config(qualifiers = "en-rGB-w744dp-h844dp-night-xhdpi")
    public void openKeepsTheDrawerClearOfThePinnedToolbar() {
        checkFeatures(true);
    }

    @Test @Config(qualifiers = "ar-rEG-ldrtl-w768dp-h854dp-night-xhdpi")
    public void arabicFoldCanSwitchBetweenTranslatedTopics() {
        checkFeatures(true);
    }

    @Test @Config(qualifiers = "hi-rIN-w384dp-h840dp-notnight-xhdpi")
    public void hindiPhoneKeepsAnIndependentSearchTarget() {
        checkFeatures(false);
    }

    @Test
    public void peerChangeNeverHidesTheIncomingContent() {
        Application app = RuntimeEnvironment.getApplication();
        View destination = new View(app);
        android.animation.ObjectAnimator change = (android.animation.ObjectAnimator)
                android.animation.AnimatorInflater.loadAnimator(app, R.animator.peer_tab_enter);
        change.setTarget(destination);
        assertTrue(change.getDuration() > 0 && change.getDuration() <= 160);
        for (long t = 0; t < change.getDuration(); t += 16) {
            change.setCurrentPlayTime(t);
            assertTrue("Visible from the first frame", destination.getAlpha() >= 0.70f);
        }
        change.setCurrentPlayTime(change.getDuration());
        assertEquals(1f, destination.getAlpha(), 0.001f);
    }

    private static Rect visible(View v) {
        Rect area = new Rect();
        assertTrue("View must have a visible area " + v, v.isShown() && v.getGlobalVisibleRect(area));
        assertFalse(area.isEmpty());
        return area;
    }

    private static void settle(SettingsActivity screen) {
        for (int i = 0; i < 34; i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(16, TimeUnit.MILLISECONDS);
            screen.getSupportFragmentManager().executePendingTransactions();
        }
    }

    @Test @Config(qualifiers = "en-rGB-w384dp-h832dp-notnight-600dpi")
    public void returningToScrolledHomeKeepsOneCompactTitleUntilReselected() {
        prepareNavigation();
        try (var host = Robolectric.buildActivity(SettingsActivity.class).setup().visible()) {
            SettingsActivity screen = host.get();
            settle(screen);
            BottomNavigationView tabs = screen.findViewById(R.id.bottom_navigation);
            com.google.android.material.appbar.AppBarLayout bar = screen.findViewById(R.id.app_bar);
            View home = screen.findViewById(R.id.home_scroll);
            int expandedTop = bar.getTop();
            bar.setExpanded(false, false);
            settle(screen);
            int compactTop = bar.getTop();
            assertTrue("The phone needs an expandable header", expandedTop > compactTop);
            home.scrollTo(0, 680);
            settle(screen);
            int saved = home.getScrollY();
            assertTrue(saved > 0);
            tabs.setSelectedItemId(R.id.nav_system);
            settle(screen);
            assertEquals("Open a fresh tab at its expanded heading", expandedTop, bar.getTop());
            tabs.setSelectedItemId(R.id.nav_home);
            settle(screen);
            assertEquals("Keep the previous list position", saved, home.getScrollY());
            assertEquals("Do not draw a second title over a scrolled list", compactTop, bar.getTop());
            tabs.setSelectedItemId(R.id.nav_home);
            settle(screen);
            assertEquals(0, home.getScrollY());
            assertEquals(expandedTop, bar.getTop());
        }
    }

    @Test @Config(qualifiers = "en-rGB-w384dp-h832dp-notnight-600dpi")
    public void homeIsCentredAfterOpeningSearchFromHome() {
        prepareNavigation();
        try (var host = Robolectric.buildActivity(SettingsActivity.class).setup().visible()) {
            SettingsActivity screen = host.get();
            settle(screen);
            BottomNavigationView tabs = screen.findViewById(R.id.bottom_navigation);
            View dock = screen.findViewById(R.id.feature_search_dock);
            assertTrue(dock.performClick());
            drawFrames(screen, 34);
            assertEquals(R.id.nav_system, tabs.getSelectedItemId());
            assertTrue(dock.performClick());
            settle(screen);
            tabs.setSelectedItemId(R.id.nav_home);
            drawFrames(screen, 36);
            assertCentredHome(screen);
        }
    }

    @Test @Config(qualifiers = "ar-rEG-ldrtl-w384dp-h832dp-night-xhdpi")
    public void homeIsCentredAfterSwitchingTabsDuringDetailMotion() {
        prepareNavigation();
        try (var host = Robolectric.buildActivity(SettingsActivity.class).setup().visible()) {
            SettingsActivity screen = host.get();
            settle(screen);
            BottomNavigationView tabs = screen.findViewById(R.id.bottom_navigation);
            screen.navigateToSubPage(new CameraPrefsFragment(), screen.getString(R.string.tour_camera), "");
            drawFrames(screen, 16);
            assertEquals(1, screen.getSupportFragmentManager().getBackStackEntryCount());
            tabs.setSelectedItemId(R.id.nav_system);
            drawFrames(screen, 5);
            tabs.setSelectedItemId(R.id.nav_home);
            drawFrames(screen, 44);
            assertCentredHome(screen);
        }
    }

    private static void assertCentredHome(SettingsActivity screen) {
        assertEquals(R.id.nav_home, screen.getCurrentTabId());
        assertEquals(0, screen.getSupportFragmentManager().getBackStackEntryCount());
        View page = screen.findViewById(R.id.home_scroll);
        assertTrue(page.isShown());
        assertEquals("Home must not retain the outgoing detail shift", 0f, page.getTranslationX(), .5f);
        assertEquals(1f, page.getAlpha(), .01f);
        Rect viewport = visible(screen.findViewById(R.id.fragment_container));
        Rect card = visible(screen.findViewById(R.id.home_hero_card));
        assertEquals("Equal side margins", card.left - viewport.left, viewport.right - card.right, 1);
    }

    // Fragment animations start on pre-draw. Checking the settled layout alone misses
    // a translated page whose measured width and left margin are still correct.
    private static void drawFrames(SettingsActivity screen, int count) {
        View root = screen.getWindow().getDecorView();
        Bitmap buffer = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas = new Canvas(buffer);
            for (int i = 0; i < count; i++) {
                Shadows.shadowOf(Looper.getMainLooper()).idleFor(16, TimeUnit.MILLISECONDS);
                screen.getSupportFragmentManager().executePendingTransactions();
                root.draw(canvas);
            }
        } finally {
            buffer.recycle();
        }
    }

    private static void prepareNavigation() {
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16));
        ShadowChoreographer.setPaused(true);
        // SESL uses AndroidX springs even for open(false). Its cached frame scheduler
        // must not point to the previous test's discarded Robolectric display.
        ThreadLocal<?> scheduler = org.robolectric.util.ReflectionHelpers.getStaticField(
                androidx.dynamicanimation.animation.AnimationHandler.class, "sAnimatorHandler");
        scheduler.remove();
        Application app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("setup_tour", 0).edit().putBoolean("seen", true).apply();
        app.getSharedPreferences("whats_new", 0).edit().putInt("seen_version", WhatsNew.NOTES_VERSION).apply();
        app.getSharedPreferences("release_alert_settings", 0).edit().putBoolean("asked", true).apply();
        app.getSharedPreferences("coffee_prompt", 0).edit().putBoolean("dismissed", true).apply();
        DecemberSnow.preferences(app).edit().putBoolean("december_snow", false)
                .putBoolean("fireworks_2027", false).apply();
    }

    private static void checkFeatures(boolean wide) {
        prepareNavigation();

        try (var host = Robolectric.buildActivity(SettingsActivity.class).setup().visible()) {
            SettingsActivity screen = host.get();
            settle(screen);
            BottomNavigationView tabs = screen.findViewById(R.id.bottom_navigation);
            View drawer = screen.findViewById(R.id.drawer_destinations);
            View navigation;
            if (wide) {
                assertNotNull(drawer);
                assertEquals(View.GONE, tabs.getVisibility());
                navigation = drawer.findViewWithTag(Integer.valueOf(R.id.nav_system));
                assertNotNull(navigation);
                assertTrue(navigation.performClick());
            } else {
                assertNull(drawer);
                navigation = tabs;
                tabs.setSelectedItemId(R.id.nav_system);
            }
            settle(screen);
            assertEquals(R.id.nav_system, screen.getCurrentTabId());
            View dock = screen.findViewById(R.id.feature_search_dock);
            if (wide) {
                assertFalse(dock.isShown());
            } else {
                Rect action = visible(dock);
                assertTrue(action.width() >= 48 * screen.getResources().getDisplayMetrics().density);
                assertFalse(Rect.intersects(visible(tabs), action));
                assertEquals(visible(tabs).centerY(), action.centerY(), 1);
                assertTrue(dock.performClick());
                settle(screen);
                AppsFragment apps = (AppsFragment)screen.getSupportFragmentManager()
                        .findFragmentByTag(FlavorUiBridge.tagForTab(R.id.nav_system));
                assertTrue(apps.isSearching());
                assertTrue(dock.performClick());
                settle(screen);
                assertFalse(apps.isSearching());
            }
            // Finish the real collapse before sampling the pinned position.
            com.google.android.material.appbar.AppBarLayout appBar = screen.findViewById(R.id.app_bar);
            appBar.setExpanded(false, false);
            settle(screen);
            Toolbar bar = screen.findViewById(R.id.toolbar);
            ScrollHeader backing = screen.findViewById(R.id.scroll_header);
            Rect fixed = visible(bar);
            Rect navBounds = visible(navigation);
            if (wide) {
                assertTrue("Features selected in the drawer", navigation.isSelected());
                boolean rtl = navigation.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
                assertTrue("Drawer and detail must occupy separate columns",
                        rtl ? fixed.right <= navBounds.left : navBounds.right <= fixed.left);
            } else {
                assertEquals(R.id.nav_system, tabs.getSelectedItemId());
                assertTrue("Bottom tabs must stay below the header", navBounds.top >= fixed.bottom);
            }
            AppsFragment features = (AppsFragment) screen.getSupportFragmentManager()
                    .findFragmentByTag(FlavorUiBridge.tagForTab(R.id.nav_system));
            assertNotNull(features);
            RecyclerView list = features.getListView();
            if (wide) {
                assertTrue("The persistent drawer should open with its labels",
                        screen.findViewById(R.id.drawer_label).isShown());
            }
            assertTrue("The Features page must be scrollable", list.canScrollVertically(1));
            for (int delta : new int[]{260, -120}) {
                list.scrollBy(0, delta);
                settle(screen);
                assertTrue("The test must actually move the list", list.canScrollVertically(-1));
                assertEquals("The toolbar stays pinned", fixed, visible(bar));
                assertEquals("The opaque backing covers the toolbar", fixed, visible(backing));
                assertEquals("Navigation must not move with the list", navBounds, visible(navigation));
                assertTrue("The list has a usable viewport", visible(list).bottom > fixed.bottom);
            }
            if (wide) {
                screen.navigateToSubPage(new CameraPrefsFragment(), screen.getString(R.string.tour_camera), "");
                settle(screen);
                android.widget.LinearLayout index = screen.findViewById(R.id.drawer_topics);
                assertFalse(Rect.intersects(visible(index), visible(screen.findViewById(R.id.fragment_container))));
                android.widget.TextView next = null;
                for (int i = 1; i < index.getChildCount(); i++) {
                    android.widget.TextView row = (android.widget.TextView) index.getChildAt(i);
                    if (screen.getString(R.string.tour_gallery).contentEquals(row.getText())) next = row;
                }
                assertNotNull(next);
                assertTrue(next.performClick());
                settle(screen);
                var manager = screen.getSupportFragmentManager();
                assertEquals(1, manager.getBackStackEntryCount());
                assertEquals(screen.getString(R.string.tour_gallery), manager.getBackStackEntryAt(0).getName());
            }
        }
    }
}
