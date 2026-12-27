package uk.localresearch.oneuimodule2;

import static org.junit.Assert.*;

import android.app.Application;
import android.view.View;
import androidx.preference.Preference;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowBuild;

/** Exercise the real language resources and navigation on both displays of a Fold. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 35, application = Application.class)
public class LocalisedFoldTest {
    @Test @Config(qualifiers = "ar-rEG-ldrtl-w344dp-h882dp-night-xhdpi")
    public void arabic() { check("ar-rEG-ldrtl"); }

    @Test @Config(qualifiers = "hi-rIN-w344dp-h882dp-notnight-xhdpi")
    public void hindi() { check("hi-rIN"); }

    @Test @Config(qualifiers = "bn-rBD-w344dp-h882dp-night-xhdpi")
    public void bengali() { check("bn-rBD"); }

    @Test @Config(qualifiers = "mr-rIN-w344dp-h882dp-notnight-xhdpi")
    public void marathi() { check("mr-rIN"); }

    @Test @Config(qualifiers = "te-rIN-w344dp-h882dp-night-xhdpi")
    public void telugu() { check("te-rIN"); }

    @Test @Config(qualifiers = "ta-rIN-w344dp-h882dp-notnight-xhdpi")
    public void tamil() { check("ta-rIN"); }

    private static int checkBarLabels(View node) {
        if (!node.isShown()) return 0;
        if (node instanceof android.widget.TextView) {
            android.widget.TextView label = (android.widget.TextView)node;
            android.text.Layout layout = label.getLayout();
            if (layout == null || label.getText().length() == 0) return 0;
            for (int i = 0; i < layout.getLineCount(); i++) {
                assertEquals("Clipped navigation label " + label.getText(), 0, layout.getEllipsisCount(i));
            }
            return 1;
        }
        int labels = 0;
        if (node instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup)node;
            for (int i = 0; i < group.getChildCount(); i++) labels += checkBarLabels(group.getChildAt(i));
        }
        return labels;
    }

    private static void checkRowEdges(FullNavigationTest ui) {
        // Leaving a restored subpage can animate its replacement after the drawer is ready.
        // Advance the virtual clock, keeping the real SESL fragment animation enabled.
        View page = ui.current().requireView();
        for (int i = 0; i < 2 && (page.isLayoutRequested()
                || Math.abs(page.getTranslationX()) > .5f); i++) ui.idle();
        assertEquals("Unfinished horizontal transition", 0f, page.getTranslationX(), .5f);
        View pane = ui.a.findViewById(R.id.settings_content_host);
        android.graphics.Rect bounds = new android.graphics.Rect();
        assertTrue("Settings pane visible", pane.getGlobalVisibleRect(bounds));
        android.view.ViewGroup list = ui.current().getListView();
        android.graphics.Rect visible = new android.graphics.Rect();
        assertTrue("Preference list visible", list.getGlobalVisibleRect(visible));
        assertEquals("Preference list width", list.getWidth(), visible.width(), 1);
        int rows = 0;
        for (int i = 0; i < list.getChildCount(); i++) {
            View row = list.getChildAt(i);
            if (!row.isShown() || row.getWidth() == 0 || row.getHeight() == 0) continue;
            int[] pos = new int[2];
            row.getLocationOnScreen(pos);
            if (pos[1] >= visible.bottom || pos[1] + row.getHeight() <= visible.top) continue;
            android.graphics.Rect shown = new android.graphics.Rect();
            assertTrue("Row visible " + i, row.getGlobalVisibleRect(shown));
            assertEquals("Clipped preference row " + i, row.getWidth(), shown.width(), 1);
            assertTrue("Row crosses pane " + i, shown.left >= bounds.left && shown.right <= bounds.right);
            rows++;
        }
        assertTrue("Missing visible preference rows", rows > 0);
    }

    private void check(String qualifier) {
        String language = qualifier.substring(0,2);
        int expected = language.equals("ar") ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR;
        ShadowBuild.setManufacturer("samsung");
        FullNavigationTest ui = new FullNavigationTest();
        try {
            ui.boot();
            checkBarLabels(ui.a.findViewById(R.id.bottom_navigation));
            ui.a.selectTab(R.id.nav_system);
            ui.idle();
            checkBarLabels(ui.a.findViewById(R.id.bottom_navigation));
            ui.sample(false);
            ui.idle();
            assertEquals(language, ui.a.getResources().getConfiguration().getLocales().get(0).getLanguage());
            assertEquals(expected, ui.a.getWindow().getDecorView().getLayoutDirection());
            ui.assertSampleWithinPane();
            checkRowEdges(ui);
            ui.render("customise-" + language);
            assertTrue(checkBarLabels(ui.a.findViewById(R.id.bottom_navigation)) >= 4);
            assertEquals(ui.a.getString(R.string.features_tab),
                    ui.a.findViewById(R.id.nav_system).getContentDescription().toString());
            assertEquals(ui.a.getString(R.string.customise_tab),
                    ui.a.findViewById(R.id.nav_customise).getContentDescription().toString());
            assertEquals(ui.a.getString(R.string.settings_tab),
                    ui.a.findViewById(R.id.nav_tools).getContentDescription().toString());
            String snow = ui.a.getString(R.string.snow_title);
            assertNotEquals("December snow", snow);
            assertNotNull(ui.find(ui.current().getPreferenceScreen(), snow));

            // Use the actual row. No root prompt, settings write, app launch or restart.
            ui.click(UiLabels.text(ui.a, PermanentOption.HEADLINE.title));
            assertTrue(ui.current() instanceof GalaxyHeadlineFragment);
            String use = ui.a.getString(R.string.ui_use_galaxy_headline);
            assertNotEquals("Use Galaxy Headline", use);
            Preference title = ui.find(ui.current().getPreferenceScreen(), use);
            assertNotNull(title);
            ui.resize(qualifier + "-w744dp-h844dp-notnight-xhdpi");
            assertEquals(expected, ui.a.getWindow().getDecorView().getLayoutDirection());
            assertTrue(ui.current() instanceof GalaxyHeadlineFragment);
            assertNotNull(ui.find(ui.current().getPreferenceScreen(), use));

            ui.a.selectTab(R.id.nav_tools);
            ui.idle();
            assertTrue(ui.current() instanceof ToolsPrefsFragment);
            assertNotNull(ui.find(ui.current().getPreferenceScreen(), ui.a.getString(R.string.app_language)));
            checkRowEdges(ui);
            ui.render("settings-" + language);
            BaseSeslPrefsFragment settings = ui.current();
            ui.click(ui.a.getString(R.string.menu_updates));
            assertNotSame(settings, ui.current());
            assertTrue(ui.current().getPreferenceScreen().getPreferenceCount() > 0);
            ui.resize(qualifier + "-w320dp-h755dp-night-xhdpi");
            ui.a.selectTab(R.id.nav_tools);
            ui.idle();
            checkRowEdges(ui);
            checkBarLabels(ui.a.findViewById(R.id.bottom_navigation));
        } finally {
            ui.release();
        }
    }
}
