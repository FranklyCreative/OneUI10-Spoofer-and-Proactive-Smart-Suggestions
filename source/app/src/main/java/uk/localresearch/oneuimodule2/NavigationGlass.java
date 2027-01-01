package uk.localresearch.oneuimodule2;

import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.TextView;

import androidx.core.view.SemBlurCompat;
import androidx.reflect.provider.SeslSettingsReflector;

/** Keep text on a stable tonal range, with a clearer lens for the separate round action. */
final class NavigationGlass {
    private NavigationGlass() {}

    private static final ViewOutlineProvider FLOATING_OUTLINE = new ViewOutlineProvider() {
        @Override public void getOutline(View view, Outline outline) {
            int w = view.getWidth(), h = view.getHeight();
            if (w <= 0 || h <= 0) {
                outline.setEmpty();
                return;
            }
            // Full coverage cuts the shadow out of the glass, including the round action.
            outline.setRoundRect(0, 0, w, h, Math.min(w, h) / 2f);
            outline.setAlpha(1f);
        }
    };

    /** Elevate each control independently so its shadow follows the sliding row. */
    static void raise(View view) {
        view.setOutlineProvider(FLOATING_OUTLINE);
        view.setElevation(view.getResources().getDimension(
                com.google.android.material.R.dimen.sesl_bottom_navigation_floating_elevation));
        view.setClipToOutline(true);
    }

    static boolean frost(View target, boolean dark, boolean action) {
        if (Build.VERSION.SDK_INT < 35 || !target.isHardwareAccelerated()) return false;
        try {
            android.content.ContentResolver settings = target.getContext().getContentResolver();
            String key = SeslSettingsReflector.SeslSystemReflector.getField_SEM_ACCESSIBILITY_REDUCE_TRANSPARENCY();
            if ((key != null && Settings.System.getInt(settings, key, 0) == 1)
                    || Settings.System.getString(settings, "current_sec_active_themepackage") != null) return false;
            // Samsung applies the tone curve to the pixels behind the control, never its icons.
            int radius = action ? 200 : 240;
            float saturation = action ? .5f : .4f;
            SemBlurCompat.CurveParameter tone = dark
                    ? new SemBlurCompat.CurveParameter(radius, saturation, -15f, 0f, 255f,
                            action ? 20f : 30f, action ? 140f : 110f)
                    : new SemBlurCompat.CurveParameter(radius, saturation, action ? 15f : 20f,
                            15f, 255f, action ? 130f : 175f, 250f);
            return SemBlurCompat.setBlurEffectPreset(target, SemBlurCompat.BLUR_MODE_CANVAS,
                    tone, null, null, SemBlurCompat.CANVAS_BLUR_USE_TYPE_DYNAMIC);
        } catch (RuntimeException | LinkageError unsupported) {
            return false;
        }
    }

    /** The top of the glass catches light even when the shadow falls on a black page. */
    private static final class LitPill extends GradientDrawable {
        private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int highlight;

        LitPill(Resources resources, boolean dark) {
            highlight = dark ? 0x1affffff : 0xb3ffffff;
            edge.setStyle(Paint.Style.STROKE);
            edge.setStrokeWidth(resources.getDisplayMetrics().density);
        }

        @Override protected void onBoundsChange(Rect bounds) {
            super.onBoundsChange(bounds);
            if (bounds.isEmpty()) return;
            edge.setShader(new LinearGradient(0, bounds.top, 0, bounds.top + .75f * bounds.height(),
                    highlight, 0x00ffffff, Shader.TileMode.CLAMP));
        }

        @Override public void draw(Canvas canvas) {
            super.draw(canvas);
            Rect b = getBounds();
            float half = edge.getStrokeWidth() * .5f;
            float radius = Math.min(b.width(), b.height()) * .5f - half;
            if (radius <= 0) return;
            edge.setAlpha(getAlpha());
            canvas.drawRoundRect(b.left + half, b.top + half, b.right - half, b.bottom - half,
                    radius, radius, edge);
        }
    }

    /** Reduced transparency and unsupported devices retain one solid, borderless fill. */
    static GradientDrawable surface(Resources resources, boolean dark, boolean live, boolean action) {
        GradientDrawable pill = live ? new LitPill(resources, dark) : new GradientDrawable();
        pill.setCornerRadius(10000f);
        int solid = dark ? 0xff1b1b20 : 0xffffffff;
        int tint = dark ? 0xff19191c : 0xfffcfcfe;
        // The older Samsung blur path lacks the tone curve. Preserve its stronger tint.
        int alpha = Build.VERSION.SDK_INT < 35 ? 245 : (action ? 164 : 184);
        pill.setColor(live ? (tint & 0x00ffffff) | (alpha << 24) : solid);
        return pill;
    }

    static void spaceMessage(TextView message) {
        if (message == null) return;
        // A minimum, so enlarged fonts and scripts with taller glyphs retain their native metrics.
        int floor = Math.round(21 * message.getResources().getDisplayMetrics().density);
        if (message.getLineHeight() < floor) message.setLineHeight(floor);
    }
}
