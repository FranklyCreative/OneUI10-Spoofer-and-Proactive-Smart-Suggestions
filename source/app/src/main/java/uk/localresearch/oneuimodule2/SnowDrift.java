package uk.localresearch.oneuimodule2;

import java.util.Arrays;

/**
 * A control or floor snowbank surface, sampled about every 2 dp. All measurements are in dp.
 * Supports deeper realistic accumulation, angle-of-repose avalanche relaxation, and finger
 * disturbance that carves a hollow and returns kicked-up powder volume.
 */
final class SnowDrift {
    static final float MAX_HEIGHT = 18f;
    static final float FLOOR_MAX_HEIGHT = 26f;
    static final float REPOSE_SLOPE = 0.75f;

    private final float[] heights;
    private final float maxHeight;
    private float width;
    private int last;
    private boolean empty = true;

    SnowDrift() {
        this(MAX_HEIGHT);
    }

    SnowDrift(float maxHeightDp) {
        this.maxHeight = Math.max(4f, maxHeightDp);
        this.heights = new float[385];
    }

    float maxHeight() { return maxHeight; }

    private int segmentsFor(float widthDp) {
        return Math.min(heights.length - 1, Math.max(4, Math.round(widthDp / 2f)));
    }

    void fit(float widthDp) {
        if (widthDp <= 0f) {
            clear();
            return;
        }
        int samples = segmentsFor(widthDp);
        if (samples != last) clear();
        width = widthDp;
        last = samples;
    }

