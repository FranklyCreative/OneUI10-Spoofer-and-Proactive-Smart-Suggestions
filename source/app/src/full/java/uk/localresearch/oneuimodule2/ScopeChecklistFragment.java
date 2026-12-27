package uk.localresearch.oneuimodule2;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.SeslLinearLayoutCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import java.util.ArrayList;
import java.util.List;

/**
 * Dedicated SESL9 sub-page showing Installed vs Not Installed scope checklist
 * with 1-tap Copy checklist and Open Vector / LSPosed.
 */
public final class ScopeChecklistFragment extends Fragment {

    private View rootView;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        rootView = inflater.inflate(R.layout.fragment_scope_checklist, container, false);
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
        final SettingsHost h = (SettingsHost) getActivity();
        final List<CompatChecker.ScopeEntry> entries = CompatChecker.buildScopeChecklist(
                requireContext(), h.getSpoofPrefs());
        List<CompatChecker.ScopeEntry> installed = new ArrayList<>();
        List<CompatChecker.ScopeEntry> missing = new ArrayList<>();
        for (CompatChecker.ScopeEntry e : entries) {
            if (e.installed) installed.add(e);
            else missing.add(e);
        }

        TextView summary = rootView.findViewById(R.id.scope_summary);
        summary.setText(installed.size() + " installed apps match your current switches"
                + (missing.isEmpty() ? "." : (" \u00b7 " + missing.size() + " missing or disabled (skip).")));

        View copyBtn = rootView.findViewById(R.id.btn_scope_copy);
        SeslDesignHelper.applyPrimaryPill(copyBtn);
        copyBtn.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.CONFIRM);
            h.copyToClipboard("OneUi Pro Scope Checklist",
                    CompatChecker.formatScopeChecklistText(entries),
                    "Scope checklist copied to clipboard.");
        });

        AppCompatButton openMgr = rootView.findViewById(R.id.btn_scope_open_mgr);
        SeslDesignHelper.applySecondaryPill(openMgr);
        String mgrLabel = (h.safeLaunchIntent("org.matrix.vector.manager") != null || h.safeLaunchIntent("org.lsposed.vector") != null) ? "Open Vector"
                : (h.safeLaunchIntent("org.lsposed.manager") != null
                        || h.safeLaunchIntent("io.github.jingmatrix.lsposed") != null)
                        ? "Open LSPosed" : "Open manager";
        openMgr.setText(mgrLabel);
        openMgr.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            h.openXposedManager();
        });

        TextView instHdr = rootView.findViewById(R.id.scope_installed_header);
        instHdr.setText("Installed on your phone (" + installed.size() + ")");
        SeslLinearLayoutCompat instCard = rootView.findViewById(R.id.scope_installed_card);
        instCard.removeAllViews();

        if (installed.isEmpty()) {
            TextView empty = new androidx.appcompat.widget.AppCompatTextView(requireContext());
            empty.setText(getString(R.string.ui_no_matching_installed_apps_yet_enable_a));
            empty.setTextSize(13.5f);
            empty.setTextColor(ContextCompat.getColor(requireContext(), R.color.oneui_text_secondary));
            int p = Math.round(20f * getResources().getDisplayMetrics().density);
            empty.setPadding(p, p, p, p);
            instCard.addView(empty);
        } else {
            for (int i = 0; i < installed.size(); i++) {
                addEntryRow(instCard, installed.get(i), false, i < installed.size() - 1);
            }
        }

        TextView missHdr = rootView.findViewById(R.id.scope_missing_header);
        SeslLinearLayoutCompat missCard = rootView.findViewById(R.id.scope_missing_card);
        missCard.removeAllViews();
        if (missing.isEmpty()) {
            missHdr.setVisibility(View.GONE);
            missCard.setVisibility(View.GONE);
        } else {
            missHdr.setVisibility(View.VISIBLE);
            missCard.setVisibility(View.VISIBLE);
            missHdr.setText("Missing or disabled — skip (" + missing.size() + ")");
            for (int i = 0; i < missing.size(); i++) {
                addEntryRow(missCard, missing.get(i), true, i < missing.size() - 1);
            }
        }
    }

    private void addEntryRow(SeslLinearLayoutCompat parent, CompatChecker.ScopeEntry e,
                             boolean muted, boolean addDivider) {
        View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_sesl_list_row, parent, false);
        row.setClickable(false);
        row.setFocusable(false);
        row.setBackground(null);
        if (muted) row.setAlpha(0.58f);
        InstalledAppIcons.bind(row, e.packageName);

        TextView tvTitle = row.findViewById(R.id.row_title);
        TextView tvSub = row.findViewById(R.id.row_subtitle);
        TextView tvBadge = row.findViewById(R.id.row_badge);
        tvTitle.setText(e.displayName);
        tvSub.setText(e.reason + "\n" + e.packageName);
        tvBadge.setVisibility(View.VISIBLE);
        if (muted) {
            tvBadge.setText(getString(R.string.ui_skip));
            tvBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.oneui_text_secondary));
            tvBadge.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.oneui_surface_variant)));
        } else {
            tvBadge.setText(getString(R.string.gemma_badge_installed));
            tvBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.oneui_success));
            tvBadge.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.oneui_success_container)));
        }
        parent.addView(row);

        if (addDivider) {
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
