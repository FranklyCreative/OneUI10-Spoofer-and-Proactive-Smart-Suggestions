package uk.localresearch.oneuimodule2;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.UserManager;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;

import java.util.Collections;

/** Native Samsung Headline. The saved phone flag is independent of the Vector override. */
public final class GalaxyHeadlineFragment extends BaseSeslPrefsFragment {
    private static final PermanentOption FLAG = PermanentOption.HEADLINE;
    private static final String RECHECK = "headline_needs_superuser_check";
    private final Handler main = new Handler(Looper.getMainLooper());
    private String value;
    private String feedback;
    private boolean working;
    private boolean checkedWithRoot;
    private boolean needsCheck;
    private int generation;

    static void open(SettingsHost host) {
        if (host != null) host.navigateToSubPage(new GalaxyHeadlineFragment(),
                FLAG.title, "Status bar · Superuser");
    }

    static void addEntry(BaseSeslPrefsFragment parent, PreferenceCategory category) {
        parent.addNavigationPref(category, R.drawable.ic_oui_notification_outline,
                FLAG.title, "Live activities in the status bar · Superuser only", null,
                () -> open(parent.host()));
    }

    private boolean owner() {
        UserManager users = requireContext().getSystemService(UserManager.class);
        return users != null && users.isSystemUser() && "samsung".equalsIgnoreCase(Build.MANUFACTURER);
    }

    private boolean canEnable() {
        SettingsHost h = host();
        return h != null && owner() && CompatChecker.supportsNativeHeadline(h.getDeviceSnapshot())
                && !SysUiCrashGuard.isPaused(requireContext());
    }

    @Override public void onCreate(Bundle state) {
        // Preserve uncertainty across a fold or process recreation. Never save or replay an action.
        if (state != null) needsCheck = state.getBoolean(RECHECK);
        super.onCreate(state);
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean(RECHECK, needsCheck);
    }

    @Override public void onResume() {
        super.onResume();
        if (owner() && !working && !needsCheck) read(false);
    }

    @Override public void onDestroyView() {
        generation++;
        working = false;
        value = null;
        checkedWithRoot = false;
        feedback = null;
        super.onDestroyView();
    }

    private boolean current(int token) {
        return generation == token && isAdded() && getView() != null;
    }

    private void read(boolean elevated) {
        SettingsHost h = host();
        if (h == null || working || !owner()) return;
        int token = ++generation;
        boolean previousCheck = needsCheck;
        String previousFeedback = feedback;
        working = true;
        needsCheck = elevated;
        feedback = null;
        reloadScreen();
        Runnable task = () -> {
            PermanentSettings.PropertyRead result = PermanentSettings.readHeadline(elevated);
            main.post(() -> finishRead(token, elevated, result.value, result.timedOut));
        };
        if (!elevated) h.runBackground(task);
        else if (!h.runExclusiveAsync(task)) {
            working = false;
            needsCheck = previousCheck;
            feedback = previousFeedback;
            reloadScreen();
        }
    }

    void finishRead(int token, boolean elevated, String result, boolean timedOut) {
        if (!current(token) || !working) return;
        working = false;
        // A Superuser prompt can pause the activity. A later ordinary read may confirm
        // the same explicit value, but a blank read could just be a hidden property.
        checkedWithRoot = FLAG.accepts(result) && (elevated
                || (checkedWithRoot && !result.isEmpty() && result.equals(value)));
        needsCheck = elevated && !checkedWithRoot;
        // An unsuccessful read must not make a previously saved On switch look turned off.
        if (!needsCheck) value = result;
        feedback = needsCheck ? getString(timedOut ? R.string.headline_timeout : R.string.headline_access,
                getString(R.string.app_label)) : null;
        reloadScreen();
    }

    private String stateLabel(String raw) {
        if (!FLAG.accepts(raw)) return getString(R.string.diag_state_unavailable);
        if (raw.isEmpty()) return getString(R.string.headline_default);
        return getString(FLAG.enabled(raw) ? R.string.sesl_switchbar_on : R.string.sesl_switchbar_off);
    }

    private boolean knownValue() {
        return !needsCheck && FLAG.accepts(value) && (!value.isEmpty() || checkedWithRoot);
    }

