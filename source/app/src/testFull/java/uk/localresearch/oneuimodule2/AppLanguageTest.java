package uk.localresearch.oneuimodule2;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.LocaleList;
import android.view.View;
import android.widget.ListView;

import androidx.appcompat.app.AlertDialog;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

import java.util.Collections;
import java.util.Locale;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 35, application = Application.class)
public class AppLanguageTest {
    @Test public void regionalVariantsUseLocalCopyAndKeepEnglishRoutesSearchable() {
        Context base = RuntimeEnvironment.getApplication();
        for (String tag : new String[] {"ar-EG", "hi-IN", "bn-IN", "mr-IN", "te-IN", "ta-IN"}) {
            Locale locale = Locale.forLanguageTag(tag);
            Configuration config = new Configuration(base.getResources().getConfiguration());
            config.setLocales(new LocaleList(locale));
            Context context = base.createConfigurationContext(config);
            Resources res = context.getResources();
            assertEquals(tag, tag.startsWith("ar") ? View.LAYOUT_DIRECTION_RTL
                    : View.LAYOUT_DIRECTION_LTR, res.getConfiguration().getLayoutDirection());
            assertNotEquals(tag, "Home", context.getString(R.string.sesl_nav_home));
            assertNotEquals(tag, "App language", context.getString(R.string.app_language));
            assertEquals(tag, "OneUi Pro", context.getString(R.string.app_label));
            assertTrue(tag, context.getString(R.string.headline_trust, "OneUi Pro").contains("OneUi Pro"));
            assertNotEquals(tag, "Updates & Privacy", UiLabels.text(context, "Updates & Privacy"));
            android.util.TypedValue chevron = new android.util.TypedValue();
            res.getValue(R.drawable.nav_chevron, chevron, true);
            assertEquals(tag, tag.startsWith("ar") ? R.drawable.ic_oui_keyboard_arrow_left
                    : R.drawable.ic_oui_keyboard_arrow_right, chevron.resourceId);
            String label = UiLabels.text(context, "Getting started");
            assertNotEquals(tag, "Getting started", label);
            for (String term : new String[] {label, "Getting started"}) {
                assertTrue(tag + " " + term, FeatureSearch.find(context, term, false, Collections.emptyMap())
                        .stream().anyMatch(row -> row.title.equals("Getting started")));
            }
            for (int n : new int[] {0, 1, 2, 4, 12, 100}) {
                String text = res.getQuantityString(R.plurals.restart_now, n, n);
                assertFalse(tag + " " + n, text.isEmpty() || text.contains("%d") || text.startsWith("Restart "));
            }
            String body = context.getString(R.string.tour_root, "example.test");
            assertTrue(tag, body.contains("example.test") && body.contains("\n\n"));
            String preview = context.getString(R.string.auto_preview, "OneUi Pro", 5);
            assertTrue(tag, preview.contains("OneUi Pro") && !preview.contains("%"));
        }
    }

    @Test @Config(qualifiers = "ar-rEG-ldrtl-w360dp-h760dp-night-xhdpi")
    public void narrowArabicSettingsOfferTheSameLanguagesAsTheSystem() {
        checkChooser(true);
    }

    @Test @Config(qualifiers = "hi-rIN-w800dp-h960dp-notnight-xhdpi")
    public void tabletHindiSettingsOfferNativeNames() {
        checkChooser(false);
    }

    private void checkChooser(boolean rtl) {
        FullNavigationTest screen = new FullNavigationTest();
        try {
            screen.boot();
            SettingsActivity activity = screen.a;
            activity.selectTab(R.id.nav_tools);
            screen.idle();
            assertEquals(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR,
                    activity.getWindow().getDecorView().getLayoutDirection());
            String heading = activity.getString(R.string.app_language);
            assertNotEquals("App language", heading);
            screen.click(heading);
            AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
            assertTrue(dialog.isShowing());
            ListView list = dialog.getListView();
            assertEquals(9, list.getCount());
            for (int i = 0; i < list.getCount(); i++) {
                assertEquals(AppLanguage.label(activity, AppLanguage.TAGS[i]), list.getItemAtPosition(i));
            }
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
            screen.idle();
            assertFalse(dialog.isShowing());
            assertTrue(screen.current() instanceof ToolsPrefsFragment);
            screen.click(activity.getString(R.string.menu_updates));
            assertTrue(screen.current().getPreferenceScreen().getPreferenceCount() > 0);
        } finally {
            screen.release();
        }
    }
}
