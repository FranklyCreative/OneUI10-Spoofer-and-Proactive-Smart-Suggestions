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
    static final float HEADLINE_INSET_DP = 1.5f;
    static final float HEADLINE_OUTER_PAD_DP = 3.8f;
    static final float THICKNESS = 0.045f;
    static final float HEADLINE_THICKNESS = 0.038f;
    static final float HEADLINE_OUTER_THICKNESS = 0.042f;
    static final float SAMSUNG_BLUR_SCALE = 500f;
    /** Crisp Pass 2 9x9 Gaussian blur uniform radius from Samsung Music 16.2.47.3 JSONs. */
    static final float PASS2_UNIFORM_RADIUS = 0.015f;
    static final float PASS2_RADIUS = PASS2_UNIFORM_RADIUS;
    static final float MIN_BLUR_PX = 0.5f;
    /** Caps Lock Screen Now Bar blur well below Samsung's 0.09*500=45px washed-out blob. */
    static final float MAX_NOW_BAR_BLUR_PX = 16f;
    /** Tight inner-rim halo cap for clipped fallback Headline draw. */
    static final float MAX_HEADLINE_BLUR_PX = 3.5f;
    /** Crisp unclipped outer-halo blur for 32dp Status-Bar Headline pills inside 149px StatusBar window. */
    static final float MIN_HEADLINE_OUTER_BLUR_PX = 3.0f;
    static final float MAX_HEADLINE_OUTER_BLUR_PX = 5.5f;
    static final float MAX_FRAME_DT_SEC = 0.25f;
    static final int TARGET_FPS = 60;
    static final long MIN_FRAME_NS = 1_000_000_000L / TARGET_FPS;
    static final int MIN_SHADER_SDK = 33;
    static final int DISPLAY_STATE_ON = 2; // android.view.Display.STATE_ON
    static final int MAX_PILL_SEARCH_DEPTH = 8;
    static final float MAX_PILL_HEIGHT_DP = 140f;
    static final float FULL_WIDTH_WRAPPER_RATIO = 0.92f;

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

    /** Stock-faithful ZZLF Headline pill category matching AgentAutomationEffect.typeOf(). */
    enum HeadlineChipKind {
        GOOGLE_AI_AGENT,
        BIXBY_AI_AGENT,
        OTHER_AI_AUTOMATION,
        MEDIA,
        CALL,
        OTHER
    }

    static boolean shaderSupported(int sdkInt) {
        return sdkInt >= MIN_SHADER_SDK;
    }

    /** True only when the display is genuinely awake (excludes OFF, DOZE, DOZE_SUSPEND, UNKNOWN). */
    static boolean isDisplayAwake(int displayState) {
        return displayState == DISPLAY_STATE_ON;
    }

    /**
     * Ranks a visible descendant inside {@code now_bar_rootview} as the real Lock-Screen Now Bar pill.
     * Priority: {@code nowbar_cardview_background} > {@code NowBarMediaCardView} >
     * {@code card_stack_container}/{@code NowBarCardStackView} > {@code nowbar_card_container}.
     * Rejects full-width wrappers (>= 92% host width), tall/square views (> 140dp, e.g.
     * {@code MediaLightingView} 848x848 or expanded fullscreen panels), {@code now_bar_parent_container},
     * and {@code fullscreen_now_bar*} / {@code expanded_now_bar_click_panel}.
     */
    static int pillCandidatePriority(String idName, String className, float width, float height,
                                     float hostWidth, float hostHeight, float density) {
        if (!Float.isFinite(width) || !Float.isFinite(height) || width <= 40f || height <= 24f) {
            return 0;
        }
        float d = (Float.isFinite(density) && density > 0f) ? density : 3.0f;
        float maxPillH = MAX_PILL_HEIGHT_DP * d;
        if (height > maxPillH) {
            return 0;
        }
        String id = idName == null ? "" : idName.toLowerCase(java.util.Locale.ROOT);
        String cls = className == null ? "" : className.toLowerCase(java.util.Locale.ROOT);
        if (id.contains("fullscreen_now_bar")
                || id.contains("expanded_now_bar")
                || id.contains("click_panel")
                || id.contains("background_shader_parent")
                || id.contains("now_bar_parent_container")
                || cls.contains("fullscreen")
                || cls.contains("medialightingview")) {
            return 0;
        }
        // Reject full-width wrappers (e.g. unnamed 1440x333 FrameLayout) and expanded fullscreen heights.
        if (Float.isFinite(hostWidth) && hostWidth > 0f && width >= hostWidth * FULL_WIDTH_WRAPPER_RATIO) {
            return 0;
        }
        if (Float.isFinite(hostHeight) && hostHeight > 600f && height > hostHeight * 0.75f) {
            return 0;
        }
        if (id.contains("nowbar_cardview_background")) {
            return 500;
        }
        if (cls.contains("nowbarmediacardview") || id.contains("nowbar_media_card")) {
            return 450;
        }
        if (id.contains("card_stack_container") || cls.contains("nowbarcardstackview")) {
            return 400;
        }
        if (id.contains("nowbar_card_container") || id.contains("now_bar_card_container")) {
            return 350;
        }
        if (cls.contains("nowbarcardview") || id.contains("stack_background_cardview")) {
            return 300;
        }
        if (width >= height) {
            return 100;
        }
        return 0;
    }

    /** Pure-Java accumulation of (left, top, width, height) walking from a descendant up to host. */
    static float[] accumulateRelativeRect(float pillW, float pillH,
                                          float[] stepX, float[] stepY,
                                          float[] stepScaleX, float[] stepScaleY,
                                          float[] stepPivotX, float[] stepPivotY) {
        float left = 0f;
        float top = 0f;
        float width = pillW;
        float height = pillH;
        int n = stepX == null ? 0 : stepX.length;
        for (int i = 0; i < n; i++) {
            float sx = (stepScaleX != null && i < stepScaleX.length) ? Math.abs(stepScaleX[i]) : 1f;
            float sy = (stepScaleY != null && i < stepScaleY.length) ? Math.abs(stepScaleY[i]) : 1f;
            float px = (stepPivotX != null && i < stepPivotX.length) ? stepPivotX[i] : 0f;
            float py = (stepPivotY != null && i < stepPivotY.length) ? stepPivotY[i] : 0f;
            float x = stepX[i];
            float y = (stepY != null && i < stepY.length) ? stepY[i] : 0f;
            left = x + px + (left - px) * sx;
            top = y + py + (top - py) * sy;
            width *= sx;
            height *= sy;
        }
        return new float[]{left, top, width, height};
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

    /** Compact crisp inner-rim blur for fallback clipped Headline draw (clamped 1.0..3.5 px). */
    static float headlineBlurPx(float radius, float density) {
        if (!Float.isFinite(radius) || radius <= 0f) return 0f;
        float d = (Float.isFinite(density) && density > 0f) ? density : 2.5f;
        float ratio = Math.max(0.25f, Math.min(1.5f, radius / PASS2_UNIFORM_RADIUS));
        float px = 0.75f * d * ratio;
        if (px < 1.0f) return 1.0f;
        if (px > MAX_HEADLINE_BLUR_PX) return MAX_HEADLINE_BLUR_PX;
        return px;
    }

    /** Crisp outer-halo blur for unclipped Status-Bar Headline overlay behind ComposeView (2.5..5.0 px). */
    static float headlineOuterBlurPx(float radius, float density) {
        if (!Float.isFinite(radius) || radius <= 0f) return 0f;
        float d = (Float.isFinite(density) && density > 0f) ? density : 2.5f;
        float ratio = Math.max(0.25f, Math.min(1.5f, radius / PASS2_UNIFORM_RADIUS));
        float px = 1.2f * d * ratio;
        if (px < MIN_HEADLINE_OUTER_BLUR_PX) return MIN_HEADLINE_OUTER_BLUR_PX;
        if (px > MAX_HEADLINE_OUTER_BLUR_PX) return MAX_HEADLINE_OUTER_BLUR_PX;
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

    static boolean isGoogleAgentPackage(String pkg) {
        if (pkg == null) return false;
        String p = pkg.trim().toLowerCase(java.util.Locale.ROOT);
        return "com.google.android.googlequicksearchbox".equals(p)
                || "com.google.android.apps.bard".equals(p);
    }

    static boolean isBixbyAgentPackage(String pkg) {
        if (pkg == null) return false;
        return "com.samsung.android.bixby.agent".equals(pkg.trim().toLowerCase(java.util.Locale.ROOT));
    }

    static boolean isAiAgentOrAutomationChip(HeadlineChipKind kind) {
        return kind == HeadlineChipKind.GOOGLE_AI_AGENT
                || kind == HeadlineChipKind.BIXBY_AI_AGENT
                || kind == HeadlineChipKind.OTHER_AI_AUTOMATION;
    }

    static HeadlineChipKind classifyHeadlineChip(String keyText, String appPackage, boolean isMedia) {
        return classifyHeadlineChip(keyText, appPackage, isMedia, false);
    }

    /**
     * Classifies a ZZLF {@code HeadlineChipItemViewModel} from its key, {@code HeadlineAppIdentity}
     * package name, and Media/Call flags. Media, Call, Timer, Sports, Cast, and generic ongoing
     * pills never qualify as AI agent/automation chips.
     */
    static HeadlineChipKind classifyHeadlineChip(String keyText, String appPackage,
                                                 boolean isMedia, boolean isCall) {
        String key = keyText == null ? "" : keyText.trim().toLowerCase(java.util.Locale.ROOT);
        String pkg = appPackage == null ? "" : appPackage.trim().toLowerCase(java.util.Locale.ROOT);
        if (isMedia || "media".equals(key) || key.startsWith("media:") || key.startsWith("media_")
                || key.contains("type=media") || key.contains("mediachip")) {
            return HeadlineChipKind.MEDIA;
        }
        if (isCall || "call".equals(key) || key.contains("callchip") || key.contains("telecom")
                || key.startsWith("call:") || key.startsWith("call_") || key.contains("type=call")) {
            return HeadlineChipKind.CALL;
        }
        if (isGoogleAgentPackage(pkg)
                || key.contains("com.google.android.googlequicksearchbox")
                || key.contains("com.google.android.apps.bard")) {
            return HeadlineChipKind.GOOGLE_AI_AGENT;
        }
        if (isBixbyAgentPackage(pkg) || key.contains("com.samsung.android.bixby.agent")) {
            return HeadlineChipKind.BIXBY_AI_AGENT;
        }
        if (key.contains("automation") || key.contains("ron_agent") || key.contains("ai_agent")) {
            return HeadlineChipKind.OTHER_AI_AUTOMATION;
        }
        return HeadlineChipKind.OTHER;
    }

    /**
     * Resolves what effect to attach to a ZZLF Headline chip view model.
     * Strictly matches Samsung's AgentAutomationEffect design:
     * - Existing native effects (Gemini Live GOOGLE_SHADER, Bixby) are always preserved.
     * - Media, Call, Timer, Sports, Cast, and generic non-agent pills ALWAYS return NONE.
     * - {@code headlineAgslOn} (off-by-default test toggle) applies ONLY to AI agent/automation chips.
     * - {@code googleEnergyOn} applies GOOGLE_ENERGY fallback ONLY to Google/Gemini chips when effect==null.
     */
    static HeadlineEffectMode chooseHeadlineEffectMode(boolean headlineAgslOn,
                                                       boolean googleEnergyOn,
                                                       boolean hasExistingEffect,
                                                       boolean geminiLiveOn,
                                                       HeadlineChipKind chipKind) {
        if (hasExistingEffect) return HeadlineEffectMode.KEEP_EXISTING;
        if (chipKind == null || !isAiAgentOrAutomationChip(chipKind)) {
            return HeadlineEffectMode.NONE;
        }
        if (headlineAgslOn) return HeadlineEffectMode.MUSIC_AGSL;
        if (googleEnergyOn && chipKind == HeadlineChipKind.GOOGLE_AI_AGENT) {
            return HeadlineEffectMode.GOOGLE_ENERGY;
        }
        return HeadlineEffectMode.NONE;
    }

    static boolean shouldSkipFrame(long lastFrameNs, long nowNs) {
        return lastFrameNs > 0L && nowNs - lastFrameNs < MIN_FRAME_NS;
    }
}
