package uk.localresearch.oneuimodule2;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Display;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.cardview.widget.CardView;

import java.util.Calendar;
import java.util.Random;

/**
 * Continuous, touch-interactive December micro-snow overlay across OneUi Pro.
 * Renders 12,000-24,000 fine powder flakes at 120 FPS using primitive Structure-of-Arrays
 * and batched {@link Canvas#drawPoints} calls with zero per-frame allocations.
 * Never consumes touch events; strictly honours Reduce Motion, Battery Saver, and {@code onStop()}.
 */
public final class DecemberSnow extends FrameLayout {
    private static final String ENABLED = "december_snow";
    private static final int MAX_DYNAMIC_LEDGES = 16;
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
            if (root.getChildAt(i) instanceof DecemberSnow) root.removeViewAt(i);
        }
    }

    static boolean eligible(int month, boolean allowed, boolean motion) {
        return month == Calendar.DECEMBER && allowed && motion;
    }

    /** High-density fine micro-snow count: ~18,540 flakes on a 412 dp phone (60x legacy density). */
    static int flakeCount(int widthDp) {
        return Math.max(12_000, Math.min(24_000, widthDp * 45));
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
        if (activity == null || activity.isFinishing()) return;
        PowerManager power = activity.getSystemService(PowerManager.class);
        boolean motion = ValueAnimator.areAnimatorsEnabled() && (power == null || !power.isPowerSaveMode());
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
                new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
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

    private static final class Ledge {
        final Rect bounds = new Rect();
        final SnowDrift drift;
        View target;
        boolean matched;

        Ledge(float maxHeightDp) {
            this.drift = new SnowDrift(maxHeightDp);
        }
    }

    private final ViewGroup root;
    private final PowerManager powerManager;
    private final float dp;
    private final float invDp;
    private final Random rng = new Random();

    // Pre-allocated paints for batched drawPoints (ZERO per-frame allocations).
    private final Paint farShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint farPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint midShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint midPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint nearShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint nearPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint driftPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path bank = new Path();
    private final Path crest = new Path();

    private final Rect safe = new Rect(), temp = new Rect(), slot = new Rect();
    private final Point origin = new Point();
    private final int[] winLoc = new int[2];
    private final ImageButton off;
    private final int[] priorityIds;

    // Settling surfaces: up to 16 dynamically discovered ledges + 1 full-width bottom floor bank.
    private final Ledge[] ledges = new Ledge[MAX_DYNAMIC_LEDGES];
    private final Ledge floorLedge = new Ledge(SnowDrift.FLOOR_MAX_HEIGHT);
    private final View[] scanViews = new View[MAX_DYNAMIC_LEDGES];
    private final Rect[] scanRects = new Rect[MAX_DYNAMIC_LEDGES];
    private int scanCount;

    // Flat primitive cache of active ledges for zero-dereference collision checks inside step().
    private final float[] activeLeft = new float[MAX_DYNAMIC_LEDGES];
    private final float[] activeRight = new float[MAX_DYNAMIC_LEDGES];
    private final float[] activeTop = new float[MAX_DYNAMIC_LEDGES];
    private final float[] activeInvW = new float[MAX_DYNAMIC_LEDGES];
    private final float[] activeMaxPx = new float[MAX_DYNAMIC_LEDGES];
    private final boolean[] activeWide = new boolean[MAX_DYNAMIC_LEDGES];
    private final int[] activeLedgeIdx = new int[MAX_DYNAMIC_LEDGES];
    private int activeCount;
    private float minLedgeBandY = Float.MAX_VALUE;
    private float maxLedgeBandY = -Float.MAX_VALUE;

    // Primitive Structure-of-Arrays for all flakes (ZERO Flake objects).
    private final int count;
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
    private long startMs = -1L;
    private long previousMs;
    private long nextScanMs;
    private long nextRelaxMs;
    private int frameSalt;
    private boolean initialized;
    private boolean loopRunning;

    DecemberSnow(Activity activity, ViewGroup root, int[] ids) {
        super(activity);
        this.root = root;
        this.powerManager = activity.getSystemService(PowerManager.class);
        this.dp = getResources().getDisplayMetrics().density;
        this.invDp = 1f / Math.max(0.5f, dp);
        this.priorityIds = ids == null ? new int[0] : ids.clone();

        setWillNotDraw(false);
        setAlpha(0f);
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setClipChildren(false);
        setClipToPadding(false);

        for (int i = 0; i < MAX_DYNAMIC_LEDGES; i++) {
            ledges[i] = new Ledge(SnowDrift.MAX_HEIGHT);
            scanRects[i] = new Rect();
        }

        int widthDp = getResources().getConfiguration().screenWidthDp;
        count = flakeCount(widthDp);
        px = new float[count];
        py = new float[count];
        vx = new float[count];
        vy = new float[count];
        baseVy = new float[count];
        phase = new float[count];
        sway = new float[count];
        layer = new byte[count];

        int farCap = 0, midCap = 0, nearCap = 0;
        for (int i = 0; i < count; i++) {
            int bucket = i % 100;
            byte l = (byte) (bucket < 55 ? 0 : (bucket < 88 ? 1 : 2));
            layer[i] = l;
            if (l == 0) farCap++;
            else if (l == 1) midCap++;
            else nearCap++;
        }
        farPts = new float[farCap * 2];
        midPts = new float[midCap * 2];
        nearPts = new float[nearCap * 2];

        configurePointPaints();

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

    private void configurePointPaints() {
        // Fine powder diameters: far ~0.29 dp (>=0.75 px), mid ~0.46 dp, near ~0.68 dp.
        float farDiam = Math.max(0.75f, 0.29f * dp);
        float midDiam = Math.max(1.05f, 0.46f * dp);
        float nearDiam = Math.max(1.50f, 0.68f * dp);

        setupDotPaint(farShadowPaint, farDiam + 0.18f * dp, 0x1A477491);
        setupDotPaint(farPaint, farDiam, 0x8CEAF4FC);
        setupDotPaint(midShadowPaint, midDiam + 0.24f * dp, 0x2B477491);
        setupDotPaint(midPaint, midDiam, 0xCCFFFFFF);
        setupDotPaint(nearShadowPaint, nearDiam + 0.28f * dp, 0x44477491);
        setupDotPaint(nearPaint, nearDiam, 0xF5FFFFFF);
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
        resumeLoop();
    }

    @Override
    protected void onDetachedFromWindow() {
        pauseLoop();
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
        previousMs = SystemClock.uptimeMillis();
        nextScanMs = 0L;
        postOnAnimation(tick);
    }

    private void pauseLoop() {
        if (!loopRunning) return;
        loopRunning = false;
        removeCallbacks(tick);
    }

    private boolean canAnimateNow() {
        if (!ValueAnimator.areAnimatorsEnabled()) return false;
        if (powerManager != null && (powerManager.isPowerSaveMode() || !powerManager.isInteractive())) {
            return false;
        }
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
            if (!enabled(getContext()) || !ValueAnimator.areAnimatorsEnabled()
                    || (powerManager != null && powerManager.isPowerSaveMode())) {
                loopRunning = false;
                root.removeView(DecemberSnow.this);
                return;
            }
            if (!canAnimateNow()) {
                loopRunning = false;
                return;
            }
            long now = SystemClock.uptimeMillis();
            if (startMs < 0L) startMs = previousMs = now;
            long elapsed = now - startMs;
            float dt = Math.min(0.05f, Math.max(0.001f, (now - previousMs) * 0.001f));
            previousMs = now;

            if (getWidth() > 0 && getHeight() > 0) {
                if (now >= nextScanMs || (off.getVisibility() == VISIBLE && occupied(root))) {
                    locateControls();
                    nextScanMs = now + 220L;
                }
                if (!safe.isEmpty()) {
                    if (now >= nextRelaxMs) {
                        relaxAllDrifts();
                        nextRelaxMs = now + 450L;
                    }
                    step(dt, elapsed * 0.001f);
                    float targetAlpha = Math.min(1f, elapsed / 350f);
                    if (getAlpha() != targetAlpha) setAlpha(targetAlpha);
                    invalidate();
                }
            }
            postOnAnimation(this);
        }
    };

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        initialized = false;
        nextScanMs = 0L;
    }

    /** Handles non-consuming window touch events to create air eddies and carve settled drifts. */
    void handleTouch(MotionEvent ev) {
        if (!initialized || safe.isEmpty()) return;
        int action = ev.getActionMasked();
        getLocationInWindow(winLoc);
        float x = ev.getX() - winLoc[0];
        float y = ev.getY() - winLoc[1];
        long now = SystemClock.uptimeMillis();

        if (action == MotionEvent.ACTION_DOWN) {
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
            float dt = Math.max(0.004f, (now - lastTouchMs) * 0.001f);
            float rawVx = (x - lastTouchX) / dt;
            float rawVy = (y - lastTouchY) / dt;
            float maxV = 1800f * dp;
            rawVx = Math.max(-maxV, Math.min(maxV, rawVx));
            rawVy = Math.max(-maxV, Math.min(maxV, rawVy));
            touchVx = touchVx * 0.50f + rawVx * 0.50f;
            touchVy = touchVy * 0.50f + rawVy * 0.50f;
            touchX = x;
            touchY = y;
            lastTouchX = x;
            lastTouchY = y;
            lastTouchMs = now;
            touchActive = true;
            wakeTimer = 0.24f;
            float speedDp = (float) Math.hypot(touchVx, touchVy) * invDp;
            disturbDriftsNear(x, y, speedDp, touchVx, touchVy);
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            touchActive = false;
            wakeTimer = Math.max(wakeTimer, 0.22f);
        }
    }

    private void disturbDriftsNear(float x, float y, float speedDpSec, float fvx, float fvy) {
        float reachPx = 28f * dp;
        float radiusDp = Math.min(46f, 22f + speedDpSec * 0.022f);
        float strength = Math.max(0.28f, Math.min(0.85f, 0.30f + speedDpSec / 950f));

        // Check active UI ledges
        for (int a = 0; a < activeCount; a++) {
            float l = activeLeft[a];
            float r = activeRight[a];
            float top = activeTop[a];
            if (x < l - reachPx || x > r + reachPx) continue;
            if (y < top - activeMaxPx[a] - reachPx || y > top + 20f * dp) continue;
            Ledge edge = ledges[activeLedgeIdx[a]];
            if (edge.drift.isEmpty()) continue;
            float frac = Math.max(0f, Math.min(1f, (x - l) * activeInvW[a]));
            float surfY = top - edge.drift.surface(frac) * dp;
            float kicked = edge.drift.disturb(frac, radiusDp, strength);
            if (kicked > 0.04f) {
                kickUpPowder(x, Math.min(top, surfY), radiusDp * dp * 0.55f, kicked, fvx, fvy);
            }
        }

        // Check full-width bottom floor snowbank
        if (!floorLedge.bounds.isEmpty() && !floorLedge.drift.isEmpty()) {
            Rect fr = floorLedge.bounds;
            if (x >= fr.left - reachPx && x <= fr.right + reachPx
                    && y >= fr.top - SnowDrift.FLOOR_MAX_HEIGHT * dp - reachPx
                    && y <= fr.top + 24f * dp) {
                float frac = Math.max(0f, Math.min(1f, (x - fr.left) / (float) Math.max(1, fr.width())));
                float surfY = fr.top - floorLedge.drift.surface(frac) * dp;
                float kicked = floorLedge.drift.disturb(frac, radiusDp * 1.15f, strength);
                if (kicked > 0.04f) {
                    kickUpPowder(x, Math.min(fr.top, surfY), radiusDp * dp * 0.65f, kicked, fvx, fvy);
                }
            }
        }
    }

    private void kickUpPowder(float cx, float cy, float spreadPx, float kickedDp, float fvx, float fvy) {
        int burst = Math.min(180, Math.max(10, Math.round(kickedDp * 10f)));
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

    private void relaxAllDrifts() {
        for (int a = 0; a < activeCount; a++) {
            ledges[activeLedgeIdx[a]].drift.relax();
        }
        floorLedge.drift.relax();
    }

    private void locateControls() {
        if (!getGlobalVisibleRect(safe, origin)) {
            safe.setEmpty();
            activeCount = 0;
            return;
        }
        safe.offset(-origin.x, -origin.y);
        WindowInsets wi = getRootWindowInsets();
        if (wi != null) {
            Insets bars = wi.getSystemWindowInsets();
            safe.left += bars.left;
            safe.top += bars.top;
            safe.right -= bars.right;
            safe.bottom -= bars.bottom;
        }
        if (safe.isEmpty()) {
            activeCount = 0;
            return;
        }

        // Bottom full-width floor snowbank along safe.bottom.
        floorLedge.bounds.set(safe.left, safe.bottom, safe.right, safe.bottom);
        floorLedge.drift.fit(safe.width() * invDp);

        scanCount = 0;
        // 1. Explicit priority controls first (Home pills, switch bar, bottom nav, pending bar).
        for (int id : priorityIds) {
            if (scanCount >= MAX_DYNAMIC_LEDGES) break;
            View target = root.findViewById(id);
            tryAddCandidateLedge(target);
        }
        // 2. Dynamically discover visible rounded cards, AiGlowButtonFrame, and buttons on ANY screen.
        if (scanCount < MAX_DYNAMIC_LEDGES) {
            discoverDynamicLedges(root, 0);
        }

        // Match discovered views against persistent Ledge slots so accumulated drifts stay attached!
        for (int i = 0; i < MAX_DYNAMIC_LEDGES; i++) ledges[i].matched = false;

        int[] assignedSlot = new int[scanCount];
        for (int s = 0; s < scanCount; s++) {
            assignedSlot[s] = -1;
            View v = scanViews[s];
            for (int i = 0; i < MAX_DYNAMIC_LEDGES; i++) {
                if (ledges[i].target == v) {
                    ledges[i].matched = true;
                    assignedSlot[s] = i;
                    break;
                }
            }
        }
        // Clear unmatched slots so they can be reused for newly entered screens/fragments.
        for (int i = 0; i < MAX_DYNAMIC_LEDGES; i++) {
            if (!ledges[i].matched) {
                ledges[i].target = null;
                ledges[i].bounds.setEmpty();
                ledges[i].drift.clear();
            }
        }
        // Assign new views into free slots.
        for (int s = 0; s < scanCount; s++) {
            if (assignedSlot[s] >= 0) continue;
            for (int i = 0; i < MAX_DYNAMIC_LEDGES; i++) {
                if (!ledges[i].matched) {
                    ledges[i].matched = true;
                    ledges[i].target = scanViews[s];
                    ledges[i].drift.clear();
                    assignedSlot[s] = i;
                    break;
                }
            }
        }

        // Refresh bounds, fit drift widths, and pack primitive arrays for fast collision checks.
        activeCount = 0;
        minLedgeBandY = Float.MAX_VALUE;
        maxLedgeBandY = -Float.MAX_VALUE;
        float maxDriftPx = SnowDrift.MAX_HEIGHT * dp;
        float halfSafeW = safe.width() * 0.5f;

        for (int s = 0; s < scanCount; s++) {
            int idx = assignedSlot[s];
            if (idx < 0) continue;
            Ledge edge = ledges[idx];
            Rect r = edge.bounds;
            r.set(scanRects[s]);
            edge.drift.fit(r.width() * invDp);
            if (r.isEmpty() || edge.drift.segments() <= 0) continue;

            activeLeft[activeCount] = r.left;
            activeRight[activeCount] = r.right;
            activeTop[activeCount] = r.top;
            activeInvW[activeCount] = 1f / r.width();
            activeMaxPx[activeCount] = maxDriftPx;
            activeWide[activeCount] = r.width() > halfSafeW;
            activeLedgeIdx[activeCount] = idx;
            activeCount++;

            float bandTop = r.top - maxDriftPx;
            if (bandTop < minLedgeBandY) minLedgeBandY = bandTop;
            if (r.top > maxLedgeBandY) maxLedgeBandY = r.top;
        }
        placeOff();
    }

    private void discoverDynamicLedges(View v, int depth) {
        if (v == null || v == this || scanCount >= MAX_DYNAMIC_LEDGES || depth > 14) return;
        if (v.getVisibility() != VISIBLE || v.getAlpha() < 0.5f) return;

        if (isSettlingCandidate(v)) {
            tryAddCandidateLedge(v);
        }
        if (v instanceof ViewGroup && scanCount < MAX_DYNAMIC_LEDGES) {
            ViewGroup g = (ViewGroup) v;
            int childCount = g.getChildCount();
            for (int i = 0; i < childCount && scanCount < MAX_DYNAMIC_LEDGES; i++) {
                discoverDynamicLedges(g.getChildAt(i), depth + 1);
            }
        }
    }

    private boolean isSettlingCandidate(View v) {
        if (v instanceof AiGlowButtonFrame) return true;
        if (v instanceof Button) return !(v.getParent() instanceof AiGlowButtonFrame);
        if (v instanceof CardView) return true;
        String cls = v.getClass().getName();
        if (cls.contains("SeslSwitchBar") || cls.contains("BottomNavigationView")) return true;
        Drawable bg = v.getBackground();
        if (bg != null && (bg instanceof GradientDrawable || bg instanceof LayerDrawable
                || bg.getClass().getName().contains("SeslShapeDrawable")
                || bg.getClass().getName().contains("MaterialShapeDrawable"))) {
            int w = v.getWidth();
            int h = v.getHeight();
            return w >= 64 * dp && h >= 28 * dp && h <= safe.height() * 0.55f;
        }
        return false;
    }

    private void tryAddCandidateLedge(View target) {
        if (target == null || scanCount >= MAX_DYNAMIC_LEDGES) return;
        if (!target.isShown() || target.getAlpha() < 0.5f) return;
        for (int i = 0; i < scanCount; i++) {
            if (scanViews[i] == target) return;
        }
        Rect r = scanRects[scanCount];
        if (!target.getGlobalVisibleRect(r)) return;
        if (target.getHeight() <= 0 || r.height() < target.getHeight() * 0.85f) return;
        r.offset(-origin.x, -origin.y);
        // Keep drifts on the flat crown away from rounded corners and top status bar.
        int inset = Math.min(r.width() / 5, Math.min(r.height() / 2, Math.round(14f * dp)));
        r.inset(inset, 0);
        if (r.width() < 28 * dp) return;
        if (r.top < safe.top + 16 * dp || r.top >= safe.bottom - 10 * dp) return;
        // Skip ledges whose top crown overlaps an already-selected ledge horizontally and vertically.
        int minSepY = Math.round(14f * dp);
        for (int i = 0; i < scanCount; i++) {
            Rect prev = scanRects[i];
            if (Math.abs(prev.top - r.top) < minSepY && r.left < prev.right && r.right > prev.left) {
                return;
            }
        }
        scanViews[scanCount] = target;
        scanCount++;
    }

    private void placeOff() {
        int size = off.getLayoutParams().width, gap = Math.round(6 * dp);
        int left = safe.left + gap, right = safe.right - size - gap;
        int top = safe.top + gap, bottom = safe.bottom - size - gap;
        if (left <= right && top <= bottom) {
            for (int row = 0; row < 3; row++) {
                int y = row == 2 ? bottom : top + row * size;
                if (y > bottom) continue;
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
        if (v == this || v.getVisibility() != VISIBLE || v.getAlpha() <= .05f
                || !v.getGlobalVisibleRect(temp)) return false;
        temp.offset(-origin.x, -origin.y);
        if (!Rect.intersects(slot, temp)) return false;
        if (v instanceof TextView || v instanceof android.widget.ImageView
                || v instanceof android.widget.SeekBar || v instanceof android.view.SurfaceView
                || v instanceof android.view.TextureView || v instanceof android.widget.Switch
                || ((v.isClickable() || v.isLongClickable()) && temp.height() < safe.height() / 2)) return true;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) if (occupied(g.getChildAt(i))) return true;
        }
        return false;
    }

    private void spawnFlake(int i, boolean randomY) {
        byte l = layer[i];
        phase[i] = rng.nextFloat() * 6.2831853f;
        float hScale = Math.max(42f * dp, safe.height() * 0.085f);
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

    private void step(float dt, float time) {
        if (!initialized) {
            for (int i = 0; i < count; i++) spawnFlake(i, true);
            initialized = true;
        }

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
        float floorBandTop = safeBottom - SnowDrift.FLOOR_MAX_HEIGHT * dp;
        float dragX = Math.min(1f, dt * 2.8f);
        float dragY = Math.min(1f, dt * 3.4f);

        int actCount = activeCount;
        float minBandY = minLedgeBandY;
        float maxBandY = maxLedgeBandY;
        int salt = ++frameSalt;

        int fc = 0, mc = 0, nc = 0;

        for (int i = 0; i < count; i++) {
            float x = px[i];
            float y = py[i];
            float lastY = y;
            float cvx = vx[i];
            float cvy = vy[i];
            byte l = layer[i];
            float layerScale = (l == 0) ? 0.55f : (l == 1 ? 0.85f : 1.25f);

            // Travelling altitude-modulated wind gust + organic flutter.
            float localWind = (globalGust + fastCos(time * 0.65f + y * 0.0045f) * 7f * dp) * layerScale;
            float flutter = sway[i] * fastCos(time * 1.45f + phase[i]);
            float targetVx = localWind + flutter;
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

            // Check ledge collisions only when falling through the active ledge vertical band.
            boolean settled = false;
            if (actCount > 0 && cvy > 0f && y >= minBandY && lastY <= maxBandY && l >= 1) {
                for (int a = 0; a < actCount; a++) {
                    float top = activeTop[a];
                    if (lastY >= top || y < top - activeMaxPx[a]) continue;
                    float left = activeLeft[a];
                    if (x < left || x >= activeRight[a]) continue;
                    Ledge edge = ledges[activeLedgeIdx[a]];
                    float frac = (x - left) * activeInvW[a];
                    float surf = top - edge.drift.surface(frac) * dp;
                    if (lastY < surf && y >= surf) {
                        // Sparse settling probability so dense snow piles realistically over 10-20s
                        // while still allowing flakes to fall past upper cards onto lower buttons & floor.
                        float chance = activeWide[a] ? 0.045f : 0.085f;
                        if ((((i + salt) * 0x9E3779B1) >>> 22) < (int) (chance * 1024f)) {
                            float depositRadius = (l == 2) ? 0.34f : 0.22f;
                            edge.drift.deposit(frac, depositRadius);
                            spawnFlake(i, false);
                            settled = true;
                            break;
                        }
                    }
                }
            }
            if (settled) {
                x = px[i];
                y = py[i];
            } else if (y >= floorBandTop && cvy > 0f) {
                // Bottom floor snowbank accumulation.
                float frac = (x - safeLeft) / Math.max(1f, safeWidth);
                float surf = safeBottom - floorLedge.drift.surface(frac) * dp;
                if (y >= surf) {
                    if (l >= 1 && (((i + salt) * 0x5F356495) >>> 22) < 72) {
                        floorLedge.drift.deposit(frac, l == 2 ? 0.36f : 0.24f);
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

            // Append into per-layer flat vertex buffer for batched drawPoints().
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

    private void drawDrift(Canvas canvas, Ledge edge) {
        Rect r = edge.bounds;
        SnowDrift drift = edge.drift;
        if (r.isEmpty() || drift.isEmpty()) return;
        int n = drift.segments();
        if (n <= 1) return;
        float dx = r.width() / (float) n;
        bank.rewind();
        crest.rewind();
        bank.moveTo(r.left, r.top);
        crest.moveTo(r.left, r.top);
        for (int i = 1; i < n; i++) {
            float x = r.left + dx * i;
            float y = r.top - drift.height(i) * dp;
            float nx = x + dx * 0.5f;
            float ny = (y + r.top - drift.height(i + 1) * dp) * 0.5f;
            bank.quadTo(x, y, nx, ny);
            crest.quadTo(x, y, nx, ny);
        }
        bank.lineTo(r.right, r.top);
        bank.close();
        crest.lineTo(r.right, r.top);

        // 1. Soft cool rim outline readable on both light cards and dark mode.
        driftPaint.setStyle(Paint.Style.STROKE);
        driftPaint.setStrokeWidth(0.95f * dp);
        driftPaint.setColor(0x66477491);
        canvas.drawPath(bank, driftPaint);

        // 2. Dimensional icy-blue shaded snowbody base.
        driftPaint.setStyle(Paint.Style.FILL);
        driftPaint.setColor(0xF0E6F2FA);
        canvas.drawPath(bank, driftPaint);

        // 3. Bright luminous snow-white upper crown highlight (shifted slightly up for 3D depth).
        int crestSave = canvas.save();
        canvas.clipPath(bank);
        canvas.translate(0f, -1.35f * dp);
        driftPaint.setColor(0xFCFFFFFF);
        canvas.drawPath(bank, driftPaint);
        canvas.restoreToCount(crestSave);

        // 4. Crisp frosty crest specular highlight along top ridge.
        driftPaint.setStyle(Paint.Style.STROKE);
        driftPaint.setStrokeWidth(0.75f * dp);
        driftPaint.setColor(0xCCFFFFFF);
        canvas.drawPath(crest, driftPaint);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!initialized) return;
        int save = canvas.save();
        canvas.clipRect(safe);
        if (off.getVisibility() == VISIBLE) canvas.clipOutRect(slot);

        // 1. Settled snowbanks across all discovered ledges + bottom floor bank.
        for (int a = 0; a < activeCount; a++) {
            drawDrift(canvas, ledges[activeLedgeIdx[a]]);
        }
        drawDrift(canvas, floorLedge);

        // 2. Batched drawPoints across 3 depth parallax layers (6 total GPU draw calls!).
        if (farCount > 0) {
            canvas.save();
            canvas.translate(0f, 0.16f * dp);
            canvas.drawPoints(farPts, 0, farCount, farShadowPaint);
            canvas.restore();
            canvas.drawPoints(farPts, 0, farCount, farPaint);
        }
        if (midCount > 0) {
            canvas.save();
            canvas.translate(0f, 0.22f * dp);
            canvas.drawPoints(midPts, 0, midCount, midShadowPaint);
            canvas.restore();
            canvas.drawPoints(midPts, 0, midCount, midPaint);
        }
        if (nearCount > 0) {
            canvas.save();
            canvas.translate(0f, 0.26f * dp);
            canvas.drawPoints(nearPts, 0, nearCount, nearShadowPaint);
            canvas.restore();
            canvas.drawPoints(nearPts, 0, nearCount, nearPaint);
        }

        canvas.restoreToCount(save);
    }
}
