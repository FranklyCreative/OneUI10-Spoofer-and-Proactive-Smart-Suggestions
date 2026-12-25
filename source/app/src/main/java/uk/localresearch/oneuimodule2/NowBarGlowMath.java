package uk.localresearch.oneuimodule2;

/**
 * Pure-Java helpers for the opt-in Now Bar AGSL glow. No Android types, so JVM tests can
 * check shader stripping, pill uniforms, blur bypass, and animation gating.
 */
final class NowBarGlowMath {
    private NowBarGlowMath() {}

    static final int NOW_BAR_ROOT_ID = 0x7e0a0943;
    static final String NOW_BAR_ROOT_TAG = "now_bar_rootview";
    static final String OVERLAY_TAG = "nowbar_agsl_glow_overlay";
    static final float PAD_DP = 24f;
    static final float THICKNESS = 0.045f;
    static final float SAMSUNG_BLUR_SCALE = 500f;
    static final float PASS2_RADIUS = 0.09f;
    static final int TARGET_FPS = 60;
    static final long MIN_FRAME_NS = 1_000_000_000L / TARGET_FPS;
    static final int MIN_SHADER_SDK = 33;

    static boolean shaderSupported(int sdkInt) {
        return sdkInt >= MIN_SHADER_SDK;
    }

    /** Paint.setShader cannot bind {@code uniform shader composable}; strip the unused declaration. */
    static String stripComposableUniform(String agsl) {
        if (agsl == null || agsl.isEmpty()) return "";
        return agsl.replace("uniform shader composable;", "")
                .replace("uniform shader composable ;", "");
    }

    static boolean hasComposableUniform(String agsl) {
        return agsl != null && agsl.contains("uniform shader composable");
    }

    static float overlayWidth(float pillW, float padPx) {
        return Math.max(0f, pillW) + 2f * Math.max(0f, padPx);
    }

    static float overlayHeight(float pillH, float padPx) {
        return Math.max(0f, pillH) + 2f * Math.max(0f, padPx);
    }

    static float normSize(float pill, float view) {
        if (view <= 1f) return 0f;
        float n = pill / view;
        if (n < 0.1f) return 0.1f;
        if (n > 2.0f) return 2.0f;
        return n;
    }

    /** Stadium ends: half the normalised pill height, clamped to the shader's 0.05–0.5 range. */
    static float cornerRadius(float normHeight) {
        float r = normHeight * 0.5f;
        if (r < 0.05f) return 0.05f;
        if (r > 0.5f) return 0.5f;
        return r;
    }

    /**
     * Pass 2 of the extracted JSON divides by {@code radiusX}/{@code radiusY}. Skip that AGSL
     * pass entirely and use {@code RenderEffect} only when blur is on and both radii are &gt; 0.
     */
    static boolean shouldApplyBlur(boolean blurOn, float radiusX, float radiusY) {
        return blurOn && radiusX > 0f && radiusY > 0f
                && !Float.isNaN(radiusX) && !Float.isNaN(radiusY);
    }

    static float blurPx(float radius) {
        if (radius <= 0f || Float.isNaN(radius)) return 0f;
        return radius * SAMSUNG_BLUR_SCALE;
    }

    static boolean shouldAnimate(boolean enabled, boolean fatal, boolean attached,
                                 boolean interactive, boolean dozing, boolean nowBarVisible,
                                 boolean hostVisible, boolean hasPill, int sdkInt) {
        return enabled && !fatal && attached && interactive && !dozing && nowBarVisible
                && hostVisible && hasPill && shaderSupported(sdkInt);
    }

    static boolean shouldSkipFrame(long lastFrameNs, long nowNs) {
        return lastFrameNs > 0L && nowNs - lastFrameNs < MIN_FRAME_NS;
    }
}
