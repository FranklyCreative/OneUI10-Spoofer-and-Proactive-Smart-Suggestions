package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.Gravity;
import android.widget.FrameLayout;

/**
 * 40dp Samsung One UI 9 continuous squircle icon container with crisp multi-stop gradients
 * and vector Canvas glyphs, plus live One UI 9.5 extracted sparkle animation on AI categories.
 */
final class SquircleIconView extends FrameLayout {

    enum Kind {
        AI_CORE,
        AI_SELECT,
        WRITING_TRANSCRIPT,
        OBJECT_ERASER,
        SMART_REPLIES,
        TORCH_FIX,
        HEADLINE,
        APPS,
        IDENTITY,
        CAMERA_EXP,
        HEALTH_ASSIST,
        NOW_SUITE,
        MORE_AI,
        AI_XML_PATCH
    }

    private final Kind kind;
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint accentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private final Path squirclePath = new Path();
    private final Path star = new Path();
    private final boolean dark;

    SquircleIconView(Context ctx, Kind kind, boolean dark) {
        super(ctx);
        this.kind = kind;
        this.dark = dark;
        setWillNotDraw(false);
        setForceDarkAllowed(false);

        fgPaint.setColor(Color.WHITE);
        fgPaint.setStyle(Paint.Style.FILL);
        strokePaint.setColor(Color.WHITE);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);

        int sizePx = dp(ctx, 40);
        setLayoutParams(new LayoutParams(sizePx, sizePx));

