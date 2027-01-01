package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.ContextCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SeslSwitchPreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;
import androidx.recyclerview.widget.RecyclerView;

/**
 * Base class for all SESL9 PreferenceFragmentCompat tabs and sub-pages.
 * Provides authentic One UI 9.5 grouped rounded cards, unified row patterns
 * (Navigation, Split Switch, Simple Switch, Read-Only Value, Diagnostic, Destructive, Notice Card),
 * and dynamic bottom clearance above the floating BottomNavigationView and pending restart bar.
 */
abstract class BaseSeslPrefsFragment extends PreferenceFragmentCompat {

    private int dynamicBottomInsetPx = -1;

    @Nullable
    protected SettingsHost host() {
        return getActivity() instanceof SettingsHost ? (SettingsHost) getActivity() : null;
    }

    boolean closeSearch() { return false; }

    /** Override and return true on top-level preference tabs so the last card clears floating bottom chrome. */
    protected boolean isTopLevelTab() {
        return false;
    }

    private boolean freshlyBuilt;

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
        seslSetRoundedCorner(true);
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(requireContext());
        setPreferenceScreen(screen);
        SettingsHost h = host();
        if (h != null && h.getSpoofPrefs() != null) {
            buildPreferences(screen);
            translateRows(screen);
            freshlyBuilt = true;
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        applyBottomClearance();
    }

    @Override
    public void onResume() {
        super.onResume();
        applyBottomClearance();
        if (!freshlyBuilt && !isHidden()) reloadScreen();
        freshlyBuilt = false;
        Bundle args=getArguments();
        if (args!=null && args.containsKey("search_row")) {
            String title=args.getString("search_row");
            args.remove("search_row");
            if (title!=null) getListView().postDelayed(() -> revealSearchRow(title,0),320);
        }
    }

    /** Called by SettingsActivity whenever floating bottom chrome height changes. */
    final void setDynamicBottomInsetPx(int px) {
        dynamicBottomInsetPx = Math.max(0, px);
        applyBottomClearance();
    }

    protected void applyBottomClearance() {
        RecyclerView rv = getListView();
        if (rv == null || getContext() == null) return;
        float d = getResources().getDisplayMetrics().density;
        int minFallback = Math.round((isTopLevelTab() ? 120f : 32f) * d);
        int extra = Math.round(16f * d);
        int bottomPad;
        if (dynamicBottomInsetPx >= 0) {
            bottomPad = dynamicBottomInsetPx + extra;
        } else {
            SettingsHost h = host();
            int hostInset = h != null ? h.getBottomChromeClearancePx() : 0;
            bottomPad = hostInset > 0 ? (hostInset + extra) : minFallback;
        }
        rv.setClipToPadding(false);
        ScrollNavigation.setEndPadding(rv, bottomPad);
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
        translateRows(screen);
    }

