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
    private static final String[] LIGHTING_LABELS = {
            "Off", "Now Nudge", "Now Bar", "Google Headline (approx.)",
            "Guiding Light (in-app)", "Google nudge glow (approx.)"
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
            if (host() != null) host().showToast("This shortcut is unavailable on your phone.");
        }
    }

    private void promptLightingPreset(SharedPreferences prefs, SettingsHost h) {
        String current = Config.normalizeHeadlineLightingPreset(
                prefs.getString(Config.K_HEADLINE_LIGHTING_PRESET, Config.D_HEADLINE_LIGHTING_PRESET));
        int idx = 0;
        for (int i = 0; i < LIGHTING_KEYS.length; i++) {
            if (LIGHTING_KEYS[i].equals(current)) { idx = i; break; }
        }
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle("Headline lighting")
                .setSingleChoiceItems(LIGHTING_LABELS, idx, (dialog, which) -> {
                    prefs.edit().putString(Config.K_HEADLINE_LIGHTING_PRESET, LIGHTING_KEYS[which]).commit();
                    if (getListView() != null) OneUiHaptics.play(getListView(), OneUiHaptics.Effect.CONFIRM);
                    dialog.dismiss();
                    h.onPrefChanged();
                    reloadScreen();
                })
                .setNegativeButton("Cancel", null));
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
                .setNegativeButton("Cancel", null));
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
                        "Headline automatically paused",
                        "System UI restarted 3+ times within 30 seconds, so Headline entered safe-mode bypass to keep your phone safe.",
                        R.color.oneui_error,
                        null);
                addActionPref(guardCat,
                        "Clear crash-loop pause & retry",
                        "Removes the safe-mode lock file so Headline can activate on next System UI restart",
                        R.color.oneui_primary,
                        () -> {
                            if (!h.runExclusiveAsync(() -> {
                                SysUiCrashGuard.clearPause(requireContext().getApplicationContext());
                                if (getActivity() != null) {
                                    getActivity().runOnUiThread(() -> {
                                        if (!isAdded()) return;
                                        if (getListView() != null) OneUiHaptics.play(getListView(), OneUiHaptics.Effect.CONFIRM);
                                        h.showToast("Safe-mode pause cleared. Restart System UI when ready.");
                                        reloadScreen();
                                    });
                                }
                            })) return;
                            h.showToast("Clearing safe-mode pause...");
                        });
            } else {
                addActionPref(guardCat,
                        "Crash-loop guard standing by",
                        "Healthy. If System UI ever restarts 3 times within 30 seconds, System UI hooks pause automatically.",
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
                    "Start Live in Gemini, then switch apps. Samsung needs an ongoing Live notification to show a pill. "
                            + "The small assistant panel alone does not confirm a Live session.",
                    null, launch == null ? null : () -> open(launch));
            live.addPreference(new GlowActionButtonPreference(
                    requireContext(),
                    AiGlowButtonFrame.Style.GEMINI,
                    launch != null ? "Open Gemini Live" : "Set up Gemini API key",
                    launch != null ? "Launch Gemini to start a live session"
                            : "Connect your Gemini API key for Proactive Assistance pills",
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
                    "Now Bar AGSL glow",
                    "Off by default. When on, System UI draws Samsung's extracted Now Bar AGSL glow around the lock-screen Now Bar. Tick com.android.systemui in Vector and restart System UI. This is separate from the in-app lighting preview.",
                    nowBarGlowOn,
                    unlocked,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_NOW_BAR_AGSL_GLOW, checked).commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });
            addSwitchPref(nowBarGlow,
                    "Squircle path",
                    "Off uses agsl_now_bar_roundrect. On uses agsl_now_bar_squircle. Restart System UI after changing it.",
                    nowBarSquircle,
                    unlocked && nowBarGlowOn,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_NOW_BAR_AGSL_SQUIRCLE, checked).commit();
                        h.onPrefChanged();
                    });
            addSwitchPref(nowBarGlow,
                    "Glow blur",
                    "On by default when you enable the glow. Applies a crisp feathered hardware blur tuned from Pass 2's 0.015 uniform radius (never the raw 45 px blob). Turn off to skip blur; Pass 2 AGSL is never compiled with radius 0.",
                    nowBarBlur,
                    unlocked && nowBarGlowOn,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_NOW_BAR_AGSL_BLUR, checked).commit();
                        h.onPrefChanged();
                    });
            addActionPref(nowBarGlow,
                    "How to test the Now Bar glow",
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
                "Headline pill AGSL glow (test)",
                "Off by default. Test option that mounts an unclipped outer AGSL halo strictly on AI agent and automation Headline pills (never Music, Call, Timer, or Sports, keeping Samsung's stock Media and Call accent rings untouched). Preserves native Gemini Live and Bixby effects when already present, keeps touches pass-through, and pauses on screen off, AoD, Reduce Motion, and hidden pills. Tick com.android.systemui in Vector and restart System UI.",
                headlineAgslOn,
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_HEADLINE_AGSL_GLOW, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        addSwitchPref(headlineGlow,
                "Headline squircle path",
                "Off uses agsl_now_bar_roundrect. On uses agsl_now_bar_squircle on Headline pills. Restart System UI after changing it.",
                headlineSquircle,
                unlocked && headlineAgslOn,
                checked -> {
                    prefs.edit().putBoolean(Config.K_HEADLINE_AGSL_SQUIRCLE, checked).commit();
                    h.onPrefChanged();
                });
        addSwitchPref(headlineGlow,
                "Headline glow blur",
                "On by default when Headline AGSL glow is enabled. Uses a crisp tight hardware blur tailored for compact status-bar pills (never compiles Pass 2 AGSL with radius 0).",
                headlineBlur,
                unlocked && headlineAgslOn,
                checked -> {
                    prefs.edit().putBoolean(Config.K_HEADLINE_AGSL_BLUR, checked).commit();
                    h.onPrefChanged();
                });
        if (!advOnly) {
            addSwitchPref(headlineGlow,
                    "Google Energy glow (Gemini & Nudge)",
                    "Off by default. Switches Proactive Assistance and Now Nudge chips (NudgeEnergyEffectView) to Google's native 16-stop Gemini AGSL shader and provides Google Energy fallback strictly on Google and Gemini Headline pills when no native effect is attached. Never injects onto Music, Call, Timer, or Sports Headline pills. Restart System UI after changing it.",
                    headlineGoogleEnergyOn,
                    unlocked,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_HEADLINE_GOOGLE_ENERGY, checked).commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });

            addSwitchPref(live,
                    "Gemini Live in Headline",
                    "Off by default. Works with native Headline or Permanent unlocks even when the Headline hook switch is off. Requests SEC_FLOATING_FEATURE_COMMON_SUPPORT_AI_AGENT, aligns NotiRune Gemini demo and agent effect flags plus BarRune.STATUS_BAR_HEADLINE after System UI initialises, enables AllowedOngoingActivityListManager.isRonAgentApp for Google and Gemini (GOOGLE_SHADER), and matches Google Live notifications (id 100/101). Restart System UI after changing it.",
                    geminiLiveOn,
                    unlocked,
                    checked -> {
                        prefs.edit().putBoolean(Config.K_HEADLINE_GEMINI_LIVE, checked).commit();
                        h.onPrefChanged();
                        if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                    });
        }
        addActionPref(live,
                "Gemini Live in Headline readiness",
                Config.describeGeminiLiveHeadlineReadiness(selected, geminiLiveOn, listenerGranted, liveNotificationPresent),
                null,
                null);
        addActionPref(live,
                "Google mobile control channel",
                Config.describeGeminiMobileControlDiagnostic(listenerGranted, mobileControlPresent),
                null,
                null);
        if (!listenerGranted) {
            addNavigationPref(live, R.drawable.ic_oui_notification_outline,
                    "Notification access",
                    "Grant access so OneUi Pro can check the Google Live notification",
                    null, () -> open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        }
        if (google) {
            boolean allowed = android.os.Build.VERSION.SDK_INT < 33 ||
                    requireContext().getPackageManager().checkPermission(
                            "android.permission.POST_NOTIFICATIONS", GOOGLE) == PackageManager.PERMISSION_GRANTED;
            addNavigationPref(live, R.drawable.ic_oui_notification_outline,
                    "Google notifications", allowed ? "Check Live and ongoing updates" : "Notifications are blocked",
                    null, () -> open(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, GOOGLE)));
        }
        addNavigationPref(live, R.drawable.ic_oui_settings_outline,
                "Saved Headline setting", Boolean.TRUE.equals(saved)
                        ? "On · No extra hook needed" : "Review the phone setting",
                null, () -> h.navigateToSubPage(new PermanentUnlocksFragment(), "Permanent unlocks", "Samsung Headline"));

        PreferenceCategory lighting = addCategory(screen, "Headline lighting preview");
        HeadlineLightingPreviewPreference sample=new HeadlineLightingPreviewPreference(requireContext(),lightingPreset,false);
        lighting.addPreference(sample);
        boolean still=OneUiSparkleView.isReduceMotion(requireContext());
        addSwitchPref(lighting,"Compare reduced motion",still
                        ? "Android has reduced motion enabled. This preview stays still."
                        : lightingPreset==AiPresenceEffectView.Preset.OFF
                        ? "Choose a lighting effect to compare it with a still frame."
                        : "Pause the sample at a still frame. Your live Headline settings stay unchanged.",
                still,!still && lightingPreset!=AiPresenceEffectView.Preset.OFF,sample::setStill);
        addActionPref(lighting, "Preview glow: " + AiPresenceEffectView.labelOf(lightingPreset),
                "Choose a lighting effect for the preview above.", null,
                () -> promptLightingPreset(prefs, h));
        addActionPref(lighting,
                "About this preview",
                "These previews simulate the shader look inside OneUi Pro. They are not a capture of stock System UI or PDI. Now Nudge uses travelling colour blobs. Now Bar uses a sweeping border trail. Google Headline (approx.) approximates the Gemini Live pill glow. Guiding Light (in-app) approximates PDI tint and radial glow. Native Guiding Light needs SDK 35. Google nudge glow (approx.) approximates GUS energy dots. RuntimeShader needs SDK 33. Older phones use a painted fallback.",
                null,
                null);

        PreferenceCategory gus = addCategory(screen, "GUS nudge test");
        boolean gusOn = prefs.getBoolean(Config.K_SYSUI_NUDGE_GUS_TEST, Config.D_SYSUI_NUDGE_GUS_TEST);
        String gusType = Config.normalizeGusNudgeType(
                prefs.getString(Config.K_SYSUI_NUDGE_GUS_TYPE, Config.D_SYSUI_NUDGE_GUS_TYPE));
        addSwitchPref(gus,
                "GUS nudge test hook",
                "Off by default. When on, System UI Ranking.getNudgeActions can receive test chips with a selectable nudge_type so NudgeEnergyEffectView may draw Google-coloured dots. Tick System UI in Vector and restart System UI. This does not hook Settings, Pass, Wallet or banking apps.",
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
                "Post GUS self-test notification",
                "Posts a OneUi Pro test notification. The reply bridge still ignores this package. The GUS hook matches the dedicated test id instead. Then expand the shade and run adb logcat -s SmartReplyNudge.",
                null,
                () -> {
                    if (GusNudgeSelfTest.post(requireContext())) {
                        h.showToast("Posted GUS self-test notification.");
                    } else {
                        h.showToast("Could not post the test notification. Allow notifications first.");
                    }
                });
        addActionPref(gus,
                "How to test on a phone",
                "1. Turn the test hook on and pick nudge_type. 2. Tick com.android.systemui in Vector and restart System UI. 3. Post the self-test notification, or receive a real message notification. 4. Run adb logcat -s SmartReplyNudge OneUI10SysUiReplies. NudgeEnergyEffectView on stock One UI 9.0 SystemUI is unverified.",
                null,
                null);

        CompatChecker.DeviceSnapshot snap = h.getDeviceSnapshot();
        PreferenceCategory understander = addCategory(screen, "Gemini Understander");
        boolean placeholder = snap != null && snap.agentUnderstanderStub;
        androidx.preference.Preference status = new androidx.preference.Preference(requireContext());
        status.setPersistent(false);
        status.setIconSpaceReserved(false);
        status.setSingleLineTitle(false);
        status.setTitle(placeholder ? "Only a placeholder is installed"
                : (snap != null && snap.agentUnderstanderVer != null ? "Package installed" : "Check availability"));
        status.setSummary("Show details");
        status.setOnPreferenceClickListener(pref -> {
            if (getListView() != null) OneUiHaptics.play(getListView(), OneUiHaptics.Effect.TAP);
            boolean show = "Show details".contentEquals(pref.getSummary());
            pref.setSummary(show ? CompatChecker.describeAgentUnderstander(snap) : "Show details");
            return true;
        });
        understander.addPreference(status);
        addSwitchPref(understander,
                "Google app model spoof",
                "Requires identity spoof. Reports SM-S958B to the Google app. This cannot activate a placeholder.",
                h.isPresetOn(Config.PRESET_GEMINI_AGENT),
                google,
                checked -> {
                    h.togglePresetWithFeatureSync(Config.PRESET_GEMINI_AGENT, checked);
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        addActionPref(understander,
                "Scope the Google app only",
                "In Vector, select Google only. Leave Gemini Understander and Samsung Pass unchecked.",
                null,
                null);

        PreferenceCategory ctl = addCategory(screen, "Advanced");
        addSwitchPref(ctl,
                "Enable Samsung Headline hook",
                "Forces the pill on while the module is active. Manage the saved phone setting under Permanent unlocks.",
                prefs.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE),
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_SYSUI_HEADLINE, checked).commit();
                    h.onPrefChanged();
                });

        PreferenceCategory act = addCategory(screen, "Actions & Requirements");
        addActionPref(act,
                R.drawable.ic_oui_restart,
                "Restart System UI now",
                "Reloads System UI once (status bar flashes ~2 seconds; never soft-reboots)",
                null,
                () -> h.promptRestartPackages(Collections.emptyList(), true));
        addActionPref(act,
                "If a pill is missing",
                "Check that Google shows a Live notification and QuickStar allows ongoing status chips. "
                        + "If the saved Headline setting is on, leave the optional hook off. "
                        + "A normal Gemini notification may have no corresponding pill.",
                null,
                null);
        addActionPref(act,
                "View technical flags",
                "Inspect exact System UI properties and SemFloatingFeature keys",
                null,
                () -> h.showMonospaceDialog(
                        "Samsung Headline Flags",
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
