package uk.localresearch.oneuimodule2;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;

import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.AppBarLayout;

/**
 * Backing for the real SESL title and action menu. Neither the buttons nor their
 * touch bounds move. The same distance on the way back gives the same frame.
 */
public final class ScrollHeader extends FrameLayout {
    private final View title, actions;
    private final float density;
    private final GradientDrawable rowFade;
    private final int surface;
    private int fadeInset = -1;
    private int fadeLevel = -1;
    private Toolbar toolbar;
    private View labelView, menuView;
    private AppBarLayout appBar;
    private int collapseDistance;
    private final AppBarLayout.OnOffsetChangedListener offsetListener = (bar, offset) -> {
        // Only the end of a real, extended SESL title collapse counts as travel.
        // A compact toolbar pinned on entry must start plain.
        int range = bar.getTotalScrollRange();
        int distance = collapseTravel(range, -offset, px(40));
        if (distance != collapseDistance) {
            collapseDistance = distance;
            followContent();
        }
    };
    private final OnLayoutChangeListener itemListener = (v, l, t, r, b, ol, ot, or, ob) -> placeGroups();
    private View scroll;
    private float previous = -1f;
    private boolean reduced, styled;
    private final OnScrollChangeListener scrollListener = (v, x, y, oldX, oldY) -> {
        ScrollNavigation.onScroll(v, y - oldY);
        followContent();
    };
    private final RecyclerView.OnScrollListener listListener = new RecyclerView.OnScrollListener() {
        @Override public void onScrolled(RecyclerView list, int dx, int dy) {
            ScrollNavigation.onScroll(list, dy);
            followContent();
        }
    };
    private final OnLayoutChangeListener layoutListener = (v, l, t, r, b, ol, ot, or, ob) -> {
        if (v == toolbar) {
            // Toolbar can add a few pixels for the SESL top inset after inflation.
            if (toolbar.getHeight() > 0 && getLayoutParams().height > 0
                    && getLayoutParams().height != toolbar.getHeight()) {
                getLayoutParams().height = toolbar.getHeight();
                requestLayout();
            }
            placeGroups();
        }
        followContent();
    };

    public ScrollHeader(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        setClipChildren(false);
        // A full-width DayNight surface stays opaque throughout the swipe.
        // Only the two rounded control backgrounds animate above it.
        surface = context.getColor(R.color.oneui_background);
        setBackgroundColor(surface);
        // The list owns the fade so fixed controls, including the master switch,
        // stay crisp. A drawable overlay takes no space and intercepts no input.
        rowFade = new GradientDrawable() {
            @Override public void draw(Canvas canvas) {
                if (scroll == null || getAlpha() == 0) return;
                int saved = canvas.save();
                // NestedScrollView shifts the canvas. RecyclerView offsets its rows.
                canvas.translate(0, scroll.getScrollY());
                super.draw(canvas);
                canvas.restoreToCount(saved);
            }
        };
        rowFade.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
        rowFade.setAlpha(0);
        title = new View(context);
        actions = new View(context);
        addView(title);
        addView(actions);
        setVisibility(INVISIBLE);
    }

    public void track(Toolbar bar) {
        track(bar, null);
    }

    public void track(Toolbar bar, AppBarLayout collapsingBar) {
        if (toolbar == bar && appBar == collapsingBar) return;
        if (toolbar != null) toolbar.removeOnLayoutChangeListener(layoutListener);
        if (appBar != null) appBar.removeOnOffsetChangedListener(offsetListener);
        appBar = collapsingBar;
        collapseDistance = 0;
        if (appBar != null && isAttachedToWindow()) appBar.addOnOffsetChangedListener(offsetListener);
        toolbar = bar;
        bar.setBackgroundColor(Color.TRANSPARENT);
        bar.addOnLayoutChangeListener(layoutListener);
        if (bar.getHeight() > 0) placeGroups();
    }

    /** Observe the natural viewport. Never move the list under the toolbar. */
    public void bind(View content) {
        if (scroll != content) {
            observe(false);
            previous = -1f;
            scroll = content;
            if (isAttachedToWindow()) observe(true);
        }
        followContent();
    }

