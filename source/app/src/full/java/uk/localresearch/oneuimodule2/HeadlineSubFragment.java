package uk.localresearch.oneuimodule2;

import android.content.ComponentName;
import android.content.SharedPreferences;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.util.Collections;

/**
 * Dedicated SESL9 sub-page for Samsung Headline System UI Pill with One UI 9.5 guard
 * and SysUiCrashGuard circuit-breaker status & recovery.
 */
public final class HeadlineSubFragment extends BaseSeslPrefsFragment {
    private static final String ARG_ADVANCED = "advanced_only";
    static final String GOOGLE = "com.google.android.googlequicksearchbox";
    static final String GEMINI = "com.google.android.apps.bard";

    static HeadlineSubFragment newAdvanced() {
        HeadlineSubFragment f = new HeadlineSubFragment();
        android.os.Bundle b = new android.os.Bundle();
        b.putBoolean(ARG_ADVANCED, true);
        f.setArguments(b);
        return f;
    }

    private boolean isAdvancedOnly() {
        return getArguments() != null && getArguments().getBoolean(ARG_ADVANCED, false);
    }
    private static final String[] LIGHTING_KEYS = {
            "off", "nudge", "nowbar", "google_headline", "guiding_light", "google_nudge"
    };
    private static final String[] GUS_TYPE_KEYS = {"nudge_action_gus", "nudge_recall_gus"};
    private static final String[] GUS_TYPE_LABELS = {"nudge_action_gus", "nudge_recall_gus"};
    private Boolean saved;
    private boolean checking;
    private Boolean liveNotificationPresent;
    private Boolean mobileControlPresent;
    private boolean listenerGranted;

