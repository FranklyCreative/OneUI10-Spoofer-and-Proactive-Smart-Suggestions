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

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.drawable.DrawableCompat;

/**
 * ScreenRig 2.0.0-aligned SESL9 visual helper for Wave 2B companion activities.
 * Provides Android 12+ dynamic Samsung Color Palette accents, luminance-safe stadium pill buttons,
 * and DayNight-tinted official Samsung One UI (@drawable/ic_oui_*) icons.
 */
final class SubUiStyle {
    private SubUiStyle() {}

    static boolean isDarkMode(Context ctx) {
        return (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    static int dp(Context ctx, float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }

    static float dpF(Context ctx, float v) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics());
    }

    static int accentColor(Context ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                return ContextCompat.getColor(ctx,
                        isDarkMode(ctx)
                                ? android.R.color.system_accent1_200
                                : android.R.color.system_accent1_600);
            } catch (Throwable ignored) {}
        }
        return ContextCompat.getColor(ctx, R.color.oneui_primary);
    }

    static int accentOnPrimaryColor(int accent) {
        return ColorUtils.calculateLuminance(accent) > 0.55 ? Color.BLACK : Color.WHITE;
    }

    static Drawable stadiumPillDrawable(Context ctx, int fillColor) {
        GradientDrawable content = new GradientDrawable();
        content.setShape(GradientDrawable.RECTANGLE);
        content.setCornerRadius(dpF(ctx, 999f));
        content.setColor(fillColor);
        int textCol = ContextCompat.getColor(ctx, R.color.oneui_text_primary);
        ColorStateList ripple = ColorStateList.valueOf(
                ColorUtils.setAlphaComponent(textCol, isDarkMode(ctx) ? 38 : 24));
        return new RippleDrawable(ripple, content, null);
    }

    static void applyPrimaryPill(View view) {
        if (view == null) return;
        Context ctx = view.getContext();
        int accent = accentColor(ctx);
        view.setBackground(stadiumPillDrawable(ctx, accent));
        if (view instanceof TextView) {
            ((TextView) view).setTextColor(accentOnPrimaryColor(accent));
        }
    }

    static void applyTonalPill(View view) {
        if (view == null) return;
        Context ctx = view.getContext();
        int fill = ContextCompat.getColor(ctx, R.color.oneui_pill);
        view.setBackground(stadiumPillDrawable(ctx, fill));
        if (view instanceof TextView) {
            ((TextView) view).setTextColor(ContextCompat.getColor(ctx, R.color.oneui_text_primary));
        }
    }

    static Drawable tintedOuiIcon(Context ctx, int drawableRes, int colorRes) {
        Drawable d = ContextCompat.getDrawable(ctx, drawableRes);
        if (d == null) return null;
        Drawable wrapped = DrawableCompat.wrap(d.mutate());
        DrawableCompat.setTint(wrapped, ContextCompat.getColor(ctx, colorRes));
        return wrapped;
    }
}
