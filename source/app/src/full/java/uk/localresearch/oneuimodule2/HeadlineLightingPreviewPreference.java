package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.os.Build;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

/** SESL9 preference row that hosts the in-app Headline lighting preview. */
final class HeadlineLightingPreviewPreference extends Preference {
    private final AiPresenceEffectView.Preset preset;
    private final boolean geminiLiveGlow;
    private boolean still;

    void setStill(boolean value) {
        if (still!=value) {
            still=value;
            notifyChanged();
        }
    }

    HeadlineLightingPreviewPreference(Context ctx, AiPresenceEffectView.Preset preset, boolean geminiLiveGlow) {
        super(ctx);
        this.preset = preset == null ? AiPresenceEffectView.Preset.OFF : preset;
        this.geminiLiveGlow = geminiLiveGlow;
        setPersistent(false);
        setSelectable(false);
        setLayoutResource(R.layout.pref_headline_lighting);
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        AiPresenceEffectView effect = (AiPresenceEffectView) holder.findViewById(R.id.headline_lighting_effect);
        TextView label = (TextView) holder.findViewById(R.id.headline_lighting_label);
        TextView caption = (TextView) holder.findViewById(R.id.headline_lighting_caption);
        FrameLayout stage = (FrameLayout) holder.findViewById(R.id.headline_lighting_stage);
        AiPresenceEffectView.Preset shown = preset == AiPresenceEffectView.Preset.OFF
                ? AiPresenceEffectView.Preset.NUDGE : preset;
        if (effect != null) {
            int accent = AiPresenceEffectView.GEMINI_LIVE_ACCENT;
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    accent = getContext().getColor(android.R.color.system_accent1_500);
                } catch (Throwable ignored) {
                    accent = SeslDesignHelper.accentColor(getContext());
                }
            }
            effect.setStillPreview(still);
            effect.setDynamicAccent(accent);
            effect.setPreset(preset == AiPresenceEffectView.Preset.OFF
                    ? AiPresenceEffectView.Preset.OFF : shown);
            effect.setVisibility(preset == AiPresenceEffectView.Preset.OFF ? View.INVISIBLE : View.VISIBLE);
        }
        if (label != null) {
            if (preset == AiPresenceEffectView.Preset.OFF) {
                label.setText("Lighting off");
            } else if (geminiLiveGlow && preset == AiPresenceEffectView.Preset.GOOGLE_HEADLINE) {
                label.setText("Gemini Live");
            } else {
                label.setText(AiPresenceEffectView.labelOf(preset));
            }
        }
        if (caption != null) {
            if (preset == AiPresenceEffectView.Preset.GOOGLE_HEADLINE) {
                caption.setText("Google Headline is an approximation of the Gemini Live pill glow.");
            } else if (preset == AiPresenceEffectView.Preset.GUIDING_LIGHT) {
                caption.setText("In-app Guiding Light simulation. Native PDI needs SDK 35. This is not a stock capture.");
            } else if (preset == AiPresenceEffectView.Preset.GOOGLE_NUDGE) {
                caption.setText("Approximate Google nudge energy dots. Not a stock System UI capture.");
            } else {
                caption.setText("In-app preview only. System UI Headline pills stay unchanged.");
            }
        }
        if (stage != null) {
            float d = getContext().getResources().getDisplayMetrics().density;
            stage.setMinimumWidth(Math.round(AiPresenceEffectView.previewWidthDp(shown) * d));
            stage.setMinimumHeight(Math.round(AiPresenceEffectView.previewHeightDp(shown) * d));
        }
    }
}
