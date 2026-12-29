package uk.localresearch.oneuimodule2;

import java.util.Random;

/**
 * Snow movement and touch response, with no Android types so it can be tested on the JVM.
 * All coordinates are overlay pixels. Used from the main thread only.
 */
final class SnowField {
    static final long LIFE_MS = 10_000, CELEBRATE_MS = 3_000, TOUCH_MS = 2_000, MAX_MS = 15_000;
    private static final long FADE_MS = 1_200;
    static final int LAYERS = 3;
    private static final float[] RADIUS_DP = {.64f, .96f, 1.42f};
    private static final float[] SPEED = {.72f, 1f, 1.34f};
    private static final int BINS = 48;

    static final class Flake {
        float x, y, vx, vy, speed, phase, sway;
        int layer;
        boolean alive;
    }

    static final class Settled {
        int ledge = -1, bin;
        float fraction, lift, radius;
    }

    static final class Ledge {
        float left, top, right, jolt;
        boolean active;
        final float[] heights = new float[BINS];
    }

    final Flake[] falling;
    /** Puffs, flurries and snow knocked off controls. Bounded, and reused oldest first. */
    final Flake[] loose;
    final Settled[] settled;
    final Ledge[] ledges;
    private final float dp;
    private final Random rng;
    private float left, top, right, bottom, wind;
    private float downX, downY, lastX, lastY;
    private long downTime, lastTime;
    private boolean touching, dragged, seeded;
    private int nextLoose, nextSettled, active;
    private final Flake[][] groups;

    SnowField(float dp, int count, int ledgeCount, Random rng) {
        this.dp = dp;
        this.rng = rng;
        falling = new Flake[count];
        loose = new Flake[count];
        groups = new Flake[][] {falling, loose};
        active = count;
        settled = new Settled[count];
        for (int i = 0; i < count; i++) {
            falling[i] = new Flake();
            loose[i] = new Flake();
            settled[i] = new Settled();
        }
        ledges = new Ledge[ledgeCount];
        for (int i = 0; i < ledgeCount; i++) ledges[i] = new Ledge();
    }

    /** Cap launch particles independently of display resolution. Use half on low-memory devices. */
    static int flakeCount(int widthDp, boolean lowRam) {
        int count = Math.min(700, Math.max(460, Math.round(widthDp * 1.2f)));
        return lowRam ? count / 2 : count;
    }

    /** Ease into a quiet, continuous snowfall. Late touches never restart a launch. */
    static int visibleCount(int count, long elapsed, long end) {
        float t = Math.min(1f, Math.max(0f, (elapsed - end) / (float) FADE_MS));
        return count - Math.round((count - count / 4) * t * t * (3f - 2f * t));
    }

    void density(long elapsed, long end) {
        active = visibleCount(falling.length, elapsed, end);
    }

    /** A touch keeps the snow going a little longer, up to a fixed ceiling. */
    static long extend(long end, long elapsed) {
        return elapsed >= end ? end : Math.max(end, Math.min(MAX_MS, elapsed + TOUCH_MS));
    }

    float radius(int layer) { return RADIUS_DP[layer] * dp; }
    float wind() { return wind; }

    void bounds(float l, float t, float r, float b) {
        if (l == left && t == top && r == right && b == bottom) return;
        boolean wasEmpty = right <= left || bottom <= top;
        left = l; top = t; right = r; bottom = b;
        // Only seed once. A keyboard or inset change keeps the snow where it is; strays wrap or respawn.
        if (wasEmpty) seeded = false;
    }

    /** Tracks a control. Snow rides along with small moves and falls off on a quick scroll. */
    void ledge(int index, float l, float t, float r) {
        Ledge edge = ledges[index];
        if (edge.active) {
            // Recent travel, not travel per frame, so 60 Hz and 120 Hz screens behave alike.
            edge.jolt += Math.abs(t - edge.top) + Math.abs(l - edge.left);
            if (edge.jolt > 18 * dp || Math.abs((r - l) - (edge.right - edge.left)) > 24 * dp) shake(index);
        }
        edge.left = l; edge.top = t; edge.right = r;
        edge.active = true;
    }

    void clearLedge(int index) {
        if (!ledges[index].active) return;
        shake(index);
        ledges[index].active = false;
    }

    /** Scrolling and page changes discard resting flakes rather than scattering a row of them. */
    void moving(int index) {
        Ledge edge = ledges[index];
        if (!edge.active) return;
        edge.active = false;
        edge.jolt = 0f;
        java.util.Arrays.fill(edge.heights, 0);
        for (Settled cap : settled) if (cap.ledge == index) cap.ledge = -1;
    }

