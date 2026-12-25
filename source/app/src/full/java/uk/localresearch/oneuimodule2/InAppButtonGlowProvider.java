package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RenderEffect;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.Build;
import android.view.Choreographer;
import android.view.View;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Full-flavor in-app Music AGSL glow provider.
 * Renders Samsung Music 16.2.47.3's extracted {@code agsl_now_bar_roundrect.json} around
 * select primary pill buttons inside OneUi Pro (reusing {@link NowBarShaderSource} and
 * {@link NowBarGlowMath} with composable stripping, crisp low-radius blur, zero 45 px blob,
 * and full lifecycle / Reduce-Motion / Battery-Saver / screen-off pause).
 */
final class InAppButtonGlowProvider {
    private static volatile String sRoundRectJson;

    private InAppButtonGlowProvider() {}

    static boolean usesSamsungMusicAsset() {
        return true;
    }

    static View createMusicGlowView(Context ctx, float padPx) {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                String json = loadRoundRectJson(ctx);
                String agsl = NowBarShaderSource.pass1CanvasAgsl(json);
                if (!agsl.isEmpty() && !NowBarGlowMath.hasComposableUniform(agsl)) {
                    return new MusicAgslButtonGlowView(ctx, json, agsl, padPx);
                }
            } catch (Throwable ignored) {}
        }
        return new FallbackPresenceGlowView(ctx);
    }

    private static String loadRoundRectJson(Context ctx) {
        String cached = sRoundRectJson;
        if (cached != null && !cached.isEmpty()) return cached;
        try (InputStream in = ctx.getAssets().open(NowBarShaderSource.ASSET_ROUNDRECT)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream(16 * 1024);
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            String json = out.toString(StandardCharsets.UTF_8.name());
            if (!json.isEmpty()) sRoundRectJson = json;
            return json;
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static final class MusicAgslButtonGlowView extends View
            implements AiGlowButtonFrame.GlowLayer, Choreographer.FrameCallback {
        private static final float BUTTON_THICKNESS = 0.055f;
        private static final float MAX_BUTTON_BLUR_PX = 9.5f;

        private final float padPx;
        private final float density;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private RuntimeShader shader;
        private boolean glowEnabled = true;
        private boolean running;
        private long lastFrameNs;
        private float timeSec = 0.25f;
        private int lastW = -1;
        private int lastH = -1;

        MusicAgslButtonGlowView(Context ctx, String json, String agsl, float padPx) {
            super(ctx);
            this.padPx = padPx;
            this.density = ctx.getResources().getDisplayMetrics().density;
            setForceDarkAllowed(false);
            setWillNotDraw(false);
            shader = new RuntimeShader(agsl);
            applyDefaults(shader, NowBarShaderSource.pass1Uniforms(json));
            paint.setShader(shader);
            float rx = NowBarShaderSource.pass2RadiusX(json);
            float ry = NowBarShaderSource.pass2RadiusY(json);
            if (Build.VERSION.SDK_INT >= 31 && NowBarGlowMath.shouldApplyBlur(true, rx, ry)) {
                try {
                    float bx = Math.min(MAX_BUTTON_BLUR_PX, NowBarGlowMath.nowBarBlurPx(rx, density));
                    float by = Math.min(MAX_BUTTON_BLUR_PX, NowBarGlowMath.nowBarBlurPx(ry, density));
                    if (NowBarGlowMath.shouldApplyBlurPx(true, bx, by)) {
                        setRenderEffect(RenderEffect.createBlurEffect(bx, by, Shader.TileMode.CLAMP));
                    }
                } catch (Throwable ignored) {}
            }
        }

        private static void applyDefaults(RuntimeShader s, JSONArray uniforms) {
            if (uniforms == null) return;
            for (int i = 0; i < uniforms.length(); i++) {
                try {
                    JSONObject u = uniforms.optJSONObject(i);
                    if (u == null) continue;
                    String name = u.optString("name", "");
                    if (name.isEmpty() || "iTime".equals(name) || "iResolution".equals(name)) continue;
                    Object v = u.opt("value");
                    if (v instanceof Number) {
                        s.setFloatUniform(name, ((Number) v).floatValue());
                    } else if (v instanceof JSONArray) {
                        JSONArray a = (JSONArray) v;
                        if (a.length() == 2) {
                            s.setFloatUniform(name, (float) a.optDouble(0), (float) a.optDouble(1));
                        } else if (a.length() == 3) {
                            s.setFloatUniform(name, (float) a.optDouble(0), (float) a.optDouble(1),
                                    (float) a.optDouble(2));
                        } else if (a.length() == 4) {
                            s.setFloatUniform(name, (float) a.optDouble(0), (float) a.optDouble(1),
                                    (float) a.optDouble(2), (float) a.optDouble(3));
                        }
                    }
                } catch (Throwable ignored) {}
            }
        }

        @Override
        public void setGlowEnabled(boolean enabled) {
            glowEnabled = enabled;
            syncState();
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            updateUniforms(w, h);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            syncState();
        }

        @Override
        protected void onDetachedFromWindow() {
            stopLoop();
            super.onDetachedFromWindow();
        }

        @Override
        protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            syncState();
        }

        @Override
        protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            syncState();
        }

        @Override
        public void onVisibilityAggregated(boolean isVisible) {
            super.onVisibilityAggregated(isVisible);
            syncState();
        }

        private void updateUniforms(int w, int h) {
            if (shader == null || w <= 2 || h <= 2 || (w == lastW && h == lastH)) return;
            lastW = w;
            lastH = h;
            try {
                float pw = Math.max(4f, w - 2f * padPx);
                float ph = Math.max(4f, h - 2f * padPx);
                float normW = NowBarGlowMath.normSize(pw, w);
                float normH = NowBarGlowMath.normSize(ph, h);
                shader.setFloatUniform("iResolution", (float) w, (float) h);
                shader.setFloatUniform("uRectWidth", normW);
                shader.setFloatUniform("uRectHeight", normH);
                shader.setFloatUniform("uCornerRadius", NowBarGlowMath.cornerRadius(normH));
                shader.setFloatUniform("uThickness", BUTTON_THICKNESS);
            } catch (Throwable ignored) {}
        }

        private void syncState() {
            boolean attached = isAttachedToWindow();
            boolean vis = AiGlowButtonFrame.isHostShown(this) && getWindowVisibility() == VISIBLE;
            if (!AiGlowButtonFrame.shouldShowGlow(glowEnabled, attached, vis)) {
                stopLoop();
                if (getVisibility() == VISIBLE) setVisibility(INVISIBLE);
                return;
            }
            if (getVisibility() != VISIBLE) setVisibility(VISIBLE);
            boolean awake = AiGlowButtonFrame.isDisplayAwakeAndInteractive(this);
            boolean paused = AiGlowButtonFrame.isPowerSaveOrReduceMotion(getContext());
            if (AiGlowButtonFrame.shouldAnimateGlow(glowEnabled, attached, vis, awake, awake, paused, paused)) {
                startLoop();
            } else {
                stopLoop();
                invalidate();
            }
        }

        private void startLoop() {
            if (running) return;
            running = true;
            lastFrameNs = 0L;
            Choreographer.getInstance().postFrameCallback(this);
        }

        private void stopLoop() {
            if (!running) return;
            running = false;
            try { Choreographer.getInstance().removeFrameCallback(this); } catch (Throwable ignored) {}
        }

        @Override
        public void doFrame(long frameTimeNanos) {
            if (!running) return;
            if (!isAttachedToWindow() || !AiGlowButtonFrame.isHostShown(this) || getWindowVisibility() != VISIBLE
                    || !glowEnabled || !AiGlowButtonFrame.isDisplayAwakeAndInteractive(this)
                    || AiGlowButtonFrame.isPowerSaveOrReduceMotion(getContext())) {
                syncState();
                return;
            }
            if (!NowBarGlowMath.shouldSkipFrame(lastFrameNs, frameTimeNanos)) {
                timeSec = NowBarGlowMath.advanceTimeSec(timeSec, lastFrameNs, frameTimeNanos);
                lastFrameNs = frameTimeNanos;
                invalidate();
            }
            if (running) Choreographer.getInstance().postFrameCallback(this);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (!glowEnabled || shader == null) return;
            int w = getWidth();
            int h = getHeight();
            if (w <= 2 || h <= 2) return;
            try {
                updateUniforms(w, h);
                shader.setFloatUniform("iTime", timeSec);
                canvas.drawRect(0f, 0f, w, h, paint);
            } catch (Throwable ignored) {
                shader = null;
                stopLoop();
            }
        }
    }

    private static final class FallbackPresenceGlowView extends FrameLayout
            implements AiGlowButtonFrame.GlowLayer {
        private final AiPresenceEffectView presence;

        FallbackPresenceGlowView(Context ctx) {
            super(ctx);
            setClipChildren(false);
            setClipToPadding(false);
            presence = new AiPresenceEffectView(ctx);
            presence.setPreset(AiPresenceEffectView.Preset.NOWBAR);
            addView(presence, new LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }

        @Override
        public void setGlowEnabled(boolean enabled) {
            presence.setPreset(enabled
                    ? AiPresenceEffectView.Preset.NOWBAR
                    : AiPresenceEffectView.Preset.OFF);
            setVisibility(enabled ? VISIBLE : INVISIBLE);
        }
    }
}
