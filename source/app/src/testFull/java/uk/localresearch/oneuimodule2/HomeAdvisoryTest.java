package uk.localresearch.oneuimodule2;

import static org.junit.Assert.*;
import android.app.Application;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = Application.class, qualifiers = "en-rGB-w384dp-h832dp-xhdpi")
public class HomeAdvisoryTest {
    @Test public void onlyOptionalInformationCollapses() {
        assertFalse(FlavorUiBridge.collapseAdvisory(new CompatChecker.DiagnosticTip("warn","Risk","Important",null)));
        assertFalse(FlavorUiBridge.collapseAdvisory(new CompatChecker.DiagnosticTip("info","Action","Details","fix_risky")));
        assertFalse(FlavorUiBridge.collapseAdvisory(new CompatChecker.DiagnosticTip("info","sep_lite","Details",null)));
    }

    @Test public void geminiStartsCompactAndNeverShowsInternalPaths() {
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            View row = LayoutInflater.from(controller.get()).inflate(R.layout.item_sesl_list_row, null);
            var tip = new CompatChecker.DiagnosticTip("info","Gemini Understander is stub-only","version and path",null);
            assertTrue(FlavorUiBridge.collapseAdvisory(tip));
            FlavorUiBridge.bindDisclosure(row, tip);
            TextView sub = row.findViewById(R.id.row_subtitle);
            assertEquals(View.GONE, sub.getVisibility());
            assertTrue(row.performClick());
            assertEquals(View.VISIBLE, sub.getVisibility());
            assertFalse(sub.getText().toString().contains("path"));
            assertTrue(sub.getText().toString().contains("placeholder"));
            assertTrue(row.performClick());
            assertEquals(View.GONE, sub.getVisibility());
        }
    }
}
