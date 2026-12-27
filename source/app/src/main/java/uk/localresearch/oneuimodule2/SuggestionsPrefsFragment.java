package uk.localresearch.oneuimodule2;

import android.app.TimePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatButton;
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
 * Authentic SESL9 PreferenceFragmentCompat and dedicated Samsung Settings sub-pages for Smart Replies.
 * Shares state formatting with PlaySmartRepliesTabFragment via SmartRepliesUiModel.
 */
public final class SuggestionsPrefsFragment extends PreferenceFragmentCompat
        implements SuggestionsSettingsActivity.StateObserver {

    private Preference accessPref;
    private Preference postNotifPref;
    private SwitchPreferenceCompat inlinePref;
    private Preference gemmaSummaryPref;
    private Preference geminiSummaryPref;
    private Preference chatgptSummaryPref;
    private Preference appsSummaryPref;
    private Preference gatesSummaryPref;
    private Preference logSummaryPref;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Context ctx = requireContext();
        seslSetRoundedCorner(true);
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(ctx);
        setPreferenceScreen(screen);

        // Group 1: Permissions & delivery
        PreferenceCategory permCat = new PreferenceCategory(ctx);
        permCat.setIconSpaceReserved(false);
        permCat.setTitle("Permissions & delivery");
        screen.addPreference(permCat);

        accessPref = new Preference(ctx);
        accessPref.setPersistent(false);
        accessPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
        accessPref.setTitle("Notification access");
        accessPref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_notification_outline, R.color.oneui_text_primary));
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
            postNotifPref.setPersistent(false);
            postNotifPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
            postNotifPref.setTitle("Suggestion notifications");
            postNotifPref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_notice, R.color.oneui_text_primary));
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
            inlinePref.setTitle("Inline notification replies");
            inlinePref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_message_chat, R.color.oneui_text_primary));
            inlinePref.setPersistent(false);
            inlinePref.setChecked(SysUiBridge.inlineEnabled(ctx));
            inlinePref.setOnPreferenceChangeListener((p, newVal) -> {
                boolean checked = Boolean.TRUE.equals(newVal);
                SuggestionsConfig.setInlineRepliesPref(ctx, checked);
                SuggestionsSettingsActivity host = host();
                if (host != null) {
                    OneUiHaptics.play(host, checked ? OneUiHaptics.Effect.TOGGLE_ON : OneUiHaptics.Effect.TOGGLE_OFF);
                    if (checked) {
                        host.toast("Inline replies enabled. Tick System UI in Vector or LSPosed and restart System UI once.");
                        host.pingSysUiBridgeAsync();
                    } else {
                        host.toast("Switched to standalone suggestion cards (no System UI hook).");
                    }
                }
                refreshSummaries();
                return true;
            });
            permCat.addPreference(inlinePref);
        }

        // Group 2: Intelligence & filtering
        PreferenceCategory engineCat = new PreferenceCategory(ctx);
        engineCat.setIconSpaceReserved(false);
        engineCat.setTitle("Intelligence & filtering");
        screen.addPreference(engineCat);

        gemmaSummaryPref = new Preference(ctx);
        gemmaSummaryPref.setPersistent(false);
        gemmaSummaryPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
        gemmaSummaryPref.setTitle("Gemma 4 on-device model");
        gemmaSummaryPref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_star_outline, R.color.oneui_text_primary));
        gemmaSummaryPref.setOnPreferenceClickListener(p -> {
            SuggestionsSettingsActivity host = host();
            if (host != null) {
                OneUiHaptics.play(host, OneUiHaptics.Effect.TAP);
                host.pushSubPage(new GemmaModelSubFragment(), "Gemma 4 model", "On-device LiteRT-LM engine");
            }
            return true;
        });
        engineCat.addPreference(gemmaSummaryPref);

        geminiSummaryPref = new Preference(ctx);
        geminiSummaryPref.setPersistent(false);
        geminiSummaryPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
        geminiSummaryPref.setTitle("Gemini fallback (Gemma 4 first)");
        geminiSummaryPref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_star_outline, R.color.oneui_text_primary));
        geminiSummaryPref.setOnPreferenceClickListener(p -> {
            SuggestionsSettingsActivity host = host();
            if (host != null) {
                OneUiHaptics.play(host, OneUiHaptics.Effect.TAP);
                host.pushSubPage(new GeminiFallbackSubFragment(),
                        "Gemini fallback", "Gemma 4 first \u00b7 Optional Gemini");
            }
            return true;
        });
        engineCat.addPreference(geminiSummaryPref);

        chatgptSummaryPref = new Preference(ctx);
        chatgptSummaryPref.setPersistent(false);
        chatgptSummaryPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
        chatgptSummaryPref.setTitle("ChatGPT fallback (Gemma 4 first)");
        chatgptSummaryPref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_labs_outline, R.color.oneui_text_primary));
        chatgptSummaryPref.setOnPreferenceClickListener(p -> {
            SuggestionsSettingsActivity host = host();
            if (host != null) {
                OneUiHaptics.play(host, OneUiHaptics.Effect.TAP);
                host.pushSubPage(new ChatGptFallbackSubFragment(),
                        "ChatGPT fallback", "Gemma 4 first \u00b7 Optional ChatGPT");
            }
            return true;
        });
        engineCat.addPreference(chatgptSummaryPref);

        appsSummaryPref = new Preference(ctx);
        appsSummaryPref.setPersistent(false);
        appsSummaryPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
        appsSummaryPref.setTitle("Allowed apps");
        appsSummaryPref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_apps_outline, R.color.oneui_text_primary));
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
        gatesSummaryPref.setPersistent(false);
        gatesSummaryPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
        gatesSummaryPref.setTitle("Rules, gates & quiet hours");
        gatesSummaryPref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_settings_outline, R.color.oneui_text_primary));
        gatesSummaryPref.setOnPreferenceClickListener(p -> {
            SuggestionsSettingsActivity host = host();
            if (host != null) {
                OneUiHaptics.play(host, OneUiHaptics.Effect.TAP);
                host.pushSubPage(new GatesLimitsSubFragment(), "Rules, gates & quiet hours", "Schedule, rate limits & safety gates");
            }
            return true;
        });
        engineCat.addPreference(gatesSummaryPref);

        // Group 3: Testing & activity
        PreferenceCategory testCat = new PreferenceCategory(ctx);
        testCat.setIconSpaceReserved(false);
        testCat.setTitle("Testing & activity");
        screen.addPreference(testCat);

        Preference liveTestPref = new Preference(ctx);
        liveTestPref.setPersistent(false);
        liveTestPref.setTitle("Send live test notification");
        liveTestPref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_send, R.color.oneui_text_primary));
        liveTestPref.setSummary("Posts a local sample card and previews the quick-reply sheet");
        liveTestPref.setOnPreferenceClickListener(p -> {
            SuggestionsSettingsActivity host = host();
            if (host != null) {
                host.sendLiveTestSuggestion(true);
            }
            return true;
        });
        testCat.addPreference(liveTestPref);

        logSummaryPref = new Preference(ctx);
        logSummaryPref.setPersistent(false);
        logSummaryPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
        logSummaryPref.setTitle("Recent suggestion log");
        logSummaryPref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_list, R.color.oneui_text_primary));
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
                ? "Notifications and optional Gemma 4 run strictly on this phone with zero cloud uploads, analytics or accounts."
                : "Notifications and optional Gemma 4 run strictly on this phone with zero cloud uploads or analytics. Standalone cards install no System UI hooks.");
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
        int neutralSecondary = ContextCompat.getColor(ctx, R.color.oneui_text_secondary);
        int warningColor = ContextCompat.getColor(ctx, R.color.oneui_warning);

        if (accessPref != null && host != null) {
            boolean granted = host.hasListenerAccess();
            accessPref.setSummary(granted
                    ? "Granted \u00b7 Manage in Android settings"
                    : "Not granted \u00b7 Required to read chat notifications");
            accessPref.seslSetSummaryColor(granted ? neutralSecondary : warningColor);
        }

        if (postNotifPref != null && host != null) {
            boolean allowed = host.hasPostNotificationPermission();
            postNotifPref.setSummary(allowed
                    ? "Allowed \u00b7 Standalone suggestion cards can appear"
                    : "Not allowed \u00b7 Tap to allow notifications");
            postNotifPref.seslSetSummaryColor(allowed ? neutralSecondary : warningColor);
        }

        if (inlinePref != null) {
            boolean inlineOn = SysUiBridge.inlineEnabled(ctx);
            inlinePref.setChecked(inlineOn);
            inlinePref.setSummary(inlineOn
                    ? SysUiBridge.statusText()
                    : "Uses standalone cards without hooking System UI");
        }

        if (gemmaSummaryPref != null) {
            gemmaSummaryPref.setSummary(SmartRepliesUiModel.gemmaCompactSummary(ctx));
            gemmaSummaryPref.seslSetSummaryColor(GemmaRuntime.isCircuitOpen() ? warningColor : neutralSecondary);
        }

        if (geminiSummaryPref != null) {
            boolean enabled = GeminiAuthStore.isFallbackEnabled(ctx);
            String sum = enabled
                    ? AiRouter.activeRouteSummary(ctx) + " \u00b7 " + GeminiAuthStore.activeCredentialLabel(ctx)
                    : "Off by default \u00b7 Uses a Gemini API key you type on this phone";
            geminiSummaryPref.setSummary(sum);
            geminiSummaryPref.seslSetSummaryColor(GeminiAuthStore.isFallbackActive(ctx)
                    ? neutralSecondary
                    : (enabled ? warningColor : neutralSecondary));
        }

        if (chatgptSummaryPref != null) {
            boolean enabled = ChatGptAuthStore.isFallbackEnabled(ctx);
            String sum = enabled
                    ? AiRouter.activeRouteSummary(ctx) + " \u00b7 " + ChatGptAuthStore.activeCredentialLabel(ctx)
                    : "Off by default \u00b7 Optional fallback if Gemma 4 cannot run";
            chatgptSummaryPref.setSummary(sum);
            chatgptSummaryPref.seslSetSummaryColor(ChatGptAuthStore.isFallbackActive(ctx)
                    ? neutralSecondary
                    : (enabled ? warningColor : neutralSecondary));
        }

        if (appsSummaryPref != null) {
            int allowedCount = SuggestionsConfig.allowlist(ctx).size();
            Set<String> seen = SuggestionsConfig.seenApps(ctx);
            seen.addAll(SuggestionsConfig.allowlist(ctx));
            if (seen.isEmpty()) {
                appsSummaryPref.setSummary("No apps discovered yet");
            } else {
                appsSummaryPref.setSummary(allowedCount + " allowed \u00b7 " + seen.size() + " discovered");
            }
        }

        if (gatesSummaryPref != null) {
            gatesSummaryPref.setSummary(SmartRepliesUiModel.gatesCompactSummary(prefs));
        }

        if (logSummaryPref != null) {
            int count = SuggestionLog.size(ctx);
            int days = prefs.getInt(SuggestionsConfig.K_RETENTION_DAYS, SuggestionsConfig.D_RETENTION_DAYS);
            logSummaryPref.setSummary(count + " local card" + (count == 1 ? "" : "s")
                    + " \u00b7 Auto-deleted after " + days + " day" + (days == 1 ? "" : "s"));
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
        return SmartRepliesUiModel.backendShortLabel(mode);
    }

    // ---------------------------------------------------------------------------------------------
    // Sub-page 1: Gemma 4 On-Device Model Management
    // ---------------------------------------------------------------------------------------------
    public static final class GemmaModelSubFragment extends PreferenceFragmentCompat
            implements SuggestionsSettingsActivity.StateObserver {

        private GemmaStatusCardPreference statusCardPref;
        private Preference detailsPref;
        private Preference importPref;
        private Preference backendPref;
        private Preference unloadPref;
        private DestructivePref removePref;

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            Context ctx = requireContext();
            seslSetRoundedCorner(true);
            PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(ctx);
            setPreferenceScreen(screen);

            // Hero status card
            PreferenceCategory statusCat = new PreferenceCategory(ctx);
            statusCat.setIconSpaceReserved(false);
            statusCat.setTitle("On-device model");
            screen.addPreference(statusCat);

            statusCardPref = new GemmaStatusCardPreference(ctx);
            statusCat.addPreference(statusCardPref);

            // Group 2: Model management
            PreferenceCategory actionsCat = new PreferenceCategory(ctx);
            actionsCat.setIconSpaceReserved(false);
            actionsCat.setTitle("Model management");
            screen.addPreference(actionsCat);

            detailsPref = new Preference(ctx);
            detailsPref.setPersistent(false);
            detailsPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
            detailsPref.setTitle(R.string.gemma_model_details);
            detailsPref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_info_outline, R.color.oneui_text_primary));
            detailsPref.setSummary("File name, LiteRT-LM runtime, hardware mode and safety limits");
            detailsPref.setOnPreferenceClickListener(p -> {
                showModelDetailsDialog(ctx);
                return true;
            });
            actionsCat.addPreference(detailsPref);

            importPref = new Preference(ctx);
            importPref.setPersistent(false);
            importPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
            importPref.setTitle("Import model from storage");
            importPref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_import, R.color.oneui_text_primary));
            importPref.setSummary("Choose a .litertlm file using Android file picker");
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
            downloadPref.setPersistent(false);
            downloadPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
            downloadPref.setTitle("Download Gemma 4 E2B");
            downloadPref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_download_circle_outline, R.color.oneui_text_primary));
            downloadPref.setSummary("Open Hugging Face model page in your browser");
            downloadPref.setOnPreferenceClickListener(p -> {
                SuggestionsSettingsActivity host = host();
                if (host != null) {
                    OneUiHaptics.play(host, OneUiHaptics.Effect.TAP);
                    host.openGemmaDownloadPage();
                }
                return true;
            });
            actionsCat.addPreference(downloadPref);

            unloadPref = new Preference(ctx);
            unloadPref.setPersistent(false);
            unloadPref.setTitle("Unload from memory");
            unloadPref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_clear, R.color.oneui_text_primary));
            unloadPref.setSummary("Free native LiteRT-LM RAM immediately");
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

            // Group 3: Hardware acceleration
            PreferenceCategory hwCat = new PreferenceCategory(ctx);
            hwCat.setIconSpaceReserved(false);
            hwCat.setTitle("Hardware acceleration");
            screen.addPreference(hwCat);

            backendPref = new Preference(ctx);
            backendPref.setPersistent(false);
            backendPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
            backendPref.setTitle("Hardware backend");
            backendPref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_device_outline, R.color.oneui_text_primary));
            backendPref.setOnPreferenceClickListener(p -> {
                showBackendPicker(ctx);
                return true;
            });
            hwCat.addPreference(backendPref);

            // Group 4: Destructive removal group (clearly separated)
            PreferenceCategory removeCat = new PreferenceCategory(ctx);
            removeCat.setIconSpaceReserved(false);
            removeCat.setTitle(R.string.gemma_cat_storage);
            screen.addPreference(removeCat);

            removePref = new DestructivePref(ctx);
            removePref.setPersistent(false);
            removePref.setTitle("Remove imported model");
            removePref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_delete_outline, R.color.oneui_error));
            removePref.setSummary("Deletes the local model copy from app storage. Instant rules remain active.");
            removePref.setOnPreferenceClickListener(p -> {
                SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                        .setTitle("Remove imported model?")
                        .setMessage("This deletes the imported .litertlm copy from app-private storage. Rules-based suggestions will continue to work locally.")
                        .setPositiveButton("Remove", (d, w) -> {
                            SuggestionsSettingsActivity host = host();
                            if (!ModelJobs.remove(ctx)) {
                                if (host != null) host.toast(ModelJobs.busy()
                                        ? "Wait for the current model task to finish."
                                        : "Could not remove the local model.");
                                return;
                            }
                            if (host != null) {
                                OneUiHaptics.play(host, OneUiHaptics.Effect.CONFIRM);
                                host.toast("Model removed");
                            }
                            refresh();
                        })
                        .setNegativeButton("Cancel", null));
                return true;
            });
            removeCat.addPreference(removePref);

            Preference note = new Preference(ctx);
            note.setLayoutResource(R.layout.sesl_preference_caption);
            note.setSelectable(false);
            note.setTitle("Runs 100% locally with no network access. Requires at least 2.2 GB free RAM, unloads after 60 s idle, and pauses for 15 min after 2 consecutive failures.");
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

        private void showModelDetailsDialog(Context ctx) {
            SmartRepliesUiModel.GemmaCardInfo info = SmartRepliesUiModel.inspectGemma(ctx);
            float d = ctx.getResources().getDisplayMetrics().density;
            LinearLayout container = new LinearLayout(ctx);
            container.setOrientation(LinearLayout.VERTICAL);
            container.setPadding(Math.round(24 * d), Math.round(14 * d), Math.round(24 * d), Math.round(8 * d));

            for (String[] pair : info.detailRows) {
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(0, Math.round(5 * d), 0, Math.round(5 * d));

                TextView k = new androidx.appcompat.widget.AppCompatTextView(ctx);
                k.setText(pair[0]);
                k.setTextSize(14f);
                k.setTextColor(ContextCompat.getColor(ctx, R.color.oneui_text_secondary));
                LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.44f);
                row.addView(k, klp);

                TextView v = new androidx.appcompat.widget.AppCompatTextView(ctx);
                v.setText(pair[1]);
                v.setTextSize(14f);
                v.setTextColor(ContextCompat.getColor(ctx, R.color.oneui_text_primary));
                v.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
                LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.56f);
                row.addView(v, vlp);

                container.addView(row);
            }

            SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                    .setTitle(R.string.gemma_model_details)
                    .setView(container)
                    .setNeutralButton(R.string.diag_copy_details, (dlg, w) -> {
                        ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("Gemma 4 Details",
                                    SmartRepliesUiModel.formatDetailsClipboard(info)));
                        }
                        SuggestionsSettingsActivity host = host();
                        if (host != null) {
                            OneUiHaptics.play(host, OneUiHaptics.Effect.CONFIRM);
                            host.toast("Model details copied");
                        }
                    })
                    .setPositiveButton("Close", null));
        }

        private void showBackendPicker(Context ctx) {
            final String[] values = {"auto", "cpu", "gpu"};
            final String[] labels = {
                    "Auto (GPU with CPU fallback)",
                    "CPU safe mode",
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
                    .setTitle("Hardware backend")
                    .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                        SuggestionsConfig.setGemmaBackend(ctx, values[which]);
                        SuggestionsSettingsActivity host = host();
                        if (host != null) {
                            OneUiHaptics.play(host, OneUiHaptics.Effect.CONFIRM);
                            host.toast("Hardware backend set to " + labels[which] + ".");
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
            boolean busy = ModelJobs.busy();
            if (importPref != null) importPref.setEnabled(!busy);
            if (backendPref != null) {
                backendPref.setEnabled(!busy);
                backendPref.setSummary(SmartRepliesUiModel.backendShortLabel(SuggestionsConfig.gemmaBackend(ctx)));
            }
            if (unloadPref != null) {
                boolean loaded = GemmaRuntime.isEngineLoaded();
                unloadPref.setEnabled(loaded && !busy);
                unloadPref.setSummary(loaded
                        ? "Loaded on " + GemmaRuntime.activeBackend() + " \u00b7 Tap to free RAM now"
                        : "Engine is currently idle");
            }
            if (removePref != null) {
                boolean hasModel = ModelStore.current(ctx) != null || GemmaRuntime.pickModel(ctx) != null;
                removePref.setEnabled(hasModel && !busy);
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

    private static final class DestructivePref extends Preference {
        DestructivePref(Context ctx) {
            super(ctx);
        }

        @Override
        public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
            super.onBindViewHolder(holder);
            TextView tv = (TextView) holder.findViewById(android.R.id.title);
            if (tv != null) {
                tv.setTextColor(ContextCompat.getColor(getContext(),
                        isEnabled() ? R.color.oneui_error : R.color.oneui_text_secondary));
            }
        }
    }

    /** Custom SESL9 Gemma 4 status card matching One UI 9.5 card hierarchy. */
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
            SmartRepliesUiModel.GemmaCardInfo info = SmartRepliesUiModel.inspectGemma(ctx);

            FrameLayout sparkleHost = (FrameLayout) holder.findViewById(R.id.gemma_sparkle_host);
            if (sparkleHost != null && sparkleHost.getChildCount() == 0) {
                sparkleHost.addView(new OneUiSparkleView(ctx, OneUiSparkleView.Mode.FULL_COLOR));
            }

            TextView titleTv = (TextView) holder.findViewById(R.id.gemma_card_title);
            if (titleTv != null) titleTv.setText(info.displayName);

            TextView badgeTv = (TextView) holder.findViewById(R.id.gemma_card_badge);
            if (badgeTv != null) {
                badgeTv.setText(info.badgeText);
                int fgRes;
                int bgRes;
                switch (info.badgeState) {
                    case PASSED:
                        fgRes = R.color.oneui_success;
                        bgRes = R.color.oneui_success_container;
                        break;
                    case WARNING:
                        fgRes = R.color.oneui_warning;
                        bgRes = R.color.oneui_warning_container;
                        break;
                    case FAILED:
                        fgRes = R.color.oneui_error;
                        bgRes = R.color.oneui_error_container;
                        break;
                    default:
                        fgRes = R.color.oneui_text_secondary;
                        bgRes = R.color.oneui_surface_variant;
                        break;
                }
                badgeTv.setTextColor(ContextCompat.getColor(ctx, fgRes));
                badgeTv.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, bgRes)));
            }

            TextView metaTv = (TextView) holder.findViewById(R.id.gemma_card_meta);
            if (metaTv != null) metaTv.setText(info.sizeLocalityLine);

            TextView engineTv = (TextView) holder.findViewById(R.id.gemma_card_engine);
            if (engineTv != null) engineTv.setText(info.engineStateLine);

            AppCompatButton actionBtn = (AppCompatButton) holder.findViewById(R.id.gemma_card_action_btn);
            if (actionBtn != null) {
                boolean busy = hostRef != null && (hostRef.gemmaTestRunning || hostRef.importActive);
                actionBtn.setText(hostRef != null && hostRef.gemmaTestRunning ? "Testing..." : info.primaryActionLabel);
                actionBtn.setEnabled(!busy && (info.hasUsableModel || GemmaRuntime.pickModel(ctx) == null));
                if (info.hasUsableModel) {
                    SeslDesignHelper.applySecondaryPill(actionBtn);
                } else {
                    SeslDesignHelper.applyPrimaryPill(actionBtn);
                }
                actionBtn.setOnClickListener(v -> {
                    if (hostRef == null) return;
                    OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                    if (info.hasUsableModel) {
                        hostRef.runGemmaBenchmark();
                    } else {
                        hostRef.pickModelFile();
                    }
                });
                AiGlowButtonFrame.wrap(actionBtn, AiGlowButtonFrame.Style.GEMINI);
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
                            + " min left). Instant rules are running while Gemma cools down.");
                    circuitBox.setVisibility(View.VISIBLE);
                    if (resetBtn != null) {
                        SubUiStyle.applyTonalPill(resetBtn);
                        resetBtn.setOnClickListener(v -> {
                            GemmaRuntime.resetCircuitBreaker();
                            if (hostRef != null) {
                                OneUiHaptics.play(v, OneUiHaptics.Effect.CONFIRM);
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
            appsCat.setIconSpaceReserved(false);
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
                empty.setSummary("Grant notification access, then use your phone as normal. Messaging apps appear here automatically.");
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
                SwitchPreferenceCompat sw = InstalledAppIcons.appSwitch(ctx, pkg);
                sw.setTitle(row[0].trim().isEmpty() ? pkg : row[0]);
                sw.setSummary(pkg);
                sw.setPersistent(false);
                sw.setChecked(allow.contains(pkg));
                sw.setOnPreferenceChangeListener((p, newVal) -> {
                    boolean checked = Boolean.TRUE.equals(newVal);
                    Set<String> updated = new HashSet<>(SuggestionsConfig.allowlist(ctx));
                    if (checked) updated.add(pkg);
                    else updated.remove(pkg);
                    if (!SuggestionsConfig.prefs(ctx).edit().putStringSet(SuggestionsConfig.K_ALLOWLIST, updated).commit()) {
                        android.widget.Toast.makeText(ctx, "Could not save this app. Try again.",
                                android.widget.Toast.LENGTH_SHORT).show();
                        return false;
                    }
                    if (getActivity() instanceof SuggestionsSettingsActivity) {
                        OneUiHaptics.play(getActivity(), checked ? OneUiHaptics.Effect.TOGGLE_ON : OneUiHaptics.Effect.TOGGLE_OFF);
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

            PreferenceCategory schedCat = new PreferenceCategory(ctx);
            schedCat.setIconSpaceReserved(false);
            schedCat.setTitle("Quiet hours & battery");
            screen.addPreference(schedCat);

            quietSwitch = new SwitchPreferenceCompat(ctx);
            quietSwitch.setTitle("Quiet hours");
            quietSwitch.setSummary("Pause suggestions during selected times");
            quietSwitch.setPersistent(false);
            quietSwitch.setOnPreferenceChangeListener((p, v) -> {
                boolean on = Boolean.TRUE.equals(v);
                SuggestionsConfig.prefs(ctx).edit().putBoolean(SuggestionsConfig.K_QUIET, on).commit();
                playHaptic(on ? OneUiHaptics.Effect.TOGGLE_ON : OneUiHaptics.Effect.TOGGLE_OFF);
                refresh();
                return true;
            });
            schedCat.addPreference(quietSwitch);

            quietStartPref = new Preference(ctx);
            quietStartPref.setPersistent(false);
            quietStartPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
            quietStartPref.setTitle("Quiet hours start");
            quietStartPref.setOnPreferenceClickListener(p -> {
                pickTime(ctx, SuggestionsConfig.K_QUIET_START, SuggestionsConfig.D_QUIET_START);
                return true;
            });
            schedCat.addPreference(quietStartPref);

            quietEndPref = new Preference(ctx);
            quietEndPref.setPersistent(false);
            quietEndPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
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
                playHaptic(on ? OneUiHaptics.Effect.TOGGLE_ON : OneUiHaptics.Effect.TOGGLE_OFF);
                return true;
            });
            schedCat.addPreference(chargingSwitch);

            PreferenceCategory limitCat = new PreferenceCategory(ctx);
            limitCat.setIconSpaceReserved(false);
            limitCat.setTitle("Rate limiter & retention");
            screen.addPreference(limitCat);

            maxPerHourPref = new Preference(ctx);
            maxPerHourPref.setPersistent(false);
            maxPerHourPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
            maxPerHourPref.setTitle("Maximum suggestions per hour");
            maxPerHourPref.setOnPreferenceClickListener(p -> {
                promptNumber(ctx, "Maximum suggestions per hour", SuggestionsConfig.K_MAX_PER_HOUR,
                        SuggestionsConfig.D_MAX_PER_HOUR, 1, 120);
                return true;
            });
            limitCat.addPreference(maxPerHourPref);

            debouncePref = new Preference(ctx);
            debouncePref.setPersistent(false);
            debouncePref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
            debouncePref.setTitle("Ignore repeats from same app");
            debouncePref.setOnPreferenceClickListener(p -> {
                promptNumber(ctx, "Debounce window (seconds)", SuggestionsConfig.K_DEBOUNCE_SEC,
                        SuggestionsConfig.D_DEBOUNCE_SEC, 0, 3600);
                return true;
            });
            limitCat.addPreference(debouncePref);

            retentionPref = new Preference(ctx);
            retentionPref.setPersistent(false);
            retentionPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
            retentionPref.setTitle("Local log auto-delete");
            retentionPref.setOnPreferenceClickListener(p -> {
                promptRetentionDays(ctx);
                return true;
            });
            limitCat.addPreference(retentionPref);

            PreferenceCategory gatesCat = new PreferenceCategory(ctx);
            gatesCat.setIconSpaceReserved(false);
            gatesCat.setTitle("Built-in safety gates");
            screen.addPreference(gatesCat);

            Preference convGate = new Preference(ctx);
            convGate.setSelectable(false);
            convGate.setTitle("Conversation gate");
            convGate.setSummary("Triggers replies only for messaging chats with free-form reply actions and skips likes, follows and digests.");
            gatesCat.addPreference(convGate);

            Preference calGate = new Preference(ctx);
            calGate.setSelectable(false);
            calGate.setTitle("Calendar & reminder gate");
            calGate.setSummary("Suppresses duplicate calendar, reminder and alarm cards unless coordinating with a person or location.");
            gatesCat.addPreference(calGate);

            Preference rulesGate = new Preference(ctx);
            rulesGate.setSelectable(false);
            rulesGate.setTitle("Instant rules & deduplication");
            rulesGate.setSummary("Extracts OTP codes, parcel tracking, missed calls, UK addresses and reminders locally with duplicate suppression.");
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
                playHaptic(OneUiHaptics.Effect.CONFIRM);
                refresh();
            }, cur / 60, cur % 60, true);
            dlg.show();
            SeslGlassHelper.styleDialog(dlg);
        }

        private void promptNumber(Context ctx, String title, String key, int defVal, int minVal, int maxVal) {
            int cur = SuggestionsConfig.prefs(ctx).getInt(key, defVal);
            EditText input = new androidx.appcompat.widget.AppCompatEditText(ctx);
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
                            playHaptic(OneUiHaptics.Effect.CONFIRM);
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
                        playHaptic(OneUiHaptics.Effect.CONFIRM);
                        d.dismiss();
                        refresh();
                    })
                    .setNegativeButton("Cancel", null));
        }

        private void playHaptic(OneUiHaptics.Effect effect) {
            if (getActivity() != null) {
                OneUiHaptics.play(getActivity(), effect);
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
            actCat.setIconSpaceReserved(false);
            actCat.setTitle("Actions");
            screen.addPreference(actCat);

            Preference testPref = new Preference(ctx);
            testPref.setPersistent(false);
            testPref.setTitle("Post live test suggestion");
            testPref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_send, R.color.oneui_text_primary));
            testPref.setSummary("Adds a sample entry and opens the quick-reply sheet");
            testPref.setOnPreferenceClickListener(p -> {
                if (getActivity() instanceof SuggestionsSettingsActivity) {
                    ((SuggestionsSettingsActivity) getActivity()).sendLiveTestSuggestion(true);
                }
                return true;
            });
            actCat.addPreference(testPref);

            entriesCat = new PreferenceCategory(ctx);
            entriesCat.setIconSpaceReserved(false);
            entriesCat.setTitle("Recent local cards");
            screen.addPreference(entriesCat);

            PreferenceCategory clearCat = new PreferenceCategory(ctx);
            clearCat.setIconSpaceReserved(false);
            clearCat.setTitle("Reset");
            screen.addPreference(clearCat);

            DestructivePref clearPref = new DestructivePref(ctx);
            clearPref.setPersistent(false);
            clearPref.setTitle("Clear local suggestion log");
            clearPref.setIcon(SeslDesignHelper.tintedIcon(ctx, R.drawable.ic_oui_delete_outline, R.color.oneui_error));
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
            clearCat.addPreference(clearPref);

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
                row.setSummary(type + (pkg.isEmpty() ? "" : " \u00b7 " + pkg) + (timeStr.isEmpty() ? "" : " \u00b7 " + timeStr));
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

    // ---------------------------------------------------------------------------------------------
    // Sub-page 5: Opt-in ChatGPT Fallback (Gemma 4 onboard first)
    // ---------------------------------------------------------------------------------------------
    public static final class ChatGptFallbackSubFragment extends PreferenceFragmentCompat
            implements SuggestionsSettingsActivity.StateObserver {

        private final Handler ui = new Handler(Looper.getMainLooper());
        private AutoCloseable oauthHandle;
        private volatile boolean testing = false;
        private volatile boolean signingIn = false;

        private SwitchPreferenceCompat enablePref;
        private SwitchPreferenceCompat gemmaFirstPref;
        private Preference authModePref;
        private Preference modelPref;
        private Preference signInPref;
        private Preference apiKeyPref;
        private Preference testPref;
        private DestructivePref clearPref;

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            Context ctx = requireContext();
            seslSetRoundedCorner(true);
            PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(ctx);
            setPreferenceScreen(screen);

            PreferenceCategory orderCat = new PreferenceCategory(ctx);
            orderCat.setIconSpaceReserved(false);
            orderCat.setTitle("Fallback routing (Gemma 4 first)");
            screen.addPreference(orderCat);

            enablePref = new SwitchPreferenceCompat(ctx);
            enablePref.setPersistent(false);
            enablePref.setTitle("Enable ChatGPT fallback");
            enablePref.setSummary("Off by default. Used only when you opt in and store a session or API key.");
            enablePref.setOnPreferenceChangeListener((p, val) -> {
                boolean checked = Boolean.TRUE.equals(val);
                if (!checked) {
                    ChatGptAuthStore.setFallbackEnabled(ctx, false);
                    refresh();
                    return true;
                }
                if (ChatGptAuthStore.isPrivacyAcknowledged(ctx)) {
                    ChatGptAuthStore.setFallbackEnabled(ctx, true);
                    refresh();
                    return true;
                }
                SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                        .setTitle("Enable optional ChatGPT fallback?")
                        .setMessage("On-device Gemma 4 is always checked first by default.\n\n"
                                + "When Gemma 4 cannot run (not imported, paused, or out of memory), only the specific notification text or note prompt is sent to OpenAI using your ChatGPT session or API key.\n\n"
                                + "OpenAI account limits and privacy terms apply. Credentials are stored encrypted with Android Keystore and are excluded from backups and logs.")
                        .setPositiveButton("I understand", (dlg, w) -> {
                            ChatGptAuthStore.setPrivacyAcknowledged(ctx, true);
                            ChatGptAuthStore.setFallbackEnabled(ctx, true);
                            refresh();
                        })
                        .setNegativeButton("Cancel", (dlg, w) -> refresh()));
                return false;
            });
            orderCat.addPreference(enablePref);

            gemmaFirstPref = new SwitchPreferenceCompat(ctx);
            gemmaFirstPref.setPersistent(false);
            gemmaFirstPref.setTitle("Prefer on-device Gemma 4 first");
            gemmaFirstPref.setSummary("Try local Gemma 4 before falling back to ChatGPT");
            gemmaFirstPref.setOnPreferenceChangeListener((p, val) -> {
                ChatGptAuthStore.setGemmaFirst(ctx, Boolean.TRUE.equals(val));
                refresh();
                return true;
            });
            orderCat.addPreference(gemmaFirstPref);

            PreferenceCategory connCat = new PreferenceCategory(ctx);
            connCat.setIconSpaceReserved(false);
            connCat.setTitle("ChatGPT connection");
            screen.addPreference(connCat);

            authModePref = new Preference(ctx);
            authModePref.setPersistent(false);
            authModePref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
            authModePref.setTitle("Authentication method");
            authModePref.setOnPreferenceClickListener(p -> {
                String cur = ChatGptAuthStore.getAuthMode(ctx);
                final String[] modes = {ChatGptAuthStore.MODE_OAUTH, ChatGptAuthStore.MODE_API_KEY};
                final String[] labels = {"ChatGPT account (Sign in)", "OpenAI API key"};
                int idx = ChatGptAuthStore.MODE_API_KEY.equals(cur) ? 1 : 0;
                SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                        .setTitle("Authentication method")
                        .setSingleChoiceItems(labels, idx, (dlg, which) -> {
                            ChatGptAuthStore.setAuthMode(ctx, modes[which]);
                            dlg.dismiss();
                            refresh();
                        })
                        .setNegativeButton("Cancel", null));
                return true;
            });
            connCat.addPreference(authModePref);

            signInPref = new Preference(ctx);
            signInPref.setPersistent(false);
            signInPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
            signInPref.setTitle("Sign in with ChatGPT account");
            signInPref.setOnPreferenceClickListener(p -> {
                startBrowserOAuth(ctx);
                return true;
            });
            connCat.addPreference(signInPref);

            apiKeyPref = new Preference(ctx);
            apiKeyPref.setPersistent(false);
            apiKeyPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
            apiKeyPref.setTitle("OpenAI API key (optional)");
            apiKeyPref.setOnPreferenceClickListener(p -> {
                showApiKeyDialog(ctx);
                return true;
            });
            connCat.addPreference(apiKeyPref);

            modelPref = new Preference(ctx);
            modelPref.setPersistent(false);
            modelPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
            modelPref.setTitle("ChatGPT model");
            modelPref.setOnPreferenceClickListener(p -> {
                showModelPicker(ctx);
                return true;
            });
            connCat.addPreference(modelPref);

            testPref = new Preference(ctx);
            testPref.setPersistent(false);
            testPref.setTitle("Test ChatGPT connection");
            testPref.setOnPreferenceClickListener(p -> {
                runTestConnection(ctx);
                return true;
            });
            connCat.addPreference(testPref);

            clearPref = new DestructivePref(ctx);
            clearPref.setPersistent(false);
            clearPref.setTitle("Sign out / clear credentials");
            clearPref.setSummary("Deletes saved ChatGPT tokens and API keys from Android Keystore storage");
            clearPref.setOnPreferenceClickListener(p -> {
                ChatGptAuthStore.clearCredentials(ctx);
                ChatGptAuthStore.setFallbackEnabled(ctx, false);
                showToast(ctx, "ChatGPT credentials cleared.");
                refresh();
                return true;
            });
            connCat.addPreference(clearPref);

            Preference caption = new Preference(ctx);
            caption.setLayoutResource(R.layout.sesl_preference_caption);
            caption.setSelectable(false);
            caption.setTitle("Credentials live in app-private Android Keystore AES-256-GCM storage and are never included in backups or logs.");
            screen.addPreference(caption);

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
        public void onDestroyView() {
            cancelOAuth();
            super.onDestroyView();
        }

        @Override
        public void onHostStateChanged() {
            refresh();
        }

        private void cancelOAuth() {
            if (oauthHandle != null) {
                try { oauthHandle.close(); } catch (Throwable ignored) {}
                oauthHandle = null;
            }
            signingIn = false;
        }

        private void startBrowserOAuth(Context ctx) {
            cancelOAuth();
            signingIn = true;
            refresh();
            final Context appCtx = ctx.getApplicationContext();
            oauthHandle = ChatGptOAuthHelper.startSignInSession(appCtx, new ChatGptOAuthHelper.SignInCallback() {
                @Override
                public void onAuthorizeUrlReady(final String url) {
                    ui.post(() -> {
                        if (!isAdded()) return;
                        try {
                            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(i);
                            showToast(ctx, "Finish signing in with ChatGPT in your browser...");
                        } catch (Throwable t) {
                            cancelOAuth();
                            showToast(ctx, "No browser available to open ChatGPT sign-in.");
                            refresh();
                        }
                    });
                }

                @Override
                public void onCompleted(final boolean ok, final String message) {
                    ui.post(() -> {
                        signingIn = false;
                        oauthHandle = null;
                        if (!isAdded()) return;
                        showToast(ctx, message);
                        refresh();
                    });
                }
            });
        }

        private void showApiKeyDialog(Context ctx) {
            float d = ctx.getResources().getDisplayMetrics().density;
            LinearLayout wrap = new LinearLayout(ctx);
            wrap.setOrientation(LinearLayout.VERTICAL);
            wrap.setPadding(Math.round(24 * d), Math.round(12 * d), Math.round(24 * d), Math.round(4 * d));

            final EditText input = new androidx.appcompat.widget.AppCompatEditText(ctx);
            input.setHint("Paste or type OpenAI API key (sk-...)");
            input.setSingleLine(true);
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            wrap.addView(input);

            CheckBox show = new androidx.appcompat.widget.AppCompatCheckBox(ctx);
            show.setText("Show key");
            show.setOnCheckedChangeListener((b, visible) -> {
                int pos = input.getSelectionEnd();
                input.setInputType(InputType.TYPE_CLASS_TEXT | (visible
                        ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                        : InputType.TYPE_TEXT_VARIATION_PASSWORD));
                if (pos >= 0) input.setSelection(Math.min(pos, input.getText().length()));
            });
            wrap.addView(show);

            SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                    .setTitle("OpenAI API key")
                    .setView(wrap)
                    .setPositiveButton("Save", (dlg, w) -> {
                        String raw = input.getText().toString().trim();
                        if (raw.isEmpty()) {
                            showToast(ctx, "Enter an API key first.");
                            return;
                        }
                        if (ChatGptAuthStore.saveApiKey(ctx, raw)) {
                            showToast(ctx, "Saved encrypted OpenAI API key.");
                        } else {
                            showToast(ctx, "Could not encrypt key in Android Keystore.");
                        }
                        refresh();
                    })
                    .setNegativeButton("Cancel", null));
        }

        private void showModelPicker(Context ctx) {
            List<String> presets = new ArrayList<>(ChatGptAuthStore.MODEL_PRESETS);
            presets.add("Custom model ID...");
            final String[] items = presets.toArray(new String[0]);
            String cur = ChatGptAuthStore.getModel(ctx);
            int idx = ChatGptAuthStore.MODEL_PRESETS.indexOf(cur);
            SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                    .setTitle("ChatGPT model")
                    .setSingleChoiceItems(items, idx, (dlg, which) -> {
                        dlg.dismiss();
                        if (which < ChatGptAuthStore.MODEL_PRESETS.size()) {
                            ChatGptAuthStore.setModel(ctx, ChatGptAuthStore.MODEL_PRESETS.get(which));
                            refresh();
                        } else {
                            EditText et = new androidx.appcompat.widget.AppCompatEditText(ctx);
                            et.setSingleLine(true);
                            et.setText(cur);
                            SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                                    .setTitle("Custom ChatGPT model ID")
                                    .setView(et)
                                    .setPositiveButton("Save", (d2, w2) -> {
                                        ChatGptAuthStore.setModel(ctx, et.getText().toString());
                                        refresh();
                                    })
                                    .setNegativeButton("Cancel", null));
                        }
                    })
                    .setNegativeButton("Cancel", null));
        }

        private void runTestConnection(Context ctx) {
            if (testing) return;
            testing = true;
            refresh();
            final Context appCtx = ctx.getApplicationContext();
            Thread t = new Thread(() -> {
                final ChatGptFallbackClient.Result res = ChatGptFallbackClient.testConnection(appCtx);
                ui.post(() -> {
                    testing = false;
                    if (!isAdded()) return;
                    SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                            .setTitle(res.ok ? "ChatGPT connected" : "ChatGPT connection check")
                            .setMessage(res.message)
                            .setPositiveButton("OK", null));
                    refresh();
                });
            }, "chatgpt-test");
            t.setDaemon(true);
            t.start();
        }

        private void refresh() {
            if (!isAdded()) return;
            Context ctx = requireContext();
            boolean enabled = ChatGptAuthStore.isFallbackEnabled(ctx);
            boolean gemmaFirst = ChatGptAuthStore.isGemmaFirst(ctx);
            String mode = ChatGptAuthStore.getAuthMode(ctx);
            String model = ChatGptAuthStore.getModel(ctx);
            boolean hasCred = ChatGptAuthStore.hasUsableCredential(ctx);

            if (enablePref != null) {
                enablePref.setChecked(enabled);
                enablePref.setSummary(enabled
                        ? AiRouter.activeRouteSummary(ctx)
                        : "Off by default. Used only when Gemma 4 cannot run and you opt in.");
            }
            if (gemmaFirstPref != null) gemmaFirstPref.setChecked(gemmaFirst);
            if (authModePref != null) {
                authModePref.setSummary(ChatGptAuthStore.MODE_API_KEY.equals(mode)
                        ? "OpenAI API key" : "ChatGPT account (Sign in)");
            }
            if (signInPref != null) {
                signInPref.setEnabled(!signingIn);
                signInPref.setSummary(signingIn
                        ? "Waiting for browser callback..."
                        : (ChatGptAuthStore.hasOAuthSession(ctx)
                                ? ChatGptAuthStore.activeCredentialLabel(ctx) + " \u00b7 Tap to re-sign in"
                                : "Opens chatgpt.com / auth.openai.com in your browser"));
            }
            if (apiKeyPref != null) {
                apiKeyPref.setSummary(ChatGptAuthStore.hasApiKey(ctx)
                        ? "Saved (•••" + ChatGptAuthStore.getApiKeyLast4(ctx) + ") \u00b7 Tap to replace"
                        : "Not set");
            }
            if (modelPref != null) modelPref.setSummary(model);
            if (testPref != null) {
                testPref.setEnabled(!testing && hasCred);
                String st = ChatGptAuthStore.getLastStatus(ctx);
                testPref.setSummary(testing ? "Checking connection..." : (st.isEmpty() ? "Checks token/key without sending chat text" : st));
            }
            if (clearPref != null) clearPref.setEnabled(hasCred);
        }

        private void showToast(Context ctx, String msg) {
            if (getActivity() instanceof SuggestionsSettingsActivity) {
                ((SuggestionsSettingsActivity) getActivity()).toast(msg);
            } else {
                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Sub-page: Opt-in Gemini API fallback (user-supplied key only)
    // ---------------------------------------------------------------------------------------------
    public static final class GeminiFallbackSubFragment extends PreferenceFragmentCompat
            implements SuggestionsSettingsActivity.StateObserver {

        private final Handler ui = new Handler(Looper.getMainLooper());
        private volatile boolean testing = false;
        private SwitchPreferenceCompat enablePref;
        private Preference apiKeyPref;
        private Preference modelPref;
        private Preference testPref;
        private GlowActionButtonPreference heroCtaPref;
        private DestructivePref clearPref;

        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            Context ctx = requireContext();
            seslSetRoundedCorner(true);
            PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(ctx);
            setPreferenceScreen(screen);

            PreferenceCategory orderCat = new PreferenceCategory(ctx);
            orderCat.setIconSpaceReserved(false);
            orderCat.setTitle("Fallback routing (Gemma 4 first)");
            screen.addPreference(orderCat);

            enablePref = new SwitchPreferenceCompat(ctx);
            enablePref.setPersistent(false);
            enablePref.setTitle("Enable Gemini fallback");
            enablePref.setSummary("Off by default. Uses only a Gemini API key you type on this phone.");
            enablePref.setOnPreferenceChangeListener((p, val) -> {
                boolean checked = Boolean.TRUE.equals(val);
                if (!checked) {
                    GeminiAuthStore.setFallbackEnabled(ctx, false);
                    refresh();
                    return true;
                }
                if (GeminiAuthStore.isPrivacyAcknowledged(ctx)) {
                    GeminiAuthStore.setFallbackEnabled(ctx, true);
                    refresh();
                    return true;
                }
                SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                        .setTitle("Enable optional Gemini fallback?")
                        .setMessage("On-device Gemma 4 is checked first by default.\n\n"
                                + "When Gemma 4 cannot run, only the specific notification text or note prompt is sent to Google using the Gemini API key you type here.\n\n"
                                + "Google account limits and privacy terms apply. The key is stored encrypted with Android Keystore and is excluded from backups and logs. OneUi Pro never ships a key.")
                        .setPositiveButton("I understand", (dlg, w) -> {
                            GeminiAuthStore.setPrivacyAcknowledged(ctx, true);
                            GeminiAuthStore.setFallbackEnabled(ctx, true);
                            refresh();
                        })
                        .setNegativeButton("Cancel", (dlg, w) -> refresh()));
                return false;
            });
            orderCat.addPreference(enablePref);

            PreferenceCategory connCat = new PreferenceCategory(ctx);
            connCat.setIconSpaceReserved(false);
            connCat.setTitle("Gemini connection");
            screen.addPreference(connCat);

            apiKeyPref = new Preference(ctx);
            apiKeyPref.setPersistent(false);
            apiKeyPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
            apiKeyPref.setTitle("Gemini API key");
            apiKeyPref.setOnPreferenceClickListener(p -> {
                showApiKeyDialog(ctx);
                return true;
            });
            connCat.addPreference(apiKeyPref);

            modelPref = new Preference(ctx);
            modelPref.setPersistent(false);
            modelPref.setWidgetLayoutResource(R.layout.pref_widget_chevron);
            modelPref.setTitle("Gemini model");
            modelPref.setOnPreferenceClickListener(p -> {
                showModelPicker(ctx);
                return true;
            });
            connCat.addPreference(modelPref);

            testPref = new Preference(ctx);
            testPref.setPersistent(false);
            testPref.setTitle("Test Gemini connection");
            testPref.setOnPreferenceClickListener(p -> {
                runTestConnection(ctx);
                return true;
            });
            connCat.addPreference(testPref);

            heroCtaPref = new GlowActionButtonPreference(
                    ctx,
                    AiGlowButtonFrame.Style.GEMINI,
                    "Save Gemini API key",
                    null,
                    true,
                    () -> showApiKeyDialog(ctx));
            connCat.addPreference(heroCtaPref);

            clearPref = new DestructivePref(ctx);
            clearPref.setPersistent(false);
            clearPref.setTitle("Clear Gemini key");
            clearPref.setSummary("Deletes the saved Gemini API key from Android Keystore storage");
            clearPref.setOnPreferenceClickListener(p -> {
                GeminiAuthStore.clearCredentials(ctx);
                GeminiAuthStore.setFallbackEnabled(ctx, false);
                showToast(ctx, "Gemini key cleared.");
                refresh();
                return true;
            });
            connCat.addPreference(clearPref);

            Preference caption = new Preference(ctx);
            caption.setLayoutResource(R.layout.sesl_preference_caption);
            caption.setSelectable(false);
            caption.setTitle("The key lives in app-private Android Keystore AES-256-GCM storage and is never included in backups or logs. If no key is saved, Gemini requests fail with a clear message.");
            screen.addPreference(caption);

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

        private void showApiKeyDialog(Context ctx) {
            float d = ctx.getResources().getDisplayMetrics().density;
            LinearLayout wrap = new LinearLayout(ctx);
            wrap.setOrientation(LinearLayout.VERTICAL);
            wrap.setPadding(Math.round(24 * d), Math.round(12 * d), Math.round(24 * d), Math.round(4 * d));

            final EditText input = new androidx.appcompat.widget.AppCompatEditText(ctx);
            input.setHint("Paste or type your Gemini API key");
            input.setSingleLine(true);
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            wrap.addView(input);

            CheckBox show = new androidx.appcompat.widget.AppCompatCheckBox(ctx);
            show.setText("Show key");
            show.setOnCheckedChangeListener((b, visible) -> {
                int pos = input.getSelectionEnd();
                input.setInputType(InputType.TYPE_CLASS_TEXT | (visible
                        ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                        : InputType.TYPE_TEXT_VARIATION_PASSWORD));
                if (pos >= 0) input.setSelection(Math.min(pos, input.getText().length()));
            });
            wrap.addView(show);

            SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                    .setTitle("Gemini API key")
                    .setView(wrap)
                    .setPositiveButton("Save", (dlg, w) -> {
                        String raw = input.getText().toString().trim();
                        if (raw.isEmpty()) {
                            showToast(ctx, "Enter an API key first.");
                            return;
                        }
                        if (GeminiAuthStore.saveApiKey(ctx, raw)) {
                            showToast(ctx, "Saved encrypted Gemini API key.");
                        } else {
                            showToast(ctx, "Could not encrypt key in Android Keystore.");
                        }
                        refresh();
                    })
                    .setNegativeButton("Cancel", null));
        }

        private void showModelPicker(Context ctx) {
            List<String> presets = new ArrayList<>(GeminiAuthStore.MODEL_PRESETS);
            presets.add("Custom model ID...");
            final String[] items = presets.toArray(new String[0]);
            String cur = GeminiAuthStore.getModel(ctx);
            int idx = GeminiAuthStore.MODEL_PRESETS.indexOf(cur);
            SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                    .setTitle("Gemini model")
                    .setSingleChoiceItems(items, idx, (dlg, which) -> {
                        dlg.dismiss();
                        if (which < GeminiAuthStore.MODEL_PRESETS.size()) {
                            GeminiAuthStore.setModel(ctx, GeminiAuthStore.MODEL_PRESETS.get(which));
                            refresh();
                        } else {
                            EditText et = new androidx.appcompat.widget.AppCompatEditText(ctx);
                            et.setSingleLine(true);
                            et.setText(cur);
                            SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                                    .setTitle("Custom Gemini model ID")
                                    .setView(et)
                                    .setPositiveButton("Save", (d2, w2) -> {
                                        GeminiAuthStore.setModel(ctx, et.getText().toString());
                                        refresh();
                                    })
                                    .setNegativeButton("Cancel", null));
                        }
                    })
                    .setNegativeButton("Cancel", null));
        }

        private void runTestConnection(Context ctx) {
            if (testing) return;
            testing = true;
            refresh();
            final Context appCtx = ctx.getApplicationContext();
            Thread t = new Thread(() -> {
                final GeminiFallbackClient.Result res = GeminiFallbackClient.testConnection(appCtx);
                ui.post(() -> {
                    testing = false;
                    if (!isAdded()) return;
                    SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                            .setTitle(res.ok ? "Gemini connected" : "Gemini connection check")
                            .setMessage(res.message)
                            .setPositiveButton("OK", null));
                    refresh();
                });
            }, "gemini-test");
            t.setDaemon(true);
            t.start();
        }

        private void refresh() {
            if (!isAdded()) return;
            Context ctx = requireContext();
            boolean enabled = GeminiAuthStore.isFallbackEnabled(ctx);
            String model = GeminiAuthStore.getModel(ctx);
            boolean hasKey = GeminiAuthStore.hasApiKey(ctx);

            if (enablePref != null) {
                enablePref.setChecked(enabled);
                enablePref.setSummary(enabled
                        ? (hasKey ? AiRouter.activeRouteSummary(ctx)
                        : GeminiFallbackClient.missingKeyMessage())
                        : "Off by default. Used only when you opt in and save a key.");
            }
            if (apiKeyPref != null) {
                apiKeyPref.setSummary(hasKey
                        ? "Saved (•••" + GeminiAuthStore.getApiKeyLast4(ctx) + ") \u00b7 Tap to replace"
                        : "Not set");
            }
            if (modelPref != null) modelPref.setSummary(model);
            if (testPref != null) {
                testPref.setEnabled(!testing && hasKey);
                String st = GeminiAuthStore.getLastStatus(ctx);
                testPref.setSummary(testing ? "Checking connection..."
                        : (st.isEmpty() ? "Checks the key without sending chat text" : st));
            }
            if (heroCtaPref != null) {
                if (hasKey) {
                    String st = GeminiAuthStore.getLastStatus(ctx);
                    heroCtaPref.updateButton(
                            testing ? "Testing Gemini connection..." : "Test Gemini connection",
                            st.isEmpty() ? "Verifies your saved Gemini API key" : st,
                            !testing,
                            () -> runTestConnection(ctx));
                } else {
                    heroCtaPref.updateButton(
                            "Save Gemini API key",
                            "Stored encrypted in Android Keystore (never leaves this phone)",
                            true,
                            () -> showApiKeyDialog(ctx));
                }
            }
            if (clearPref != null) clearPref.setEnabled(hasKey);
        }

        private void showToast(Context ctx, String msg) {
            if (getActivity() instanceof SuggestionsSettingsActivity) {
                ((SuggestionsSettingsActivity) getActivity()).toast(msg);
            } else {
                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
            }
        }
    }
}
