package uk.localresearch.oneuimodule2;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.SeekBar;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;

/** A silent, time-limited decoration of the activity window. Never draws into the export canvas. */
public final class NewYearFireworks extends View {
    private static final String KEY = "fireworks_2027";
    private static final LocalDate FIRST = LocalDate.of(2026, 12, 31);
    private static final LocalDate END = LocalDate.of(2027, 1, 7);
    static final int DURATION_MS = 4280;

    static boolean inWeek(LocalDate date) {
        return !date.isBefore(FIRST) && date.isBefore(END);
    }

    public static boolean inSeason() {
        return inWeek(LocalDate.now());
    }

    public static boolean enabled(Context context) {
        return DecemberSnow.preferences(context).getBoolean(KEY, true);
    }

    public static void setEnabled(Activity owner, boolean enabled) {
        DecemberSnow.preferences(owner).edit().putBoolean(KEY, enabled).apply();
        stop(owner);
        if (enabled) show(owner, Clock.systemDefaultZone());
    }

    public static void onLaunch(Activity owner, boolean restored) {
        // onStart runs once per foreground visit. A configuration recreation is the same visit.
        if (DecemberSnow.freshStart(owner.getLastNonConfigurationInstance() != null, restored)) {
            show(owner, Clock.systemDefaultZone());
        }
    }

    static void show(Activity owner, Clock clock) {
        if (owner.isFinishing() || owner.isDestroyed()
                || !inWeek(LocalDate.now(clock)) || !enabled(owner) || !motionAllowed(owner)) return;
        ViewGroup root = owner.findViewById(android.R.id.content);
        if (root == null || find(root) != null) return;
        root.addView(new NewYearFireworks(owner, clock), ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private static boolean motionAllowed(Context context) {
        PowerManager power = context.getSystemService(PowerManager.class);
        return ValueAnimator.areAnimatorsEnabled() && (power == null || !power.isPowerSaveMode());
    }

    static NewYearFireworks find(ViewGroup root) {
        for (int i = root.getChildCount() - 1; i >= 0; i--) {
            View child = root.getChildAt(i);
            if (child instanceof NewYearFireworks) return (NewYearFireworks) child;
        }
        return null;
    }

    public static void stop(Activity owner) {
        ViewGroup root = owner.findViewById(android.R.id.content);
        if (root == null) return;
        NewYearFireworks view = find(root);
        if (view != null) root.removeView(view);
    }

    private final Clock clock;
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp = getResources().getDisplayMetrics().density;
    private final boolean dark = (getResources().getConfiguration().uiMode
            & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    private final int[] origin = new int[2];
    private int left, top, right, bottom;
    private final ArrayList<Rect> controls = new ArrayList<>();
    private int controlCount;
    private final ViewTreeObserver.OnGlobalLayoutListener layout = this::measureControls;
    private long start = -1, checkAt;
    private final Runnable finish = () -> {
        if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this);
    };

    NewYearFireworks(Context context, Clock clock) {
        super(context);
        this.clock = clock;
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setImportantForAutofill(IMPORTANT_FOR_AUTOFILL_NO);
        ink.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnGlobalLayoutListener(layout);
        if (hasWindowFocus()) invalidate();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        // A first-run dialog can own focus before the editor has appeared.
        if (focused) invalidate();
        else if (start >= 0) post(finish);
    }

    @Override protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnGlobalLayoutListener(layout);
        removeCallbacks(finish);
        super.onDetachedFromWindow();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        updateBounds(getRootWindowInsets());
    }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        updateBounds(insets);
        return insets;
    }

