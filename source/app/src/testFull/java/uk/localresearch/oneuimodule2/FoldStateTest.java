package uk.localresearch.oneuimodule2;

import android.app.Application;
import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.DialogFragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroupAdapter;
import androidx.recyclerview.widget.RecyclerView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.*;

/** Recreate the real SESL activity while a task, not just the tab, is in progress. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@org.robolectric.annotation.Config(sdk=35, application=Application.class, qualifiers="w344dp-h882dp-night-xhdpi")
public class FoldStateTest {
    private static final String INNER = "w744dp-h844dp-night-xhdpi";
    private static final String COVER = "w344dp-h882dp-night-xhdpi";
    private final FullNavigationTest ui = new FullNavigationTest();

    @Before public void open() { ui.boot(); }
    @After public void close() { ui.release(); }

    private Dialog editor() {
        DialogFragment editor = (DialogFragment) ui.current().getChildFragmentManager()
                .findFragmentByTag("notification_style");
        assertNotNull(editor);
        assertTrue(editor.requireDialog().isShowing());
        return editor.requireDialog();
    }

    private static String title(View root) {
        return ((TextView) root.findViewById(R.id.sheet_title)).getText().toString();
    }

    @Test public void unsavedBriefReplySurvivesUnfoldAndOnlyAppliesOnRequest() {
        DecemberSnow.preferences(ui.a).edit().putBoolean("short", false).apply();
        ui.sample(true);
        ui.click("Smart Replies");
        Dialog first = editor();
        SwitchCompat toggle = first.findViewById(R.id.preview_brief);
        toggle.setChecked(true);
        LinearLayout replies = first.findViewById(R.id.sheet_chips);
        assertTrue(replies.getChildAt(1).performClick());
        assertEquals("Draft · Maybe later", title(first.getWindow().getDecorView()));

        ui.resize(INNER);
        assertFalse(first.isShowing());
        Dialog next = editor();
        assertTrue(((SwitchCompat) next.findViewById(R.id.preview_brief)).isChecked());
        assertEquals("Draft · Maybe later", title(next.getWindow().getDecorView()));
        assertTrue(DecemberSnow.preferences(ui.a).getBoolean("chips", false));
        assertFalse(DecemberSnow.preferences(ui.a).getBoolean("short", true));
        ui.measure(next.getWindow().getDecorView());

        assertTrue(next.findViewById(R.id.preview_apply).performClick());
        ui.idle();
        assertFalse(next.isShowing());
        assertFalse(DecemberSnow.preferences(ui.a).getBoolean("chips", true));
        assertTrue(DecemberSnow.preferences(ui.a).getBoolean("short", false));
        ui.resize(COVER);
        assertEquals("Draft · Maybe later", title(ui.current().requireView()));
        assertNull(ui.current().getChildFragmentManager().findFragmentByTag("notification_style"));
    }

    @Test public void cancelledActionPreviewKeepsMainDraftAfterSplitWindow() {
        DecemberSnow.preferences(ui.a).edit().putBoolean("short", false).apply();
        ui.sample(false);
        LinearLayout replies = ui.current().requireView().findViewById(R.id.sheet_chips);
        assertTrue(replies.getChildAt(0).performClick());
        ui.click("Action chips");
        LinearLayout chips = editor().findViewById(R.id.sheet_chips);
        assertTrue(chips.getChildAt(1).performClick());
        ui.resize("w320dp-h416dp-night-xhdpi");
        Dialog sheet = editor();
        assertNull(sheet.findViewById(R.id.preview_brief));
        assertEquals("Reminder · Tomorrow at 5 pm", title(sheet.getWindow().getDecorView()));
        ui.measure(sheet.getWindow().getDecorView());
        sheet.cancel();
        ui.idle();
        ui.resize(INNER);
        assertNull(ui.current().getChildFragmentManager().findFragmentByTag("notification_style"));
        assertFalse(DecemberSnow.preferences(ui.a).getBoolean("chips", true));
        assertEquals("Draft · Yes, six works", title(ui.current().requireView()));
    }

    @Test public void searchRestoresSelectionAndFilterAndBackClosesSearchFirst() {
        ui.a.getSpoofPrefs().edit().putBoolean(Config.K_HAPTICS, true).commit();
        assertTrue(FlavorUiBridge.handleToolbarOptionsItem(ui.a, R.id.action_find_feature));
        ui.idle();
        EditText field = ui.a.findViewById(R.id.apps_search);
        field.setText("haptics");
        ((CheckBox) ui.a.findViewById(R.id.apps_selected_only)).setChecked(true);
        field.setSelection(1, 4);
        ui.idle();
        ui.resize(INNER);
        assertTrue(ui.current().hasOpenSearch());
        EditText restored = ui.a.findViewById(R.id.apps_search);
        assertTrue(restored.isShown());
        assertEquals("haptics", restored.getText().toString());
        assertEquals(1, restored.getSelectionStart());
        assertEquals(4, restored.getSelectionEnd());
        assertTrue(((CheckBox) ui.a.findViewById(R.id.apps_selected_only)).isChecked());
        assertNotNull(ui.find(ui.current().getPreferenceScreen(), "HD linear-motor haptics"));
        ui.resize(COVER);
        ui.a.getOnBackPressedDispatcher().onBackPressed();
        ui.idle();
        assertEquals(R.id.nav_system, ui.a.getCurrentTabId());
        assertFalse(ui.current().hasOpenSearch());
        assertFalse(ui.a.findViewById(R.id.apps_controls).isShown());
    }

    @Test public void foldDuringSearchTransitionStillRevealsRequestedRow() {
        String title = "HD linear-motor haptics";
        ToolsPrefsFragment page = new ToolsPrefsFragment();
        Bundle args = new Bundle();
        args.putString("section", FlavorUiBridge.SETTINGS_APPEARANCE);
        args.putString("search_row", title);
        page.setArguments(args);
        ui.a.navigateToSubPage(page, FlavorUiBridge.SETTINGS_APPEARANCE, "Search result");
        ui.a.getSupportFragmentManager().executePendingTransactions();
        assertEquals(title, page.requireArguments().getString("search_row"));
        ui.resize(INNER);
        ui.idle();
        assertTrue(ui.current() instanceof ToolsPrefsFragment);
        assertRevealed(title);
    }

    @Test public void activeLightingPresetIsSearchableAndOpensThePreviewSection() {
        ui.a.getSpoofPrefs().edit().putString(Config.K_HEADLINE_LIGHTING_PRESET, "nowbar").commit();
        assertTrue(FlavorUiBridge.handleToolbarOptionsItem(ui.a, R.id.action_find_feature));
        ui.idle();
        ((EditText) ui.a.findViewById(R.id.apps_search)).setText("headline lighting");
        ((CheckBox) ui.a.findViewById(R.id.apps_selected_only)).setChecked(true);
        ui.idle();
        ui.click("Headline lighting preview");
        ui.idle();
        assertTrue(ui.current() instanceof HeadlineSubFragment);
        assertRevealed("Headline lighting preview");
    }

    private void assertRevealed(String title) {
        assertFalse(ui.current().requireArguments().containsKey("search_row"));
        RecyclerView list = ui.current().getListView();
        PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) list.getAdapter();
        for (int i = 0; i < adapter.getItemCount(); i++) {
            Preference item = adapter.getItem(i);
            if (item != null && title.equals(item.getTitle())) {
                assertNotNull(list.findViewHolderForAdapterPosition(i));
                return;
            }
        }
        fail("No visible result for " + title);
    }
}
