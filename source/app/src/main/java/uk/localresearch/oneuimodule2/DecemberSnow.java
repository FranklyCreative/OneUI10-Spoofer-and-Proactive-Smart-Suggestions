package uk.localresearch.oneuimodule2;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Display;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;


import java.util.Calendar;
import java.util.Random;

/** Touch passes through. Flakes can settle on real visible controls and the lower bank. */
public final class DecemberSnow extends View {
    private static final String ENABLED = "december_snow";
    static final long SAVER_FRAME_MS = 36L; // about 28 fps, independent of a 60/120 Hz display
    private static final int COS_STEPS = 256;
    private static final float RAD_TO_COS_IDX = COS_STEPS / 6.2831853f;
    private static final float[] COS_TABLE = new float[COS_STEPS];

    static {
        for (int i = 0; i < COS_STEPS; i++) {
            COS_TABLE[i] = (float) Math.cos((i * 6.2831853) / COS_STEPS);
        }
    }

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
        if (activity == null) return;
        ViewGroup root = activity.findViewById(android.R.id.content);
        if (root == null) return;
        for (int i = root.getChildCount() - 1; i >= 0; i--) {
            if (root.getChildAt(i) instanceof DecemberSnow) {
                DecemberSnow snow = (DecemberSnow) root.getChildAt(i);
                if (!enabled(activity)) snow.field.reset();
                root.removeViewAt(i);
            }
        }
    }

    static boolean eligible(int month, boolean allowed, boolean motion) {
        return month == Calendar.DECEMBER && allowed && motion;
    }

    /** Some phones turn off framework animators in power saving even when the user
     * explicitly allows motion. A zero system animation scale always wins. */
    static boolean motionAllowed(Context context) {
        PowerManager power = context.getSystemService(PowerManager.class);
        return motionAllowed(context, power != null && power.isPowerSaveMode());
    }

    private static boolean motionAllowed(Context context, boolean saving) {
        boolean framework = ValueAnimator.areAnimatorsEnabled();
        try {
            float scale = Settings.Global.getFloat(context.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE, framework ? 1f : 0f);
            return allowsMotion(scale, framework, saving);
        } catch (RuntimeException unavailable) {
            return framework;
        }
    }

    static boolean allowsMotion(float scale, boolean framework, boolean saving) {
        return Float.isFinite(scale) && scale > 0f && (framework || saving);
    }

    static String summary(Context context) {
        if (!motionAllowed(context)) return context.getString(R.string.snow_reduced_motion);
        PowerManager power = context.getSystemService(PowerManager.class);
        return context.getString(power != null && power.isPowerSaveMode()
                ? R.string.snow_power_saving : R.string.snow_summary);
    }

    // The first frame of each local minute rechecks the date. Clock and time-zone
    // changes therefore need no alarm, broadcast receiver or per-frame Calendar.
    static long seasonCheckDelay(Calendar local) {
        if (local.get(Calendar.MONTH) != Calendar.DECEMBER) return 0L;
        return 60_000L - local.get(Calendar.SECOND) * 1000L - local.get(Calendar.MILLISECOND);
    }

    static int flakeCount(int widthDp) {
        return Math.max(208, Math.min(SnowField.LIMIT, widthDp));
    }

    static int flakeCount(int widthDp, boolean saving) {
        int normal = flakeCount(widthDp);
        return saving ? Math.round(normal * .5f) : normal;
    }

    static int flakeCount(int widthDp, int heightDp, boolean saving) {
        // Keep short pop-ups and landscape windows readable at larger flake sizes.
        int areaLimit = (int) Math.min(SnowField.LIMIT,
                Math.max(96L, (long) widthDp * heightDp / 560));
        int count = Math.min(flakeCount(widthDp), areaLimit);
        return saving ? Math.round(count * .5f) : count;
    }

    // Android retains the previous instance on rotation, but not after process death.
    static boolean freshStart(boolean retained, boolean restored) {
        return !retained || !restored;
    }

    /** Attaches or resumes continuous December snow on the activity window if eligible. */
    public static void onLaunch(Activity activity, boolean restored, int... targetIds) {
        attach(activity, targetIds);
    }

    public static void attach(Activity activity, int... targetIds) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        boolean motion = motionAllowed(activity);
        if (!eligible(Calendar.getInstance().get(Calendar.MONTH), enabled(activity), motion)) {
            stop(activity);
            return;
        }
        ViewGroup root = activity.findViewById(android.R.id.content);
        if (root == null) return;
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (child instanceof DecemberSnow) {
                ((DecemberSnow) child).resumeLoop();
                return;
            }
        }
        root.addView(new DecemberSnow(activity, root, targetIds),
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** Non-consuming touch pass-through from {@link Activity#dispatchTouchEvent(MotionEvent)}. */
    public static void onTouch(Activity activity, MotionEvent ev) {
        if (activity == null || ev == null) return;
        ViewGroup root = activity.findViewById(android.R.id.content);
        if (root == null) return;
        for (int i = root.getChildCount() - 1; i >= 0; i--) {
            View child = root.getChildAt(i);
            if (child instanceof DecemberSnow) {
                ((DecemberSnow) child).handleTouch(ev);
                return;
            }
        }
    }

    private static float fastCos(float rad) {
        int idx = ((int) (rad * RAD_TO_COS_IDX)) & (COS_STEPS - 1);
        return COS_TABLE[idx];
    }

    private final SnowField field;
    private final SnowDrift floor;
    private final SnowCaps caps;
    private final SnowCaps.Spill spill = this::dropFromControl;
    private float fallTilt, targetTilt, transportTime;
    private android.hardware.SensorManager sensors;
    private final android.hardware.SensorEventListener tiltListener = new android.hardware.SensorEventListener() {
        @Override public void onAccuracyChanged(android.hardware.Sensor s, int accuracy) {}
        @Override public void onSensorChanged(android.hardware.SensorEvent event) {
            android.view.Display screen = getDisplay();
            int rotation = screen == null ? 0 : screen.getRotation();
            targetTilt = projectedTilt(event.values[0], event.values[1], rotation);
        }
    };
    static float projectedTilt(float x, float y, int rotation) {
        float right = rotation == 1 ? y : rotation == 2 ? x : rotation == 3 ? -y : -x;
        if (!Float.isFinite(right)) return 0f;
        return Math.max(-1f, Math.min(1f, right / android.hardware.SensorManager.GRAVITY_EARTH));
    }
    private void listenTilt() {
        sensors = getContext().getSystemService(android.hardware.SensorManager.class);
        if (sensors == null) return;
        for (int type : new int[]{android.hardware.Sensor.TYPE_GRAVITY, android.hardware.Sensor.TYPE_ACCELEROMETER}) {
            try {
                android.hardware.Sensor s = sensors.getDefaultSensor(type);
                int delay = powerSaving ? android.hardware.SensorManager.SENSOR_DELAY_UI
                        : android.hardware.SensorManager.SENSOR_DELAY_GAME;
                if (s != null && sensors.registerListener(tiltListener, s, delay)) break;
            } catch (RuntimeException unavailable) {
                // Gravity can disappear while a Fold changes displays. Try the accelerometer.
            }
        }
    }
    private void stopTilt() {
        if (sensors != null) sensors.unregisterListener(tiltListener);
        sensors = null;
        targetTilt = 0f;
    }
    private void advanceTilt(float dt) {
        fallTilt += (targetTilt - fallTilt) * (1f - (float)Math.exp(-5.2f * dt));
        transportTime += dt;
        if (transportTime < .05f) return;
        transportTime %= .05f;
        if (Math.abs(fallTilt) < .06f) return;
        floor.traceTilt(fallTilt, 9f);
        caps.slide(fallTilt, spill);
    }
    private void seedFirstDust() {
        dust(floor, 4.8f);
    }
    private void dust(SnowDrift drift, float amount) {
        int n = drift.segments();
        float phase = rng.nextFloat() * 6.28f;
        for (int i = 2; i < n-1; i++) {
            float f = (float)i / n;
            float rim = Math.min(1f, Math.min(f, 1-f) * 11f);
            int layers = (int)(amount * rim * (.64f + .33f * Math.cos(f*14f + phase) +
                    .24f * Math.sin(f*31f + phase) + rng.nextFloat()*.25f));
            for (int j = 0; j < layers; j++) drift.deposit(f, .71f);
        }
        drift.relax();
    }
    private void brushOthers(MotionEvent e) {
        for (int i = 1; i < e.getPointerCount(); i++) {
            disturbDriftsNear(e.getX(i)-winLoc[0], e.getY(i)-winLoc[1], 220f, 0f, -160f * dp);
        }
    }

    private final ViewGroup root;
    private final PowerManager powerManager;
    private boolean powerSaving;
    private long nextPolicyMs;
    private final float dp;
    private final float invDp;
    private final Random rng = new Random();

    // Pre-allocated paints for batched drawPoints (ZERO per-frame allocations).
    private final Paint farOutline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint farPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint midOutline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint midPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint nearOutline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint nearPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint driftPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect safe;
    private int clipBottom;
    private final int[] winLoc = new int[2];

    // Primitive Structure-of-Arrays for all flakes (ZERO Flake objects).
    private int count;
    private final float[] px;
    private final float[] py;
    private final float[] vx;
    private final float[] vy;
    private final float[] baseVy;
    private final float[] phase;
    private final float[] sway;
    private final byte[] layer;

    // Pre-allocated batched drawPoints vertex buffers (x, y pairs per depth layer).
    private final float[] farPts;
    private final float[] midPts;
    private final float[] nearPts;
    private int farCount;
    private int midCount;
    private int nearCount;

    // Interactive finger vortex & drift-carving state.
    private boolean touchActive;
    private float touchX, touchY;
    private float lastTouchX, lastTouchY;
    private float touchVx, touchVy;
    private long lastTouchMs;
    private float wakeTimer;
    private float tapBurst;
    private int puffCursor;

    // Animation loop state (continuous while visible).
    private long nextSeasonMs;
    private long previousMs;
    private long nextBoundsMs;
    private long nextRelaxMs;
    private int frameSalt;
    private boolean initialized;
    private boolean loopRunning;

    DecemberSnow(Activity activity, ViewGroup root, int[] ids) {
        super(activity);
        this.root = root;
        this.powerManager = activity.getSystemService(PowerManager.class);
        powerSaving = powerManager != null && powerManager.isPowerSaveMode();
        this.dp = getResources().getDisplayMetrics().density;
        this.invDp = 1f / Math.max(0.5f, dp);
        setWillNotDraw(false);
        field = SnowField.forActivity(activity);
        safe = field.bounds;
        floor = field.floor;
        setAlpha(field.startMs < 0 ? 0f : Math.min(1f, (SystemClock.uptimeMillis() - field.startMs) / 350f));
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);

        px = field.px;
        py = field.py;
        vx = field.vx;
        vy = field.vy;
        baseVy = field.baseVy;
        phase = field.phase;
        sway = field.sway;
        layer = new byte[SnowField.LIMIT];

        int farCap = 0, midCap = 0, nearCap = 0;
        for (int i = 0; i < SnowField.LIMIT; i++) {
            int bucket = (i * 37) % 100; // preserve all three layers even in a small power-saving window
            byte l = (byte) (bucket < 55 ? 0 : (bucket < 88 ? 1 : 2));
            layer[i] = l;
            if (l == 0) farCap++;
            else if (l == 1) midCap++;
            else nearCap++;
        }
        farPts = new float[farCap * 2];
        midPts = new float[midCap * 2];
        nearPts = new float[nearCap * 2];

        boolean night = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        caps = new SnowCaps(root, this, ids, night);
        configurePointPaints(night);

    }

    private void configurePointPaints(boolean night) {
        // Two concentric dots give a narrow, continuous rim even against white cards.
        float farDiam = 1.46f * dp;
        float midDiam = 2.36f * dp;
        float nearDiam = 3.55f * dp;
        setupDotPaint(farOutline, farDiam + .66f * dp, night ? 0x378C9095 : 0x6C787B80);
        setupDotPaint(farPaint, farDiam, 0xCDEEF2F6);
        setupDotPaint(midOutline, midDiam + .79f * dp, night ? 0x5091969D : 0x8073767A);
        setupDotPaint(midPaint, midDiam, 0xE9FCFDFE);
        setupDotPaint(nearOutline, nearDiam + .91f * dp, night ? 0x619B9EA4 : 0x90727479);
        setupDotPaint(nearPaint, nearDiam, 0xF8FFFFFF);
    }

    private static void setupDotPaint(Paint p, float strokeWidth, int color) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(strokeWidth);
        p.setColor(color);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        caps.attach();
        resumeLoop();
    }

    @Override
    protected void onDetachedFromWindow() {
        pauseLoop();
        caps.detach();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) resumeLoop();
        else pauseLoop();
    }

    void resumeLoop() {
        if (loopRunning || !isAttachedToWindow()) return;
        loopRunning = true;
        listenTilt();
        previousMs = SystemClock.uptimeMillis();
        nextPolicyMs = nextSeasonMs = nextBoundsMs = 0L;
        postOnAnimation(tick);
    }

    private void pauseLoop() {
        if (!loopRunning) return;
        loopRunning = false;
        stopTilt();
        clearTouch();
        removeCallbacks(tick);
    }

    private boolean canAnimateNow() {
        if (powerManager != null && !powerManager.isInteractive()) return false;
        try {
            Display d = getDisplay();
            if (d != null && d.getState() != Display.STATE_ON) return false;
        } catch (Throwable ignored) {}
        return isShown() && getWindowVisibility() == VISIBLE;
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!loopRunning || !isAttachedToWindow()) return;
            long now = SystemClock.uptimeMillis();
            if (now >= nextSeasonMs) {
                long delay = seasonCheckDelay(Calendar.getInstance());
                if (delay == 0L) {
                    pauseLoop();
                    field.reset();
                    root.removeView(DecemberSnow.this);
                    return;
                }
                nextSeasonMs = now + delay;
            }
            if (now >= nextPolicyMs) {
                boolean saving = powerManager != null && powerManager.isPowerSaveMode();
                if (!enabled(getContext()) || !motionAllowed(getContext(), saving)) {
                    pauseLoop();
                    root.removeView(DecemberSnow.this);
                    return;
                }
                if (powerSaving != saving) {
                    powerSaving = saving;
                    stopTilt();
                    listenTilt();
                    nextBoundsMs = 0L;
                }
                nextPolicyMs = now + 250L;
            }
            if (!canAnimateNow()) {
                pauseLoop();
                return;
            }
            if (field.startMs < 0L) field.startMs = previousMs = now;
            long elapsed = now - field.startMs;
            float dt = Math.min(0.05f, Math.max(0.001f, (now - previousMs) * 0.001f));
            previousMs = now;

            if (getWidth() > 0 && getHeight() > 0) {
                if (now >= nextBoundsMs) {
                    updateBounds();
                    nextBoundsMs = now + 220L;
                }
                if (initialized) {
                    if (now >= nextRelaxMs) {
                        floor.relax();
                        nextRelaxMs = now + 450L;
                    }
                    advanceTilt(dt);
                    step(dt, elapsed * 0.001f);
                    float targetAlpha = Math.min(1f, elapsed / 350f);
                    if (getAlpha() != targetAlpha) setAlpha(targetAlpha);
                    invalidate();
                }
            }
            if (powerSaving) {
                postDelayed(this, Math.max(1L, SAVER_FRAME_MS - (SystemClock.uptimeMillis() - now)));
            } else {
                postOnAnimation(this);
            }
        }
    };

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        updateBounds();
        nextBoundsMs = 0L;
    }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        nextBoundsMs = 0L;
        if (getWidth() > 0 && getHeight() > 0) updateBounds();
        return super.onApplyWindowInsets(insets);
    }

    private void clearTouch() {
        touchActive = false;
        touchVx = touchVy = tapBurst = wakeTimer = 0f;
    }

    /** Handles non-consuming window touch events to create air eddies and carve settled drifts. */
    void handleTouch(MotionEvent ev) {
        if (!initialized || safe.isEmpty()) return;
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_CANCEL) {
            clearTouch();
            return;
        }
        getLocationInWindow(winLoc);
        float x = ev.getX() - winLoc[0];
        float y = ev.getY() - winLoc[1];
        long now = SystemClock.uptimeMillis();

        if (action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_POINTER_DOWN) brushOthers(ev);
        if (action == MotionEvent.ACTION_POINTER_UP && ev.getActionIndex() == 0 && ev.getPointerCount() > 1) {
            // The surviving pointer must not inherit a fling from the lifted finger.
            clearTouch();
            touchActive = true;
            touchX = lastTouchX = ev.getX(1) - winLoc[0];
            touchY = lastTouchY = ev.getY(1) - winLoc[1];
            lastTouchMs = now;
        } else if (action == MotionEvent.ACTION_DOWN) {
            touchActive = true;
            touchX = lastTouchX = x;
            touchY = lastTouchY = y;
            touchVx = 0f;
            touchVy = 0f;
            lastTouchMs = now;
            wakeTimer = 0.28f;
            tapBurst = 1.0f;
            disturbDriftsNear(x, y, 220f, 0f, -160f * dp);
        } else if (action == MotionEvent.ACTION_MOVE) {
            // A resize can change coordinates in the middle of a drag.
            if (!touchActive) {
                lastTouchX = x;
                lastTouchY = y;
                lastTouchMs = now;
            }
            float dt = Math.max(0.004f, (now - lastTouchMs) * 0.001f);
            float rawVx = (x - lastTouchX) / dt;
            float rawVy = (y - lastTouchY) / dt;
            float maxV = 1800f * dp;
            rawVx = Math.max(-maxV, Math.min(maxV, rawVx));
            rawVy = Math.max(-maxV, Math.min(maxV, rawVy));
            touchVx = touchVx * 0.50f + rawVx * 0.50f;
            touchVy = touchVy * 0.50f + rawVy * 0.50f;
            // Coalesced pointer events can skip an entire small button.
            int steps = Math.min(10, (int) (Math.hypot(x - lastTouchX, y - lastTouchY) * invDp / 18f));
            for (int i = 1; i < steps; i++) {
                float t = (float) i / steps;
                caps.brush(lastTouchX + (x - lastTouchX) * t, lastTouchY + (y - lastTouchY) * t,
                        28f * dp, .72f);
            }
            touchX = x;
            touchY = y;
            lastTouchX = x;
            lastTouchY = y;
            lastTouchMs = now;
            touchActive = true;
            wakeTimer = 0.24f;
            float speedDp = (float) Math.hypot(touchVx, touchVy) * invDp;
            disturbDriftsNear(x, y, speedDp, touchVx, touchVy);
        } else if (action == MotionEvent.ACTION_UP) {
            touchActive = false;
            wakeTimer = Math.max(wakeTimer, 0.22f);
        }
    }

    private void disturbDriftsNear(float x, float y, float speedDpSec, float fvx, float fvy) {
        float reachPx = 28f * dp;
        float radiusDp = Math.min(46f, 22f + speedDpSec * 0.022f);
        float strength = Math.max(0.28f, Math.min(0.85f, 0.30f + speedDpSec / 950f));

        float brushed = caps.brush(x, y, radiusDp * dp, strength);
        if (brushed > .1f) kickUpPowder(x, y, radiusDp * dp * .35f, brushed, fvx, fvy);
        if (clipBottom == safe.bottom && !safe.isEmpty() && !floor.isEmpty()) {
            if (y >= safe.bottom - 9f * dp - reachPx && y <= safe.bottom + 24f * dp) {
                float frac = Math.max(0f, Math.min(1f, (x-safe.left) / safe.width()));
                float surfY = safe.bottom - bankHeight(floor.surface(frac), frac) * dp;
                float kicked = floor.disturb(frac, radiusDp * 1.15f, strength);
                if (kicked > 0.04f) {
                    kickUpPowder(x, Math.min(safe.bottom, surfY), radiusDp * dp * 0.65f, kicked, fvx, fvy);
                }
            }
        }
    }

    private void kickUpPowder(float cx, float cy, float spreadPx, float kickedDp, float fvx, float fvy) {
        int burst = Math.min(5, Math.max(1, Math.round(kickedDp * .37f)));
        int cur = puffCursor;
        float upBase = 95f * dp;
        float upSpan = 175f * dp;
        float sideSpan = 120f * dp;
        for (int k = 0; k < burst; k++) {
            int i = cur;
            cur++;
            if (cur >= count) cur = 0;
            px[i] = cx + (rng.nextFloat() - 0.5f) * 2f * spreadPx;
            py[i] = cy - rng.nextFloat() * 6f * dp;
            vx[i] = fvx * (0.28f + rng.nextFloat() * 0.30f) + (rng.nextFloat() - 0.5f) * sideSpan;
            vy[i] = Math.min(fvy * 0.25f, 0f) - (upBase + rng.nextFloat() * upSpan);
        }
        puffCursor = cur;
    }

    private void dropFromControl(float x, float y, float tilt) {
        if (count == 0) return;
        int i = puffCursor;
        puffCursor = (i + 1) % count;
        px[i] = x;
        py[i] = y;
        vx[i] = tilt * 75f * dp;
        vy[i] = baseVy[i] + 42f * dp;
    }

    private void updateBounds() {
        WindowInsets wi = getRootWindowInsets();
        Insets bars = wi == null ? Insets.NONE : wi.getInsets(
                WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
        int keyboard = wi == null ? 0 : wi.getInsets(WindowInsets.Type.ime()).bottom;
        fitWindow(getWidth(), getHeight(), bars, keyboard);
    }

    /** Keep the bank at the bottom of the window, never on the moving keyboard edge. */
    void fitWindow(int width, int height, Insets bars, int keyboard) {
        int right = width - bars.right, bottom = height - bars.bottom;
        int visible = Math.min(bottom, height - keyboard);
        if (right <= bars.left || visible <= bars.top) {
            initialized = false;
            clearTouch();
            return;
        }
        int desired = flakeCount(Math.round((right - bars.left) / dp),
                Math.round((bottom - bars.top) / dp), powerSaving);
        boolean changed = !initialized || count != desired || safe.left != bars.left || safe.top != bars.top
                || safe.right != right || safe.bottom != bottom;
        if (!changed && clipBottom == visible) return;
        clearTouch();
        clipBottom = visible;
        if (changed) {
            int kept = field.resize(bars.left, bars.top, right, bottom, dp, desired);
            count = field.count;
            puffCursor %= count;
            if (kept == 0) seedFirstDust();
            for (int i = kept; i < count; i++) spawnFlake(i, true);
            initialized = true;
        }
        caps.fit(safe, clipBottom);
        batchPoints();
        invalidate();
    }

    private void spawnFlake(int i, boolean randomY) {
        byte l = layer[i];
        phase[i] = rng.nextFloat() * 6.2831853f;
        float hScale = Math.max(24f * dp, safe.height() * .032f);
        if (l == 0) {
            // Far dust: slow drift, delicate sway.
            baseVy[i] = hScale * (0.42f + rng.nextFloat() * 0.30f);
            sway[i] = dp * (2.5f + rng.nextFloat() * 4.0f);
        } else if (l == 1) {
            // Mid powder: medium fall and flutter.
            baseVy[i] = hScale * (0.72f + rng.nextFloat() * 0.42f);
            sway[i] = dp * (4.5f + rng.nextFloat() * 6.5f);
        } else {
            // Near micro-flakes: brisk parallax fall.
            baseVy[i] = hScale * (1.08f + rng.nextFloat() * 0.58f);
            sway[i] = dp * (7.0f + rng.nextFloat() * 9.5f);
        }
        vx[i] = 0f;
        vy[i] = baseVy[i];
        px[i] = safe.left + rng.nextFloat() * safe.width();
        py[i] = randomY
                ? safe.top + rng.nextFloat() * safe.height()
                : safe.top - rng.nextFloat() * 14f * dp;
    }

    void step(float dt, float time) {
        // Decay finger wake & tap burst smoothly after finger lift.
        if (!touchActive && wakeTimer > 0f) {
            wakeTimer = Math.max(0f, wakeTimer - dt);
            float decay = Math.max(0f, 1f - dt * 5.5f);
            touchVx *= decay;
            touchVy *= decay;
        }
        float burstNow = tapBurst;
        if (tapBurst > 0f) {
            tapBurst = Math.max(0f, tapBurst - dt * 4.5f);
        }

        boolean hasWake = touchActive || wakeTimer > 0.001f || burstNow > 0.01f;
        float wakeR = 80f * dp;
        float wakeR2 = wakeR * wakeR;
        float invWakeR = 1f / wakeR;
        float tx = touchX;
        float ty = touchY;
        float tvx = touchVx;
        float tvy = touchVy;
        float wakeStrength = touchActive ? 1f : Math.min(1f, wakeTimer / 0.22f);
        float burstForce = burstNow * 240f * dp;

        // Gentle travelling wind gusts across layers.
        float globalGust = (fastCos(time * 0.38f) * 10f + fastCos(time * 0.87f + 1.4f) * 6f) * dp;
        float safeLeft = safe.left;
        float safeRight = safe.right;
        float safeTop = safe.top;
        float safeBottom = safe.bottom;
        float safeWidth = safe.width();
        float floorBandTop = safeBottom - floor.maxHeight() * dp;
        float dragX = Math.min(1f, dt * 2.8f);
        float dragY = Math.min(1f, dt * 3.4f);

        int salt = ++frameSalt;

        for (int i = 0; i < count; i++) {
            float x = px[i];
            float y = py[i];
            float cvx = vx[i];
            float cvy = vy[i];
            byte l = layer[i];
            float layerScale = (l == 0) ? 0.55f : (l == 1 ? 0.85f : 1.25f);

            // Travelling altitude-modulated wind gust + organic flutter.
            float localWind = (globalGust + fastCos(time * 0.65f + y * 0.0045f) * 7f * dp) * layerScale;
            float flutter = sway[i] * fastCos(time * 1.45f + phase[i]);
            float targetVx = localWind + flutter + fallTilt * baseVy[i] * 1.35f;
            cvx += (targetVx - cvx) * dragX;
            cvy += (baseVy[i] - cvy) * dragY;

            // Touch radial vortex + drag wake (95%+ flakes skip via cheap AABB/R^2 reject).
            if (hasWake) {
                float dx = x - tx;
                if (dx > -wakeR && dx < wakeR) {
                    float dy = y - ty;
                    if (dy > -wakeR && dy < wakeR) {
                        float d2 = dx * dx + dy * dy;
                        if (d2 < wakeR2 && d2 > 0.25f) {
                            float dist = (float) Math.sqrt(d2);
                            float falloff = 1f - dist * invWakeR;
                            float invDist = 1f / dist;
                            float nx = dx * invDist;
                            float ny = dy * invDist;
                            float gain = falloff * wakeStrength * layerScale;
                            // Follow finger slipstream + radial puff + gentle tangential curl.
                            float swirl = (tvx >= 0f ? 1f : -1f) * 95f * dp * gain;
                            float push = (48f * dp + burstForce) * gain;
                            cvx += (tvx * 0.42f * gain + nx * push - ny * swirl) * Math.min(1f, dt * 16f);
                            cvy += (tvy * 0.42f * gain + ny * push + nx * swirl) * Math.min(1f, dt * 16f);
                        }
                    }
                }
            }

            x += cvx * dt;
            y += cvy * dt;

            // Wrap horizontally cleanly so wind gusts never starve an edge.
            if (x < safeLeft) x += safeWidth;
            else if (x >= safeRight) x -= safeWidth;

            float radius = (l == 0 ? farOutline : l == 1 ? midOutline : nearOutline).getStrokeWidth() * .5f;
            int chance = ((i * 0x632BE5AB) ^ (salt * 0x9E3779B9)) >>> 22;
            if (cvy > 0f && y < clipBottom && caps.catchFlake(px[i], py[i], x, y, radius, l, chance)) {
                spawnFlake(i, false);
                continue;
            }
            if (y + radius >= floorBandTop && cvy > 0f) {
                // Bottom floor snowbank accumulation.
                float frac = (x - safeLeft) / Math.max(1f, safeWidth);
                float surf = safeBottom - bankHeight(floor.surface(frac), frac) * dp;
                if (y + radius >= surf) {
                    if (l >= 1 && (((i + salt) * 0x5F356495) >>> 22) < 560) {
                        floor.deposit(frac, l == 2 ? .84f : .64f);
                    }
                    spawnFlake(i, false);
                    x = px[i];
                    y = py[i];
                } else {
                    px[i] = x;
                    py[i] = y;
                    vx[i] = cvx;
                    vy[i] = cvy;
                }
            } else if (y > safeBottom + 4f * dp || y < safeTop - 48f * dp) {
                spawnFlake(i, false);
                x = px[i];
                y = py[i];
            } else {
                px[i] = x;
                py[i] = y;
                vx[i] = cvx;
                vy[i] = cvy;
            }
        }
        batchPoints();
    }

    private void batchPoints() {
        int fc = 0, mc = 0, nc = 0;
        float safeTop = safe.top, safeBottom = clipBottom;
        for (int i = 0; i < count; i++) {
            float x = px[i], y = py[i];
            byte l = layer[i];
            if (y >= safeTop - 2f * dp && y <= safeBottom + 2f * dp) {
                if (l == 0) {
                    farPts[fc++] = x;
                    farPts[fc++] = y;
                } else if (l == 1) {
                    midPts[mc++] = x;
                    midPts[mc++] = y;
                } else {
                    nearPts[nc++] = x;
                    nearPts[nc++] = y;
                }
            }
        }

        farCount = fc;
        midCount = mc;
        nearCount = nc;
    }

    // A saturated bank keeps the same soft, uneven crest while the window resizes.
    // Use the same surface for painting, landing and the start of finger-driven puffs.
    static float bankHeight(float height, float fraction) {
        if (height <= 5f) return height;
        float shape = .26f + .17f * fastCos(fraction * 18f) + .08f * fastCos(fraction * 53f);
        return height - (height - 5f) * shape;
    }

    // No outlines or flat strokes. Individual clumps vanish when brushed below the threshold.
    private void drawPowder(Canvas c) {
        if (floor.isEmpty() || floor.segments() < 2) return;
        int n = floor.segments();
        float dx = (float)safe.width()/n;
        for(int pass=0;pass<2;pass++){
            driftPaint.setColor(pass==0 ? 0xffcee4f6 : 0xfffcfdff);
            for(int i=1;i<n;i++){
                float h = bankHeight(floor.height(i), (float) i / n);
                if(h < .65f) continue;
                float weight = Math.min(1f,(h-.65f)/1.25f);
                float x=safe.left + dx*i;
                float width=dx*(.64f + .49f*weight);
                float depth=h*dp;
                float y=safe.bottom-depth;
                driftPaint.setAlpha(Math.round(weight*(pass==0?177f:225f)));
                if(pass==0) c.drawOval(x-width, y, x+width, safe.bottom + depth*.8f, driftPaint);
                else c.drawOval(x-width*.9f, y + .1f*dp, x+width*.9f, y + depth*1.36f, driftPaint);
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!initialized || safe.isEmpty()) return;
        int save = canvas.save();
        canvas.clipRect(safe.left, safe.top, safe.right, clipBottom);
        caps.refresh(SystemClock.uptimeMillis(), powerSaving);
        caps.draw(canvas);
        if (clipBottom == safe.bottom) drawPowder(canvas);

        // 2. Batched drawPoints across 3 depth parallax layers (6 total GPU draw calls!).
        if (farCount > 0) {
            canvas.drawPoints(farPts, 0, farCount, farOutline);
            canvas.drawPoints(farPts, 0, farCount, farPaint);
        }
        if (midCount > 0) {
            canvas.drawPoints(midPts, 0, midCount, midOutline);
            canvas.drawPoints(midPts, 0, midCount, midPaint);
        }
        if (nearCount > 0) {
            canvas.drawPoints(nearPts, 0, nearCount, nearOutline);
            canvas.drawPoints(nearPts, 0, nearCount, nearPaint);
        }

        canvas.restoreToCount(save);
    }
}
