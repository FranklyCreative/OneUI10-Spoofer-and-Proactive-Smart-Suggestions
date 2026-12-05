package uk.localresearch.oneuimodule2;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/**
 * Shared Samsung One UI 9 / SESL9 visual tokens and pure Android View builders
 * matching ScreenRig's verified OneUiTheme palette and Samsung Galaxy Labs geometry.
 */
final class OneUiStyle {
    private OneUiStyle() {}

    static final class Tokens {
        final boolean dark;
        final int canvas;
        final int focusBlock;
        final int elevated;
        final int pill;
        final int pillActive;
        final int segTrack;
        final int segSelected;
        final int divider;
        final int textPrimary;
        final int textBody;
        final int textSecondary;
        final int accent;
        final int accentText;
        final int green;
        final int greenSoft;
        final int orange;
        final int orangeSoft;
        final int red;
        final int redSoft;
        final int ripple;

        Tokens(boolean dark) {
            this.dark = dark;
            if (dark) {
                canvas = 0xFF010102;
                focusBlock = 0xFF17171A;
                elevated = 0xFF252528;
                pill = 0xFF3A3A3D;
                pillActive = 0xFF233659;
                segTrack = 0xFF17171A;
                segSelected = 0xFF2E2E33;
                divider = 0xA63A3A3D;
                textPrimary = 0xFFFCFCFF;
                textBody = 0xFFCCCCCE;
                textSecondary = 0xFFA3A3A7;
                accent = 0xFF387AFF;
                accentText = 0xFF598FFF;
                green = 0xFF58DB9C;
                greenSoft = 0xFF143125;
                orange = 0xFFFC864C;
                orangeSoft = 0xFF382214;
                red = 0xFFF56962;
                redSoft = 0xFF38191A;
                ripple = 0x26FFFFFF;
            } else {
                canvas = 0xFFF3F3F5;
                focusBlock = 0xFFFCFCFF;
                elevated = 0xFFFFFFFF;
                pill = 0xFFE4E4E7;
                pillActive = 0xFFDCE8FF;
                segTrack = 0xFFEBEBEF;
                segSelected = 0xFFDADAE0;
                divider = 0xFFE4E4E7;
                textPrimary = 0xFF010102;
                textBody = 0xFF4D4D52;
                textSecondary = 0xFF636368;
                accent = 0xFF387AFF;
                accentText = 0xFF2E65D4;
                green = 0xFF11A85F;
                greenSoft = 0xFFE3F7EC;
                orange = 0xFFE65B17;
                orangeSoft = 0xFFFFEFE6;
                red = 0xFFD93E36;
                redSoft = 0xFFFDECEB;
                ripple = 0x1A000000;
            }
        }
    }

    enum IconType {
        WRENCH,
        GEAR,
        BACK,
        CHEVRON
    }

