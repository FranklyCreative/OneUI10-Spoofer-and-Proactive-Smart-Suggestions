package uk.localresearch.oneuimodule2;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.AnimatedVectorDrawable;
import android.graphics.drawable.AnimationDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Bottom sheet opened from a suggestion card, in the style of Samsung's Now Brief with our blue-teal colours:
 * deep navy gradient, big white headline, context line, frosted card with an animated sparkle + gradient title,
 * pencil button, gradient divider, shimmer bars while thinking, then pills whose stars burst in.
 */
public final class SuggestionSheetActivity extends Activity {
    static final String EXTRA_ID = "suggest_id";

    private static final int WHITE = 0xFFFFFFFF;
    private static final int WHITE_70 = 0xB3FFFFFF;
    private static final int WHITE_55 = 0x8CFFFFFF;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private int id;
    private long opened;
    private LinearLayout chips, bars;
    private TextView headline, subline, context, title, footer;
    private ImageView bigStar, cardStar, pencil;
    private AnimationDrawable bigAnim;
    private ObjectAnimator bigTwinkle;
    private int shownState = -1;

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        id = getIntent().getIntExtra(EXTRA_ID, 0);
        opened = System.currentTimeMillis();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(22), dp(20), dp(18));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF221A4D, 0xFF15163A, 0xFF0B1630});
        bg.setCornerRadius(dp(28));
        root.setBackground(bg);

        // Headline block: big animated Samsung sparkle, big white headline, white subline
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        bigStar = new ImageView(this);
        bigStar.setImageResource(R.drawable.sparkle_large);
        head.addView(bigStar, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout ht = new LinearLayout(this);
        ht.setOrientation(LinearLayout.VERTICAL);
        ht.setPadding(dp(12), 0, 0, 0);
        headline = text(24, WHITE, true);
        headline.setMaxLines(1);
        headline.setEllipsize(android.text.TextUtils.TruncateAt.END);
        subline = text(14, WHITE_70, false);
        subline.setMaxLines(2);
        subline.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ht.addView(headline);
        ht.addView(subline);
        head.addView(ht, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(head);

        // Context line above the card
        context = text(13, WHITE, false);
        LinearLayout.LayoutParams cxp = lp(ViewGroup.LayoutParams.MATCH_PARENT);
        cxp.topMargin = dp(18);
        cxp.leftMargin = dp(4);
        root.addView(context, cxp);

        // Frosted card
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(16));
        GradientDrawable frost = new GradientDrawable();
        frost.setColor(0x1AFFFFFF);
        frost.setCornerRadius(dp(28));
        frost.setStroke(dp(1), 0x2EFFFFFF);
        card.setBackground(frost);
        LinearLayout.LayoutParams cardp = lp(ViewGroup.LayoutParams.MATCH_PARENT);
        cardp.topMargin = dp(8);
        root.addView(card, cardp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        cardStar = new ImageView(this);
        top.addView(cardStar, new LinearLayout.LayoutParams(dp(20), dp(20)));
        title = text(16, WHITE, true);
        title.setMaxLines(1);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.leftMargin = dp(8);
        top.addView(title, tp);
        pencil = new ImageView(this);
        pencil.setImageResource(android.R.drawable.ic_menu_edit);
        pencil.setColorFilter(WHITE);
        pencil.setPadding(dp(8), dp(8), dp(8), dp(8));
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(0x33FFFFFF);
        pencil.setBackground(circle);
        pencil.setContentDescription("Open the conversation to write your own");
        top.addView(pencil, new LinearLayout.LayoutParams(dp(36), dp(36)));
        card.addView(top);

        View divider = new View(this);
        divider.setBackgroundResource(R.drawable.gai_accent_bar);
        LinearLayout.LayoutParams dvp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(2));
        dvp.topMargin = dp(12);
        card.addView(divider, dvp);

        bars = new LinearLayout(this);
        bars.setOrientation(LinearLayout.VERTICAL);
        ShimmerBarView b1 = new ShimmerBarView(this, 0);
        ShimmerBarView b2 = new ShimmerBarView(this, 180);
        LinearLayout.LayoutParams b1p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(14));
        b1p.topMargin = dp(14);
        bars.addView(b1, b1p);
        LinearLayout.LayoutParams b2p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(14));
        b2p.topMargin = dp(10);
        b2p.rightMargin = dp(110);
        bars.addView(b2, b2p);
        card.addView(bars, lp(ViewGroup.LayoutParams.MATCH_PARENT));

        chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cp = lp(ViewGroup.LayoutParams.MATCH_PARENT);
        cp.topMargin = dp(6);
        card.addView(chips, cp);

        footer = text(11, WHITE_55, false);
        footer.setPadding(dp(4), dp(12), 0, 0);
        root.addView(footer);

        setContentView(root);
        Window w = getWindow();
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        w.setBackgroundDrawableResource(android.R.color.transparent);
        WindowManager.LayoutParams wl = w.getAttributes();
        wl.y = dp(12);
        w.setAttributes(wl);
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(dp(10), 0, dp(10), 0);
        root.setLayoutParams(rp);
        render();
    }

    private TextView text(float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return t;
    }

    private LinearLayout.LayoutParams lp(int w) {
        return new LinearLayout.LayoutParams(w, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        id = intent.getIntExtra(EXTRA_ID, id);
        shownState = -1;
        render();
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        stopBigStar();
        super.onDestroy();
    }

    private void gradientTitle(String text) {
        title.setText(text);
        float w = title.getPaint().measureText(text);
        title.getPaint().setShader(new LinearGradient(0, 0, Math.max(1f, w), 0,
                new int[]{getColor(R.color.gai_blue), getColor(R.color.gai_cyan), getColor(R.color.gai_teal)},
                null, Shader.TileMode.CLAMP));
        title.invalidate();
    }

    private void plainTitle(String text) {
        title.getPaint().setShader(null);
        title.setTextColor(WHITE);
        title.setText(text);
    }

    private void render() {
        SuggestionStore.Entry e = SuggestionStore.get(id);
        if (e == null) {
            setThinking(false, false);
            headline.setText("Suggestions");
            subline.setText("");
            context.setText("This suggestion has expired.");
            plainTitle("Open the conversation to reply");
            pencil.setVisibility(View.GONE);
            chips.removeAllViews();
            footer.setText("");
            return;
        }
        headline.setText(e.who == null || e.who.isEmpty() ? (e.sourceLabel == null ? "Suggestions" : e.sourceLabel) : e.who);
        subline.setText(e.preview == null || e.preview.isEmpty() ? e.subtitle : "“" + e.preview + "”");
        context.setText(SuggestionNotifier.contextLine(e));
        pencil.setVisibility(e.contentIntent != null ? View.VISIBLE : View.GONE);
        pencil.setOnClickListener(v -> {
            try { e.contentIntent.send(); } catch (Throwable ignored) {}
            finish();
        });
        if (e.state == SuggestionStore.THINKING) {
            if (shownState != SuggestionStore.THINKING) {
                gradientTitle(e.isMessage ? "Writing replies…" : "Looking for suggestions…");
                chips.removeAllViews();
                footer.setText("Running on this phone. Nothing leaves the device.");
                setThinking(true, false);
                shownState = SuggestionStore.THINKING;
            }
            if (System.currentTimeMillis() - opened < 45_000) ui.postDelayed(this::render, 300);
            return;
        }
        if (e.state == SuggestionStore.FAILED) {
            setThinking(false, false);
            plainTitle("No suggestions this time");
            chips.removeAllViews();
            footer.setText("");
            shownState = e.state;
            return;
        }
        if (shownState == SuggestionStore.READY) return;
        boolean landedNow = shownState == SuggestionStore.THINKING;
        shownState = SuggestionStore.READY;
        setThinking(false, true);
        gradientTitle(e.title);
        chips.removeAllViews();
        List<TextView> added = new ArrayList<>();
        if (!e.replies.isEmpty()) {
            for (String r : e.replies) added.add(addReplyChip(e, r));
            footer.setText((e.canSend() || e.sourceKey != null ? "Tap to send, hold to copy" : "Tap to copy")
                    + " · " + ("gemma".equals(e.source) ? "Gemma 4 on device" : "Rules") + latency(e));
        } else {
            for (Suggestion s : e.actions) added.add(addActionChip(e, s));
            footer.setText(("gemma".equals(e.source) ? "Gemma 4 on device" : "Rules") + latency(e));
        }
        // Pills fade up in turn and their stars burst
        for (int i = 0; i < added.size(); i++) {
            TextView t = added.get(i);
            t.setAlpha(0f);
            t.setTranslationY(dp(8));
            t.animate().alpha(1f).translationY(0).setStartDelay((landedNow ? 60 : 0) + i * 90L).setDuration(260).start();
            final Drawable d = t.getCompoundDrawablesRelative()[0];
            if (d instanceof Animatable) ui.postDelayed(((Animatable) d)::start, (landedNow ? 60 : 0) + i * 90L);
        }
    }

    private static String latency(SuggestionStore.Entry e) {
        return e.latencyMs > 0 ? String.format(Locale.UK, " · %.1f s", e.latencyMs / 1000.0) : "";
    }

    /** Thinking: Samsung sparkle frames + twinkle on the big star, AVD twinkle loop on the card star, shimmer bars.
     *  Landed: the big star bursts once, then rests; the card star plays its burst. */
    private void setThinking(boolean on, boolean burst) {
        bars.setVisibility(on ? View.VISIBLE : View.GONE);
        if (on) {
            bigStar.setImageResource(R.drawable.sparkle_anim);
            if (bigStar.getDrawable() instanceof AnimationDrawable) {
                bigAnim = (AnimationDrawable) bigStar.getDrawable();
                bigAnim.setOneShot(false);
                bigStar.post(bigAnim::start);
            }
            if (bigTwinkle == null) {
                bigTwinkle = ObjectAnimator.ofPropertyValuesHolder(bigStar,
                        PropertyValuesHolder.ofFloat(View.SCALE_X, 0.9f, 1.06f),
                        PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.9f, 1.06f),
                        PropertyValuesHolder.ofFloat(View.ROTATION, -6f, 6f));
                bigTwinkle.setDuration(700);
                bigTwinkle.setRepeatCount(ValueAnimator.INFINITE);
                bigTwinkle.setRepeatMode(ValueAnimator.REVERSE);
                bigTwinkle.start();
            }
            cardStar.setImageResource(R.drawable.sparkle_twinkle);
            startAvd(cardStar.getDrawable());
        } else {
            stopBigStar();
            bigStar.setImageResource(R.drawable.sparkle_large);
            bigStar.setScaleX(1f); bigStar.setScaleY(1f); bigStar.setRotation(0f);
            if (burst) {
                bigStar.setScaleX(0.6f); bigStar.setScaleY(0.6f); bigStar.setRotation(-45f);
                bigStar.animate().scaleX(1f).scaleY(1f).rotation(0f).setDuration(520)
                        .setInterpolator(new OvershootInterpolator(2.2f)).start();
                cardStar.setImageResource(R.drawable.sparkle_burst);
                startAvd(cardStar.getDrawable());
            } else {
                cardStar.setImageResource(R.drawable.sparkle_vec);
            }
        }
    }

    private void startAvd(Drawable d) {
        if (d instanceof AnimatedVectorDrawable) {
            final AnimatedVectorDrawable a = (AnimatedVectorDrawable) d;
            cardStar.post(a::start);
        }
    }

    private void stopBigStar() {
        if (bigAnim != null) bigAnim.stop();
        bigAnim = null;
        if (bigTwinkle != null) bigTwinkle.cancel();
        bigTwinkle = null;
    }

    private TextView chip(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(14);
        t.setTextColor(WHITE);
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(0x2EFFFFFF);
        pill.setCornerRadius(dp(18));
        t.setBackground(pill);
        Drawable star = getDrawable(R.drawable.sparkle_burst).mutate();
        star.setBounds(0, 0, dp(16), dp(16));
        t.setCompoundDrawablesRelative(star, null, null, null);
        t.setCompoundDrawablePadding(dp(7));
        t.setMinHeight(dp(38));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(12), dp(8), dp(16), dp(8));
        t.setClickable(true);
        t.setFocusable(true);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(8);
        t.setLayoutParams(p);
        return t;
    }

    private TextView addReplyChip(SuggestionStore.Entry e, String reply) {
        TextView t = chip(reply);
        t.setOnClickListener(v -> {
            if (e.canSend() || e.sourceKey != null) {
                SuggestionActionReceiver.sendAsync(this, e, e.sourceKey, reply, null);
                done(e);
            } else {
                copy(reply);
                done(e);
            }
        });
        t.setOnLongClickListener(v -> { copy(reply); return true; });
        chips.addView(t);
        return t;
    }

    private TextView addActionChip(SuggestionStore.Entry e, Suggestion s) {
        TextView t = chip(s.actionLabel + (s.body.isEmpty() ? "" : "  ·  " + NotifContext.clip(s.body, 60)));
        t.setOnClickListener(v -> {
            Intent i = new Intent(this, SuggestionActionReceiver.class)
                    .setAction(SuggestionActionReceiver.ACTION)
                    .putExtra(SuggestionActionReceiver.EXTRA_KIND, s.actionKind)
                    .putExtra(SuggestionActionReceiver.EXTRA_DATA, s.actionData)
                    .putExtra(SuggestionActionReceiver.EXTRA_NID, e.id);
            sendBroadcast(i);
            finish();
        });
        chips.addView(t);
        return t;
    }

    private void copy(String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Reply", text));
        Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
    }

    private void done(SuggestionStore.Entry e) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(e.id);
        SuggestionStore.remove(e.id);
        finish();
    }
}