        if (kind == Kind.AI_CORE) {
            OneUiSparkleView sp = new OneUiSparkleView(ctx, OneUiSparkleView.Mode.WHITE_ON_GRADIENT);
            int pad = dp(ctx, 6);
            LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER);
            lp.setMargins(pad, pad, pad, pad);
            addView(sp, lp);
        } else if (kind == Kind.SMART_REPLIES) {
            OneUiSparkleView sp = new OneUiSparkleView(ctx, OneUiSparkleView.Mode.FULL_COLOR);
            int pad = dp(ctx, 5);
            LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER);
            lp.setMargins(pad, pad, pad, pad);
            addView(sp, lp);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        bounds.set(0f, 0f, w, h);
        buildSquircle(squirclePath, w, h);
        bgPaint.setShader(makeGradient(w, h));
    }

    private Shader makeGradient(float w, float h) {
        int[] cols;
        switch (kind) {
            case AI_CORE:
                cols = new int[]{0xFF2B6CF6, 0xFF28AEE8, 0xFF26D6BE};
                break;
            case AI_SELECT:
                cols = new int[]{0xFF1E88E5, 0xFF00ACC1};
                break;
            case WRITING_TRANSCRIPT:
                cols = new int[]{0xFF4F46E5, 0xFF6366F1, 0xFF8B5CF6};
                break;
            case OBJECT_ERASER:
                cols = new int[]{0xFFEC4899, 0xFFF43F5E, 0xFFFB7185};
                break;
            case SMART_REPLIES:
                cols = dark ? new int[]{0xFF1F2A3E, 0xFF182436} : new int[]{0xFFE8F3FF, 0xFFDCEEFF};
                break;
            case TORCH_FIX:
                cols = new int[]{0xFF0EA5E9, 0xFF2563EB};
                break;
            case HEADLINE:
                cols = new int[]{0xFF4F46E5, 0xFF387AFF};
                break;
            case APPS:
                cols = new int[]{0xFF16A34A, 0xFF22C55E};
                break;
            case CAMERA_EXP:
                cols = new int[]{0xFFD4D4D8, 0xFFA1A1AA};
                break;
            case HEALTH_ASSIST:
                cols = new int[]{0xFF10B981, 0xFF14B8A6, 0xFF0D9488};
                break;
            case NOW_SUITE:
                cols = new int[]{0xFF4F46E5, 0xFF3B82F6, 0xFF06B6D4};
                break;
            case MORE_AI:
                cols = new int[]{0xFF0D9488, 0xFF0284C7, 0xFF2563EB};
                break;
            case AI_XML_PATCH:
                cols = new int[]{0xFF2563EB, 0xFF4F46E5, 0xFF6366F1};
                break;
            case IDENTITY:
            default:
                cols = new int[]{0xFF4B5563, 0xFF27272A};
                break;
        }
        return new LinearGradient(0f, 0f, w, h, cols, null, Shader.TileMode.CLAMP);
    }

    /** Approximates Samsung One UI continuous squircle curve cleanly. */
    private static void buildSquircle(Path path, float w, float h) {
        path.reset();
        // The same continuous shoulders as the 48-unit ScreenRig menu artwork.
        path.moveTo(w * .5f, 0);
        path.cubicTo(w * .885f, 0, w, h * .115f, w, h * .5f);
        path.cubicTo(w, h * .885f, w * .885f, h, w * .5f, h);
        path.cubicTo(w * .115f, h, 0, h * .885f, 0, h * .5f);
        path.cubicTo(0, h * .115f, w * .115f, 0, w * .5f, 0);
        path.close();
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        c.drawPath(squirclePath, bgPaint);

        float w = getWidth();
        float h = getHeight();
        float cx = w * 0.5f;
        float cy = h * 0.5f;

        switch (kind) {
            case AI_CORE:
            case SMART_REPLIES:
                // Drawn by embedded OneUiSparkleView child
                break;
            case AI_SELECT:
                drawAiSelect(c, w, h);
                break;
            case WRITING_TRANSCRIPT:
                drawWritingTranscript(c, w, h);
                break;
            case OBJECT_ERASER:
                drawEraser(c, w, h);
                break;
            case TORCH_FIX:
                drawCameraAssistantTorch(c, w, h);
                break;
            case HEADLINE:
                drawHeadlinePill(c, w, h);
                break;
            case APPS:
                drawAppsGrid(c, w, h);
                break;
            case CAMERA_EXP:
                drawCameraLens(c, cx, cy, w);
                break;
            case IDENTITY:
                drawPhoneChip(c, w, h);
                break;
            case HEALTH_ASSIST:
                drawHealthAssist(c, w, h);
                break;
            case NOW_SUITE:
                drawNowSuite(c, w, h);
                break;
            case MORE_AI:
                drawMoreAi(c, w, h);
                break;
            case AI_XML_PATCH:
                drawAiXmlPatch(c, w, h);
                break;
        }
    }

    private void drawAiSelect(Canvas c, float w, float h) {
        strokePaint.setColor(Color.WHITE);
        strokePaint.setStrokeWidth(w * 0.068f);
        float p = w * 0.25f;
        float len = w * 0.16f;
        // Four rounded corner brackets
        c.drawLine(p, p + len, p, p, strokePaint);
        c.drawLine(p, p, p + len, p, strokePaint);
        c.drawLine(w - p - len, p, w - p, p, strokePaint);
        c.drawLine(w - p, p, w - p, p + len, strokePaint);
        c.drawLine(p, h - p - len, p, h - p, strokePaint);
        c.drawLine(p, h - p, p + len, h - p, strokePaint);
        c.drawLine(w - p - len, h - p, w - p, h - p, strokePaint);
        c.drawLine(w - p, h - p - len, w - p, h - p, strokePaint);
        // Center 4-point star
        drawStar(c, w * 0.5f, h * 0.5f, w * 0.14f, fgPaint);
    }

    private void drawWritingTranscript(Canvas c, float w, float h) {
        // Left: crisp diagonal pen/spark; Right: 3 vertical transcript audio bars
        strokePaint.setColor(Color.WHITE);
        strokePaint.setStrokeWidth(w * 0.07f);
        c.drawLine(w * 0.24f, h * 0.68f, w * 0.48f, h * 0.34f, strokePaint);
        fgPaint.setColor(Color.WHITE);
        drawStar(c, w * 0.31f, h * 0.31f, w * 0.095f, fgPaint);
        // 3 waveform bars
        c.drawLine(w * 0.58f, h * 0.44f, w * 0.58f, h * 0.66f, strokePaint);
        c.drawLine(w * 0.68f, h * 0.32f, w * 0.68f, h * 0.72f, strokePaint);
        c.drawLine(w * 0.78f, h * 0.48f, w * 0.78f, h * 0.62f, strokePaint);
    }

    private void drawEraser(Canvas c, float w, float h) {
        c.save();
        c.rotate(-35f, w * 0.5f, h * 0.5f);
        RectF body = new RectF(w * 0.24f, h * 0.36f, w * 0.76f, h * 0.64f);
        fgPaint.setColor(Color.WHITE);
        c.drawRoundRect(body, w * 0.08f, w * 0.08f, fgPaint);
        accentPaint.setColor(0x55F43F5E);
        c.drawRect(w * 0.46f, h * 0.36f, w * 0.51f, h * 0.64f, accentPaint);
        c.restore();
        // Little sparkle accent top-right
        drawStar(c, w * 0.72f, h * 0.26f, w * 0.09f, fgPaint);
    }

    private void drawCameraAssistantTorch(Canvas c, float w, float h) {
        // Matches Samsung Camera Assistant slider + camera body feel
        fgPaint.setColor(Color.WHITE);
        RectF cam = new RectF(w * 0.38f, h * 0.26f, w * 0.78f, h * 0.56f);
        c.drawRoundRect(cam, w * 0.08f, w * 0.08f, fgPaint);
        accentPaint.setColor(0xFF1D4ED8);
        c.drawCircle(w * 0.58f, h * 0.41f, w * 0.09f, accentPaint);

        // Vertical left slider track + mint knob
        strokePaint.setColor(0x99FFFFFF);
        strokePaint.setStrokeWidth(w * 0.06f);
        c.drawLine(w * 0.25f, h * 0.25f, w * 0.25f, h * 0.75f, strokePaint);
        accentPaint.setColor(0xFF5EEAD4);
        c.drawCircle(w * 0.25f, h * 0.52f, w * 0.075f, accentPaint);

        // Bottom horizontal slider + coral/pink knob
        c.drawLine(w * 0.40f, h * 0.72f, w * 0.78f, h * 0.72f, strokePaint);
        accentPaint.setColor(0xFFF472B6);
        c.drawCircle(w * 0.62f, h * 0.72f, w * 0.075f, accentPaint);
    }

    private void drawHeadlinePill(Canvas c, float w, float h) {
        fgPaint.setColor(Color.WHITE);
        RectF pill = new RectF(w * 0.18f, h * 0.34f, w * 0.82f, h * 0.66f);
        c.drawRoundRect(pill, h * 0.16f, h * 0.16f, fgPaint);
        accentPaint.setColor(0xFF387AFF);
        c.drawCircle(w * 0.33f, h * 0.5f, w * 0.065f, accentPaint);
        RectF bar = new RectF(w * 0.45f, h * 0.455f, w * 0.71f, h * 0.545f);
        c.drawRoundRect(bar, w * 0.045f, w * 0.045f, accentPaint);
    }

    private void drawAppsGrid(Canvas c, float w, float h) {
        fgPaint.setColor(Color.WHITE);
        float s = w * 0.22f;
        float r = w * 0.065f;
        float g = w * 0.08f;
        float x0 = w * 0.5f - s - g * 0.5f;
        float x1 = w * 0.5f + g * 0.5f;
        float y0 = h * 0.5f - s - g * 0.5f;
        float y1 = h * 0.5f + g * 0.5f;
        c.drawRoundRect(x0, y0, x0 + s, y0 + s, r, r, fgPaint);
        c.drawRoundRect(x1, y0, x1 + s, y0 + s, r, r, fgPaint);
        c.drawRoundRect(x0, y1, x0 + s, y1 + s, r, r, fgPaint);
        accentPaint.setColor(0xCCFFFFFF);
        c.drawRoundRect(x1, y1, x1 + s, y1 + s, r, r, accentPaint);
    }

    private void drawCameraLens(Canvas c, float cx, float cy, float w) {
        fgPaint.setColor(Color.WHITE);
        RectF body = new RectF(w * 0.22f, w * 0.28f, w * 0.78f, w * 0.72f);
        c.drawRoundRect(body, w * 0.10f, w * 0.10f, fgPaint);
        accentPaint.setColor(0xFF18181B);
        c.drawCircle(cx, cy, w * 0.13f, accentPaint);
        fgPaint.setColor(0xFF60A5FA);
        c.drawCircle(cx - w * 0.03f, cy - w * 0.03f, w * 0.035f, fgPaint);
    }

    private void drawPhoneChip(Canvas c, float w, float h) {
        strokePaint.setColor(Color.WHITE);
        strokePaint.setStrokeWidth(w * 0.065f);
        RectF phone = new RectF(w * 0.30f, h * 0.19f, w * 0.70f, h * 0.81f);
        c.drawRoundRect(phone, w * 0.09f, w * 0.09f, strokePaint);
        fgPaint.setColor(Color.WHITE);
        c.drawCircle(w * 0.5f, h * 0.29f, w * 0.032f, fgPaint);
    }

    private void drawHealthAssist(Canvas c, float w, float h) {
        // Crisp white heart + top-right AI sparkle
        fgPaint.setColor(Color.WHITE);
        Path heart = new Path();
        float hx = w * 0.45f;
        float hy = h * 0.55f;
        float s = w * 0.23f;
        heart.moveTo(hx, hy + s * 0.92f);
        heart.cubicTo(hx - s * 1.15f, hy + s * 0.18f, hx - s * 1.10f, hy - s * 0.88f, hx - s * 0.42f, hy - s * 0.88f);
        heart.cubicTo(hx - s * 0.12f, hy - s * 0.88f, hx, hy - s * 0.56f, hx, hy - s * 0.40f);
        heart.cubicTo(hx, hy - s * 0.56f, hx + s * 0.12f, hy - s * 0.88f, hx + s * 0.42f, hy - s * 0.88f);
        heart.cubicTo(hx + s * 1.10f, hy - s * 0.88f, hx + s * 1.15f, hy + s * 0.18f, hx, hy + s * 0.92f);
        heart.close();
        c.drawPath(heart, fgPaint);
        drawStar(c, w * 0.74f, h * 0.28f, w * 0.11f, fgPaint);
    }

    private void drawNowSuite(Canvas c, float w, float h) {
        // Horizon line, rising sun dome, subtle shimmer line, and AI sparkle
        strokePaint.setColor(Color.WHITE);
        strokePaint.setStrokeWidth(w * 0.065f);
        float hy = h * 0.64f;
        c.drawLine(w * 0.20f, hy, w * 0.80f, hy, strokePaint);
        strokePaint.setColor(0xAAFFFFFF);
        strokePaint.setStrokeWidth(w * 0.055f);
        c.drawLine(w * 0.32f, h * 0.75f, w * 0.68f, h * 0.75f, strokePaint);

        fgPaint.setColor(Color.WHITE);
        float r = w * 0.18f;
        RectF sun = new RectF(w * 0.46f - r, hy - r, w * 0.46f + r, hy + r);
        c.drawArc(sun, 180f, 180f, true, fgPaint);
        drawStar(c, w * 0.71f, h * 0.30f, w * 0.115f, fgPaint);
    }

    private void drawMoreAi(Canvas c, float w, float h) {
        // Ocean globe + wave meridian + top-right AI sparkle
        float gx = w * 0.46f;
        float gy = h * 0.54f;
        float gr = w * 0.24f;
        strokePaint.setColor(Color.WHITE);
        strokePaint.setStrokeWidth(w * 0.062f);
        c.drawCircle(gx, gy, gr, strokePaint);

        // Vertical meridian ellipse
        strokePaint.setStrokeWidth(w * 0.048f);
        RectF meridian = new RectF(gx - gr * 0.46f, gy - gr, gx + gr * 0.46f, gy + gr);
        c.drawOval(meridian, strokePaint);

        // Gentle horizontal wave/equator across globe
        Path wave = new Path();
        wave.moveTo(gx - gr, gy);
        wave.quadTo(gx - gr * 0.45f, gy - gr * 0.28f, gx, gy);
        wave.quadTo(gx + gr * 0.45f, gy + gr * 0.28f, gx + gr, gy);
        c.drawPath(wave, strokePaint);

        fgPaint.setColor(Color.WHITE);
        drawStar(c, w * 0.75f, h * 0.26f, w * 0.11f, fgPaint);
    }

    private void drawAiXmlPatch(Canvas c, float w, float h) {
        // Document / chip silhouette with XML lines + bright AI sparkle
        fgPaint.setColor(Color.WHITE);
        RectF doc = new RectF(w * 0.22f, h * 0.22f, w * 0.66f, h * 0.78f);
        c.drawRoundRect(doc, w * 0.09f, w * 0.09f, fgPaint);

        // Subtle indigo code/tag stripes inside document
        accentPaint.setColor(0xFF4F46E5);
        c.drawRoundRect(w * 0.30f, h * 0.36f, w * 0.56f, h * 0.43f, w * 0.03f, w * 0.03f, accentPaint);
        c.drawRoundRect(w * 0.30f, h * 0.50f, w * 0.58f, h * 0.57f, w * 0.03f, w * 0.03f, accentPaint);
        c.drawRoundRect(w * 0.30f, h * 0.64f, w * 0.48f, h * 0.71f, w * 0.03f, w * 0.03f, accentPaint);

        // Crisp AI sparkle at upper-right
        drawStar(c, w * 0.75f, h * 0.31f, w * 0.12f, fgPaint);
    }

    private void drawStar(Canvas c, float cx, float cy, float r, Paint p) {
        star.rewind();
        float k = r * 0.5f;
        star.moveTo(cx, cy - r);
        star.quadTo(cx + k * 0.4f, cy - k * 0.4f, cx + r, cy);
        star.quadTo(cx + k * 0.4f, cy + k * 0.4f, cx, cy + r);
        star.quadTo(cx - k * 0.4f, cy + k * 0.4f, cx - r, cy);
        star.quadTo(cx - k * 0.4f, cy - k * 0.4f, cx, cy - r);
        star.close();
        c.drawPath(star, p);
    }

    private static int dp(Context ctx, int dp) {
        return Math.round(dp * ctx.getResources().getDisplayMetrics().density);
    }
}
