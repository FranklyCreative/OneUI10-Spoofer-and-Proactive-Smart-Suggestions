package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Dedicated SESL9 PreferenceFragmentCompat sub-page for each individual Galaxy AI suite.
 * Keeps every AI domain focused, uncluttered, and backed by live diagnostics & quick actions.
 */
public final class AiSuiteSubFragment extends BaseSeslPrefsFragment {

    private static final String ARG_SUITE = "suite_id";

    static final String SUITE_AI_SELECT = "ai_select";
    static final String SUITE_WRITING = "writing";
    static final String SUITE_PHOTO = "photo";
    static final String SUITE_HEALTH = "health";
    static final String SUITE_NOW = "now";
    static final String SUITE_MORE_AI = "more_ai";

    private boolean bixbyProbeRunning;
    private static final String BIXBY_CHECK = "private_bixby_check";

    private static String bixbyInstallation(Context app) {
        try {
            android.content.pm.PackageInfo info = app.getPackageManager()
                    .getPackageInfo("com.samsung.android.bixby.agent", 0);
            if (info.applicationInfo == null || !info.applicationInfo.enabled) return null;
            return info.firstInstallTime + "/" + info.lastUpdateTime + "/" + info.getLongVersionCode();
        } catch (PackageManager.NameNotFoundException | SecurityException missing) {
            return null;
        }
    }

    private final SharedPreferences.OnSharedPreferenceChangeListener checkListener = (prefs, key) -> {
        if (!bixbyProbeRunning && isResumed() && (key == null || "checked".equals(key))
                && getArguments() != null && SUITE_AI_SELECT.equals(getArguments().getString(ARG_SUITE))) {
            if (getView() != null) getView().post(() -> { if (isResumed()) reloadScreen(); });
        }
    };

    @Override public void onStart() {
        super.onStart();
        requireContext().getSharedPreferences(BIXBY_CHECK, Context.MODE_PRIVATE)
                .registerOnSharedPreferenceChangeListener(checkListener);
    }

    @Override public void onStop() {
        requireContext().getSharedPreferences(BIXBY_CHECK, Context.MODE_PRIVATE)
                .unregisterOnSharedPreferenceChangeListener(checkListener);
        super.onStop();
    }


