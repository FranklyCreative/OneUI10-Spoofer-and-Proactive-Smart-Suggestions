package uk.localresearch.oneuimodule2;

import android.content.res.ColorStateList;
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
import androidx.fragment.app.Fragment;

/**
 * Calm, uncluttered One UI 9 (SESL9) Home tab.
 * Delegates flavor-specific content cleanly to FlavorUiBridge:
 *   - full: live module readiness, Auto-Setup, Apply & Restart, IncFS guard, Scope & Spoof Check
 *   - play: non-root Galaxy AI & One UI Compatibility Checker, Companion APK Matrix & Smart Replies
 */
public final class HomeFragment extends Fragment {

    private View rootView;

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
        refreshUi();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshUi();
    }

    void refreshUi() {
        if (rootView == null || !isAdded() || !(getActivity() instanceof SettingsHost)) return;
        FlavorUiBridge.bindHomeFragment(this, rootView, (SettingsHost) getActivity());
    }

    void addQuickRow(SeslLinearLayoutCompat parent, int iconRes, String title, String subtitle,
                     @Nullable String badgeText, int badgeFgRes, int badgeBgRes,
                     Runnable onClick, boolean addDividerAfter) {
        View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_sesl_list_row, parent, false);
        ImageView ivIcon = row.findViewById(R.id.row_icon);
        TextView tvTitle = row.findViewById(R.id.row_title);
        TextView tvSub = row.findViewById(R.id.row_subtitle);
        TextView tvBadge = row.findViewById(R.id.row_badge);
        ImageView ivChevron = row.findViewById(R.id.row_chevron);
        if (ivIcon != null && iconRes != 0) {
            ivIcon.setVisibility(View.VISIBLE);
            ivIcon.setImageDrawable(SeslDesignHelper.tintedIconColor(
                    requireContext(), iconRes, SeslDesignHelper.accentColor(requireContext())));
        }
        if (ivChevron != null) {
            ivChevron.setVisibility(View.VISIBLE);
        }
        tvTitle.setText(title);
        tvSub.setText(subtitle);
        if (badgeText != null && !badgeText.isEmpty()) {
            tvBadge.setVisibility(View.VISIBLE);
            tvBadge.setText(badgeText);
            int fg = (badgeFgRes == R.color.oneui_primary)
                    ? SeslDesignHelper.accentColor(requireContext())
                    : ContextCompat.getColor(requireContext(), badgeFgRes);
            tvBadge.setTextColor(fg);
            tvBadge.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), badgeBgRes)));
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
