package uk.localresearch.oneuimodule2;

import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ListView;
import android.widget.PopupWindow;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.ListPopupWindow;
import androidx.appcompat.widget.PopupMenu;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.SemBlurCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

/**
 * Genuine Samsung One UI 9.5 frosted-glass helper for Features Unlocker.
 *
 * Applies real Samsung {@code android.view.SemBlurInfo} ({@link #BLUR_MODE_CANVAS} for in-window
 * floating controls like the bottom navigation pill and contextual pending-restart bar,
 * {@link #BLUR_MODE_WINDOW} for floating dialogs, bottom sheets, suggestion sheets, and
 * popup menus) via SESL9's {@link SemBlurCompat} with safe reflection fallback to
 * {@code android.view.SemBlurInfo$Builder} -> {@code View.semSetBlurInfo}, paired with subtle
 * frosted translucency, a crisp 1dp inner specular rim, and accessible Reduce
 * Transparency fallbacks.
 */
final class SeslGlassHelper {

    static final int BLUR_MODE_WINDOW = 0;
    static final int BLUR_MODE_CANVAS = 2;

    // Lightly tinted overlays when live Samsung SemBlurInfo is active:


    private static final int GLASS_PILL_LIGHT_LIVE = 0xF5FCFCFE;
    private static final int GLASS_PILL_DARK_LIVE = 0xF519191C;
    private static final int GLASS_POPUP_LIGHT_LIVE = 0xFAFCFCFE;
    private static final int GLASS_POPUP_DARK_LIVE = 0xFA19191C;
    private static final int GLASS_DIALOG_LIGHT_LIVE = 0xFAFFFFFF;
    private static final int GLASS_DIALOG_DARK_LIVE = 0xFA1D1D22;

    // Opaque-safe frosted fallback when live blur is unavailable or Reduce Transparency is enabled
    private static final int GLASS_FALLBACK_LIGHT = 0xFFFFFFFF;
    private static final int GLASS_FALLBACK_DARK = 0xFF1B1B20;

    // Crisp 1dp specular glass rim + subtle outer definition hairline in Light and OLED Dark
    private static final int GLASS_RIM_LIGHT = 0x36FFFFFF;
    private static final int GLASS_RIM_DARK = 0x12FFFFFF;
    private static final int GLASS_OUTER_HAIRLINE_LIGHT = 0x14000000;
    private static final int GLASS_OUTER_HAIRLINE_DARK = 0x1FFFFFFF;

    private static final int PILL_BLUR_RADIUS_PX = 14;
    private static final int POPUP_BLUR_RADIUS_PX = 16;
    private static final int SURFACE_BLUR_RADIUS_PX = 18;
    private static final int WINDOW_BG_BLUR_RADIUS_PX = 12;
    private static final int WINDOW_BEHIND_BLUR_RADIUS_PX = 0;

    private static final WeakHashMap<View, View.OnLayoutChangeListener> sLayoutRetryListeners = new WeakHashMap<>();
    private static final WeakHashMap<Toolbar, ToolbarOverflowWatcher> sOverflowWatchers = new WeakHashMap<>();

    private SeslGlassHelper() {}

