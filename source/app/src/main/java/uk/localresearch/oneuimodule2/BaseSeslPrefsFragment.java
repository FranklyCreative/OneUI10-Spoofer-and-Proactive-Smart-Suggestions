package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;
import androidx.preference.SeslSwitchPreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;
import androidx.recyclerview.widget.RecyclerView;

/**
 * Base class for all SESL9 PreferenceFragmentCompat tabs and sub-pages.
 * Enables authentic One UI 9 grouped rounded cards, safe non-persistent prefs wired to Config.PREFS,
 * and automatic bottom clearance above the floating BottomNavigationView.
 */
abstract class BaseSeslPrefsFragment extends PreferenceFragmentCompat {

    @Nullable
    protected SettingsHost host() {
        return getActivity() instanceof SettingsHost ? (SettingsHost) getActivity() : null;
    }

    /** Override and return true on the 3 top-level preference tabs so the last card clears the floating bottom nav. */
    protected boolean isTopLevelTab() {
        return false;
    }

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
        seslSetRoundedCorner(true);
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(requireContext());
        setPreferenceScreen(screen);
        SettingsHost h = host();
        if (h != null && h.getSpoofPrefs() != null) {
            buildPreferences(screen);
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        RecyclerView rv = getListView();
        if (rv != null) {
            float d = getResources().getDisplayMetrics().density;
            int bottomPad = Math.round((isTopLevelTab() ? 120f : 32f) * d);
            rv.setClipToPadding(false);
            rv.setPadding(rv.getPaddingLeft(), rv.getPaddingTop(), rv.getPaddingRight(), bottomPad);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        reloadScreen();
    }

    /** Rebuilds the preference hierarchy cleanly when underlying prefs or device state change. */
    final void reloadScreen() {
        if (!isAdded() || getContext() == null) return;
        SettingsHost h = host();
        if (h == null || h.getSpoofPrefs() == null) return;
        PreferenceScreen screen = getPreferenceScreen();
        if (screen == null) {
            screen = getPreferenceManager().createPreferenceScreen(requireContext());
            setPreferenceScreen(screen);
        } else {
            screen.removeAll();
        }
        buildPreferences(screen);
    }

    protected abstract void buildPreferences(@NonNull PreferenceScreen screen);

    protected PreferenceCategory addCategory(@NonNull PreferenceScreen screen, @Nullable String title) {
        PreferenceCategory cat = new PreferenceCategory(requireContext());
        cat.setIconSpaceReserved(false);
        if (title != null && !title.isEmpty()) {
            cat.setTitle(title);
        }
        screen.addPreference(cat);
        return cat;
    }

    protected Preference addActionPref(@NonNull PreferenceCategory cat,
                                       @NonNull String title,
                                       @Nullable String summary,
                                       @Nullable Integer summaryColorRes,
                                       @Nullable Runnable onClick) {
        return addActionPref(cat, 0, title, summary, summaryColorRes, onClick);
    }

    protected Preference addActionPref(@NonNull PreferenceCategory cat,
                                       int iconRes,
                                       @NonNull String title,
                                       @Nullable String summary,
                                       @Nullable Integer summaryColorRes,
                                       @Nullable Runnable onClick) {
        Preference p = new Preference(requireContext());
        p.setPersistent(false);
        if (iconRes != 0) {
            p.setIconSpaceReserved(true);
            int tint = (summaryColorRes != null && (summaryColorRes == R.color.oneui_warning
                    || summaryColorRes == R.color.oneui_error || summaryColorRes == R.color.oneui_success))
                    ? ContextCompat.getColor(requireContext(), summaryColorRes)
                    : SeslDesignHelper.accentColor(requireContext());
            p.setIcon(SeslDesignHelper.tintedIconColor(requireContext(), iconRes, tint));
        } else {
            p.setIconSpaceReserved(false);
        }
        p.setTitle(title);
        if (summary != null) p.setSummary(summary);
        if (summaryColorRes != null) {
            int colorVal = (summaryColorRes == R.color.oneui_primary)
                    ? SeslDesignHelper.accentColor(requireContext())
                    : ContextCompat.getColor(requireContext(), summaryColorRes);
            p.seslSetSummaryColor(colorVal);
        }
        if (onClick != null) {
            p.setOnPreferenceClickListener(pref -> {
                View rv = getListView();
                if (rv != null) OneUiHaptics.play(rv, OneUiHaptics.Effect.TAP);
                onClick.run();
                return true;
            });
        } else {
            p.setSelectable(false);
        }
        cat.addPreference(p);
        return p;
    }

    protected SwitchPreferenceCompat addSwitchPref(@NonNull PreferenceCategory cat,
                                                   @NonNull String title,
                                                   @Nullable String summary,
                                                   boolean checked,
                                                   boolean enabled,
                                                   @Nullable SwitchChangeHandler onChange) {
        return addSwitchPref(cat, 0, title, summary, checked, enabled, onChange);
    }

    protected SwitchPreferenceCompat addSwitchPref(@NonNull PreferenceCategory cat,
                                                   int iconRes,
                                                   @NonNull String title,
                                                   @Nullable String summary,
                                                   boolean checked,
                                                   boolean enabled,
                                                   @Nullable SwitchChangeHandler onChange) {
        SwitchPreferenceCompat sw = new SwitchPreferenceCompat(requireContext());
        sw.setPersistent(false);
        if (iconRes != 0) {
            sw.setIconSpaceReserved(true);
            sw.setIcon(SeslDesignHelper.tintedIconColor(
                    requireContext(), iconRes, SeslDesignHelper.accentColor(requireContext())));
        } else {
            sw.setIconSpaceReserved(false);
        }
        sw.setTitle(title);
        if (summary != null) sw.setSummary(summary);
        sw.setChecked(checked);
        sw.setEnabled(enabled);
        if (onChange != null) {
            sw.setOnPreferenceChangeListener((pref, newVal) -> {
                boolean val = Boolean.TRUE.equals(newVal);
                View rv = getListView();
                if (rv != null) {
                    OneUiHaptics.play(rv, val ? OneUiHaptics.Effect.TOGGLE_ON : OneUiHaptics.Effect.TOGGLE_OFF);
                }
                onChange.onChanged(val);
                return true;
            });
        }
        cat.addPreference(sw);
        return sw;
    }

    /**
     * Adds an authentic Samsung Settings split row (SeslSwitchPreferenceScreen) when the feature is
     * available or manually overridden, or a clean dimmed inspectable Preference when unavailable.
     */
    protected Preference addSplitSuitePref(@NonNull PreferenceCategory cat,
                                           @NonNull String title,
                                           @NonNull String summary,
                                           @Nullable Integer summaryColorRes,
                                           boolean availableOrOverridden,
                                           boolean checked,
                                           @NonNull Runnable onOpenDetail,
                                           @NonNull SwitchChangeHandler onToggle) {
        return addSplitSuitePref(cat, 0, title, summary, summaryColorRes,
                availableOrOverridden, checked, onOpenDetail, onToggle);
    }

    protected Preference addSplitSuitePref(@NonNull PreferenceCategory cat,
                                           int iconRes,
                                           @NonNull String title,
                                           @NonNull String summary,
                                           @Nullable Integer summaryColorRes,
                                           boolean availableOrOverridden,
                                           boolean checked,
                                           @NonNull Runnable onOpenDetail,
                                           @NonNull SwitchChangeHandler onToggle) {
        if (!availableOrOverridden) {
            Preference p = addActionPref(cat, iconRes, title, summary, R.color.oneui_warning, onOpenDetail);
            p.setDotVisibility(false);
            return p;
        }
        SeslSwitchPreferenceScreen sw = new SeslSwitchPreferenceScreen(requireContext());
        sw.setPersistent(false);
        if (iconRes != 0) {
            sw.setIconSpaceReserved(true);
            int iconTint = checked
                    ? SeslDesignHelper.accentColor(requireContext())
                    : ContextCompat.getColor(requireContext(), R.color.oneui_text_secondary);
            sw.setIcon(SeslDesignHelper.tintedIconColor(requireContext(), iconRes, iconTint));
        } else {
            sw.setIconSpaceReserved(false);
        }
        sw.setTitle(title);
        sw.setSummary(summary);
        if (summaryColorRes != null) {
            int colorVal = (summaryColorRes == R.color.oneui_primary)
                    ? SeslDesignHelper.accentColor(requireContext())
                    : ContextCompat.getColor(requireContext(), summaryColorRes);
            sw.seslSetSummaryColor(colorVal);
        }
        sw.setChecked(checked);
        sw.setOnPreferenceClickListener(pref -> {
            View rv = getListView();
            if (rv != null) OneUiHaptics.play(rv, OneUiHaptics.Effect.TAP);
            onOpenDetail.run();
            return true;
        });
        sw.setOnPreferenceChangeListener((pref, newVal) -> {
            boolean val = Boolean.TRUE.equals(newVal);
            View rv = getListView();
            if (rv != null) {
                OneUiHaptics.play(rv, val ? OneUiHaptics.Effect.TOGGLE_ON : OneUiHaptics.Effect.TOGGLE_OFF);
            }
            onToggle.onChanged(val);
            return true;
        });
        cat.addPreference(sw);
        return sw;
    }

    /** Adds an availability banner + Manual override (advanced) switch when a category is unavailable on this phone. */
    protected boolean addAvailabilityGateIfNeeded(@NonNull PreferenceScreen screen, @NonNull String catKey) {
        SettingsHost h = host();
        if (h == null) return true;
        CompatChecker.FeatureStatus st = h.getCompatMap().get(catKey);
        if (st == null || st.available) {
            return true;
        }
        PreferenceCategory gateCat = addCategory(screen, "Compatibility notice");
        addActionPref(gateCat,
                "Why this is unavailable on your phone",
                st.detail,
                R.color.oneui_warning,
                null);
        boolean overrideOn = h.isManualOverrideOn(catKey);
        addSwitchPref(gateCat,
                "Manual override (advanced)",
                "Unlock these controls anyway. Use only if you installed custom ports or companion APKs.",
                overrideOn,
                true,
                checked -> {
                    SharedPreferences p = h.getSpoofPrefs();
                    p.edit().putBoolean(Config.K_OVERRIDE_PREFIX + catKey, checked).commit();
                    h.pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                    reloadScreen();
                });
        return overrideOn;
    }

    protected int color(int colorRes) {
        Context c = getContext();
        return c != null ? ContextCompat.getColor(c, colorRes) : 0;
    }

    interface SwitchChangeHandler {
        void onChanged(boolean checked);
    }
}
