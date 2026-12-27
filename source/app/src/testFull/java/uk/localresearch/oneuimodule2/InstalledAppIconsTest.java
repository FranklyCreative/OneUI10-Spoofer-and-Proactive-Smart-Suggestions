package uk.localresearch.oneuimodule2;

import android.app.Application;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.res.Configuration;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.preference.Preference;

import java.util.Collections;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowPackageManager;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.Config(sdk = 35, application = Application.class,
        qualifiers = "w280dp-h680dp-night-xhdpi")
public class InstalledAppIconsTest {
    private final Application app = RuntimeEnvironment.getApplication();

    private void install(String name, int iconId, Drawable artwork) {
        PackageInfo pkg = new PackageInfo();
        pkg.packageName = name;
        pkg.applicationInfo = new ApplicationInfo();
        pkg.applicationInfo.packageName = name;
        pkg.applicationInfo.icon = iconId;
        ShadowPackageManager pm = Shadows.shadowOf(app.getPackageManager());
        pm.installPackage(pkg);
        pm.setApplicationIcon(name, artwork);
    }

    @Test public void installedAppKeepsColourAndBeatsGenericPackage() {
        ColorDrawable health = new ColorDrawable(0xff33be8a);
        install(HealthShortcut.PACKAGE, 123, health);
        install("example.no.icon", 0, new ColorDrawable(0xff000000));
        Preference row = new Preference(app);
        InstalledAppIcons.bind(row, "not.installed", "example.no.icon", HealthShortcut.PACKAGE);
        assertTrue(row.getIcon() instanceof ColorDrawable);
        assertEquals(0xff33be8a, ((ColorDrawable) row.getIcon()).getColor());
        assertNull(row.getIcon().getColorFilter());
        assertTrue(row.isIconSpaceReserved());
    }

    @Test public void missingApplicationUsesNamedOneUiArtwork() {
        assertNull(InstalledAppIcons.installed(app, "not.installed"));
        assertEquals(R.drawable.ic_oui_samsung_health, InstalledAppIcons.fallback(HealthShortcut.PACKAGE));
        assertEquals(R.drawable.ic_oui_voice, InstalledAppIcons.fallback(Config.AppGate.SCHEDULE.pkg));
        assertEquals(R.drawable.ic_oui_time, InstalledAppIcons.fallback(InstalledAppIcons.CLOCK));
        assertNotNull(InstalledAppIcons.resolve(app, InstalledAppIcons.CLOCK));
    }

    private String packageFor(String title) {
        for (FeatureSearch hit : FeatureSearch.find(title, false, Collections.emptyMap())) {
            if (title.equals(hit.title)) return AppsFragment.iconPackages(hit)[0];
        }
        throw new AssertionError("Missing feature " + title);
    }

    @Test public void searchDistinguishesRecorderFromKeyboardAndClockFromCamera() {
        assertEquals("com.sec.android.app.voicenote", packageFor("Transcript Assist (Voice Recorder)"));
        assertEquals("com.sec.android.app.voicenote", packageFor("Scheduled recording"));
        assertEquals("com.sec.android.app.clockpackage", packageFor("Clock & Weather"));
        assertEquals(Config.BROWSER, packageFor("Samsung Internet developer menu"));
        assertEquals("com.sec.android.daemonapp", packageFor("Weather Personal Data Engine (PDE)"));
    }

    @Test public void badgeReflowsAsThePaneChangesAroundTheIcon() {
        Configuration large = new Configuration(app.getResources().getConfiguration());
        large.fontScale = 1.4f;
        Context context = new ContextThemeWrapper(app.createConfigurationContext(large), R.style.Theme_FeaturesUnlocker);
        View row = LayoutInflater.from(context).inflate(R.layout.item_sesl_list_row, null);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        InstalledAppIcons.bind(row, HealthShortcut.PACKAGE);
        ImageView icon = row.findViewById(R.id.row_icon);
        TextView title = row.findViewById(R.id.row_title);
        TextView detail = row.findViewById(R.id.row_subtitle);
        TextView badge = row.findViewById(R.id.row_badge);
        title.setText("Samsung Health");
        detail.setText("Health Assist and mood analysis");
        badge.setText("Older version");
        badge.setVisibility(View.VISIBLE);
        LinearLayout pair = (LinearLayout) badge.getParent();
        View labels = (View) title.getParent();
        for (int dp : new int[]{280, 720, 280}) {
            int px = Math.round(dp * context.getResources().getDisplayMetrics().density);
            row.measure(View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            row.layout(0, 0, px, row.getMeasuredHeight());
            assertTrue(icon.getWidth() > 0 && icon.getDrawable() != null);
            assertTrue(pair.getWidth() > 0 && title.getWidth() > 0 && detail.getWidth() > 0);
            assertTrue(badge.getLeft() >= 0 && badge.getRight() <= pair.getWidth());
            if (dp == 280) {
                assertEquals(LinearLayout.VERTICAL, pair.getOrientation());
                assertTrue(labels.getBottom() < badge.getTop());
            } else {
                assertEquals(LinearLayout.HORIZONTAL, pair.getOrientation());
                assertTrue(labels.getRight() <= badge.getLeft() || badge.getRight() <= labels.getLeft());
            }
        }
    }
}