    @Override protected void buildPreferences(@NonNull PreferenceScreen screen) {
        SettingsHost h = host();
        if (h == null) return;
        PreferenceCategory mainCard = addCategory(screen, "Saved phone setting");
        if (!owner()) {
            addActionPref(mainCard, getString(R.string.ui_unavailable_here),
                    getString(R.string.ui_open_oneui_pro_in_the_main_profile), null, null);
            return;
        }
        boolean known = knownValue();
        boolean on = FLAG.enabled(value);
        boolean supported = CompatChecker.supportsNativeHeadline(h.getDeviceSnapshot());
        boolean paused = SysUiCrashGuard.isPaused(requireContext());
        boolean allowed = supported && !paused;
        String before = value;

        SwitchPreferenceCompat sw = addSwitchPref(mainCard, getString(R.string.ui_use_galaxy_headline),
                getString(R.string.ui_show_a_timer_call_or_other_live),
                on, !working && known && (on || allowed), null);
        sw.setOnPreferenceChangeListener((preference, next) -> {
            confirm(before, FLAG.encode(Boolean.TRUE.equals(next)), false);
            return false; // Display only the value read back from the phone.
        });

        String state = working && needsCheck ? getString(R.string.headline_waiting)
                : working ? getString(R.string.headline_checking) : needsCheck ? getString(R.string.headline_check)
                : !known ? getString(R.string.headline_saved_check)
                : getString(checkedWithRoot ? R.string.headline_verified : R.string.headline_saved, stateLabel(value));
        String detail = feedback != null ? feedback : working && needsCheck
                ? getString(R.string.headline_trust, getString(R.string.app_label))
                : working ? getString(R.string.headline_wait)
                : needsCheck ? getString(R.string.headline_unconfirmed)
                : !known ? getString(R.string.headline_hidden)
                : getString(checkedWithRoot ? R.string.headline_recheck : R.string.headline_read_only);
        addActionPref(mainCard, state, detail, null, working ? null : () -> read(true));

        if (!supported || paused) {
            addActionPref(mainCard, paused ? getString(R.string.ui_crash_protection_is_on) : getString(R.string.ui_requires_compatible_system_ui),
                    paused ? getString(R.string.ui_system_ui_restarted_repeatedly_you_can_still)
                            : getString(R.string.ui_turning_this_on_requires_a_supported_one),
                    R.color.oneui_warning, null);
        }

        PreferenceCategory about = addCategory(screen, "How it works");
        addActionPref(about, getString(R.string.ui_no_vector_required),
                getString(R.string.ui_allow_superuser_when_you_change_this_setting),
                null, null);
        addActionPref(about, R.drawable.ic_oui_restart, getString(R.string.ui_restart_system_ui),
                getString(R.string.ui_review_the_restart_after_changing_headline_or),
                null, () -> h.promptRestartPackages(Collections.emptyList(), true)).setEnabled(!working);
        Intent clock = h.safeLaunchIntent(InstalledAppIcons.CLOCK);
        InstalledAppIcons.bind(addActionPref(about, clock == null ? getString(R.string.ui_try_a_timer) : getString(R.string.ui_open_clock_to_try_a_timer),
                getString(R.string.ui_start_a_timer_and_leave_clock_only),
                null, clock == null ? null : () -> {
                    try { startActivity(clock); }
                    catch (ActivityNotFoundException | SecurityException unavailable) {
                        h.showToast(getString(R.string.ui_open_clock_manually_to_try_a_timer));
                    }
                }), InstalledAppIcons.CLOCK);

        PreferenceCategory options = addCategory(screen, "More options");
        String original = PermanentSettings.originals(requireContext()).getString(FLAG.name(), null);
        if (FLAG.accepts(original)) {
            addActionPref(options, getString(R.string.ui_restore_original_setting),
                    getString(R.string.headline_original, stateLabel(original)), R.color.oneui_primary,
                    () -> confirm(before, original, true))
                    .setEnabled(!working && known && (allowed || !FLAG.enabled(original)));
        }
        boolean override = h.getSpoofPrefs().getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE);
        addNavigationPref(options, R.drawable.ic_oui_settings_outline, getString(R.string.ui_optional_vector_override),
                override ? getString(R.string.ui_selected_this_can_keep_headline_on_when)
                        : getString(R.string.ui_off_leave_this_off_when_using_superuser),
                null, () -> h.navigateToSubPage(HeadlineSubFragment.newAdvanced(),
                        "System UI Advanced", "Optional Vector features"));
    }

    private void confirm(String before, String target, boolean restore) {
        if (working || !owner() || !knownValue() || !value.equals(before) || !FLAG.accepts(target)) return;
        boolean enabling = FLAG.enabled(target);
        if (enabling && !canEnable()) return;
        String action = getString(restore ? R.string.headline_restore
                : enabling ? R.string.headline_on : R.string.headline_off);
        String message = getString(R.string.headline_compare, stateLabel(before), stateLabel(target))
                + "\n\n" + getString(R.string.headline_consent)
                + (enabling ? "" : "\n\n" + getString(R.string.headline_caveat))
                + "\n\n" + getString(R.string.headline_restart_note);
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle(restore ? getString(R.string.ui_restore_galaxy_headline) : getString(enabling ? R.string.headline_confirm_on : R.string.headline_confirm_off))
                .setMessage(message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(action, (d, w) -> apply(before, target)));
    }

    static String changeFeedback(Context context, PermanentOption.Result result) {
        String reason;
        switch (result) {
            case VERIFIED:
                return context.getString(R.string.headline_success);
            case STALE:
                return context.getString(R.string.headline_stale);
            case BACKUP_FAILED:
                reason = context.getString(R.string.headline_error_backup_failed);
                break;
            case UNVERIFIED:
                reason = context.getString(R.string.headline_error_unverified);
                break;
            case UNAVAILABLE:
            default:
                reason = context.getString(R.string.headline_error_unavailable, context.getString(R.string.app_label));
        }
        return context.getString(R.string.headline_retry, reason);
    }

    private void apply(String before, String target) {
        SettingsHost h = host();
        if (h == null || working || !isAdded() || getView() == null || !owner()
                || !knownValue() || !value.equals(before) || !FLAG.accepts(target)
                || (FLAG.enabled(target) && !canEnable())) return;
        Context app = requireContext().getApplicationContext();
        int token = ++generation;
        working = true;
        needsCheck = true;
        feedback = null;
        if (!h.runExclusiveAsync(() -> {
            PermanentOption.Result result = PermanentSettings.change(app, FLAG, before, target);
            main.post(() -> {
                if (!current(token)) return;
                working = false;
                feedback = changeFeedback(requireContext(), result);
                if (result == PermanentOption.Result.VERIFIED) {
                    needsCheck = false;
                    checkedWithRoot = true;
                    value = target;
                    h.showToast(getString(R.string.headline_notice, stateLabel(target)));
                } else {
                    checkedWithRoot = false;
                    value = null;
                }
                reloadScreen();
            });
        })) {
            working = false;
            needsCheck = false;
        }
        reloadScreen();
    }
}
