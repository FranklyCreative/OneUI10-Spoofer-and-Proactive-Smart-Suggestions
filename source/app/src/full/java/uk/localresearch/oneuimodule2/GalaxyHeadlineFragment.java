package uk.localresearch.oneuimodule2;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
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
    private final Handler main = new Handler(Looper.getMainLooper());
    private String value;
    private String feedback;
    private boolean working;
    private boolean checkedWithRoot;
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

    @Override public void onResume() {
        super.onResume();
        if (owner() && !working) read(false);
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
        working = true;
        feedback = null;
        reloadScreen();
        Runnable task = () -> {
            String result = PermanentSettings.readHeadline(elevated);
            main.post(() -> {
                if (!current(token)) return;
                working = false;
                value = result;
                checkedWithRoot = elevated && FLAG.accepts(result);
                if (elevated && !checkedWithRoot) {
                    feedback = "Couldn’t read Headline. Check that OneUi Pro has Superuser access and try again.";
                }
                reloadScreen();
            });
        };
        if (!elevated) h.runBackground(task);
        else if (!h.runExclusiveAsync(task)) {
            working = false;
            reloadScreen();
        }
    }

    @Override protected void buildPreferences(@NonNull PreferenceScreen screen) {
        SettingsHost h = host();
        if (h == null) return;
        PreferenceCategory mainCard = addCategory(screen, "Saved phone setting");
        if (!owner()) {
            addActionPref(mainCard, "Unavailable here",
                    "Open OneUi Pro in the main profile on a compatible Samsung Galaxy.", null, null);
            return;
        }
        boolean known = FLAG.accepts(value);
        boolean on = FLAG.enabled(value);
        boolean supported = CompatChecker.supportsNativeHeadline(h.getDeviceSnapshot());
        boolean paused = SysUiCrashGuard.isPaused(requireContext());
        boolean allowed = supported && !paused;
        String before = value;

        SwitchPreferenceCompat sw = addSwitchPref(mainCard, "Use Galaxy Headline",
                "Show a timer, call or other live activity in a pill at the top of your screen.",
                on, !working && known && (on || allowed), null);
        sw.setOnPreferenceChangeListener((preference, next) -> {
            confirm(before, FLAG.encode(Boolean.TRUE.equals(next)), false);
            return false; // Display only the value read back from the phone.
        });

        String state = working ? "Checking phone setting…" : !known ? "Can’t read this setting"
                : value.isEmpty() && !checkedWithRoot ? "System default or hidden"
                : "Saved value · " + FLAG.describe(value);
        String detail = feedback != null ? feedback : working ? "Please wait."
                : !known || (value.isEmpty() && !checkedWithRoot)
                ? "Tap to check with Superuser. This only reads the setting."
                : "Tap to check again with Superuser. A saved value can take effect after System UI restarts.";
        addActionPref(mainCard, state, detail, null, working ? null : () -> read(true));

        if (!supported || paused) {
            addActionPref(mainCard, paused ? "Crash protection is on" : "Requires compatible System UI",
                    paused ? "System UI restarted repeatedly. You can still turn off the saved setting."
                            : "Turning this on requires a supported One UI 9.5 or newer build with Android 17 or later.",
                    R.color.oneui_warning, null);
        }

        PreferenceCategory about = addCategory(screen, "How it works");
        addActionPref(about, "No Vector required",
                "Allow Superuser when you change this setting. You can leave Module hooks off. "
                        + "You don’t need Shizuku, Gemini, an API key or notification access for OneUi Pro.",
                null, null);
        addActionPref(about, R.drawable.ic_oui_restart, "Restart System UI",
                "Review the restart after changing Headline, or wait until you restart your phone.",
                null, () -> h.promptRestartPackages(Collections.emptyList(), true)).setEnabled(!working);
        Intent clock = h.safeLaunchIntent("com.sec.android.app.clockpackage");
        addActionPref(about, clock == null ? "Try a timer" : "Open Clock to try a timer",
                "Start a timer and leave Clock. Only supported live notifications can show a pill.",
                null, clock == null ? null : () -> {
                    try { startActivity(clock); }
                    catch (ActivityNotFoundException | SecurityException unavailable) {
                        h.showToast("Open Clock manually to try a timer.");
                    }
                });

        PreferenceCategory options = addCategory(screen, "More options");
        String original = PermanentSettings.originals(requireContext()).getString(FLAG.name(), null);
        if (FLAG.accepts(original)) {
            addActionPref(options, "Restore original setting",
                    "Before your first change · " + FLAG.describe(original), R.color.oneui_primary,
                    () -> confirm(before, original, true))
                    .setEnabled(!working && known && (allowed || !FLAG.enabled(original)));
        }
        boolean override = h.getSpoofPrefs().getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE);
        addNavigationPref(options, R.drawable.ic_oui_settings_outline, "Optional Vector override",
                override ? "Selected · This can keep Headline on when the saved setting is off."
                        : "Off · Leave this off when using Superuser alone.",
                null, () -> h.navigateToSubPage(HeadlineSubFragment.newAdvanced(),
                        "System UI Advanced", "Optional Vector features"));
    }

    private void confirm(String before, String target, boolean restore) {
        if (working || !owner() || !FLAG.accepts(before) || !FLAG.accepts(target)) return;
        boolean enabling = FLAG.enabled(target);
        if (enabling && !canEnable()) return;
        String action = restore ? "Restore" : enabling ? "Turn on" : "Turn off";
        String message = FLAG.describe(before) + " → " + FLAG.describe(target)
                + "\n\nSuperuser will change one phone setting. It can survive a restart or uninstall. "
                + "OneUi Pro checks the result and keeps the original value for you."
                + (enabling ? "" : "\n\nSamsung’s own settings or a Vector override may still show live activities.")
                + "\n\nRestart System UI separately when you’re ready.";
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle(restore ? "Restore Galaxy Headline?" : action + " Galaxy Headline?")
                .setMessage(message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(action, (d, w) -> apply(before, target)));
    }

    private void apply(String before, String target) {
        SettingsHost h = host();
        if (h == null || working || !isAdded() || getView() == null || !owner()
                || !FLAG.accepts(before) || !FLAG.accepts(target)
                || (FLAG.enabled(target) && !canEnable())) return;
        Context app = requireContext().getApplicationContext();
        int token = ++generation;
        working = true;
        feedback = null;
        if (!h.runExclusiveAsync(() -> {
            PermanentOption.Result result = PermanentSettings.change(app, FLAG, before, target);
            main.post(() -> {
                if (!current(token)) return;
                working = false;
                if (result == PermanentOption.Result.VERIFIED) {
                    checkedWithRoot = true;
                    value = target;
                    feedback = "Verified with Superuser. Restart System UI below when you’re ready.";
                    h.showToast("Galaxy Headline · " + FLAG.describe(target) + " · Verified");
                } else {
                    checkedWithRoot = false;
                    value = null;
                    feedback = result == PermanentOption.Result.STALE
                            ? "The value changed or Superuser couldn’t read it. Tap to check with Superuser."
                            : result.message + " Tap to check with Superuser.";
                }
                reloadScreen();
            });
        })) working = false;
        reloadScreen();
    }
}
