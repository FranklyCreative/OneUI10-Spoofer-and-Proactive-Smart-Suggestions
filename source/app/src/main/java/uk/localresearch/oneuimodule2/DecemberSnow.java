package uk.localresearch.oneuimodule2;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.TextView;

import java.util.Calendar;
import java.util.Random;

/** A transient decoration of the launch window. Never part of a preview or export. */
public final class DecemberSnow extends FrameLayout {
    private static final String ENABLED = "december_snow";
    private static final long DURATION_MS = 10_000;

    public static boolean enabled(Context context) {
        return preferences(context).getBoolean(ENABLED, true);
    }

    public static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences("seasonal_appearance", Context.MODE_PRIVATE);
    }

    public static void setEnabled(Activity activity, boolean enabled) {
        preferences(activity).edit().putBoolean(ENABLED, enabled).apply();
        if (!enabled) stop(activity);
    }

    public static void stop(Activity activity) {
        ViewGroup root = activity.findViewById(android.R.id.content);
        if (root == null) return;
        for (int i = root.getChildCount() - 1; i >= 0; i--) {
            if (root.getChildAt(i) instanceof DecemberSnow) root.removeViewAt(i);
        }
    }

    static boolean eligible(int month, boolean allowed, boolean motion) {
        return month == Calendar.DECEMBER && allowed && motion;
    }

    // Three flakes per four dp, capped so wide windows don't multiply the drawing cost.
    static int flakeCount(int widthDp) {
        return Math.max(234, Math.min(450, Math.round(widthDp * .75f)));
    }

    // Android retains the previous instance on rotation, but not after process death.
    static boolean freshStart(boolean retained, boolean restored) {
        return !retained || !restored;
    }

    public static void onLaunch(Activity activity, boolean restored, int... targetIds) {
        if (!freshStart(activity.getLastNonConfigurationInstance() != null, restored)
                || !Intent.ACTION_MAIN.equals(activity.getIntent().getAction())) return;
        PowerManager power = activity.getSystemService(PowerManager.class);
        boolean motion = ValueAnimator.areAnimatorsEnabled() && (power == null || !power.isPowerSaveMode());
        if (!eligible(Calendar.getInstance().get(Calendar.MONTH), enabled(activity), motion)) return;
        ViewGroup root = activity.findViewById(android.R.id.content);
        if (root == null) return;
        for (int i = 0; i < root.getChildCount(); i++) {
            if (root.getChildAt(i) instanceof DecemberSnow) return;
        }
        root.addView(new DecemberSnow(activity, root, targetIds),
                new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private final ViewGroup root;
    private final float dp = getResources().getDisplayMetrics().density;
    private final Random rng = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path bank = new Path();
    private final Rect safe = new Rect(), temp = new Rect(), slot = new Rect();
    private final Point origin = new Point();
    private final ImageButton off;
    private final Ledge[] ledges;
    private final Flake[] flakes;
    private long start = -1, previous, nextScan;
    private boolean initialized;

    private static final class Ledge {
        final int id;
        final Rect bounds = new Rect();
        final SnowDrift drift = new SnowDrift();
        View target;
        Ledge(int id) { this.id = id; }
    }

    private static final class Flake {
        float x, y, radius, speed, phase, amplitude;
        int opacity;
    }

    DecemberSnow(Activity activity, ViewGroup root, int[] ids) {
        super(activity);
        this.root = root;
        setWillNotDraw(false);
        setAlpha(0f);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setClipChildren(false);
        ledges = new Ledge[ids.length];
        for (int i = 0; i < ids.length; i++) ledges[i] = new Ledge(ids[i]);
        int widthDp = getResources().getConfiguration().screenWidthDp;
        flakes = new Flake[flakeCount(widthDp)];
        for (int i = 0; i < flakes.length; i++) flakes[i] = new Flake();
        off = new ImageButton(activity, null, 0);
        off.setBackgroundResource(R.drawable.snow_off_surface);
        off.setImageResource(R.drawable.ic_snow_off);
        int pad = Math.round(15 * dp);
        off.setPadding(pad, pad, pad, pad);
        off.setContentDescription(getResources().getString(R.string.snow_off));
        off.setOnClickListener(v -> setEnabled(activity, false));
        off.setVisibility(INVISIBLE);
        int touch = Math.round(48 * dp);
        addView(off, new LayoutParams(touch, touch));
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        postOnAnimation(tick);
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!isAttachedToWindow()) return;
            long now = SystemClock.uptimeMillis();
            if (start < 0) start = previous = now;
            long elapsed = now - start;
            if (elapsed >= DURATION_MS || !ValueAnimator.areAnimatorsEnabled() || !isShown()) {
                root.removeView(DecemberSnow.this);
                return;
            }
            // A launch dialog takes window focus, but the activity stays visible behind it.
            if (getWidth() > 0 && getHeight() > 0) {
                if (now >= nextScan || off.getVisibility() == VISIBLE && occupied(root)) {
                    locateControls();
                    nextScan = now + 160;
                }
                if (!safe.isEmpty()) {
                    step(Math.min(0.06f, (now - previous) / 1000f), elapsed / 1000f);
                    setAlpha(Math.min(1f, Math.min(elapsed / 350f, (DURATION_MS - elapsed) / 950f)));
                    invalidate();
                }
            }
            previous = now;
            postOnAnimation(this);
        }
    };

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        initialized = false;
        nextScan = 0;
    }

    private void locateControls() {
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
        for (Ledge edge : ledges) {
            View target = root.findViewById(edge.id);
            if (target != edge.target) {
                edge.drift.clear();
                edge.target = target;
            }
            Rect r = edge.bounds;
            if (target == null || !target.isShown() || target.getAlpha() < .5f ||
                    !target.getGlobalVisibleRect(r) || r.height() < target.getHeight() * .9f) {
                r.setEmpty();
                edge.drift.clear();
                continue;
            }
            r.offset(-origin.x, -origin.y);
            // Keep flakes on the flat crown, away from rounded ends and button text.
            int inset = Math.min(r.width() / 4, r.height() / 2);
            r.inset(inset, 0);
            if (r.width() < 10 * dp || r.top < safe.top || r.top >= safe.bottom) r.setEmpty();
            edge.drift.fit(r.width() / dp);
        }
        placeOff();
    }

    private void placeOff() {
        int size = off.getLayoutParams().width, gap = Math.round(6 * dp);
        int left = safe.left + gap, right = safe.right - size - gap;
        int top = safe.top + gap, bottom = safe.bottom - size - gap;
        if (left <= right && top <= bottom) {
            // Prefer blank header space. Leave the control hidden if all slots are in use.
            for (int row = 0; row < 3; row++) {
                int y = row == 2 ? bottom : top + row * size;
                if (y > bottom) continue;
                // A narrow gap between the editor title and Undo can fall between grid points.
                int steps = Math.max(1, (right - left) / Math.max(1, size / 4));
                for (int i = 0; i <= steps; i++) {
                    int x = right - (right - left) * i / steps;
                    slot.set(x, y, x + size, y + size);
                    int clearance = Math.round(4 * dp);
                    slot.inset(-clearance, -clearance);
                    if (!occupied(root)) {
                        off.setX(x);
                        off.setY(y);
                        off.setVisibility(VISIBLE);
                        return;
                    }
                }
            }
        }
        off.setVisibility(INVISIBLE);
    }

    private boolean occupied(View v) {
        if (v == this || v.getVisibility() != VISIBLE || v.getAlpha() <= .05f ||
                !v.getGlobalVisibleRect(temp)) return false;
        temp.offset(-origin.x, -origin.y);
        if (!Rect.intersects(slot, temp)) return false;
        if (v instanceof TextView || v instanceof android.widget.ImageView
                || v instanceof android.widget.SeekBar || v instanceof android.view.SurfaceView
                || v instanceof android.view.TextureView || v instanceof android.widget.Switch
                || ((v.isClickable() || v.isLongClickable()) && temp.height() < safe.height()/2)) return true;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) if (occupied(g.getChildAt(i))) return true;
        }
        return false;
    }

    private void spawn(Flake f, boolean first) {
        f.phase = rng.nextFloat() * 6.2832f;
        f.radius = dp * (.60f + rng.nextFloat() * .74f);
        f.amplitude = dp * (3f + rng.nextFloat() * 6f);
        f.speed = Math.max(40 * dp, safe.height() * .09f) * (.78f + rng.nextFloat() * .76f);
        f.opacity = 138 + rng.nextInt(88);
        f.x = safe.left + rng.nextFloat() * safe.width();
        f.y = first ? safe.top + rng.nextFloat() * safe.height() : safe.top - 4 * dp;
    }

    private void step(float seconds, float time) {
        for (Flake f : flakes) {
            if (!initialized) spawn(f, true);
            float last = f.y;
            f.y += f.speed * seconds;
            f.x += seconds * f.amplitude * (float) Math.cos(time * 1.5f + f.phase);
            if (f.y > safe.bottom || f.x < safe.left || f.x > safe.right) {
                spawn(f, false);
                continue;
            }
            for (Ledge edge : ledges) {
                Rect r = edge.bounds;
                if (r.isEmpty() || f.x < r.left || f.x >= r.right || last >= r.top
                        || f.y + f.radius < r.top - SnowDrift.MAX_HEIGHT * dp) continue;
                float fraction = (f.x - r.left) / r.width();
                float surface = r.top - edge.drift.surface(fraction) * dp;
                if (last + f.radius < surface && f.y + f.radius >= surface) {
                    // Some flakes pass in front of wide controls and reach the lower pills.
                    if (r.width() > safe.width() / 2 && rng.nextFloat() > .46f) continue;
                    edge.drift.deposit(fraction, f.radius / dp);
                    spawn(f, false);
                    break;
                }
            }
        }
        initialized = true;
    }

    private void drawDrift(Canvas canvas, Ledge edge) {
        Rect r = edge.bounds;
        SnowDrift drift = edge.drift;
        if (r.isEmpty() || drift.isEmpty()) return;
        int n = drift.segments();
        float dx = r.width() / (float) n;
        bank.rewind();
        bank.moveTo(r.left, r.top);
        for (int i = 1; i < n; i++) {
            float x = r.left + dx * i;
            float y = r.top - drift.height(i) * dp;
            bank.quadTo(x, y, x + dx * .5f, (y + r.top - drift.height(i + 1) * dp) * .5f);
        }
        bank.lineTo(r.right, r.top);
        bank.close();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(.7f * dp);
        paint.setColor(0x72477491);
        canvas.drawPath(bank, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xF8FFFFFF);
        canvas.drawPath(bank, paint);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (!initialized) return;
        int save = canvas.save();
        canvas.clipRect(safe);
        if (off.getVisibility() == VISIBLE) canvas.clipOutRect(slot);
        for (Ledge edge : ledges) drawDrift(canvas, edge);
        for (Flake f : flakes) {
            // A cool edge keeps the snow visible on light cards without dimming the screen.
            paint.setColor(0x66477491);
            canvas.drawCircle(f.x, f.y + dp * .20f, f.radius + dp * .30f, paint);
            paint.setColor(Color.WHITE);
            paint.setAlpha(f.opacity);
            canvas.drawCircle(f.x, f.y, f.radius, paint);
        }
        canvas.restoreToCount(save);
    }
}