    static boolean isReduceTransparencyEnabled(@NonNull Context ctx) {
        try {
            int g = Settings.Global.getInt(
                    ctx.getContentResolver(), "accessibility_reduce_transparency", -1);
            if (g >= 0) return g == 1;
            return Settings.System.getInt(
                    ctx.getContentResolver(), "accessibility_reduce_transparency", 0) == 1;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Creates a frosted-glass rounded drawable with an outer hairline beneath a 1dp specular rim.
     */
    @NonNull
    static Drawable createGlassDrawable(@NonNull Context ctx, float radiusDp, boolean forPill,
                                        boolean liveBlurActive) {
        boolean dark = SeslDesignHelper.isDarkMode(ctx);
        int fillColor;
        if (liveBlurActive) {
            if (forPill) {
                fillColor = dark ? GLASS_PILL_DARK_LIVE : GLASS_PILL_LIGHT_LIVE;
            } else {
                fillColor = dark ? GLASS_DIALOG_DARK_LIVE : GLASS_DIALOG_LIGHT_LIVE;
            }
        } else {
            fillColor = dark ? GLASS_FALLBACK_DARK : GLASS_FALLBACK_LIGHT;
        }
        return createLayeredGlassDrawable(ctx, radiusDp, fillColor);
    }

    @NonNull
    private static LayerDrawable createPopupGlassDrawable(@NonNull Context ctx, boolean liveBlurActive,
                                                          @Nullable Rect padding) {
        boolean dark = SeslDesignHelper.isDarkMode(ctx);
        int fillColor = liveBlurActive
                ? (dark ? GLASS_POPUP_DARK_LIVE : GLASS_POPUP_LIGHT_LIVE)
                : (dark ? GLASS_FALLBACK_DARK : GLASS_FALLBACK_LIGHT);
        LayerDrawable layer = createLayeredGlassDrawable(ctx, 26f, fillColor);
        if (padding != null) {
            layer.setPadding(padding.left, padding.top, padding.right, padding.bottom);
        }
        return layer;
    }

    @NonNull
    private static LayerDrawable createLayeredGlassDrawable(@NonNull Context ctx, float radiusDp,
                                                            int fillColor) {
        boolean dark = SeslDesignHelper.isDarkMode(ctx);
        float radiusPx = SeslDesignHelper.dpF(ctx, radiusDp);
        int strokePx = Math.max(1, SeslDesignHelper.dp(ctx, 1f));
        int hairlinePx = Math.max(1, Math.round(ctx.getResources().getDisplayMetrics().density * 0.75f));

        int rimColor = dark ? GLASS_RIM_DARK : GLASS_RIM_LIGHT;
        int outerHairline = dark ? GLASS_OUTER_HAIRLINE_DARK : GLASS_OUTER_HAIRLINE_LIGHT;

        GradientDrawable outer = new GradientDrawable();
        outer.setShape(GradientDrawable.RECTANGLE);
        outer.setCornerRadius(radiusPx);
        outer.setColor(fillColor);
        outer.setStroke(hairlinePx, outerHairline);

        GradientDrawable innerRim = new GradientDrawable();
        innerRim.setShape(GradientDrawable.RECTANGLE);
        innerRim.setCornerRadius(Math.max(0f, radiusPx - strokePx));
        innerRim.setColor(Color.TRANSPARENT);
        innerRim.setStroke(strokePx, rimColor);

        LayerDrawable layer = new LayerDrawable(new Drawable[]{outer, innerRim});
        layer.setLayerInset(1, strokePx, strokePx, strokePx, strokePx);
        return layer;
    }

    private static void applySoftShadow(@NonNull View view, float elevationDp, boolean dark) {
        view.setElevation(SeslDesignHelper.dpF(view.getContext(), elevationDp));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            view.setOutlineAmbientShadowColor(dark ? 0x20000000 : 0x10000000);
            view.setOutlineSpotShadowColor(dark ? 0x30000000 : 0x1C000000);
        }
    }

    private static void installLayoutBlurRetry(@NonNull View view, boolean initialBlurApplied,
                                               @NonNull BooleanSupplier retryBlur,
                                               @NonNull Runnable onLiveBlurReady) {
        View.OnLayoutChangeListener previous = sLayoutRetryListeners.remove(view);
        if (previous != null) {
            view.removeOnLayoutChangeListener(previous);
        }
        final boolean[] blurState = new boolean[]{initialBlurApplied};
        View.OnLayoutChangeListener listener = (v, l, t, r, b, ol, ot, or, ob) -> {
            int newW = r - l;
            int newH = b - t;
            int oldW = or - ol;
            int oldH = ob - ot;
            if (newW > 0 && newH > 0 && (newH != oldH || newW != oldW)) {
                v.invalidateOutline();
                if (!blurState[0] && !isReduceTransparencyEnabled(v.getContext())) {
                    if (retryBlur.getAsBoolean()) {
                        blurState[0] = true;
                        onLiveBlurReady.run();
                    }
                }
            }
        };
        sLayoutRetryListeners.put(view, listener);
        view.addOnLayoutChangeListener(listener);
    }

    private static final class RoundRectOutlineProvider extends ViewOutlineProvider {
        private final float radiusPx;
        private final float outlineAlpha;

        RoundRectOutlineProvider(float radiusPx, float outlineAlpha) {
            this.radiusPx = radiusPx;
            this.outlineAlpha = outlineAlpha;
        }

        @Override
        public void getOutline(View view, Outline outline) {
            int w = view.getWidth();
            int h = view.getHeight();
            if (w > 0 && h > 0) {
                float r = (radiusPx <= 0f) ? (h / 2f) : radiusPx;
                outline.setRoundRect(0, 0, w, h, r);
                if (outlineAlpha >= 0f) {
                    outline.setAlpha(outlineAlpha);
                }
            }
        }
    }

    private static final class ToolbarOverflowWatcher
            implements ViewTreeObserver.OnWindowFocusChangeListener, View.OnAttachStateChangeListener {
        private final WeakReference<Toolbar> toolbarRef;

        ToolbarOverflowWatcher(@NonNull Toolbar toolbar) {
            this.toolbarRef = new WeakReference<>(toolbar);
        }

        @Override
        public void onWindowFocusChanged(boolean hasFocus) {
            if (hasFocus) return;
            Toolbar toolbar = toolbarRef.get();
            if (toolbar != null && toolbar.isAttachedToWindow()) {
                enhanceToolbarOverflowPopup(toolbar);
            }
        }

        @Override
        public void onViewAttachedToWindow(View v) {}

        @Override
        public void onViewDetachedFromWindow(View v) {
            ViewTreeObserver vto = v.getViewTreeObserver();
            if (vto != null && vto.isAlive()) {
                vto.removeOnWindowFocusChangeListener(this);
            }
            v.removeOnAttachStateChangeListener(this);
            if (v instanceof Toolbar) {
                sOverflowWatchers.remove(v);
            }
        }
    }

    /**
     * Applies subtle frosted glass to the floating BottomNavigationView pill
     * with an exact stadium (height/2) outline, live BLUR_MODE_CANVAS backdrop blur,
     * soft unclipped elevation, and zero square border.
     */
    static void applyFloatingPillGlass(@Nullable View pillView) {
        if (pillView == null) return;
        final Context ctx = pillView.getContext();
        final boolean dark = SeslDesignHelper.isDarkMode(ctx);

        clearSemBlur(pillView);
        pillView.setBackgroundTintList(null);
        pillView.setOutlineProvider(new RoundRectOutlineProvider(0f, dark ? 0.50f : 0.38f));
        pillView.setClipToOutline(true);
        applySoftShadow(pillView, dark ? 3f : 5f, dark);

        boolean blurApplied = applySemBlur(pillView, BLUR_MODE_CANVAS, PILL_BLUR_RADIUS_PX, 0f, dark);
        pillView.setBackground(createGlassDrawable(ctx, 999f, true, blurApplied));

        installLayoutBlurRetry(pillView, blurApplied,
                () -> applySemBlur(pillView, BLUR_MODE_CANVAS, PILL_BLUR_RADIUS_PX, 0f, dark),
                () -> pillView.setBackground(createGlassDrawable(ctx, 999f, true, true)));
    }

    /**
     * Attaches a lifecycle-safe window focus watcher to a Toolbar so its overflow popup menu
     * is upgraded to frosted glass regardless of how the menu was opened.
     */
    static void attachToolbarOverflowWatcher(@Nullable Toolbar toolbar) {
        if (toolbar == null || sOverflowWatchers.containsKey(toolbar)) return;
        ToolbarOverflowWatcher watcher = new ToolbarOverflowWatcher(toolbar);
        sOverflowWatchers.put(toolbar, watcher);
        toolbar.getViewTreeObserver().addOnWindowFocusChangeListener(watcher);
        toolbar.addOnAttachStateChangeListener(watcher);
    }

    /**
     * Enhances a SESL9 Toolbar overflow popup window with frosted glass (BLUR_MODE_WINDOW,
     * 26dp clip, zero double-opaquing, zero square corner border). Retries briefly across
     * {@code post} and {@code postDelayed(40ms/100ms)} to handle asynchronous overflow creation.
     */
    static void enhanceToolbarOverflowPopup(@Nullable Toolbar toolbar) {
        if (toolbar == null) return;
        runWithShortRetry(toolbar, () -> tryEnhanceToolbarOverflowPopup(toolbar));
    }

    private static boolean tryEnhanceToolbarOverflowPopup(@NonNull Toolbar toolbar) {
        try {
            Object menuView = invokeFirst(toolbar.getClass(), toolbar,
                    new String[]{"seslGetMenuView"}, new Class<?>[]{}, new Object[]{});
            if (menuView != null) {
                Object presenter = invokeFirst(menuView.getClass(), menuView,
                        new String[]{"seslGetActionMenuPresenter"}, new Class<?>[]{}, new Object[]{});
                if (presenter != null) {
                    Object overflowHelper = invokeFirst(presenter.getClass(), presenter,
                            new String[]{"seslGetOverflowPopup"}, new Class<?>[]{}, new Object[]{});
                    PopupWindow popup = resolvePopupWindowFromHelper(overflowHelper);
                    if (stylePopupWindow(popup)) {
                        return true;
                    }
                }
            }

            Object fallbackPopup = invokeFirst(toolbar.getClass(), toolbar,
                    new String[]{"seslGetMenuPopupWindow"}, new Class<?>[]{}, new Object[]{});
            return (fallbackPopup instanceof PopupWindow) && stylePopupWindow((PopupWindow) fallbackPopup);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Styles a SESL9 / AppCompat {@link PopupMenu} once shown (with brief retry if just called
     * immediately around {@code show()}).
     */
    static void stylePopupMenu(@Nullable PopupMenu popupMenu) {
        if (popupMenu == null) return;
        Object helper = extractField(popupMenu, "mPopup");
        PopupWindow pw = resolvePopupWindowFromHelper(helper);
        if (stylePopupWindow(pw)) return;

        Object anchorObj = extractField(popupMenu, "mAnchor");
        View anchor = (anchorObj instanceof View) ? (View) anchorObj : null;
        if (anchor != null) {
            runWithShortRetry(anchor, () -> stylePopupWindow(resolvePopupWindowFromHelper(helper)));
        }
    }

    /**
     * Styles a SESL9 / AppCompat {@link ListPopupWindow} once shown (with brief retry if just
     * called immediately around {@code show()}).
     */
    static void styleListPopupWindow(@Nullable ListPopupWindow listPopup) {
        if (listPopup == null) return;
        PopupWindow pw = resolvePopupWindowFromListPopup(listPopup);
        if (stylePopupWindow(pw)) return;

        View anchor = listPopup.getAnchorView();
        if (anchor != null) {
            runWithShortRetry(anchor, () -> stylePopupWindow(resolvePopupWindowFromListPopup(listPopup)));
        }
    }

    /**
     * Applies translucent frosted glass ({@link #BLUR_MODE_WINDOW}, 26dp clip,
     * specular 1dp rim, outer hairline, zero double-blur) to any showing {@link PopupWindow}.
     */
    static boolean stylePopupWindow(@Nullable PopupWindow popup) {
        if (popup == null || !popup.isShowing()) return false;
        try {
            View contentView = popup.getContentView();
            Object bgViewObj = invokeFirst(popup.getClass(), popup,
                    new String[]{"seslGetBackgroundView"}, new Class<?>[]{}, new Object[]{});
            View bgView = (bgViewObj instanceof View) ? (View) bgViewObj : null;
            View blurTarget = (contentView != null) ? contentView : bgView;
            View glassTarget = (bgView != null) ? bgView : contentView;
            if (blurTarget == null || glassTarget == null) return false;

            Context ctx = glassTarget.getContext();
            boolean dark = SeslDesignHelper.isDarkMode(ctx);
            float radiusPx = SeslDesignHelper.dpF(ctx, 26f);

            if (bgView != null && contentView != null && bgView != contentView) {
                // SESL9 ListPopupWindow hooks BackgroundBlurDrawable on contentView (MenuDropDownListView);
                // setting blur on PopupBackgroundView drops SurfaceFlinger blur regions to 0.
                clearSemBlur(bgView);

                // Transfer outer margin/padding from bgView onto contentView once so contentView
                // covers bgView edge-to-edge without an unblurred bottom strip.
                int moveLeft = bgView.getPaddingLeft();
                int moveTop = bgView.getPaddingTop();
                int moveRight = bgView.getPaddingRight();
                int moveBottom = bgView.getPaddingBottom();
                if (moveLeft > 0 || moveTop > 0 || moveRight > 0 || moveBottom > 0) {
                    contentView.setPadding(
                            contentView.getPaddingLeft() + moveLeft,
                            contentView.getPaddingTop() + moveTop,
                            contentView.getPaddingRight() + moveRight,
                            contentView.getPaddingBottom() + moveBottom);
                }

                bgView.setBackgroundTintList(null);
                bgView.setOutlineProvider(new RoundRectOutlineProvider(radiusPx, -1f));
                bgView.setClipToOutline(true);
                applySoftShadow(bgView, dark ? 6f : 8f, dark);

                contentView.setBackground(null);
                contentView.setBackgroundTintList(null);
                contentView.setOutlineProvider(new RoundRectOutlineProvider(radiusPx, -1f));
                contentView.setClipToOutline(true);

                boolean blurApplied = applySemBlur(
                        contentView, BLUR_MODE_WINDOW, POPUP_BLUR_RADIUS_PX, radiusPx, dark);
                bgView.setBackground(createPopupGlassDrawable(ctx, blurApplied, null));
                bgView.setPadding(0, 0, 0, 0);

                installLayoutBlurRetry(contentView, blurApplied,
                        () -> applySemBlur(contentView, BLUR_MODE_WINDOW, POPUP_BLUR_RADIUS_PX, radiusPx, dark),
                        () -> {
                            bgView.setBackground(createPopupGlassDrawable(ctx, true, null));
                            bgView.setPadding(0, 0, 0, 0);
                        });
            } else {
                // Single-view fallback: apply background drawable BEFORE applySemBlur so
                // setBackground() never overwrites the BackgroundBlurDrawable region.
                Rect padding = resolvePopupPadding(ctx, glassTarget, popup);
                glassTarget.setBackgroundTintList(null);
                glassTarget.setOutlineProvider(new RoundRectOutlineProvider(radiusPx, -1f));
                glassTarget.setClipToOutline(true);
                applySoftShadow(glassTarget, dark ? 6f : 8f, dark);

                boolean useLive = !isReduceTransparencyEnabled(ctx)
                        && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S;
                glassTarget.setBackground(createPopupGlassDrawable(ctx, useLive, padding));
                boolean blurApplied = applySemBlur(
                        blurTarget, BLUR_MODE_WINDOW, POPUP_BLUR_RADIUS_PX, radiusPx, dark);
                if (!blurApplied && useLive) {
                    glassTarget.setBackground(createPopupGlassDrawable(ctx, false, padding));
                }

                installLayoutBlurRetry(blurTarget, blurApplied,
                        () -> {
                            glassTarget.setBackground(createPopupGlassDrawable(ctx, true, padding));
                            if (applySemBlur(
                                    blurTarget, BLUR_MODE_WINDOW, POPUP_BLUR_RADIUS_PX, radiusPx, dark)) {
                                return true;
                            }
                            glassTarget.setBackground(createPopupGlassDrawable(ctx, false, padding));
                            return false;
                        },
                        () -> {});
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @NonNull
    private static Rect resolvePopupPadding(@NonNull Context ctx, @NonNull View target,
                                            @NonNull PopupWindow popup) {
        Rect padding = new Rect();
        Drawable currentBg = target.getBackground();
        boolean hasPadding = currentBg != null && currentBg.getPadding(padding);
        if (!hasPadding && popup.getBackground() != null) {
            hasPadding = popup.getBackground().getPadding(padding);
        }
        if (!hasPadding || (padding.top == 0 && padding.bottom == 0
                && (target.getPaddingTop() > 0 || target.getPaddingBottom() > 0))) {
            if (target.getPaddingTop() > 0 || target.getPaddingBottom() > 0) {
                padding.set(target.getPaddingLeft(), target.getPaddingTop(),
                        target.getPaddingRight(), target.getPaddingBottom());
            } else {
                padding.set(0, 0, 0, SeslDesignHelper.dp(ctx, 6f));
            }
        }
        return padding;
    }

    @Nullable
    private static PopupWindow resolvePopupWindowFromHelper(@Nullable Object menuPopupHelper) {
        if (menuPopupHelper == null) return null;
        Object pw = invokeFirst(menuPopupHelper.getClass(), menuPopupHelper,
                new String[]{"seslGetPopupWindow"}, new Class<?>[]{}, new Object[]{});
        if (pw instanceof PopupWindow) return (PopupWindow) pw;

        Object standardPopup = invokeFirst(menuPopupHelper.getClass(), menuPopupHelper,
                new String[]{"getPopup"}, new Class<?>[]{}, new Object[]{});
        if (standardPopup != null) {
            Object innerPw = extractField(standardPopup, "mPopup");
            if (innerPw instanceof PopupWindow) return (PopupWindow) innerPw;
            if (innerPw instanceof ListPopupWindow) {
                return resolvePopupWindowFromListPopup((ListPopupWindow) innerPw);
            }
        }
        return null;
    }

    @Nullable
    private static PopupWindow resolvePopupWindowFromListPopup(@NonNull ListPopupWindow listPopup) {
        Object pw = invokeFirst(listPopup.getClass(), listPopup,
                new String[]{"seslGetPopupWindow"}, new Class<?>[]{}, new Object[]{});
        if (pw instanceof PopupWindow) return (PopupWindow) pw;
        Object fieldPw = extractField(listPopup, "mPopup");
        return (fieldPw instanceof PopupWindow) ? (PopupWindow) fieldPw : null;
    }

    private static void runWithShortRetry(@NonNull View scheduler, @NonNull BooleanSupplier attempt) {
        final boolean[] done = new boolean[]{false};
        scheduler.post(() -> {
            if (!done[0] && attempt.getAsBoolean()) {
                done[0] = true;
            }
        });
        scheduler.postDelayed(() -> {
            if (!done[0] && scheduler.isAttachedToWindow() && attempt.getAsBoolean()) {
                done[0] = true;
            }
        }, 40L);
        scheduler.postDelayed(() -> {
            if (!done[0] && scheduler.isAttachedToWindow() && attempt.getAsBoolean()) {
                done[0] = true;
            }
        }, 100L);
    }

    /**
     * Applies frosted glass with clean rounded corners to a card/dialog/sheet surface.
     *
     * @param windowMode {@code true} for floating windows (AlertDialog, BottomSheetDialog,
     *                   SuggestionSheetActivity, PopupWindow) using {@link #BLUR_MODE_WINDOW};
     *                   {@code false} for in-window overlays using {@link #BLUR_MODE_CANVAS}.
     */
    static void applyFrostedGlassSurface(@Nullable View target, float radiusDp, boolean windowMode) {
        if (target == null) return;
        final Context ctx = target.getContext();
        final boolean dark = SeslDesignHelper.isDarkMode(ctx);
        final float radiusPx = SeslDesignHelper.dpF(ctx, radiusDp);

        target.setBackgroundTintList(null);
        target.setOutlineProvider(new RoundRectOutlineProvider(radiusPx, -1f));
        target.setClipToOutline(true);

        final int mode = windowMode ? BLUR_MODE_WINDOW : BLUR_MODE_CANVAS;
        final float blurCorner = windowMode ? radiusPx : 0f;
        boolean blurApplied = applySemBlur(target, mode, SURFACE_BLUR_RADIUS_PX, blurCorner, dark);
        target.setBackground(createGlassDrawable(ctx, radiusDp, false, blurApplied));

        installLayoutBlurRetry(target, blurApplied,
                () -> applySemBlur(target, mode, SURFACE_BLUR_RADIUS_PX, blurCorner, dark),
                () -> target.setBackground(createGlassDrawable(ctx, radiusDp, false, true)));
    }

    /**
     * Configures a floating Dialog / Sheet / Activity window with a fully transparent outer window
     * background (eliminating any square frame around 26dp corners) plus Android 12+ blur-behind.
     */
    static void applyDialogWindowBlur(@Nullable Window window, @NonNull Context ctx) {
        if (window == null) return;
        boolean dark = SeslDesignHelper.isDarkMode(ctx);
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        WindowManager.LayoutParams lp = window.getAttributes();
        if (lp != null) {
            lp.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
            lp.dimAmount = dark ? 0.58f : 0.46f;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !isReduceTransparencyEnabled(ctx)) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                lp.setBlurBehindRadius(WINDOW_BEHIND_BLUR_RADIUS_PX);
                try {
                    window.setBackgroundBlurRadius(WINDOW_BG_BLUR_RADIUS_PX);
                } catch (Throwable ignored) {}
            }
            window.setAttributes(lp);
        }
    }

    /**
     * Shows an AlertDialog.Builder and immediately styles it with transparent outer window +
     * One UI 9.5 26dp frosted glass surface and zero square corner artifact.
     */
    @NonNull
    static AlertDialog showGlassDialog(@NonNull AlertDialog.Builder builder) {
        AlertDialog dialog = builder.show();
        styleDialog(dialog);
        return dialog;
    }

    /**
     * Styles an already-shown AlertDialog or Dialog with transparent outer window + 26dp frosted glass.
     */
    static void styleDialog(@Nullable Dialog dialog) {
        if (dialog == null) return;
        Context ctx = dialog.getContext();
        Window window = dialog.getWindow();
        if (window == null) return;

        View panel = dialog.findViewById(androidx.appcompat.R.id.parentPanel);
        if (panel == null) {
            View content = dialog.findViewById(android.R.id.content);
            if (content instanceof ViewGroup && ((ViewGroup) content).getChildCount() > 0) {
                panel = ((ViewGroup) content).getChildAt(0);
            }
        }
        if (panel != null) {
            applyDialogWindowBlur(window, ctx);
            int insetH = SeslDesignHelper.dp(ctx, 10f);
            int insetV = SeslDesignHelper.dp(ctx, 8f);
            ViewGroup.LayoutParams lp = panel.getLayoutParams();
            if (lp instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) lp;
                if (mlp.leftMargin == 0 && mlp.rightMargin == 0) {
                    mlp.leftMargin = insetH;
                    mlp.rightMargin = insetH;
                    mlp.topMargin = Math.max(mlp.topMargin, insetV);
                    mlp.bottomMargin = Math.max(mlp.bottomMargin, insetV);
                    panel.setLayoutParams(mlp);
                }
            }
            View p = (panel.getParent() instanceof View) ? (View) panel.getParent() : null;
            while (p != null && p != window.getDecorView()) {
                p.setBackground(null);
                if (p instanceof ViewGroup) {
                    ((ViewGroup) p).setClipChildren(false);
                    ((ViewGroup) p).setClipToPadding(false);
                }
                p = (p.getParent() instanceof View) ? (View) p.getParent() : null;
            }
            if (window.getDecorView() instanceof ViewGroup) {
                ViewGroup decor = (ViewGroup) window.getDecorView();
                decor.setBackground(null);
                decor.setClipChildren(false);
                decor.setClipToPadding(false);
            }
            View middlePanel = dialog.findViewById(androidx.appcompat.R.id.middlePanel);
            if (middlePanel != null) {
                // SESL9 Dark alert dialogs apply #1affffff here, which washes out frosted glass.
                middlePanel.setBackground(null);
            }
            if (dialog instanceof AlertDialog) {
                ListView listView = ((AlertDialog) dialog).getListView();
                if (listView != null) {
                    listView.setCacheColorHint(Color.TRANSPARENT);
                }
            }
            // SESL can replace the parentPanel background after showing a custom view.
            // Keep an independent rounded surface on the stable host, under all panels.
            boolean live = false;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !isReduceTransparencyEnabled(ctx)) {
                try { live = window.getWindowManager().isCrossWindowBlurEnabled(); }
                catch (RuntimeException ignored) { /* Keep an opaque background. */ }
            }
            Drawable fill = createGlassDrawable(ctx, 26f, false, live);
            if (panel.getParent() instanceof android.widget.FrameLayout &&
                    lp instanceof ViewGroup.MarginLayoutParams) {
                View host = (View) panel.getParent();
                ViewGroup.MarginLayoutParams m = (ViewGroup.MarginLayoutParams) lp;
                int l = host.getPaddingLeft(), t = host.getPaddingTop();
                int r = host.getPaddingRight(), b = host.getPaddingBottom();
                host.setBackgroundTintList(null);
                host.setBackground(new android.graphics.drawable.InsetDrawable(
                        fill, m.leftMargin, m.topMargin, m.rightMargin, m.bottomMargin));
                host.setPadding(l, t, r, b);
                panel.setBackground(null);
            } else {
                panel.setBackgroundTintList(null);
                panel.setBackground(fill);
            }
            applySoftShadow(panel, 8f, SeslDesignHelper.isDarkMode(ctx));
        }
    }

    /**
     * Styles the contextual floating pending-restart bar above the navigation pill with live
     * {@link #BLUR_MODE_CANVAS} subtle frosted glass tinted with the dynamic accent, a 24dp
     * rounded clip, 1dp specular rim, native touch ripple, and Reduce Transparency fallback.
     */
    static void applyPendingBarSurface(@Nullable View barView) {
        if (barView == null) return;
        final Context ctx = barView.getContext();
        final boolean dark = SeslDesignHelper.isDarkMode(ctx);
        final float radiusPx = SeslDesignHelper.dpF(ctx, 24f);

        clearSemBlur(barView);
        barView.setBackgroundTintList(null);
        barView.setOutlineProvider(new RoundRectOutlineProvider(radiusPx, dark ? 0.45f : 0.34f));
        barView.setClipToOutline(true);
        applySoftShadow(barView, dark ? 3f : 5f, dark);

        boolean blurApplied = applySemBlur(barView, BLUR_MODE_CANVAS, PILL_BLUR_RADIUS_PX, 0f, dark);
        barView.setBackground(createPendingBarDrawable(ctx, blurApplied));

        installLayoutBlurRetry(barView, blurApplied,
                () -> applySemBlur(barView, BLUR_MODE_CANVAS, PILL_BLUR_RADIUS_PX, 0f, dark),
                () -> barView.setBackground(createPendingBarDrawable(ctx, true)));
    }

    @NonNull
    private static Drawable createPendingBarDrawable(@NonNull Context ctx, boolean liveBlurActive) {
        boolean dark = SeslDesignHelper.isDarkMode(ctx);
        int fill;
        if (liveBlurActive) {
            int baseGlass = dark ? GLASS_PILL_DARK_LIVE : GLASS_PILL_LIGHT_LIVE;
            int accentOverlay = ColorUtils.setAlphaComponent(
                    SeslDesignHelper.accentColor(ctx), dark ? 44 : 26);
            fill = ColorUtils.compositeColors(accentOverlay, baseGlass);
        } else {
            fill = SeslDesignHelper.tintedAccentContainer(ctx);
        }

        LayerDrawable glassLayer = createLayeredGlassDrawable(ctx, 24f, fill);
        int primaryText = ContextCompat.getColor(ctx, R.color.oneui_text_primary);
        ColorStateList ripple = ColorStateList.valueOf(
                ColorUtils.setAlphaComponent(primaryText, dark ? 38 : 24));
        return new RippleDrawable(ripple, glassLayer, null);
    }

    /**
     * Styles a BottomSheetDialog with transparent outer window, Android 12+ blur-behind, and
     * a crisp 26dp frosted-glass sheet surface.
     */
    static void styleBottomSheet(@Nullable BottomSheetDialog dialog) {
        if (dialog == null) return;
        Context ctx = dialog.getContext();
        Window window = dialog.getWindow();
        applyDialogWindowBlur(window, ctx);
        if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                // Keep FLAG_BLUR_BEHIND on the fullscreen backdrop while preventing full-screen background blur stacking.
                window.setBackgroundBlurRadius(0);
            } catch (Throwable ignored) {}
        }
        View sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (sheet != null) {
            if (sheet.getParent() instanceof ViewGroup) {
                ViewGroup parent = (ViewGroup) sheet.getParent();
                parent.setClipChildren(false);
                parent.setClipToPadding(false);
            }
            applyFrostedGlassSurface(sheet, 26f, true);
        }
    }