    private void observe(boolean add) {
        if (scroll == null) return;
        if (add) scroll.getOverlay().add(rowFade);
        else scroll.getOverlay().remove(rowFade);
        if (scroll instanceof RecyclerView) {
            RecyclerView list = (RecyclerView) scroll;
            if (add) list.addOnScrollListener(listListener);
            else list.removeOnScrollListener(listListener);
        } else {
            // This is View’s listener. NestedScrollView keeps its own independent listener.
            scroll.setOnScrollChangeListener(add ? scrollListener : null);
        }
        listen(scroll, add);
    }

    private void listen(View view, boolean add) {
        if (view == null) return;
        if (add) view.addOnLayoutChangeListener(layoutListener);
        else view.removeOnLayoutChangeListener(layoutListener);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (appBar != null) appBar.addOnOffsetChangedListener(offsetListener);
        observe(true);
        followContent();
    }

    @Override protected void onDetachedFromWindow() {
        observe(false);
        if (appBar != null) appBar.removeOnOffsetChangedListener(offsetListener);
        super.onDetachedFromWindow();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused && styled) {
            style();
            followContent();
        }
    }

    private void style() {
        boolean opaque = SeslGlassHelper.isReduceTransparencyEnabled(getContext());
        if (styled && reduced == opaque) return;
        reduced = opaque;
        styled = true;
        SeslGlassHelper.applyFloatingPillGlass(title);
        SeslGlassHelper.applyFloatingPillGlass(actions);
        previous = -1f;
        followContent();
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        placeGroups();
    }

    private int px(int dp) { return Math.round(density * dp); }

    // The toolbar can change its title, Back button or menu without resizing.
    private View watchItem(View old, View current) {
        if (current == old) return old;
        if (old != null) old.removeOnLayoutChangeListener(itemListener);
        if (current != null) current.addOnLayoutChangeListener(itemListener);
        return current;
    }

    private void placeGroups() {
        if (toolbar == null || getWidth() == 0 || getHeight() == 0) return;
        int w = getWidth(), h = getHeight();
        int mid = toolbar.getTop() - getTop()
                + (toolbar.getHeight() + toolbar.getPaddingTop() - toolbar.getPaddingBottom()) / 2;
        if (mid <= 0 || mid >= h) mid = h / 2;
        boolean rtl = toolbar.getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        menuView = watchItem(menuView, toolbar.seslGetMenuView());
        labelView = watchItem(labelView, toolbar.getTitleTextView());
        boolean hasLabel = labelView != null && labelView.getVisibility() == VISIBLE
                && labelView.getWidth() > 0 && !android.text.TextUtils.isEmpty(toolbar.getTitle());
        boolean hasTitle = hasLabel || toolbar.getNavigationIcon() != null;
        boolean hasActions = menuView != null && menuView.getVisibility() == VISIBLE
                && menuView.getWidth() > 0 && toolbar.getMenu().hasVisibleItems();
        int edge = px(12), gap = px(8), minimum = px(48);
        int half = Math.min(Math.min(mid, h - mid), Math.max(px(24),
                hasLabel ? (labelView.getHeight() + px(8)) / 2 : 0));
        // A single trailing overflow still needs room for both rounded ends.
        int split = hasActions ? Math.min(w - edge - minimum,
                (rtl ? w - menuView.getRight() : menuView.getLeft()) + px(4)) : w - edge + gap;
        int textEnd = hasLabel ? (rtl ? w - labelView.getLeft() : labelView.getRight()) : edge;
        int limit = split - gap;
        boolean fits = w >= edge * 2 + minimum && half >= px(20)
                && (!hasLabel || labelView.getHeight() <= 2 * half);
        boolean two = hasActions && (!hasTitle ||
                (limit >= edge + minimum && textEnd + px(6) <= limit));
        // Fall back to one shared backing on a cramped bar. Never move touch targets.
        int finish = hasActions && !two ? w - edge
                : Math.min(limit, Math.max(edge + minimum, textEnd + px(16)));
        title.setVisibility(fits && hasTitle ? VISIBLE : GONE);
        if (fits && hasTitle) {
            title.layout(rtl ? w - finish : edge, mid - half, rtl ? w - edge : finish, mid + half);
        }
        actions.setVisibility(fits && two ? VISIBLE : GONE);
        if (fits && two) {
            int start = Math.max(edge, split);
            actions.layout(rtl ? edge : start, mid - half, rtl ? w - start : w - edge, mid + half);
        }
        if (!styled && isAttachedToWindow()) style();
    }

    private int tint(int alpha) {
        return (surface & 0x00ffffff) | (alpha << 24);
    }

    private void updateFade(int distance) {
        int inset = 0;
        if (scroll != null) {
            if (fadeInset != inset) {
                fadeInset = inset;
                // Continue the header gradient at the same opacity across the seam.
                rowFade.setColors(
                        new int[]{surface, tint(229), tint(163), tint(85), tint(24), tint(0)});
            }
            int depth = Math.min(px(32), Math.max(0, (scroll.getHeight() - inset) / 5));
            rowFade.setBounds(0, inset, scroll.getWidth(), inset + depth);
        }
        // Keep the first row fully readable on entry, even with a collapsed title.
        float t = scroll == null || reduced ? 0f : Math.min(1f, distance / (float) px(20));
        int level = Math.round(255f * t * t * (3f - 2f * t));
        if (fadeLevel == level) return;
        fadeLevel = level;
        rowFade.setAlpha(level);
    }

    private static int collapseTravel(int range, int offset, int travel) {
        if (range <= travel) return 0;
        return Math.max(0, Math.min(travel, travel - (range - offset)));
    }

    private void followContent() {
        int distance = 0, travel = px(40);
        if (scroll instanceof RecyclerView) {
            RecyclerView list = (RecyclerView) scroll;
            if (list.getChildCount() > 0) {
                View first = list.getChildAt(0);
                int position = list.getChildAdapterPosition(first);
                if (position == RecyclerView.NO_POSITION) {
                    // An adapter diff can momentarily detach the top row.
                    if (list.canScrollVertically(-1)) return;
                } else if (position > 0) {
                    distance = travel;
                } else {
                    RecyclerView.LayoutManager manager = list.getLayoutManager();
                    int top = manager == null ? first.getTop() : manager.getDecoratedTop(first);
                    distance = Math.max(0, list.getPaddingTop() - top);
                    View last = list.getChildAt(list.getChildCount() - 1);
                    if (manager != null && list.getChildAdapterPosition(last) == manager.getItemCount() - 1) {
                        int extent = manager.getDecoratedBottom(last) + list.getPaddingBottom()
                                - list.getHeight() + distance;
                        if (extent > 0) travel = Math.min(travel, extent);
                    }
                }
            }
        } else if (scroll != null) {
            distance = scroll.getScrollY();
            if (scroll instanceof androidx.core.widget.NestedScrollView) {
                androidx.core.widget.NestedScrollView list = (androidx.core.widget.NestedScrollView) scroll;
                if (list.getChildCount() > 0) {
                    int extent = list.getChildAt(0).getBottom() + list.getPaddingBottom() - list.getHeight();
                    if (extent > 0) travel = Math.min(travel, extent);
                }
            }
        }
        // The same eased frame on reversal, even if the whole list travels less than 40dp.
        float p = scroll == null ? 0f : Math.max(collapseDistance / (float) px(40),
                Math.max(0f, Math.min(1f, distance / (float) Math.max(1, travel))));
        if (p > 0 && p < 1 && !ValueAnimator.areAnimatorsEnabled()) p = 1;
        updateFade(distance);
        if (p == previous) return;
        previous = p;
        setVisibility(scroll != null ? VISIBLE : INVISIBLE);
        float eased = p * p * (3f - 2f * p);
        title.setAlpha(eased);
        title.setTranslationY((1f - eased) * 6f * density);
        actions.setAlpha(eased);
    }
}
