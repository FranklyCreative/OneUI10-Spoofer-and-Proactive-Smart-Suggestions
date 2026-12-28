package uk.localresearch.oneuimodule2;

import static org.junit.Assert.*;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.provider.Settings;
import android.widget.FrameLayout;
import android.widget.PopupWindow;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = Application.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MenuSurfaceTest {
    @Test public void lightPanel() { verify(false); }
    @Test @Config(qualifiers = "night") public void darkPanel() { verify(true); }

    private void verify(boolean dark) {
        Application app = RuntimeEnvironment.getApplication();
        FrameLayout panel = new FrameLayout(app);
        panel.setPadding(17, 23, 13, 21);
        class Window extends PopupWindow {
            boolean live;
            Window() { super(panel, 360, 180); }
            @Override public boolean isShowing() { return live; }
        }
        Window window = new Window();
        assertFalse(SeslGlassHelper.stylePopupWindow(window));
        window.live = true;
        String flag = "accessibility_reduce_transparency";
        String initial = Settings.Global.getString(app.getContentResolver(), flag);
        Bitmap image = Bitmap.createBitmap(360, 180, Bitmap.Config.ARGB_8888);
        try {
            for (int reduce : new int[]{0, 1, 0}) {
                Settings.Global.putInt(app.getContentResolver(), flag, reduce);
                assertTrue(SeslGlassHelper.stylePopupWindow(window));
                Drawable bg = panel.getBackground();
                image.eraseColor(Color.TRANSPARENT);
                bg.setBounds(0, 0, 360, 180);
                bg.draw(new Canvas(image));
                int center = image.getPixel(180, 90);
                assertEquals(reduce == 1 ? 255 : 250, Color.alpha(center));
                assertEquals(dark, Color.red(center) < 50);
                assertEquals(0, Color.alpha(image.getPixel(0, 0)));
                assertTrue(panel.getClipToOutline());
                assertArrayEquals(new int[]{17, 23, 13, 21}, new int[]{panel.getPaddingLeft(),
                        panel.getPaddingTop(), panel.getPaddingRight(), panel.getPaddingBottom()});
            }
        } finally {
            window.live = false;
            image.recycle();
            Settings.Global.putString(app.getContentResolver(), flag, initial);
        }
    }
}
