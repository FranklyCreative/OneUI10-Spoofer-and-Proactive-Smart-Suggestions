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

    // Normalised trajectories are sampled at elapsed time, so 60 and 120 Hz follow the same path.
    void drawAt(Canvas canvas, long age) {
        if (age < 0 || age >= DURATION_MS) return;
        float w = right - left, h = bottom - top;
        float from = top + Math.min(84 * dp, h * .23f);
        float room = bottom - Math.min(124 * dp, h * .29f) - from;
        if (room < 96 * dp || w < 140 * dp) return;
        float radius = Math.min(144 * dp, Math.min(.245f * w, .26f * room));
        int save = canvas.save();
        canvas.clipRect(left, from, right, from + room);
        // The two sides lead into a slightly larger central gold burst.
        burst(canvas, age - 100, left + w * .25f, from + room * .31f, radius * .88f,
                1, dark ? 0xff64dfff : 0xff008db9, dark ? 0xff91a8ff : 0xff6055df);
        burst(canvas, age - 695, left + w * .74f, from + room * .40f, radius,
                2, dark ? 0xffff9fd7 : 0xffdf338c, dark ? 0xffffc481 : 0xffea6424);
        burst(canvas, age - 1460, left + w * .31f, from + room * .52f, radius * .77f,
                3, dark ? 0xff67f3ce : 0xff008f76, dark ? 0xff79ccff : 0xff177bcf);
        burst(canvas, age - 2170, left + w * .56f, from + room * .32f, radius * 1.12f,
                4, dark ? 0xffffce64 : 0xffe67808, dark ? 0xfffff5ca : 0xffffb624);
        canvas.restoreToCount(save);
    }

    private static final int COUNT = 48;
    private static final float[] X = new float[COUNT], Y = new float[COUNT];
    static {
        for (int i = 0; i < COUNT; i++) {
            double angle = 2.3999632297 * i;
            float size = .48f + .51f * ((i * 67) % 101) / 100f;
            X[i] = (float) Math.cos(angle) * size;
            Y[i] = (float) Math.sin(angle) * size;
        }
    }

    private void burst(Canvas c, long age, float x, float y, float radius, int seed, int a, int b) {
        if (age < 0 || age >= 2110) return;
        float skew = seed % 2 == 0 ? -.24f : .24f;
        if (age < 510) {
            float u = age / 510f;
            for (int k = 0; k < 12; k++) {
                float t = u - k * .021f;
                if (t < 0) break;
                float q = 1f - t;
                float px = x - skew * radius * q;
                float py = y + radius * q * (1.48f + .74f * q);
                float visible = visibility(px, py, 3 * dp);
                if (visible == 0f) continue;
                ink.setColor(k % 2 == 0 ? a : b);
                ink.setAlpha((int) ((215 - 17 * k) * visible * Math.min(1f, t * 6f)));
                c.drawCircle(px, py, dp * (k == 0 ? 2.15f : 1.4f - k * .085f), ink);
            }
            return;
        }
        float u = (age - 510) / 1600f;
        float drag = 1f - (1f - u) * (1f - u) * (1f - u) * (1f - u);
        float tail = .035f + .145f * (1f - drag);
        for (int i = 0; i < COUNT; i++) {
            float life = .67f + .33f * ((i * 23 + seed) % 37) / 36f;
            float t = u / life;
            if (t >= 1f) continue;
            float fade = Math.min(1f, (1f - t) * 2.1f);
            // Stagger the embers without pulsing the whole screen.
            float light = (i + seed) % 4 == 0 ? 1f : .77f;
            int alpha = (int) (235 * fade * light * Math.min(1f, .32f + 12f * u));
            float dx = (X[i] - skew * Y[i]) * radius;
            float dy = (Y[i] + skew * X[i]) * radius;
            float fall = radius * (.48f + (i % 5) * .044f);
            float px = x + dx * drag;
            float py = y + dy * drag + fall * u * u;
            float w = dp * (1.05f + (i % 3) * .32f) * (.65f + fade * .35f);
            float clearance = Math.max(3f * w, radius * Math.min(tail, drag) + .085f * fall * u + w);
            alpha = (int) (alpha * visibility(px, py, clearance));
            if (alpha == 0) continue;
            ink.setColor((i + seed) % 3 == 0 ? a : b);
            ink.setAlpha(alpha / 6);
            c.drawCircle(px, py, 2.25f * w, ink);
            ink.setAlpha(alpha * 2 / 3);
            ink.setStrokeWidth(.93f * w);
            c.drawLine(px - dx * Math.min(tail, drag), py - dy * Math.min(tail, drag)
                    - .085f * fall * u, px, py, ink);
            ink.setAlpha(alpha);
            c.drawCircle(px, py, .88f * w, ink);
            if (i % 8 == seed && u > .16f) {
                float r = w * (1f + 1.85f * fade);
                ink.setStrokeWidth(.66f * dp);
                c.drawLine(px - r, py, px + r, py, ink);
                c.drawLine(px, py - r, px, py + r, ink);
            }
        }
    }
}
