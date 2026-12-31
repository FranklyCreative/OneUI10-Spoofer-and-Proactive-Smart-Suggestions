package uk.localresearch.oneuimodule2;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;

import java.util.Calendar;
import java.util.Random;

/** December decoration behind the fixed toolbar control. Never part of a preview or export. */
public final class DecemberSnow extends FrameLayout {
    private static final String ENABLED = "december_snow";
    private static int[] targets = new int[0];

    public static boolean enabled(Context context) {
        return preferences(context).getBoolean(ENABLED, true);
    }

    public static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences("seasonal_appearance", Context.MODE_PRIVATE);
    }

    public static void setEnabled(Activity activity, boolean enabled) {
        preferences(activity).edit().putBoolean(ENABLED, enabled).apply();
        if (!enabled) stop(activity);
        else if (allowed(activity) && overlay(activity) == null) start(activity, SnowField.LIFE_MS);
    }

    public static void stop(Activity activity) {
        ViewGroup root = activity.findViewById(android.R.id.content);
        if (root == null) return;
        for (int i = root.getChildCount() - 1; i >= 0; i--) {
            if (root.getChildAt(i) instanceof DecemberSnow) root.removeViewAt(i);
        }
    }

    public static boolean inSeason() {
        return Calendar.getInstance().get(Calendar.MONTH) == Calendar.DECEMBER;
    }

    static boolean eligible(int month, boolean allowed, boolean motion) {
        return month == Calendar.DECEMBER && allowed && motion;
    }

    private static boolean motion(Context context) {
        PowerManager power = context.getSystemService(PowerManager.class);
        return ValueAnimator.areAnimatorsEnabled() && (power == null || !power.isPowerSaveMode());
    }

    private static boolean allowed(Context context) {
        return eligible(Calendar.getInstance().get(Calendar.MONTH), enabled(context), motion(context));
    }

    /** Opening the app counts, even if Android kept it in memory or is restoring it. Rotating does not. */
    static boolean freshStart(boolean retained, boolean restored) {
        return !retained || !restored;
    }

    public static void onLaunch(Activity activity, boolean restored, int... targetIds) {
        targets = targetIds.clone();
        if (overlay(activity) != null) return;
        if (allowed(activity)) {
            boolean launch = freshStart(activity.getLastNonConfigurationInstance() != null, restored);
            start(activity, launch ? SnowField.LIFE_MS : 0L);
        }
    }

    /** Watches the window's touches. Nothing is consumed, so the app behaves as before. */
    public static void onTouch(Activity activity, MotionEvent event) {
        DecemberSnow snow = overlay(activity);
        if (snow != null) snow.observe(event);
    }

    private static DecemberSnow overlay(Activity activity) {
        ViewGroup root = activity.findViewById(android.R.id.content);
        if (root == null) return null;
        for (int i = root.getChildCount() - 1; i >= 0; i--) {
            if (root.getChildAt(i) instanceof DecemberSnow) return (DecemberSnow) root.getChildAt(i);
        }
        return null;
    }

    private static DecemberSnow start(Activity activity, long life) {
        ViewGroup root = activity.findViewById(android.R.id.content);
        if (root == null) return null;
        DecemberSnow snow = new DecemberSnow(activity, root, targets);
        snow.end = life;
        root.addView(snow, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        return snow;
    }

    private final ViewGroup root;
    private final float dp = getResources().getDisplayMetrics().density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect safe = new Rect(), temp = new Rect();
    private final Point origin = new Point();
    private final int[] onScreen = new int[2];
    private final int[] ids;
    private final View[] controls;
    private final SnowField field;
    private final float[] points;
    private long start = -1, previous, nextScan, elapsed, end = SnowField.LIFE_MS;
    private boolean ready;
    private long nextEligibilityCheck, quietUntil;
    private final android.view.ViewTreeObserver.OnScrollChangedListener scrolling =
            () -> quietUntil = SystemClock.uptimeMillis() + 140L;

    DecemberSnow(Activity activity, ViewGroup root, int[] ids) {
        super(activity);
        this.root = root;
        this.ids = ids;
        setWillNotDraw(false);
        setAlpha(0f);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        setClipChildren(false);
        controls = new View[ids.length];
        ActivityManager memory = activity.getSystemService(ActivityManager.class);
        int count = SnowField.flakeCount(getResources().getConfiguration().screenWidthDp,
                memory != null && memory.isLowRamDevice());
        field = new SnowField(dp, count, ids.length, new Random());
        // Falling, loose and settled snow each hold at most "count" flakes.
        points = new float[count * 4];
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnScrollChangedListener(scrolling);
        postOnAnimation(tick);
    }

    @Override protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnScrollChangedListener(scrolling);
        removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!isAttachedToWindow()) return;
            long now = SystemClock.uptimeMillis();
            // Keep the two decorations separate on New Year's Eve. Resume snow after the burst.
            if (NewYearFireworks.find(root) != null) {
                if (getAlpha() != 0f) setAlpha(0f);
                previous = now;
                postDelayed(this, 120);
                return;
            }
            if (start < 0) start = previous = now;
            elapsed = now - start;
            if (!ValueAnimator.areAnimatorsEnabled() || !isShown()
                    || (now >= nextEligibilityCheck && !allowed(getContext()))) {
                root.removeView(DecemberSnow.this);
                return;
            }
            if (now >= nextEligibilityCheck) nextEligibilityCheck = now + 1500;
            if (getWidth() > 0 && getHeight() > 0 && hasWindowFocus()) {
                boolean scan = now >= nextScan;
                if (scan) nextScan = now + 160;
                locateControls(scan, now < quietUntil);
                if (!safe.isEmpty()) {
                    field.density(elapsed, end);
                    field.step(Math.min(0.06f, (now - previous) / 1000f), elapsed / 1000f);
                    ready = true;
                    if (getAlpha() < 1f) setAlpha(Math.min(1f, elapsed / 350f));
                    invalidate();
                }
            }
            previous = now;
            // The page still scrolls at its native refresh rate. An idle overlay needs fewer frames.
            if (!hasWindowFocus()) postDelayed(this, 180);
            else if (now < quietUntil || elapsed >= end + 1200) postOnAnimationDelayed(this, 22);
            else postOnAnimationDelayed(this, 8);
        }
    };

    private void observe(MotionEvent event) {
        getLocationOnScreen(onScreen);
        float x = event.getRawX() - onScreen[0], y = event.getRawY() - onScreen[1];
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                end = SnowField.extend(end, elapsed);
                field.touchDown(x, y, event.getEventTime());
                break;
            case MotionEvent.ACTION_MOVE:
                quietUntil = SystemClock.uptimeMillis() + 140L;
                field.touchMove(x, y, event.getEventTime());
                break;
            case MotionEvent.ACTION_UP:
                field.touchUp(x, y, event.getEventTime());
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                field.touchCancel();
                break;
            default:
        }
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        nextScan = 0;
    }

    /** Only named controls can collect snow. Sample their current bounds and release them on scroll. */
    private void locateControls(boolean scan, boolean moving) {
        if (!getGlobalVisibleRect(safe, origin)) { safe.setEmpty(); return; }
        safe.offset(-origin.x, -origin.y);
        WindowInsets wi = getRootWindowInsets();
        if (wi != null) {
            Insets bars = wi.getSystemWindowInsets();
            safe.left += bars.left;
            safe.top += bars.top;
            safe.right -= bars.right;
            safe.bottom -= bars.bottom;
        }
        if (safe.isEmpty()) return;
        field.bounds(safe.left, safe.top, safe.right, safe.bottom);
        for (int i = 0; i < ids.length; i++) {
            if (moving) { field.moving(i); nextScan = 0; continue; }
            if (scan) {
                View current = root.findViewById(ids[i]);
                if (current != controls[i]) field.moving(i);
                controls[i] = current;
            }
            View target = controls[i];
            Rect r = temp;
            if (target == null || !target.isShown() || target.getAlpha() < .5f ||
                    !target.getGlobalVisibleRect(r) || r.height() < target.getHeight() * .9f) {
                field.moving(i);
                continue;
            }
            r.offset(-origin.x, -origin.y);
            // Keep flakes on the flat crown, away from rounded ends and button text.
            int inset = Math.min(r.width() / 4, r.height() / 2);
            r.inset(inset, 0);
            if (r.width() < 10 * dp || r.top < safe.top || r.top >= safe.bottom) field.moving(i);
            else {
                SnowField.Ledge last = field.ledges[i];
                if (last.active && (r.top != last.top || r.left != last.left || r.right != last.right))
                    field.moving(i);
                field.ledge(i, r.left, r.top, r.right);
            }
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        if (!ready) return;
        int save = canvas.save();
        canvas.clipRect(safe);
        // No path, outline, shadow or baseline joining resting flakes.
        if (SystemClock.uptimeMillis() >= quietUntil) {
            int settled = field.settledPoints(points);
            dots(canvas, settled, field.settledRadius(), 0xE0FFFFFF, 0f);
        }
        for (int layer = 0; layer < SnowField.LAYERS; layer++) {
            int n = field.points(layer, points);
            // A neutral, low-contrast shadow stays readable on light cards.
            dots(canvas, n, field.radius(layer) + .24f * dp, 0x42272727, .22f * dp);
            dots(canvas, n, field.radius(layer), (0xA8 + layer * 0x2A) << 24 | 0xFFFFFF, 0f);
        }
        canvas.restoreToCount(save);
    }

    /** One batched draw per layer keeps several hundred flakes cheap. */
    private void dots(Canvas canvas, int count, float radius, int color, float drop) {
        if (count == 0) return;
        paint.setStrokeWidth(radius * 2);
        paint.setColor(color);
        canvas.translate(0, drop);
        canvas.drawPoints(points, 0, count, paint);
        canvas.translate(0, -drop);
    }
}
