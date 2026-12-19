package uk.localresearch.oneuimodule2;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import androidx.appcompat.widget.SwitchCompat;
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
                pillActive = 0xFF414144;
                segTrack = 0xFF17171A;
                segSelected = 0xFF2E2E33;
                divider = 0xA63A3A3D;
                textPrimary = 0xFFFCFCFF;
                textBody = 0xFFCCCCCE;
                textSecondary = 0xFFA3A3A7;
                accent = 0xFF387AFF;
                accentText = 0xFFF1F1F3;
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
                pillActive = 0xFFDBDBDE;
                segTrack = 0xFFEBEBEF;
                segSelected = 0xFFDADAE0;
                divider = 0xFFE4E4E7;
                textPrimary = 0xFF010102;
                textBody = 0xFF4D4D52;
                textSecondary = 0xFF636368;
                accent = 0xFF387AFF;
                accentText = 0xFF242426;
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

    static boolean isReduceMotion(Context ctx) {
        if (ctx == null) return false;
        try {
            return Settings.Global.getFloat(
                    ctx.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f) == 0f;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Subtle tactile press scale (0.985f -> 1.0f) without consuming clicks or buzzing on scroll touch-down. */
    static void applyPressFeedback(final View v, final boolean haptic) {
        if (v == null) return;
        v.setOnTouchListener((view, event) -> {
            if (event == null || !view.isEnabled()) return false;
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                if (!isReduceMotion(view.getContext())) {
                    view.animate().cancel();
                    view.animate().scaleX(0.985f).scaleY(0.985f)
                            .setDuration(90L)
                            .setInterpolator(new DecelerateInterpolator(1.6f))
                            .start();
                }
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                if (!isReduceMotion(view.getContext())) {
                    view.animate().cancel();
                    view.animate().scaleX(1.0f).scaleY(1.0f)
                            .setDuration(140L)
                            .setInterpolator(new DecelerateInterpolator(2.0f))
                            .start();
                }
            }
            return false;
        });
    }

    /** Crisp One UI 9.5 rounded emblem ImageView with hardware-clipped squircle outline. */
    static ImageView heroEmblem(Context ctx, int resId, int sizeDp, int cornerRadiusDp, String contentDesc) {
        ImageView iv = new ImageView(ctx);
        iv.setImageResource(resId);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setForceDarkAllowed(false);
        if (contentDesc != null) iv.setContentDescription(contentDesc);
        int sizePx = dp(ctx, sizeDp);
        final float radiusPx = dp(ctx, cornerRadiusDp);
        iv.setLayoutParams(new LinearLayout.LayoutParams(sizePx, sizePx));
        iv.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radiusPx);
            }
        });
        iv.setClipToOutline(true);
        return iv;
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
        GradientDrawable bg = roundedBg(ctx, t.focusBlock, 26);
        int strokePx = Math.max(1, Math.round(ctx.getResources().getDisplayMetrics().density * 0.75f));
        bg.setStroke(strokePx, t.dark ? 0x1AFFFFFF : 0x12000000);
        box.setBackground(bg);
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
        TextView tv = new androidx.appcompat.widget.AppCompatTextView(ctx);
        tv.setText(label);
        tv.setTextSize(13f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setTextColor(t.textSecondary);
        tv.setPadding(dp(ctx, 22), dp(ctx, 12), dp(ctx, 22), dp(ctx, 8));
        return tv;
    }

    static TextView statusPill(Context ctx, String text, int fgColor, int bgColor) {
        TextView tv = new androidx.appcompat.widget.AppCompatTextView(ctx);
        tv.setText(text);
        tv.setTextSize(11.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setTextColor(fgColor);
        tv.setBackground(roundedBg(ctx, bgColor, 99));
        tv.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4));
        tv.setSingleLine(true);
        return tv;
    }

    static TextView mutedPill(Context ctx, Tokens t, String text) {
        return statusPill(ctx, text, t.textSecondary, t.pill);
    }

    static TextView filterChip(Context ctx, Tokens t, String label, boolean selected, View.OnClickListener onClick) {
        TextView tv = new androidx.appcompat.widget.AppCompatTextView(ctx);
        tv.setText(label);
        tv.setTextSize(13f);
        tv.setTypeface(Typeface.create(selected ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        tv.setTextColor(selected ? t.accentText : t.textSecondary);
        tv.setBackground(rippleBg(ctx, selected ? t.pillActive : t.pill, t.ripple, 99));
        tv.setGravity(Gravity.CENTER);
        tv.setMinHeight(dp(ctx, 40));
        tv.setPadding(dp(ctx, 14), dp(ctx, 8), dp(ctx, 14), dp(ctx, 8));
        tv.setSingleLine(true);
        tv.setClickable(true);
        tv.setFocusable(true);
        tv.setContentDescription(label + (selected ? ", selected" : ""));
        tv.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TICK);
            if (onClick != null) onClick.onClick(v);
        });
        applyPressFeedback(tv, false);
        return tv;
    }

    static EditText searchBar(Context ctx, Tokens t, String hint, String initialText) {
        EditText et = new androidx.appcompat.widget.AppCompatEditText(ctx);
        et.setText(initialText == null ? "" : initialText);
        et.setHint(hint);
        et.setContentDescription(hint);
        et.setTextSize(14.5f);
        et.setTextColor(t.textPrimary);
        et.setHintTextColor(t.textSecondary);
        et.setBackground(roundedStrokeBg(ctx, t.focusBlock, t.divider, 24, 1));
        et.setPadding(dp(ctx, 16), dp(ctx, 11), dp(ctx, 16), dp(ctx, 11));
        et.setMinHeight(dp(ctx, 48));
        et.setSingleLine(true);
        return et;
    }

    static LinearLayout bannerCard(Context ctx, Tokens t, int bgColor, int titleColor, String title, String body) {
        LinearLayout card = focusBlock(ctx, t);
        card.setBackground(roundedBg(ctx, bgColor, 24));
        card.setPadding(dp(ctx, 18), dp(ctx, 14), dp(ctx, 18), dp(ctx, 14));
        TextView wt = new androidx.appcompat.widget.AppCompatTextView(ctx);
        wt.setText(title);
        wt.setTextSize(14.5f);
        wt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        wt.setTextColor(titleColor);
        card.addView(wt);
        if (body != null && !body.isEmpty()) {
            TextView ws = new androidx.appcompat.widget.AppCompatTextView(ctx);
            ws.setText(body);
            ws.setTextSize(12.5f);
            ws.setTextColor(t.textBody);
            ws.setPadding(0, dp(ctx, 4), 0, 0);
            card.addView(ws);
        }
        return card;
    }

    static TextView stadiumButton(Context ctx, Tokens t, String label, boolean primary, View.OnClickListener onClick) {
        TextView btn = new androidx.appcompat.widget.AppCompatTextView(ctx);
        btn.setText(label);
        btn.setTextSize(14.5f);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        btn.setGravity(Gravity.CENTER);
        btn.setMinHeight(dp(ctx, 48));
        btn.setPadding(dp(ctx, 20), dp(ctx, 12), dp(ctx, 20), dp(ctx, 12));
        btn.setTextColor(primary ? SeslDesignHelper.accentOnPrimaryColor(ctx, t.accentText) : t.textPrimary);
        btn.setBackground(rippleBg(ctx, primary ? t.accentText : t.pill, t.ripple, 99));
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            if (onClick != null) onClick.onClick(v);
        });
        applyPressFeedback(btn, false);
        return btn;
    }

    static TextView softAccentButton(Context ctx, Tokens t, String label, View.OnClickListener onClick) {
        TextView btn = new androidx.appcompat.widget.AppCompatTextView(ctx);
        btn.setText(label);
        btn.setTextSize(14.5f);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        btn.setGravity(Gravity.CENTER);
        btn.setMinHeight(dp(ctx, 48));
        btn.setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), dp(ctx, 12));
        btn.setTextColor(t.accentText);
        btn.setBackground(rippleBg(ctx, t.pillActive, t.ripple, 99));
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            if (onClick != null) onClick.onClick(v);
        });
        applyPressFeedback(btn, false);
        return btn;
    }

    static EditText styledEditText(Context ctx, Tokens t, String value, String hint, int inputType) {
        EditText et = new androidx.appcompat.widget.AppCompatEditText(ctx);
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
        int size = dp(ctx, 48);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        wrap.setLayoutParams(lp);
        wrap.setMinimumWidth(size);
        wrap.setMinimumHeight(size);
        wrap.setContentDescription(contentDesc);
        wrap.setClickable(true);
        wrap.setFocusable(true);
        wrap.setBackground(rippleBg(ctx, Color.TRANSPARENT, t.ripple, 99));
        wrap.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            if (onClick != null) onClick.onClick(v);
        });
        applyPressFeedback(wrap, false);

        VectorIconView icon = new VectorIconView(ctx, type, t.textPrimary);
        int icoSize = dp(ctx, 22);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(icoSize, icoSize, Gravity.CENTER);
        wrap.addView(icon, ilp);
        return wrap;
    }

    static LinearLayout categoryRow(Context ctx, Tokens t, SquircleIconView.Kind iconKind,
                                    String title, String subtitle, int subtitleColor,
                                    View.OnClickListener onClick) {
        return categoryRow(ctx, t, iconKind, title, subtitle, subtitleColor, false, null, onClick);
    }

    static LinearLayout categoryRow(Context ctx, Tokens t, SquircleIconView.Kind iconKind,
                                    String title, String subtitle, int subtitleColor,
                                    boolean dimmed, View.OnClickListener onClick) {
        return categoryRow(ctx, t, iconKind, title, subtitle, subtitleColor, dimmed, null, onClick);
    }

    static LinearLayout categoryRow(Context ctx, Tokens t, SquircleIconView.Kind iconKind,
                                    String title, String subtitle, int subtitleColor,
                                    boolean dimmed, String trailingBadge, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(ctx, 68));
        row.setPadding(dp(ctx, 18), dp(ctx, 12), dp(ctx, 18), dp(ctx, 12));
        row.setBackground(rippleBg(ctx, Color.TRANSPARENT, t.ripple, 0));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> {
            OneUiHaptics.play(v, dimmed ? OneUiHaptics.Effect.REJECT : OneUiHaptics.Effect.TAP);
            if (onClick != null) onClick.onClick(v);
        });
        applyPressFeedback(row, false);

        float contentAlpha = dimmed ? 0.56f : 1f;

        SquircleIconView badge = new SquircleIconView(ctx, iconKind, t.dark);
        badge.setAlpha(contentAlpha);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(ctx, 40), dp(ctx, 40));
        blp.setMarginEnd(dp(ctx, 14));
        row.addView(badge, blp);

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setAlpha(contentAlpha);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginEnd(dp(ctx, 10));

        TextView tvTitle = new androidx.appcompat.widget.AppCompatTextView(ctx);
        tvTitle.setText(title);
        tvTitle.setTextSize(16.5f);
        tvTitle.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        tvTitle.setTextColor(t.textPrimary);
        tvTitle.setMaxLines(1);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        textCol.addView(tvTitle);

        TextView tvSub = new androidx.appcompat.widget.AppCompatTextView(ctx);
        tvSub.setText(subtitle);
        tvSub.setTextSize(13f);
        tvSub.setTextColor(dimmed ? t.textBody : subtitleColor);
        tvSub.setMaxLines(2);
        tvSub.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(ctx, 2);
        textCol.addView(tvSub, slp);

        row.addView(textCol, tlp);

        if (trailingBadge != null && !trailingBadge.isEmpty()) {
            TextView pill = mutedPill(ctx, t, trailingBadge);
            pill.setAlpha(dimmed ? 0.78f : 1f);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            plp.setMarginEnd(dp(ctx, 8));
            row.addView(pill, plp);
        }

        VectorIconView chev = new VectorIconView(ctx, IconType.CHEVRON, t.textSecondary);
        chev.setAlpha(contentAlpha);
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
        row.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            if (onClick != null) onClick.onClick(v);
        });
        applyPressFeedback(row, false);

        LinearLayout textCol = new LinearLayout(ctx);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginEnd(dp(ctx, 10));

        TextView tvTitle = new androidx.appcompat.widget.AppCompatTextView(ctx);
        tvTitle.setText(title);
        tvTitle.setTextSize(16f);
        tvTitle.setTextColor(t.textPrimary);
        textCol.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new androidx.appcompat.widget.AppCompatTextView(ctx);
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

    static SwitchCompat switchRow(LinearLayout parent, Context ctx, Tokens t,
                            String title, String subtitle, boolean checked,
                            SwitchCompat.OnCheckedChangeListener listener) {
        return switchRow(parent, ctx, t, title, subtitle, checked, true, listener);
    }

    static SwitchCompat switchRow(LinearLayout parent, Context ctx, Tokens t,
                            String title, String subtitle, boolean checked,
                            boolean enabled, SwitchCompat.OnCheckedChangeListener listener) {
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

        TextView tvTitle = new androidx.appcompat.widget.AppCompatTextView(ctx);
        tvTitle.setText(title);
        tvTitle.setTextSize(16f);
        tvTitle.setTextColor(t.textPrimary);
        textCol.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new androidx.appcompat.widget.AppCompatTextView(ctx);
            tvSub.setText(subtitle);
            tvSub.setTextSize(13f);
            tvSub.setTextColor(t.textSecondary);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(ctx, 2);
            textCol.addView(tvSub, slp);
        }
        row.addView(textCol, tlp);

        SwitchCompat sw = new SwitchCompat(ctx);
        sw.setChecked(checked);
        sw.setEnabled(enabled);
        styleSwitch(sw, t);
        sw.setOnCheckedChangeListener((btn, isChecked) -> {
            OneUiHaptics.play(btn, isChecked ? OneUiHaptics.Effect.TOGGLE_ON : OneUiHaptics.Effect.TOGGLE_OFF);
            if (listener != null) listener.onCheckedChanged(btn, isChecked);
        });
        row.addView(sw);

        if (enabled) {
            row.setOnClickListener(v -> sw.toggle());
            applyPressFeedback(row, false);
        } else {
            row.setAlpha(0.48f);
            row.setClickable(false);
            row.setFocusable(false);
        }
        parent.addView(row);
        return sw;
    }

    static void styleSwitch(SwitchCompat sw, Tokens t) {
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        int trackOff = t.dark ? 0xFF4A4A50 : 0xFFC7C7CE;
        sw.setTrackTintList(new ColorStateList(states, new int[]{t.accentText, trackOff}));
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

        TextView left = new androidx.appcompat.widget.AppCompatTextView(ctx);
        left.setText(leftLabel);
        left.setGravity(Gravity.CENTER);
        left.setTextSize(14.5f);
        left.setMinHeight(dp(ctx, 42));
        left.setTypeface(Typeface.create(leftSelected ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        left.setTextColor(leftSelected ? t.textPrimary : t.textSecondary);
        left.setBackground(leftSelected ? roundedBg(ctx, t.segSelected, 99) : null);
        left.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TICK);
            onLeft.run();
        });
        applyPressFeedback(left, false);

        TextView right = new androidx.appcompat.widget.AppCompatTextView(ctx);
        right.setText(rightLabel);
        right.setGravity(Gravity.CENTER);
        right.setTextSize(14.5f);
        right.setMinHeight(dp(ctx, 42));
        right.setTypeface(Typeface.create(!leftSelected ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        right.setTextColor(!leftSelected ? t.textPrimary : t.textSecondary);
        right.setBackground(!leftSelected ? roundedBg(ctx, t.segSelected, 99) : null);
        right.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TICK);
            onRight.run();
        });
        applyPressFeedback(right, false);

        track.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        track.addView(right, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return track;
    }

    static LinearLayout detailTopBar(Context ctx, Tokens t, String title, Runnable onBack) {
        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(ctx, 8), dp(ctx, 8), dp(ctx, 18), dp(ctx, 8));

        bar.addView(iconButton(ctx, t, IconType.BACK, "Navigate back", v -> onBack.run()));

        TextView tv = new androidx.appcompat.widget.AppCompatTextView(ctx);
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
