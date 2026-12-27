package uk.localresearch.oneuimodule2;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Looper;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.widget.Toolbar;

import com.google.android.material.appbar.AppBarLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;

import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@org.robolectric.annotation.Config(sdk=35, application=Application.class, qualifiers="w700dp-h360dp-land-night-xhdpi")
public class CompactSubPageTest {
    @Test public void smartRepliesStaysCompactWhenOpeningModelSettings() {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
        ActivityController<SuggestionsSettingsActivity> controller =
                Robolectric.buildActivity(SuggestionsSettingsActivity.class).setup().visible();
        try {
            SuggestionsSettingsActivity a = controller.get();
            AppBarLayout bar = a.findViewById(R.id.suggestions_app_bar);
            Toolbar toolbar = a.findViewById(R.id.suggestions_toolbar);
            View page = a.findViewById(R.id.suggestions_fragment_container);
            for (int i = 0; i < 2; i++) {
                if (i == 1) a.pushSubPage(new SuggestionsPrefsFragment.GemmaModelSubFragment(),
                        "Gemma", "On-device model");
                a.getSupportFragmentManager().executePendingTransactions();
                Shadows.shadowOf(Looper.getMainLooper()).idleFor(650, TimeUnit.MILLISECONDS);
                assertTrue(SubUiStyle.compactHeader(bar));
                assertTrue(toolbar.isShown() && toolbar.getHeight() > 0);
                assertTrue(bar.getBottom() > 0);
                assertTrue("The title occupies " + bar.getBottom() + " pixels",
                        bar.getBottom() <= toolbar.getHeight() + SubUiStyle.dp(a, 16));
                assertTrue(page.getHeight() > SubUiStyle.dp(a, 96));
                assertEquals(i == 0, a.findViewById(R.id.suggestions_switch_bar).isShown());
            }
        } finally {
            controller.pause().stop().destroy();
        }
    }

    @Test public void spoofActionsReflowInRtlAtLargeFontWithoutRunningDeviceChecks() {
        Application app = RuntimeEnvironment.getApplication();
        Configuration cfg = new Configuration(app.getResources().getConfiguration());
        cfg.fontScale = 1.4f;
        Context c = new ContextThemeWrapper(app.createConfigurationContext(cfg), R.style.Theme_FeaturesUnlocker);
        View root = LayoutInflater.from(c).inflate(R.layout.activity_spoof_test, null);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        Toolbar toolbar = root.findViewById(R.id.spoof_toolbar);
        TextView copy = root.findViewById(R.id.spoof_copy_btn);
        TextView refresh = root.findViewById(R.id.spoof_refresh_btn);
        AdaptivePairLayout pair = (AdaptivePairLayout) copy.getParent();
        pair.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for (int width : new int[]{200, 640, 200}) {
            int px = SubUiStyle.dp(c, width);
            int height = SubUiStyle.dp(c, 560);
            root.measure(View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, px, height);
            for (TextView button : new TextView[]{copy, refresh}) {
                assertTrue(button.getLeft() >= 0 && button.getRight() <= pair.getWidth());
                assertTrue(button.getHeight() >= SubUiStyle.dp(c, 48));
                assertNotNull(button.getLayout());
                for (int i = 0; i < button.getLineCount(); i++) {
                    assertEquals(0, button.getLayout().getEllipsisCount(i));
                }
            }
            if (width == 200) {
                assertEquals(0, SpoofTestActivity.availableActions(toolbar));
                assertEquals(LinearLayout.VERTICAL, pair.getOrientation());
                assertTrue(copy.getBottom() < refresh.getTop());
                assertEquals(pair.getWidth(), copy.getWidth());
                assertEquals(pair.getWidth(), refresh.getWidth());
            } else {
                assertEquals(2, SpoofTestActivity.availableActions(toolbar));
                assertEquals(LinearLayout.HORIZONTAL, pair.getOrientation());
                assertTrue("Copy belongs on the right in RTL", refresh.getRight() < copy.getLeft());
            }
        }
    }
}
