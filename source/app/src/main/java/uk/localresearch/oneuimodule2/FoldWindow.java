package uk.localresearch.oneuimodule2;

import android.graphics.Rect;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.util.Consumer;
import androidx.core.view.ViewCompat;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.window.java.layout.WindowInfoTrackerCallbackAdapter;
import androidx.window.layout.DisplayFeature;
import androidx.window.layout.FoldingFeature;
import androidx.window.layout.WindowInfoTracker;
import androidx.window.layout.WindowLayoutInfo;

/** Window-local geometry for a separating fold. A flat, non-occluding crease costs no space. */
final class FoldWindow implements DefaultLifecycleObserver, Consumer<WindowLayoutInfo> {
    private final AppCompatActivity owner;
    private final View host;
    private final WindowInfoTrackerCallbackAdapter tracker;
    private final int gutter;
    private Rect hinge;
    private boolean upright;
    private boolean started;
    private java.lang.ref.WeakReference<View> editor;

    static FoldWindow bind(AppCompatActivity activity, View host) {
        FoldWindow window = new FoldWindow(activity, host);
        host.setTag(R.id.fold_geometry, window);
        activity.getLifecycle().addObserver(window);
        return window;
    }

    private FoldWindow(AppCompatActivity activity, View host) {
        owner = activity;
        this.host = host;
        gutter = Math.round(8f * host.getResources().getDisplayMetrics().density);
        tracker = new WindowInfoTrackerCallbackAdapter(WindowInfoTracker.getOrCreate(activity));
        host.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob) -> {
            if (hinge != null && (r-l != or-ol || b-t != ob-ot)) {
                ViewCompat.requestApplyInsets(host);
                placeSheet();
            }
        });
    }

    @Override public void onStart(@NonNull LifecycleOwner lifecycle) {
        started = true;
        tracker.addWindowLayoutInfoListener(owner, owner.getMainExecutor(), this);
    }

    @Override public void onStop(@NonNull LifecycleOwner lifecycle) {
        started = false;
        tracker.removeWindowLayoutInfoListener(this);
    }

    @Override public void accept(WindowLayoutInfo info) {
        if (!started || owner.isDestroyed()) return;
        for (DisplayFeature feature : info.getDisplayFeatures()) {
            if (!(feature instanceof FoldingFeature)) continue;
            FoldingFeature fold = (FoldingFeature) feature;
            if (fold.isSeparating() || fold.getOcclusionType() == FoldingFeature.OcclusionType.FULL) {
                update(fold.getBounds(), fold.getOrientation() == FoldingFeature.Orientation.VERTICAL);
                return;
            }
        }
        update(null, false);
    }

    void update(@Nullable Rect bounds, boolean vertical) {
        if (upright == vertical && java.util.Objects.equals(hinge, bounds)) return;
        hinge = bounds == null ? null : new Rect(bounds);
        upright = vertical;
        ViewCompat.requestApplyInsets(host);
        placeSheet();
    }

    // Keep SESL's own sheet, scrolling and drag behaviour. Only its coordinator is
    // resized. The rest of the window stays dimmed and still dismisses on a tap.
    void followSheet(com.google.android.material.bottomsheet.BottomSheetDialog dialog) {
        View sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (sheet == null || !(sheet.getParent() instanceof View)) return;
        View coordinator = (View) sheet.getParent();
        if (!(coordinator.getLayoutParams() instanceof android.widget.FrameLayout.LayoutParams)) return;
        editor = new java.lang.ref.WeakReference<>(coordinator);
        placeSheet();
    }

    private void placeSheet() {
        View view = editor == null ? null : editor.get();
        if (view == null || !(view.getParent() instanceof View)) return;
        View frame = (View) view.getParent();
        Rect r = local();
        Insets margins = Insets.NONE;
        if (r != null) {
            // On a tabletop keep the sample above the fold and the editor within reach below.
            if (!upright && host.getHeight() - r.bottom >= 30 * gutter) {
                margins = Insets.of(0, r.bottom + gutter, 0, 0);
            } else if (upright && Math.min(r.left,host.getWidth()-r.right) >= 30 * gutter) {
                margins = host.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL
                        ? Insets.of(0, 0, host.getWidth()-r.left+gutter, 0)
                        : Insets.of(r.right+gutter, 0, 0, 0);
            } else margins = single(Insets.NONE);
        }
        android.widget.FrameLayout.LayoutParams lp = (android.widget.FrameLayout.LayoutParams) view.getLayoutParams();
        if (lp.leftMargin == margins.left && lp.topMargin == margins.top
                && lp.rightMargin == margins.right && lp.bottomMargin == margins.bottom) return;
        lp.setMargins(margins.left, margins.top, margins.right, margins.bottom);
        view.setLayoutParams(lp);
        View outside = view.findViewById(com.google.android.material.R.id.touch_outside);
        if (outside != null) {
            frame.setOnClickListener(r == null ? null : v -> outside.performClick());
            frame.setClickable(r != null);
            frame.setFocusable(false);
            frame.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
    }

    private Rect local() {
        if (hinge == null) return null;
        int[] location = new int[2];
        host.getLocationInWindow(location);
        Rect r = new Rect(hinge);
        r.offset(-location[0], -location[1]);
        if (upright) {
            if (r.left <= 0 || r.right >= host.getWidth() || r.top > 0 || r.bottom < host.getHeight()) return null;
        } else if (r.top <= 0 || r.bottom >= host.getHeight() || r.left > 0 || r.right < host.getWidth()) {
            return null;
        }
        return r;
    }

    // Keep primary controls above a tabletop fold. In book posture prefer the reading-end
    // page when both sides have equal space. Insets and keyboard overlap, never add them.
    Insets single(Insets safe) {
        Rect r = local();
        if (r == null) return safe;
        if (!upright) {
            boolean above = r.top - safe.top >= host.getHeight() - r.bottom - safe.bottom - 2 * gutter;
            return above ? Insets.of(safe.left, safe.top, safe.right,
                    Math.max(safe.bottom, host.getHeight() - r.top + gutter))
                    : Insets.of(safe.left, Math.max(safe.top, r.bottom + gutter), safe.right, safe.bottom);
        }
        int left = r.left - safe.left;
        int right = host.getWidth() - r.right - safe.right;
        boolean useRight = Math.abs(left - right) <= 2 * gutter ?
                host.getLayoutDirection() != View.LAYOUT_DIRECTION_RTL : right > left;
        return useRight ? Insets.of(Math.max(safe.left, r.right + gutter), safe.top, safe.right, safe.bottom)
                : Insets.of(safe.left, safe.top, Math.max(safe.right, host.getWidth() - r.left + gutter), safe.bottom);
    }

    /** Start margin relative to the already inset pane parent. Keep navigation on its own side. */
    int bookStart(Insets safe, int drawerWidth) {
        Rect r = local();
        if (r == null || !upright) return 0;
        boolean rtl = host.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int front = rtl ? host.getWidth() - r.right - safe.right : r.left - safe.left;
        int back = rtl ? r.left - safe.left : host.getWidth() - r.right - safe.right;
        if (front < drawerWidth + 2 * gutter || back < 30 * gutter) return 0;
        return front + r.width() + gutter;
    }

    int drawerWidth(int start, int fallback) {
        // The SESL drawer has an 8dp outer margin. Leave the same gap beside the hinge.
        if (start == 0 || hinge == null) return fallback;
        return Math.max(fallback, start - hinge.width() - 3 * gutter);
    }
}
