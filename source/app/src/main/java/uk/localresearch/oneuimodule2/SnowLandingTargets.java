package uk.localresearch.oneuimodule2;

import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Layout;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.widget.SeslLinearLayoutCompat;
import androidx.appcompat.widget.SwitchCompat;
import androidx.appcompat.widget.Toolbar;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceGroupAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.CollapsingToolbarLayout;

/** Reads the displayed SESL surfaces on the UI thread. Never retains a view or alters its state. */
final class SnowLandingTargets {
    interface Sink {
        void target(View anchor, int slot, float left, float top, float right, float radius);
    }

    private static final int NORMAL = 0, GROUP_START = 1, HEADING = 2, EXPANDED = 3, TOOLBAR = 4;
    private final Rect viewport = new Rect(), visible = new Rect(), track = new Rect();
    private final Rect navigation = new Rect(), pending = new Rect();
    private final Point origin = new Point();
    private int offsetX, offsetY;
    private float dp;

    private int[] ids;

    void include(int[] ids) {
        this.ids = ids;
    }

    private boolean included(int id) {
        if (id == View.NO_ID || ids == null) return false;
        for (int target : ids) if (id == target) return true;
        return false;
    }

    void scan(ViewGroup root, View overlay, Sink sink) {
        if (!overlay.getGlobalVisibleRect(viewport, origin)) return;
        offsetX = origin.x + overlay.getScrollX();
        offsetY = origin.y + overlay.getScrollY();
        dp = overlay.getResources().getDisplayMetrics().density;
        // A scrolling row may be geometrically visible behind the floating controls.
        navigation.setEmpty();
        pending.setEmpty();
        View chrome = root.findViewById(R.id.bottom_chrome_container);
        if (chrome != null && chrome.getVisibility() == View.VISIBLE && chrome.getAlpha() > .2f) {
            bounds(chrome.findViewById(R.id.bottom_navigation), navigation);
            bounds(chrome.findViewById(R.id.pending_restart_bar), pending);
        }
        visit(root, overlay, sink, 0, NORMAL);
    }

    private void bounds(View view, Rect rect) {
        if (view == null || view.getVisibility() != View.VISIBLE || view.getAlpha() <= .2f
                || !view.getGlobalVisibleRect(rect, origin)) rect.setEmpty();
    }

