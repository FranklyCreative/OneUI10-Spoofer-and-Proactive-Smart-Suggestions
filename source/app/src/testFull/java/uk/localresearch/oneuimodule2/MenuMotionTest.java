package uk.localresearch.oneuimodule2;

import static org.junit.Assert.*;

import android.app.Application;
import android.os.Looper;
import android.view.View;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import java.util.HashSet;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = Application.class, qualifiers = "en-rGB-w384dp-h832dp-xhdpi")
public class MenuMotionTest {
    private void settle(FragmentManager manager) {
        manager.executePendingTransactions();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(550, TimeUnit.MILLISECONDS);
        manager.executePendingTransactions();
    }

    private void checkDestination(FragmentManager manager, String expected) {
        HashSet<String> tags = new HashSet<>();
        int visible = 0;
        for (Fragment page : manager.getFragments()) {
            if (page.getId() != R.id.fragment_container) continue;
            assertTrue("Each tab created once", tags.add(page.getTag()));
            if (!page.isHidden()) {
                visible++;
                assertEquals(expected, page.getTag());
                assertEquals(View.VISIBLE, page.requireView().getVisibility());
                assertEquals(1f, page.requireView().getAlpha(), .01f);
                assertEquals(0f, page.requireView().getTranslationX(), .5f);
            } else if (page.getView() != null) {
                assertFalse("Outgoing page left visible", page.requireView().isShown());
            }
        }
        assertEquals(1, visible);
    }

    @Test public void fastTapsKeepOnlyLatestTabAndOneCopyOfTheTool() {
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        try {
            SettingsActivity screen = controller.get();
            FragmentManager fm = screen.getSupportFragmentManager();
            settle(fm);
            Fragment home = fm.findFragmentByTag(FlavorUiBridge.tagForTab(R.id.nav_home));
            assertNotNull(home);
            com.google.android.material.bottomnavigation.BottomNavigationView tabs =
                    screen.findViewById(R.id.bottom_navigation);
            tabs.setSelectedItemId(R.id.nav_system);
            tabs.setSelectedItemId(R.id.nav_home);
            tabs.setSelectedItemId(R.id.nav_system);
            tabs.setSelectedItemId(R.id.nav_tools);
            settle(fm);
            checkDestination(fm, FlavorUiBridge.tagForTab(R.id.nav_tools));
            assertEquals(R.id.nav_tools, screen.getCurrentTabId());
            screen.navigateToSubPage(new DemoPage(), "Detail", "");
            screen.navigateToSubPage(new DemoPage(), "Detail", "");
            settle(fm);
            assertEquals(1, fm.getBackStackEntryCount());
            assertTrue(screen.isInSubPage());
            screen.getOnBackPressedDispatcher().onBackPressed();
            settle(fm);
            checkDestination(fm, FlavorUiBridge.tagForTab(R.id.nav_tools));
            screen.selectTab(R.id.nav_home);
            settle(fm);
            checkDestination(fm, home.getTag());
            assertSame(home, fm.findFragmentByTag(home.getTag()));
        } finally {
            controller.pause().stop().destroy();
        }
    }

    @Test @Config(qualifiers = "ar-rEG-ldrtl-w760dp-h690dp-xhdpi")
    public void rtlFoldOpensAndReturnsToTheSameToolList() {
        fastTapsKeepOnlyLatestTabAndOneCopyOfTheTool();
    }

    @Test public void rapidDetailTabAndBackRequestsUseTheCommittedDestination() {
        var controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        try {
            SettingsActivity screen = controller.get();
            FragmentManager fm = screen.getSupportFragmentManager();
            settle(fm);
            // No idle or transaction flush between the two requests in each pair.
            screen.navigateToSubPage(new DemoPage(), "Detail", "");
            screen.getOnBackPressedDispatcher().onBackPressed();
            settle(fm);
            assertFalse(screen.isFinishing());
            assertEquals(0, fm.getBackStackEntryCount());
            checkDestination(fm, FlavorUiBridge.tagForTab(R.id.nav_home));

            screen.navigateToSubPage(new DemoPage(), "Detail", "");
            screen.selectTab(R.id.nav_tools);
            settle(fm);
            assertEquals(0, fm.getBackStackEntryCount());
            checkDestination(fm, FlavorUiBridge.tagForTab(R.id.nav_tools));

            DemoPage detail = new DemoPage();
            screen.selectTab(R.id.nav_system);
            screen.navigateToSubPage(detail, "Selected tool", "");
            settle(fm);
            assertEquals(1, fm.getBackStackEntryCount());
            assertTrue(detail.isAdded());
            checkDestination(fm, detail.getTag());
            screen.getOnBackPressedDispatcher().onBackPressed();
            settle(fm);
            assertEquals(0, fm.getBackStackEntryCount());
            checkDestination(fm, FlavorUiBridge.tagForTab(R.id.nav_system));
        } finally {
            controller.pause().stop().destroy();
        }
    }

