package uk.localresearch.oneuimodule2;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.RecyclerView;

/**
 * Backing for the real SESL title and action menu. Neither the buttons nor their
 * touch bounds move. The same distance on the way back gives the same frame.
 */
public final class ScrollHeader extends FrameLayout {
    private final View title, actions;
    private final GradientDrawable veil;
    private final Paint cover = new Paint();
    private final float density;
    private Toolbar toolbar;
    private View scroll, page, fixed, filter;
    private float previous = -1f;
    private boolean reduced, styled;
    private final OnScrollChangeListener scrollListener = (v, x, y, oldX, oldY) -> followContent();
    private final RecyclerView.OnScrollListener listListener = new RecyclerView.OnScrollListener() {
        @Override public void onScrolled(RecyclerView list, int dx, int dy) { followContent(); }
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
        syncInset();
        followContent();
    };

    public ScrollHeader(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        setClipChildren(false);
        int surface = context.getColor(R.color.oneui_background);
        cover.setColor(surface);
        veil = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{surface, (surface & 0x00ffffff) | 0xf0000000,
                        (surface & 0x00ffffff) | 0xd8000000, surface & 0x00ffffff});
        setBackground(veil);
        title = new View(context);
        actions = new View(context);
        addView(title);
        addView(actions);
        setVisibility(INVISIBLE);
    }

    public void track(Toolbar bar) {
        if (toolbar == bar) return;
        toolbar = bar;
        bar.setBackgroundColor(Color.TRANSPARENT);
        bar.addOnLayoutChangeListener(layoutListener);
        if (bar.getHeight() > 0) placeGroups();
    }

    /** Never extend scrolling pixels across an inline search field, switch bar or pinned preview. */
    public void bind(View content, View root, View pinned, View search) {
        if (scroll != content || page != root || fixed != pinned || filter != search) {
            observe(false);
            previous = -1f;
            scroll = content;
            page = root;
            fixed = pinned;
            filter = search;
            if (isAttachedToWindow()) observe(true);
        }
        syncInset();
        followContent();
    }

    private void observe(boolean add) {
        if (scroll == null) return;
        if (scroll instanceof RecyclerView) {
            RecyclerView list = (RecyclerView) scroll;
            if (add) list.addOnScrollListener(listListener);
            else list.removeOnScrollListener(listListener);
        } else {
            // This is View’s listener. NestedScrollView keeps its own independent listener.
            scroll.setOnScrollChangeListener(add ? scrollListener : null);
        }
        listen(scroll, add);
        listen(fixed, add);
        listen(filter, add);
    }

    private void listen(View view, boolean add) {
        if (view == null) return;
        if (add) view.addOnLayoutChangeListener(layoutListener);
        else view.removeOnLayoutChangeListener(layoutListener);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        observe(true);
        syncInset();
        followContent();
    }

    @Override protected void onDetachedFromWindow() {
        observe(false);
        super.onDetachedFromWindow();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused && styled) style();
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

    public static int insetOf(View list) {
        Object value = list.getTag(R.id.scroll_header_inset);
        return value instanceof Integer ? (int) value : 0;
    }

    private void syncInset() {
        if (scroll == null || page == null || toolbar == null) return;
        boolean guarded = (fixed != null && fixed.getVisibility() == VISIBLE)
                || (filter != null && filter.getVisibility() == VISIBLE);
        int height = toolbar.getHeight() > 0 ? toolbar.getHeight() : toolbar.getLayoutParams().height;
        int inset = guarded ? 0 : Math.max(0, height);
        int delta = inset - insetOf(scroll);
        if (delta == 0 || !(page.getLayoutParams() instanceof MarginLayoutParams)) return;
        // Equal and opposite changes leave the resting first row, scroll range
        // and last-row clearance unchanged. No margin changes during scrolling.
        MarginLayoutParams lp = (MarginLayoutParams) page.getLayoutParams();
        if (lp instanceof LinearLayout.LayoutParams && ((LinearLayout.LayoutParams) lp).weight > 0f
                && lp.height == insetOf(scroll)) {
            // A weighted zero-height child ignores a negative margin while measuring.
            lp.height += delta;
        }
        lp.topMargin -= delta;
        scroll.setTag(R.id.scroll_header_inset, inset);
        previous = -1f;
        scroll.setPadding(scroll.getPaddingLeft(), scroll.getPaddingTop() + delta,
                scroll.getPaddingRight(), scroll.getPaddingBottom());
        page.setLayoutParams(lp);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        placeGroups();
    }

    private int px(int dp) { return Math.round(density * dp); }

    private void placeGroups() {
        if (toolbar == null || getWidth() == 0 || getHeight() == 0) return;
        int w = getWidth(), h = getHeight();
        int mid = toolbar.getTop() - getTop()
                + (toolbar.getHeight() + toolbar.getPaddingTop() - toolbar.getPaddingBottom()) / 2;
        if (mid <= 0 || mid >= h) mid = h / 2;
        int half = Math.min(px(24), Math.min(mid, h - mid));
        boolean rtl = toolbar.getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        View menu = toolbar.seslGetMenuView();
        int edge = px(12), gap = px(8);
        boolean hasActions = menu != null && menu.getVisibility() == VISIBLE && menu.getWidth() > 0;
        int split = hasActions ? (rtl ? w - menu.getRight() : menu.getLeft()) + px(4) : w - edge + gap;
        boolean two = hasActions && split >= edge + gap + px(48) && split <= w - edge - px(40);
        int finish = two ? split - gap : w - edge;
        View label = toolbar.getTitleTextView();
        if (label != null && label.getWidth() > 0) {
            int textEnd = rtl ? w - label.getLeft() : label.getRight();
            finish = Math.min(finish, Math.max(edge + px(48), textEnd + px(16)));
        }
        if (hasActions && !two) finish = w - edge;
        title.layout(rtl ? w - finish : edge, mid - half, rtl ? w - edge : finish, mid + half);
        actions.setVisibility(two ? VISIBLE : GONE);
        if (two) actions.layout(rtl ? edge : split, mid - half, rtl ? w - split : w - edge, mid + half);
        if (!styled && isAttachedToWindow()) style();
    }

    @Override protected void onDraw(Canvas canvas) {
        // CoordinatorLayout may leave its children unclipped for the floating shadows.
        // drawColor would flood that entire canvas and hide the page at rest.
        if (cover.getAlpha() != 0) canvas.drawRect(0, 0, getWidth(), getHeight(), cover);
    }

    private void followContent() {
        int distance = 0;
        if (scroll instanceof RecyclerView) {
            RecyclerView list = (RecyclerView) scroll;
            if (list.canScrollVertically(-1) && list.getChildCount() > 0) {
                View first = list.getChildAt(0);
                distance = list.getChildAdapterPosition(first) == 0
                        ? list.getPaddingTop() - first.getTop() : px(48);
            }
        } else if (scroll != null) {
            distance = scroll.getScrollY();
        }
        float p = Math.max(0f, Math.min(1f, distance / (40f * density)));
        if (p > 0 && p < 1 && !ValueAnimator.areAnimatorsEnabled()) p = 1;
        if (p == previous) return;
        previous = p;
        boolean underlap = scroll != null && insetOf(scroll) > 0;
        setVisibility(underlap || p > 0f ? VISIBLE : INVISIBLE);
        float eased = p * p * (3f - 2f * p);
        title.setAlpha(eased);
        title.setTranslationY((1f - eased) * 6f * density);
        actions.setAlpha(eased);
        veil.setAlpha(underlap ? 255 : 0);
        // Mask the list background at rest. Reveal just the passing rows at the lower edge.
        int alpha = reduced ? 255 : Math.round(255f * (1f - eased));
        cover.setAlpha(underlap ? alpha : 0);
        invalidate();
    }
}
