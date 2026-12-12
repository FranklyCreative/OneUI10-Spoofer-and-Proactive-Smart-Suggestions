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

/**
 * ScreenRig 2.0.0-aligned SESL9 visual token & drawable helper.
 * Resolves live Android 12+ Samsung One UI Color Palette accent (system_accent1_600 / 200)
 * with luminance-aware text contrast, 26dp One UI Focus Blocks, 999dp stadium pills,
 * and properly tinted official Samsung One UI icons (ic_oui_*).
 */
final class SeslDesignHelper {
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

    static int accentOnPrimaryColor(int accent) {
        return ColorUtils.calculateLuminance(accent) > 0.55 ? Color.BLACK : Color.WHITE;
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
        int accent = accentColor(ctx);
        view.setBackground(pillDrawable(ctx, accent, null, 999f));
        if (view instanceof TextView) {
            ((TextView) view).setTextColor(accentOnPrimaryColor(accent));
        }
    }

    static void applySecondaryPill(View view) {
        Context ctx = view.getContext();
        int fill = ContextCompat.getColor(ctx, R.color.oneui_pill);
        view.setBackground(pillDrawable(ctx, fill, null, 999f));
        if (view instanceof TextView) {
            ((TextView) view).setTextColor(ContextCompat.getColor(ctx, R.color.oneui_text_primary));
        }
    }

    static void applyDangerPill(View view) {
        Context ctx = view.getContext();
        int fill = ContextCompat.getColor(ctx, R.color.oneui_error);
        view.setBackground(pillDrawable(ctx, fill, null, 999f));
        if (view instanceof TextView) {
            ((TextView) view).setTextColor(Color.WHITE);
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