    static boolean isDark(Context ctx) {
        return (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    static Tokens tokens(Context ctx) {
        return new Tokens(isDark(ctx));
    }

    static int dp(Context ctx, int dp) {
        return Math.round(dp * ctx.getResources().getDisplayMetrics().density);
    }

    static void applyEdgeToEdge(Activity act, Tokens t) {
        Window w = act.getWindow();
        if (w == null) return;
        try {
            w.setDecorFitsSystemWindows(false);
            w.setStatusBarColor(Color.TRANSPARENT);
            w.setNavigationBarColor(Color.TRANSPARENT);
            if (Build.VERSION.SDK_INT >= 29) {
                w.setNavigationBarContrastEnforced(false);
            }
            WindowInsetsController ctrl = w.getInsetsController();
            if (ctrl != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                ctrl.setSystemBarsAppearance(t.dark ? 0 : mask, mask);
            }
        } catch (Throwable ignored) {}
    }

    static GradientDrawable roundedBg(Context ctx, int fillColor, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(fillColor);
        return gd;
    }

    static GradientDrawable roundedStrokeBg(Context ctx, int fillColor, int strokeColor, int radiusDp, int strokeDp) {
        GradientDrawable gd = roundedBg(ctx, fillColor, radiusDp);
        gd.setStroke(dp(ctx, strokeDp), strokeColor);
        return gd;
    }

    static RippleDrawable rippleBg(Context ctx, int fillColor, int rippleColor, int radiusDp) {
        GradientDrawable content = roundedBg(ctx, fillColor, radiusDp);
        GradientDrawable mask = roundedBg(ctx, Color.WHITE, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    static LinearLayout focusBlock(Context ctx, Tokens t) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(roundedBg(ctx, t.focusBlock, 26));
        box.setClipToOutline(true);
        box.setForceDarkAllowed(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 14);
        box.setLayoutParams(lp);
        return box;
    }

    static View indentedDivider(Context ctx, Tokens t, int startDp) {
        View v = new View(ctx);
        v.setBackgroundColor(t.divider);
        int h = Math.max(1, Math.round(ctx.getResources().getDisplayMetrics().density * 0.75f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, h);
        lp.setMarginStart(dp(ctx, startDp));
        lp.setMarginEnd(dp(ctx, 20));
        v.setLayoutParams(lp);
        return v;
    }

    static TextView sectionHeader(Context ctx, Tokens t, String label) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextSize(13f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setTextColor(t.textSecondary);
        tv.setPadding(dp(ctx, 22), dp(ctx, 12), dp(ctx, 22), dp(ctx, 8));
        return tv;
    }

    static TextView statusPill(Context ctx, String text, int fgColor, int bgColor) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(11.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setTextColor(fgColor);
        tv.setBackground(roundedBg(ctx, bgColor, 99));
        tv.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4));
        tv.setSingleLine(true);
        return tv;
    }

    static TextView stadiumButton(Context ctx, Tokens t, String label, boolean primary, View.OnClickListener onClick) {
        TextView btn = new TextView(ctx);
        btn.setText(label);
        btn.setTextSize(14.5f);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        btn.setGravity(Gravity.CENTER);
        btn.setMinHeight(dp(ctx, 48));
        btn.setPadding(dp(ctx, 20), dp(ctx, 12), dp(ctx, 20), dp(ctx, 12));
        btn.setTextColor(primary ? Color.WHITE : t.textPrimary);
        btn.setBackground(rippleBg(ctx, primary ? t.accent : t.pill, t.ripple, 99));
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setOnClickListener(onClick);
        return btn;
    }

    static EditText styledEditText(Context ctx, Tokens t, String value, String hint, int inputType) {
        EditText et = new EditText(ctx);
        et.setText(value == null ? "" : value);
        et.setHint(hint);
        et.setInputType(inputType);
        et.setTextSize(15f);
        et.setTextColor(t.textPrimary);
        et.setHintTextColor(t.textSecondary);
        et.setBackground(roundedStrokeBg(ctx, t.elevated, t.divider, 16, 1));
        et.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
        et.setMinHeight(dp(ctx, 48));
        et.setSingleLine(true);
        return et;
    }

    static View iconButton(Context ctx, Tokens t, IconType type, String contentDesc, View.OnClickListener onClick) {
        FrameLayout wrap = new FrameLayout(ctx);
        int size = dp(ctx, 44);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        wrap.setLayoutParams(lp);
        wrap.setContentDescription(contentDesc);
        wrap.setClickable(true);
        wrap.setFocusable(true);
        wrap.setBackground(rippleBg(ctx, Color.TRANSPARENT, t.ripple, 99));
        wrap.setOnClickListener(onClick);

        VectorIconView icon = new VectorIconView(ctx, type, t.textPrimary);
        int icoSize = dp(ctx, 22);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(icoSize, icoSize, Gravity.CENTER);
        wrap.addView(icon, ilp);
        return wrap;
    }

    static LinearLayout categoryRow(Context ctx, Tokens t, SquircleIconView.Kind iconKind,
                                    String title, String subtitle, int subtitleColor,
                                    View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(ctx, 68));
        row.setPadding(dp(ctx, 18), dp(ctx, 12), dp(ctx, 18), dp(ctx, 12));
        row.setBackground(rippleBg(ctx, Color.TRANSPARENT, t.ripple, 0));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(onClick);

        SquircleIconView badge = new SquircleIconView(ctx, iconKind, t.dark);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(ctx, 40), dp(ctx, 40));
        blp.setMarginEnd(dp(ctx, 14));
        row.addView(badge, blp);

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginEnd(dp(ctx, 10));

        TextView tvTitle = new TextView(ctx);
        tvTitle.setText(title);
        tvTitle.setTextSize(16.5f);
        tvTitle.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        tvTitle.setTextColor(t.textPrimary);
        tvTitle.setMaxLines(1);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(tvTitle);

        TextView tvSub = new TextView(ctx);
        tvSub.setText(subtitle);
        tvSub.setTextSize(13f);
        tvSub.setTextColor(subtitleColor);
        tvSub.setMaxLines(2);
        tvSub.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(ctx, 2);
        textCol.addView(tvSub, slp);

        row.addView(textCol, tlp);

        VectorIconView chev = new VectorIconView(ctx, IconType.CHEVRON, t.textSecondary);
        row.addView(chev, new LinearLayout.LayoutParams(dp(ctx, 18), dp(ctx, 18)));
        return row;
    }

