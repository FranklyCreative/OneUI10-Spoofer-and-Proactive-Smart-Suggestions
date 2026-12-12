package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.drawable.AnimationDrawable;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Full-flavor sparkle provider using the extracted One UI 9.5 sparkle sprites
 * (sparkle_f00..sparkle_f44, sparkle_large, sparkle_small).
 */
final class SparkleFlavor {

    private static final int EDGE_FRAME_COUNT = 15; // stride 3 across sparkle_f00..sparkle_f44
    private static final int[] EDGE_FRAME_RES = {
            R.drawable.sparkle_f00, R.drawable.sparkle_f03, R.drawable.sparkle_f06,
            R.drawable.sparkle_f09, R.drawable.sparkle_f12, R.drawable.sparkle_f15,
            R.drawable.sparkle_f18, R.drawable.sparkle_f21, R.drawable.sparkle_f24,
            R.drawable.sparkle_f27, R.drawable.sparkle_f30, R.drawable.sparkle_f33,
            R.drawable.sparkle_f36, R.drawable.sparkle_f39, R.drawable.sparkle_f42
    };

    private static Bitmap[] cachedFrames;
    private static Bitmap cachedLarge;
    private static Bitmap cachedSmall;
    private static final Paint SPRITE_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final RectF DEST_RECT = new RectF();

    private SparkleFlavor() {}

    static void bindSparkleView(@NonNull OneUiSparkleView view,
                                @NonNull OneUiSparkleView.Mode mode,
                                boolean reduceMotion) {
        if (reduceMotion) {
            view.setImageResource(R.drawable.sparkle_f00);
        } else {
            view.setImageResource(R.drawable.sparkle_anim);
        }
        if (mode == OneUiSparkleView.Mode.WHITE_ON_GRADIENT) {
            view.setColorFilter(new PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN));
        } else {
            view.clearColorFilter();
        }
    }

    @Nullable
    static AnimationDrawable bindSheetBigStar(@NonNull ImageView bigStar,
                                              boolean thinking,
                                              boolean reduceMotion) {
        if (thinking) {
            bigStar.setImageResource(reduceMotion ? R.drawable.sparkle_f00 : R.drawable.sparkle_anim);
            Drawable d = bigStar.getDrawable();
            if (!reduceMotion && d instanceof AnimationDrawable) {
                AnimationDrawable anim = (AnimationDrawable) d;
                anim.setOneShot(false);
                bigStar.post(anim::start);
                return anim;
            }
            return null;
        }
        bigStar.setImageResource(R.drawable.sparkle_large);
        return null;
    }

    private static void ensureBitmapsLoaded(Context ctx) {
        if (cachedFrames != null || ctx == null) return;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap[] arr = new Bitmap[EDGE_FRAME_COUNT];
            for (int i = 0; i < EDGE_FRAME_COUNT; i++) {
                arr[i] = BitmapFactory.decodeResource(ctx.getResources(), EDGE_FRAME_RES[i], opts);
            }
            cachedFrames = arr;
            cachedLarge = BitmapFactory.decodeResource(ctx.getResources(), R.drawable.sparkle_large, opts);
            cachedSmall = BitmapFactory.decodeResource(ctx.getResources(), R.drawable.sparkle_small, opts);
        } catch (Throwable ignored) {}
    }

    /**
     * Renders delicate twinkling One UI 9.5 sparkle sprites along the outer screen-edge aurora,
     * synchronized with the bright travelling luminous pockets of AiEdgeGlowOverlay.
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
        if (intensity <= 0.05f || ctx == null || w <= 0 || h <= 0) return;
        ensureBitmapsLoaded(ctx);
        if (cachedFrames == null) return;

        float inset = Math.max(7f * density, Math.min(11f * density, cornerRadiusPx * 0.24f));
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float cornerDiag = cornerRadiusPx * 0.293f + inset * 0.85f;

        // 8 balanced bezel-hugging perimeter anchors (corners + side flanks)
        float[][] anchors = {
                {cornerDiag, cornerDiag, 15.5f, 0.0f},
                {w - cornerDiag, cornerDiag, 14.0f, 0.9f},
                {inset, h * 0.28f, 11.5f, 1.8f},
                {w - inset, h * 0.34f, 13.0f, 2.7f},
                {inset, h * 0.66f, 12.5f, 3.6f},
                {w - inset, h * 0.72f, 11.5f, 4.5f},
                {cornerDiag, h - cornerDiag, 14.5f, 5.4f},
                {w - cornerDiag, h - cornerDiag, 15.0f, 6.2f}
        };

        float baseAlphaGain = dark ? 0.86f : 0.72f;

        for (int i = 0; i < anchors.length; i++) {
            float ax = anchors[i][0];
            float ay = anchors[i][1];
            float baseDp = anchors[i][2];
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

            Bitmap bmp;
            if (i % 4 == 0 && cachedLarge != null) {
                bmp = cachedLarge;
            } else if (i % 4 == 2 && cachedSmall != null) {
                bmp = cachedSmall;
            } else {
                int idx = Math.abs(Math.round((phase * 7.5f + i * 2.3f))) % EDGE_FRAME_COUNT;
                bmp = cachedFrames[idx];
            }
            if (bmp == null || bmp.isRecycled()) continue;

            float scale = 0.65f + 0.45f * crest;
            float halfSz = 0.5f * baseDp * density * scale;
            SPRITE_PAINT.setAlpha(Math.max(0, Math.min(255, Math.round(alpha * 255f))));

            canvas.save();
            canvas.rotate((phase * 18f + i * 27f) % 360f, ax, ay);
            DEST_RECT.set(ax - halfSz, ay - halfSz, ax + halfSz, ay + halfSz);
            canvas.drawBitmap(bmp, null, DEST_RECT, SPRITE_PAINT);
            canvas.restore();
        }
    }
}
