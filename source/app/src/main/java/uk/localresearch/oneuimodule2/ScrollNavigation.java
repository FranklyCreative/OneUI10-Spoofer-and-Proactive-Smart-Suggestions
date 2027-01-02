package uk.localresearch.oneuimodule2;

import android.animation.ValueAnimator;
import android.content.Context;
import android.os.PowerManager;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityManager;
import android.view.animation.PathInterpolator;

import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.RecyclerView;

import java.util.function.BooleanSupplier;

import uk.localresearch.oneuimodule2.R;

/** One controller per activity. Only a vertical gesture on a managed list can move the tabs. */
public final class ScrollNavigation {
    private final View tabs, row;
    private final android.graphics.drawable.Drawable scrim;
    private final BooleanSupplier keepVisible;
    private final AccessibilityManager accessibility;
    private final int slop, minTravel, maxTravel;
    private float startX, startY;
    private int travel;
    private boolean tracking, moving, away;
    private View owner;
    private final Runnable settle = () -> restore(true);
    private final ValueAnimator travelAnimator = ValueAnimator.ofFloat(0f, 0f);

    public ScrollNavigation(View container, View tabs, BooleanSupplier keepVisible) {
        this.tabs = tabs;
        this.row = (View) tabs.getParent(); // Include the adjacent action, leave the inset anchor in place.
        this.keepVisible = keepVisible;
        scrim = container.getBackground() == null ? null : container.getBackground().mutate();
        travelAnimator.setInterpolator(new PathInterpolator(.2f, 0f, .2f, 1f));
        // Own the final write. An ObjectAnimator could otherwise apply a stale offset
        // after a reset in its update callback, separating the tabs from their action.
        travelAnimator.addUpdateListener(animation -> {
            if (!allowed()) reset();
            else position((float) animation.getAnimatedValue());
        });
        container.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) { reset(); }
        });
        accessibility = tabs.getContext().getSystemService(AccessibilityManager.class);
        float density = tabs.getResources().getDisplayMetrics().density;
        minTravel = Math.round(240 * density);
        maxTravel = Math.round(400 * density);
        slop = ViewConfiguration.get(tabs.getContext()).getScaledTouchSlop();
        container.setTag(R.id.scroll_navigation, this);
        container.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            if (r-l != or-ol || b-t != ob-ot) reset();
        });
    }

    /** Observe without consuming, intercepting or changing the gesture. */
    public void touch(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                restore(true);
                startX = event.getX();
                startY = event.getY();
                tracking = true;
                break;
            case MotionEvent.ACTION_MOVE:
                if (!tracking || moving) break;
                float dy = Math.abs(event.getY() - startY);
                float dx = Math.abs(event.getX() - startX);
                if (Math.max(dx, dy) > slop) {
                    moving = dy > dx;
                    tracking = moving;
                }
                break;
            case MotionEvent.ACTION_UP:
                tracking = false;
                if (moving) scheduleReturn(); // Scroll callbacks from a fling extend this timer.
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                restore(true);
                break;
        }
    }

    public static boolean canAnimate(Context context) {
        if (!ValueAnimator.areAnimatorsEnabled()) return false;
        PowerManager power = context.getSystemService(PowerManager.class);
        return power == null || !power.isPowerSaveMode();
    }

    private boolean allowed() {
        return tabs.isShown() && row.getHeight() > 0 && !row.hasFocus()
                && !keepVisible.getAsBoolean()
                && canAnimate(row.getContext())
                && (accessibility == null || !accessibility.isTouchExplorationEnabled());
    }

    private void scroll(View list, int dy) {
        if (!moving || !list.isShown()) return;
        if (owner != null && owner != list) { reset(); return; }
        owner = list;
        if ((away || travelAnimator.isStarted()) && !allowed()) {
            reset();
            return;
        }
        if (dy < 0 || !list.canScrollVertically(1)) {
            travel = 0;
            reveal(true);
        } else {
            travel += dy;
            // A fixed 400 dp can exceed the entire scroll range on a phone. Keep short
            // gestures stationary and adapt to the current pane after a resize or fold.
            int viewport = list.getHeight() - list.getPaddingTop() - list.getPaddingBottom();
            int threshold = Math.max(minTravel, Math.min(maxTravel, viewport / 3));
            if (travel >= threshold && !away && allowed()) {
                away = true;
                slide(((View) row.getParent()).getHeight() - row.getTop(), 150);
            }
        }
        scheduleReturn();
    }

    static int scrimAlpha(float offset, int height) {
        return Math.round(255f * Math.max(0f, Math.min(1f, 1f - offset / Math.max(1, height))));
    }

    private void position(float offset) {
        row.setTranslationY(offset);
        if (scrim != null) {
            View parent = (View) row.getParent();
            scrim.setAlpha(scrimAlpha(offset, parent == null ? 0 : parent.getHeight() - row.getTop()));
        }
    }

    private void slide(int offset, int millis) {
        travelAnimator.cancel();
        float start = row.getTranslationY();
        float distance = Math.abs(offset - start);
        if (distance < 1f) {
            position(offset);
            return;
        }
        // A mid-gesture reversal should not spend the full duration moving a few pixels.
        float travel = Math.max(1, ((View) row.getParent()).getHeight() - row.getTop());
        long duration = Math.round(millis * Math.min(1f, distance / travel));
        travelAnimator.setFloatValues(start, offset);
        travelAnimator.setDuration(Math.max(64L, duration)).start();
    }

    private void scheduleReturn() {
        row.removeCallbacks(settle);
        row.postDelayed(settle, 300);
    }

    private void reveal(boolean animate) {
        if (!animate || !allowed()) {
            travelAnimator.cancel();
            position(0f);
        } else if (away || (!travelAnimator.isStarted() && row.getTranslationY() != 0f)) {
            slide(0, 180);
        }
        away = false;
    }

    private void restore(boolean animate) {
        row.removeCallbacks(settle);
        reveal(animate);
        moving = tracking = false;
        owner = null;
        travel = 0;
    }

    public void reset() { restore(false); }

    static void onScroll(View view, int dy) {
        if (dy == 0) return;
        Object value = view.getTag(R.id.scroll_navigation);
        if (value instanceof Page) ((Page) value).scrolled(dy);
    }

    /** Supply the measured end inset exactly once, independently of the transient tab animation. */
    public static void setEndPadding(View list, int pixels) {
        Object tag = list.getTag(R.id.scroll_navigation);
        Page page = tag instanceof Page ? (Page) tag : new Page(list);
        page.base = pixels;
        page.measure();
    }

    static boolean needsButton(int space, int content, int slot) {
        return slot > 0 && space >= 3 * slot && content > space + slot;
    }

    private static final class Page implements View.OnAttachStateChangeListener {
        final View view;
        final RecyclerView recycler;
        final NestedScrollView nested;
        final int slot, reversal;
        int base, direction;
        boolean enabled, showing;
        ScrollNavigation dock;
        private final Runnable afterLayout = this::measure;

        Page(View view) {
            this.view = view;
            recycler = view instanceof RecyclerView ? (RecyclerView) view : null;
            nested = view instanceof NestedScrollView ? (NestedScrollView) view : null;
            float density = view.getResources().getDisplayMetrics().density;
            slot = Math.round(52 * density);
            reversal = Math.round(10 * density);
            view.setTag(R.id.scroll_navigation, this);
            view.addOnAttachStateChangeListener(this);
            // Do not change a RecyclerView or nested scroll range during its parent's layout.
            view.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
                v.removeCallbacks(afterLayout);
                v.post(afterLayout);
            });
            if (view.isAttachedToWindow()) onViewAttachedToWindow(view);
        }

        @Override public void onViewAttachedToWindow(View v) {
            View chrome = v.getRootView().findViewById(R.id.bottom_chrome_container);
            if (chrome != null) dock = (ScrollNavigation) chrome.getTag(R.id.scroll_navigation);
        }

        @Override public void onViewDetachedFromWindow(View v) {
            v.removeCallbacks(afterLayout);
            if (dock != null && dock.owner == v) dock.reset();
            dock = null;
            direction = 0;
            if (enabled) suppress(true);
        }

        void measure() {
            // Use the content height before our own clearance. A short page must stay short.
            int space = view.getHeight() - view.getPaddingTop() - base;
            int content = recycler != null ? recycler.computeVerticalScrollRange()
                    : nested != null && nested.getChildCount() > 0 ? nested.getChildAt(0).getHeight() : 0;
            boolean needed = needsButton(space, content, slot);
            if (needed != enabled) {
                enabled = needed;
                direction = 0;
                showing = false;
                if (recycler != null) recycler.seslSetGoToTopEnabled(enabled);
                else if (nested != null) nested.seslSetGoToTopEnabled(enabled);
                if (enabled) suppress(true);
            }
            if (enabled) {
                if (recycler != null) recycler.seslSetGoToTopBottomPadding(base);
                else nested.seslSetGoToTopBottomPadding(base);
            }
            int end = base + (enabled ? slot : 0);
            if (view.getPaddingBottom() != end) {
                view.setPadding(view.getPaddingLeft(), view.getPaddingTop(), view.getPaddingRight(), end);
            }
        }

        void scrolled(int dy) {
            if (dock != null) dock.scroll(view, dy);
            if (!enabled || !view.isShown()) return;
            direction = Math.max(-reversal, Math.min(reversal,
                    (dy > 0 ? Math.max(0, direction) : Math.min(0, direction)) + dy));
            boolean show = view.canScrollVertically(-1) && (!view.canScrollVertically(1)
                    || direction <= -reversal || (showing && direction < reversal));
            if (show != showing) suppress(!show);
            if (show) {
                if (recycler != null) recycler.seslShowGoToTop();
                else nested.seslShowGoToTop();
            }
        }

        void suppress(boolean hide) {
            showing = !hide;
            if (recycler != null) recycler.seslSetGoToTopSuppressed(hide);
            else nested.seslSetGoToTopSuppressed(hide);
        }
    }
}
