package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.provider.Settings;
import android.os.SystemClock;
import android.view.View;

/**
 * Flagship Samsung One UI 9.5 HD linear-motor haptics engine (API 30-37).
 * Uses hardware VibrationEffect primitives (PRIMITIVE_CLICK / PRIMITIVE_TICK / PRIMITIVE_QUICK_RISE)
 * with VibrationAttributes.USAGE_TOUCH (API 33+) and clean predefined + View.performHapticFeedback fallbacks.
 * Controlled by the in-app Haptic feedback toggle (Config.K_HAPTICS, default ON).
 */
final class OneUiHaptics {
    private OneUiHaptics() {}

    enum Effect {
        TAP,
        TICK,
        TOGGLE_ON,
        TOGGLE_OFF,
        CONFIRM,
        REJECT,
        AI_PULSE
    }

    // Standard Android VibrationEffect.Composition primitive IDs (API 30+)
    static final int PRIM_CLICK = 1;      // PRIMITIVE_CLICK
    static final int PRIM_QUICK_RISE = 4; // PRIMITIVE_QUICK_RISE
    static final int PRIM_TICK = 7;       // PRIMITIVE_TICK

    // Standard Android HapticFeedbackConstants values (pure-Java safe for JVM tests)
    static final int HF_KEYBOARD_TAP = 3;
    static final int HF_CLOCK_TICK = 4;
    static final int HF_CONFIRM = 16;
    static final int HF_REJECT = 17;
    static final int HF_TOGGLE_ON = 21;   // API 34+
    static final int HF_TOGGLE_OFF = 22;  // API 34+

    private static volatile Boolean cachedEnabled;
    private static long lastFeedbackMs = -1;

    // A row and its switch can both receive the same gesture. Keep real outcomes distinct.
    static boolean allowFeedback(Effect effect, long elapsed) {
        return elapsed < 0 || elapsed >= (effect == Effect.TICK ? 48 : 32)
                || effect == Effect.CONFIRM || effect == Effect.REJECT || effect == Effect.AI_PULSE;
    }

    static void setEnabledCache(boolean enabled) {
        cachedEnabled = Boolean.valueOf(enabled);
    }

    @SuppressWarnings("deprecation")
    static boolean isEnabled(Context ctx) {
        Boolean cached = cachedEnabled;
        if (cached != null) return cached.booleanValue();
        if (ctx == null) return Config.D_HAPTICS;
        try {
            SharedPreferences p;
            try {
                p = ctx.getSharedPreferences(Config.PREFS, Context.MODE_WORLD_READABLE);
            } catch (SecurityException e) {
                p = ctx.getSharedPreferences(Config.PREFS, Context.MODE_PRIVATE);
            }
            boolean val = p.getBoolean(Config.K_HAPTICS, Config.D_HAPTICS);
            cachedEnabled = Boolean.valueOf(val);
            return val;
        } catch (Throwable ignored) {
            return Config.D_HAPTICS;
        }
    }

    /** Pure-Java semantic HapticFeedbackConstants mapping for fallback playback (API 30-37). */
    static int fallbackHapticConstant(Effect effect, int sdkInt) {
        if (effect == null) return HF_KEYBOARD_TAP;
        switch (effect) {
            case TAP:
                return HF_KEYBOARD_TAP;
            case TICK:
                return HF_CLOCK_TICK;
            case TOGGLE_ON:
                return sdkInt >= 34 ? HF_TOGGLE_ON : HF_KEYBOARD_TAP;
            case TOGGLE_OFF:
                return sdkInt >= 34 ? HF_TOGGLE_OFF : HF_CLOCK_TICK;
            case CONFIRM:
            case AI_PULSE:
                return HF_CONFIRM;
            case REJECT:
                return HF_REJECT;
            default:
                return HF_KEYBOARD_TAP;
        }
    }

    /**
     * Pure-Java HD primitive composition sequence: repeating triples [primitiveId, scalePercent (1..100), delayMs].
     * Uses only API 30+ primitive IDs so every Android 11-17 flagship linear motor can play them cleanly.
     */
    static int[] primitiveSequenceFor(Effect effect) {
        if (effect == null) return new int[]{PRIM_CLICK, 65, 0};
        switch (effect) {
            case TAP:
                return new int[]{PRIM_CLICK, 65, 0};
            case TICK:
                return new int[]{PRIM_TICK, 55, 0};
            case TOGGLE_ON:
                return new int[]{PRIM_TICK, 45, 0, PRIM_CLICK, 80, 18};
            case TOGGLE_OFF:
                return new int[]{PRIM_TICK, 60, 0};
            case CONFIRM:
                return new int[]{PRIM_CLICK, 65, 0, PRIM_CLICK, 95, 55};
            case REJECT:
                return new int[]{PRIM_CLICK, 85, 0, PRIM_CLICK, 85, 45};
            case AI_PULSE:
                return new int[]{PRIM_TICK, 45, 0, PRIM_CLICK, 68, 38, PRIM_QUICK_RISE, 85, 48};
            default:
                return new int[]{PRIM_CLICK, 65, 0};
        }
    }

