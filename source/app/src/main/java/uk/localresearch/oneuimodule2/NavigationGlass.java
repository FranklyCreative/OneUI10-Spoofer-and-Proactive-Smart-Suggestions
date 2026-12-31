package uk.localresearch.oneuimodule2;

import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;

import androidx.core.view.SemBlurCompat;
import androidx.reflect.provider.SeslSettingsReflector;

/** Keep text on a stable tonal range, with a clearer lens for the separate round action. */
final class NavigationGlass {
    private NavigationGlass() {}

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

    /** With no working Samsung canvas blur, keep a single opaque, borderless fill. */
    static GradientDrawable surface(boolean dark, boolean live, boolean action) {
        GradientDrawable pill = new GradientDrawable();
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
