package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.drawable.DrawableCompat;

import java.util.Locale;

/**
 * One UI 9.5 (SESL9) visual token, WCAG contrast, and drawable helper.
 * Resolves live Android 12+ Samsung Color Palette accents with genuine WCAG 4.5:1 contrast
 * selection against the final composited opaque surface, 26dp Focus Blocks, stadium pills,
 * friendly Galaxy model labels, and properly tinted official Samsung One UI icons (ic_oui_*).
 */
final class SeslDesignHelper {
    static final double MIN_NORMAL_TEXT_CONTRAST = 4.5;

    private SeslDesignHelper() {}

    static boolean isDarkMode(Context ctx) {
        int uiMode = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return uiMode == Configuration.UI_MODE_NIGHT_YES;
    }

    static int dp(Context ctx, float value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, ctx.getResources().getDisplayMetrics()));
    }

    static float dpF(Context ctx, float value) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, ctx.getResources().getDisplayMetrics());
    }

    static int accentColor(Context ctx) {
        boolean dark = isDarkMode(ctx);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                return ContextCompat.getColor(ctx,
                        dark ? android.R.color.system_accent1_200 : android.R.color.system_accent1_600);
            } catch (Throwable ignored) {}
        }
        return ContextCompat.getColor(ctx, R.color.oneui_primary);
    }

    /**
     * Pure-Java WCAG relative luminance (sRGB IEC 61966-2-1) for JVM unit tests and runtime parity.
     */
    static double relativeLuminance(int argb) {
        double r = linearizeChannel(((argb >> 16) & 0xFF) / 255.0);
        double g = linearizeChannel(((argb >> 8) & 0xFF) / 255.0);
        double b = linearizeChannel((argb & 0xFF) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double linearizeChannel(double c) {
        return c <= 0.03928 ? (c / 12.92) : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    /** Pure-Java Porter-Duff SRC_OVER composite of fg over opaque bg. */
    static int compositeOverOpaque(int fg, int opaqueBg) {
        int a = (fg >>> 24) & 0xFF;
        if (a == 255) return fg | 0xFF000000;
        if (a == 0) return opaqueBg | 0xFF000000;
        float alpha = a / 255f;
        float inv = 1f - alpha;
        int r = Math.round(((fg >> 16) & 0xFF) * alpha + ((opaqueBg >> 16) & 0xFF) * inv);
        int g = Math.round(((fg >> 8) & 0xFF) * alpha + ((opaqueBg >> 8) & 0xFF) * inv);
        int b = Math.round((fg & 0xFF) * alpha + (opaqueBg & 0xFF) * inv);
        return 0xFF000000 | (clampByte(r) << 16) | (clampByte(g) << 8) | clampByte(b);
    }

    private static int clampByte(int v) {
        return Math.max(0, Math.min(255, v));
    }

    /** Pure-Java WCAG 2.1 contrast ratio between foreground and opaque background. */
    static double contrastRatio(int foreground, int background) {
        int opaqueBg = background | 0xFF000000;
        int opaqueFg = compositeOverOpaque(foreground, opaqueBg);
        double l1 = relativeLuminance(opaqueFg);
        double l2 = relativeLuminance(opaqueBg);
        double hi = Math.max(l1, l2);
        double lo = Math.min(l1, l2);
        return (hi + 0.05) / (lo + 0.05);
    }

    /**
     * Selects black or white foreground text using actual calculated contrast against the
     * final composited opaque background (never a coarse luminance heuristic).
     */
    static int accessibleOnColor(int fillColor, int underlyingSurface) {
        int opaqueFill = compositeOverOpaque(fillColor, underlyingSurface | 0xFF000000);
        double whiteContrast;
        double blackContrast;
        try {
            int composited = ColorUtils.compositeColors(fillColor, underlyingSurface | 0xFF000000);
            whiteContrast = ColorUtils.calculateContrast(Color.WHITE, composited);
            blackContrast = ColorUtils.calculateContrast(Color.BLACK, composited);
        } catch (Throwable ignored) {
            whiteContrast = contrastRatio(0xFFFFFFFF, opaqueFill);
            blackContrast = contrastRatio(0xFF000000, opaqueFill);
        }
        return whiteContrast >= blackContrast ? 0xFFFFFFFF : 0xFF000000;
    }

    static int accentOnPrimaryColor(int accent) {
        return accessibleOnColor(accent, 0xFF000000);
    }

    static int accentOnPrimaryColor(Context ctx, int accent) {
        int surface = ContextCompat.getColor(ctx, R.color.oneui_surface);
        return accessibleOnColor(accent, surface);
    }

    /**
     * Ensures an accent or tinted text color reaches at least 4.5:1 contrast over the given surface,
     * falling back to primary text color when a user's dynamic palette accent is too low-contrast.
     */
    static int ensureReadableTextColor(int candidate, int opaqueSurface, int fallbackText) {
        int opaqueBg = opaqueSurface | 0xFF000000;
        double ratio;
        try {
            int fg = ColorUtils.compositeColors(candidate, opaqueBg);
            ratio = ColorUtils.calculateContrast(fg, opaqueBg);
        } catch (Throwable ignored) {
            ratio = contrastRatio(candidate, opaqueBg);
        }
        return ratio >= MIN_NORMAL_TEXT_CONTRAST ? candidate : fallbackText;
    }

    /** Subtle accent-tinted container fill for contextual banners and floating restart bar. */
    static int tintedAccentContainer(Context ctx) {
        int accent = accentColor(ctx);
        int base = ContextCompat.getColor(ctx, R.color.oneui_surface);
        int overlay = ColorUtils.setAlphaComponent(accent, isDarkMode(ctx) ? 48 : 30);
        return ColorUtils.compositeColors(overlay, base);
    }

    /**
     * Resolves a privacy-safe friendly Samsung model label without reading user-assigned
     * personal device names. Falls back cleanly to raw model string when unknown.
     */
    static String friendlyDeviceName(@Nullable String marketName, @Nullable String model) {
        if (marketName != null) {
            String trimmed = marketName.trim();
            if (!trimmed.isEmpty() && !trimmed.equalsIgnoreCase("unknown")) {
                return trimmed;
            }
        }
        if (model == null || model.trim().isEmpty()) {
            return "Galaxy device";
        }
        String m = model.trim().toUpperCase(Locale.US);
        if (m.startsWith("SM-S958")) return "Galaxy S27 Ultra";
        if (m.startsWith("SM-S956")) return "Galaxy S27+";
        if (m.startsWith("SM-S951")) return "Galaxy S27";
        if (m.startsWith("SM-S948")) return "Galaxy S26 Ultra";
        if (m.startsWith("SM-S946")) return "Galaxy S26+";
        if (m.startsWith("SM-S941")) return "Galaxy S26";
        if (m.startsWith("SM-S938")) return "Galaxy S25 Ultra";
        if (m.startsWith("SM-S937")) return "Galaxy S25 Edge";
        if (m.startsWith("SM-S936")) return "Galaxy S25+";
        if (m.startsWith("SM-S931")) return "Galaxy S25";
        if (m.startsWith("SM-S928")) return "Galaxy S24 Ultra";
        if (m.startsWith("SM-S926")) return "Galaxy S24+";
        if (m.startsWith("SM-S921")) return "Galaxy S24";
        if (m.startsWith("SM-S918")) return "Galaxy S23 Ultra";
        if (m.startsWith("SM-S916")) return "Galaxy S23+";
        if (m.startsWith("SM-S911")) return "Galaxy S23";
        if (m.startsWith("SM-S908")) return "Galaxy S22 Ultra";
        if (m.startsWith("SM-F966")) return "Galaxy Z Fold7";
        if (m.startsWith("SM-F956")) return "Galaxy Z Fold6";
        if (m.startsWith("SM-F946")) return "Galaxy Z Fold5";
        if (m.startsWith("SM-F766")) return "Galaxy Z Flip7";
        if (m.startsWith("SM-F741")) return "Galaxy Z Flip6";
        if (m.startsWith("SM-F731")) return "Galaxy Z Flip5";
        if (m.startsWith("SM-A566")) return "Galaxy A56";
        if (m.startsWith("SM-A556")) return "Galaxy A55";
        if (m.startsWith("SM-A546")) return "Galaxy A54";
        if (m.startsWith("SM-A366")) return "Galaxy A36";
        if (m.startsWith("SM-A356")) return "Galaxy A35";
        return model.trim();
    }

    static String friendlyCurrentDeviceName() {
        String prop = readSystemProp("ro.config.marketing_name");
        if (prop.isEmpty()) prop = readSystemProp("ro.product.marketname");
        if (prop.isEmpty()) prop = readSystemProp("ro.product.vendor.marketname");
        return friendlyDeviceName(prop, Build.MODEL);
    }

    private static String readSystemProp(String key) {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            Object val = sp.getMethod("get", String.class, String.class).invoke(null, key, "");
            return val == null ? "" : val.toString().trim();
        } catch (Throwable ignored) {
            return "";
        }
    }

    static Drawable focusBlockDrawable(Context ctx, int fillColor, float radiusDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dpF(ctx, radiusDp));
        bg.setColor(fillColor);
        return bg;
    }

    static void applyFocusBlock(View view) {
        applyFocusBlock(view, ContextCompat.getColor(view.getContext(), R.color.oneui_surface), 26f);
    }

    static void applyFocusBlock(View view, int fillColor, float radiusDp) {
        view.setBackground(focusBlockDrawable(view.getContext(), fillColor, radiusDp));
    }

    static Drawable pillDrawable(Context ctx, int fillColor, @Nullable Integer strokeColor, float radiusDp) {
        GradientDrawable content = new GradientDrawable();
        content.setShape(GradientDrawable.RECTANGLE);
        content.setCornerRadius(dpF(ctx, radiusDp));
        content.setColor(fillColor);
        if (strokeColor != null) {
            content.setStroke(Math.max(1, dp(ctx, 1f)), strokeColor);
        }
        int primaryText = ContextCompat.getColor(ctx, R.color.oneui_text_primary);
        ColorStateList ripple = ColorStateList.valueOf(
                ColorUtils.setAlphaComponent(primaryText, isDarkMode(ctx) ? 38 : 24));
        return new RippleDrawable(ripple, content, null);
    }

    static void applyPrimaryPill(View view) {
        Context ctx = view.getContext();
        int accent = ContextCompat.getColor(ctx, R.color.studio_primary_action);
        view.setBackgroundTintList(null);
        view.setBackground(pillDrawable(ctx, accent, null, 999f));
        if (view instanceof TextView) {
            ((TextView) view).setTextColor(accentOnPrimaryColor(ctx, accent));
        }
    }

    static void applySecondaryPill(View view) {
        Context ctx = view.getContext();
        int fill = ContextCompat.getColor(ctx, R.color.oneui_pill);
        view.setBackgroundTintList(null);
        view.setBackground(pillDrawable(ctx, fill, null, 999f));
        if (view instanceof TextView) {
            ((TextView) view).setTextColor(ContextCompat.getColor(ctx, R.color.oneui_text_primary));
        }
    }

    static void applyDangerPill(View view) {
        Context ctx = view.getContext();
        int fill = ContextCompat.getColor(ctx, R.color.oneui_error);
        view.setBackgroundTintList(null);
        view.setBackground(pillDrawable(ctx, fill, null, 999f));
        if (view instanceof TextView) {
            ((TextView) view).setTextColor(accessibleOnColor(fill,
                    ContextCompat.getColor(ctx, R.color.oneui_surface)));
        }
    }

    @Nullable
    static Drawable tintedIcon(Context ctx, @DrawableRes int iconRes, @ColorRes int tintColorRes) {
        return tintedIconColor(ctx, iconRes, ContextCompat.getColor(ctx, tintColorRes));
    }

    @Nullable
    static Drawable tintedIconColor(Context ctx, @DrawableRes int iconRes, int tintColor) {
        Drawable d = ContextCompat.getDrawable(ctx, iconRes);
        if (d == null) return null;
        Drawable wrapped = DrawableCompat.wrap(d.mutate());
        DrawableCompat.setTint(wrapped, tintColor);
        return wrapped;
    }
}