    static AiSuiteSubFragment newInstance(String suiteId) {
        AiSuiteSubFragment f = new AiSuiteSubFragment();
        Bundle args = new Bundle();
        args.putString(ARG_SUITE, suiteId);
        f.setArguments(args);
        return f;
    }

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        final SettingsHost h = host();
        if (h == null) return;
        String suite = getArguments() != null ? getArguments().getString(ARG_SUITE, SUITE_AI_SELECT) : SUITE_AI_SELECT;
        switch (suite) {
            case SUITE_WRITING:
                buildWritingSuite(screen, h);
                break;
            case FeatureSearch.GALLERY_MORE:
                buildPhotoMore(screen, h);
                break;
            case FeatureSearch.GALLERY_HELP:
                buildPhotoHelp(screen, h);
                break;
            case SUITE_PHOTO:
                buildPhotoSuite(screen, h);
                break;
            case SUITE_HEALTH:
                buildHealthSuite(screen, h);
                break;
            case SUITE_WIDGETS:
                buildBriefOptions(screen, h);
                break;
            case SUITE_NOW:
                buildNowSuite(screen, h);
                break;
            case SUITE_MORE_AI:
                buildMoreAiSuite(screen, h);
                break;
            case SUITE_AI_SELECT:
            default:
                buildAiSelectSuite(screen, h);
                break;
        }
    }

    // ==================== 1. AI SELECT & ASK BIXBY ====================
    private void buildAiSelectSuite(PreferenceScreen screen, SettingsHost h) {
        final SharedPreferences prefs = h.getSpoofPrefs();
        final CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
        boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_AI_SELECT);

        PreferenceCategory ctl = addCategory(screen, "AI Select & Ask Bixby");
        addSwitchPref(ctl,
                getString(R.string.ui_enable_ai_select_ask_bixby),
                getString(R.string.ui_unlocks_ask_bixby_and_my_collection_ui),
                h.isPresetOn("aiselect"),
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "aiselect", checked).commit();
                    h.onPrefChanged();
                });
        addSwitchPref(ctl,
                getString(R.string.ui_bixby_ai_voice_wakeup),
                getString(R.string.ui_applies_ai_safe_bixby_flags_inside_bixby),
                h.isPresetOn("bixby"),
                unlocked,
                checked -> h.togglePresetWithFeatureSync("bixby", checked));

        // Redesigned Ask Bixby compatibility diagnostics (distinct states; never green when unverified)
        FloatingFeaturePatchHelper.PatchStatus ff = FloatingFeaturePatchHelper.probeReadOnly();
        String bixTier = "Not installed";
        boolean bixPrivileged = false;
        boolean launchProv = false;
        boolean settingsProv = false;
        boolean sigMatch = false;
        try {
            PackageManager pm = requireContext().getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo("com.samsung.android.bixby.agent", 0);
            if (ai != null) {
                bixTier = BugReportCollector.classifyInstallTier(ai.flags, ai.sourceDir);
                bixPrivileged = bixTier.startsWith("system/");
            }
            launchProv = pm.resolveContentProvider("com.samsung.android.bixby.agent.launchbixbyprovider", 0) != null;
            settingsProv = pm.resolveContentProvider("com.samsung.android.bixby.agent.common.settings.public", 0) != null;
            sigMatch = pm.checkSignatures("com.samsung.android.app.smartcapture", "com.samsung.android.bixby.agent")
                    == PackageManager.SIGNATURE_MATCH;
        } catch (Throwable ignored) {}

        Context app = requireContext().getApplicationContext();
        SharedPreferences checks = app.getSharedPreferences(BIXBY_CHECK, Context.MODE_PRIVATE);
        String installation = bixbyInstallation(app);
        long checkedAt = checks.getLong("checked", 0);
        AskBixbyDiagnostics.OnboardingState bixbyOnboardingState = AskBixbyDiagnostics.lastObservationState(
                installation,
                checks.getString("installation", null),
                checkedAt,
                System.currentTimeMillis(),
                checks.getString("status", null),
                checks.contains("result") ? checks.getBoolean("result", false) : null);
        if (checkedAt != 0 && bixbyOnboardingState == AskBixbyDiagnostics.OnboardingState.UNVERIFIED) {
            checks.edit().remove("installation").remove("result").remove("status").remove("checked").apply();
        }

        AskBixbyDiagnostics.Report report = AskBixbyDiagnostics.evaluateState(
                device != null ? device.sdkInt : android.os.Build.VERSION.SDK_INT,
                device != null ? device.realAiInt : 0,
                ff.aiPatched || ff.bindMounted,
                ff.shortLabel(),
                device != null ? device.smartCaptureVer : null,
                device != null ? device.bixbyVer : null,
                bixTier,
                bixPrivileged,
                launchProv,
                settingsProv,
                sigMatch,
                device != null ? device.sepCategory : null,
                bixbyOnboardingState);

        PreferenceCategory gates = addCategory(screen,
                getString(R.string.diag_ask_bixby_header) + " \u00b7 " + report.headerSummary());
        for (int i = 0; i < report.gates.size(); i++) {
            final AskBixbyDiagnostics.GateResult gate = report.gates.get(i);
            final boolean isGate1 = (i == 0);
            final boolean isGate3 = (i == 2);
            DiagState displayState = (isGate3 && bixbyProbeRunning) ? DiagState.CHECKING : gate.state;
            String displaySummary = (isGate3 && bixbyProbeRunning)
                    ? "Checking Bixby onboarding..." : gate.summary;
            if (isGate3 && !bixbyProbeRunning && bixbyOnboardingState != AskBixbyDiagnostics.OnboardingState.UNVERIFIED) {
                displaySummary += " · Last checked " + java.text.DateFormat.getDateTimeInstance(
                        java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(new java.util.Date(checkedAt));
            }
            addDiagnosticPref(gates,
                    displayState,
                    gate.title,
                    displaySummary,
                    bixbyProbeRunning && isGate3 ? "Checking" : gate.badge,
                    () -> showDiagnosticDetailDialog(h, gate, isGate1, isGate3));
        }

        addActionPref(gates, getString(R.string.tour_root_title), getString(R.string.ui_check_this_app_s_root_session_without), null, () -> {
            android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
            h.runExclusiveAsync(() -> {
                String problem = RootLogBridge.rootIssue();
                ui.post(() -> {
                    if (!isResumed() || getView() == null) return;
                    androidx.appcompat.app.AlertDialog.Builder dialog = new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                            .setTitle(problem == null ? getString(R.string.ui_root_access_verified) : getString(R.string.ui_root_check_incomplete))
                            .setMessage(problem == null ? getString(R.string.ui_run_advanced_check_to_verify_bixby_setup)
                                    : problem + "\n\nCheck " + Config.PKG + " in the active manager. No logs were collected.")
                            .setNegativeButton(getString(R.string.ui_common_coffee_close),null);
                    if (problem != null) {
                        Intent manager = h.safeLaunchIntent(RootManager.BAKA);
                        if (manager != null) dialog.setPositiveButton(getString(R.string.ui_open_root_manager), (d,w) -> openPage(manager,"Open your root manager manually."));
                    }
                    SeslGlassHelper.showGlassDialog(dialog);
                });
            });
        });

        // Put the opt-in advanced check ahead of general quick actions
        addNavigationPref(gates,
                R.drawable.ic_oui_labs_outline,
                getString(R.string.diag_run_advanced),
                bixbyProbeRunning
                        ? getString(R.string.ui_running_opt_in_root_probe)
                        : getString(R.string.ui_opt_in_root_check_for_bixby_onboarding),
                null,
                () -> {
                    if (bixbyProbeRunning) return;
                    String before = bixbyInstallation(app);
                    android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
                    if (!h.runExclusiveAsync(() -> {
                        String log = null;
                        try {
                            log = BugReportCollector.collectRootLogs();
                        } finally {
                            String res = log;
                            Boolean parsed = AskBixbyDiagnostics.parseOnboardingFromProbe(res);
                            SharedPreferences.Editor edit = checks.edit().clear();
                            if (before != null && before.equals(bixbyInstallation(app))) {
                                edit.putString("installation", before)
                                        .putLong("checked", System.currentTimeMillis());
                                if (Boolean.TRUE.equals(parsed)) {
                                    edit.putString("status", "verified").putBoolean("result", true);
                                } else if (Boolean.FALSE.equals(parsed)) {
                                    edit.putString("status", "incomplete").putBoolean("result", false);
                                } else {
                                    edit.putString("status", "failed");
                                }
                            }
                            edit.apply();
                            ui.post(() -> {
                                bixbyProbeRunning = false;
                                if (!isResumed() || getView() == null) return;
                                reloadScreen();
                                if (res != null) h.showMonospaceDialog(getString(R.string.ui_ask_bixby_advanced_check), res, "Ask Bixby Probe");
                            });
                        }
                    })) return;
                    bixbyProbeRunning = true;
                    reloadScreen();
                    h.showToast(getString(R.string.ui_running_opt_in_ask_bixby_advanced_check));
                });

        addQuickActionsAndFlags(screen, h, "Bixby", "com.samsung.android.bixby.agent",
                Arrays.asList("com.samsung.android.app.smartcapture",
                        "com.samsung.android.bixby.agent",
                        "com.samsung.android.bixby.wakeup"),
                "Package: com.samsung.android.app.smartcapture\n"
                        + Config.FF_AI_VERSION + " = " + prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION) + "\n"
                        + Config.FF_COMMON_SUPPORT_BIXBY + " = TRUE\n"
                        + Config.FF_DISABLE_NATIVE_AI + " = FALSE");
    }

    private void showDiagnosticDetailDialog(SettingsHost h, AskBixbyDiagnostics.GateResult gate,
                                            boolean offerXmlPatcher, boolean offerSepHint) {
        android.content.Context ctx = requireContext();
        float d = getResources().getDisplayMetrics().density;
        android.widget.LinearLayout wrap = new android.widget.LinearLayout(ctx);
        wrap.setOrientation(android.widget.LinearLayout.VERTICAL);
        wrap.setPadding(Math.round(22f * d), Math.round(12f * d), Math.round(22f * d), Math.round(8f * d));

        for (int i = 0; i < gate.detailRows.size(); i++) {
            String[] pair = gate.detailRows.get(i);
            android.widget.LinearLayout row = new android.widget.LinearLayout(ctx);
            row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            row.setPadding(0, Math.round(6f * d), 0, Math.round(6f * d));

            android.widget.TextView k = new androidx.appcompat.widget.AppCompatTextView(ctx);
            k.setText(pair[0]);
            k.setTextSize(14f);
            k.setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.oneui_text_secondary));
            row.addView(k, new android.widget.LinearLayout.LayoutParams(
                    0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            android.widget.TextView v = new androidx.appcompat.widget.AppCompatTextView(ctx);
            v.setText(pair[1]);
            v.setTextSize(14f);
            v.setGravity(android.view.Gravity.END);
            v.setTextAlignment(android.view.View.TEXT_ALIGNMENT_VIEW_END);
            v.setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.oneui_text_primary));
            v.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            row.addView(v, new android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT));
            wrap.addView(row);
        }

        androidx.appcompat.app.AlertDialog.Builder b = new androidx.appcompat.app.AlertDialog.Builder(ctx)
                .setTitle(gate.title)
                .setView(wrap)
                .setPositiveButton(R.string.diag_copy_details, (dlg, w) ->
                        h.copyToClipboard(gate.title, gate.formatTechnicalDetails(), "Technical details copied."))
                .setNegativeButton(getString(R.string.ui_common_coffee_close), null);
        if ((offerXmlPatcher || offerSepHint) && gate.state == DiagState.WARNING) {
            b.setNeutralButton(getString(R.string.ui_open_xml_patcher), (dlg, w) ->
                    h.navigateToSubPage(new AiXmlPatchSubFragment(),
                            "Live AI XML Patcher", FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() + " safe tags \u00b7 zero reboot"));
        }
        SeslGlassHelper.showGlassDialog(b);
    }

    // ==================== 2. WRITING, TRANSCRIPT & BIXBY AI ====================
    private void buildWritingSuite(PreferenceScreen screen, SettingsHost h) {
        final SharedPreferences prefs = h.getSpoofPrefs();
        final CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
        boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_WRITING_TRANSCRIPT);

        PreferenceCategory ctl = addCategory(screen, "Writing & Transcript Assist");
        addSwitchPref(ctl,
                getString(R.string.ui_enable_writing_transcript_bixby_ai),
                getString(R.string.ui_ai_safe_mode_keeps_one_ui_version),
                prefs.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE),
                unlocked,
                checked -> {
                    SharedPreferences.Editor ed = prefs.edit().putBoolean(Config.K_AI_ASSIST_SUITE, checked);
                    if (checked) {
                        ed.putBoolean(Config.K_PRESET_PREFIX + "writing_assist", true);
                        ed.putBoolean(Config.K_PRESET_PREFIX + "transcript_assist", true);
                    } else {
                        ed.putBoolean(Config.K_PRESET_PREFIX + "writing_assist", false);
                        ed.putBoolean(Config.K_PRESET_PREFIX + "transcript_assist", false);
                        ed.putBoolean(Config.K_PRESET_PREFIX + "bixby", false);
                    }
                    ed.commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        InstalledAppIcons.bind(addSwitchPref(ctl,
                getString(R.string.ui_writing_assist_keyboard_scs_intellivoice),
                getString(R.string.ui_samsung_keyboard_samsung_core_services_and_intellivoice),
                h.isPresetOn("writing_assist"),
                unlocked,
                checked -> {
                    h.togglePresetWithFeatureSync("writing_assist", checked);
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                }), InstalledAppIcons.KEYBOARD);
        InstalledAppIcons.bind(addSwitchPref(ctl,
                getString(R.string.ui_transcript_assist_voice_recorder),
                getString(R.string.ui_samsung_voice_recorder_transcripts_summaries_and_speaker),
                h.isPresetOn("transcript_assist"),
                unlocked,
                checked -> {
                    h.togglePresetWithFeatureSync("transcript_assist", checked);
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                }), Config.AppGate.SCHEDULE.pkg);
        InstalledAppIcons.bind(addNavigationPref(ctl,
                R.drawable.ic_oui_bixby,
                getString(R.string.ui_bixby_ai_voice_wakeup),
                (h.isPresetOn("bixby") ? "On" : "Off") + " \u00b7 Managed under Bixby & Samsung Internet",
                null,
                () -> h.navigateToSubPage(new FeatureHubFragments.BixbyInternetFeatureFragment(),
                        "Bixby & Samsung Internet", "AI Select, automation & browser")), InstalledAppIcons.BIXBY);

        addGate(ctl, h, Config.AppGate.SCHEDULE, "Scheduled recording",
                "Show scheduling in Voice Recorder on One UI 9.5 or later. No recording starts here.",
                unlocked && prefs.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE));

        PreferenceCategory det = addCategory(screen, "Detected components");
        addVersionRow(det, "Samsung Keyboard", InstalledAppIcons.KEYBOARD, device != null ? device.honeyboardVer : null);
        addVersionRow(det, "Samsung Voice Recorder", Config.AppGate.SCHEDULE.pkg, device != null ? device.voiceNoteVer : null);
        addVersionRow(det, "Samsung Core Services (SCS)", "com.samsung.android.scs", device != null ? device.scsVer : null);
        addVersionRow(det, "IntelliVoice Service", "com.samsung.android.intellivoiceservice", device != null ? device.intelliVoiceVer : null);
        addVersionRow(det, "Bixby Agent", InstalledAppIcons.BIXBY, device != null ? device.bixbyVer : null);
        addVersionRow(det, "Bixby Voice Wakeup", "com.samsung.android.bixby.wakeup", device != null ? device.bixbyWakeupVer : null);

        String appLabel = h.safeLaunchIntent("com.sec.android.app.voicenote") != null ? "Voice Recorder" : "Bixby";
        String appPkg = h.safeLaunchIntent("com.sec.android.app.voicenote") != null
                ? "com.sec.android.app.voicenote" : "com.samsung.android.bixby.agent";
        addQuickActionsAndFlags(screen, h, appLabel, appPkg,
                Arrays.asList("com.samsung.android.honeyboard",
                        "com.sec.android.app.voicenote",
                        "com.samsung.android.intellivoiceservice",
                        "com.samsung.android.scs",
                        "com.samsung.android.bixby.agent",
                        "com.samsung.android.bixby.wakeup"),
                "Packages: honeyboard, voicenote, intellivoiceservice, scs, bixby.agent, bixby.wakeup\n"
                        + Config.FF_GENAI_LLM_VERSION + " = 0.81\n"
                        + Config.FF_GENAI_FOUNDATION_MODEL + " = 3B\n"
                        + Config.FF_GENAI_OFFLINE_LLM + " = TRUE\n"
                        + Config.FF_COMMON_AI_AGENT + " = TRUE\n"
                        + Config.FF_AUDIO_MULTISOURCE_SEPARATOR + " = {FastScanning_6, SourceSeparator_4, Version_1.3.0}\n"
                        + Config.FF_COMMON_AWESOME_INTEL + " = (empty)");
        FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                FullToolsSubFragments.SEC_COMPANIONS,
                getString(R.string.ui_companion_samsung_apk_matrix_keyboard_voice_recorder));
    }

    // The system's Shorts redirect requires a Samsung signature permission. Use
    // the public hub for it and check the editor's own Gen video page separately.
    private void addGalleryButtons(PreferenceCategory group, SettingsHost h, String editor, boolean editorReady) {
        SharedPreferences prefs = h.getSpoofPrefs();
        boolean menuOn = prefs.getBoolean(Config.K_GALLERY_AI_MENU, Config.D_GALLERY_AI_MENU);
        boolean supported = false;
        try {
            long build = requireContext().getPackageManager()
                    .getPackageInfo(GalleryMenuPolicy.PACKAGE, 0).getLongVersionCode();
            supported = GalleryMenuPolicy.supported(GalleryMenuPolicy.PACKAGE, build);
        } catch (PackageManager.NameNotFoundException | SecurityException ignored) {}
        addSwitchPref(group, getString(R.string.ui_shorts_button),
                supported ? getString(R.string.ui_show_shorts_when_you_select_5_30)
                        : getString(R.string.ui_only_supported_on_samsung_gallery_16_0),
                menuOn, supported || menuOn, checked -> {
                    prefs.edit().putBoolean(Config.K_GALLERY_AI_MENU, checked).commit();
                    h.onPrefChanged();
                });
        PackageManager pm = requireContext().getPackageManager();
        boolean tabOn = prefs.getBoolean(Config.K_VIDEO_TAB, Config.D_VIDEO_TAB);
        boolean tabSupported = false;
        if (editorReady) {
            try {
                android.content.pm.PackageInfo pkg = pm.getPackageInfo(editor, 0);
                tabSupported = GalleryMenuPolicy.supportsEditor(pkg.packageName,
                        pkg.getLongVersionCode(), pkg.versionName);
            } catch (PackageManager.NameNotFoundException | SecurityException ignored) {}
        }
        addSwitchPref(group, getString(R.string.ui_gen_video_tab),
                tabSupported ? getString(R.string.ui_show_gen_video_beside_style_in_photo)
                        : getString(R.string.ui_requires_samsung_photo_editor_4_0_12),
                tabOn, tabSupported || tabOn, checked -> {
                    prefs.edit().putBoolean(Config.K_VIDEO_TAB, checked).commit();
                    h.onPrefChanged();
                });
    }

    private void addGalleryLinks(PreferenceScreen screen, SettingsHost h, String editor,
                                 boolean editorReady, boolean galleryReady) {
        Intent video = new Intent("com.samsung.android.settings.action.INTELLIGENCE_SERVICE_SETTINGS")
                .setClassName(editor, editor + ".GenVideoSettingsActivity");
        PackageManager pm = requireContext().getPackageManager();
        PreferenceCategory shortcuts = addCategory(screen, "Open in Samsung apps");
        addNavigationPref(shortcuts, R.drawable.ic_oui_image_outline, getString(R.string.ui_shorts),
                AppReadiness.shortsSettings(available(h, "com.samsung.storyservice")),
                null, h::openSamsungGalaxyAiSettings);

        android.content.pm.ResolveInfo target = editorReady ? pm.resolveActivity(video, 0) : null;
        android.content.pm.ActivityInfo info = target == null ? null : target.activityInfo;
        boolean accessible = info != null && info.enabled && info.exported
                && editor.equals(info.packageName) && (info.permission == null
                || requireContext().checkSelfPermission(info.permission) == PackageManager.PERMISSION_GRANTED);
        String guide = AppReadiness.genVideo(editorReady, accessible);
        if (accessible) {
            InstalledAppIcons.bind(addNavigationPref(shortcuts, R.drawable.ic_oui_image_outline, getString(R.string.ui_gen_video_settings), guide,
                    null, () -> openPage(video, "Gen video settings are unavailable.")), GalleryMenuPolicy.EDITOR);
        } else {
            addActionPref(shortcuts, getString(R.string.ui_gen_video_settings), guide, null, null);
        }
        Intent gallery = galleryReady ? h.safeLaunchIntent("com.sec.android.gallery3d") : null;
        String move = "Open Gallery, then choose a photo → Photo assist → Adjust.";
        if (gallery != null && editorReady) {
            InstalledAppIcons.bind(addNavigationPref(shortcuts, R.drawable.ic_oui_image_outline, getString(R.string.ui_recompose), move,
                    null, () -> openPage(gallery, "Gallery is unavailable.")), GalleryMenuPolicy.PACKAGE);
        } else {
            addActionPref(shortcuts, getString(R.string.ui_recompose), getString(R.string.ui_check_that_gallery_and_photo_editor_are), null, null);
        }
    }

    private void openPage(Intent intent, String message) {
        try {
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException | SecurityException e) {
            SettingsHost h = host();
            if (h != null) h.showToast(message);
        }
    }

    // ==================== 3. PHOTO ASSIST & CREATIVE STUDIO ====================
    private void buildPhotoSuite(PreferenceScreen screen, SettingsHost h) {
        SharedPreferences prefs = h.getSpoofPrefs();
        boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_OBJECT_ERASER);
        String gallery = GalleryMenuPolicy.PACKAGE;
        String editor = GalleryMenuPolicy.EDITOR;
        PreferenceCategory ctl = addCategory(screen, "Gallery & Photo Assist");
        addSwitchPref(ctl,
                getString(R.string.ui_photo_assist),
                getString(R.string.ui_enable_object_eraser_remaster_best_face_and),
                prefs.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER),
                unlocked,
                checked -> {
                    SharedPreferences.Editor ed = prefs.edit().putBoolean(Config.K_OBJECT_ERASER, checked);
                    if (checked) {
                        ed.putBoolean(Config.K_PRESET_PREFIX + "photoeditor", true);
                        ed.putBoolean(Config.K_PRESET_PREFIX + "samsungapps", true);
                    } else {
                        ed.putBoolean(Config.K_PRESET_PREFIX + "photoeditor", false);
                    }
                    ed.commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        addGalleryButtons(ctl, h, editor, available(h, editor));
        addSwitchPref(ctl,
                getString(R.string.ui_search_result_summary),
                getString(R.string.ui_experimental_gallery_flag_support_search_result_summary),
                prefs.getBoolean(Config.K_GALLERY_SEARCH_SUMMARY, Config.D_GALLERY_SEARCH_SUMMARY),
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_GALLERY_SEARCH_SUMMARY, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        addNavigationPref(ctl, R.drawable.ic_oui_image_outline, getString(R.string.ui_create_video),
                getString(R.string.ui_for_a_single_photo_open_gallery_share), null,
                () -> h.navigateToSubPage(new GalleryStudioFragment(), "Create video", "Save to Gallery"));
        addActionPref(ctl, getString(R.string.ui_restart_gallery_and_photo_editor),
                getString(R.string.ui_save_your_edits_then_restart_both_apps), null,
                () -> h.promptRestartPackages(Arrays.asList(gallery, editor), false));

        PreferenceCategory adv = addCategory(screen, "Advanced");
        addNavigationPref(adv, R.drawable.ic_oui_labs_outline, getString(R.string.collections_cat_advanced),
                getString(R.string.ui_3d_live_effect_shorts_region_override_live), null,
                () -> h.navigateToSubPage(newInstance(FeatureSearch.GALLERY_MORE),
                        "Gallery Advanced", "More Gallery features"));
        addNavigationPref(adv, R.drawable.ic_oui_help, FeatureSearch.GALLERY_HELP,
                getString(R.string.ui_samsung_settings_recompose_galaxy_labs_shorts_check), null,
                () -> h.navigateToSubPage(newInstance(FeatureSearch.GALLERY_HELP),
                        FeatureSearch.GALLERY_HELP, "Gallery"));
        FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                FullToolsSubFragments.SEC_COMPANIONS,
                getString(R.string.ui_companion_samsung_apk_matrix_gallery_photo_editor));
    }

    private void buildPhotoMore(PreferenceScreen screen, SettingsHost h) {
        SharedPreferences prefs = h.getSpoofPrefs();
        boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_OBJECT_ERASER);
        PreferenceCategory extra = addCategory(screen, "More Gallery features");
        addSwitchPref(extra,
                getString(R.string.ui_3d_live_effect),
                getString(R.string.ui_experimental_leave_off_for_standard_live_effect),
                prefs.getBoolean(Config.K_LIVE_EFFECT_GS, Config.D_LIVE_EFFECT_GS),
                unlocked,
                checked -> {
                    SharedPreferences.Editor ed = prefs.edit().putBoolean(Config.K_LIVE_EFFECT_GS, checked);
                    if (checked) ed.putBoolean(Config.K_PRESET_PREFIX + "photoeditor", true);
                    ed.commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        addSwitchPref(extra,
                getString(R.string.ui_shorts_region_override),
                getString(R.string.ui_separate_from_the_shorts_button_on_the),
                prefs.getBoolean(Config.K_GALLERY_SHORTS_COUNTRY, Config.D_GALLERY_SHORTS_COUNTRY),
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_GALLERY_SHORTS_COUNTRY, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        addSwitchPref(extra,
                getString(R.string.ui_live_wallpapers),
                getString(R.string.ui_shows_the_wallpaper_action_in_gallery_samsung),
                prefs.getBoolean(Config.K_GALLERY_LIVE_WALLPAPER, Config.D_GALLERY_LIVE_WALLPAPER),
                unlocked,
                checked -> {
                    SharedPreferences.Editor ed = prefs.edit().putBoolean(Config.K_GALLERY_LIVE_WALLPAPER, checked);
                    if (checked) ed.putBoolean(Config.K_PRESET_PREFIX + "samsungapps", true);
                    ed.commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        androidx.preference.SwitchPreferenceCompat zoomPref = addSwitchPref(extra,
                getString(R.string.ui_zoom_enhancer),
                getString(R.string.ui_off_recommended_can_crash_samsung_gallery_on),
                prefs.getBoolean(Config.K_GALLERY_ZOOM_ENHANCER, Config.D_GALLERY_ZOOM_ENHANCER),
                unlocked,
                null);
        zoomPref.setOnPreferenceChangeListener((pref, next) -> {
            boolean wantOn = Boolean.TRUE.equals(next);
            if (!wantOn) {
                prefs.edit().putBoolean(Config.K_GALLERY_ZOOM_ENHANCER, false).commit();
                h.onPrefChanged();
                if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                return true;
            }
            SeslGlassHelper.showGlassDialog(new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                    .setTitle(getString(R.string.ui_enable_zoom_enhancer))
                    .setMessage(getString(R.string.ui_warning_samsung_disabled_zoom_enhancer_in_gallery))
                    .setNegativeButton(getString(R.string.ui_keep_off), null)
                    .setPositiveButton(getString(R.string.ui_enable_anyway), (d, w) -> {
                        if (!isAdded()) return;
                        prefs.edit().putBoolean(Config.K_GALLERY_ZOOM_ENHANCER, true).commit();
                        h.onPrefChanged();
                        reloadScreen();
                    }));
            return false;
        });
        addSwitchPref(extra,
                getString(R.string.ui_smart_lasso_eraser),
                getString(R.string.ui_experimental_gallery_flag_support_smart_lasso_and),
                prefs.getBoolean(Config.K_GALLERY_SMART_LASSO, Config.D_GALLERY_SMART_LASSO),
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_GALLERY_SMART_LASSO, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        addSwitchPref(extra,
                getString(R.string.ui_create_movie_experimental),
                getString(R.string.ui_sets_gallery_support_storyeditor_3_in_gallery),
                prefs.getBoolean(Config.K_GALLERY_CREATE_MOVIE, Config.D_GALLERY_CREATE_MOVIE),
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_GALLERY_CREATE_MOVIE, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        addNavigationPref(extra, R.drawable.ic_oui_apps_outline, getString(R.string.ui_home_screen_video),
                getString(R.string.ui_preview_a_loop_or_choose_a_wallpaper), null,
                () -> h.navigateToSubPage(new WallpaperToolsFragment(), "Wallpapers", "Home and Lock screens"));
    }

    private void buildPhotoHelp(PreferenceScreen screen, SettingsHost h) {
        final SharedPreferences prefs = h.getSpoofPrefs();
        final CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();

        String gallery = "com.sec.android.gallery3d";
        String editor = "com.sec.android.mimage.photoretouching";
        String studio = "com.sec.android.app.vepreload";
        boolean labsReady = available(h, GalaxyLabsOverlapHelper.GALAXY_LABS_PKG);
        boolean galleryReady = available(h, gallery);
        boolean editorReady = available(h, editor);
        boolean studioReady = available(h, studio);
        boolean assist = prefs.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER);
        boolean running = h.isModuleHookActive() && prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED);
        addGalleryLinks(screen, h, editor, editorReady, galleryReady);
        PreferenceCategory tools = addCategory(screen, "Help and troubleshooting");
        GalaxyLabsOverlapHelper.OverlapReport owners = GalaxyLabsOverlapHelper.detect(requireContext());
        boolean selectedMenu = prefs.getBoolean(Config.K_GALLERY_AI_MENU, Config.D_GALLERY_AI_MENU);
        String own = !selectedMenu ? "Off" : running ? "Selected" : "Selected, module inactive";
        String labs = !labsReady ? "Unavailable" : !owners.prefsReadable ? "Unknown · check Galaxy Labs"
                : owners.overlapsKey(GalaxyLabsOverlapHelper.KEY_PHOTO_SHORTS) ? "Selected" : "No active flag detected";
        addNavigationPref(tools, R.drawable.ic_oui_info_outline, getString(R.string.ui_who_handles_shorts),
                getString(R.string.ui_check_oneui_pro_and_galaxy_labs_settings), null,
                () -> SeslGlassHelper.showGlassDialog(new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                        .setTitle(getString(R.string.ui_who_handles_shorts))
                        .setMessage("OneUi Pro · " + own + "\nGalaxy Labs · " + labs
                                + "\n\nGallery uses Samsung’s service. These settings cannot tell which module added the menu. " + AppReadiness.shortsHelp()
                                + "\n\nIn OneUi Pro, Create from photos works offline. Arrange with Gemini uses your saved key.")
                        .setPositiveButton(android.R.string.ok, null)));
        Intent labsIntent = labsReady ? h.safeLaunchIntent(GalaxyLabsOverlapHelper.GALAXY_LABS_PKG) : null;
        String guide = AppReadiness.shorts(galleryReady, studioReady, labsReady);
        if (labsIntent != null) {
            addNavigationPref(tools, R.drawable.ic_oui_labs_outline, "Galaxy Labs", guide,
                    null, () -> {
                        try { startActivity(labsIntent); }
                        catch (android.content.ActivityNotFoundException | SecurityException e) {
                            h.showToast(getString(R.string.ui_open_photo_editor_in_galaxy_labs));
                        }
                    });
        } else {
            addActionPref(tools, "Galaxy Labs", guide, null, null);
        }
        String check = AppReadiness.gallery(galleryReady, editorReady, assist, h.isPresetOn("samsungapps"),
                h.isPresetOn("photoeditor"), running);
        addNavigationPref(tools, R.drawable.ic_oui_image_outline, check,
                getString(R.string.ui_check_gallery_and_photo_editor_in_vector),
                null, h::openXposedManager);
        addActionPref(tools, getString(R.string.ui_generation_failed),
                getString(R.string.ui_check_where_the_request_was_sent), null,
                () -> SeslGlassHelper.showGlassDialog(new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                        .setTitle(getString(R.string.ui_generation_failed))
                        .setMessage(getString(R.string.ui_seeing_a_button_only_confirms_the_menu))
                        .setPositiveButton(android.R.string.ok, null)));

        addNavigationPref(tools,
                R.drawable.ic_oui_apps_outline,
                getString(R.string.ui_app_presets_managed_automatically),
                "Photo Editor (" + (h.isPresetOn("photoeditor") ? "on" : "off")
                        + ") \u00b7 Samsung apps (" + (h.isPresetOn("samsungapps") ? "on" : "off")
                        + ") \u00b7 Tap to review Other apps",
                null,
                () -> h.navigateToSubPage(AppPresetsSubFragment.newInstance(false),
                        "App presets", "Other apps"));

        PreferenceCategory det = addCategory(screen, "Detected components");
        addVersionRow(det, "Gallery", gallery, h.pkgVersion(gallery));
        addVersionRow(det, "Studio", studio, h.pkgVersion(studio));
        addVersionRow(det, "Story Service", "com.samsung.storyservice", h.pkgVersion("com.samsung.storyservice"));
        addVersionRow(det, "Samsung Core Services", "com.samsung.android.scs", h.pkgVersion("com.samsung.android.scs"));
        addVersionRow(det, "Samsung Photo Editor", editor, device != null ? device.photoEditorVer : null);
        addVersionRow(det, "Live Effect Service", "com.samsung.android.liveeffectservice", device != null ? device.liveEffectVer : h.pkgVersion("com.samsung.android.liveeffectservice"));
        addVersionRow(det, "Creative Studio (Sketchbook)", "com.samsung.android.app.sketchbook", device != null ? device.sketchbookVer : null);
        addVersionRow(det, "Photo Remaster Service", "com.samsung.android.photoremasterservice", h.pkgVersion("com.samsung.android.photoremasterservice"));
        addVersionRow(det, "Galaxy Enhance-X", "com.samsung.android.imageenhancer", device != null ? device.imageEnhancerVer : h.pkgVersion("com.samsung.android.imageenhancer"));
        addVersionRow(det, "Wallpaper & Style (Dressroom)", "com.samsung.android.app.dressroom", device != null ? device.dressroomVer : h.pkgVersion("com.samsung.android.app.dressroom"));
        addVersionRow(det, "Live Wallpaper (SpriteWallpaper)", "com.samsung.android.wallpaper.live", device != null ? device.spriteWallpaperVer : h.pkgVersion("com.samsung.android.wallpaper.live"));
        addVersionRow(det, "Visual Cloud Core", "com.samsung.android.visual.cloudcore", device != null ? device.visualCloudCoreVer : null);
        addVersionRow(det, "Samsung AI Core", "com.samsung.android.aicore", device != null ? device.aiCoreVer : null);
        addVersionRow(det, "Document Scan", Config.PKG_VEX_SCANNER, h.pkgVersion(Config.PKG_VEX_SCANNER));

        addQuickActionsAndFlags(screen, h, "Samsung Gallery", "com.sec.android.gallery3d",
                Arrays.asList("com.sec.android.gallery3d",
                        "com.sec.android.mimage.photoretouching",
                        "com.samsung.android.photoremasterservice",
                        "com.samsung.android.imageenhancer",
                        "com.samsung.android.liveeffectservice",
                        "com.samsung.android.app.sketchbook",
                        "com.samsung.android.app.dressroom",
                        "com.samsung.android.wallpaper.live",
                        "com.samsung.android.visual.cloudcore",
                        "com.samsung.android.aicore",
                        Config.PKG_VEX_SCANNER),
                "Packages: gallery3d, photoretouching, photoremasterservice, imageenhancer, liveeffectservice, sketchbook, dressroom, wallpaper.live, visual.cloudcore, aicore, vex.scanner\n"
                        + Config.FF_SAIV_SUPPORT_AI_REVITAL + " = TRUE\n"
                        + Config.FF_SAIV_CONFIG_AI_REVITAL_VERSION + " = 1.9,4\n"
                        + Config.FF_MMFW_SUPPORT_AI_UPSCALER + " = TRUE\n"
                        + Config.FF_SAIV_SUPPORT_3DPHOTO + " = TRUE\n"
                        + Config.FF_SAIV_SUPPORT_3DPHOTO_VIEW + " = TRUE\n"
                        + Config.FF_LOCKSCREEN_WALLPAPER_STYLE + " += VIDEO\n"
                        + Config.FF_VIDEO_CLIPPING_MODE + " = NPU,unifiedclipper,foundational_segmentation\n"
                        + Config.FF_GALLERY_ZOOM_TYPE + " = ZOOM_2K (XML fallback; does not verify Media Provider AI.zoom_enhancer compatibility)\n"
                        + Config.FF_GENAI_OBJECT_ERASER + " = TRUE\n"
                        + Config.FF_GENAI_SHADOW_ERASER + " = TRUE\n"
                        + Config.FF_GENAI_REFLECTION_ERASER + " = TRUE\n"
                        + Config.FF_GENAI_SPOT_FIXER + " = TRUE\n"
                        + Config.FF_GENAI_SMART_LASSO + " = TRUE\n"
                        + Config.FF_GENAI_STYLE_TRANSFER + " = TRUE\n"
                        + Config.FF_GALLERY_PBE + " = TRUE\n"
                        + Config.FF_GALLERY_BEST_FACE + " = GENIMAGE");
    }

    // ==================== 4. HEALTH ASSIST ====================
    private HealthShortcut leavingForHealth;
    private long healthLaunchTime;

    @Override public void onResume() {
        super.onResume();
        HealthShortcut page = leavingForHealth;
        leavingForHealth = null;
        // Some releases accept the public action but immediately finish the activity.
        if (page != null && android.os.SystemClock.elapsedRealtime() - healthLaunchTime < 1500L
                && !isHidden() && !requireActivity().isChangingConfigurations()) {
            healthDirections(page);
        }
    }

    private Intent healthRoute(HealthShortcut page) {
        Intent route = new Intent(page.action).setPackage(HealthShortcut.PACKAGE);
        return BetaFeaturesFragment.canOpen(requireContext(), route) ? route : null;
    }

    private void healthLink(PreferenceCategory group, HealthShortcut page, int icon) {
        addNavigationPref(group, icon, page.title,
                healthRoute(page) != null ? page.summary : page.directions(), null, () -> {
            Intent target = healthRoute(page);
            if (target != null) {
                try {
                    leavingForHealth = page;
                    healthLaunchTime = android.os.SystemClock.elapsedRealtime();
                    startActivity(target);
                    return;
                } catch (RuntimeException unavailable) {
                    leavingForHealth = null;
                }
            }
            healthDirections(page);
        });
    }

    private void healthDirections(HealthShortcut page) {
        SettingsHost h = host();
        if (h == null) return;
        Intent home = h.safeLaunchIntent(HealthShortcut.PACKAGE);
        androidx.appcompat.app.AlertDialog.Builder dialog =
                new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(page.title);
        if (home == null || !BetaFeaturesFragment.canOpen(requireContext(), home)) {
            dialog.setMessage(getString(R.string.ui_install_or_enable_samsung_health_then_open))
                    .setPositiveButton(android.R.string.ok, null);
        } else {
            dialog.setMessage(page.directions() + "\n\nIf the option is missing, check for a Samsung Health update and complete setup.")
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(getString(R.string.ui_open_samsung_health), (d, w) -> {
                        try { startActivity(home); }
                        catch (RuntimeException unavailable) {
                            h.showToast(getString(R.string.ui_open_samsung_health_from_the_apps_screen));
                        }
                    });
        }
        SeslGlassHelper.showGlassDialog(dialog);
    }

    private void buildHealthSuite(PreferenceScreen screen, SettingsHost h) {
        final SharedPreferences prefs = h.getSpoofPrefs();
        final CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
        boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_HEALTH_ASSIST);
        addXmlPrereqIfNeeded(screen, h);

        PreferenceCategory ctl = addCategory(screen, "Health Assist");
        InstalledAppIcons.bind(addSwitchPref(ctl,
                getString(R.string.ui_enable_health_assist_ai),
                getString(R.string.ui_unlocks_galaxy_ai_wellness_insights_and_energy),
                prefs.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST) || h.isPresetOn("health_assist"),
                unlocked,
                checked -> {
                    prefs.edit()
                            .putBoolean(Config.K_HEALTH_ASSIST, checked)
                            .putBoolean(Config.K_PRESET_PREFIX + "health_assist", checked)
                            .commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                }), HealthShortcut.PACKAGE);

        PreferenceCategory mood = addCategory(screen, "Mood summary");
        healthLink(mood, HealthShortcut.MOOD, R.drawable.ic_oui_health_outline);
        healthLink(mood, HealthShortcut.CHECK_IN, R.drawable.ic_oui_list);
        mood = addCategory(screen, "Diary analysis");
        healthLink(mood, HealthShortcut.SETTINGS, R.drawable.ic_oui_settings_outline);
        addActionPref(mood, getString(R.string.ui_samsung_health_requirements),
                getString(R.string.ui_samsung_core_services_must_provide_diarymoodanalysis_health),
                null, null);
        addOfflineTool(mood, h, true);

        PreferenceCategory det = addCategory(screen, "Detected app");
        addVersionRow(det, "Samsung Health", HealthShortcut.PACKAGE, device != null ? device.shealthVer : h.pkgVersion("com.sec.android.app.shealth"));
        addVersionRow(det, "Samsung Core Services", "com.samsung.android.scs", h.pkgVersion("com.samsung.android.scs"));

        addQuickActionsAndFlags(screen, h, "Samsung Health", "com.sec.android.app.shealth",
                Collections.singletonList("com.sec.android.app.shealth"),
                "Package: com.sec.android.app.shealth\n"
                        + Config.FF_GENAI_LLM_VERSION + " = 0.81\n"
                        + Config.FF_GENAI_FOUNDATION_MODEL + " = 3B\n"
                        + Config.FF_GENAI_OFFLINE_LLM + " = TRUE\n"
                        + Config.FF_COMMON_SUPPORT_GENAI + " = TRUE\n"
                        + Config.FF_FRAMEWORK_PDC + " = TRUE\n"
                        + Config.FF_COMMON_AWESOME_INTEL + " = (empty)");
    }

    // ==================== 5. NOW BRIEF, NOW NUDGE & AMBIENT ====================
    private static final String SUITE_WIDGETS = "brief_options";

    private void buildBriefOptions(PreferenceScreen screen, SettingsHost h) {
        boolean ready = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_NOW_SUITE)
                && h.getSpoofPrefs().getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE);
        PreferenceCategory ctl = addCategory(screen, "Smart Suggestions experiments");
        addGate(ctl, h, Config.AppGate.AUDIO, "Audio brief",
                "Expose the audio option in Now brief settings. Playback depends on Samsung’s audio services.", ready);
        addGate(ctl, h, Config.AppGate.WEATHER, "Weather in the 4×2 widget",
                "Allow weather information in the large Now brief widget when data is available.", ready);
        addGate(ctl, h, Config.AppGate.SCROLL, "Scroll to the selected card",
                "Let Now brief scroll to a card selected from its widget.", ready);
    }

    private void buildNowSuite(PreferenceScreen screen, SettingsHost h) {
        final SharedPreferences prefs = h.getSpoofPrefs();
        final CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
        PreferenceCategory highlights = addCategory(screen, "Catch up");
        addNavigationPref(highlights, R.drawable.ic_oui_notification_outline, BriefPage.TITLE,
                getString(R.string.ui_whatsapp_telegram_and_other_apps_you_choose),
                null, () -> BriefPage.open(h));
        String settings = BriefPage.PDI_SETTINGS + "BriefMainSettingsActivity";
        Intent brief = new Intent().setClassName(BriefPage.PDI, settings);
        android.content.pm.ResolveInfo handler = requireContext().getPackageManager().resolveActivity(brief, 0);
        if (handler != null && handler.activityInfo != null && handler.activityInfo.exported) {
            InstalledAppIcons.bind(addNavigationPref(highlights, 0, getString(R.string.ui_samsung_now_brief_cards),
                    getString(R.string.ui_choose_the_content_samsung_supports_on_this), null, () -> {
                try { startActivity(brief); }
                catch (RuntimeException unavailable) { h.showToast(getString(R.string.ui_now_brief_settings_are_unavailable)); }
            }), BriefPage.PDI);
        }

        boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_NOW_SUITE);
        addXmlPrereqIfNeeded(screen, h);

        PreferenceCategory ctl = addCategory(screen, "Now Brief, Now Nudge & Ambient");
        InstalledAppIcons.bind(addSwitchPref(ctl,
                getString(R.string.ui_enable_now_suite_ai),
                getString(R.string.ui_daily_now_brief_summaries_contextual_now_nudge),
                prefs.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE) || h.isPresetOn("now_suite"),
                unlocked,
                checked -> {
                    prefs.edit()
                            .putBoolean(Config.K_NOW_SUITE, checked)
                            .putBoolean(Config.K_PRESET_PREFIX + "now_suite", checked)
                            .commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                }), BriefPage.PDI);

        addGate(ctl, h, Config.AppGate.DAILY_BRIEF, "PAC Daily Brief",
                "Let Smart Suggestions request a daily brief. Personal Agent Core still needs to provide the data.",
                unlocked && prefs.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE));

        InstalledAppIcons.bind(addSwitchPref(ctl,
                getString(R.string.ui_weather_personal_data_engine_pde),
                "Experimental hook forcing ProfileFeaturesInfo.getSupportPDE() in Samsung Weather (com.sec.android.daemonapp). Requires Personal Data Intelligence.",
                prefs.getBoolean(Config.K_WEATHER_PDE, Config.D_WEATHER_PDE),
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_WEATHER_PDE, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                }), InstalledAppIcons.WEATHER);

        addActionPref(ctl, getString(R.string.ui_more_now_brief_options), getString(R.string.ui_audio_brief_weather_and_widget_navigation), null,
                () -> h.navigateToSubPage(newInstance(SUITE_WIDGETS), "Now brief options", "Smart Suggestions"));

        PreferenceCategory ai = addCategory(screen, "My Collection and offline AI");
        Intent memory = h.safeLaunchIntent("com.tjg.memorygemini");
        addActionPref(ai, getString(R.string.ui_open_memory_ai_settings), memory == null
                        ? getString(R.string.ui_memory_ai_is_unavailable_check_its_installation)
                        : getString(R.string.ui_choose_one_provider_in_memory_ai_configure),
                null, memory == null ? null : () -> {
                    try { startActivity(memory); }
                    catch (RuntimeException e) { h.showToast(getString(R.string.ui_could_not_open_memory_ai)); }
                });
        addActionPref(ai, getString(R.string.ui_check_vector_scope), getString(R.string.ui_memory_ai_needs_my_collection_in_its),
                null, h::openXposedManager);
        addOfflineTool(ai, h, false);

        PreferenceCategory det = addCategory(screen, "Detected components");
        addVersionRow(det, "Personal Data Intelligence (Smart Suggestions)", BriefPage.PDI, device != null ? device.smartSuggestionsVer : null);
        addVersionRow(det, "Personal Agent Core (PAC)", InstalledAppIcons.PAC, device != null ? device.pacVer : h.pkgVersion("com.samsung.android.pac"));
        addVersionRow(det, "My Collection", InstalledAppIcons.MEMORY, device != null ? device.memoryVer : h.pkgVersion("com.samsung.android.app.memory"));
        addVersionRow(det, "Customization Service (Rubin)", "com.samsung.android.rubin.app", h.pkgVersion("com.samsung.android.rubin.app"));
        addVersionRow(det, "Wallpaper & Style (Dressroom)", "com.samsung.android.app.dressroom", device != null ? device.dressroomVer : null);
        addVersionRow(det, "Live Wallpaper (SpriteWallpaper)", "com.samsung.android.wallpaper.live", device != null ? device.spriteWallpaperVer : h.pkgVersion("com.samsung.android.wallpaper.live"));
        addVersionRow(det, "Samsung Weather", InstalledAppIcons.WEATHER, h.pkgVersion("com.sec.android.daemonapp"));

        String appPkg = h.safeLaunchIntent("com.samsung.android.app.dressroom") != null
                ? "com.samsung.android.app.dressroom" : "com.samsung.android.smartsuggestions";
        String appLabel = h.safeLaunchIntent("com.samsung.android.app.dressroom") != null
                ? "Wallpaper & Style" : "Smart Suggestions";
        addQuickActionsAndFlags(screen, h, appLabel, appPkg,
                Arrays.asList("com.samsung.android.smartsuggestions",
                        "com.samsung.android.pac",
                        "com.samsung.android.app.memory",
                        "com.samsung.android.app.dressroom",
                        "com.samsung.android.wallpaper.live",
                        "com.samsung.android.rubin.app",
                        "com.sec.android.daemonapp"),
                "Packages: smartsuggestions, pac, app.memory, dressroom, wallpaper.live, rubin.app, daemonapp\n"
                        + Config.FF_FRAMEWORK_NOW_NUDGE + " = 2\n"
                        + Config.FF_FRAMEWORK_PDC + " = TRUE\n"
                        + Config.FF_SYSUI_BRIEF_NOTIF + " = TRUE\n"
                        + Config.FF_COMMON_AI_AGENT + " = TRUE\n"
                        + Config.FF_SAMSUNG_SEARCH_SEMANTIC_VERSION + " = 510\n"
                        + Config.FF_MSCH_NLSEARCH + " = TRUE\n"
                        + Config.FF_VISION_IMAGE_TRANSLATION_OVERLAY + " = 5\n"
                        + Config.FF_GENAI_C2PA + " = TRUE\n"
                        + Config.FF_VIDEO_CLIPPING_MODE + " = NPU,unifiedclipper,foundational_segmentation\n"
                        + Config.FF_GENAI_LLM_VERSION + " = 0.81\n"
                        + Config.FF_GENAI_FOUNDATION_MODEL + " = 3B\n"
                        + Config.FF_GENAI_OFFLINE_LLM + " = TRUE\n"
                        + Config.FF_COMMON_SEP_CATEGORY + " = sep_basic\n"
                        + Config.FF_LOCKSCREEN_WALLPAPER_STYLE + " += VIDEO,GENWEATHER\n"
                        + Config.FF_GENAI_TIME_WEATHER_WALLPAPER + " = V7");
    }

    // ==================== 6. CALL, BROWSING, INTERPRETER & VIDEO AI ====================
    private void buildMoreAiSuite(PreferenceScreen screen, SettingsHost h) {
        final SharedPreferences prefs = h.getSpoofPrefs();
        boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_MORE_AI);
        addXmlPrereqIfNeeded(screen, h);

        PreferenceCategory ctl = addCategory(screen, "Call, Browsing, Interpreter & Video AI");
        InstalledAppIcons.bind(addSwitchPref(ctl,
                getString(R.string.ui_enable_call_browsing_interpreter_video_ai),
                getString(R.string.ui_samsung_internet_summarize_translate_call_assist_in),
                h.isPresetOn("galaxy_ai_more"),
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "galaxy_ai_more", checked).commit();
                    h.onPrefChanged();
                }), InstalledAppIcons.PHONE);
        androidx.preference.SwitchPreferenceCompat callRecPref = addSwitchPref(ctl,
                getString(R.string.ui_record_calls_in_other_apps_csc),
                getString(R.string.ui_off_by_default_hooks_cscfeature_voicecall_configrecording),
                prefs.getBoolean(Config.K_CALL_RECORDING_OTHER_APPS, Config.D_CALL_RECORDING_OTHER_APPS),
                unlocked,
                null);
        InstalledAppIcons.bind(callRecPref, InstalledAppIcons.PHONE);
        callRecPref.setOnPreferenceChangeListener((pref, next) -> {
            boolean wantOn = Boolean.TRUE.equals(next);
            if (!wantOn) {
                prefs.edit().putBoolean(Config.K_CALL_RECORDING_OTHER_APPS, false).commit();
                h.onPrefChanged();
                if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                return true;
            }
            SeslGlassHelper.showGlassDialog(new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                    .setTitle(getString(R.string.ui_enable_call_recording_override))
                    .setMessage(getString(R.string.ui_this_hooks_cscfeature_voicecall_configrecording_to_expose))
                    .setNegativeButton(getString(R.string.ui_cancel), null)
                    .setPositiveButton(getString(R.string.ui_enable), (d, w) -> {
                        if (!isAdded()) return;
                        prefs.edit().putBoolean(Config.K_CALL_RECORDING_OTHER_APPS, true).commit();
                        h.onPrefChanged();
                        reloadScreen();
                    }));
            return false;
        });
        InstalledAppIcons.bind(addSwitchPref(ctl,
                getString(R.string.ui_samsung_internet_developer_menu),
                getString(R.string.ui_show_developer_settings_in_samsung_internet_or_2),
                prefs.getBoolean(Config.K_BROWSER_DEV_MENU, Config.D_BROWSER_DEV_MENU),
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_BROWSER_DEV_MENU, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                }), Config.BROWSER, Config.BROWSER_BETA);

        PreferenceCategory det = addCategory(screen, "Detected Samsung AI apps");
        String[][] apps = {
                {"Samsung Internet", Config.BROWSER},
                {"Samsung Internet Beta", Config.BROWSER_BETA},
                {"Samsung Phone (Dialer)", "com.samsung.android.dialer"},
                {"Samsung Phone (Call settings)", "com.samsung.android.app.telephonyui"},
                {"Samsung Call Assist", "com.samsung.android.callassistant"},
                {"Samsung In-Call UI (Live Translate)", "com.samsung.android.incallui"},
                {"Samsung Interpreter", "com.samsung.android.app.interpreter"},
                {"Samsung Studio (Video Editor)", "com.sec.android.app.vepreload"},
                {"Samsung Video Player", "com.samsung.android.video"},
                {"Audio Eraser / AI Service", "com.samsung.android.audioaiservice"}
        };
        for (String[] a : apps) {
            addVersionRow(det, a[0], a[1], h.pkgVersion(a[1]));
        }

        boolean stable = h.safeLaunchIntent(Config.BROWSER) != null;
        boolean beta = h.safeLaunchIntent(Config.BROWSER_BETA) != null;
        String appPkg = stable ? Config.BROWSER : beta ? Config.BROWSER_BETA : "com.samsung.android.app.interpreter";
        String appLabel = stable ? "Samsung Internet" : beta ? "Samsung Internet Beta" : "Samsung Interpreter";
        addQuickActionsAndFlags(screen, h, appLabel, appPkg,
                Arrays.asList(Config.BROWSER, Config.BROWSER_BETA,
                        "com.samsung.android.dialer",
                        "com.samsung.android.app.telephonyui",
                        "com.samsung.android.callassistant",
                        "com.samsung.android.incallui",
                        "com.samsung.android.app.interpreter",
                        "com.sec.android.app.vepreload",
                        "com.samsung.android.video",
                        "com.samsung.android.audioaiservice"),
                "Packages: sbrowser, sbrowser.beta, dialer, telephonyui, callassistant, incallui, interpreter, vepreload, video, audioaiservice\n"
                        + Config.FF_AI_VERSION + " = " + prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION) + "\n"
                        + Config.CSC_VOICE_CALL_CONFIG_RECORDING + " = " + Config.DEFAULT_VOICE_CALL_CONFIG_RECORDING + " (opt-in)\n"
                        + Config.FF_AUDIO_INTERPRETER + " = 1\n"
                        + Config.FF_FRAMEWORK_AI_BRIEF_FOR_UT + " = TRUE\n"
                        + Config.FF_VISION_IMAGE_TRANSLATION_OVERLAY + " = 5\n"
                        + Config.FF_COMMON_SEP_CATEGORY + " = sep_basic\n"
                        + Config.FF_AUDIO_MULTISOURCE_SEPARATOR + " = {FastScanning_6, SourceSeparator_4, Version_1.3.0}\n"
                        + Config.FF_VIDEO_CLIPPING_MODE + " = NPU,unifiedclipper,foundational_segmentation\n"
                        + Config.FF_COMMON_AWESOME_INTEL + " = (empty)");
    }

    private void addGate(PreferenceCategory cat, SettingsHost h, Config.AppGate gate,
                         String title, String summary, boolean suiteOn) {
        SharedPreferences prefs = h.getSpoofPrefs();
        boolean ready = suiteOn && h.isPresetOn(gate.preset);
        InstalledAppIcons.bind(addSwitchPref(cat, title,
                ready ? summary + " Restart the target app after switching. Avoid enabling the same option in Galaxy Labs."
                        : getString(R.string.ui_enable_the_suite_and_its_app_preset),
                prefs.getBoolean(gate.key, false), ready, checked -> {
                    prefs.edit().putBoolean(gate.key, checked).commit();
                    h.onPrefChanged();
                }), gate == Config.AppGate.WEATHER ? InstalledAppIcons.WEATHER
                        : gate == Config.AppGate.DAILY_BRIEF ? InstalledAppIcons.PAC : gate.pkg);
    }

    private void addOfflineTool(PreferenceCategory cat, SettingsHost h, boolean mood) {
        addActionPref(cat, mood ? getString(R.string.ui_reflect_on_a_note_with_gemma) : getString(R.string.ui_summarise_text_with_gemma),
                mood ? getString(R.string.ui_a_private_mood_label_for_text_you)
                        : getString(R.string.ui_enter_a_short_note_or_try_a),
                null, () -> OfflineNote.show(this, h, mood));
        if (GemmaRuntime.pickModel(requireContext()) == null) {
            addActionPref(cat, getString(R.string.ui_set_up_gemma_4), getString(R.string.ui_open_proactive_smart_replies_then_import_the),
                    null, () -> startActivity(new Intent(requireContext(), SuggestionsSettingsActivity.class)));
        }
    }

    private void addXmlPrereqIfNeeded(PreferenceScreen screen, SettingsHost h) {
        CompatChecker.DeviceSnapshot d = h.getDeviceSnapshot();
        if (d == null || d.floatingXmlPatched) return;
        PreferenceCategory req = addCategory(screen, "ROM XML Prerequisite");
        addActionPref(req,
                getString(R.string.ui_apply_live_galaxy_ai_xml_patcher),
                "ROM lacks built-in AI tags. Apply " + FloatingFeaturePatchHelper.SAFE_AI_TAGS.size()
                        + " safe tags live (no reboot) and tick apps in Scope Checklist.",
                R.color.oneui_warning,
                () -> h.navigateToSubPage(new AiXmlPatchSubFragment(),
                        "Live AI XML Patcher", FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() + " safe tags \u00b7 zero reboot"));
        addActionPref(req,
                getString(R.string.ui_open_scope_checklist),
                getString(R.string.ui_verify_these_apps_are_ticked_in_vector),
                R.color.oneui_primary,
                () -> h.navigateToSubPage(new ScopeChecklistFragment(),
                        "Scope Checklist", "Installed apps to tick"));
    }

    private boolean available(SettingsHost h, String pkg) {
        return h.pkgVersion(pkg) != null && !CompatChecker.isPackageDisabled(requireContext(), pkg);
    }

    private void addVersionRow(PreferenceCategory cat, String label, String pkg, String ver) {
        boolean installed = ver != null && !ver.trim().isEmpty();
        // Keep the version below the package name so an icon and long version never
        // squeeze the title out of a narrow cover screen or the open drawer's pane.
        InstalledAppIcons.bind(addActionPref(cat, label, installed ? ver.trim() : getString(R.string.gemma_badge_missing),
                installed ? R.color.oneui_text_secondary : R.color.oneui_warning, null), pkg);
    }

    private void addQuickActionsAndFlags(PreferenceScreen screen, SettingsHost h,
                                         String appLabel, String appPkg,
                                         List<String> restartPkgs, String flagsBody) {
        PreferenceCategory act = addCategory(screen, "Quick actions");
        InstalledAppIcons.bind(addNavigationPref(act, 0,
                getString(R.string.ui_open_samsung_galaxy_ai_settings),
                getString(R.string.ui_jump_to_settings_galaxy_ai),
                null,
                h::openSamsungGalaxyAiSettings), "com.android.settings");
        Intent launch = h.safeLaunchIntent(appPkg);
        if (launch != null) {
            InstalledAppIcons.bind(addNavigationPref(act, 0,
                    "Open " + appLabel,
                    null,
                    null,
                    () -> {
                        try {
                            startActivity(launch);
                        } catch (Throwable t) {
                            h.showToast("Could not open " + appLabel + ".");
                        }
                    }), appPkg);
        }
        addActionPref(act,
                getString(R.string.ui_restart_this_feature_s_apps),
                getString(R.string.ui_force_stop_target_apps_via_root_so),
                null,
                () -> h.promptRestartPackages(restartPkgs, false));
        addNavigationPref(act, 0,
                getString(R.string.ui_technical_details_packages),
                getString(R.string.ui_inspect_package_names_and_semfloatingfeature_keys),
                null,
                () -> h.showMonospaceDialog(getString(R.string.ui_technical_details), flagsBody, "Technical details"));
    }
}