    void shake(int index) {
        Ledge edge = ledges[index];
        for (Settled s : settled) {
            if (s.ledge == index) drop(s, edge, (rng.nextFloat() - .5f) * 90 * dp, -(25 + rng.nextFloat() * 60) * dp);
        }
        java.util.Arrays.fill(edge.heights, 0);
        edge.jolt = 0;
    }

    float settledRadius() { return 1.36f * dp; }

    float settledX(Settled s) {
        Ledge edge = ledges[s.ledge];
        return edge.left + s.fraction * (edge.right - edge.left);
    }

    /** Flakes sink when snow beneath them is knocked away, so a drift never hangs in the air. */
    float settledY(Settled s) {
        Ledge edge = ledges[s.ledge];
        float lift = Math.min(s.lift, Math.max(0, edge.heights[s.bin] - 1.3f * dp));
        return edge.top - s.radius * .55f - lift;
    }

    private void drop(Settled s, Ledge edge, float vx, float vy) {
        float x = settledX(s);
        float y = settledY(s);
        edge.heights[s.bin] = Math.max(0, edge.heights[s.bin] - 1.3f * dp);
        s.ledge = -1;
        release(x, y, vx, vy, 2);
    }

    private void release(float x, float y, float vx, float vy, int layer) {
        Flake f = loose[nextLoose];
        nextLoose = (nextLoose + 1) % loose.length;
        f.x = x; f.y = y; f.vx = vx; f.vy = vy;
        f.layer = layer;
        f.alive = true;
    }

    private void spawn(Flake f, boolean first) {
        f.layer = rng.nextInt(LAYERS);
        f.phase = rng.nextFloat() * 6.2832f;
        f.sway = (5 + rng.nextFloat() * 12) * dp;
        f.speed = Math.max(60 * dp, (bottom - top) * .135f) * SPEED[f.layer] * (.8f + rng.nextFloat() * .45f);
        f.x = left + rng.nextFloat() * (right - left);
        f.y = first ? top + rng.nextFloat() * (bottom - top) : top - 4 * dp;
        f.vx = f.vy = 0;
        f.alive = true;
    }

    void step(float seconds, float time) {
        if (right <= left || bottom <= top) return;
        if (!seeded) {
            for (Flake f : falling) spawn(f, true);
            for (Flake f : loose) f.alive = false;
            for (Settled s : settled) s.ledge = -1;
            for (Ledge edge : ledges) java.util.Arrays.fill(edge.heights, 0);
            seeded = true;
        }
        float drag = (float) Math.exp(-2.4f * seconds);
        wind *= (float) Math.exp(-.8f * seconds);
        float calm = (float) Math.exp(-4f * seconds);
        for (Ledge edge : ledges) edge.jolt *= calm;
        float width = right - left;
        for (int i = 0; i < active; i++) {
            Flake f = falling[i];
            float last = f.y;
            f.x += seconds * (f.sway * (float) Math.cos(time * 1.5f + f.phase) + wind * SPEED[f.layer] + f.vx);
            f.y += seconds * (f.speed + f.vy);
            f.vx *= drag;
            f.vy *= drag;
            // Wrap sideways so a strong gust never empties the sky.
            if (f.x < left || f.x >= right) f.x = left + (((f.x - left) % width) + width) % width;
            if (f.y > bottom || f.y < top - 24 * dp) {
                spawn(f, false);
                continue;
            }
            land(f, last);
        }
        for (Flake f : loose) {
            if (!f.alive) continue;
            f.vy = Math.min(f.vy + 420 * dp * seconds, 260 * dp);
            f.vx *= drag;
            f.x += seconds * (f.vx + wind);
            f.y += seconds * f.vy;
            if (f.y > bottom || f.x < left || f.x >= right) f.alive = false;
        }
    }

    private void land(Flake f, float last) {
        for (int i = 0; i < ledges.length; i++) {
            Ledge edge = ledges[i];
            if (!edge.active || last >= edge.top || f.y < edge.top || f.x < edge.left || f.x >= edge.right) continue;
            // Let most flakes pass full-width controls so lower buttons get snow too.
            if (edge.right - edge.left > (right - left) / 2 && rng.nextFloat() > .4f) continue;
            // Short, separate caps only. Long-running sessions must never build a solid ridge.
            float fraction = (f.x - edge.left) / (edge.right - edge.left);
            int bin = Math.min(BINS - 1, (int) (fraction * BINS));
            if (bin % 5 == 4 || edge.heights[bin] >= 2.6f * dp) continue;
            Settled cap = settled[nextSettled];
            nextSettled = (nextSettled + 1) % settled.length;
            if (cap.ledge >= 0) {
                float[] old = ledges[cap.ledge].heights;
                old[cap.bin] = Math.max(0, old[cap.bin] - 1.3f * dp);
            }
            cap.ledge = i;
            cap.fraction = fraction;
            cap.bin = bin;
            cap.radius = settledRadius();
            // Drifts build up, but stay shallow enough to leave the label above readable.
            cap.lift = edge.heights[cap.bin];
            edge.heights[cap.bin] = Math.min(7 * dp, edge.heights[cap.bin] + 1.3f * dp);
            spawn(f, false);
            return;
        }
    }

