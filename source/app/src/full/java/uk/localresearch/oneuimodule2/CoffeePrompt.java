package uk.localresearch.oneuimodule2;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.appcompat.widget.TooltipCompat;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;

/**
 * Full-edition only Buy Me a Coffee corner toolbar button and respectful startup prompt.
 * Stores dismissal and cooldown state strictly in private "coffee_prompt" preferences
 * so existing module spoof preferences, restarts, and backups remain untouched.
 */
public final class CoffeePrompt extends DialogFragment {
    static final String URL = "https://buymeacoffee.com/frankonedigital";
    static final String PREFS = "coffee_prompt";
    static final long COOLDOWN_MS = CoffeePromptPolicy.COOLDOWN_MS;

    private static final String TAG = "oneui_coffee_prompt";
    private static final String ARG_STARTUP = "startup";
    private static final String KEY_DISMISSED = "dismissed";
    private static final String KEY_LAST_SHOWN = "last_shown";

    private static final int BRAND_YELLOW = 0xFFFFDD00;
    private static final int BRAND_INK = 0xFF0D0C22;
    private static final int STROKE_LIGHT = 0x2E0D0C22;
    private static final int STROKE_DARK = 0x40FFFFFF;
    private static final int RIPPLE_INK = 0x260D0C22;

    private static boolean shownThisSession = false;

    static boolean shouldShowOnStartup(boolean dismissedForever, boolean shownInSession,
                                       long lastShownMs, long nowMs) {
        return CoffeePromptPolicy.shouldShowOnStartup(dismissedForever, shownInSession, lastShownMs, nowMs);
    }

    static boolean showOnStartupIfEligible(SettingsActivity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return false;
        if (SupportBanner.adFree(activity)) return false;
        FragmentManager fm = activity.getSupportFragmentManager();
        if (fm.isStateSaved()) return false;
        if (fm.findFragmentByTag(TAG) != null) return true;

        SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        boolean eligible = shouldShowOnStartup(
                prefs.getBoolean(KEY_DISMISSED, false),
                shownThisSession,
                prefs.getLong(KEY_LAST_SHOWN, 0L),
                now);
        if (!eligible) return false;

        shownThisSession = true;
        prefs.edit().putLong(KEY_LAST_SHOWN, now).apply();
        newInstance(true).show(fm, TAG);
        return true;
    }

    static void showManual(SettingsActivity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        FragmentManager fm = activity.getSupportFragmentManager();
        if (fm.isStateSaved() || fm.findFragmentByTag(TAG) != null) return;
        if (!SupportBanner.options(activity)) newInstance(false).show(fm, TAG);
    }

    private static CoffeePrompt newInstance(boolean startup) {
        CoffeePrompt frag = new CoffeePrompt();
        Bundle args = new Bundle();
        args.putBoolean(ARG_STARTUP, startup);
        frag.setArguments(args);
        return frag;
    }

    static View buildToolbarButton(SettingsActivity activity) {
        int touchSize = dp(activity, 48);
        int badgeSize = dp(activity, 34);
        int iconSize = dp(activity, 22);
        int stroke = Math.max(1, dp(activity, 1));
        boolean dark = SeslDesignHelper.isDarkMode(activity);

        FrameLayout container = new FrameLayout(activity);
        container.setLayoutParams(new FrameLayout.LayoutParams(touchSize, touchSize));
        container.setClickable(true);
        container.setFocusable(true);
        String label = activity.getString(R.string.coffee_title);
        container.setContentDescription(label);
        TooltipCompat.setTooltipText(container, label);

        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setShape(GradientDrawable.OVAL);
        badgeBg.setColor(BRAND_YELLOW);
        badgeBg.setStroke(stroke, dark ? STROKE_DARK : STROKE_LIGHT);

        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(Color.WHITE);

        FrameLayout badge = new FrameLayout(activity);
        badge.setBackground(new RippleDrawable(ColorStateList.valueOf(RIPPLE_INK), badgeBg, mask));
        badge.setElevation(dp(activity, 1));

        ImageView icon = new ImageView(activity);
        icon.setImageResource(R.drawable.ic_buy_me_coffee);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER);
        badge.addView(icon, iconLp);