    private void translateRows(androidx.preference.PreferenceGroup group) {
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            Preference row = group.getPreference(i);
            CharSequence label = row.getTitle();
            if (label instanceof String) {
                String translated = UiLabels.text(requireContext(), label.toString());
                if (!translated.contentEquals(label)) row.setTitle(translated);
            }
            if (row.getSummaryProvider() == null && row.getSummary() instanceof String) {
                String summary = row.getSummary().toString();
                String translated = UiLabels.text(requireContext(), summary);
                if (!translated.equals(summary)) row.setSummary(translated);
            }
            if (row instanceof androidx.preference.PreferenceGroup) {
                translateRows((androidx.preference.PreferenceGroup) row);
            }
        }
    }

    // Wait for SESL to finish rebuilding and animating the preference list.
    private void revealSearchRow(String title, int attempt) {
        if (!isAdded() || !isResumed() || isHidden() || getView()==null) return;
        RecyclerView list=getListView();
        RecyclerView.LayoutManager manager=list.getLayoutManager();
        if (!(manager instanceof androidx.recyclerview.widget.LinearLayoutManager)
                || !(list.getAdapter() instanceof androidx.preference.PreferenceGroupAdapter)) return;
        androidx.preference.PreferenceGroupAdapter adapter=(androidx.preference.PreferenceGroupAdapter)list.getAdapter();
        for (int i=0;i<adapter.getItemCount();i++) {
            Preference item=adapter.getItem(i);
            if (item==null || item instanceof PreferenceCategory || item.getTitle()==null) continue;
            String label=item.getTitle().toString();
            String localized = UiLabels.text(requireContext(), title);
            if (!label.equals(title) && !label.equals(localized) && !label.startsWith(title+" (AI ")) continue;
            final int index=i;
            int space=Math.max(0,list.getHeight()-list.getPaddingBottom()-list.getPaddingTop());
            ((androidx.recyclerview.widget.LinearLayoutManager)manager).scrollToPositionWithOffset(index,space/4);
            list.postDelayed(() -> {
                if (getView()==null || !isResumed() || isHidden()) return;
                View row=manager.findViewByPosition(index);
                if (row==null || adapter.getItem(index)!=item) {
                    if (attempt<4) revealSearchRow(title,attempt+1);
                    return;
                }
                int overflow=row.getBottom()-(list.getHeight()-list.getPaddingBottom());
                if (overflow>0) list.scrollBy(0, Math.min(overflow,Math.max(0,row.getTop()-list.getPaddingTop())));
                android.graphics.drawable.GradientDrawable glow=new android.graphics.drawable.GradientDrawable();
                float d=getResources().getDisplayMetrics().density;
                int rgb=ContextCompat.getColor(requireContext(),R.color.oneui_accent)&0xffffff;
                glow.setColor(0x33000000|rgb);
                glow.setStroke(Math.max(2,Math.round(1.5f*d)),0xcc000000|rgb);
                glow.setCornerRadius(20*d);
                glow.setBounds((int)(4*d),0,row.getWidth()-(int)(4*d),row.getHeight());
                row.getOverlay().add(glow);
                row.announceForAccessibility(label);
                android.animation.ValueAnimator fade=android.animation.ValueAnimator.ofInt(255,0);
                fade.setStartDelay(1350);
                fade.setDuration(650);
                fade.addUpdateListener(anim -> {
                    if (list.getChildAdapterPosition(row)!=index) anim.cancel();
                    else glow.setAlpha((int)anim.getAnimatedValue());
                });
                fade.addListener(new android.animation.AnimatorListenerAdapter() {
                    @Override public void onAnimationEnd(android.animation.Animator a) { row.getOverlay().remove(glow); }
                });
                fade.start();
            },110);
            return;
        }
        if (attempt<4) list.postDelayed(() -> revealSearchRow(title,attempt+1),100);
        else if (host()!=null) host().showToast("This option is unavailable on this device.");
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

    /** Standard action/navigation row. Keeps neutral icon tint by default so colors stay calm and semantic. */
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
        Preference p = (onClick == null)
                ? new ReadOnlyInfoPreference(requireContext())
                : new Preference(requireContext());
        p.setPersistent(false);
        if (iconRes != 0) {
            p.setIconSpaceReserved(true);
            int tint = resolveCalmIconTint(summaryColorRes);
            p.setIcon(SeslDesignHelper.tintedIconColor(requireContext(), iconRes, tint));
        } else {
            p.setIconSpaceReserved(false);
        }
        p.setSingleLineTitle(false);
        p.setTitle(title);
        if (summary != null) p.setSummary(summary);
        if (summaryColorRes != null) {
            p.seslSetSummaryColor(resolveSemanticSummaryColor(summaryColorRes));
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

    /**
     * Navigation Row: 24dp One UI icon, title, optional summary, subtle trailing chevron.
     */
    protected Preference addNavigationPref(@NonNull PreferenceCategory cat,
                                           int iconRes,
                                           @NonNull String title,
                                           @Nullable String summary,
                                           @Nullable Integer summaryColorRes,
                                           @NonNull Runnable onClick) {
        Preference p = (onClick == null)
                ? new ReadOnlyInfoPreference(requireContext())
                : new Preference(requireContext());
        p.setPersistent(false);
        p.setWidgetLayoutResource(R.layout.pref_widget_chevron);
        if (iconRes != 0) {
            p.setIconSpaceReserved(true);
            p.setIcon(SeslDesignHelper.tintedIconColor(
                    requireContext(), iconRes, resolveCalmIconTint(summaryColorRes)));
        } else {
            p.setIconSpaceReserved(false);
        }
        p.setSingleLineTitle(false);
        p.setTitle(title);
        if (summary != null && !summary.isEmpty()) p.setSummary(summary);
        if (summaryColorRes != null) {
            p.seslSetSummaryColor(resolveSemanticSummaryColor(summaryColorRes));
        }
        p.setOnPreferenceClickListener(pref -> {
            View rv = getListView();
            if (rv != null) OneUiHaptics.play(rv, OneUiHaptics.Effect.TAP);
            onClick.run();
            return true;
        });
        cat.addPreference(p);
        return p;
    }

    /**
     * Navigation Row with an explicit status badge for meaningful additional states only
     * (e.g. Needs setup, Unavailable, Restart required, Not verified, Failed).
     */
    protected Preference addBadgeNavigationPref(@NonNull PreferenceCategory cat,
                                                int iconRes,
                                                @NonNull String title,
                                                @Nullable String summary,
                                                @Nullable String badgeText,
                                                int badgeFgRes,
                                                int badgeBgRes,
                                                @Nullable Runnable onClick) {
        StatusBadgePreference p = new StatusBadgePreference(requireContext(),
                badgeText, badgeFgRes, badgeBgRes, onClick != null);
        p.setPersistent(false);
        if (iconRes != 0) {
            p.setIconSpaceReserved(true);
            p.setIcon(SeslDesignHelper.tintedIconColor(
                    requireContext(), iconRes, resolveCalmIconTint(badgeFgRes == R.color.oneui_primary ? null : badgeFgRes)));
        } else {
            p.setIconSpaceReserved(false);
        }
        p.setSingleLineTitle(false);
        p.setTitle(title);
        if (summary != null && !summary.isEmpty()) p.setSummary(summary);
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

    /**
     * Read-Only Value Row: label on the left, version or value aligned on the right,
     * no chevron, no pressed state, setSelectable(false).
     */
    protected Preference addValuePref(@NonNull PreferenceCategory cat,
                                      int iconRes,
                                      @NonNull String title,
                                      @Nullable String summary,
                                      @NonNull String value,
                                      @Nullable Integer valueColorRes) {
        ValuePreference p = new ValuePreference(requireContext(), value, valueColorRes);
        p.setPersistent(false);
        p.setSelectable(false);
        if (iconRes != 0) {
            p.setIconSpaceReserved(true);
            p.setIcon(SeslDesignHelper.tintedIconColor(
                    requireContext(), iconRes, ContextCompat.getColor(requireContext(), R.color.oneui_text_secondary)));
        } else {
            p.setIconSpaceReserved(false);
        }
        p.setSingleLineTitle(false);
        p.setTitle(title);
        if (summary != null && !summary.isEmpty()) {
            p.setSummary(summary);
        }
        cat.addPreference(p);
        return p;
    }

    /**
     * Diagnostic Row: semantic status icon for the 6 DiagState states, clear title,
     * short human-readable result, optional status chip, and one-tap access to technical details.
     */
    protected Preference addDiagnosticPref(@NonNull PreferenceCategory cat,
                                           @NonNull DiagState state,
                                           @NonNull String title,
                                           @NonNull String resultSummary,
                                           @Nullable String badgeText,
                                           @Nullable Runnable onInspectDetails) {
        int iconRes;
        int tintColor;
        int badgeFg = R.color.oneui_text_secondary;
        int badgeBg = R.color.oneui_surface_variant;
        switch (state) {
            case PASSED:
                iconRes = R.drawable.ic_oui_checkbox_checked_outline;
                tintColor = ContextCompat.getColor(requireContext(), R.color.oneui_success);
                badgeFg = R.color.oneui_success;
                badgeBg = R.color.oneui_success_container;
                break;
            case WARNING:
                iconRes = R.drawable.ic_oui_error;
                tintColor = ContextCompat.getColor(requireContext(), R.color.oneui_warning);
                badgeFg = R.color.oneui_warning;
                badgeBg = R.color.oneui_warning_container;
                break;
            case FAILED:
                iconRes = R.drawable.ic_oui_error;
                tintColor = ContextCompat.getColor(requireContext(), R.color.oneui_error);
                badgeFg = R.color.oneui_error;
                badgeBg = R.color.oneui_error_container;
                break;
            case CHECKING:
                iconRes = R.drawable.ic_oui_sync;
                tintColor = SeslDesignHelper.accentColor(requireContext());
                badgeFg = R.color.oneui_primary;
                badgeBg = R.color.oneui_surface_variant;
                break;
            case UNSUPPORTED:
                iconRes = R.drawable.ic_oui_info_outline;
                tintColor = ContextCompat.getColor(requireContext(), R.color.oneui_text_secondary);
                break;
            case UNKNOWN:
            default:
                iconRes = R.drawable.ic_oui_info_outline;
                tintColor = ContextCompat.getColor(requireContext(), R.color.oneui_text_secondary);
                break;
        }
        StatusBadgePreference p = new StatusBadgePreference(requireContext(),
                badgeText, badgeFg, badgeBg, onInspectDetails != null);
        p.setPersistent(false);
        p.setIconSpaceReserved(true);
        p.setIcon(SeslDesignHelper.tintedIconColor(requireContext(), iconRes, tintColor));
        p.setSingleLineTitle(false);
        p.setTitle(title);
        p.setSummary(resultSummary);
        if (onInspectDetails != null) {
            p.setOnPreferenceClickListener(pref -> {
                View rv = getListView();
                if (rv != null) OneUiHaptics.play(rv, OneUiHaptics.Effect.TAP);
                onInspectDetails.run();
                return true;
            });
        } else {
            p.setSelectable(false);
        }
        cat.addPreference(p);
        return p;
    }

    /**
     * Destructive Action Row: functional red treatment clearly separated from ordinary actions.
     */
    protected Preference addDestructivePref(@NonNull PreferenceCategory cat,
                                            int iconRes,
                                            @NonNull String title,
                                            @Nullable String summary,
                                            @NonNull Runnable onClick) {
        DestructivePreference p = new DestructivePreference(requireContext());
        p.setPersistent(false);
        if (iconRes != 0) {
            p.setIconSpaceReserved(true);
            p.setIcon(SeslDesignHelper.tintedIcon(requireContext(), iconRes, R.color.oneui_error));
        } else {
            p.setIconSpaceReserved(false);
        }
        p.setSingleLineTitle(false);
        p.setTitle(title);
        if (summary != null && !summary.isEmpty()) p.setSummary(summary);
        p.setOnPreferenceClickListener(pref -> {
            View rv = getListView();
            if (rv != null) OneUiHaptics.play(rv, OneUiHaptics.Effect.TAP);
            onClick.run();
            return true;
        });
        cat.addPreference(p);
        return p;
    }

    /**
     * Compact contextual information or warning banner rendered cleanly inside a SESL9 category card.
     */
    protected Preference addNoticeCardPref(@NonNull PreferenceCategory cat,
                                           int iconRes,
                                           @Nullable Integer containerColorRes,
                                           @Nullable Integer titleColorRes,
                                           @NonNull String title,
                                           @NonNull String body,
                                           @Nullable String primaryLabel,
                                           @Nullable Runnable onPrimary,
                                           @Nullable String secondaryLabel,
                                           @Nullable Runnable onSecondary) {
        NoticeBannerPreference p = new NoticeBannerPreference(requireContext(),
                iconRes, containerColorRes, titleColorRes, title, body,
                primaryLabel, onPrimary, secondaryLabel, onSecondary);
        p.setPersistent(false);
        p.setSelectable(false);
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
                    requireContext(), iconRes, ContextCompat.getColor(requireContext(), R.color.oneui_text_primary)));
        } else {
            sw.setIconSpaceReserved(false);
        }
        sw.setSingleLineTitle(false);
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
     * available or manually overridden, or a clean inspectable row with an Unavailable badge otherwise.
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
            return addBadgeNavigationPref(cat, iconRes, title, summary,
                    getString(R.string.diag_state_unavailable),
                    R.color.oneui_warning, R.color.oneui_warning_container, onOpenDetail);
        }
        SeslSwitchPreferenceScreen sw = new SeslSwitchPreferenceScreen(requireContext());
        sw.setPersistent(false);
        if (iconRes != 0) {
            sw.setIconSpaceReserved(true);
            int iconTint = checked
                    ? ContextCompat.getColor(requireContext(), R.color.oneui_text_primary)
                    : ContextCompat.getColor(requireContext(), R.color.oneui_text_secondary);
            sw.setIcon(SeslDesignHelper.tintedIconColor(requireContext(), iconRes, iconTint));
        } else {
            sw.setIconSpaceReserved(false);
        }
        sw.setSingleLineTitle(false);
        sw.setTitle(title);
        sw.setSummary(summary);
        if (summaryColorRes != null) {
            sw.seslSetSummaryColor(resolveSemanticSummaryColor(summaryColorRes));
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
        addNoticeCardPref(gateCat,
                R.drawable.ic_oui_info_outline,
                R.color.oneui_warning_container,
                R.color.oneui_warning,
                "Unavailable on this phone",
                st.detail,
                null, null, null, null);
        boolean overrideOn = h.isManualOverrideOn(catKey);
        addSwitchPref(gateCat,
                "Manual override (advanced)",
                "Unlock these controls anyway. Use only if you installed custom ports or companion APKs.",
                overrideOn,
                true,
                checked -> {
                    SharedPreferences p = h.getSpoofPrefs();
                    p.edit().putBoolean(Config.K_OVERRIDE_PREFIX + catKey, checked).commit();
                    reloadScreen();
                });
        return overrideOn;
    }

    private int resolveCalmIconTint(@Nullable Integer colorRes) {
        if (colorRes != null && (colorRes == R.color.oneui_warning
                || colorRes == R.color.oneui_error || colorRes == R.color.oneui_success)) {
            return ContextCompat.getColor(requireContext(), colorRes);
        }
        return ContextCompat.getColor(requireContext(), R.color.oneui_text_primary);
    }

    private int resolveSemanticSummaryColor(int colorRes) {
        int surface = ContextCompat.getColor(requireContext(), R.color.oneui_surface);
        int fallback = ContextCompat.getColor(requireContext(), R.color.oneui_text_secondary);
        if (colorRes == R.color.oneui_primary) {
            return SeslDesignHelper.ensureReadableTextColor(
                    SeslDesignHelper.accentColor(requireContext()), surface, fallback);
        }
        return ContextCompat.getColor(requireContext(), colorRes);
    }

    protected int color(int colorRes) {
        Context c = getContext();
        return c != null ? ContextCompat.getColor(c, colorRes) : 0;
    }

    interface SwitchChangeHandler {
        void onChanged(boolean checked);
    }

    static boolean stackDetails(int widthDp,float fontScale) {
        return widthDp>0 && widthDp<380 || fontScale>=1.25f;
    }

    /** At cover widths move the status below the label, preserving the full text for TalkBack. */
    private static boolean putBelow(Preference row, PreferenceViewHolder holder, String value) {
        android.content.res.Configuration config=row.getContext().getResources().getConfiguration();
        if (value==null || value.isEmpty() || !stackDetails(config.screenWidthDp,config.fontScale)) return false;
        TextView summary=(TextView)holder.findViewById(android.R.id.summary);
        if (summary==null) return false;
        CharSequence original=row.getSummary();
        summary.setVisibility(View.VISIBLE);
        summary.setSingleLine(false);
        summary.setMaxLines(Integer.MAX_VALUE);
        summary.setEllipsize(null);
        summary.setText(original==null || original.length()==0 ? value : original+"\n"+value);
        return true;
    }

    private static final class ValuePreference extends Preference {
        private final String valueText;
        @Nullable private final Integer valueColorRes;

        ValuePreference(Context ctx, String valueText, @Nullable Integer valueColorRes) {
            super(ctx);
            this.valueText = valueText;
            this.valueColorRes = valueColorRes;
            setWidgetLayoutResource(R.layout.pref_widget_value);
        }

        @Override
        public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
            super.onBindViewHolder(holder);
            TextView titleView = (TextView) holder.findViewById(android.R.id.title);
            if (titleView != null) {
                titleView.setTextColor(ContextCompat.getColor(getContext(), R.color.oneui_text_primary));
            }
            TextView summaryView = (TextView) holder.findViewById(android.R.id.summary);
            if (summaryView != null) {
                summaryView.setTextColor(ContextCompat.getColor(getContext(), R.color.oneui_text_secondary));
            }
            TextView tv = (TextView) holder.findViewById(R.id.pref_value_text);
            if (tv != null) {
                tv.setVisibility(putBelow(this,holder,valueText)?View.GONE:View.VISIBLE);
                tv.setText(valueText);
                int col = valueColorRes != null
                        ? ContextCompat.getColor(getContext(), valueColorRes)
                        : ContextCompat.getColor(getContext(), R.color.oneui_text_secondary);
                tv.setTextColor(col);
            }
        }
    }

    private static final class ReadOnlyInfoPreference extends Preference {
        ReadOnlyInfoPreference(Context ctx) {
            super(ctx);
        }

        @Override
        public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
            super.onBindViewHolder(holder);
            TextView titleView = (TextView) holder.findViewById(android.R.id.title);
            if (titleView != null) {
                titleView.setTextColor(ContextCompat.getColor(getContext(), R.color.oneui_text_primary));
            }
            TextView summaryView = (TextView) holder.findViewById(android.R.id.summary);
            if (summaryView != null) {
                summaryView.setTextColor(ContextCompat.getColor(getContext(), R.color.oneui_text_secondary));
            }
        }
    }

    private static final class StatusBadgePreference extends Preference {
        @Nullable private final String badgeText;
        private final int badgeFgRes;
        private final int badgeBgRes;
        private final boolean showChevron;

        StatusBadgePreference(Context ctx, @Nullable String badgeText,
                              int badgeFgRes, int badgeBgRes, boolean showChevron) {
            super(ctx);
            this.badgeText = badgeText;
            this.badgeFgRes = badgeFgRes;
            this.badgeBgRes = badgeBgRes;
            this.showChevron = showChevron;
            setWidgetLayoutResource(R.layout.pref_widget_status_badge);
        }

        @Override
        public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
            super.onBindViewHolder(holder);
            TextView tvBadge = (TextView) holder.findViewById(R.id.pref_status_badge);
            ImageView ivChevron = (ImageView) holder.findViewById(R.id.pref_status_chevron);
            if (tvBadge != null) {
                if (badgeText != null && !badgeText.isEmpty()) {
                    tvBadge.setVisibility(putBelow(this,holder,badgeText)?View.GONE:View.VISIBLE);
                    tvBadge.setText(badgeText);
                    int bg = ContextCompat.getColor(getContext(), badgeBgRes);
                    int fg = badgeFgRes == R.color.oneui_primary
                            ? SeslDesignHelper.ensureReadableTextColor(
                                    SeslDesignHelper.accentColor(getContext()), bg,
                                    ContextCompat.getColor(getContext(), R.color.oneui_text_primary))
                            : ContextCompat.getColor(getContext(), badgeFgRes);
                    tvBadge.setTextColor(fg);
                    tvBadge.setBackgroundTintList(ColorStateList.valueOf(bg));
                } else {
                    tvBadge.setVisibility(View.GONE);
                }
            }
            if (ivChevron != null) {
                ivChevron.setVisibility(showChevron ? View.VISIBLE : View.GONE);
            }
        }
    }

    private static final class DestructivePreference extends Preference {
        DestructivePreference(Context ctx) {
            super(ctx);
        }

        @Override
        public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
            super.onBindViewHolder(holder);
            TextView titleView = (TextView) holder.findViewById(android.R.id.title);
            if (titleView != null) {
                titleView.setTextColor(ContextCompat.getColor(getContext(), R.color.oneui_error));
            }
        }
    }

    private static final class NoticeBannerPreference extends Preference {
        private final int iconRes;
        @Nullable private final Integer containerColorRes;
        @Nullable private final Integer titleColorRes;
        private final String bannerTitle;
        private final String bannerBody;
        @Nullable private final String primaryLabel;
        @Nullable private final Runnable onPrimary;
        @Nullable private final String secondaryLabel;
        @Nullable private final Runnable onSecondary;

        NoticeBannerPreference(Context ctx, int iconRes,
                               @Nullable Integer containerColorRes, @Nullable Integer titleColorRes,
                               String title, String body,
                               @Nullable String primaryLabel, @Nullable Runnable onPrimary,
                               @Nullable String secondaryLabel, @Nullable Runnable onSecondary) {
            super(ctx);
            this.iconRes = iconRes;
            this.containerColorRes = containerColorRes;
            this.titleColorRes = titleColorRes;
            this.bannerTitle = title;
            this.bannerBody = body;
            this.primaryLabel = primaryLabel;
            this.onPrimary = onPrimary;
            this.secondaryLabel = secondaryLabel;
            this.onSecondary = onSecondary;
            setLayoutResource(R.layout.pref_info_banner);
        }

        @Override
        public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
            super.onBindViewHolder(holder);
            Context ctx = getContext();
            View inner = holder.findViewById(R.id.pref_banner_inner);
            if (inner != null) {
                int fill = containerColorRes != null
                        ? ContextCompat.getColor(ctx, containerColorRes)
                        : ContextCompat.getColor(ctx, R.color.oneui_surface);
                inner.setBackgroundColor(fill);
            }
            ImageView iv = (ImageView) holder.findViewById(R.id.pref_banner_icon);
            if (iv != null) {
                if (iconRes != 0) {
                    iv.setVisibility(View.VISIBLE);
                    int tint = titleColorRes != null
                            ? ContextCompat.getColor(ctx, titleColorRes)
                            : ContextCompat.getColor(ctx, R.color.oneui_text_primary);
                    iv.setImageDrawable(SeslDesignHelper.tintedIconColor(ctx, iconRes, tint));
                } else {
                    iv.setVisibility(View.GONE);
                }
            }
            TextView tvTitle = (TextView) holder.findViewById(R.id.pref_banner_title);
            if (tvTitle != null) {
                tvTitle.setText(bannerTitle);
                tvTitle.setTextColor(titleColorRes != null
                        ? ContextCompat.getColor(ctx, titleColorRes)
                        : ContextCompat.getColor(ctx, R.color.oneui_text_primary));
            }
            TextView tvBody = (TextView) holder.findViewById(R.id.pref_banner_body);
            if (tvBody != null) {
                tvBody.setText(bannerBody);
            }
            View actions = holder.findViewById(R.id.pref_banner_actions);
            AppCompatButton btnP = (AppCompatButton) holder.findViewById(R.id.pref_banner_primary);
            AppCompatButton btnS = (AppCompatButton) holder.findViewById(R.id.pref_banner_secondary);
            boolean hasP = primaryLabel != null && onPrimary != null;
            boolean hasS = secondaryLabel != null && onSecondary != null;
            if (actions != null) {
                actions.setVisibility((hasP || hasS) ? View.VISIBLE : View.GONE);
            }
            if (btnP != null) {
                if (hasP) {
                    btnP.setVisibility(View.VISIBLE);
                    btnP.setSingleLine(false);
                    btnP.setEllipsize(null);
                    btnP.setMinHeight(SeslDesignHelper.dp(getContext(),48f));
                    btnP.setText(primaryLabel);
                    SeslDesignHelper.applyPrimaryPill(btnP);
                    btnP.setOnClickListener(v -> {
                        OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                        onPrimary.run();
                    });
                } else {
                    btnP.setVisibility(View.GONE);
                }
            }
            if (btnS != null) {
                if (hasS) {
                    btnS.setVisibility(View.VISIBLE);
                    btnS.setSingleLine(false);
                    btnS.setEllipsize(null);
                    btnS.setMinHeight(SeslDesignHelper.dp(getContext(),48f));
                    btnS.setText(secondaryLabel);
                    SeslDesignHelper.applySecondaryPill(btnS);
                    btnS.setOnClickListener(v -> {
                        OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                        onSecondary.run();
                    });
                } else {
                    btnS.setVisibility(View.GONE);
                }
            }
        }
    }
}