    @Override public void onResume() {
        super.onResume();
        SettingsHost h = host();
        if (h == null || checking) return;
        checking = true;
        android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
        h.runBackground(() -> {
            boolean enabled = PermanentSettings.headlineSaved();
            boolean granted = false;
            Boolean livePresent = null;
            Boolean mobilePresent = null;
            try {
                granted = requireContext().getSystemService(android.app.NotificationManager.class)
                        .isNotificationListenerAccessGranted(
                                new ComponentName(requireContext(), SuggestionsListenerService.class));
                if (granted) {
                    livePresent = SuggestionsListenerService.geminiLiveHeadlineNotificationPresent();
                    mobilePresent = SuggestionsListenerService.geminiMobileControlNotificationPresent();
                }
            } catch (Throwable ignored) {
                granted = false;
                livePresent = null;
                mobilePresent = null;
            }
            final boolean finalGranted = granted;
            final Boolean finalLive = livePresent;
            final Boolean finalMobile = mobilePresent;
            ui.post(() -> {
                checking = false;
                saved = enabled;
                listenerGranted = finalGranted;
                liveNotificationPresent = finalLive;
                mobileControlPresent = finalMobile;
                if (isAdded() && getView() != null) reloadScreen();
            });
        });
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
            if (host() != null) host().showToast(getString(R.string.ui_this_shortcut_is_unavailable_on_your_phone));
        }
    }

    private String lightingLabel(AiPresenceEffectView.Preset preset) {
        return UiLabels.text(requireContext(), AiPresenceEffectView.labelOf(preset));
    }

    private void promptLightingPreset(SharedPreferences prefs, SettingsHost h) {
        String current = Config.normalizeHeadlineLightingPreset(
                prefs.getString(Config.K_HEADLINE_LIGHTING_PRESET, Config.D_HEADLINE_LIGHTING_PRESET));
        String[] labels = new String[LIGHTING_KEYS.length];
        int idx = 0;
        for (int i = 0; i < LIGHTING_KEYS.length; i++) {
            labels[i] = lightingLabel(AiPresenceEffectView.parsePreset(LIGHTING_KEYS[i]));
            if (LIGHTING_KEYS[i].equals(current)) idx = i;
        }
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.ui_headline_lighting))
                .setSingleChoiceItems(labels, idx, (dialog, which) -> {
                    prefs.edit().putString(Config.K_HEADLINE_LIGHTING_PRESET, LIGHTING_KEYS[which]).commit();
                    if (getListView() != null) OneUiHaptics.play(getListView(), OneUiHaptics.Effect.CONFIRM);
                    dialog.dismiss();
                    h.onPrefChanged();
                    reloadScreen();
                })
                .setNegativeButton(getString(R.string.ui_cancel), null));
    }

    private void promptGusType(SharedPreferences prefs, SettingsHost h) {
        String current = Config.normalizeGusNudgeType(
                prefs.getString(Config.K_SYSUI_NUDGE_GUS_TYPE, Config.D_SYSUI_NUDGE_GUS_TYPE));
        int idx = "nudge_recall_gus".equals(current) ? 1 : 0;
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle("nudge_type")
                .setSingleChoiceItems(GUS_TYPE_LABELS, idx, (dialog, which) -> {
                    prefs.edit().putString(Config.K_SYSUI_NUDGE_GUS_TYPE, GUS_TYPE_KEYS[which]).commit();
                    dialog.dismiss();
                    h.onPrefChanged();
                    reloadScreen();
                })
                .setNegativeButton(getString(R.string.ui_cancel), null));
    }

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        final SettingsHost h = host();
        if (h == null) return;
        final SharedPreferences prefs = h.getSpoofPrefs();
        final boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_HEADLINE);
        final boolean advOnly = isAdvancedOnly();
        final boolean paused = SysUiCrashGuard.isPaused(requireContext());

        if (paused || advOnly) {
            PreferenceCategory guardCat = addCategory(screen, "Crash-Loop Protection");
            if (paused) {
                addActionPref(guardCat,
                        getString(R.string.ui_headline_automatically_paused),
                        getString(R.string.ui_system_ui_restarted_3_times_within_30),
                        R.color.oneui_error,
                        null);
                addActionPref(guardCat,
                        getString(R.string.ui_clear_crash_loop_pause_retry),
                        getString(R.string.ui_removes_the_safe_mode_lock_file_so),
                        R.color.oneui_primary,
                        () -> {
                            if (!h.runExclusiveAsync(() -> {
                                SysUiCrashGuard.clearPause(requireContext().getApplicationContext());
                                if (getActivity() != null) {
                                    getActivity().runOnUiThread(() -> {
                                        if (!isAdded()) return;
                                        if (getListView() != null) OneUiHaptics.play(getListView(), OneUiHaptics.Effect.CONFIRM);
                                        h.showToast(getString(R.string.ui_safe_mode_pause_cleared_restart_system_ui));
                                        reloadScreen();
                                    });
                                }
                            })) return;
                            h.showToast(getString(R.string.ui_clearing_safe_mode_pause));
                        });
            } else {
                addActionPref(guardCat,
                        getString(R.string.ui_crash_loop_guard_standing_by),
                        getString(R.string.ui_healthy_if_system_ui_ever_restarts_3),
                        R.color.oneui_success,
                        null);
            }
        }

        boolean google = h.pkgVersion(GOOGLE) != null && !CompatChecker.isPackageDisabled(requireContext(), GOOGLE);
        boolean selected = prefs.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE);
        boolean geminiLiveOn = prefs.getBoolean(Config.K_HEADLINE_GEMINI_LIVE, Config.D_HEADLINE_GEMINI_LIVE);
        String lightingKey = Config.normalizeHeadlineLightingPreset(
                prefs.getString(Config.K_HEADLINE_LIGHTING_PRESET, Config.D_HEADLINE_LIGHTING_PRESET));
        AiPresenceEffectView.Preset lightingPreset = AiPresenceEffectView.parsePreset(lightingKey);

        PreferenceCategory live = addCategory(screen, advOnly ? "Gemini Live diagnostics" : "Gemini Live");
        String state = saved == null ? "Checking Headline…" : AppReadiness.headline(
                h.isCategoryAvailable(CompatChecker.CAT_HEADLINE), google, saved, selected);
        Intent launch = h.safeLaunchIntent(GEMINI);
        if (!advOnly) {
            addActionPref(live, state,
                    getString(R.string.ui_start_live_in_gemini_then_switch_apps),
                    null, launch == null ? null : () -> open(launch));
            live.addPreference(new GlowActionButtonPreference(
                    requireContext(),
                    AiGlowButtonFrame.Style.GEMINI,
                    launch != null ? getString(R.string.ui_open_gemini_live) : getString(R.string.ui_set_up_gemini_api_key),
                    launch != null ? getString(R.string.ui_launch_gemini_to_start_a_live_session)
                            : getString(R.string.ui_connect_your_gemini_api_key_for_proactive),
                    true,
                    launch != null
                            ? () -> open(launch)
                            : () -> startActivity(new Intent(requireContext(), SuggestionsSettingsActivity.class)
                                    .putExtra("show_gemini_fallback", true))));
            if (lightingPreset != AiPresenceEffectView.Preset.OFF) {
                live.addPreference(new HeadlineLightingPreviewPreference(requireContext(), lightingPreset, true));
            }
            PreferenceCategory nowBarGlow = addCategory(screen, "Now Bar glow");
            boolean nowBarGlowOn = prefs.getBoolean(Config.K_NOW_BAR_AGSL_GLOW, Config.D_NOW_BAR_AGSL_GLOW);
            boolean nowBarSquircle = prefs.getBoolean(Config.K_NOW_BAR_AGSL_SQUIRCLE, Config.D_NOW_BAR_AGSL_SQUIRCLE);
            boolean nowBarBlur = prefs.getBoolean(Config.K_NOW_BAR_AGSL_BLUR, Config.D_NOW_BAR_AGSL_BLUR);
            addSwitchPref(nowBarGlow,
                    getString(R.string.ui_now_bar_agsl_glow),
                    "Off by default. When on, System UI draws Samsung's extracted Now Bar AGSL glow around the lock-screen Now Bar. Tick com.android.systemui in Vector and restart System UI. This is separate from the in-app lighting preview.",
                    nowBarGlowOn,
                    unlocked,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_NOW_BAR_AGSL_GLOW, checked).commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });
            addSwitchPref(nowBarGlow,
                    getString(R.string.ui_squircle_path),
                    getString(R.string.ui_off_uses_agsl_now_bar_roundrect_on_2),
                    nowBarSquircle,
                    unlocked && nowBarGlowOn,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_NOW_BAR_AGSL_SQUIRCLE, checked).commit();
                        h.onPrefChanged();
                    });
            addSwitchPref(nowBarGlow,
                    getString(R.string.ui_glow_blur),
                    getString(R.string.ui_on_by_default_when_you_enable_the),
                    nowBarBlur,
                    unlocked && nowBarGlowOn,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_NOW_BAR_AGSL_BLUR, checked).commit();
                        h.onPrefChanged();
                    });
            addActionPref(nowBarGlow,
                    getString(R.string.ui_how_to_test_the_now_bar_glow),
                    "1. Leave this off unless you are testing. 2. Tick com.android.systemui in Vector. 3. Restart System UI only. Never use a KernelSU soft reboot while Galaxy Labs Full folders is on. 4. Wake the lock screen with a Now Bar activity. The glow pauses on Always On Display, screen off, Reduce Motion, and when the Now Bar is hidden.",
                    null,
                    null);
        }

        PreferenceCategory headlineGlow = addCategory(screen, "Headline pill glow");
        boolean headlineAgslOn = prefs.getBoolean(Config.K_HEADLINE_AGSL_GLOW, Config.D_HEADLINE_AGSL_GLOW);
        boolean headlineSquircle = prefs.getBoolean(Config.K_HEADLINE_AGSL_SQUIRCLE, Config.D_HEADLINE_AGSL_SQUIRCLE);
        boolean headlineBlur = prefs.getBoolean(Config.K_HEADLINE_AGSL_BLUR, Config.D_HEADLINE_AGSL_BLUR);
        boolean headlineGoogleEnergyOn = prefs.getBoolean(Config.K_HEADLINE_GOOGLE_ENERGY, Config.D_HEADLINE_GOOGLE_ENERGY);
        addSwitchPref(headlineGlow,
                getString(R.string.ui_headline_pill_agsl_glow_test),
                "Off by default. Test option that mounts an unclipped outer AGSL halo strictly on AI agent and automation Headline pills (never Music, Call, Timer, or Sports, keeping Samsung's stock Media and Call accent rings untouched). Preserves native Gemini Live and Bixby effects when already present, keeps touches pass-through, and pauses on screen off, AoD, Reduce Motion, and hidden pills. Tick com.android.systemui in Vector and restart System UI.",
                headlineAgslOn,
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_HEADLINE_AGSL_GLOW, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        addSwitchPref(headlineGlow,
                getString(R.string.ui_headline_squircle_path),
                getString(R.string.ui_off_uses_agsl_now_bar_roundrect_on),
                headlineSquircle,
                unlocked && headlineAgslOn,
                checked -> {
                    prefs.edit().putBoolean(Config.K_HEADLINE_AGSL_SQUIRCLE, checked).commit();
                    h.onPrefChanged();
                });
        addSwitchPref(headlineGlow,
                getString(R.string.ui_headline_glow_blur),
                getString(R.string.ui_on_by_default_when_headline_agsl_glow),
                headlineBlur,
                unlocked && headlineAgslOn,
                checked -> {
                    prefs.edit().putBoolean(Config.K_HEADLINE_AGSL_BLUR, checked).commit();
                    h.onPrefChanged();
                });
        if (!advOnly) {
            addSwitchPref(headlineGlow,
                    getString(R.string.ui_google_energy_glow_gemini_nudge),
                    getString(R.string.ui_off_by_default_switches_proactive_assistance_and),
                    headlineGoogleEnergyOn,
                    unlocked,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_HEADLINE_GOOGLE_ENERGY, checked).commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });

            addSwitchPref(live,
                    getString(R.string.ui_gemini_live_in_headline),
                    getString(R.string.ui_off_by_default_works_with_native_headline),
                    geminiLiveOn,
                    unlocked,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_HEADLINE_GEMINI_LIVE, checked).commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });
        }
        addActionPref(live,
                getString(R.string.ui_gemini_live_in_headline_readiness),
                Config.describeGeminiLiveHeadlineReadiness(selected, geminiLiveOn, listenerGranted, liveNotificationPresent),
                null,
                null);
        addActionPref(live,
                getString(R.string.ui_google_mobile_control_channel),
                Config.describeGeminiMobileControlDiagnostic(listenerGranted, mobileControlPresent),
                null,
                null);
        if (!listenerGranted) {
            addNavigationPref(live, R.drawable.ic_oui_notification_outline,
                    getString(R.string.ui_notification_access),
                    getString(R.string.ui_grant_access_so_oneui_pro_can_check),
                    null, () -> open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        }
        if (google) {
            boolean allowed = android.os.Build.VERSION.SDK_INT < 33 ||
                    requireContext().getPackageManager().checkPermission(
                            "android.permission.POST_NOTIFICATIONS", GOOGLE) == PackageManager.PERMISSION_GRANTED;
            addNavigationPref(live, R.drawable.ic_oui_notification_outline,
                    getString(R.string.ui_google_notifications), allowed ? getString(R.string.ui_check_live_and_ongoing_updates) : getString(R.string.ui_notifications_are_blocked),
                    null, () -> open(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, GOOGLE)));
        }
        addNavigationPref(live, R.drawable.ic_oui_settings_outline,
                "Galaxy Headline", Boolean.TRUE.equals(saved)
                        ? getString(R.string.ui_saved_on_this_phone_no_vector_override) : getString(R.string.ui_use_superuser_to_check_or_change_the),
                null, () -> GalaxyHeadlineFragment.open(h));

        PreferenceCategory lighting = addCategory(screen, "Headline lighting preview");
        lighting.addPreference(new HeadlineLightingPreviewPreference(requireContext(), lightingPreset, false));
        lighting.addPreference(new GlowActionButtonPreference(
                requireContext(),
                AiGlowButtonFrame.Style.MUSIC,
                getString(R.string.headline_preview_glow, lightingLabel(lightingPreset)),
                getString(R.string.ui_tap_to_switch_the_in_app_lighting),
                false,
                () -> promptLightingPreset(prefs, h)));
        addActionPref(lighting,
                getString(R.string.ui_about_this_preview),
                getString(R.string.ui_these_previews_simulate_the_shader_look_inside),
                null,
                null);

        PreferenceCategory gus = addCategory(screen, "GUS nudge test");
        boolean gusOn = prefs.getBoolean(Config.K_SYSUI_NUDGE_GUS_TEST, Config.D_SYSUI_NUDGE_GUS_TEST);
        String gusType = Config.normalizeGusNudgeType(
                prefs.getString(Config.K_SYSUI_NUDGE_GUS_TYPE, Config.D_SYSUI_NUDGE_GUS_TYPE));
        addSwitchPref(gus,
                getString(R.string.ui_gus_nudge_test_hook),
                getString(R.string.ui_off_by_default_when_on_system_ui),
                gusOn,
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_SYSUI_NUDGE_GUS_TEST, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        addActionPref(gus,
                "nudge_type",
                gusType,
                null,
                () -> promptGusType(prefs, h));
        addActionPref(gus,
                getString(R.string.ui_post_gus_self_test_notification),
                "Posts a OneUi Pro test notification. The reply bridge still ignores this package. The GUS hook matches the dedicated test id instead. Then expand the shade and run adb logcat -s SmartReplyNudge.",
                null,
                () -> {
                    if (GusNudgeSelfTest.post(requireContext())) {
                        h.showToast(getString(R.string.ui_posted_gus_self_test_notification));
                    } else {
                        h.showToast(getString(R.string.ui_could_not_post_the_test_notification_allow));
                    }
                });
        addActionPref(gus,
                getString(R.string.ui_how_to_test_on_a_phone),
                "1. Turn the test hook on and pick nudge_type. 2. Tick com.android.systemui in Vector and restart System UI. 3. Post the self-test notification, or receive a real message notification. 4. Run adb logcat -s SmartReplyNudge OneUI10SysUiReplies. NudgeEnergyEffectView on stock One UI 9.0 SystemUI is unverified.",
                null,
                null);

        CompatChecker.DeviceSnapshot snap = h.getDeviceSnapshot();
        PreferenceCategory understander = addCategory(screen, "Gemini Understander");
        addActionPref(understander,
                snap != null && snap.agentUnderstanderStub ? getString(R.string.ui_stub_only_install)
                        : (snap != null && snap.agentUnderstanderVer != null ? getString(R.string.ui_installed_package) : getString(R.string.ui_readiness_check)),
                CompatChecker.describeAgentUnderstander(snap),
                null,
                null);
        addSwitchPref(understander,
                getString(R.string.ui_google_app_model_spoof),
                getString(R.string.ui_off_by_default_when_on_the_google),
                h.isPresetOn(Config.PRESET_GEMINI_AGENT),
                google,
                checked -> {
                    h.togglePresetWithFeatureSync(Config.PRESET_GEMINI_AGENT, checked);
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        addActionPref(understander,
                getString(R.string.ui_scope_the_google_app_only),
                "Tick com.google.android.googlequicksearchbox in Vector if you enable the switch. Do not scope Gemini Understander for Samsung floating features. Samsung Pass stays unhooked.",
                null,
                null);

        PreferenceCategory ctl = addCategory(screen, "Advanced");
        addSwitchPref(ctl,
                getString(R.string.ui_vector_override_for_headline),
                getString(R.string.ui_optional_with_module_hooks_on_and_system),
                prefs.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE),
                selected || (unlocked && !paused),
                checked -> {
                    prefs.edit().putBoolean(Config.K_SYSUI_HEADLINE, checked).commit();
                    h.onPrefChanged();
                });

        PreferenceCategory act = addCategory(screen, "Actions & Requirements");
        addActionPref(act,
                R.drawable.ic_oui_restart,
                getString(R.string.ui_restart_system_ui_now),
                getString(R.string.ui_reloads_system_ui_once_status_bar_flashes),
                null,
                () -> h.promptRestartPackages(Collections.emptyList(), true));
        addActionPref(act,
                getString(R.string.ui_if_a_pill_is_missing),
                getString(R.string.ui_check_that_google_shows_a_live_notification),
                null,
                null);
        addActionPref(act,
                getString(R.string.ui_view_technical_flags),
                getString(R.string.ui_inspect_exact_system_ui_properties_and_semfloatingfeature),
                null,
                () -> h.showMonospaceDialog(
                        getString(R.string.ui_samsung_headline_flags),
                        "Package: com.android.systemui\n"
                                + Config.PROP_SYSUI_HEADLINE + " = true\n"
                                + Config.PROP_BLOCK_BIXBY_EFFECT + " = false\n"
                                + Config.FF_AI_VERSION + " = 20271\n"
                                + Config.FF_SYSUI_BRIEF_NOTIF + " = TRUE\n"
                                + Config.FF_COMMON_AI_AGENT + " = "
                                + (Config.shouldOverrideSysUiAiAgent(selected, geminiLiveOn) ? "TRUE (requested)" : "unchanged") + "\n"
                                + "BarRune.STATUS_BAR_HEADLINE = "
                                + (Config.shouldForceSysUiAgentEffects(selected, geminiLiveOn, headlineGoogleEnergyOn) ? "true" : "unchanged") + "\n"
                                + "NotiRune.NOTI_ONGOING_ACTIVITY_AGENT_EFFECT = "
                                + (Config.shouldForceSysUiAgentEffects(selected, geminiLiveOn, headlineGoogleEnergyOn) ? "true" : "unchanged") + "\n"
                                + "Headline pill glow: agsl=" + headlineAgslOn + ", googleEnergy=" + headlineGoogleEnergyOn,
                        "Headline Flags"));
    }
}