    private void visit(View view, View overlay, Sink sink, int slot, int kind) {
        if (view == overlay || view.getVisibility() != View.VISIBLE || view.getAlpha() <= .2f
                || view.getWidth() == 0 || view.getHeight() == 0 || view instanceof android.webkit.WebView
                || !view.getGlobalVisibleRect(visible, origin) || !visible.intersect(viewport)) return;

        // Keep the real top, even when only the lower portion of a card is on screen.
        // getGlobalVisibleRect also returns the origin before ancestor clipping.
        int x = origin.x + view.getScrollX(), y = origin.y + view.getScrollY();
        int w = view.getWidth(), h = view.getHeight(), id = view.getId();
        int parent = view.getParent() instanceof View ? ((View) view.getParent()).getId() : View.NO_ID;
        if (id == R.id.bottom_navigation || id == R.id.pending_restart_bar) {
            emit(view, sink, slot, x, y, w, h * .5f);
            return; // One floating pill, not another shelf on each tab.
        }
        if (view instanceof SwitchCompat) {
            switchTrack(view, ((SwitchCompat) view).getTrackDrawable(), sink, slot, x, y);
            return;
        }
        if (view instanceof android.widget.Switch) {
            switchTrack(view, ((android.widget.Switch) view).getTrackDrawable(), sink, slot, x, y);
            return;
        }
        if (view instanceof CompoundButton) return;
        boolean pill = view instanceof Button || parent == R.id.sheet_chips
                || id == R.id.home_status_badge || id == R.id.row_badge
                || id == R.id.pref_status_badge || id == R.id.gemma_card_badge
                || (parent == R.id.drawer_destinations && view.isSelected());
        if (pill || coffeeBadge(view)) {
            emit(view, sink, slot, x, y, w, h * .5f);
            return;
        }
        if (kind == GROUP_START || (kind == NORMAL && slot == 0 && view instanceof SeslLinearLayoutCompat)
                || id == R.id.responsive_pane_drawer || id == R.id.master_switch_bar
                || id == R.id.suggestions_switch_bar || id == R.id.sheet_inner_card || included(id)) {
            // SESL rounds the outside of the first preference, including the
            // sample card's XML margin. The interior starts several dp lower.
            int margin = 0;
            if (kind == GROUP_START && view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams
                    && view.getParent() instanceof RecyclerView && visible.top <= y) {
                margin = Math.max(0, ((ViewGroup.MarginLayoutParams) view.getLayoutParams()).topMargin);
                if (margin > 0 && ((View) view.getParent()).getGlobalVisibleRect(track, origin))
                    visible.top = Math.max(visible.top - margin, track.top);
            }
            emit(view, sink, slot, x, y - margin, w, Math.min(26 * dp, h * .5f));
        } else if (view instanceof ImageView && (kind == TOOLBAR || id == android.R.id.icon || id == R.id.row_icon
                || id == R.id.home_emblem || id == R.id.pref_banner_icon || view instanceof ImageButton)) {
            icon((ImageView) view, sink, slot, x, y);
        } else if (id == R.id.sheet_card_star || id == R.id.home_sparkle_host) {
            emit(view, sink, slot, x, y, w, h * .5f);
        } else if (view instanceof TextView) {
            TextView text = (TextView) view;
            if (parent == R.id.drawer_destinations || (kind == TOOLBAR && text.length() == 0)) {
                compoundIcon(text, sink, slot, x, y);
            } else if (kind == HEADING || id == R.id.home_device_title || id == R.id.home_quick_header
                    || id == R.id.drawer_label || view.getParent() instanceof Toolbar
                    || (kind == EXPANDED && text.getTextSize() >= 20 * dp)) {
                heading(text, sink, slot, x, y, kind == EXPANDED);
            }
        }
        if (!(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        if (group instanceof RecyclerView) {
            preferences((RecyclerView) group, overlay, sink);
            return;
        }
        int childKind = kind == GROUP_START ? NORMAL : kind;
        if (group instanceof CollapsingToolbarLayout) childKind = EXPANDED;
        if (group instanceof Toolbar) childKind = TOOLBAR;
        for (int i = 0; i < group.getChildCount(); i++) {
            visit(group.getChildAt(i), overlay, sink, slot, childKind);
        }
    }

    private void preferences(RecyclerView list, View overlay, Sink sink) {
        if (!(list.getAdapter() instanceof PreferenceGroupAdapter)) return;
        PreferenceGroupAdapter adapter = (PreferenceGroupAdapter) list.getAdapter();
        for (int i = 0; i < list.getChildCount(); i++) {
            View row = list.getChildAt(i);
            int pos = list.getChildAdapterPosition(row);
            if (pos < 0 || pos >= adapter.getItemCount()) continue;
            Preference item = adapter.getItem(pos);
            if (item == null) continue;
            // The first attached child could be halfway down a group. Consult the
            // preceding *adapter* entry even if it has scrolled off the screen.
            Preference prev = pos == 0 ? null : adapter.getItem(pos - 1);
            boolean first = pos == 0 || prev instanceof PreferenceCategory
                    || (prev != null && prev.getParent() != item.getParent());
            int kind = item instanceof PreferenceCategory ? HEADING : first ? GROUP_START : NORMAL;
            // A recycled view must not carry the old setting's pile onto the next setting.
            visit(row, overlay, sink, System.identityHashCode(item), kind);
        }
    }

    private boolean coffeeBadge(View view) {
        // The 34dp circle inside the toolbar's 48dp halo, not its invisible touch area.
        if (!(view instanceof FrameLayout) || !(view.getBackground() instanceof RippleDrawable)
                || view.getWidth() != view.getHeight() || view.getWidth() > 44 * dp) return false;
        FrameLayout badge = (FrameLayout) view;
        return badge.getChildCount() == 1 && badge.getChildAt(0) instanceof ImageView
                && view.getParent() instanceof FrameLayout && ((View) view.getParent()).isClickable();
    }

    private void switchTrack(View view, Drawable drawable, Sink sink, int slot, int x, int y) {
        if (drawable == null) return;
        drawable.copyBounds(track);
        if (!track.isEmpty()) {
            // The native track is already on the physical left in RTL.
            emit(view, sink, slot, x + track.left, y + track.top, track.width(), track.height() * .5f);
        }
    }

    private void icon(ImageView icon, Sink sink, int slot, int x, int y) {
        Drawable image = icon.getDrawable();
        if (image == null || image.getAlpha() == 0) return;
        int w = icon.getWidth() - icon.getPaddingLeft() - icon.getPaddingRight();
        int h = icon.getHeight() - icon.getPaddingTop() - icon.getPaddingBottom();
        int size = Math.min(w, h);
        if (icon.getScaleType() == ImageView.ScaleType.CENTER
                || icon.getScaleType() == ImageView.ScaleType.CENTER_INSIDE) {
            if (image.getIntrinsicWidth() > 0) size = Math.min(size, image.getIntrinsicWidth());
        }
        emit(icon, sink, slot, x + icon.getPaddingLeft() + (w - size) * .5f,
                y + icon.getPaddingTop() + (h - size) * .5f + size * .10f, size, size * .5f);
    }

    private void compoundIcon(TextView view, Sink sink, int slot, int x, int y) {
        // ActionMenuItemView and drawer rows use relative compound drawables.
        // Physical padding resolves their side without allocating a Drawable array.
        int gap = view.getCompoundDrawablePadding();
        int left = view.getCompoundPaddingLeft() - view.getPaddingLeft() - gap;
        int right = view.getCompoundPaddingRight() - view.getPaddingRight() - gap;
        int size = Math.max(left, right);
        if (size <= 0) return;
        int start = left > 0 ? view.getPaddingLeft() : view.getWidth() - view.getPaddingRight() - size;
        float centerY = (view.getHeight() + view.getPaddingTop() - view.getPaddingBottom()) * .5f;
        emit(view, sink, slot, x + start, y + centerY - size * .40f, size, size * .5f);
    }

    private void heading(TextView text, Sink sink, int slot, int x, int y, boolean expanded) {
        Layout layout = text.getLayout();
        if (layout == null || layout.getLineCount() == 0 || text.length() == 0
                || (text.getCurrentTextColor() >>> 24) < 50) return;
        float start = layout.getLineLeft(0), end = layout.getLineRight(0);
        float line = x + text.getCompoundPaddingLeft() - text.getScrollX() + start;
        int baseline = y + text.getBaseline() - text.getScrollY();
        int first = layout.getLineStart(0), last = layout.getLineVisibleEnd(0);
        if (last <= first) return;
        CharSequence glyphs = layout.getText();
        // Use short separate caps on a large heading, never a line across the text.
        int count = expanded ? Math.min(3, Math.max(1, Math.round((end - start) / (58 * dp)))) : 1;
        float step = (end - start) / count;
        float length = Math.min((expanded ? 17 : 19) * dp, step * .65f);
        for (int i = 0; i < count; i++) {
            float center = line + (i + .5f) * step;
            int index = Math.max(first, Math.min(last - 1,
                    layout.getOffsetForHorizontal(0, start + (i + .5f) * step)));
            if (index > first && Character.isLowSurrogate(glyphs.charAt(index))) index--;
            if (Character.isWhitespace(glyphs.charAt(index))) continue;
            int next = Math.min(last, index + Character.charCount(Character.codePointAt(glyphs, index)));
            text.getPaint().getTextBounds(glyphs, index, next, track);
            if (track.isEmpty()) continue;
            center = line - start + (layout.getPrimaryHorizontal(index) + layout.getPrimaryHorizontal(next)) * .5f;
            float top = baseline + track.top + dp * .40f;
            emit(text, sink, slot + i, center - length * .5f, top, length, 4 * dp);
        }
    }

    private void emit(View view, Sink sink, int slot, float left, float top, float width, float radius) {
        float right = left + width;
        if (width < 10 * dp || top < visible.top || top + 6 * dp > visible.bottom
                || left < visible.left - 1 || right > visible.right + 1) return;
        if (view.getId() != R.id.bottom_navigation && view.getId() != R.id.pending_restart_bar
                && (behind(navigation, left, top, right) || behind(pending, left, top, right))) return;
        sink.target(view, slot, left - offsetX, top - offsetY, right - offsetX,
                Math.min(width * .5f, radius));
    }

    private static boolean behind(Rect rect, float left, float top, float right) {
        return top >= rect.top && top < rect.bottom && right > rect.left && left < rect.right;
    }
}