    void touchDown(float x, float y, long time) {
        touching = true;
        dragged = false;
        downX = lastX = x;
        downY = lastY = y;
        downTime = lastTime = time;
    }

    /** A moving finger shoves nearby flakes, brushes off drifts and stirs up wind. */
    void touchMove(float x, float y, long time) {
        if (!touching) return;
        float dt = Math.max(8, time - lastTime) / 1000f;
        float fx = clamp((x - lastX) / dt, 1200 * dp), fy = clamp((y - lastY) / dt, 1200 * dp);
        if (Math.hypot(x - downX, y - downY) > 12 * dp) dragged = true;
        if (dragged) {
            push(x, y, fx, fy, 64 * dp);
            wind += (clamp(fx * .3f, 180 * dp) - wind) * .25f;
        }
        lastX = x;
        lastY = y;
        lastTime = time;
    }

    /** A short tap puffs out snow and tips the drift off the control under the finger. */
    void touchUp(float x, float y, long time) {
        if (touching && !dragged && time - downTime < 300) puff(x, y);
        touching = false;
    }

    void touchCancel() { touching = false; }

    void puff(float x, float y) {
        for (int i = 0; i < ledges.length; i++) {
            Ledge edge = ledges[i];
            if (edge.active && x >= edge.left - 24 * dp && x <= edge.right + 24 * dp
                    && y >= edge.top - 16 * dp && y <= edge.top + 72 * dp) shake(i);
        }
        push(x, y, 0, 0, 72 * dp);
        for (int i = 0; i < 32; i++) {
            double angle = rng.nextFloat() * Math.PI * 2;
            float speed = (70 + rng.nextFloat() * 190) * dp;
            release(x, y, (float) Math.cos(angle) * speed, (float) Math.sin(angle) * speed - 80 * dp,
                    rng.nextInt(LAYERS));
        }
    }

    /** A burst from the top of the window, for a finished save or apply. */
    void flurry() {
        if (right <= left) return;
        for (int i = 0; i < Math.min(180, loose.length); i++) {
            release(left + rng.nextFloat() * (right - left), top - rng.nextFloat() * 4 * dp,
                    (rng.nextFloat() - .5f) * 120 * dp, rng.nextFloat() * 90 * dp, rng.nextInt(LAYERS));
        }
    }

    private void push(float x, float y, float fx, float fy, float reach) {
        for (Flake[] group : groups) {
            for (Flake f : group) {
                float dx = f.x - x, dy = f.y - y;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                if (!f.alive || d >= reach) continue;
                float k = 1 - d / reach, nx = d > .01f ? dx / d : 0, ny = d > .01f ? dy / d : -1;
                f.vx = clamp(f.vx + (nx * 150 * dp + fx * .22f) * k, 650 * dp);
                f.vy = clamp(f.vy + (ny * 150 * dp + fy * .22f) * k, 650 * dp);
            }
        }
        for (Settled s : settled) {
            if (s.ledge < 0) continue;
            float dx = settledX(s) - x, dy = settledY(s) - y;
            if (dx * dx + dy * dy < reach * reach) {
                drop(s, ledges[s.ledge], fx * .25f + dx * 2, Math.min(-40 * dp, fy * .25f));
            }
        }
    }

    /** Fills x,y pairs for one depth layer and returns the number of floats written. */
    int points(int layer, float[] out) {
        int n = 0;
        for (int i = 0; i < active; i++) {
            Flake f = falling[i];
            if (f.alive && f.layer == layer) { out[n++] = f.x; out[n++] = f.y; }
        }
        for (Flake f : loose) if (f.alive && f.layer == layer) { out[n++] = f.x; out[n++] = f.y; }
        return n;
    }

    int settledPoints(float[] out) {
        int n = 0;
        for (Settled s : settled) if (s.ledge >= 0) { out[n++] = settledX(s); out[n++] = settledY(s); }
        return n;
    }

    int settledCount() {
        int n = 0;
        for (Settled s : settled) if (s.ledge >= 0) n++;
        return n;
    }

    int looseCount() {
        int n = 0;
        for (Flake f : loose) if (f.alive) n++;
        return n;
    }

    private static float clamp(float value, float limit) {
        return Math.max(-limit, Math.min(limit, value));
    }
}