    @Test @Config(qualifiers = "ar-rEG-ldrtl-w384dp-h832dp-xhdpi")
    public void smartRepliesRapidTapsNeedOneBackWithAndWithoutMotion() {
        var controller = Robolectric.buildActivity(SuggestionsSettingsActivity.class).setup();
        try {
            SuggestionsSettingsActivity screen = controller.get();
            FragmentManager fm = screen.getSupportFragmentManager();
            settle(fm);
            Fragment root = fm.findFragmentById(R.id.suggestions_fragment_container);
            assertTrue(root instanceof SuggestionsPrefsFragment);
            for (float scale : new float[]{1f, 0f}) {
                durationScale(scale);
                Fragment rules = new SuggestionsPrefsFragment.GatesLimitsSubFragment();
                screen.pushSubPage(rules, "Rules", "");
                screen.pushSubPage(new SuggestionsPrefsFragment.GatesLimitsSubFragment(), "Rules", "");
                settle(fm);
                assertEquals(1, fm.getBackStackEntryCount());
                assertSame(rules, fm.findFragmentById(R.id.suggestions_fragment_container));
                assertEquals(1f, rules.requireView().getAlpha(), .01f);
                assertEquals(0f, rules.requireView().getTranslationX(), .5f);
                screen.onSupportNavigateUp();
                settle(fm);
                assertEquals(0, fm.getBackStackEntryCount());
                assertSame(root, fm.findFragmentById(R.id.suggestions_fragment_container));
                assertTrue(root.requireView().isShown());
            }
            screen.pushSubPage(new SuggestionsPrefsFragment.GatesLimitsSubFragment(), "Rules", "");
            screen.onSupportNavigateUp();
            settle(fm);
            assertFalse(screen.isFinishing());
            assertEquals(0, fm.getBackStackEntryCount());
            assertSame(root, fm.findFragmentById(R.id.suggestions_fragment_container));
        } finally {
            durationScale(1f);
            controller.pause().stop().destroy();
        }
    }

    @Test public void nativeRootScrollersFollowTheCurrentPageOnly() {
        var controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        try {
            SettingsActivity screen = controller.get();
            FragmentManager fm = screen.getSupportFragmentManager();
            settle(fm);
            ScrollHeader header = screen.findViewById(R.id.scroll_header);
            View home = screen.findViewById(R.id.home_scroll);
            android.view.ViewGroup column = screen.findViewById(R.id.content_column);
            android.view.ViewGroup pages = screen.findViewById(R.id.fragment_container);
            assertTrue("The scrolling content cannot draw over the master switch",
                    pages.getClipChildren() && column.getClipChildren());
            assertSame(home, org.robolectric.util.ReflectionHelpers.getField(header, "scroll"));
            for (Fragment page : new Fragment[]{new CompanionMatrixFragment(), new ScopeChecklistFragment()}) {
                screen.navigateToSubPage(page, "Details", "");
                settle(fm);
                assertSame(page.requireView(), org.robolectric.util.ReflectionHelpers.getField(header, "scroll"));
                screen.getOnBackPressedDispatcher().onBackPressed();
                settle(fm);
                checkDestination(fm, FlavorUiBridge.tagForTab(R.id.nav_home));
                assertSame(screen.findViewById(R.id.home_scroll),
                        org.robolectric.util.ReflectionHelpers.getField(header, "scroll"));
            }
        } finally {
            controller.pause().stop().destroy();
        }
    }