    private static void clearSemBlur(@Nullable View view) {
        if (view == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
        try {
            SemBlurCompat.setBlurInfoClear(view);
        } catch (Throwable ignored) {
            try {
                Class<?> blurInfoClass = Class.forName("android.view.SemBlurInfo");
                Method setBlur = findMethod(View.class,
                        new String[]{"hidden_semSetBlurInfo", "semSetBlurInfo"},
                        new Class<?>[]{blurInfoClass});
                if (setBlur != null) {
                    setBlur.setAccessible(true);
                    setBlur.invoke(view, new Object[]{null});
                }
            } catch (Throwable ignored2) {}
        }
    }

    /**
     * Applies Samsung {@code android.view.SemBlurInfo} blur via SESL9's {@link SemBlurCompat}
     * (One UI 7+/8.5+/9.5) with safe reflection fallback to {@code android.view.SemBlurInfo$Builder}
     * -> {@code View.semSetBlurInfo}. Never sets {@code backgroundCornerRadius} in
     * {@link #BLUR_MODE_CANVAS} mode (where Samsung rejects cornerRadius and relies on
     * {@code clipToOutline}).
     */
    static boolean applySemBlur(@NonNull View view, int blurMode, int radiusPx,
                                float cornerRadiusPx, boolean dark) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false;
        Context ctx = view.getContext();
        if (ctx == null || isReduceTransparencyEnabled(ctx)) return false;

        // 1. Primary path on Samsung One UI 7+/8.5+/9.5 (SDK 35+): SESL9 SemBlurCompat with gentle glass curve
        if (Build.VERSION.SDK_INT >= 35) {
            try {
                SemBlurCompat.CurveParameter curve = dark
                        ? new SemBlurCompat.CurveParameter(radiusPx, 0.68f, -6.0f, 0.0f, 245.0f, 8.0f, 176.0f)
                        : new SemBlurCompat.CurveParameter(radiusPx, 0.72f, 8.0f, 8.0f, 245.0f, 52.0f, 246.0f);
                Float corner = (blurMode == BLUR_MODE_WINDOW && cornerRadiusPx > 0f) ? cornerRadiusPx : null;
                int useType = (blurMode == BLUR_MODE_CANVAS)
                        ? SemBlurCompat.CANVAS_BLUR_USE_TYPE_DYNAMIC
                        : SemBlurCompat.CANVAS_BLUR_USE_TYPE_STATIC;
                if (SemBlurCompat.setBlurEffectPreset(view, blurMode, curve, null, corner, useType)) {
                    return true;
                }
            } catch (Throwable ignored) {}
        }

        // 2. Reflection fallback on Samsung One UI 4–6 (Android 12–14) or custom ROMs
        try {
            Class<?> builderClass = Class.forName("android.view.SemBlurInfo$Builder");
            Class<?> blurInfoClass = Class.forName("android.view.SemBlurInfo");
            Constructor<?> ctor = builderClass.getDeclaredConstructor(int.class);
            ctor.setAccessible(true);
            Object builder = ctor.newInstance(blurMode);

            invokeFirst(builderClass, builder,
                    new String[]{"hidden_setRadius", "setRadius"},
                    new Class<?>[]{int.class},
                    new Object[]{radiusPx});

            if (Build.VERSION.SDK_INT >= 35) {
                if (dark) {
                    invokeFirst(builderClass, builder,
                            new String[]{"setColorCurve", "hidden_setColorCurve"},
                            new Class<?>[]{float.class, float.class, float.class, float.class, float.class, float.class},
                            new Object[]{0.68f, -6.0f, 0.0f, 245.0f, 8.0f, 176.0f});
                } else {
                    invokeFirst(builderClass, builder,
                            new String[]{"setColorCurve", "hidden_setColorCurve"},
                            new Class<?>[]{float.class, float.class, float.class, float.class, float.class, float.class},
                            new Object[]{0.72f, 8.0f, 8.0f, 245.0f, 52.0f, 246.0f});
                }
            } else if (blurMode == BLUR_MODE_WINDOW) {
                int tint = dark ? GLASS_POPUP_DARK_LIVE : GLASS_PILL_LIGHT_LIVE;
                invokeFirst(builderClass, builder,
                        new String[]{"hidden_setBackgroundColor", "setBackgroundColor"},
                        new Class<?>[]{int.class},
                        new Object[]{tint});
            }

            // Only legal in BLUR_MODE_WINDOW; in BLUR_MODE_CANVAS Samsung clips via ViewOutlineProvider
            if (blurMode == BLUR_MODE_WINDOW && cornerRadiusPx > 0f) {
                invokeFirst(builderClass, builder,
                        new String[]{"hidden_setBackgroundCornerRadius", "setBackgroundCornerRadius"},
                        new Class<?>[]{float.class},
                        new Object[]{cornerRadiusPx});
            }

            Object blurInfo = invokeFirst(builderClass, builder,
                    new String[]{"hidden_build", "build"},
                    new Class<?>[]{},
                    new Object[]{});
            if (blurInfo == null) return false;

            Method setBlur = findMethod(View.class,
                    new String[]{"hidden_semSetBlurInfo", "semSetBlurInfo"},
                    new Class<?>[]{blurInfoClass});
            if (setBlur == null) return false;
            setBlur.setAccessible(true);
            setBlur.invoke(view, blurInfo);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Nullable
    private static Object extractField(@NonNull Object target, @NonNull String fieldName) {
        Class<?> cls = target.getClass();
        while (cls != null && cls != Object.class) {
            try {
                Field f = cls.getDeclaredField(fieldName);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException ignored) {
                cls = cls.getSuperclass();
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }

    @Nullable
    private static Object invokeFirst(@NonNull Class<?> cls, @NonNull Object target,
                                      @NonNull String[] names, @NonNull Class<?>[] paramTypes,
                                      @NonNull Object[] args) {
        Method m = findMethod(cls, names, paramTypes);
        if (m == null) return null;
        try {
            m.setAccessible(true);
            return m.invoke(target, args);
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Nullable
    private static Method findMethod(@NonNull Class<?> cls, @NonNull String[] names,
                                     @NonNull Class<?>[] paramTypes) {
        for (String name : names) {
            try {
                return cls.getDeclaredMethod(name, paramTypes);
            } catch (NoSuchMethodException ignored) {
                try {
                    return cls.getMethod(name, paramTypes);
                } catch (NoSuchMethodException ignored2) {}
            }
        }
        return null;
    }
}
