package uk.localresearch.oneuimodule2;

import android.content.res.ColorStateList;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SeslLinearLayoutCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import java.util.ArrayList;
import java.util.List;

/**
 * Dedicated SESL9 sub-page presenting the SDK-tailored Samsung Companion APK Matrix.
 */
public final class CompanionMatrixFragment extends Fragment {

    private View rootView;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        rootView = inflater.inflate(R.layout.fragment_companion_matrix, container, false);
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
        SettingsHost h = (SettingsHost) getActivity();
        CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
        CompatChecker.DeviceSummary summary = CompatChecker.summarizeForDevice(device);

        TextView bTitle = rootView.findViewById(R.id.matrix_banner_title);
        TextView bDetail = rootView.findViewById(R.id.matrix_banner_detail);
        String friendlyModel = SeslDesignHelper.friendlyDeviceName(
                CompatChecker.readProp("ro.config.marketing_name"), Build.MODEL);
        bTitle.setText("Tailored for " + friendlyModel + " \u00b7 " + summary.androidLabel);
        bDetail.setText("Recommended Samsung companion APK versions for Android SDK "
                + (device != null ? device.sdkInt : Build.VERSION.SDK_INT) + ".");

        List<CompatChecker.CompanionRequirement> reqs = CompatChecker.companionRequirements(device, h.pkgVersion(Config.BROWSER_BETA));
        List<CompatChecker.CompanionRequirement> compat = new ArrayList<>();
        List<CompatChecker.CompanionRequirement> incompat = new ArrayList<>();
        for (CompatChecker.CompanionRequirement r : reqs) {
            if (r.compatibleWithDevice) compat.add(r);
            else incompat.add(r);
        }

        TextView cHdr = rootView.findViewById(R.id.matrix_compat_header);
        cHdr.setText("Meets Android requirement (" + compat.size() + ")");
        SeslLinearLayoutCompat cCard = rootView.findViewById(R.id.matrix_compat_card);
        cCard.removeAllViews();
        for (int i = 0; i < compat.size(); i++) {
            addCompanionRow(cCard, compat.get(i), false, i < compat.size() - 1);
        }

        TextView iHdr = rootView.findViewById(R.id.matrix_incompat_header);
        SeslLinearLayoutCompat iCard = rootView.findViewById(R.id.matrix_incompat_card);
        iCard.removeAllViews();
        if (incompat.isEmpty()) {
            iHdr.setVisibility(View.GONE);
            iCard.setVisibility(View.GONE);
        } else {
            iHdr.setVisibility(View.VISIBLE);
            iCard.setVisibility(View.VISIBLE);
            iHdr.setText("Needs a newer Android version (" + incompat.size() + ")");
            for (int i = 0; i < incompat.size(); i++) {
                addCompanionRow(iCard, incompat.get(i), true, i < incompat.size() - 1);
            }
        }
    }

    private void addCompanionRow(SeslLinearLayoutCompat parent, CompatChecker.CompanionRequirement req,
                                 boolean dimmed, boolean addDivider) {
        View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_sesl_list_row, parent, false);
        row.setClickable(false);
        row.setFocusable(false);
        row.setBackground(null);
        if (dimmed) row.setAlpha(0.58f);
        InstalledAppIcons.bind(row, req.packageName);

        TextView tvTitle = row.findViewById(R.id.row_title);
        TextView tvSub = row.findViewById(R.id.row_subtitle);
        TextView tvBadge = row.findViewById(R.id.row_badge);

        boolean disabled = !req.installed && CompatChecker.isPackageDisabled(requireContext(), req.packageName);
        boolean older = CompatChecker.belowRecommendation(req.installedVersion, req.recommendedVersion);
        tvTitle.setText(req.featureName);
        StringBuilder sb = new StringBuilder();
        sb.append("Recommended: ").append(req.recommendedVersion)
                .append(" \u00b7 Installed: ")
                .append(req.installed ? ("v" + req.installedVersion) : (disabled ? "Disabled" : "Not installed"))
                .append("\n").append(req.packageName);
        if (req.note != null && !req.note.isEmpty()) {
            sb.append("\n").append(req.note);
        }
        tvSub.setText(sb.toString());

        tvBadge.setVisibility(View.VISIBLE);
        if (!req.compatibleWithDevice) {
            int reqAndroid = CompatChecker.expectedAndroidMajorForSdk(req.minSdk);
            tvBadge.setText("Android " + (reqAndroid > 0 ? reqAndroid + "+" : ("SDK " + req.minSdk)));
            tvBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.oneui_text_secondary));
            tvBadge.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.oneui_surface_variant)));
        } else if (req.installed && !older) {
            tvBadge.setText(getString(R.string.gemma_badge_installed));
            tvBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.oneui_success));
            tvBadge.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.oneui_success_container)));
        } else {
            tvBadge.setText(older ? getString(R.string.ui_older_version) : (disabled ? getString(R.string.ui_disabled) : getString(R.string.ui_missing)));
            tvBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.oneui_warning));
            tvBadge.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.oneui_warning_container)));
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