    @Test public void smartRepliesBindsTheRootDetailAndRestoredList() {
        var controller = Robolectric.buildActivity(SuggestionsSettingsActivity.class).setup();
        try {
            SuggestionsSettingsActivity screen = controller.get();
            FragmentManager fm = screen.getSupportFragmentManager();
            ScrollHeader header = screen.findViewById(R.id.scroll_header);
            for (int i = 0; i < 3; i++) {
                settle(fm);
                var prefs = (androidx.preference.PreferenceFragmentCompat)
                        fm.findFragmentById(R.id.suggestions_fragment_container);
                assertNotNull(prefs);
                assertSame(prefs.getListView(), org.robolectric.util.ReflectionHelpers.getField(header, "scroll"));
                assertEquals(View.VISIBLE, header.getVisibility());
                if (i == 0) screen.pushSubPage(new SuggestionsPrefsFragment.GatesLimitsSubFragment(), "Rules", "");
                if (i == 1) fm.popBackStackImmediate();
            }
        } finally {
            controller.pause().stop().destroy();
        }
    }

    private static void frames(int count) {
        for (int i = 0; i < count; i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(16, TimeUnit.MILLISECONDS);
        }
    }

    private static void durationScale(float scale) {
        org.robolectric.util.ReflectionHelpers.callStaticMethod(android.animation.ValueAnimator.class,
                "setDurationScale", org.robolectric.util.ReflectionHelpers.ClassParameter.from(float.class, scale));
    }

    @Test public void saverKeepsTabsAndDetailsStationaryWithNormalAndroidMotion() {
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        durationScale(1f);
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup().visible()) {
            var screen = controller.get();
            var fm = screen.getSupportFragmentManager();
            var power = screen.getSystemService(android.os.PowerManager.class);
            boolean original = power.isPowerSaveMode();
            try {
                frames(10);
                Shadows.shadowOf(power).setIsPowerSaveMode(true);
                assertTrue(android.animation.ValueAnimator.areAnimatorsEnabled());
                var tabs = (com.google.android.material.bottomnavigation.BottomNavigationView)
                        screen.findViewById(R.id.bottom_navigation);
                tabs.setSelectedItemId(R.id.nav_tools);
                frames(4);
                checkDestination(fm, FlavorUiBridge.tagForTab(R.id.nav_tools));
                var detail = new DemoPage();
                screen.navigateToSubPage(detail, "Detail", "");
                frames(4);
                assertTrue(detail.requireView().isShown());
                assertNull(detail.requireView().getAnimation());
                assertEquals(1f, detail.requireView().getAlpha(), .01f);
                assertEquals(0f, detail.requireView().getTranslationX(), .01f);
                screen.getOnBackPressedDispatcher().onBackPressed();
                frames(4);
                checkDestination(fm, FlavorUiBridge.tagForTab(R.id.nav_tools));
                assertTrue(power.isPowerSaveMode());
            } finally {
                Shadows.shadowOf(power).setIsPowerSaveMode(original);
            }
        }
    }

    @Test public void interruptedFadeReturnsToReadablePageEvenWithMotionDisabled() {
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        durationScale(1f);
        ActivityController<SettingsActivity> controller = Robolectric.buildActivity(SettingsActivity.class).setup();
        try {
            SettingsActivity screen = controller.get();
            FragmentManager fm = screen.getSupportFragmentManager();
            com.google.android.material.bottomnavigation.BottomNavigationView tabs =
                    screen.findViewById(R.id.bottom_navigation);
            frames(5);
            checkDestination(fm, FlavorUiBridge.tagForTab(R.id.nav_home));
            tabs.setSelectedItemId(R.id.nav_system);
            frames(4);
            tabs.setSelectedItemId(R.id.nav_tools);
            for (int frame = 0; frame < 12; frame++) {
                frames(1);
                int legiblePages = 0;
                for (Fragment page : fm.getFragments()) {
                    View view = page.getView();
                    if (page.getId() == R.id.fragment_container && view != null
                            && view.isShown() && view.getAlpha() > .10f) legiblePages++;
                }
                assertTrue("Overlapping menu text on frame " + frame, legiblePages <= 1);
            }
            frames(24);
            checkDestination(fm, FlavorUiBridge.tagForTab(R.id.nav_tools));
            // A search result can take the non-animated route to a previously faded tab.
            screen.selectTab(R.id.nav_home);
            frames(5);
            checkDestination(fm, FlavorUiBridge.tagForTab(R.id.nav_home));
            durationScale(0f);
            assertFalse(android.animation.ValueAnimator.areAnimatorsEnabled());
            tabs.setSelectedItemId(R.id.nav_tools);
            frames(6);
            checkDestination(fm, FlavorUiBridge.tagForTab(R.id.nav_tools));
        } finally {
            durationScale(1f);
            controller.pause().stop().destroy();
        }
    }

    public static class DemoPage extends Fragment {
        public DemoPage() { super(android.R.layout.simple_list_item_1); }
    }
}
