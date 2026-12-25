package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

/**
 * Play-flavor zero-Samsung-asset in-app button glow provider.
 * Uses OneUi Pro's own original {@link AiPresenceEffectView} with zero Samsung shader assets
 * and zero Xposed/System UI dependencies.
 */
final class InAppButtonGlowProvider {
    private InAppButtonGlowProvider() {}

    static boolean usesSamsungMusicAsset() {
        return false;
    }

    static View createMusicGlowView(Context ctx, float padPx) {
        return new PlayButtonPresenceGlowView(ctx);
    }

    private static final class PlayButtonPresenceGlowView extends FrameLayout
            implements AiGlowButtonFrame.GlowLayer {
        private final AiPresenceEffectView presence;

        PlayButtonPresenceGlowView(Context ctx) {
            super(ctx);
            setClipChildren(false);
            setClipToPadding(false);
            presence = new AiPresenceEffectView(ctx);
            presence.setPreset(AiPresenceEffectView.Preset.NOWBAR);
            addView(presence, new LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }

        @Override
        public void setGlowEnabled(boolean enabled) {
            presence.setPreset(enabled
                    ? AiPresenceEffectView.Preset.NOWBAR
                    : AiPresenceEffectView.Preset.OFF);
            setVisibility(enabled ? VISIBLE : INVISIBLE);
        }
    }
}
