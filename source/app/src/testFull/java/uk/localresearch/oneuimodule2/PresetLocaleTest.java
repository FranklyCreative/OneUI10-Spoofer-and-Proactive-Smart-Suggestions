package uk.localresearch.oneuimodule2;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import android.os.LocaleList;
import android.view.View;
import android.widget.EditText;

import androidx.preference.Preference;
import androidx.preference.PreferenceGroupAdapter;
import androidx.recyclerview.widget.RecyclerView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowToast;

import java.util.Collections;
import java.util.Locale;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@org.robolectric.annotation.Config(sdk = 35, application = Application.class)
public class PresetLocaleTest {
    @Test public void translatedPresetNamesAndEnglishQueriesReachTheSameSwitch() {
        Context base = RuntimeEnvironment.getApplication();
        for (String tag : AppLanguage.TAGS) {
            if (tag.isEmpty()) continue;
            Configuration config = new Configuration(base.getResources().getConfiguration());
            config.setLocales(new LocaleList(Locale.forLanguageTag(tag)));
            Context context = base.createConfigurationContext(config);
            checkPreset(context, "aiselect", "Enable AI Select & Ask Bixby",
                    R.string.ui_enable_ai_select_ask_bixby);
            checkPreset(context, "bixby", "Bixby AI & Voice Wakeup",
                    R.string.ui_bixby_ai_voice_wakeup);
            checkPreset(context, "galaxy_ai_more", "Enable Call, Browsing, Interpreter & Video AI",
                    R.string.ui_enable_call_browsing_interpreter_video_ai);
            checkPreset(context, "gemini_agent", "Google app model spoof",
                    R.string.ui_google_app_model_spoof);
            checkPreset(context, "writing_assist", "Writing Assist (Keyboard, SCS & IntelliVoice)",
                    R.string.ui_writing_assist_keyboard_scs_intellivoice);
            checkPreset(context, "transcript_assist", "Transcript Assist (Voice Recorder)",
                    R.string.ui_transcript_assist_voice_recorder);
            checkPreset(context, "test", "Standalone Spoof Check App",
                    R.string.ui_standalone_spoof_check_app);
            checkPreset(context, "camera", "Clock & Weather",
                    R.string.ui_clock_weather);
            checkPreset(context, "goodlock", "Good Lock & Modules",
                    R.string.ui_good_lock_modules);
            checkPreset(context, "samsungapps", "Samsung Apps",
                    R.string.ui_samsung_apps);
            checkPreset(context, "smart_view", "Smart View & Cast (AI-safe)",
                    R.string.ui_smart_view_cast_ai_safe);
            checkPreset(context, "edge_panel", "Edge panel add-ons (AI-safe)",
                    R.string.ui_edge_panel_add_ons_ai_safe);
        }
    }

    private static void checkPreset(Context context, String preset, String route, int label) {
        String translated = context.getString(label);
        String description = context.getResources().getConfiguration().getLocales() + " " + route;
        assertEquals(description, translated, UiLabels.text(context, route));
        for (String query : new String[] {translated, route}) {
            assertTrue(description + " via " + query,
                    FeatureSearch.find(context, query, false, Collections.emptyMap()).stream()
                            .anyMatch(hit -> (Config.K_PRESET_PREFIX + preset).equals(hit.key)
                                    && route.equals(hit.targetRow())));
        }
    }

    @Test @org.robolectric.annotation.Config(qualifiers = "hi-rIN-w344dp-h882dp-night-xhdpi")
    public void proactiveHeadersFollowTheNewLocaleOnUnfoldAndBack() {
        FullNavigationTest ui = new FullNavigationTest();
        try {
            ui.boot();
            ui.a.navigateToSubPage(new BetaFeaturesFragment(), "Galaxy Labs", "");
            ui.idle();
            String assistance = ui.a.getString(R.string.proactive_toggle_title);
            String allowlist = ui.a.getString(R.string.proactive_allowlist_title);
            ui.click(assistance);
            ui.click(allowlist);
            assertEquals(allowlist, ui.a.getSupportActionBar().getTitle().toString());

            ui.resize("ar-rEG-ldrtl-w744dp-h844dp-night-xhdpi");
            assertTrue(ui.current() instanceof ProactiveAssistanceFragment.AllowlistSubFragment);
            assertNotEquals(allowlist, ui.a.getString(R.string.proactive_allowlist_title));
            assertEquals(ui.a.getString(R.string.proactive_allowlist_title),
                    ui.a.getSupportActionBar().getTitle().toString());
            ui.a.getOnBackPressedDispatcher().onBackPressed();
            ui.idle();
            assertTrue(ui.current() instanceof ProactiveAssistanceFragment);
            assertNotEquals(assistance, ui.a.getString(R.string.proactive_toggle_title));
            assertEquals(ui.a.getString(R.string.proactive_toggle_title),
                    ui.a.getSupportActionBar().getTitle().toString());
        } finally {
            ui.release();
        }
    }

    @Test @org.robolectric.annotation.Config(qualifiers = "en-rGB-w344dp-h882dp-night-xhdpi")
    public void pendingPresetOpensInArabicAfterUnfoldAndBackRestoresTheEnglishQuery() {
        FullNavigationTest ui = new FullNavigationTest();
        try {
            ui.boot();
            String route = "Clock & Weather";
            assertTrue(FlavorUiBridge.handleToolbarOptionsItem(ui.a, R.id.action_find_feature));
            ui.idle();
            ((EditText) ui.a.findViewById(R.id.apps_search)).setText(route);
            ui.idle();

            // Recreate between committing the destination and its first layout.
            Preference hit = ui.find(ui.current().getPreferenceScreen(), route);
            assertNotNull(hit);
            assertNotNull(hit.getOnPreferenceClickListener());
            assertTrue(hit.getOnPreferenceClickListener().onPreferenceClick(hit));
            ui.a.getSupportFragmentManager().executePendingTransactions();
            assertEquals(route, ui.current().requireArguments().getString("search_row"));
            ui.resize("ar-rEG-ldrtl-w744dp-h844dp-night-xhdpi");
            ui.idle();

            assertTrue(ui.current() instanceof AppPresetsSubFragment);
            assertEquals(View.LAYOUT_DIRECTION_RTL, ui.current().requireView().getLayoutDirection());
            String translated = ui.a.getString(R.string.ui_clock_weather);
            assertNotEquals(route, translated);
            assertFalse(ui.current().requireArguments().containsKey("search_row"));
            assertNotEquals(ui.a.getString(R.string.ui_this_option_is_unavailable_on_this_device),
                    ShadowToast.getTextOfLatestToast());
            Preference row = ui.find(ui.current().getPreferenceScreen(), translated);
            assertNotNull(row);
            RecyclerView list = ui.current().getListView();
            PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) list.getAdapter();
            int position = adapter.getPreferenceAdapterPosition(row);
            assertTrue(position >= 0);
            assertNotNull(list.findViewHolderForAdapterPosition(position));

            ui.a.getOnBackPressedDispatcher().onBackPressed();
            ui.idle();
            assertTrue(ui.current().hasOpenSearch());
            assertEquals(route, ((EditText) ui.a.findViewById(R.id.apps_search)).getText().toString());
            assertNotNull(ui.find(ui.current().getPreferenceScreen(), translated));
        } finally {
            ui.release();
        }
    }
}
