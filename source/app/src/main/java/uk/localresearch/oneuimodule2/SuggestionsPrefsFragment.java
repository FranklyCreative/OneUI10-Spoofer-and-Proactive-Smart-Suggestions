package uk.localresearch.oneuimodule2;

import android.app.TimePickerDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SwitchPreferenceCompat;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Root SESL9 PreferenceFragmentCompat and dedicated Samsung Settings sub-pages for Proactive Smart Replies.
 * Zero single-page clutter: root screen shows calm grouped rounded cards and pushes dedicated sub-fragments
 * for Gemma 4 model management, Allowed apps, Rules/Gates/Quiet hours/Rate limiter, and Recent suggestion log.
 */
public final class SuggestionsPrefsFragment extends PreferenceFragmentCompat
        implements SuggestionsSettingsActivity.StateObserver {

    private Preference accessPref;
    private Preference postNotifPref;
    private SwitchPreferenceCompat inlinePref;
    private Preference gemmaSummaryPref;
    private Preference appsSummaryPref;
    private Preference gatesSummaryPref;
    private Preference logSummaryPref;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Context ctx = requireContext();
        seslSetRoundedCorner(true);
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(ctx);
        setPreferenceScreen(screen);

        // Group 1: Permissions & Delivery
        PreferenceCategory permCat = new PreferenceCategory(ctx);
        permCat.setTitle("Permissions & delivery");
        screen.addPreference(permCat);

        accessPref = new Preference(ctx);
        accessPref.setTitle("Notification access");
        accessPref.setIcon(SubUiStyle.tintedOuiIcon(ctx, R.drawable.ic_oui_notification_outline, R.color.oneui_text_primary));
        accessPref.setOnPreferenceClickListener(p -> {
            SuggestionsSettingsActivity host = host();
            if (host != null) {
                OneUiHaptics.play(host, OneUiHaptics.Effect.TAP);
                host.openNotificationAccessSettings();
            }
            return true;
        });
        permCat.addPreference(accessPref);

        if (Build.VERSION.SDK_INT >= 33) {
            postNotifPref = new Preference(ctx);
            postNotifPref.setTitle("Suggestion notifications");
            postNotifPref.setIcon(SubUiStyle.tintedOuiIcon(ctx, R.drawable.ic_oui_notice, R.color.oneui_text_primary));
            postNotifPref.setOnPreferenceClickListener(p -> {
                SuggestionsSettingsActivity host = host();
                if (host != null) {
                    OneUiHaptics.play(host, OneUiHaptics.Effect.TAP);
                    host.requestPostNotifications();
                }
                return true;
            });
            permCat.addPreference(postNotifPref);
        }

        if (!BuildConfig.IS_PLAY_FLAVOR) {
            inlinePref = new SwitchPreferenceCompat(ctx);
            inlinePref.setTitle("Inline notification replies (System UI hook)");
            inlinePref.setIcon(SubUiStyle.tintedOuiIcon(ctx, R.drawable.ic_oui_message_chat, R.color.oneui_text_primary));
            inlinePref.setPersistent(false);
            inlinePref.setChecked(SysUiBridge.inlineEnabled(ctx));
            inlinePref.setOnPreferenceChangeListener((p, newVal) -> {
                boolean checked = Boolean.TRUE.equals(newVal);
                SuggestionsConfig.setInlineRepliesPref(ctx, checked);
                SuggestionsSettingsActivity host = host();
                if (host != null) {
                    OneUiHaptics.play(host, checked ? OneUiHaptics.Effect.TOGGLE_ON : OneUiHaptics.Effect.TOGGLE_OFF);
                    host.pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                    if (checked) {
                        host.toast("Inline replies enabled. Tick System UI in Vector or LSPosed and restart System UI once.");
                        host.pingSysUiBridgeAsync();
                    } else {
                        host.toast("Switched to safe standalone cards (zero System UI hooks).");
                    }
                }
                refreshSummaries();
                return true;
            });
            permCat.addPreference(inlinePref);
        }

        // Group 2: Intelligence & Filtering (dedicated sub-pages)
        PreferenceCategory engineCat = new PreferenceCategory(ctx);
        engineCat.setTitle("Intelligence & filtering");
        screen.addPreference(engineCat);

        gemmaSummaryPref = new Preference(ctx);
        gemmaSummaryPref.setTitle("Gemma 4 on-device model");
        gemmaSummaryPref.setIcon(SubUiStyle.tintedOuiIcon(ctx, R.drawable.ic_oui_star_outline, R.color.oneui_primary));
        gemmaSummaryPref.setOnPreferenceClickListener(p -> {
            SuggestionsSettingsActivity host = host();
            if (host != null) {
                OneUiHaptics.play(host, OneUiHaptics.Effect.TAP);
                host.pushSubPage(new GemmaModelSubFragment(), "Gemma 4 model", "On-device LiteRT-LM engine");
            }
            return true;
        });
        engineCat.addPreference(gemmaSummaryPref);

        appsSummaryPref = new Preference(ctx);
        appsSummaryPref.setTitle("Allowed apps");
        appsSummaryPref.setIcon(SubUiStyle.tintedOuiIcon(ctx, R.drawable.ic_oui_apps_outline, R.color.oneui_text_primary));
        appsSummaryPref.setOnPreferenceClickListener(p -> {
            SuggestionsSettingsActivity host = host();
            if (host != null) {
                OneUiHaptics.play(host, OneUiHaptics.Effect.TAP);
                host.pushSubPage(new AllowedAppsSubFragment(), "Allowed apps", "Notifications eligible for replies");
            }
            return true;
        });
        engineCat.addPreference(appsSummaryPref);

        gatesSummaryPref = new Preference(ctx);
        gatesSummaryPref.setTitle("Rules, gates & quiet hours");
        gatesSummaryPref.setIcon(SubUiStyle.tintedOuiIcon(ctx, R.drawable.ic_oui_settings_outline, R.color.oneui_text_primary));
        gatesSummaryPref.setOnPreferenceClickListener(p -> {
            SuggestionsSettingsActivity host = host();
            if (host != null) {
                OneUiHaptics.play(host, OneUiHaptics.Effect.TAP);
                host.pushSubPage(new GatesLimitsSubFragment(), "Rules, gates & quiet hours", "Schedule, rate limits & safety gates");
            }
            return true;
        });
        engineCat.addPreference(gatesSummaryPref);

        // Group 3: Testing & Activity
        PreferenceCategory testCat = new PreferenceCategory(ctx);
        testCat.setTitle("Testing & activity");
        screen.addPreference(testCat);

        Preference liveTestPref = new Preference(ctx);
        liveTestPref.setTitle("Send live test notification");
        liveTestPref.setIcon(SubUiStyle.tintedOuiIcon(ctx, R.drawable.ic_oui_send, R.color.oneui_text_primary));
        liveTestPref.setSummary("Posts a local sample suggestion card and previews the One UI 9 quick-reply sheet");
        liveTestPref.setOnPreferenceClickListener(p -> {
            SuggestionsSettingsActivity host = host();
            if (host != null) {
                host.sendLiveTestSuggestion(true);
            }
            return true;
        });
        testCat.addPreference(liveTestPref);

        logSummaryPref = new Preference(ctx);
        logSummaryPref.setTitle("Recent suggestion log");
        logSummaryPref.setIcon(SubUiStyle.tintedOuiIcon(ctx, R.drawable.ic_oui_list, R.color.oneui_text_primary));
        logSummaryPref.setOnPreferenceClickListener(p -> {
            SuggestionsSettingsActivity host = host();
            if (host != null) {
                OneUiHaptics.play(host, OneUiHaptics.Effect.TAP);
                host.pushSubPage(new SuggestionLogSubFragment(), "Recent suggestion log", "Local auto-pruned history");
            }
            return true;
        });
        testCat.addPreference(logSummaryPref);

        // Privacy caption outside cards (authentic SESL9 settings footer)
        Preference caption = new Preference(ctx);
        caption.setLayoutResource(R.layout.sesl_preference_caption);
        caption.setSelectable(false);
        caption.setTitle(BuildConfig.IS_PLAY_FLAVOR
                ? "Notifications and optional Gemma 4 run 100% locally on this phone with zero analytics or accounts."
                : "Notifications and Gemma 4 run 100% locally on this phone with zero analytics or accounts. Off by default, standalone cards install zero System UI hooks.");
        screen.addPreference(caption);

        refreshSummaries();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        styleListView(getListView());
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshSummaries();
    }

    @Override
    public void onHostStateChanged() {
        refreshSummaries();
    }

    private void refreshSummaries() {
        if (!isAdded()) return;
        Context ctx = requireContext();
        SuggestionsSettingsActivity host = host();
        SharedPreferences prefs = SuggestionsConfig.prefs(ctx);

        if (accessPref != null && host != null) {
            boolean granted = host.hasListenerAccess();
            accessPref.setSummary(granted
                    ? "Granted · Tap to manage in Android settings"
                    : "Not granted yet · Tap to enable listener access");
            accessPref.seslSetSummaryColor(ContextCompat.getColor(ctx,
                    granted ? R.color.oneui_success : R.color.oneui_warning));
        }

        if (postNotifPref != null && host != null) {
            boolean allowed = host.hasPostNotificationPermission();
            postNotifPref.setSummary(allowed
                    ? "Allowed · Standalone suggestion cards can appear"
                    : "Not allowed · Tap to grant POST_NOTIFICATIONS");
            postNotifPref.seslSetSummaryColor(ContextCompat.getColor(ctx,
                    allowed ? R.color.oneui_success : R.color.oneui_warning));
        }

        if (inlinePref != null) {
            boolean inlineOn = SysUiBridge.inlineEnabled(ctx);
            inlinePref.setChecked(inlineOn);
            inlinePref.setSummary(inlineOn
                    ? SysUiBridge.statusText()
                    : "Off (safe default) · Uses standalone cards with zero System UI hooks");
        }

        if (gemmaSummaryPref != null) {
            File model = GemmaRuntime.pickModel(ctx);
            String mode = backendShortLabel(SuggestionsConfig.gemmaBackend(ctx));
            if (GemmaRuntime.isCircuitOpen()) {
                long mins = Math.max(1L, (GemmaRuntime.circuitCooldownSec() + 59L) / 60L);
                gemmaSummaryPref.setSummary("Safety pause active (" + mins + " min left) · Using instant rules");
                gemmaSummaryPref.seslSetSummaryColor(ContextCompat.getColor(ctx, R.color.oneui_warning));
            } else if (model != null) {
                gemmaSummaryPref.setSummary(model.getName() + " (" + GemmaRuntime.formatSize(model.length()) + ") · " + mode);
                gemmaSummaryPref.seslSetSummaryColor(ContextCompat.getColor(ctx, R.color.oneui_primary));
            } else {
                gemmaSummaryPref.setSummary("No model imported · Rules engine active · " + mode);
                gemmaSummaryPref.seslSetSummaryColor(ContextCompat.getColor(ctx, R.color.oneui_text_secondary));
            }
        }

        if (appsSummaryPref != null) {
            int allowedCount = SuggestionsConfig.allowlist(ctx).size();
            Set<String> seen = SuggestionsConfig.seenApps(ctx);
            seen.addAll(SuggestionsConfig.allowlist(ctx));
            if (seen.isEmpty()) {
                appsSummaryPref.setSummary("No apps discovered yet");
            } else {
                appsSummaryPref.setSummary(allowedCount + " allowed · " + seen.size() + " discovered");
            }
        }

        if (gatesSummaryPref != null) {
            boolean quietOn = prefs.getBoolean(SuggestionsConfig.K_QUIET, SuggestionsConfig.D_QUIET);
            int maxHr = prefs.getInt(SuggestionsConfig.K_MAX_PER_HOUR, SuggestionsConfig.D_MAX_PER_HOUR);
            int debSec = prefs.getInt(SuggestionsConfig.K_DEBOUNCE_SEC, SuggestionsConfig.D_DEBOUNCE_SEC);
            boolean chargeOnly = prefs.getBoolean(SuggestionsConfig.K_ONLY_CHARGING, SuggestionsConfig.D_ONLY_CHARGING);
            String quietPart = quietOn
                    ? ("Quiet " + SuggestionsConfig.formatMinutes(prefs.getInt(SuggestionsConfig.K_QUIET_START, SuggestionsConfig.D_QUIET_START))
                            + "-" + SuggestionsConfig.formatMinutes(prefs.getInt(SuggestionsConfig.K_QUIET_END, SuggestionsConfig.D_QUIET_END)))
                    : "Quiet hours off";
            gatesSummaryPref.setSummary(quietPart + " · Max " + maxHr + "/hr · " + debSec + "s debounce"
                    + (chargeOnly ? " · Charging only" : ""));
        }

        if (logSummaryPref != null) {
            int count = SuggestionLog.size(ctx);
            int days = prefs.getInt(SuggestionsConfig.K_RETENTION_DAYS, SuggestionsConfig.D_RETENTION_DAYS);
            logSummaryPref.setSummary(count + " local card" + (count == 1 ? "" : "s")
                    + " · Auto-deleted after " + days + " day" + (days == 1 ? "" : "s"));
        }
    }

    private SuggestionsSettingsActivity host() {
        return getActivity() instanceof SuggestionsSettingsActivity
                ? (SuggestionsSettingsActivity) getActivity() : null;
    }

    static void styleListView(RecyclerView rv) {
        if (rv == null) return;
        float d = rv.getResources().getDisplayMetrics().density;
        rv.setClipToPadding(false);
        rv.setPadding(rv.getPaddingLeft(), rv.getPaddingTop(), rv.getPaddingRight(), Math.round(28f * d));
    }

    static String backendShortLabel(String mode) {
        if ("cpu".equals(mode)) return "CPU Safe Mode";
        if ("gpu".equals(mode)) return "GPU";
        return "Auto (GPU -> CPU)";
    }

    // ---------------------------------------------------------------------------------------------
    // Sub-page 1: Gemma 4 On-Device Model Management
    // ---------------------------------------------------------------------------------------------
    public static final class GemmaModelSubFragment extends PreferenceFragmentCompat
            implements SuggestionsSettingsActivity.StateObserver {

        private GemmaStatusCardPreference statusCardPref;
        private Preference backendPref;
        private Preference testPref;
        private Preference unloadPref;
        private Preference removePref;

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            Context ctx = requireContext();
            seslSetRoundedCorner(true);
            PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(ctx);
            setPreferenceScreen(screen);

            PreferenceCategory statusCat = new PreferenceCategory(ctx);
            statusCat.setTitle("Engine & model status");
            screen.addPreference(statusCat);

            statusCardPref = new GemmaStatusCardPreference(ctx);
            statusCat.addPreference(statusCardPref);

            PreferenceCategory actionsCat = new PreferenceCategory(ctx);
            actionsCat.setTitle("Model management");
            screen.addPreference(actionsCat);

            Preference importPref = new Preference(ctx);
            importPref.setTitle("Import .litertlm model from storage");
            importPref.setIcon(SubUiStyle.tintedOuiIcon(ctx, R.drawable.ic_oui_import, R.color.oneui_primary));
            importPref.setSummary("Pick gemma-4-E2B-it.litertlm (~2.58 GB) via Android file picker");
            importPref.setOnPreferenceClickListener(p -> {
                SuggestionsSettingsActivity host = host();
                if (host != null) {
                    OneUiHaptics.play(host, OneUiHaptics.Effect.TAP);
                    host.pickModelFile();
                }
                return true;
            });
            actionsCat.addPreference(importPref);

            Preference downloadPref = new Preference(ctx);
            downloadPref.setTitle("Download Gemma 4 E2B");
            downloadPref.setIcon(SubUiStyle.tintedOuiIcon(ctx, R.drawable.ic_oui_download_circle_outline, R.color.oneui_text_primary));
            downloadPref.setSummary("Opens litert-community/gemma-4-E2B-it-litert-lm on Hugging Face");
            downloadPref.setOnPreferenceClickListener(p -> {
                SuggestionsSettingsActivity host = host();
                if (host != null) {
                    OneUiHaptics.play(host, OneUiHaptics.Effect.TAP);
                    host.openGemmaDownloadPage();
                }
                return true;
            });
            actionsCat.addPreference(downloadPref);

            testPref = new Preference(ctx);
            testPref.setTitle("Test & benchmark Gemma");
            testPref.setIcon(SubUiStyle.tintedOuiIcon(ctx, R.drawable.ic_oui_labs_outline, R.color.oneui_text_primary));
            testPref.setSummary("Loads Gemma 4 and runs one local sample prompt (uses placeholder \"Sam\")");
            testPref.setOnPreferenceClickListener(p -> {
                SuggestionsSettingsActivity host = host();
                if (host != null) {
                    OneUiHaptics.play(host, OneUiHaptics.Effect.TAP);
                    host.runGemmaBenchmark();
                }
                return true;
            });
            actionsCat.addPreference(testPref);

            unloadPref = new Preference(ctx);
            unloadPref.setTitle("Unload from RAM");
            unloadPref.setIcon(SubUiStyle.tintedOuiIcon(ctx, R.drawable.ic_oui_clear, R.color.oneui_text_primary));
            unloadPref.setSummary("Immediately frees native LiteRT-LM memory");
            unloadPref.setOnPreferenceClickListener(p -> {
                GemmaRuntime.release();
                SuggestionsSettingsActivity host = host();
                if (host != null) {
                    OneUiHaptics.play(host, OneUiHaptics.Effect.CONFIRM);
                    host.toast("Gemma unloaded");
                }
                refresh();
                return true;
            });
            actionsCat.addPreference(unloadPref);

            removePref = new Preference(ctx);
            removePref.setTitle("Remove imported model");
            removePref.setIcon(SubUiStyle.tintedOuiIcon(ctx, R.drawable.ic_oui_delete_outline, R.color.oneui_error));
            removePref.setSummary("Deletes the copied .litertlm file from app storage");
            removePref.setOnPreferenceClickListener(p -> {
                SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                        .setTitle("Remove imported model?")
                        .setMessage("This deletes the imported .litertlm copy from app-private storage. Rules-based suggestions will continue to work.")
                        .setPositiveButton("Remove", (d, w) -> {
                            ModelStore.clear(ctx);
                            SuggestionsSettingsActivity host = host();
                            if (host != null) {
                                host.importMessage = null;
                                OneUiHaptics.play(host, OneUiHaptics.Effect.CONFIRM);
                                host.toast("Model removed");
                            }
                            refresh();
                        })
                        .setNegativeButton("Cancel", null));
                return true;
            });
            actionsCat.addPreference(removePref);

            PreferenceCategory hwCat = new PreferenceCategory(ctx);
            hwCat.setTitle("Hardware acceleration");
            screen.addPreference(hwCat);

            backendPref = new Preference(ctx);
            backendPref.setTitle("Gemma hardware mode");
            backendPref.setIcon(SubUiStyle.tintedOuiIcon(ctx, R.drawable.ic_oui_device_outline, R.color.oneui_text_primary));
            backendPref.setOnPreferenceClickListener(p -> {
                showBackendPicker(ctx);
                return true;
            });
            hwCat.addPreference(backendPref);

            Preference note = new Preference(ctx);
            note.setLayoutResource(R.layout.sesl_preference_caption);
            note.setSelectable(false);
            note.setTitle("Use gemma-4-E2B-it.litertlm (~2.58 GB). Auto mode tries GPU first and falls back to CPU safely. Automatically requires >= 2.2 GB free RAM, unloads after 60 s idle, and pauses for 15 min after 2 consecutive failures so System UI and keyboard stay smooth.");
            screen.addPreference(note);

            refresh();
        }

        @Override
        public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
            super.onViewCreated(view, savedInstanceState);
            styleListView(getListView());
        }

        @Override
        public void onResume() {
            super.onResume();
            refresh();
        }

        @Override
        public void onHostStateChanged() {
            refresh();
        }

        private void showBackendPicker(Context ctx) {
            final String[] values = {"auto", "cpu", "gpu"};
            final String[] labels = {
                    "Auto (GPU -> CPU fallback)",
                    "CPU Safe Mode",
                    "GPU"
            };
            String cur = SuggestionsConfig.gemmaBackend(ctx);
            int checked = 0;
            for (int i = 0; i < values.length; i++) {
                if (values[i].equals(cur)) {
                    checked = i;
                    break;
                }
            }
            SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                    .setTitle("Gemma hardware mode")
                    .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                        SuggestionsConfig.setGemmaBackend(ctx, values[which]);
                        SuggestionsSettingsActivity host = host();
                        if (host != null) {
                            OneUiHaptics.play(host, OneUiHaptics.Effect.CONFIRM);
                            host.pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                            host.toast("Gemma hardware mode set to " + labels[which] + ".");
                        }
                        dialog.dismiss();
                        refresh();
                    })
                    .setNegativeButton("Cancel", null));
        }

        private void refresh() {
            if (!isAdded()) return;
            Context ctx = requireContext();
            SuggestionsSettingsActivity host = host();
            if (backendPref != null) {
                backendPref.setSummary(backendShortLabel(SuggestionsConfig.gemmaBackend(ctx)));
                backendPref.seslSetSummaryColor(ContextCompat.getColor(ctx, R.color.oneui_primary));
            }
            if (testPref != null && host != null) {
                testPref.setEnabled(!host.gemmaTestRunning && !host.importActive);
            }
            if (removePref != null) {
                boolean hasModel = ModelStore.current(ctx) != null || GemmaRuntime.pickModel(ctx) != null;
                removePref.setEnabled(hasModel);
            }
            if (statusCardPref != null) {
                statusCardPref.bindState(host);
            }
        }

        private SuggestionsSettingsActivity host() {
            return getActivity() instanceof SuggestionsSettingsActivity
                    ? (SuggestionsSettingsActivity) getActivity() : null;
        }
    }

    /** Custom SESL9 status/progress/circuit-breaker card rendered seamlessly inside GemmaModelSubFragment. */
    private static final class GemmaStatusCardPreference extends Preference {
        private SuggestionsSettingsActivity hostRef;

        GemmaStatusCardPreference(Context ctx) {
            super(ctx);
            setLayoutResource(R.layout.pref_gemma_status_card);
            setSelectable(false);
        }

        void bindState(SuggestionsSettingsActivity host) {
            this.hostRef = host;
            notifyChanged();
        }

        @Override
        public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
            super.onBindViewHolder(holder);
            Context ctx = getContext();
            FrameLayout sparkleHost = (FrameLayout) holder.findViewById(R.id.gemma_sparkle_host);
            if (sparkleHost != null && sparkleHost.getChildCount() == 0) {
                sparkleHost.addView(new OneUiSparkleView(ctx, OneUiSparkleView.Mode.FULL_COLOR));
            }
            TextView statusTv = (TextView) holder.findViewById(R.id.gemma_card_status);
            if (statusTv != null) {
                statusTv.setText(GemmaRuntime.status(ctx));
            }
            ProgressBar bar = (ProgressBar) holder.findViewById(R.id.gemma_card_progress);
            TextView note = (TextView) holder.findViewById(R.id.gemma_card_progress_note);
            if (bar != null && note != null) {
                if (hostRef != null && hostRef.importActive) {
                    bar.setVisibility(View.VISIBLE);
                    bar.setIndeterminate(hostRef.importIndeterminate);
                    if (!hostRef.importIndeterminate) bar.setProgress(hostRef.importPercent);
                    note.setVisibility(View.VISIBLE);
                    note.setText(hostRef.importMessage != null ? hostRef.importMessage : "Copying model...");
                } else if (hostRef != null && hostRef.importMessage != null) {
                    bar.setVisibility(View.GONE);
                    note.setVisibility(View.VISIBLE);
                    note.setText(hostRef.importMessage);
                } else {
                    bar.setVisibility(View.GONE);
                    note.setVisibility(View.GONE);
                }
            }
            View circuitBox = holder.findViewById(R.id.gemma_card_circuit_box);
            TextView circuitNote = (TextView) holder.findViewById(R.id.gemma_card_circuit_note);
            View resetBtn = holder.findViewById(R.id.gemma_card_reset_pause);
            if (circuitBox != null && circuitNote != null) {
                if (GemmaRuntime.isCircuitOpen()) {
                    long secs = GemmaRuntime.circuitCooldownSec();
                    long mins = Math.max(1L, (secs + 59L) / 60L);
                    circuitNote.setText("Safety pause active (" + mins
                            + " min left): Gemma timed out or errored twice, so instant rules are running instead.");
                    circuitBox.setVisibility(View.VISIBLE);
                    if (resetBtn != null) {
                        SubUiStyle.applyTonalPill(resetBtn);
                        resetBtn.setOnClickListener(v -> {
                            GemmaRuntime.resetCircuitBreaker();
                            if (hostRef != null) {
                                OneUiHaptics.play(v, OneUiHaptics.Effect.CONFIRM);
                                hostRef.pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                                hostRef.toast("Safety pause cleared.");
                                hostRef.notifyActiveFragment();
                            } else {
                                notifyChanged();
                            }
                        });
                    }
                } else {
                    circuitBox.setVisibility(View.GONE);
                }
            }
            TextView testOut = (TextView) holder.findViewById(R.id.gemma_card_test_out);
            if (testOut != null) {
                if (hostRef != null && hostRef.gemmaTestOutput != null && !hostRef.gemmaTestOutput.isEmpty()) {
                    testOut.setVisibility(View.VISIBLE);
                    testOut.setText(hostRef.gemmaTestOutput);
                } else {
                    testOut.setVisibility(View.GONE);
                }
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Sub-page 2: Allowed Apps
    // ---------------------------------------------------------------------------------------------
    public static final class AllowedAppsSubFragment extends PreferenceFragmentCompat
            implements SuggestionsSettingsActivity.StateObserver {

        private PreferenceCategory appsCat;

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            Context ctx = requireContext();
            seslSetRoundedCorner(true);
            PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(ctx);
            setPreferenceScreen(screen);

            appsCat = new PreferenceCategory(ctx);
            appsCat.setTitle("Apps that may share notifications");
            screen.addPreference(appsCat);

            Preference note = new Preference(ctx);
            note.setLayoutResource(R.layout.sesl_preference_caption);
            note.setSelectable(false);
            note.setTitle("Apps appear automatically after they post a notification with notification access granted. System, screenshot, and camera alerts are always skipped.");
            screen.addPreference(note);

            rebuildApps();
        }

        @Override
        public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
            super.onViewCreated(view, savedInstanceState);
            styleListView(getListView());
        }

        @Override
        public void onResume() {
            super.onResume();
            rebuildApps();
        }

        @Override
        public void onHostStateChanged() {
            rebuildApps();
        }

        private void rebuildApps() {
            if (!isAdded() || appsCat == null) return;
            Context ctx = requireContext();
            appsCat.removeAll();
            Set<String> allow = SuggestionsConfig.allowlist(ctx);
            Set<String> pkgs = SuggestionsConfig.seenApps(ctx);
            pkgs.addAll(allow);
            if (pkgs.isEmpty()) {
                Preference empty = new Preference(ctx);
                empty.setSelectable(false);
                empty.setTitle("No apps discovered yet");
                empty.setSummary("Grant notification access, then use your phone as normal. Messaging apps will appear here automatically.");
                appsCat.addPreference(empty);
                return;
            }
            PackageManager pm = ctx.getPackageManager();
            List<String[]> rows = new ArrayList<>();
            for (String pkg : pkgs) {
                String label = pkg;
                try {
                    ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                    CharSequence cs = pm.getApplicationLabel(ai);
                    if (cs != null && cs.length() > 0) label = cs.toString();
                } catch (Throwable ignored) {}
                rows.add(new String[]{label, pkg});
            }
            Collections.sort(rows, (a, b) -> a[0].compareToIgnoreCase(b[0]));

            for (String[] row : rows) {
                final String pkg = row[1];
                SwitchPreferenceCompat sw = new SwitchPreferenceCompat(ctx);
                sw.setTitle(row[0]);
                sw.setSummary(pkg);
                sw.setPersistent(false);
                sw.setChecked(allow.contains(pkg));
                sw.setOnPreferenceChangeListener((p, newVal) -> {
                    boolean checked = Boolean.TRUE.equals(newVal);
                    Set<String> updated = new HashSet<>(SuggestionsConfig.allowlist(ctx));
                    if (checked) updated.add(pkg);
                    else updated.remove(pkg);
                    SuggestionsConfig.prefs(ctx).edit().putStringSet(SuggestionsConfig.K_ALLOWLIST, updated).commit();
                    if (getActivity() instanceof SuggestionsSettingsActivity) {
                        SuggestionsSettingsActivity host = (SuggestionsSettingsActivity) getActivity();
                        OneUiHaptics.play(host, checked ? OneUiHaptics.Effect.TOGGLE_ON : OneUiHaptics.Effect.TOGGLE_OFF);
                        host.pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                    }
                    return true;
                });
                appsCat.addPreference(sw);
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Sub-page 3: Rules, Gates, Rate Limiter & Quiet Hours
    // ---------------------------------------------------------------------------------------------
    public static final class GatesLimitsSubFragment extends PreferenceFragmentCompat
            implements SuggestionsSettingsActivity.StateObserver {

        private SwitchPreferenceCompat quietSwitch;
        private Preference quietStartPref;
        private Preference quietEndPref;
        private SwitchPreferenceCompat chargingSwitch;
        private Preference maxPerHourPref;
        private Preference debouncePref;
        private Preference retentionPref;

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            Context ctx = requireContext();
            seslSetRoundedCorner(true);
            PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(ctx);
            setPreferenceScreen(screen);

            // Group 1: Quiet hours & battery
            PreferenceCategory schedCat = new PreferenceCategory(ctx);
            schedCat.setTitle("Quiet hours & battery");
            screen.addPreference(schedCat);

            quietSwitch = new SwitchPreferenceCompat(ctx);
            quietSwitch.setTitle("Quiet hours");
            quietSwitch.setSummary("Pause suggestions during selected times");
            quietSwitch.setPersistent(false);
            quietSwitch.setOnPreferenceChangeListener((p, v) -> {
                boolean on = Boolean.TRUE.equals(v);
                SuggestionsConfig.prefs(ctx).edit().putBoolean(SuggestionsConfig.K_QUIET, on).commit();
                hapticSave(on ? OneUiHaptics.Effect.TOGGLE_ON : OneUiHaptics.Effect.TOGGLE_OFF);
                refresh();
                return true;
            });
            schedCat.addPreference(quietSwitch);

            quietStartPref = new Preference(ctx);
            quietStartPref.setTitle("Quiet hours start");
            quietStartPref.setOnPreferenceClickListener(p -> {
                pickTime(ctx, SuggestionsConfig.K_QUIET_START, SuggestionsConfig.D_QUIET_START);
                return true;
            });
            schedCat.addPreference(quietStartPref);

            quietEndPref = new Preference(ctx);
            quietEndPref.setTitle("Quiet hours end");
            quietEndPref.setOnPreferenceClickListener(p -> {
                pickTime(ctx, SuggestionsConfig.K_QUIET_END, SuggestionsConfig.D_QUIET_END);
                return true;
            });
            schedCat.addPreference(quietEndPref);

            chargingSwitch = new SwitchPreferenceCompat(ctx);
            chargingSwitch.setTitle("Only suggest while charging");
            chargingSwitch.setSummary("Saves battery on older devices");
            chargingSwitch.setPersistent(false);
            chargingSwitch.setOnPreferenceChangeListener((p, v) -> {
                boolean on = Boolean.TRUE.equals(v);
                SuggestionsConfig.prefs(ctx).edit().putBoolean(SuggestionsConfig.K_ONLY_CHARGING, on).commit();
                hapticSave(on ? OneUiHaptics.Effect.TOGGLE_ON : OneUiHaptics.Effect.TOGGLE_OFF);
                return true;
            });
            schedCat.addPreference(chargingSwitch);

            // Group 2: Rate limiter & retention
            PreferenceCategory limitCat = new PreferenceCategory(ctx);
            limitCat.setTitle("Rate limiter & retention");
            screen.addPreference(limitCat);

            maxPerHourPref = new Preference(ctx);
            maxPerHourPref.setTitle("Maximum suggestions per hour");
            maxPerHourPref.setOnPreferenceClickListener(p -> {
                promptNumber(ctx, "Maximum suggestions per hour", SuggestionsConfig.K_MAX_PER_HOUR,
                        SuggestionsConfig.D_MAX_PER_HOUR, 1, 120);
                return true;
            });
            limitCat.addPreference(maxPerHourPref);

            debouncePref = new Preference(ctx);
            debouncePref.setTitle("Ignore repeats from same app");
            debouncePref.setOnPreferenceClickListener(p -> {
                promptNumber(ctx, "Debounce window (seconds)", SuggestionsConfig.K_DEBOUNCE_SEC,
                        SuggestionsConfig.D_DEBOUNCE_SEC, 0, 3600);
                return true;
            });
            limitCat.addPreference(debouncePref);

            retentionPref = new Preference(ctx);
            retentionPref.setTitle("Local log auto-delete");
            retentionPref.setOnPreferenceClickListener(p -> {
                promptRetentionDays(ctx);
                return true;
            });
            limitCat.addPreference(retentionPref);

            // Group 3: Built-in Gates & Rules
            PreferenceCategory gatesCat = new PreferenceCategory(ctx);
            gatesCat.setTitle("Built-in safety gates & rules");
            screen.addPreference(gatesCat);

            Preference convGate = new Preference(ctx);
            convGate.setSelectable(false);
            convGate.setTitle("Conversation gate");
            convGate.setSummary("Active · Triggers replies only for real MessagingStyle / CATEGORY_MESSAGE chats with free-form reply actions. Automatically ignores likes, follows, reposts, digests, and self-replied updates.");
            gatesCat.addPreference(convGate);

            Preference calGate = new Preference(ctx);
            calGate.setSelectable(false);
            calGate.setTitle("Calendar & reminder gate");
            calGate.setSummary("Active · Suppresses duplicate calendar, reminder, and alarm cards except coordinating with a named person or navigating to an imminent location.");
            gatesCat.addPreference(calGate);

            Preference rulesGate = new Preference(ctx);
            rulesGate.setSelectable(false);
            rulesGate.setTitle("Instant rules engine & deduplication");
            rulesGate.setSummary("Active · Extracts OTP codes, parcel tracking, missed calls, UK addresses, and reminders locally with automatic identical-card suppression.");
            gatesCat.addPreference(rulesGate);

            refresh();
        }

        @Override
        public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
            super.onViewCreated(view, savedInstanceState);
            styleListView(getListView());
        }

        @Override
        public void onHostStateChanged() {
            refresh();
        }

        private void refresh() {
            if (!isAdded()) return;
            Context ctx = requireContext();
            SharedPreferences p = SuggestionsConfig.prefs(ctx);
            boolean quietOn = p.getBoolean(SuggestionsConfig.K_QUIET, SuggestionsConfig.D_QUIET);
            if (quietSwitch != null) quietSwitch.setChecked(quietOn);
            if (quietStartPref != null) {
                quietStartPref.setSummary(SuggestionsConfig.formatMinutes(
                        p.getInt(SuggestionsConfig.K_QUIET_START, SuggestionsConfig.D_QUIET_START)));
                quietStartPref.setEnabled(quietOn);
            }
            if (quietEndPref != null) {
                quietEndPref.setSummary(SuggestionsConfig.formatMinutes(
                        p.getInt(SuggestionsConfig.K_QUIET_END, SuggestionsConfig.D_QUIET_END)));
                quietEndPref.setEnabled(quietOn);
            }
            if (chargingSwitch != null) {
                chargingSwitch.setChecked(p.getBoolean(SuggestionsConfig.K_ONLY_CHARGING, SuggestionsConfig.D_ONLY_CHARGING));
            }
            if (maxPerHourPref != null) {
                int maxHr = p.getInt(SuggestionsConfig.K_MAX_PER_HOUR, SuggestionsConfig.D_MAX_PER_HOUR);
                maxPerHourPref.setSummary(maxHr + " cards per hour (non-chat alerts)");
            }
            if (debouncePref != null) {
                int deb = p.getInt(SuggestionsConfig.K_DEBOUNCE_SEC, SuggestionsConfig.D_DEBOUNCE_SEC);
                debouncePref.setSummary(deb + " seconds");
            }
            if (retentionPref != null) {
                int days = p.getInt(SuggestionsConfig.K_RETENTION_DAYS, SuggestionsConfig.D_RETENTION_DAYS);
                retentionPref.setSummary("Delete entries older than " + days + " day" + (days == 1 ? "" : "s"));
            }
        }

        private void pickTime(Context ctx, String key, int defMins) {
            int cur = SuggestionsConfig.prefs(ctx).getInt(key, defMins);
            TimePickerDialog dlg = new TimePickerDialog(ctx, (view, hourOfDay, minute) -> {
                int mins = hourOfDay * 60 + minute;
                SuggestionsConfig.prefs(ctx).edit().putInt(key, mins).commit();
                hapticSave(OneUiHaptics.Effect.CONFIRM);
                refresh();
            }, cur / 60, cur % 60, true);
            dlg.show();
            SeslGlassHelper.styleDialog(dlg);
        }

        private void promptNumber(Context ctx, String title, String key, int defVal, int minVal, int maxVal) {
            int cur = SuggestionsConfig.prefs(ctx).getInt(key, defVal);
            EditText input = new EditText(ctx);
            input.setInputType(InputType.TYPE_CLASS_NUMBER);
            input.setText(String.valueOf(cur));
            input.setSelection(input.getText().length());
            int pad = Math.round(24f * ctx.getResources().getDisplayMetrics().density);
            FrameLayout wrap = new FrameLayout(ctx);
            wrap.setPadding(pad, pad / 2, pad, 0);
            wrap.addView(input);

            SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                    .setTitle(title)
                    .setView(wrap)
                    .setPositiveButton("Save", (d, w) -> {
                        try {
                            int v = Integer.parseInt(input.getText().toString().trim());
                            v = Math.max(minVal, Math.min(maxVal, v));
                            SuggestionsConfig.prefs(ctx).edit().putInt(key, v).commit();
                            hapticSave(OneUiHaptics.Effect.CONFIRM);
                            refresh();
                        } catch (Throwable ignored) {}
                    })
                    .setNegativeButton("Cancel", null));
        }

        private void promptRetentionDays(Context ctx) {
            final int[] daysOpts = {1, 3, 7, 14, 30};
            final String[] labels = {"1 day", "3 days", "7 days (default)", "14 days", "30 days"};
            int cur = SuggestionsConfig.prefs(ctx).getInt(SuggestionsConfig.K_RETENTION_DAYS, SuggestionsConfig.D_RETENTION_DAYS);
            int idx = 2;
            for (int i = 0; i < daysOpts.length; i++) {
                if (daysOpts[i] == cur) { idx = i; break; }
            }
            SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                    .setTitle("Local log auto-delete")
                    .setSingleChoiceItems(labels, idx, (d, which) -> {
                        SuggestionsConfig.prefs(ctx).edit().putInt(SuggestionsConfig.K_RETENTION_DAYS, daysOpts[which]).commit();
                        hapticSave(OneUiHaptics.Effect.CONFIRM);
                        d.dismiss();
                        refresh();
                    })
                    .setNegativeButton("Cancel", null));
        }

        private void hapticSave(OneUiHaptics.Effect effect) {
            if (getActivity() instanceof SuggestionsSettingsActivity) {
                SuggestionsSettingsActivity host = (SuggestionsSettingsActivity) getActivity();
                OneUiHaptics.play(host, effect);
                host.pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Sub-page 4: Recent Suggestion Log
    // ---------------------------------------------------------------------------------------------
    public static final class SuggestionLogSubFragment extends PreferenceFragmentCompat
            implements SuggestionsSettingsActivity.StateObserver {

        private PreferenceCategory entriesCat;

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            Context ctx = requireContext();
            seslSetRoundedCorner(true);
            PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(ctx);
            setPreferenceScreen(screen);

            PreferenceCategory actCat = new PreferenceCategory(ctx);
            actCat.setTitle("Actions");
            screen.addPreference(actCat);

            Preference testPref = new Preference(ctx);
            testPref.setTitle("Post live test suggestion");
            testPref.setIcon(SubUiStyle.tintedOuiIcon(ctx, R.drawable.ic_oui_send, R.color.oneui_primary));
            testPref.setSummary("Adds a sample entry (Sam) and opens the One UI 9 reply sheet");
            testPref.setOnPreferenceClickListener(p -> {
                if (getActivity() instanceof SuggestionsSettingsActivity) {
                    ((SuggestionsSettingsActivity) getActivity()).sendLiveTestSuggestion(true);
                }
                return true;
            });
            actCat.addPreference(testPref);

            Preference clearPref = new Preference(ctx);
            clearPref.setTitle("Clear local suggestion log");
            clearPref.setIcon(SubUiStyle.tintedOuiIcon(ctx, R.drawable.ic_oui_delete_outline, R.color.oneui_error));
            clearPref.setSummary("Deletes suggestion-log.json from app storage");
            clearPref.setOnPreferenceClickListener(p -> {
                SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                        .setTitle("Clear suggestion log?")
                        .setMessage("Removes all locally recorded suggestion card entries from this device.")
                        .setPositiveButton("Clear", (d, w) -> {
                            File f = new File(ctx.getFilesDir(), "suggestion-log.json");
                            if (f.isFile()) f.delete();
                            if (getActivity() instanceof SuggestionsSettingsActivity) {
                                SuggestionsSettingsActivity host = (SuggestionsSettingsActivity) getActivity();
                                OneUiHaptics.play(host, OneUiHaptics.Effect.CONFIRM);
                                host.toast("Suggestion log cleared");
                            }
                            rebuildEntries();
                        })
                        .setNegativeButton("Cancel", null));
                return true;
            });
            actCat.addPreference(clearPref);

            entriesCat = new PreferenceCategory(ctx);
            entriesCat.setTitle("Recent local cards");
            screen.addPreference(entriesCat);

            rebuildEntries();
        }

        @Override
        public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
            super.onViewCreated(view, savedInstanceState);
            styleListView(getListView());
        }

        @Override
        public void onResume() {
            super.onResume();
            rebuildEntries();
        }

        @Override
        public void onHostStateChanged() {
            rebuildEntries();
        }

        private void rebuildEntries() {
            if (!isAdded() || entriesCat == null) return;
            Context ctx = requireContext();
            entriesCat.removeAll();
            JSONArray arr = readLogFile(ctx);
            if (arr.length() == 0) {
                Preference empty = new Preference(ctx);
                empty.setSelectable(false);
                empty.setTitle("No recent suggestion cards");
                empty.setSummary("Tap \"Post live test suggestion\" above or receive a message from an allowed app.");
                entriesCat.addPreference(empty);
                return;
            }
            SimpleDateFormat fmt = new SimpleDateFormat("dd MMM, HH:mm", Locale.UK);
            int shown = 0;
            for (int i = arr.length() - 1; i >= 0 && shown < 40; i--) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String title = o.optString("title", "Suggestion");
                String type = o.optString("type", "card");
                String pkg = o.optString("pkg", "");
                long ts = o.optLong("t", 0L);
                String timeStr = ts > 0L ? fmt.format(new Date(ts)) : "";

                Preference row = new Preference(ctx);
                row.setSelectable(false);
                row.setTitle(title);
                row.setSummary(type + (pkg.isEmpty() ? "" : " · " + pkg) + (timeStr.isEmpty() ? "" : " · " + timeStr));
                entriesCat.addPreference(row);
                shown++;
            }
        }

        private static JSONArray readLogFile(Context ctx) {
            File f = new File(ctx.getFilesDir(), "suggestion-log.json");
            if (!f.isFile()) return new JSONArray();
            try (FileInputStream in = new FileInputStream(f)) {
                byte[] buf = new byte[(int) Math.min(f.length(), 256 * 1024)];
                int n = in.read(buf);
                return new JSONArray(new String(buf, 0, Math.max(0, n), StandardCharsets.UTF_8));
            } catch (Throwable t) {
                return new JSONArray();
            }
        }
    }
}