        FrameLayout.LayoutParams badgeLp = new FrameLayout.LayoutParams(badgeSize, badgeSize, Gravity.CENTER);
        container.setBackground(new CoffeeHalo(activity, container));
        container.addView(badge, badgeLp);
        container.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            showManual(activity);
        });
        return container;
    }

    private static int dp(Context ctx, int value) {
        return Math.round(ctx.getResources().getDisplayMetrics().density * value);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        Context ctx = requireContext();
        Bundle args = getArguments();
        boolean startup = args != null && args.getBoolean(ARG_STARTUP, false);
        boolean dark = SeslDesignHelper.isDarkMode(ctx);
        int stroke = Math.max(1, dp(ctx, 1));

        ScrollView scroll = new ScrollView(ctx);
        LinearLayout column = new LinearLayout(ctx);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        column.setPadding(dp(ctx, 24), dp(ctx, 24), dp(ctx, 24), dp(ctx, 12));
        scroll.addView(column);

        // Prominent brand medallion
        GradientDrawable medallionBg = new GradientDrawable();
        medallionBg.setShape(GradientDrawable.OVAL);
        medallionBg.setColor(BRAND_YELLOW);
        medallionBg.setStroke(stroke, dark ? STROKE_DARK : STROKE_LIGHT);

        FrameLayout medallion = new FrameLayout(ctx);
        medallion.setBackground(medallionBg);
        ImageView medallionIcon = new ImageView(ctx);
        medallionIcon.setImageResource(R.drawable.ic_buy_me_coffee);
        medallionIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        medallionIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        medallion.addView(medallionIcon,
                new FrameLayout.LayoutParams(dp(ctx, 40), dp(ctx, 40), Gravity.CENTER));
        column.addView(medallion, new LinearLayout.LayoutParams(dp(ctx, 64), dp(ctx, 64)));

        TextView title = new AppCompatTextView(ctx);
        title.setText(R.string.coffee_popup_title);
        title.setTextSize(22);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(ctx.getColor(R.color.oneui_text_primary));
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = dp(ctx, 16);
        column.addView(title, titleLp);

        TextView body = new AppCompatTextView(ctx);
        body.setText(R.string.coffee_popup_body);
        body.setTextSize(15);
        body.setLineSpacing(dp(ctx, 3), 1f);
        body.setTextColor(ctx.getColor(R.color.oneui_text_secondary));
        body.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = dp(ctx, 10);
        column.addView(body, bodyLp);

        // High-contrast full-width yellow pill CTA
        GradientDrawable ctaBg = new GradientDrawable();
        ctaBg.setShape(GradientDrawable.RECTANGLE);
        ctaBg.setCornerRadius(dp(ctx, 24));
        ctaBg.setColor(BRAND_YELLOW);
        ctaBg.setStroke(stroke, dark ? STROKE_DARK : STROKE_LIGHT);

        GradientDrawable ctaMask = new GradientDrawable();
        ctaMask.setShape(GradientDrawable.RECTANGLE);
        ctaMask.setCornerRadius(dp(ctx, 24));
        ctaMask.setColor(Color.WHITE);

        LinearLayout cta = new LinearLayout(ctx);
        cta.setOrientation(LinearLayout.HORIZONTAL);
        cta.setGravity(Gravity.CENTER);
        cta.setMinimumHeight(dp(ctx, 48));
        cta.setPadding(dp(ctx, 20), dp(ctx, 12), dp(ctx, 20), dp(ctx, 12));
        cta.setBackground(new RippleDrawable(ColorStateList.valueOf(RIPPLE_INK), ctaBg, ctaMask));
        cta.setClickable(true);
        cta.setFocusable(true);
        cta.setFilterTouchesWhenObscured(true);
        cta.setContentDescription(ctx.getString(R.string.coffee_cta));

        ImageView ctaIcon = new ImageView(ctx);
        ctaIcon.setImageResource(R.drawable.ic_buy_me_coffee);
        ctaIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ctaIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        cta.addView(ctaIcon, new LinearLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20)));

        TextView ctaLabel = new AppCompatTextView(ctx);
        ctaLabel.setText(R.string.coffee_cta);
        ctaLabel.setTextSize(15);
        ctaLabel.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        ctaLabel.setTextColor(BRAND_INK);
        LinearLayout.LayoutParams ctaLabelLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ctaLabelLp.setMarginStart(dp(ctx, 8));
        cta.addView(ctaLabel, ctaLabelLp);

        LinearLayout.LayoutParams ctaLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ctaLp.topMargin = dp(ctx, 20);
        column.addView(cta, ctaLp);

        cta.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.CONFIRM);
            // Opening a browser or a support menu does not confirm a purchase.
            // Only the explicit opt-out below changes the reminder preference.
            SettingsActivity act = getActivity() instanceof SettingsActivity ? (SettingsActivity) getActivity() : null;
            dismissAllowingStateLoss();
            if (act != null && (!SupportBanner.enabled() || !SupportBanner.options(act))) act.openUrl(URL);
        });

        AlertDialog.Builder builder = new AlertDialog.Builder(ctx).setView(scroll);
        if (startup) {
            builder.setNegativeButton(R.string.coffee_never, (d, w) ->
                    ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                            .edit().putBoolean(KEY_DISMISSED, true).apply());
            builder.setPositiveButton(R.string.coffee_later, null);
        } else {
            builder.setNegativeButton(R.string.coffee_close, null);
        }
        return builder.create();
    }

    @Override
    public void onStart() {
        super.onStart();
        if (getDialog() instanceof AlertDialog) {
            SeslGlassHelper.styleDialog((AlertDialog) getDialog());
        }
    }
}
