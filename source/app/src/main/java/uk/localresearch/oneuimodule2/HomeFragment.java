package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SeslLinearLayoutCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;

/**
 * Calm, adaptive One UI 9.5 (SESL9) Home tab.
 * Delegates flavor-specific dashboard rendering to FlavorUiBridge and adjusts bottom padding
 * dynamically so content clears floating bottom navigation and any pending restart bar.
 */
public final class HomeFragment extends Fragment {

    private View rootView;
    private int dynamicBottomInsetPx = -1;
    private boolean setupChecklistExpanded = false;
    private boolean freshlyBuilt;

    boolean isSetupChecklistExpanded() {
        return setupChecklistExpanded;
    }

    void toggleSetupChecklistExpanded() {
        setupChecklistExpanded = !setupChecklistExpanded;
        refreshUi();
        View card = rootView == null ? null : rootView.findViewById(R.id.home_setup_card);
        if (card == null) return;
        card.animate().cancel();
        if (!android.animation.ValueAnimator.areAnimatorsEnabled() || !card.isShown()) {
            card.setAlpha(1f);
            card.setTranslationY(0f);
            return;
        }
        // Animate only the changed card, keeping the header, bottom actions and scroll anchor still.
        card.setAlpha(0.78f);
        card.setTranslationY(-4f * getResources().getDisplayMetrics().density);
        card.animate().alpha(1f).translationY(0f).setDuration(170L)
                .setInterpolator(new android.view.animation.PathInterpolator(0.22f, 0.5f, 0f, 1f)).start();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        rootView = inflater.inflate(R.layout.fragment_home, container, false);
        FrameLayout sparkleHost = rootView.findViewById(R.id.home_sparkle_host);
        if (sparkleHost != null && sparkleHost.getChildCount() == 0) {
            sparkleHost.addView(new OneUiSparkleView(requireContext(), OneUiSparkleView.Mode.FULL_COLOR));
        }
        return rootView;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        NestedScrollView home = view.findViewById(R.id.home_scroll);
        View review = view.findViewById(R.id.btn_home_review_apply);
        if(home != null && review != null) {
            Runnable check = () -> {
                if(isResumed() && !isHidden() && getActivity() instanceof SettingsActivity)
                    ((SettingsActivity)getActivity()).updateHomeReminder(review);
            };
            home.setOnScrollChangeListener((NestedScrollView.OnScrollChangeListener)(v,x,y,oldX,oldY)->check.run());
            home.post(check);
        }
        applyBottomClearance();
        refreshUi();
        freshlyBuilt = true;
    }

    @Override
    public void onResume() {
        super.onResume();
        applyBottomClearance();
        if (!freshlyBuilt && !isHidden()) refreshUi();
        freshlyBuilt = false;
    }

    void setDynamicBottomInsetPx(int px) {
        dynamicBottomInsetPx = Math.max(0, px);
        applyBottomClearance();
    }

    private void applyBottomClearance() {
        if (rootView == null || getContext() == null) return;
        NestedScrollView scroll = rootView.findViewById(R.id.home_scroll);
        if (scroll == null) return;
        float d = getResources().getDisplayMetrics().density;
        int fallback = Math.round(120f * d);
        int extra = Math.round(16f * d);
        int bottomPad;
        if (dynamicBottomInsetPx >= 0) {
            bottomPad = dynamicBottomInsetPx + extra;
        } else if (getActivity() instanceof SettingsHost) {
            int hostInset = ((SettingsHost) getActivity()).getBottomChromeClearancePx();
            bottomPad = hostInset > 0 ? (hostInset + extra) : fallback;
        } else {
            bottomPad = fallback;
        }
        scroll.setPadding(scroll.getPaddingLeft(), scroll.getPaddingTop(), scroll.getPaddingRight(), bottomPad);
    }

    void refreshUi() {
        if (rootView == null || !isAdded() || !(getActivity() instanceof SettingsHost)) return;
        applyBottomClearance();
        FlavorUiBridge.bindHomeFragment(this, rootView, (SettingsHost) getActivity());
    }

