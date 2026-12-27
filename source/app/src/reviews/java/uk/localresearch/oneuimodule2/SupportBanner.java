package uk.localresearch.oneuimodule2;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import java.util.ArrayList;

/** An optional, local link on the app's own scrolling page. Only a tap leaves the app. */
public final class SupportBanner implements DefaultLifecycleObserver,
        SharedPreferences.OnSharedPreferenceChangeListener {
    private static final String REVIEWS = "https://frankonedigital.com/reviews";
    private static final String VERIFIED = "verified";
    private static final String HIDDEN = "hidden";

    private final FrameLayout slot;
    private final ReviewLink row;
    private final SharedPreferences preferences, coffee, demo;

    private static SharedPreferences store(Context context, String prefix) {
        return context.getSharedPreferences(prefix + CoffeeCode.APP, Context.MODE_PRIVATE);
    }

    public static boolean enabled() { return true; }

    public static void refreshSupport(Activity host) { /* Local preferences only. */ }

    public static void attach(Fragment owner, FrameLayout slot) {
        if (slot.getChildAt(0) instanceof ReviewLink) return;
        SupportBanner link = new SupportBanner(owner.requireActivity(), slot);
        owner.getViewLifecycleOwner().getLifecycle().addObserver(link);
    }

    private SupportBanner(Activity host, FrameLayout slot) {
        this.slot = slot;
        preferences = store(host, "reviews_");
        coffee = store(host, "coffee_");
        demo = store(host, "demo_");
        row = new ReviewLink(host);
        row.setOnClickListener(v -> {
            if (slot.getVisibility() != View.VISIBLE) return;
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            open(host, REVIEWS);
        });
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(host, 50));
        params.leftMargin = params.rightMargin = host.getResources()
                .getDimensionPixelSize(R.dimen.oneui_card_margin_h);
        slot.addView(row, params);
        preferences.registerOnSharedPreferenceChangeListener(this);
        coffee.registerOnSharedPreferenceChangeListener(this);
        demo.registerOnSharedPreferenceChangeListener(this);
        update();
    }

    private void update() {
        boolean hidden = preferences.getBoolean(HIDDEN, false)
                || coffee.getBoolean(VERIFIED, false) || demo.getBoolean(VERIFIED, false);
        slot.setVisibility(hidden ? View.GONE : View.VISIBLE);
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        if (key == null || VERIFIED.equals(key) || HIDDEN.equals(key)) update();
    }

    @Override public void onDestroy(@NonNull LifecycleOwner owner) {
        preferences.unregisterOnSharedPreferenceChangeListener(this);
        coffee.unregisterOnSharedPreferenceChangeListener(this);
        demo.unregisterOnSharedPreferenceChangeListener(this);
        slot.removeView(row);
    }

    public static boolean options(Activity host) {
        if (host.isFinishing() || host.isDestroyed()) return true;
        SharedPreferences preferences = store(host, "reviews_");
        SharedPreferences demo = store(host, "demo_");
        boolean verified = store(host, "coffee_").getBoolean(VERIFIED, false);
        boolean preview = demo.getBoolean(VERIFIED, false);
        boolean hidden = preferences.getBoolean(HIDDEN, false);
        ArrayList<String> labels = new ArrayList<>();
        ArrayList<Runnable> actions = new ArrayList<>();
        labels.add(host.getString(R.string.review_tip));
        actions.add(() -> open(host, CoffeePrompt.URL));
        if (!verified && !preview) {
            labels.add(host.getString(hidden ? R.string.review_show : R.string.review_hide));
            actions.add(() -> preferences.edit().putBoolean(HIDDEN, !hidden).apply());
        }
        if (BuildConfig.LOCAL_SUPPORT_PREVIEW && !verified) {
            labels.add(host.getString(preview ? R.string.review_preview_off : R.string.review_preview_on));
            actions.add(() -> demo.edit().putBoolean(VERIFIED, !preview).apply());
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(host)
                .setTitle(R.string.review_options)
                .setItems(labels.toArray(new String[0]), (dialog, which) -> actions.get(which).run())
                .setNegativeButton(android.R.string.cancel, null);
        SeslGlassHelper.showGlassDialog(builder);
        return true;
    }

    private static void open(Activity host, String url) {
        try {
            host.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addCategory(Intent.CATEGORY_BROWSABLE));
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            Toast.makeText(host, R.string.review_no_browser, Toast.LENGTH_SHORT).show();
        }
    }

    private static int dp(Context context, int value) {
        return Math.round(context.getResources().getDisplayMetrics().density * value);
    }

    /** One focus target. Omit the visual byline before truncating the title on a narrow display. */
    private static final class ReviewLink extends AppCompatTextView {
        private final String title;
        private final SpannableString full;
        private boolean withByline;

        ReviewLink(Context context) {
            super(context);
            int primary = context.getColor(R.color.oneui_text_primary);
            int secondary = context.getColor(R.color.oneui_text_secondary);
            title = context.getString(R.string.review_title);
            full = new SpannableString(title + " · FrankOneDigital");
            full.setSpan(new ForegroundColorSpan(secondary), title.length(), full.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            full.setSpan(new RelativeSizeSpan(0.87f), title.length(), full.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            setContentDescription(full.toString());
            setTooltipText(full.toString());
            setText(title);
            setTextColor(primary);
            setTextSize(15);
            setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            setSingleLine(true);
            setEllipsize(TextUtils.TruncateAt.END);
            setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            setFocusable(true);
            setPaddingRelative(dp(context, 16), 0, dp(context, 16), 0);
            setCompoundDrawablePadding(dp(context, 10));
            setCompoundDrawablesRelative(
                    icon(context, dev.oneuiproject.oneui.R.drawable.ic_oui_news_outline, primary, 24),
                    null, icon(context, dev.oneuiproject.oneui.R.drawable.ic_oui_open, secondary, 20), null);
            Drawable surface = SeslDesignHelper.focusBlockDrawable(
                    context, context.getColor(R.color.oneui_surface), 26f);
            int ripple = (primary & 0x00FFFFFF) | 0x1F000000;
            setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), surface, null));
        }

        private static Drawable icon(Context context, int id, int color, int size) {
            Drawable drawable = context.getDrawable(id).mutate();
            drawable.setTint(color);
            drawable.setBounds(0, 0, dp(context, size), dp(context, size));
            return drawable;
        }

        @Override public CharSequence getAccessibilityClassName() { return Button.class.getName(); }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int room = MeasureSpec.getSize(widthSpec) - getCompoundPaddingLeft() - getCompoundPaddingRight();
            boolean fits = MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED
                    || Layout.getDesiredWidth(full, getPaint()) <= room;
            if (fits != withByline) {
                withByline = fits;
                setText(fits ? full : title);
            }
            super.onMeasure(widthSpec, heightSpec);
        }
    }
}