    @SuppressWarnings("deprecation")
    private void updateBounds(WindowInsets insets) {
        left = top = 0;
        right = getWidth();
        bottom = getHeight();
        if (insets == null || !isAttachedToWindow()) return;
        Insets bars = Build.VERSION.SDK_INT >= 30
                ? insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()
                    | WindowInsets.Type.ime()) : insets.getSystemWindowInsets();
        getLocationInWindow(origin);
        left = Math.max(0, bars.left - origin[0]);
        top = Math.max(0, bars.top - origin[1]);
        right = Math.min(right, getRootView().getWidth() - origin[0] - bars.right);
        bottom = Math.min(bottom, getRootView().getHeight() - origin[1] - bars.bottom);
    }

    // Cache hit areas on layout. Never walk the screen or allocate rectangles per particle.
    private void measureControls() {
        controlCount = 0;
        if (!(getParent() instanceof ViewGroup) || !isAttachedToWindow()) return;
        updateBounds(getRootWindowInsets());
        getLocationOnScreen(origin);
        collect((ViewGroup) getParent());
    }

    private void collect(ViewGroup parent) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View v = parent.getChildAt(i);
            if (v == this || v instanceof DecemberSnow || v.getVisibility() != VISIBLE
                    || v.getWidth() == 0 || v.getHeight() == 0) continue;
            if (v instanceof Button || v instanceof ImageButton || v instanceof SeekBar
                    || (v.isClickable() && !(v instanceof ViewGroup))) {
                if (controls.size() == controlCount) controls.add(new Rect());
                Rect r = controls.get(controlCount++);
                v.getLocationOnScreen(originForChild);
                int x = originForChild[0] - origin[0], y = originForChild[1] - origin[1];
                r.set(x, y, x + v.getWidth(), y + v.getHeight());
            } else if (v instanceof ViewGroup) {
                collect((ViewGroup) v);
            }
        }
    }

    private final int[] originForChild = new int[2];

    // Fade into the gap instead of clipping the burst to a hard horizontal line.
    private float visibility(float x, float y, float margin) {
        float fade = 1f;
        for (int i = 0; i < controlCount; i++) {
            Rect r = controls.get(i);
            float dx = Math.max(r.left - x, x - r.right);
            float dy = Math.max(r.top - y, y - r.bottom);
            float distance = Math.max(dx, dy) - margin;
            if (distance <= 0) return 0f;
            fade = Math.min(fade, distance / (9f * dp));
        }
        return fade;
    }

    @Override protected void onDraw(Canvas canvas) {
        if (!hasWindowFocus()) return;
        long now = SystemClock.uptimeMillis();
        if (!ValueAnimator.areAnimatorsEnabled() || (now >= checkAt &&
                (!inWeek(LocalDate.now(clock)) || !enabled(getContext()) || !motionAllowed(getContext())))) {
            post(finish);
            return;
        }
        if (now >= checkAt) checkAt = now + 350;
        if (start < 0) {
            start = now;
            measureControls();
        }
        long age = now - start;
        if (age >= DURATION_MS) {
            post(finish);
            return;
        }
        drawAt(canvas, age);
        postInvalidateOnAnimation();
    }

    // Launch times and centres are relative to the usable area, independent of the refresh rate.
    private static final class Burst {
        final int launch, rise, life, colour;
        final float x, y, scale;
        Burst(int launch, int rise, int life, float x, float y, float scale, int colour) {
            this.launch = launch;
            this.rise = rise;
            this.life = life;
            this.x = x;
            this.y = y;
            this.scale = scale;
            this.colour = colour;
        }
    }

    private static final int SKY = 0, ROSE = 2, MINT = 4, GOLD = 6, VIOLET = 8;
    private static final int[] NIGHT = {
            0xff64dfff, 0xff91a8ff, 0xffff9fd7, 0xffffc481, 0xff67f3ce,
            0xff79ccff, 0xffffce64, 0xfffff5ca, 0xffc8a2ff, 0xffff98eb
    };
    private static final int[] DAY = {
            0xff008db9, 0xff6055df, 0xffdf338c, 0xffea6424, 0xff008f76,
            0xff177bcf, 0xffe67808, 0xffffac12, 0xff7143cf, 0xffc529a7
    };

    private static final Burst[] SHOW = {
            new Burst(   0, 320, 1300, .25f, .32f, .95f, SKY),
            new Burst( 100, 395, 1420, .75f, .42f, .99f, ROSE),
            new Burst( 390, 430, 1320, .48f, .23f, .83f, GOLD),
            new Burst( 585, 390, 1260, .28f, .65f, .84f, MINT),
            new Burst( 880, 360, 1380, .78f, .66f, .74f, VIOLET),
            new Burst(1010, 450, 1420, .51f, .47f, 1.04f, SKY),
            new Burst(1340, 385, 1320, .19f, .39f, .73f, ROSE),
            new Burst(1540, 470, 1430, .79f, .26f, .84f, MINT),
            // Fan outward, then finish with a large gold shell above the two sides.
            new Burst(1740, 465, 1430, .39f, .28f, .92f, VIOLET),
            new Burst(1930, 450, 1460, .23f, .61f, .94f, SKY),
            new Burst(2010, 455, 1480, .77f, .59f, .95f, ROSE),
            new Burst(2230, 490, 1560, .50f, .40f, 1.24f, GOLD)
    };

    // Reuse the buffers for four staggered rings. Batch full-opacity sparks into four draws per ring.
    private static final int RING = 16;
    private static final float[] X = new float[RING * 4], Y = new float[RING * 4];
    static {
        for (int i = 0; i < X.length; i++) {
            double angle = (i % RING) * (2 * Math.PI / RING) + (i / RING) * .103
                    + .04 * Math.sin(i * 5.8);
            float reach = 1f - .145f * (i / RING) - .135f * ((i * 31) % 73) / 73f;
            X[i] = (float) Math.cos(angle) * reach;
            Y[i] = (float) Math.sin(angle) * reach;
        }
    }
    private final float[] trails = new float[4 * RING];
    private final float[] tips = new float[2 * RING];
    private final float[] glints = new float[16];

    void drawAt(Canvas canvas, long age) {
        if (age <= 0 || age >= DURATION_MS) return;
        float w = right - left, h = bottom - top;
        float from = top + Math.min(84 * dp, h * .23f);
        float room = bottom - Math.min(124 * dp, h * .29f) - from;
        if (room < 96 * dp || w < 140 * dp) return;
        float radius = Math.min(154 * dp, Math.min(.25f * w, .255f * room));
        int save = canvas.save();
        canvas.clipRect(left, from, right, from + room);
        int[] colours = dark ? NIGHT : DAY;
        for (int i = 0; i < SHOW.length; i++) {
            Burst b = SHOW[i];
            int elapsed = (int) age - b.launch;
            if (elapsed <= 0 || elapsed >= b.rise + b.life) continue;
            float x = left + w * b.x, y = from + room * b.y, r = radius * b.scale;
            int a = colours[b.colour], z = colours[b.colour + 1];
            if (elapsed < b.rise) {
                rocket(canvas, elapsed / (float) b.rise, x, y, r, a, z, b.x < .5f ? .24f : -.24f);
            } else {
                bloom(canvas, (elapsed - b.rise) / (float) b.life, x, y, r, i, a, z);
            }
        }
        canvas.restoreToCount(save);
    }

    private void rocket(Canvas c, float u, float x, float y, float radius, int a, int b, float skew) {
        for (int k = 0; k < 12; k++) {
            float t = u - k * .024f;
            if (t < 0) break;
            float q = 1f - t;
            float px = x + skew * radius * q;
            float py = y + radius * q * (1.48f + .74f * q);
            float visible = visibility(px, py, 3 * dp);
            if (visible == 0f) continue;
            ink.setColor(k % 2 == 0 ? a : b);
            ink.setAlpha((int) ((215 - 17 * k) * visible * Math.min(1f, t * 6f)));
            c.drawCircle(px, py, dp * (k == 0 ? 2.15f : 1.4f - k * .085f), ink);
        }
    }

    private void bloom(Canvas c, float u, float x, float y, float radius, int seed, int a, int b) {
        float skew = ((seed * 7) % 13 - 6) * .056f;
        float thickness = Math.min(dp, radius / 46f);
        for (int ring = 0; ring < 4; ring++) {
            float t = u / (1f - .089f * ring);
            if (t >= 1f) break;
            float q = 1f - t;
            float drag = 1f - q * q * q * q;
            float tail = Math.min(drag, .045f + .16f * (1f - drag));
            float fade = Math.min(1f, q * 2.35f);
            float w = thickness * (1.52f - .14f * ring) * (.65f + fade * .35f);
            float alpha = (ring % 2 == 0 ? 235f : 192f) * fade * Math.min(1f, .32f + 12f * t);
            int n = 0, stars = 0;
            for (int k = 0; k < RING; k++) {
                int i = ring * RING + k;
                float dx = (X[i] - skew * Y[i]) * radius;
                float dy = (Y[i] + skew * X[i]) * radius;
                float fall = radius * (.46f + ((i + seed) % 5) * .044f);
                float px = x + dx * drag;
                float py = y + dy * drag + fall * u * u;
                float tx = dx * tail, ty = dy * tail + .085f * fall * u;
                float margin = Math.max(3.5f * w, Math.max(Math.abs(tx), Math.abs(ty)) + w);
                float visibility = visibility(px, py, margin);
                if (visibility <= 0) continue;
                if (visibility < 1f) {
                    // Small fading tips preserve a soft boundary around controls.
                    ink.setColor((ring & 1) == 0 ? a : b);
                    ink.setAlpha((int) (alpha * visibility));
                    c.drawCircle(px, py, w * visibility, ink);
                    continue;
                }
                trails[n * 4] = px - tx;
                trails[n * 4 + 1] = py - ty;
                trails[n * 4 + 2] = tips[n * 2] = px;
                trails[n * 4 + 3] = tips[n * 2 + 1] = py;
                n++;
                if (k % 8 == (seed + ring * 3) % 8 && t > .14f) {
                    float d = w * (1f + 1.75f * fade);
                    glints[stars++] = px - d; glints[stars++] = py;
                    glints[stars++] = px + d; glints[stars++] = py;
                    glints[stars++] = px; glints[stars++] = py - d;
                    glints[stars++] = px; glints[stars++] = py + d;
                }
            }
            if (n == 0) continue;
            ink.setColor((ring & 1) == 0 ? a : b);
            ink.setAlpha((int) (alpha * .16f));
            ink.setStrokeWidth(4.2f * w);
            c.drawPoints(tips, 0, n * 2, ink);
            ink.setAlpha((int) (alpha * .72f));
            ink.setStrokeWidth(w);
            c.drawLines(trails, 0, n * 4, ink);
            ink.setAlpha((int) alpha);
            ink.setStrokeWidth(1.84f * w);
            c.drawPoints(tips, 0, n * 2, ink);
            if (stars > 0) {
                ink.setStrokeWidth(.68f * thickness);
                c.drawLines(glints, 0, stars, ink);
            }
        }
    }
}
