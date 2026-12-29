package uk.localresearch.oneuimodule2;

import static org.junit.Assert.*;

import android.app.Application;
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

    private static Rect visible(View v) {
        Rect area = new Rect();
        assertTrue("View must have a visible area " + v, v.isShown() && v.getGlobalVisibleRect(area));
        assertFalse(area.isEmpty());
        return area;
    }

    private static void settle(SettingsActivity screen) {
        for (int i = 0; i < 3; i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(180, TimeUnit.MILLISECONDS);
            screen.getSupportFragmentManager().executePendingTransactions();
        }
    }

    private static void checkFeatures(boolean wide) {
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16));
        ShadowChoreographer.setPaused(true);
        Application app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("setup_tour", 0).edit().putBoolean("seen", true).apply();
        app.getSharedPreferences("whats_new", 0).edit().putInt("seen_version", WhatsNew.NOTES_VERSION).apply();
        app.getSharedPreferences("release_alert_settings", 0).edit().putBoolean("asked", true).apply();
        app.getSharedPreferences("coffee_prompt", 0).edit().putBoolean("dismissed", true).apply();
        DecemberSnow.preferences(app).edit().putBoolean("december_snow", false).apply();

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
                assertTrue("Drawer and detail must occupy separate columns", navBounds.right <= fixed.left);
            } else {
                assertEquals(R.id.nav_system, tabs.getSelectedItemId());
                assertTrue("Bottom tabs must stay below the header", navBounds.top >= fixed.bottom);
            }
            AppsFragment features = (AppsFragment) screen.getSupportFragmentManager()
                    .findFragmentByTag(FlavorUiBridge.tagForTab(R.id.nav_system));
            assertNotNull(features);
            RecyclerView list = features.getListView();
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
        }
    }
}
