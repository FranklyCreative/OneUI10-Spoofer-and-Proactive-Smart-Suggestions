package uk.localresearch.oneuimodule2;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.RuntimeShader;
import android.graphics.SweepGradient;
import android.os.Build;
import android.util.AttributeSet;
import android.view.Choreographer;
import android.view.View;

/**
 * In-app AI presence lighting preview for Headline pills and ongoing cards.
 * Re-implements the One UI 9.5 presence look in original Java and AGSL.
 * Interoperability reference: One UI 9.5 Beta 2 SystemUI AIPresenceView.
 * This view does not hook System UI and does not draw Samsung Headline pills.
 */
final class AiPresenceEffectView extends View {

    enum Preset {
        OFF,
        NUDGE,
        NOWBAR,
        GOOGLE_HEADLINE,
        GUIDING_LIGHT,
        GOOGLE_NUDGE
    }

    static final long NUDGE_LOOP_MS = 4019L;
    static final long NOWBAR_LOOP_MS = 4000L;
    static final long GOOGLE_LOOP_MS = 4000L;
    static final long GUIDING_LOOP_MS = 4000L;
    static final long GOOGLE_NUDGE_LOOP_MS = 3600L;
    static final int NUDGE_DIRECTION = -1;
    static final int NOWBAR_DIRECTION = 1;
    static final int GOOGLE_DIRECTION = 1;
    static final int GUIDING_DIRECTION = 1;
    static final int GOOGLE_NUDGE_DIRECTION = 1;
    static final int GEMINI_LIVE_ACCENT = 0xFF207CFF;
    static final long FRAME_INTERVAL_NS = 16_000_000L;

    static final int[] NUDGE_PALETTE = {
            0xFF4DDBF0, 0xFFFF6669, 0xFFFF666A, 0xFF846FF9, 0xFF4F84FF
    };
    static final int[] NOWBAR_PALETTE = {
            0xFFFF4641, 0xFFFF692B, 0xFFFFCC00, 0xFF88DE42,
            0xFF0EBC60, 0xFF00A9BB, 0xFF3186FF, 0xFFF96BD6
    };
    static final int[] GUIDING_PALETTE = {
            0xFF8AB4F8, 0xFF207CFF, 0xFF4DDBF0, 0xFF846FF9, 0xFF4F84FF
    };
    static final int[] GOOGLE_NUDGE_PALETTE = {
            0xFF4285F4, 0xFF9378FF, 0xFFF96BD6, 0xFFEA4335,
            0xFFFF6B2B, 0xFFFBBC04, 0xFF5BB974, 0xFF00A99B
    };

