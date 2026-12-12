package uk.localresearch.oneuimodule2;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.AnimatedVectorDrawable;
import android.graphics.drawable.AnimationDrawable;
import android.graphics.drawable.Drawable;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Google Play flavor pure-Canvas procedural 4-point sparkle provider.
 * Contains ZERO extracted Samsung bitmaps for strict Play Store IP compliance.
 */
final class SparkleFlavor {

    private static final Paint STAR_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint HALO_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path STAR_PATH = new Path();

    private SparkleFlavor() {}

    static void bindSparkleView(@NonNull OneUiSparkleView view,
                                @NonNull OneUiSparkleView.Mode mode,
                                boolean reduceMotion) {
        view.clearColorFilter();
        view.setImageDrawable(new ProceduralSparkleDrawable(
                mode == OneUiSparkleView.Mode.WHITE_ON_GRADIENT, reduceMotion));
    }

    @Nullable
    static AnimationDrawable bindSheetBigStar(@NonNull ImageView bigStar,
                                              boolean thinking,
                                              boolean reduceMotion) {
        if (thinking && !reduceMotion) {
            bigStar.setImageResource(R.drawable.sparkle_twinkle);
            Drawable d = bigStar.getDrawable();
            if (d instanceof AnimatedVectorDrawable) {
                final AnimatedVectorDrawable avd = (AnimatedVectorDrawable) d;
                bigStar.post(avd::start);
            }
            return null;
        }
        bigStar.setImageResource(R.drawable.sparkle_vec);
        return null;
    }

    /**
     * Renders clean pure-Canvas procedural 4-point sparkles synchronized with the bright
     * travelling aurora crests along the outer screen edge.
     */
    static void drawEdgeSparkles(@NonNull Canvas canvas,
                                 @Nullable Context ctx,
                                 int w,
                                 int h,
                                 float cornerRadiusPx,
                                 float phase,
                                 float intensity,
                                 boolean dark,
                                 float density) {
        if (intensity <= 0.05f || w <= 0 || h <= 0) return;

        float inset = Math.max(7f * density, Math.min(11f * density, cornerRadiusPx * 0.24f));
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float cornerDiag = cornerRadiusPx * 0.293f + inset * 0.85f;

        float[][] anchors = {
                {cornerDiag, cornerDiag, 7.5f, 0.0f},
                {w - cornerDiag, cornerDiag, 6.8f, 0.9f},
                {inset, h * 0.28f, 5.5f, 1.8f},
                {w - inset, h * 0.34f, 6.4f, 2.7f},
                {inset, h * 0.66f, 6.0f, 3.6f},
                {w - inset, h * 0.72f, 5.5f, 4.5f},
                {cornerDiag, h - cornerDiag, 7.0f, 5.4f},
                {w - cornerDiag, h - cornerDiag, 7.2f, 6.2f}
        };

        float baseAlphaGain = dark ? 0.88f : 0.70f;
        int coreColor = dark ? 0xFFEAF7FF : 0xFF387AFF;
        int haloColor = dark ? 0xFF38BDF8 : 0xFF2DD4BF;

        for (int i = 0; i < anchors.length; i++) {
            float ax = anchors[i][0];
            float ay = anchors[i][1];
            float radiusDp = anchors[i][2];
            float phaseOffset = anchors[i][3];

            float uvx = (ax - cx) / Math.max(1f, cx);
            float uvy = (ay - cy) / Math.max(1f, cy);
            float angle = (float) Math.atan2(uvy, uvx);
            double harmonic2 = angle * 2.0 - phase * 1.85 + Math.cos(uvy * 2.4 + phase * 1.05) * 0.38;
            double harmonic3 = angle * 3.0 + phase * 1.35;
            double crestRaw = Math.max(0.0, 0.5 + 0.5 * Math.cos(harmonic2 + Math.sin(harmonic3) * 0.32));
            float crest = (float) Math.pow(crestRaw, 1.9);

            float twinkle = (float) (0.55 + 0.45 * Math.sin(phase * 3.1 + phaseOffset));
            float alpha = intensity * crest * twinkle * baseAlphaGain;
            if (alpha < 0.06f) continue;

            float r = radiusDp * density * (0.65f + 0.45f * crest);
            HALO_PAINT.setColor(haloColor);
            HALO_PAINT.setAlpha(Math.max(0, Math.min(255, Math.round(alpha * 95f))));
            canvas.drawCircle(ax, ay, r * 0.85f, HALO_PAINT);

            STAR_PAINT.setColor(coreColor);
            STAR_PAINT.setAlpha(Math.max(0, Math.min(255, Math.round(alpha * 255f))));
            canvas.save();
            canvas.rotate((phase * 14f + i * 22f) % 360f, ax, ay);
            buildFourPointStar(STAR_PATH, ax, ay, r);
            canvas.drawPath(STAR_PATH, STAR_PAINT);
            canvas.restore();
        }
    }

