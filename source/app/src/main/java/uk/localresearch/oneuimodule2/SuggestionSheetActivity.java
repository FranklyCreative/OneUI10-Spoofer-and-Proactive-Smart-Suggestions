package uk.localresearch.oneuimodule2;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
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
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Authentic SESL9 One UI 9 bottom sheet opened from a suggestion notification card.
 * Uses native SESL9 rounded dialog surface, One UI 9 DayNight colors, animated Galaxy AI sparkle,
 * shimmer bars while thinking, and native tactile reply/action chips compatible with
 * SuggestionActionReceiver, ReplySender, and SysUiBridge.
 */
public final class SuggestionSheetActivity extends AppCompatActivity {
    static final String EXTRA_ID = "suggest_id";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private int id;
    private long opened;
    private LinearLayout chips;
    private LinearLayout bars;
    private TextView headline;
    private TextView subline;
    private TextView context;
    private TextView title;
    private TextView footer;
    private ImageView bigStar;
    private ImageView cardStar;
    private View gradientBar;
    private ImageButton openBtn;
    private AnimationDrawable bigAnim;
    private ObjectAnimator bigTwinkle;
    private int shownState = -1;

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        supportRequestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.activity_suggestion_sheet);

        id = getIntent().getIntExtra(EXTRA_ID, 0);
        opened = System.currentTimeMillis();

        Window w = getWindow();
        if (w != null) {
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            WindowManager.LayoutParams wl = w.getAttributes();
            wl.width = ViewGroup.LayoutParams.MATCH_PARENT;
            w.setAttributes(wl);
            SeslGlassHelper.applyDialogWindowBlur(w, this);
        }

        View sheetCardRoot = findViewById(R.id.sheet_card_root);
        SeslGlassHelper.applyFrostedGlassSurface(sheetCardRoot, 26f, true);

        bigStar = findViewById(R.id.sheet_big_star);
        headline = findViewById(R.id.sheet_headline);
        subline = findViewById(R.id.sheet_subline);
        context = findViewById(R.id.sheet_context);
        cardStar = findViewById(R.id.sheet_card_star);
        gradientBar = findViewById(R.id.sheet_gradient_bar);
        title = findViewById(R.id.sheet_title);
        bars = findViewById(R.id.sheet_bars);
        chips = findViewById(R.id.sheet_chips);
        footer = findViewById(R.id.sheet_footer);
        openBtn = findViewById(R.id.sheet_open_btn);

        ImageButton closeBtn = findViewById(R.id.sheet_close_btn);
        if (closeBtn != null) {
            closeBtn.setOnClickListener(v -> {
                OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                finish();
            });
        }

        if (bars != null && bars.getChildCount() == 0) {
            ShimmerBarView b1 = new ShimmerBarView(this, 0);
            ShimmerBarView b2 = new ShimmerBarView(this, 180);
            LinearLayout.LayoutParams b1p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(14));
            b1p.topMargin = dp(14);
            bars.addView(b1, b1p);
            LinearLayout.LayoutParams b2p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(14));
            b2p.topMargin = dp(10);
            b2p.setMarginEnd(dp(110));
            bars.addView(b2, b2p);
        }

        render();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        id = intent.getIntExtra(EXTRA_ID, id);
        opened = System.currentTimeMillis();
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
                new int[]{
                        ContextCompat.getColor(this, R.color.gai_blue),
                        ContextCompat.getColor(this, R.color.gai_cyan),
                        ContextCompat.getColor(this, R.color.gai_teal)
                },
                null, Shader.TileMode.CLAMP));
        title.invalidate();
    }

    private void plainTitle(String text) {
        title.getPaint().setShader(null);
        title.setTextColor(ContextCompat.getColor(this, R.color.oneui_text_primary));
        title.setText(text);
    }

    private void render() {
        SuggestionStore.Entry e = SuggestionStore.get(id);
        if (e == null) {
            setThinking(false, false);
            headline.setText(getString(R.string.sheet_suggestions_title));
            subline.setText("");
            context.setText(getString(R.string.ui_this_suggestion_has_expired));
            plainTitle("Open the conversation to reply");
            openBtn.setVisibility(View.GONE);
            chips.removeAllViews();
            footer.setText("");
            return;
        }

        headline.setText(e.who == null || e.who.isEmpty()
                ? (e.sourceLabel == null ? getString(R.string.sheet_suggestions_title) : e.sourceLabel) : e.who);
        subline.setText(e.preview == null || e.preview.isEmpty() ? e.subtitle : "\u201c" + e.preview + "\u201d");
        context.setText(SuggestionNotifier.contextLine(e));

        openBtn.setVisibility(e.contentIntent != null ? View.VISIBLE : View.GONE);
        openBtn.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            try { e.contentIntent.send(); } catch (Throwable ignored) {}
            finish();
        });

        if (e.state == SuggestionStore.THINKING) {
            if (shownState != SuggestionStore.THINKING) {
                gradientTitle(e.isMessage ? "Writing replies\u2026" : "Looking for suggestions\u2026");
                chips.removeAllViews();
                footer.setText(AiRouter.isGemmaAvailableNow(this)
                        ? getString(R.string.ui_running_on_this_phone_nothing_leaves_the)
                        : getString(R.string.ui_generating_suggestion_gemma_4_first));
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
        setThinking(false, landedNow);
        // Restrict gradient strictly to the processing state; use calm native title once ready.
        plainTitle(e.title);
        chips.removeAllViews();

        boolean canDirectSend = e.canSend() || e.sourceKey != null;
        String engineTag = "chatgpt".equals(e.source)
                ? "ChatGPT fallback"
                : ("gemini".equals(e.source) ? "Gemini fallback"
                : ("gemma".equals(e.source) ? "Gemma 4 on device" : "Instant rules"));
        List<TextView> added = new ArrayList<>();
        if (!e.replies.isEmpty()) {
            for (String r : e.replies) added.add(addReplyChip(e, r, canDirectSend));
            footer.setText((canDirectSend
                    ? "Tap a reply to send directly \u00b7 Hold to copy without sending"
                    : "Tap a reply to copy and insert without sending")
                    + " \u00b7 " + engineTag + latency(e));
        } else {
            for (Suggestion s : e.actions) added.add(addActionChip(e, s));
            footer.setText(("chatgpt".equals(e.source) ? "Generated via ChatGPT fallback"
                    : ("gemini".equals(e.source) ? "Generated via Gemini fallback" : "Runs locally"))
                    + " \u00b7 " + engineTag + latency(e));
        }

        boolean reduceMotion = OneUiSparkleView.isReduceMotion(this);
        for (int i = 0; i < added.size(); i++) {
            TextView t = added.get(i);
            if (!reduceMotion) {
                t.setAlpha(0f);
                t.setTranslationY(dp(8));
                t.animate().alpha(1f).translationY(0)
                        .setStartDelay((landedNow ? 60 : 0) + i * 70L)
                        .setDuration(220)
                        .start();
            }
        }
    }

    private static String latency(SuggestionStore.Entry e) {
        return e.latencyMs > 0 ? String.format(Locale.UK, " · %.1f s", e.latencyMs / 1000.0) : "";
    }

    private void setThinking(boolean on, boolean burst) {
        bars.setVisibility(on ? View.VISIBLE : View.GONE);
        if (gradientBar != null) {
            if (on) {
                gradientBar.setVisibility(View.VISIBLE);
                gradientBar.setBackgroundResource(R.drawable.gai_accent_bar);
                gradientBar.setAlpha(0.85f);
            } else {
                gradientBar.setVisibility(View.VISIBLE);
                gradientBar.setBackgroundColor(ContextCompat.getColor(this, R.color.oneui_divider));
                gradientBar.setAlpha(1f);
            }
        }
        boolean reduceMotion = OneUiSparkleView.isReduceMotion(this);
        if (on) {
            bigAnim = SparkleFlavor.bindSheetBigStar(bigStar, true, reduceMotion);
            if (!reduceMotion && bigTwinkle == null) {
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
            if (!reduceMotion) startAvd(cardStar.getDrawable());
        } else {
            stopBigStar();
            Drawable cd = cardStar.getDrawable();
            if (cd instanceof Animatable) ((Animatable) cd).stop();
            SparkleFlavor.bindSheetBigStar(bigStar, false, reduceMotion);
            bigStar.setScaleX(1f);
            bigStar.setScaleY(1f);
            bigStar.setRotation(0f);
            if (burst && !reduceMotion) {
                bigStar.setScaleX(0.75f);
                bigStar.setScaleY(0.75f);
                bigStar.animate().scaleX(1f).scaleY(1f).setDuration(300)
                        .setInterpolator(new OvershootInterpolator(1.4f)).start();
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

    private TextView createChip(String text, int trailingIconRes) {
        TextView t = new androidx.appcompat.widget.AppCompatTextView(this);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        t.setTypeface(Typeface.create(getString(R.string.sesl_font_family_medium), Typeface.NORMAL));
        t.setTextColor(ContextCompat.getColor(this, R.color.oneui_text_primary));
        t.setBackgroundResource(R.drawable.sesl_sub_chip_bg);
        Drawable rawStar = ContextCompat.getDrawable(this, R.drawable.sparkle_vec);
        Drawable startDrawable = null;
        if (rawStar != null) {
            startDrawable = rawStar.mutate();
            startDrawable.setBounds(0, 0, dp(16), dp(16));
        }
        Drawable endDrawable = null;
        if (trailingIconRes != 0) {
            Drawable rawEnd = SeslDesignHelper.tintedIcon(this, trailingIconRes, R.color.oneui_text_secondary);
            if (rawEnd != null) {
                endDrawable = rawEnd;
                endDrawable.setBounds(0, 0, dp(16), dp(16));
            }
        }
        t.setCompoundDrawablesRelative(startDrawable, null, endDrawable, null);
        t.setCompoundDrawablePadding(dp(10));
        t.setMinHeight(dp(48));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(14), dp(10), dp(16), dp(10));
        t.setClickable(true);
        t.setFocusable(true);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(8);
        t.setLayoutParams(p);
        return t;
    }

    private TextView addReplyChip(SuggestionStore.Entry e, String reply, boolean canDirectSend) {
        TextView t = createChip(reply, canDirectSend ? R.drawable.ic_oui_send : R.drawable.ic_oui_copy);
        t.setContentDescription((canDirectSend ? "Send reply: " : "Copy reply: ") + reply);
        t.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.CONFIRM);
            if (canDirectSend) {
                SuggestionActionReceiver.sendAsync(this, e, e.sourceKey, reply, null);
                done(e);
            } else {
                copy(reply);
                done(e);
            }
        });
        t.setOnLongClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            copy(reply);
            return true;
        });
        chips.addView(t);
        return t;
    }

    private TextView addActionChip(SuggestionStore.Entry e, Suggestion s) {
        TextView t = createChip(s.actionLabel + (s.body.isEmpty() ? "" : "  \u00b7  " + NotifContext.clip(s.body, 60)), 0);
        t.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.CONFIRM);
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
