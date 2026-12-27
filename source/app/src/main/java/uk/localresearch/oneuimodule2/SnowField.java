package uk.localresearch.oneuimodule2;

import android.app.Activity;
import android.graphics.Rect;

import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.lifecycle.ViewModelStoreOwner;

/** The activity owns its snow across a display change. No views, listeners or context survive. */
public final class SnowField extends ViewModel {
    static final int LIMIT = 500;
    final SnowDrift floor = new SnowDrift(9f);
    final Rect bounds = new Rect();
    final float[] px = new float[LIMIT], py = new float[LIMIT];
    final float[] vx = new float[LIMIT], vy = new float[LIMIT];
    final float[] baseVy = new float[LIMIT], phase = new float[LIMIT], sway = new float[LIMIT];
    int count;
    long startMs = -1L;
    private float density;

    static SnowField forActivity(Activity activity) {
        if (!(activity instanceof ViewModelStoreOwner)) return new SnowField();
        return new ViewModelProvider((ViewModelStoreOwner) activity).get(SnowField.class);
    }

    void reset() {
        floor.clear();
        count = 0;
        bounds.setEmpty();
        startMs = -1L;
    }

    /** Move existing flakes to matching positions. Return the first new particle to initialise. */
    int resize(int left, int top, int right, int bottom, float dp, int desired) {
        int width = right - left, height = bottom - top;
        int kept = Math.min(count, desired);
        if (kept > 0) {
            float sx = (float) width / bounds.width();
            float sy = (float) height / bounds.height();
            float densityScale = dp / density;
            float speedScale = Math.max(24f * dp, height * .032f)
                    / Math.max(24f * density, bounds.height() * .032f);
            for (int i = 0; i < kept; i++) {
                px[i] = left + (px[i] - bounds.left) * sx;
                py[i] = top + (py[i] - bounds.top) * sy;
                vx[i] *= densityScale;
                sway[i] *= densityScale;
                vy[i] *= speedScale;
                baseVy[i] *= speedScale;
            }
        }
        count = desired;
        density = dp;
        bounds.set(left, top, right, bottom);
        floor.resizeFloor(width / dp);
        return kept;
    }
}