    private static final String PRESENCE_AGSL =
            "uniform float2 resolution;\n"
            + "uniform float time;\n"
            + "uniform float cornerRadius;\n"
            + "uniform float style;\n"
            + "uniform float direction;\n"
            + "uniform float3 c0;\n"
            + "uniform float3 c1;\n"
            + "uniform float3 c2;\n"
            + "uniform float3 c3;\n"
            + "uniform float3 c4;\n"
            + "uniform float3 c5;\n"
            + "uniform float3 c6;\n"
            + "uniform float3 c7;\n"
            + "float sdRoundBox(float2 p, float2 b, float r) {\n"
            + "    float2 q = abs(p) - b + float2(r, r);\n"
            + "    return length(max(q, float2(0.0, 0.0))) + min(max(q.x, q.y), 0.0) - r;\n"
            + "}\n"
            + "float3 paletteAt(float t) {\n"
            + "    float u = fract(t) * 8.0;\n"
            + "    float i = floor(u);\n"
            + "    float f = fract(u);\n"
            + "    float3 a = c0;\n"
            + "    float3 b = c1;\n"
            + "    if (i >= 1.0) { a = c1; b = c2; }\n"
            + "    if (i >= 2.0) { a = c2; b = c3; }\n"
            + "    if (i >= 3.0) { a = c3; b = c4; }\n"
            + "    if (i >= 4.0) { a = c4; b = c5; }\n"
            + "    if (i >= 5.0) { a = c5; b = c6; }\n"
            + "    if (i >= 6.0) { a = c6; b = c7; }\n"
            + "    if (i >= 7.0) { a = c7; b = c0; }\n"
            + "    return mix(a, b, f);\n"
            + "}\n"
            + "half4 main(float2 fragCoord) {\n"
            + "    float2 res = max(resolution, float2(1.0, 1.0));\n"
            + "    float2 halfSize = res * 0.5;\n"
            + "    float2 p = fragCoord - halfSize;\n"
            + "    float r = clamp(cornerRadius, 1.0, min(halfSize.x, halfSize.y) - 1.0);\n"
            + "    float d = sdRoundBox(p, halfSize - float2(1.0, 1.0), r);\n"
            + "    float edge = 1.0 - smoothstep(-10.0, 2.4, d);\n"
            + "    float rim = 1.0 - smoothstep(0.0, 3.2, abs(d));\n"
            + "    float2 uv = p / max(halfSize, float2(1.0, 1.0));\n"
            + "    float angle = atan(uv.y, uv.x);\n"
            + "    float travel = time * direction * 6.2831853;\n"
            + "    float3 col = float3(0.0, 0.0, 0.0);\n"
            + "    float glow = 0.0;\n"
            + "    if (style < 0.5) {\n"
            + "        for (int i = 0; i < 5; i++) {\n"
            + "            float fi = float(i);\n"
            + "            float a = travel + fi * 1.256637;\n"
            + "            float2 centre = float2(cos(a), sin(a)) * (halfSize - float2(r * 0.35, r * 0.35));\n"
            + "            float2 q = (p - centre) / float2(18.0 + fi * 1.4, 10.0 + fi * 0.6);\n"
            + "            float blob = exp(-dot(q, q) * 1.35);\n"
            + "            col += paletteAt(fi / 5.0) * blob;\n"
            + "            glow += blob;\n"
            + "        }\n"
            + "    } else if (style < 1.5) {\n"
            + "        float head = fract((angle + 3.14159265) / 6.2831853 + time * direction);\n"
            + "        float trail = pow(1.0 - head, 2.4);\n"
            + "        float sweep = smoothstep(0.0, 0.18, trail) * trail;\n"
            + "        col = paletteAt(head) * (0.35 + 0.65 * sweep);\n"
            + "        glow = 0.28 + sweep;\n"
            + "    } else if (style < 2.5) {\n"
            + "        float a0 = travel;\n"
            + "        float a1 = travel + 2.094395;\n"
            + "        float a2 = travel + 4.188790;\n"
            + "        float2 p0 = float2(cos(a0), sin(a0)) * (halfSize * 0.78);\n"
            + "        float2 p1 = float2(cos(a1), sin(a1)) * (halfSize * 0.78);\n"
            + "        float2 p2 = float2(cos(a2), sin(a2)) * (halfSize * 0.78);\n"
            + "        float b0 = exp(-dot((p - p0) / float2(22.0, 12.0), (p - p0) / float2(22.0, 12.0)));\n"
            + "        float b1 = exp(-dot((p - p1) / float2(20.0, 11.0), (p - p1) / float2(20.0, 11.0)));\n"
            + "        float b2 = exp(-dot((p - p2) / float2(18.0, 10.0), (p - p2) / float2(18.0, 10.0)));\n"
            + "        col = c0 * b0 + c1 * b1 + c2 * b2;\n"
            + "        glow = b0 + b1 + b2;\n"
            + "    } else if (style < 3.5) {\n"
            + "        float2 guv = uv;\n"
            + "        float asp = res.x / max(res.y, 1.0);\n"
            + "        if (asp > 1.0) { guv.y = guv.y / asp + 0.5 * (1.0 - 1.0 / asp); }\n"
            + "        else { guv.x = guv.x * asp + 0.5 * (1.0 - asp); }\n"
            + "        float3 tint = paletteAt(guv.x + time * 0.15);\n"
            + "        float2 lp = float2(sin(time * 6.2831853) * 0.35, cos(time * 6.2831853) * 0.18);\n"
            + "        float radial = exp(-dot(uv - lp, uv - lp) * 3.4);\n"
            + "        col = mix(tint, c1, 0.35) * (0.45 + 0.55 * radial);\n"
            + "        glow = 0.35 + radial;\n"
            + "    } else {\n"
            + "        for (int i = 0; i < 5; i++) {\n"
            + "            float fi = float(i);\n"
            + "            float a = travel + fi * 1.256637;\n"
            + "            float2 centre = float2(cos(a), sin(a * 0.7)) * (halfSize * 0.62);\n"
            + "            float2 q = (p - centre) / float2(11.0, 11.0);\n"
            + "            float blob = exp(-dot(q, q) * 1.8);\n"
            + "            col += paletteAt(fi / 5.0) * blob;\n"
            + "            glow += blob;\n"
            + "        }\n"
            + "    }\n"
            + "    float centreFade = smoothstep(-min(halfSize.x, halfSize.y) * 0.18, -2.0, d);\n"
            + "    float mask = max(rim, edge * 0.72) * centreFade;\n"
            + "    float a = clamp(glow * mask * 0.92, 0.0, 1.0);\n"
            + "    float3 shaded = clamp(col, 0.0, 1.0);\n"
            + "    return half4(half3(shaded) * half(a), half(a));\n"
            + "}\n";