    /** Plays a tactile cue if in-app haptics are enabled. */
    static void play(View view, Effect effect) {
        if (view == null || effect == null) return;
        Context ctx = view.getContext();
        if (!isEnabled(ctx)) return;
        playInternal(ctx, view, effect);
    }

    /** Plays a tactile cue using Context only if in-app haptics are enabled. */
    static void play(Context ctx, Effect effect) {
        if (ctx == null || effect == null) return;
        if (!isEnabled(ctx)) return;
        playInternal(ctx, null, effect);
    }

    /** Always plays a tactile cue (used for the Test haptics preview). */
    static void playForce(View view, Effect effect) {
        if (view == null || effect == null) return;
        playInternal(view.getContext(), view, effect);
    }

    /** Plays a 4-step tactile showcase (Tap -> Toggle On -> Galaxy AI Pulse -> Confirm). */
    static void playShowcase(final View view) {
        if (view == null) return;
        playForce(view, Effect.TAP);
        view.postDelayed(() -> {
            if (view.isAttachedToWindow()) playForce(view, Effect.TOGGLE_ON);
        }, 240L);
        view.postDelayed(() -> {
            if (view.isAttachedToWindow()) playForce(view, Effect.AI_PULSE);
        }, 500L);
        view.postDelayed(() -> {
            if (view.isAttachedToWindow()) playForce(view, Effect.CONFIRM);
        }, 820L);
    }

    @SuppressWarnings("deprecation")
    private static Vibrator resolveVibrator(Context ctx) {
        if (ctx == null) return null;
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                VibratorManager vm = (VibratorManager) ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                if (vm != null) return vm.getDefaultVibrator();
            }
            return (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static VibrationEffect buildVibrationEffect(Vibrator vib, Effect effect) {
        try {
            int[] seq = primitiveSequenceFor(effect);
            int count = seq.length / 3;
            int[] ids = new int[count];
            for (int i = 0; i < count; i++) {
                ids[i] = seq[i * 3];
            }
            if (vib.areAllPrimitivesSupported(ids)) {
                VibrationEffect.Composition comp = VibrationEffect.startComposition();
                for (int i = 0; i < count; i++) {
                    int id = seq[i * 3];
                    float scale = Math.max(0.05f, Math.min(1.0f, seq[i * 3 + 1] / 100f));
                    int delay = Math.max(0, seq[i * 3 + 2]);
                    comp.addPrimitive(id, scale, delay);
                }
                return comp.compose();
            }
        } catch (Throwable ignored) {}

        try {
            switch (effect) {
                case TAP:
                case TOGGLE_ON:
                    return VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK);
                case TICK:
                case TOGGLE_OFF:
                    return VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK);
                case CONFIRM:
                case AI_PULSE:
                    return VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK);
                case REJECT:
                    return VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK);
                default:
                    return VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK);
            }
        } catch (Throwable ignored) {
            return null;
        }
    }

    @SuppressWarnings("deprecation")
    private static void playInternal(Context ctx, View view, Effect effect) {
        if (view != null && (!view.isHapticFeedbackEnabled() || !view.isAttachedToWindow()
                || !view.isShown() || view.getWindowVisibility() != View.VISIBLE)) return;
        long now = SystemClock.uptimeMillis();
        if (!allowFeedback(effect, lastFeedbackMs < 0 ? -1 : now - lastFeedbackMs)) return;
        lastFeedbackMs = now;
        // Let the device apply its own touch strength and system preferences for everyday controls.
        if (view != null && (effect == Effect.TAP || effect == Effect.TICK
                || effect == Effect.TOGGLE_ON || effect == Effect.TOGGLE_OFF)) {
            view.performHapticFeedback(fallbackHapticConstant(effect, Build.VERSION.SDK_INT));
            return;
        }
        try {
            if (Settings.System.getInt(ctx.getContentResolver(),
                    Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0) return;
            Vibrator vib = resolveVibrator(ctx);
            if (vib != null && vib.hasVibrator()) {
                VibrationEffect ve = buildVibrationEffect(vib, effect);
                if (ve != null) {
                    if (Build.VERSION.SDK_INT >= 33) {
                        VibrationAttributes attrs = new VibrationAttributes.Builder()
                                .setUsage(VibrationAttributes.USAGE_TOUCH)
                                .build();
                        vib.vibrate(ve, attrs);
                    } else {
                        AudioAttributes attrs = new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build();
                        vib.vibrate(ve, attrs);
                    }
                    return;
                }
            }
        } catch (Throwable ignored) {}

        if (view != null) {
            try {
                view.performHapticFeedback(fallbackHapticConstant(effect, Build.VERSION.SDK_INT));
            } catch (Throwable ignored) {}
        }
    }
}
