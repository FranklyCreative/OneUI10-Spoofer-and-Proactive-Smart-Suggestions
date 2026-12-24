package uk.localresearch.oneuimodule2;

import java.util.Arrays;

/** A control's snow surface, sampled about every 2 dp. All measurements are in dp. */
final class SnowDrift {
    static final float MAX_HEIGHT = 12f;
    private final float[] heights;
    private float width;
    private int last;
    private boolean empty = true;

    SnowDrift() {
        heights = new float[385];
    }

    void fit(float widthDp) {
        if (widthDp <= 0f) {
            clear();
            return;
        }
        int samples = Math.min(heights.length - 1, Math.max(4, Math.round(widthDp / 2f)));
        if (samples != last) clear();
        width = widthDp;
        last = samples;
    }

    void clear() {
        if (!empty) Arrays.fill(heights, 0f);
        empty = true;
    }

    boolean isEmpty() { return empty; }
    int segments() { return last; }
    float height(int index) { return heights[index]; }

    float surface(float fraction) {
        if (empty || fraction <= 0f || fraction >= 1f) return 0f;
        float x = fraction * last;
        int i = Math.min(last - 1, (int) x);
        return heights[i] + (heights[i + 1] - heights[i]) * (x - i);
    }

    void deposit(float fraction, float radius) {
        if (last == 0 || fraction < 0f || fraction > 1f || radius <= 0f) return;
        int centre = Math.max(1, Math.min(last - 1, Math.round(fraction * last)));
        // A flake rolls off a steep crest into a neighbouring dip.
        if (centre > 1 && heights[centre - 1] + 1.6f < heights[centre]) centre--;
        else if (centre < last - 1 && heights[centre + 1] + 1.6f < heights[centre]) centre++;
        float spread = 3.5f + radius;
        float spacing = width / last;
        int reach = (int) Math.ceil(spread / spacing);
        for (int i = Math.max(1, centre - reach); i <= Math.min(last - 1, centre + reach); i++) {
            float offset = (i - centre) * spacing / spread;
            float gain = (1f + radius) * Math.max(0f, 1f - offset * offset);
            // Soft shoulders, pinned ends and gradual compaction as the drift gets deeper.
            float limit = Math.min(MAX_HEIGHT, Math.min(i, last - i) * spacing);
            heights[i] = Math.min(limit, heights[i] + gain * (1f - .55f * heights[i] / limit));
        }
        empty = false;
    }
}