    /** A resized window is the same floor. Keep settled powder and brushed gaps at their
     * relative positions. Work outwards on shrink and backwards on growth to reuse the array. */
    void resizeFloor(float widthDp) {
        if (widthDp <= 0f || empty || last == 0) {
            fit(widthDp);
            return;
        }
        int samples = segmentsFor(widthDp);
        if (samples != last) {
            boolean growing = samples > last;
            float spacing = widthDp / samples;
            for (int i = growing ? samples - 1 : 1; i > 0 && i < samples; i += growing ? -1 : 1) {
                float limit = Math.min(maxHeight, Math.min(i, samples - i) * spacing);
                heights[i] = Math.min(limit, surface((float) i / samples));
            }
            if (!growing) Arrays.fill(heights, samples, last + 1, 0f);
            heights[0] = heights[samples] = 0f;
            last = samples;
            recheckEmpty();
        }
        width = widthDp;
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

    private float sampleLimit(int index, float spacing) {
        return Math.min(maxHeight, Math.min(index, last - index) * spacing);
    }

    void deposit(float fraction, float radius) {
        if (last == 0 || fraction < 0f || fraction > 1f || radius <= 0f) return;
        int centre = Math.max(1, Math.min(last - 1, Math.round(fraction * last)));
        float spacing = width / last;
        // Steep crests shed incoming snow into the lower adjacent dip.
        float stepLimit = REPOSE_SLOPE * spacing;
        if (centre > 1 && heights[centre - 1] + stepLimit < heights[centre]) centre--;
        else if (centre < last - 1 && heights[centre + 1] + stepLimit < heights[centre]) centre++;

        float spread = 3.2f + radius * 1.1f;
        int reach = (int) Math.ceil(spread / spacing);
        // Physical scaling: micro-flakes (0.15-0.35 dp) build naturally; large test flakes still mound briskly.
        float baseGain = radius * (0.28f + 0.50f * radius);
        int lo = Math.max(1, centre - reach);
        int hi = Math.min(last - 1, centre + reach);
        for (int i = lo; i <= hi; i++) {
            float offset = (i - centre) * spacing / spread;
            float kernel = Math.max(0f, 1f - offset * offset);
            float gain = baseGain * kernel;
            float limit = sampleLimit(i, spacing);
            if (limit <= 0f) continue;
            heights[i] = Math.min(limit, heights[i] + gain * (1f - 0.45f * heights[i] / limit));
        }
        empty = false;
        relaxRange(Math.max(1, lo - 4), Math.min(last - 1, hi + 4), spacing, 2);
    }

    /**
     * Carves a realistic hollow around {@code fraction} when a finger taps or swipes across the
     * snowbank, pushes a subtle displaced rim outward, relaxes steep walls, and returns the total
     * kicked-up snow volume (in dp) so airborne micro-flakes can burst from the contact point.
     */
    float disturb(float fraction, float radiusDp, float strength) {
        if (empty || last <= 0 || radiusDp <= 0f || strength <= 0f) return 0f;
        float clampedFrac = Math.max(0f, Math.min(1f, fraction));
        float spacing = width / last;
        int centre = Math.max(1, Math.min(last - 1, Math.round(clampedFrac * last)));
        int reach = Math.max(1, (int) Math.ceil(radiusDp / spacing));
        int lo = Math.max(1, centre - reach);
        int hi = Math.min(last - 1, centre + reach);
        float clampedStrength = Math.min(0.92f, strength);
        float kicked = 0f;
        float rimBudget = 0f;

        for (int i = lo; i <= hi; i++) {
            float h = heights[i];
            if (h <= 0.001f) continue;
            float u = Math.abs(i - centre) * spacing / radiusDp;
            if (u >= 1f) continue;
            float w = 1f - u * u;
            float carve = h * Math.min(0.88f, clampedStrength * w);
            if (carve <= 0f) continue;
            heights[i] = Math.max(0f, h - carve);
            kicked += carve * 0.84f;
            rimBudget += carve * 0.16f;
        }

        if (rimBudget > 0f) {
            float halfRim = rimBudget * 0.5f;
            int leftRim = centre - reach;
            if (leftRim >= 1 && leftRim < last) {
                float lim = sampleLimit(leftRim, spacing);
                heights[leftRim] = Math.min(lim, heights[leftRim] + Math.min(2.2f, halfRim));
            }
            int rightRim = centre + reach;
            if (rightRim >= 1 && rightRim < last) {
                float lim = sampleLimit(rightRim, spacing);
                heights[rightRim] = Math.min(lim, heights[rightRim] + Math.min(2.2f, halfRim));
            }
        }

        if (kicked > 0f) {
            relaxRange(Math.max(1, lo - 4), Math.min(last - 1, hi + 4), spacing, 2);
            recheckEmpty();
        }
        return kicked;
    }

    /** Full-bank angle-of-repose relaxation step for smooth natural snow settling. */
    void relax() {
        if (empty || last <= 2 || width <= 0f) return;
        relaxRange(1, last - 1, width / last, 1);
    }

    private void relaxRange(int from, int to, float spacing, int passes) {
        float maxStep = REPOSE_SLOPE * spacing;
        if (maxStep <= 0f) return;
        for (int pass = 0; pass < passes; pass++) {
            for (int i = from; i <= to; i++) {
                float h = heights[i];
                if (h <= maxStep * 0.5f) continue;
                if (i > 1) {
                    float diffL = h - heights[i - 1];
                    if (diffL > maxStep) {
                        float move = (diffL - maxStep) * 0.34f;
                        float limL = sampleLimit(i - 1, spacing);
                        float avail = Math.max(0f, limL - heights[i - 1]);
                        if (move > avail) move = avail;
                        heights[i] -= move;
                        heights[i - 1] += move;
                        h = heights[i];
                    }
                }
                if (i < last - 1) {
                    float diffR = h - heights[i + 1];
                    if (diffR > maxStep) {
                        float move = (diffR - maxStep) * 0.34f;
                        float limR = sampleLimit(i + 1, spacing);
                        float avail = Math.max(0f, limR - heights[i + 1]);
                        if (move > avail) move = avail;
                        heights[i] -= move;
                        heights[i + 1] += move;
                    }
                }
            }
        }
        heights[0] = 0f;
        heights[last] = 0f;
    }

    private void recheckEmpty() {
        for (int i = 1; i < last; i++) {
            if (heights[i] > 0.01f) {
                empty = false;
                return;
            }
        }
        Arrays.fill(heights, 0f);
        empty = true;
    }
    // Move settled powder in the same direction as the simulated gravity vector.
    void traceTilt(float tilt,float limit) {
        if(empty || last<2 || Math.abs(tilt)<.045f)return;
        int down=tilt>0?1:-1;
        for(int j=1;j<last;j++) {
            int i=down>0?last-j:j;
            int next=i+down;
            if(next<=0||next>=last)continue;
            float capacity=Math.min(limit,sampleLimit(next,width/last));
            float available=Math.max(0f,capacity-heights[next]);
            float amount=Math.min(available,Math.min(.53f*heights[i]*Math.abs(tilt),heights[i]));
            heights[i]-=amount;
            heights[next]+=amount;
        }
        relax();
    }
}