    private static int quickTileColor(int iconRes) {
        if (iconRes == R.drawable.ic_oui_download) return 0xFF266EDB;
        if (iconRes == R.drawable.ic_oui_apps) return 0xFF00837F;
        if (iconRes == R.drawable.ic_oui_restart) return 0xFFD05A38;
        if (iconRes == R.drawable.ic_oui_message_chat) return 0xFF7355CE;
        if (iconRes == R.drawable.ic_oui_checkbox_checked) return 0xFF238253;
        if (iconRes == R.drawable.ic_oui_security_2) return 0xFF506D96;
        if (iconRes == R.drawable.ic_oui_tips) return 0xFFB36C0F;
        return Color.TRANSPARENT;
    }

    private static void bindQuickIcon(ViewGroup row, ImageView icon, int iconRes) {
        Context ctx = icon.getContext();
        int color = quickTileColor(iconRes);
        if (color == Color.TRANSPARENT) {
            icon.setImageDrawable(SeslDesignHelper.tintedIcon(ctx, iconRes, R.color.oneui_text_primary));
            return;
        }

        // Use 4dp of the row's start padding for the tile and let its shadow extend into the gutter.
        row.setClipToPadding(false);
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) icon.getLayoutParams();
        int size = SeslDesignHelper.dp(ctx, 32);
        int growth = size - params.width;
        int overhang = growth / 2;
        params.setMarginStart(-overhang);
        params.setMarginEnd(params.getMarginEnd() - growth + overhang);
        params.width = params.height = size;
        icon.setLayoutParams(params);

        GradientDrawable tile = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {ColorUtils.blendARGB(color, Color.WHITE, 0.09f), color});
        tile.setCornerRadius(SeslDesignHelper.dpF(ctx, 11));
        icon.setBackground(tile);
        icon.setElevation(SeslDesignHelper.dpF(ctx, 1.5f));
        icon.setOutlineAmbientShadowColor(0x40000000);
        icon.setOutlineSpotShadowColor(0x60000000);
        int inset = SeslDesignHelper.dp(ctx, 4);
        icon.setPadding(inset, inset, inset, inset);
        icon.setImageDrawable(SeslDesignHelper.tintedIconColor(ctx, iconRes, Color.WHITE));
    }

    void addQuickRow(SeslLinearLayoutCompat parent, int iconRes, String title, String subtitle,
                     @Nullable String badgeText, int badgeFgRes, int badgeBgRes,
                     Runnable onClick, boolean addDividerAfter) {
        ViewGroup row = (ViewGroup) LayoutInflater.from(requireContext()).inflate(
                R.layout.item_sesl_list_row, parent, false);
        ImageView ivIcon = row.findViewById(R.id.row_icon);
        TextView tvTitle = row.findViewById(R.id.row_title);
        TextView tvSub = row.findViewById(R.id.row_subtitle);
        TextView tvBadge = row.findViewById(R.id.row_badge);
        ImageView ivChevron = row.findViewById(R.id.row_chevron);
        if (ivIcon != null && iconRes != 0) {
            ivIcon.setVisibility(View.VISIBLE);
            bindQuickIcon(row, ivIcon, iconRes);
        }
        if (ivChevron != null) {
            ivChevron.setVisibility(View.VISIBLE);
        }
        tvTitle.setText(title);
        tvSub.setText(subtitle);
        if (badgeText != null && !badgeText.isEmpty()) {
            tvBadge.setVisibility(View.VISIBLE);
            tvBadge.setText(badgeText);
            int bg = ContextCompat.getColor(requireContext(), badgeBgRes);
            int fg = (badgeFgRes == R.color.oneui_primary)
                    ? SeslDesignHelper.ensureReadableTextColor(
                            SeslDesignHelper.accentColor(requireContext()), bg,
                            ContextCompat.getColor(requireContext(), R.color.oneui_text_primary))
                    : ContextCompat.getColor(requireContext(), badgeFgRes);
            tvBadge.setTextColor(fg);
            tvBadge.setBackgroundTintList(ColorStateList.valueOf(bg));
        } else {
            tvBadge.setVisibility(View.GONE);
        }
        row.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            onClick.run();
        });
        parent.addView(row);

        if (addDividerAfter) {
            View div = new View(requireContext());
            div.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.oneui_divider));
            float d = getResources().getDisplayMetrics().density;
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(0.75f * d)));
            dlp.setMarginStart(Math.round(20f * d));
            dlp.setMarginEnd(Math.round(20f * d));
            parent.addView(div, dlp);
        }
    }
}
