package uk.localresearch.oneuimodule2;

import java.util.regex.Pattern;

/**
 * Pure-Java helpers for the opt-in Now Bar and Headline pill AGSL glow.
 * No Android types, so JVM tests can check composable stripping, crisp blur tuning,
 * zero-radius Pass 2 bypass, pill uniforms, dt phase integration, and pause gating.
 */
final class NowBarGlowMath {
    private NowBarGlowMath() {}

    static final int NOW_BAR_ROOT_ID = 0x7e0a0943;
    static final String NOW_BAR_ROOT_TAG = "now_bar_rootview";
    static final String OVERLAY_TAG = "nowbar_agsl_glow_overlay";
    static final String HEADLINE_OVERLAY_TAG = "headline_agsl_glow_overlay";

    static final float PAD_DP = 24f;
    static final float HEADLINE_INSET_DP = 2.0f;
    static final float THICKNESS = 0.045f;
    static final float HEADLINE_THICKNESS = 0.085f;
    static final float SAMSUNG_BLUR_SCALE = 500f;
    /** Crisp Pass 2 9x9 Gaussian blur uniform radius from Samsung Music 16.2.47.3 JSONs. */
    static final float PASS2_UNIFORM_RADIUS = 0.015f;
    static final float PASS2_RADIUS = PASS2_UNIFORM_RADIUS;
    static final float MIN_BLUR_PX = 0.5f;
    /** Caps Lock Screen Now Bar blur well below Samsung's 0.09*500=45px washed-out blob. */
    static final float MAX_NOW_BAR_BLUR_PX = 16f;
    /** Tighter crisp halo cap for compact status-bar Headline pills inside matchParentSize(). */
    static final float MAX_HEADLINE_BLUR_PX = 8f;
    static final float MAX_FRAME_DT_SEC = 0.25f;
    static final int TARGET_FPS = 60;
    static final long MIN_FRAME_NS = 1_000_000_000L / TARGET_FPS;
    static final int MIN_SHADER_SDK = 33;

    private static final Pattern COMPOSABLE_DECL_RE =
            Pattern.compile("uniform\\s+shader\\s+composable\\s*;");
    private static final Pattern COMPOSABLE_ANY_RE =
            Pattern.compile("\\buniform\\s+shader\\s+composable\\b");

    enum HeadlineEffectMode {
        KEEP_EXISTING,
        MUSIC_AGSL,
        GOOGLE_ENERGY,
        NONE
    }

    static boolean shaderSupported(int sdkInt) {
        return sdkInt >= MIN_SHADER_SDK;
    }

    /** Paint.setShader cannot bind {@code uniform shader composable}; strip the unused declaration. */
    static String stripComposableUniform(String agsl) {
        if (agsl == null || agsl.isEmpty()) return "";
        return COMPOSABLE_DECL_RE.matcher(agsl).replaceAll("");
    }

    static boolean hasComposableUniform(String agsl) {
        return agsl != null && COMPOSABLE_ANY_RE.matcher(agsl).find();
    }

    static float overlayWidth(float pillW, float padPx) {
        return Math.max(0f, pillW) + 2f * Math.max(0f, padPx);
    }

    static float overlayHeight(float pillH, float padPx) {
        return Math.max(0f, pillH) + 2f * Math.max(0f, padPx);
    }

    static float normSize(float pill, float view) {
        if (!Float.isFinite(pill) || !Float.isFinite(view) || view <= 1f) return 0f;
        float n = pill / view;
        if (n < 0.1f) return 0.1f;
        if (n > 2.0f) return 2.0f;
        return n;
    }

    /** Stadium ends: half the normalised pill height, clamped to the shader's 0.05-0.5 range. */
    static float cornerRadius(float normHeight) {
        if (!Float.isFinite(normHeight)) return 0.05f;
        float r = normHeight * 0.5f;
        if (r < 0.05f) return 0.05f;
        if (r > 0.5f) return 0.5f;
        return r;
    }

    /** Insets the AGSL perimeter slightly inside a Compose matchParentSize() Headline pill. */
    static float headlineRectDim(float viewDim, float insetPx) {
        if (!Float.isFinite(viewDim) || viewDim <= 0f) return 0f;
        float safeInset = Float.isFinite(insetPx) ? Math.max(0f, insetPx) : 0f;
        return Math.max(viewDim * 0.5f, viewDim - 2f * safeInset);
    }

    /** Maps Compose's measured Headline pill cornerRadiusPx into Pass 1's normalised corner radius. */
    static float headlineCornerRadius(float cornerRadiusPx, float viewHeight, float normHeight) {
        float fallback = cornerRadius(normHeight);
        if (!Float.isFinite(cornerRadiusPx) || !Float.isFinite(viewHeight)
                || cornerRadiusPx <= 0f || viewHeight <= 1f) {
            return fallback;
        }
        float maxAllowed = Math.max(0.05f, Math.min(0.5f, normHeight * 0.5f));
        float r = cornerRadiusPx / viewHeight;
        if (r < 0.05f) return 0.05f;
        if (r > maxAllowed) return maxAllowed;
        return r;
    }

    /**
     * Pass 2 of the extracted JSON divides by {@code normalizedBlurRadius} (0.0/0.0 NaN when 0).
     * Never compile or run Pass 2 AGSL unless both radii are strictly positive finite numbers.
     */
    static boolean canCompilePass2Agsl(float radiusX, float radiusY) {
        return Float.isFinite(radiusX) && Float.isFinite(radiusY) && radiusX > 0f && radiusY > 0f;
    }

