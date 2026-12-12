package uk.localresearch.oneuimodule2;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowManager;
import android.widget.PopupWindow;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.SemBlurCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/**
 * Genuine Samsung One UI 9.5 frosted-glass helper for Features Unlocker v4.0.
 *
 * Applies real Samsung {@code android.view.SemBlurInfo} ({@link #BLUR_MODE_CANVAS} for in-window
 * floating controls like the bottom navigation pill, {@link #BLUR_MODE_WINDOW} for floating
 * dialogs, bottom sheets, suggestion sheets, and toolbar overflow popups) via SESL9's
 * {@link SemBlurCompat} with safe reflection fallback to {@code android.view.SemBlurInfo$Builder}
 * -> {@code View.semSetBlurInfo}, paired with Android 12+ {@code window.setBackgroundBlurRadius(56)}
 * + {@code FLAG_BLUR_BEHIND} and a graceful translucent frosted-glass fallback drawable
 * ({@code #CCFCFCFF} Light / {@code #CC18181C} Dark) with a crisp 1dp glass rim.
 */
final class SeslGlassHelper {

    static final int BLUR_MODE_WINDOW = 0;
    static final int BLUR_MODE_CANVAS = 2;

    // Translucent glass overlays when live Samsung SemBlurInfo is active
    private static final int GLASS_PILL_LIGHT_LIVE = 0x6CFCFCFF;
    private static final int GLASS_PILL_DARK_LIVE = 0x6818181C;
    private static final int GLASS_DIALOG_LIGHT_LIVE = 0xB8FCFCFF;
    private static final int GLASS_DIALOG_DARK_LIVE = 0xB818181C;

    // Graceful translucent frosted-glass fallback when live SemBlurInfo is unavailable
    private static final int GLASS_FALLBACK_LIGHT = 0xCCFCFCFF;
    private static final int GLASS_FALLBACK_DARK = 0xCC18181C;

    // Crisp 1dp specular glass rim
    private static final int GLASS_RIM_LIGHT = 0x66FFFFFF;
    private static final int GLASS_RIM_DARK = 0x2EFFFFFF;
    private static final int GLASS_OUTER_HAIRLINE_LIGHT = 0x1A000000;

    private static final int PILL_BLUR_RADIUS_PX = 120;
    private static final int POPUP_BLUR_RADIUS_PX = 110;
    private static final int SURFACE_BLUR_RADIUS_PX = 120;
    private static final int WINDOW_BG_BLUR_RADIUS_PX = 56;
    private static final int WINDOW_BEHIND_BLUR_RADIUS_PX = 28;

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
     * Creates a frosted-glass rounded drawable with zero rectangular 9-patch shadow.
     * In Light mode, includes a delicate outer hairline beneath the 1dp white specular rim
     * so rounded glass pills and cards stay crisp over pure-white One UI cards.
     */
    @NonNull
    static Drawable createGlassDrawable(@NonNull Context ctx, float radiusDp, boolean forPill,
                                        boolean liveBlurActive) {
        boolean dark = SeslDesignHelper.isDarkMode(ctx);
        float radiusPx = SeslDesignHelper.dpF(ctx, radiusDp);
        int strokePx = Math.max(1, SeslDesignHelper.dp(ctx, 1f));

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

        int rimColor = dark ? GLASS_RIM_DARK : GLASS_RIM_LIGHT;

        if (!dark) {
            GradientDrawable outer = new GradientDrawable();
            outer.setShape(GradientDrawable.RECTANGLE);
            outer.setCornerRadius(radiusPx);
            outer.setColor(fillColor);
            outer.setStroke(Math.max(1, Math.round(ctx.getResources().getDisplayMetrics().density * 0.75f)),
                    GLASS_OUTER_HAIRLINE_LIGHT);

            GradientDrawable innerRim = new GradientDrawable();
            innerRim.setShape(GradientDrawable.RECTANGLE);
            innerRim.setCornerRadius(Math.max(0f, radiusPx - strokePx));
            innerRim.setColor(Color.TRANSPARENT);
            innerRim.setStroke(strokePx, rimColor);

            LayerDrawable layer = new LayerDrawable(new Drawable[]{outer, innerRim});
            layer.setLayerInset(1, strokePx, strokePx, strokePx, strokePx);
            return layer;
        }

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(radiusPx);
        bg.setColor(fillColor);
        bg.setStroke(strokePx, rimColor);
        return bg;
    }

