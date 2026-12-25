package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

/**
 * Authentic SESL9 preference row presenting a primary or secondary pill CTA wrapped in
 * {@link AiGlowButtonFrame} ({@link AiGlowButtonFrame.Style#GEMINI} or {@link AiGlowButtonFrame.Style#MUSIC}).
 */
final class GlowActionButtonPreference extends Preference {
    private AiGlowButtonFrame.Style glowStyle;
    private String buttonLabel;
    @Nullable private String captionText;
    private boolean primaryStyle;
    private boolean buttonEnabled = true;
    @Nullable private Runnable onAction;

    GlowActionButtonPreference(Context ctx, AiGlowButtonFrame.Style glowStyle,
                               String buttonLabel, @Nullable String captionText,
                               boolean primaryStyle, @Nullable Runnable onAction) {
        super(ctx);
        this.glowStyle = glowStyle == null ? AiGlowButtonFrame.Style.GEMINI : glowStyle;
        this.buttonLabel = buttonLabel == null ? "" : buttonLabel;
        this.captionText = captionText;
        this.primaryStyle = primaryStyle;
        this.onAction = onAction;
        setPersistent(false);
        setSelectable(false);
        setLayoutResource(R.layout.pref_glow_action_button);
    }

    void updateButton(String label, @Nullable String caption, boolean enabled, @Nullable Runnable action) {
        this.buttonLabel = label == null ? "" : label;
        this.captionText = caption;
        this.buttonEnabled = enabled;
        this.onAction = action;
        notifyChanged();
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        Context ctx = getContext();
        if (holder.itemView instanceof ViewGroup) {
            ((ViewGroup) holder.itemView).setClipChildren(false);
            ((ViewGroup) holder.itemView).setClipToPadding(false);
        }
        FrameLayout host = (FrameLayout) holder.findViewById(R.id.glow_pref_btn_host);
        if (host != null) {
            host.setClipChildren(false);
            host.setClipToPadding(false);
            host.removeAllViews();
            AppCompatButton btn = (AppCompatButton) LayoutInflater.from(ctx).inflate(
                    primaryStyle ? R.layout.view_sesl_btn_primary : R.layout.view_sesl_btn_secondary,
                    host, false);
            btn.setText(buttonLabel);
            btn.setEnabled(buttonEnabled && onAction != null);
            btn.setAlpha(buttonEnabled ? 1.0f : 0.55f);
            if (primaryStyle) {
                SeslDesignHelper.applyPrimaryPill(btn);
            } else {
                SeslDesignHelper.applySecondaryPill(btn);
            }
            btn.setOnClickListener(v -> {
                if (!buttonEnabled || onAction == null) return;
                OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                onAction.run();
            });
            AiGlowButtonFrame frame = new AiGlowButtonFrame(ctx, glowStyle, AiGlowButtonFrame.DEFAULT_GLOW_PAD_DP);
            frame.setWrappedButton(btn, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            host.addView(frame, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            frame.refreshGlowEnabled();
        }
        TextView cap = (TextView) holder.findViewById(R.id.glow_pref_caption);
        if (cap != null) {
            if (captionText != null && !captionText.isEmpty()) {
                cap.setVisibility(View.VISIBLE);
                cap.setText(captionText);
            } else {
                cap.setVisibility(View.GONE);
            }
        }
    }
}