    /**
     * Pass 2 AGSL is skipped here in favour of hardware {@code RenderEffect} blur, applied only
     * when blur is enabled and both radii are strictly positive finite numbers.
     */
    static boolean shouldApplyBlur(boolean blurOn, float radiusX, float radiusY) {
        return blurOn && canCompilePass2Agsl(radiusX, radiusY);
    }

    static boolean shouldApplyBlurPx(boolean blurOn, float blurPxX, float blurPxY) {
        return blurOn
                && Float.isFinite(blurPxX) && Float.isFinite(blurPxY)
                && blurPxX >= MIN_BLUR_PX && blurPxY >= MIN_BLUR_PX;
    }

    /**
     * Converts Pass 2's normalised radius to a crisp feathered pixel blur radius.
     * Uses Pass 2's 0.015 uniform scale (7.5 px base) and caps at {@link #MAX_NOW_BAR_BLUR_PX}
     * so Samsung's raw 0.09*500=45 px blob never washes out the outline.
     */
    static float blurPx(float radius) {
        if (!Float.isFinite(radius) || radius <= 0f) return 0f;
        float px = radius * SAMSUNG_BLUR_SCALE;
        if (px < MIN_BLUR_PX) return MIN_BLUR_PX;
        if (px > MAX_NOW_BAR_BLUR_PX) return MAX_NOW_BAR_BLUR_PX;
        return px;
    }

    /** Density-aware crisp feathered blur for the Lock Screen Now Bar (clamped to <= 16 px). */
    static float nowBarBlurPx(float radius, float density) {
        if (!Float.isFinite(radius) || radius <= 0f) return 0f;
        float d = (Float.isFinite(density) && density > 0f) ? density : 2.5f;
        float scale = Math.max(1f, Math.min(1.6f, d / 2.25f));
        float px = radius * SAMSUNG_BLUR_SCALE * scale;
        if (px < MIN_BLUR_PX) return MIN_BLUR_PX;
        if (px > MAX_NOW_BAR_BLUR_PX) return MAX_NOW_BAR_BLUR_PX;
        return px;
    }

    /** Compact crisp feathered blur for status-bar Headline pills (clamped to <= 8 px). */
    static float headlineBlurPx(float radius, float density) {
        if (!Float.isFinite(radius) || radius <= 0f) return 0f;
        float d = (Float.isFinite(density) && density > 0f) ? density : 2.5f;
        float ratio = Math.max(0.25f, Math.min(1.5f, radius / PASS2_UNIFORM_RADIUS));
        float px = 2.0f * d * ratio;
        if (px < MIN_BLUR_PX) return MIN_BLUR_PX;
        if (px > MAX_HEADLINE_BLUR_PX) return MAX_HEADLINE_BLUR_PX;
        return px;
    }

    /** Smooth monotonic phase integration; never resets on resume and ignores long pauses. */
    static float advanceTimeSec(float currentSec, long lastFrameNs, long nowNs) {
        float base = Float.isFinite(currentSec) && currentSec >= 0f ? currentSec : 0f;
        if (lastFrameNs <= 0L || nowNs <= lastFrameNs) return base;
        float dt = (nowNs - lastFrameNs) / 1_000_000_000f;
        if (dt > 0f && dt < MAX_FRAME_DT_SEC) {
            return base + dt;
        }
        return base;
    }

    static boolean shouldAnimate(boolean enabled, boolean fatal, boolean attached,
                                 boolean interactive, boolean dozing, boolean nowBarVisible,
                                 boolean hostVisible, boolean hasPill, int sdkInt) {
        return shouldAnimate(enabled, fatal, attached, interactive, dozing, nowBarVisible,
                hostVisible, hasPill, false, sdkInt);
    }

    static boolean shouldAnimate(boolean enabled, boolean fatal, boolean attached,
                                 boolean interactive, boolean dozing, boolean nowBarVisible,
                                 boolean hostVisible, boolean hasPill, boolean reduceMotion,
                                 int sdkInt) {
        return enabled && !fatal && attached && interactive && !dozing && nowBarVisible
                && hostVisible && hasPill && !reduceMotion && shaderSupported(sdkInt);
    }

    static boolean shouldAnimateHeadline(boolean enabled, boolean fatal, boolean attached,
                                         boolean playing, boolean interactive, boolean dozing,
                                         boolean hostVisible, boolean reduceMotion, int sdkInt) {
        return enabled && !fatal && attached && playing && interactive && !dozing
                && hostVisible && !reduceMotion && shaderSupported(sdkInt);
    }

    /**
     * Resolves what effect to attach to a ZZLF Headline chip view model.
     * Existing native effects (such as Gemini Live GOOGLE_SHADER or Bixby) are always preserved.
     */
    static HeadlineEffectMode chooseHeadlineEffectMode(boolean headlineAgslOn,
                                                       boolean googleEnergyOn,
                                                       boolean hasExistingEffect,
                                                       boolean geminiLiveOn) {
        if (hasExistingEffect) return HeadlineEffectMode.KEEP_EXISTING;
        if (headlineAgslOn) return HeadlineEffectMode.MUSIC_AGSL;
        if (googleEnergyOn) return HeadlineEffectMode.GOOGLE_ENERGY;
        return HeadlineEffectMode.NONE;
    }

    static boolean shouldSkipFrame(long lastFrameNs, long nowNs) {
        return lastFrameNs > 0L && nowNs - lastFrameNs < MIN_FRAME_NS;
    }
}