    private final Paint shaderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fallbackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private final Matrix sweepMatrix = new Matrix();
    private final float density;

    private Preset preset = Preset.OFF;
    private int dynamicAccent = GEMINI_LIVE_ACCENT;
    private Object runtimeShaderObj;
    private SweepGradient fallbackSweep;
    private int[] activePalette;
    private long nextMotionCheckNs;
    private static final long MOTION_CHECK_NS = 500_000_000L;
    private boolean choreographerRunning;
    private long lastFrameNs;
    private long loopStartMs;
    private float phase;
    private boolean reduced;
    private boolean stillPreview;

    /** This preview may reduce motion further. It never overrides Android's accessibility preference. */
    void setStillPreview(boolean still) {
        stillPreview=still;
        syncAnimation();
    }
    private final Choreographer.FrameCallback frameCallback = this::onFrame;

    public AiPresenceEffectView(Context context) {
        this(context, null);
    }

    public AiPresenceEffectView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = context.getResources().getDisplayMetrics().density;
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setForceDarkAllowed(false);
        fallbackPaint.setStyle(Paint.Style.STROKE);
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(0x14000000);
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                runtimeShaderObj = new RuntimeShader(PRESENCE_AGSL);
            } catch (Throwable ignored) {
                runtimeShaderObj = null;
            }
        }
        reduced = OneUiSparkleView.isReduceMotion(context);
    }

    static Preset parsePreset(String raw) {
        String key = Config.normalizeHeadlineLightingPreset(raw);
        if ("nudge".equals(key)) return Preset.NUDGE;
        if ("nowbar".equals(key)) return Preset.NOWBAR;
        if ("google_headline".equals(key)) return Preset.GOOGLE_HEADLINE;
        if ("guiding_light".equals(key)) return Preset.GUIDING_LIGHT;
        if ("google_nudge".equals(key)) return Preset.GOOGLE_NUDGE;
        return Preset.OFF;
    }

    static String keyOf(Preset preset) {
        if (preset == Preset.NUDGE) return "nudge";
        if (preset == Preset.NOWBAR) return "nowbar";
        if (preset == Preset.GOOGLE_HEADLINE) return "google_headline";
        if (preset == Preset.GUIDING_LIGHT) return "guiding_light";
        if (preset == Preset.GOOGLE_NUDGE) return "google_nudge";
        return "off";
    }

    static String labelOf(Preset preset) {
        if (preset == Preset.NUDGE) return "Now Nudge";
        if (preset == Preset.NOWBAR) return "Now Bar";
        if (preset == Preset.GOOGLE_HEADLINE) return "Google Headline (approx.)";
        if (preset == Preset.GUIDING_LIGHT) return "Guiding Light (in-app)";
        if (preset == Preset.GOOGLE_NUDGE) return "Google nudge glow (approx.)";
        return "Off";
    }

    static long durationMs(Preset preset) {
        if (preset == Preset.NUDGE) return NUDGE_LOOP_MS;
        if (preset == Preset.NOWBAR) return NOWBAR_LOOP_MS;
        if (preset == Preset.GOOGLE_HEADLINE) return GOOGLE_LOOP_MS;
        if (preset == Preset.GUIDING_LIGHT) return GUIDING_LOOP_MS;
        if (preset == Preset.GOOGLE_NUDGE) return GOOGLE_NUDGE_LOOP_MS;
        return 0L;
    }

    static int direction(Preset preset) {
        if (preset == Preset.NUDGE) return NUDGE_DIRECTION;
        if (preset == Preset.NOWBAR) return NOWBAR_DIRECTION;
        if (preset == Preset.GOOGLE_HEADLINE) return GOOGLE_DIRECTION;
        if (preset == Preset.GUIDING_LIGHT) return GUIDING_DIRECTION;
        if (preset == Preset.GOOGLE_NUDGE) return GOOGLE_NUDGE_DIRECTION;
        return 0;
    }

    static boolean shaderSupported(int sdkInt) {
        return sdkInt >= 33;
    }

    /** Native PDI GuidingLightEffect checks SDK 35. The in-app preview can still run on 33+. */
    static boolean guidingLightNativeSdk(int sdkInt) {
        return sdkInt >= 35;
    }

    static boolean usesShader(int sdkInt, boolean shaderReady) {
        return shaderSupported(sdkInt) && shaderReady;
    }

    static float previewWidthDp(Preset preset) {
        if (preset == Preset.NOWBAR || preset == Preset.GUIDING_LIGHT) return 280f;
        if (preset == Preset.GOOGLE_NUDGE) return 168f;
        return 134f;
    }

    static float previewHeightDp(Preset preset) {
        if (preset == Preset.NOWBAR) return 119f;
        if (preset == Preset.GUIDING_LIGHT) return 72f;
        return 36f;
    }

    static float cornerRadiusDp(Preset preset) {
        if (preset == Preset.NOWBAR) return 36.2f;
        return 26f;
    }

    static int[] palette(Preset preset, int dynamicAccent) {
        if (preset == Preset.NOWBAR) return NOWBAR_PALETTE.clone();
        if (preset == Preset.GUIDING_LIGHT) return GUIDING_PALETTE.clone();
        if (preset == Preset.GOOGLE_NUDGE) return GOOGLE_NUDGE_PALETTE.clone();
        if (preset == Preset.GOOGLE_HEADLINE) {
            int accent = dynamicAccent == 0 ? GEMINI_LIVE_ACCENT : dynamicAccent;
            return new int[]{
                    GEMINI_LIVE_ACCENT,
                    blend(GEMINI_LIVE_ACCENT, accent, 0.45f),
                    0xFF4DDBF0,
                    0xFF846FF9,
                    blend(GEMINI_LIVE_ACCENT, 0xFF4F84FF, 0.35f),
                    accent,
                    0xFF4F84FF,
                    GEMINI_LIVE_ACCENT
            };
        }
        if (preset == Preset.NUDGE) return NUDGE_PALETTE.clone();
        return new int[]{0x00000000};
    }

    static int blend(int a, int b, float t) {
        float u = Math.max(0f, Math.min(1f, t));
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * u);
        int g = Math.round(ag + (bg - ag) * u);
        int bl = Math.round(ab + (bb - ab) * u);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    static float styleUniform(Preset preset) {
        if (preset == Preset.NOWBAR) return 1f;
        if (preset == Preset.GOOGLE_HEADLINE) return 2f;
        if (preset == Preset.GUIDING_LIGHT) return 3f;
        if (preset == Preset.GOOGLE_NUDGE) return 4f;
        return 0f;
    }

    void setPreset(Preset next) {
        Preset value = next == null ? Preset.OFF : next;
        if (preset == value) {
            syncAnimation();
            return;
        }
        preset = value;
        activePalette = value == Preset.OFF ? null : palette(value, dynamicAccent);
        rebuildPaints();
        requestLayout();
        syncAnimation();
        invalidate();
    }

    void setPresetKey(String key) {
        setPreset(parsePreset(key));
    }

    void setDynamicAccent(int color) {
        int next = color == 0 ? GEMINI_LIVE_ACCENT : color;
        if (dynamicAccent == next) return;
        dynamicAccent = next;
        if (preset != Preset.GOOGLE_HEADLINE) return;
        activePalette = palette(preset, dynamicAccent);
        rebuildPaints();
        invalidate();
    }

    Preset getPreset() {
        return preset;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int wantW = Math.round(previewWidthDp(preset == Preset.OFF ? Preset.NUDGE : preset) * density);
        int wantH = Math.round(previewHeightDp(preset == Preset.OFF ? Preset.NUDGE : preset) * density);
        setMeasuredDimension(resolveSize(wantW, widthMeasureSpec), resolveSize(wantH, heightMeasureSpec));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuildPaints();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        syncAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimation();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        syncAnimation();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        syncAnimation();
    }

    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        syncAnimation();
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        // Recheck if motion was re-enabled while Settings or Quick Settings was open.
        if (hasWindowFocus) syncAnimation();
    }

    /** Resolution, style and colour stops are constant between size or appearance changes. */
    private void rebuildPaints() {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0 || activePalette == null) {
            fallbackSweep = null;
            fallbackPaint.setShader(null);
            shaderPaint.setShader(null);
            return;
        }
        int[] closed = java.util.Arrays.copyOf(activePalette, activePalette.length + 1);
        closed[activePalette.length] = activePalette[0];
        fallbackSweep = new SweepGradient(w * 0.5f, h * 0.5f, closed, null);
        fallbackPaint.setShader(fallbackSweep);
        if (Build.VERSION.SDK_INT >= 33 && runtimeShaderObj != null) {
            try {
                RuntimeShader shader = (RuntimeShader) runtimeShaderObj;
                shader.setFloatUniform("resolution", (float) w, (float) h);
                shader.setFloatUniform("cornerRadius", cornerRadiusDp(preset) * density);
                shader.setFloatUniform("style", styleUniform(preset));
                shader.setFloatUniform("direction", (float) direction(preset));
                for (int i = 0; i < 8; i++) setColorUniform(shader, "c" + i, activePalette, i);
                shaderPaint.setShader(shader);
            } catch (RuntimeException | LinkageError ignored) {
                runtimeShaderObj = null;
                shaderPaint.setShader(null);
            }
        }
    }

    private boolean canAnimate() {
        return preset != Preset.OFF
                && isAttachedToWindow()
                && isShown()
                && getWindowVisibility() == VISIBLE
                && getVisibility() == VISIBLE
                && !reduced;
    }

    private void syncAnimation() {
        reduced = stillPreview || OneUiSparkleView.isReduceMotion(getContext());
        if (canAnimate()) {
            startAnimation();
        } else {
            stopAnimation();
            if (preset != Preset.OFF) {
                phase = 0.22f;
                invalidate();
            }
        }
    }

    private void startAnimation() {
        if (choreographerRunning) return;
        loopStartMs = android.os.SystemClock.uptimeMillis();
        lastFrameNs = 0L;
        nextMotionCheckNs = 0L;
        choreographerRunning = true;
        Choreographer.getInstance().postFrameCallback(frameCallback);
    }

    private void stopAnimation() {
        choreographerRunning = false;
        Choreographer.getInstance().removeFrameCallback(frameCallback);
    }

    private void onFrame(long frameTimeNanos) {
        if (!choreographerRunning) return;
        // Animator state is a local flag. Avoid polling the power and settings services every frame.
        if (!ValueAnimator.areAnimatorsEnabled() || frameTimeNanos >= nextMotionCheckNs) {
            nextMotionCheckNs = frameTimeNanos + MOTION_CHECK_NS;
            syncAnimation();
            if (!choreographerRunning) return;
        }
        if (lastFrameNs != 0L && frameTimeNanos - lastFrameNs < FRAME_INTERVAL_NS) {
            Choreographer.getInstance().postFrameCallback(frameCallback);
            return;
        }
        lastFrameNs = frameTimeNanos;
        long duration = Math.max(1L, durationMs(preset));
        long elapsed = android.os.SystemClock.uptimeMillis() - loopStartMs;
        phase = (elapsed % duration) / (float) duration;
        invalidate();
        if (choreographerRunning) {
            Choreographer.getInstance().postFrameCallback(frameCallback);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (preset == Preset.OFF) return;
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float radius = cornerRadiusDp(preset) * density;
        bounds.set(0f, 0f, w, h);
        canvas.drawRoundRect(bounds, radius, radius, fillPaint);

        if (Build.VERSION.SDK_INT >= 33 && runtimeShaderObj != null) {
            try {
                ((RuntimeShader) runtimeShaderObj).setFloatUniform("time", phase);
                canvas.drawRoundRect(bounds, radius, radius, shaderPaint);
                return;
            } catch (RuntimeException | LinkageError ignored) {
                runtimeShaderObj = null;
                shaderPaint.setShader(null);
            }
        }

        if (fallbackSweep != null) {
            float signed = phase * direction(preset);
            sweepMatrix.setRotate(signed * 360f, w * 0.5f, h * 0.5f);
            fallbackSweep.setLocalMatrix(sweepMatrix);
            float stroke = Math.max(3.2f * density, Math.min(w, h) * 0.10f);
            fallbackPaint.setStrokeWidth(stroke);
            float inset = stroke * 0.5f;
            bounds.set(inset, inset, w - inset, h - inset);
            fallbackPaint.setAlpha(preset == Preset.NOWBAR ? 230 : 210);
            canvas.drawRoundRect(bounds, radius, radius, fallbackPaint);
            fallbackPaint.setStrokeWidth(stroke * 2.1f);
            fallbackPaint.setAlpha(70);
            canvas.drawRoundRect(bounds, radius, radius, fallbackPaint);
        }
    }

    private static void setColorUniform(RuntimeShader shader, String name, int[] colors, int index) {
        int c = colors[index % colors.length];
        shader.setFloatUniform(name,
                ((c >> 16) & 0xFF) / 255f,
                ((c >> 8) & 0xFF) / 255f,
                (c & 0xFF) / 255f);
    }
}