    static LinearLayout actionRow(Context ctx, Tokens t, String title, String subtitle,
                                  String trailingPill, int pillFg, int pillBg,
                                  View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(ctx, 58));
        row.setPadding(dp(ctx, 20), dp(ctx, 13), dp(ctx, 18), dp(ctx, 13));
        row.setBackground(rippleBg(ctx, Color.TRANSPARENT, t.ripple, 0));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(onClick);

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginEnd(dp(ctx, 10));

        TextView tvTitle = new TextView(ctx);
        tvTitle.setText(title);
        tvTitle.setTextSize(16f);
        tvTitle.setTextColor(t.textPrimary);
        textCol.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(ctx);
            tvSub.setText(subtitle);
            tvSub.setTextSize(13f);
            tvSub.setTextColor(t.textSecondary);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(ctx, 2);
            textCol.addView(tvSub, slp);
        }
        row.addView(textCol, tlp);

        if (trailingPill != null && !trailingPill.isEmpty()) {
            TextView pill = statusPill(ctx, trailingPill, pillFg, pillBg);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            plp.setMarginEnd(dp(ctx, 8));
            row.addView(pill, plp);
        }

        VectorIconView chev = new VectorIconView(ctx, IconType.CHEVRON, t.textSecondary);
        row.addView(chev, new LinearLayout.LayoutParams(dp(ctx, 18), dp(ctx, 18)));
        return row;
    }

    static Switch switchRow(LinearLayout parent, Context ctx, Tokens t,
                            String title, String subtitle, boolean checked,
                            Switch.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(ctx, 60));
        row.setPadding(dp(ctx, 20), dp(ctx, 13), dp(ctx, 18), dp(ctx, 13));
        row.setBackground(rippleBg(ctx, Color.TRANSPARENT, t.ripple, 0));

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginEnd(dp(ctx, 12));

        TextView tvTitle = new TextView(ctx);
        tvTitle.setText(title);
        tvTitle.setTextSize(16f);
        tvTitle.setTextColor(t.textPrimary);
        textCol.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(ctx);
            tvSub.setText(subtitle);
            tvSub.setTextSize(13f);
            tvSub.setTextColor(t.textSecondary);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(ctx, 2);
            textCol.addView(tvSub, slp);
        }
        row.addView(textCol, tlp);

        Switch sw = new Switch(ctx);
        sw.setChecked(checked);
        styleSwitch(sw, t);
        if (listener != null) sw.setOnCheckedChangeListener(listener);
        row.addView(sw);

        row.setOnClickListener(v -> sw.toggle());
        parent.addView(row);
        return sw;
    }

    static void styleSwitch(Switch sw, Tokens t) {
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        int trackOff = t.dark ? 0xFF4A4A50 : 0xFFC7C7CE;
        sw.setTrackTintList(new ColorStateList(states, new int[]{t.accent, trackOff}));
        sw.setThumbTintList(new ColorStateList(states, new int[]{Color.WHITE, Color.WHITE}));
    }

    static LinearLayout segmentedToggle(Context ctx, Tokens t, String leftLabel, String rightLabel,
                                        boolean leftSelected, Runnable onLeft, Runnable onRight) {
        LinearLayout track = new LinearLayout(ctx);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBackground(roundedBg(ctx, t.segTrack, 99));
        int p = dp(ctx, 4);
        track.setPadding(p, p, p, p);
        track.setForceDarkAllowed(false);

        TextView left = new TextView(ctx);
        left.setText(leftLabel);
        left.setGravity(Gravity.CENTER);
        left.setTextSize(14.5f);
        left.setMinHeight(dp(ctx, 42));
        left.setTypeface(Typeface.create(leftSelected ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        left.setTextColor(leftSelected ? t.textPrimary : t.textSecondary);
        left.setBackground(leftSelected ? roundedBg(ctx, t.segSelected, 99) : null);
        left.setOnClickListener(v -> onLeft.run());

        TextView right = new TextView(ctx);
        right.setText(rightLabel);
        right.setGravity(Gravity.CENTER);
        right.setTextSize(14.5f);
        right.setMinHeight(dp(ctx, 42));
        right.setTypeface(Typeface.create(!leftSelected ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        right.setTextColor(!leftSelected ? t.textPrimary : t.textSecondary);
        right.setBackground(!leftSelected ? roundedBg(ctx, t.segSelected, 99) : null);
        right.setOnClickListener(v -> onRight.run());

        track.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        track.addView(right, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return track;
    }

    static LinearLayout detailTopBar(Context ctx, Tokens t, String title, Runnable onBack) {
        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(ctx, 8), dp(ctx, 8), dp(ctx, 18), dp(ctx, 8));

        bar.addView(iconButton(ctx, t, IconType.BACK, "Back", v -> onBack.run()));

        TextView tv = new TextView(ctx);
        tv.setText(title);
        tv.setTextSize(20f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setTextColor(t.textPrimary);
        tv.setMaxLines(1);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginStart(dp(ctx, 4));
        bar.addView(tv, lp);
        return bar;
    }

    /** Crisp thin-stroke One UI 9 vector icon view matching Galaxy Labs Wrench, Gear, Back, and Chevron. */
    private static final class VectorIconView extends View {
        private final IconType type;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        VectorIconView(Context ctx, IconType type, int color) {
            super(ctx);
            this.type = type;
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            setForceDarkAllowed(false);
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;
            paint.setStrokeWidth(Math.max(2f, w * 0.085f));
            path.reset();
            switch (type) {
                case CHEVRON:
                    paint.setStrokeWidth(Math.max(1.8f, w * 0.09f));
                    path.moveTo(w * 0.36f, h * 0.24f);
                    path.lineTo(w * 0.64f, h * 0.50f);
                    path.lineTo(w * 0.36f, h * 0.76f);
                    c.drawPath(path, paint);
                    break;
                case BACK:
                    path.moveTo(w * 0.60f, h * 0.22f);
                    path.lineTo(w * 0.32f, h * 0.50f);
                    path.lineTo(w * 0.60f, h * 0.78f);
                    c.drawPath(path, paint);
                    break;
                case WRENCH:
                    // Authentic open-jaw One UI diagonal spanner/wrench
                    float wx = w * 0.64f;
                    float wy = h * 0.36f;
                    float wr = w * 0.21f;
                    android.graphics.RectF jaw = new android.graphics.RectF(wx - wr, wy - wr, wx + wr, wy + wr);
                    c.drawArc(jaw, 15f, 250f, false, paint);
                    c.drawLine(wx + wr * 0.15f, wy - wr * 0.95f, wx - wr * 0.22f, wy - wr * 0.22f, paint);
                    c.drawLine(wx + wr * 0.95f, wy + wr * 0.15f, wx + wr * 0.22f, wy + wr * 0.22f, paint);
                    c.drawLine(wx - wr * 0.22f, wy - wr * 0.22f, wx + wr * 0.22f, wy + wr * 0.22f, paint);
                    c.drawLine(w * 0.20f, h * 0.80f, wx - wr * 0.72f, wy + wr * 0.72f, paint);
                    break;
                case GEAR:
                    float cx = w * 0.5f;
                    float cy = h * 0.5f;
                    float rInner = w * 0.13f;
                    float rMid = w * 0.28f;
                    float rOuter = w * 0.39f;
                    c.drawCircle(cx, cy, rInner, paint);
                    c.drawCircle(cx, cy, rMid, paint);
                    for (int i = 0; i < 8; i++) {
                        double a = i * Math.PI / 4.0;
                        float x0 = cx + (float) (Math.cos(a) * rMid);
                        float y0 = cy + (float) (Math.sin(a) * rMid);
                        float x1 = cx + (float) (Math.cos(a) * rOuter);
                        float y1 = cy + (float) (Math.sin(a) * rOuter);
                        c.drawLine(x0, y0, x1, y1, paint);
                    }
                    break;
            }
        }
    }
}