    /**
     * Applies genuine One UI 9.5 frosted glass to the floating BottomNavigationView pill
     * with an exact stadium (height/2) outline, live BLUR_MODE_CANVAS Gaussian backdrop blur,
     * soft unclipped elevation, and zero square border.
     */
    static void applyFloatingPillGlass(@Nullable View pillView) {
        if (pillView == null) return;
        final Context ctx = pillView.getContext();
        final boolean dark = SeslDesignHelper.isDarkMode(ctx);

        pillView.setBackgroundTintList(null);
        pillView.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                int w = view.getWidth();
                int h = view.getHeight();
                if (w > 0 && h > 0) {
                    outline.setRoundRect(0, 0, w, h, h / 2f);
                    outline.setAlpha(dark ? 0.50f : 0.38f);
                }
            }
        });
        pillView.setClipToOutline(true);

        // Soft, feather-light elevation (never clipped because parent containers disable clipping)
        pillView.setElevation(SeslDesignHelper.dpF(ctx, dark ? 4f : 6f));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pillView.setOutlineAmbientShadowColor(dark ? 0x24000000 : 0x12000000);
            pillView.setOutlineSpotShadowColor(dark ? 0x38000000 : 0x20000000);
        }

        // Apply live Samsung in-window canvas blur (BLUR_MODE_CANVAS — cornerRadius MUST be null;
        // setClipToOutline + stadium ViewOutlineProvider clips the blur cleanly to the pill!)
        boolean blurApplied = applySemBlur(pillView, BLUR_MODE_CANVAS, PILL_BLUR_RADIUS_PX, 0f, dark);
        pillView.setBackground(createGlassDrawable(ctx, 999f, true, blurApplied));

        pillView.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int newH = b - t;
            int oldH = ob - ot;
            if (newH > 0 && newH != oldH) {
                v.invalidateOutline();
                if (!blurApplied) {
                    boolean retry = applySemBlur(v, BLUR_MODE_CANVAS, PILL_BLUR_RADIUS_PX, 0f, dark);
                    if (retry) {
                        v.setBackground(createGlassDrawable(ctx, 999f, true, true));
                    }
                }
            }
        });
    }

    /**
     * Enhances a SESL9 Toolbar overflow popup window with our translucent One UI 9.5 frosted-glass
     * blur curve (clearer than SESL9's nearly-opaque default Light XS curve) while keeping 26dp
     * rounded corners and zero square border.
     */
    static void enhanceToolbarOverflowPopup(@Nullable Toolbar toolbar) {
        if (toolbar == null) return;
        toolbar.post(() -> {
            try {
                Context ctx = toolbar.getContext();
                boolean dark = SeslDesignHelper.isDarkMode(ctx);
                float radiusPx = SeslDesignHelper.dpF(ctx, 26f);

                Object menuView = invokeFirst(toolbar.getClass(), toolbar,
                        new String[]{"seslGetMenuView"}, new Class<?>[]{}, new Object[]{});
                if (menuView == null) return;

                Object presenter = invokeFirst(menuView.getClass(), menuView,
                        new String[]{"seslGetActionMenuPresenter"}, new Class<?>[]{}, new Object[]{});
                if (presenter == null) return;

                Object overflowHelper = invokeFirst(presenter.getClass(), presenter,
                        new String[]{"seslGetOverflowPopup"}, new Class<?>[]{}, new Object[]{});
                if (overflowHelper == null) return;

                Object popupObj = invokeFirst(overflowHelper.getClass(), overflowHelper,
                        new String[]{"seslGetPopupWindow"}, new Class<?>[]{}, new Object[]{});
                if (!(popupObj instanceof PopupWindow)) return;

                Object bgViewObj = invokeFirst(popupObj.getClass(), popupObj,
                        new String[]{"seslGetBackgroundView"}, new Class<?>[]{}, new Object[]{});
                View target = (bgViewObj instanceof View) ? (View) bgViewObj : ((PopupWindow) popupObj).getContentView();
                if (target != null) {
                    applySemBlur(target, BLUR_MODE_WINDOW, POPUP_BLUR_RADIUS_PX, radiusPx, dark);
                }
            } catch (Throwable ignored) {}
        });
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
        target.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                int w = view.getWidth();
                int h = view.getHeight();
                if (w > 0 && h > 0) {
                    outline.setRoundRect(0, 0, w, h, radiusPx);
                }
            }
        });
        target.setClipToOutline(true);

        int mode = windowMode ? BLUR_MODE_WINDOW : BLUR_MODE_CANVAS;
        boolean blurApplied = applySemBlur(target, mode, SURFACE_BLUR_RADIUS_PX,
                windowMode ? radiusPx : 0f, dark);
        target.setBackground(createGlassDrawable(ctx, radiusDp, false, blurApplied));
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
            lp.dimAmount = dark ? 0.46f : 0.30f;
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

        applyDialogWindowBlur(window, ctx);

        View panel = dialog.findViewById(androidx.appcompat.R.id.parentPanel);
        if (panel == null) {
            View content = dialog.findViewById(android.R.id.content);
            if (content instanceof ViewGroup && ((ViewGroup) content).getChildCount() > 0) {
                panel = ((ViewGroup) content).getChildAt(0);
            }
        }
        if (panel != null) {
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
            applyFrostedGlassSurface(panel, 26f, true);
            panel.setElevation(SeslDesignHelper.dpF(ctx, 8f));
        }
    }

    /**
     * Styles a BottomSheetDialog with transparent outer window, Android 12+ blur-behind, and
     * a crisp 26dp frosted-glass sheet surface.
     */
    static void styleBottomSheet(@Nullable BottomSheetDialog dialog) {
        if (dialog == null) return;
        Context ctx = dialog.getContext();
        applyDialogWindowBlur(dialog.getWindow(), ctx);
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

        // 1. Primary path on Samsung One UI 7+/8.5+/9.5 (SDK 35+): SESL9 SemBlurCompat with crisp glass curve
        if (Build.VERSION.SDK_INT >= 35) {
            try {
                SemBlurCompat.CurveParameter curve = dark
                        ? new SemBlurCompat.CurveParameter(radiusPx, 0.50f, -10.0f, 0.0f, 240.0f, 16.0f, 148.0f)
                        : new SemBlurCompat.CurveParameter(radiusPx, 0.55f, 12.0f, 10.0f, 240.0f, 126.0f, 248.0f);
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
                            new Object[]{0.50f, -10.0f, 0.0f, 240.0f, 16.0f, 148.0f});
                } else {
                    invokeFirst(builderClass, builder,
                            new String[]{"setColorCurve", "hidden_setColorCurve"},
                            new Class<?>[]{float.class, float.class, float.class, float.class, float.class, float.class},
                            new Object[]{0.55f, 12.0f, 10.0f, 240.0f, 126.0f, 248.0f});
                }
            } else if (blurMode == BLUR_MODE_WINDOW) {
                int tint = dark ? 0x6618181C : 0x66FCFCFF;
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