    private static void buildFourPointStar(Path path, float cx, float cy, float r) {
        path.reset();
        float inner = r * 0.22f;
        path.moveTo(cx, cy - r);
        path.quadTo(cx + inner * 0.45f, cy - inner * 0.45f, cx + r, cy);
        path.quadTo(cx + inner * 0.45f, cy + inner * 0.45f, cx, cy + r);
        path.quadTo(cx - inner * 0.45f, cy + inner * 0.45f, cx - r, cy);
        path.quadTo(cx - inner * 0.45f, cy - inner * 0.45f, cx, cy - r);
        path.close();
    }

    /** Pure-Canvas animated dual 4-point sparkle Drawable for Play flavor OneUiSparkleView. */
    private static final class ProceduralSparkleDrawable extends Drawable implements Animatable {
        private final boolean whiteOnly;
        private final boolean reduceMotion;
        private final Paint mainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint smallPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private ValueAnimator anim;
        private float phase = 0f;

        ProceduralSparkleDrawable(boolean whiteOnly, boolean reduceMotion) {
            this.whiteOnly = whiteOnly;
            this.reduceMotion = reduceMotion;
            if (whiteOnly) {
                mainPaint.setColor(Color.WHITE);
                smallPaint.setColor(0xE6FFFFFF);
            }
        }

        @Override
        protected void onBoundsChange(@NonNull Rect b) {
            super.onBoundsChange(b);
            if (!whiteOnly && b.width() > 0 && b.height() > 0) {
                mainPaint.setShader(new LinearGradient(
                        b.left, b.bottom, b.right, b.top,
                        new int[]{0xFF3581FF, 0xFF31AFFF, 0xFF25D7CF},
                        null, Shader.TileMode.CLAMP));
                smallPaint.setShader(new LinearGradient(
                        b.left, b.bottom, b.right, b.top,
                        new int[]{0xFF31AFFF, 0xFF19FF9F},
                        null, Shader.TileMode.CLAMP));
            }
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            float w = b.width();
            float h = b.height();
            float scale1 = reduceMotion ? 1f : (0.90f + 0.10f * (float) Math.sin(phase));
            float scale2 = reduceMotion ? 1f : (0.78f + 0.22f * (float) Math.cos(phase + 1.1f));

            float mCx = b.left + w * 0.44f;
            float mCy = b.top + h * 0.56f;
            float mR = Math.min(w, h) * 0.38f * scale1;
            buildFourPointStar(path, mCx, mCy, mR);
            canvas.drawPath(path, mainPaint);

            float sCx = b.left + w * 0.77f;
            float sCy = b.top + h * 0.25f;
            float sR = Math.min(w, h) * 0.17f * scale2;
            buildFourPointStar(path, sCx, sCy, sR);
            canvas.drawPath(path, smallPaint);
        }

        @Override
        public void start() {
            if (reduceMotion || isRunning()) return;
            anim = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
            anim.setDuration(1900L);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(a -> {
                phase = (Float) a.getAnimatedValue();
                invalidateSelf();
            });
            anim.start();
        }

        @Override
        public void stop() {
            if (anim != null) {
                anim.cancel();
                anim = null;
            }
        }

        @Override
        public boolean isRunning() {
            return anim != null && anim.isRunning();
        }

        @Override
        public void setAlpha(int alpha) {
            mainPaint.setAlpha(alpha);
            smallPaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
            mainPaint.setColorFilter(colorFilter);
            smallPaint.setColorFilter(colorFilter);
        }

        @Override
        @SuppressWarnings("deprecation")
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
