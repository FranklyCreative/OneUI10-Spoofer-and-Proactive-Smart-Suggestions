package uk.localresearch.oneuimodule2;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.ContextCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Dedicated Full-edition SESL9 configuration screen for My Collections AI.
 *
 * Navigation: Galaxy AI -> AI connections -> My Collections AI.
 * Hosts a dedicated "AI bridge" SeslSwitchBar via SettingsHost.SubPageSwitchController,
 * Android Keystore-backed per-provider credentials, genuine minimal synthetic HTTPS connectivity
 * checks, standalone Memory AI module conflict detection, and honest disclosure of external
 * provider data handling and the current SpoofHooks live-interception boundary.
 */
public final class MyCollectionsAiFragment extends BaseSeslPrefsFragment
        implements SettingsHost.SubPageSwitchController {

    static final String PKG_MY_COLLECTION = "com.samsung.android.app.memory";
    static final String PKG_MEMORY_AI_MODULE = "com.tjg.memorygemini";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile boolean testingConnection = false;
    private volatile String lastHttpDetail = "";
    private AutoCloseable activeOAuthHandle;
    private CollectionsAiClient.ConflictState conflictState = CollectionsAiClient.ConflictState.NONE;

    @Override
    public void onDestroyView() {
        if (activeOAuthHandle != null) {
            try { activeOAuthHandle.close(); } catch (Throwable ignored) {}
            activeOAuthHandle = null;
        }
        super.onDestroyView();
    }

    @Override
    public int getSwitchOnTextRes() {
        return R.string.switchbar_ai_bridge_on;
    }

    @Override
    public int getSwitchOffTextRes() {
        return R.string.switchbar_ai_bridge_off;
    }

    @Override
    public boolean isSubPageSwitchChecked() {
        Context ctx = getContext();
        return ctx != null && CollectionsKeyStore.isBridgeEnabled(ctx);
    }

    @Override
    public void onSubPageSwitchChanged(boolean checked) {
        Context ctx = getContext();
        SettingsHost h = host();
        if (ctx == null || h == null) return;

        if (!checked) {
            CollectionsKeyStore.setBridgeEnabled(ctx, false);
            reloadScreen();
            h.refreshHeaderAndChrome();
            return;
        }

        // Prevent conflicting activation when another module is confirmed active with overlapping hooks.
        refreshConflictState(h);
        if (conflictState == CollectionsAiClient.ConflictState.CONFIRMED_ACTIVE) {
            CollectionsKeyStore.setBridgeEnabled(ctx, false);
            h.refreshHeaderAndChrome();
            showConfirmedConflictDialog(ctx, h);
            return;
        }

        // Require explicit privacy & integration boundary acknowledgement before enabling.
        CollectionsKeyStore.setBridgeEnabled(ctx, false);
        h.refreshHeaderAndChrome();
        showEnableDisclosureDialog(ctx, h);
    }

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        final SettingsHost h = host();
        if (h == null) return;
        final Context ctx = requireContext();
        refreshConflictState(h);

        final String provider = CollectionsKeyStore.getActiveProvider(ctx);
        final String providerLabel = CollectionsKeyStore.providerDisplayName(provider);
        final boolean isCustom = CollectionsKeyStore.PROVIDER_CUSTOM.equals(provider);
        final String model = CollectionsKeyStore.getModel(ctx, provider);
        final String customEndpoint = CollectionsKeyStore.getCustomEndpoint(ctx);
        final boolean hasKey = CollectionsKeyStore.hasApiKey(ctx, provider);
        final boolean bridgeOn = CollectionsKeyStore.isBridgeEnabled(ctx);

        // Conflict detection warning banner when standalone Memory AI module is detected
        if (conflictState != CollectionsAiClient.ConflictState.NONE) {
            PreferenceCategory conflictCat = addCategory(screen, null);
            String title;
            String body;
            if (conflictState == CollectionsAiClient.ConflictState.CONFIRMED_ACTIVE) {
                title = "Conflicting module active";
                body = "Another standalone My Collections AI module (" + PKG_MEMORY_AI_MODULE
                        + ") is active with overlapping hooks. Disable it in Vector before enabling AI bridge here.";
            } else if (conflictState == CollectionsAiClient.ConflictState.INSTALLED_ONLY) {
                title = "Standalone module installed";
                body = "Another My Collections AI module (" + PKG_MEMORY_AI_MODULE
                        + ") is installed on this phone. Make sure both modules are not enabled for My Collection at the same time.";
            } else {
                title = "Possible module conflict";
                body = "A standalone My Collections AI module (" + PKG_MEMORY_AI_MODULE
                        + ") is installed. Features Unlocker cannot automatically verify whether it is active in Vector, so check Vector before enabling both.";
            }
            addNoticeCardPref(conflictCat,
                    R.drawable.ic_oui_error,
                    R.color.oneui_warning_container,
                    R.color.oneui_warning,
                    title,
                    body,
                    "Open Vector",
                    h::openXposedManager,
                    "Check again",
                    () -> {
                        refreshConflictState(h);
                        reloadScreen();
                        h.showToast(conflictState == CollectionsAiClient.ConflictState.NONE
                                ? "No conflicting module detected."
                                : "Standalone module still installed. Verify status in Vector.");
                    });
        }

        // CARD 1 — INTRODUCTION
        PreferenceCategory introCat = addCategory(screen, null);
        addNoticeCardPref(introCat,
                R.drawable.ic_oui_star_outline,
                R.color.oneui_surface,
                R.color.oneui_text_primary,
                getString(R.string.collections_intro_title),
                getString(R.string.collections_intro_body),
                null, null, null, null);
        addNavigationPref(introCat,
                R.drawable.ic_oui_security_outline,
                getString(R.string.collections_intro_privacy),
                "External provider processing, billing and current hook status",
                null,
                () -> showPrivacyAndBoundaryDialog(ctx));

        // CARD 2 — CONNECTION
        PreferenceCategory connCat = addCategory(screen, getString(R.string.collections_cat_connection));

        addNavigationPref(connCat,
                R.drawable.ic_oui_settings_outline,
                getString(R.string.collections_provider),
                providerLabel,
                null,
                () -> showProviderPicker(ctx, h, provider));

        if (!isCustom) {
            addNavigationPref(connCat,
                    R.drawable.ic_oui_labs_outline,
                    getString(R.string.collections_model),
                    model.isEmpty() ? "Select model" : model,
                    null,
                    () -> showPresetModelPicker(ctx, h, provider, model));
        } else {
            addNavigationPref(connCat,
                    R.drawable.ic_oui_info_outline,
                    getString(R.string.collections_custom_endpoint),
                    customEndpoint.isEmpty() ? "Enter HTTPS base URL" : customEndpoint,
                    null,
                    () -> showCustomEndpointDialog(ctx, h, customEndpoint));
            addNavigationPref(connCat,
                    R.drawable.ic_oui_labs_outline,
                    getString(R.string.collections_custom_model),
                    model.isEmpty() ? "Enter model ID" : model,
                    null,
                    () -> showCustomModelDialog(ctx, h, model));
        }

        final boolean isOAuthProvider = CollectionsKeyStore.PROVIDER_CHATGPT_OAUTH.equals(provider);
        addNavigationPref(connCat,
                R.drawable.ic_oui_security_outline,
                isOAuthProvider ? "ChatGPT account" : getString(R.string.collections_api_key),
                CollectionsKeyStore.getMaskedKeySummary(ctx, provider),
                null,
                () -> {
                    if (isOAuthProvider) {
                        showChatGptAccountDialog(ctx, h, hasKey);
                    } else {
                        showApiKeyDialog(ctx, h, provider, providerLabel, hasKey);
                    }
                });

        if (!isCustom && !isOAuthProvider) {
            Preference send = addActionPref(connCat, R.drawable.ic_oui_labs_outline, "Generate text",
                    hasKey && !model.isEmpty() ? "Type a prompt for " + providerLabel + " · " + model
                            : "Choose a model and add a key to generate text.", null,
                    () -> promptForText(ctx, h, provider, model, providerLabel));
            send.setEnabled(hasKey && !model.isEmpty() && !testingConnection);
        }
        PreferenceCategory accounts = addCategory(screen, "Provider accounts");
        addNavigationPref(accounts, 0, "Open ChatGPT", "Sign in on chatgpt.com · API access is separate",
                null, () -> h.openUrl("https://chatgpt.com/auth/login"));
        addNavigationPref(accounts, 0, "Open Claude", "Sign in on claude.ai · API access is separate",
                null, () -> h.openUrl("https://claude.ai/login"));

        // Connection test trigger & inline live state
        CollectionsAiClient.TestState testState = testingConnection
                ? CollectionsAiClient.TestState.CONNECTING
                : CollectionsKeyStore.resolveStoredState(ctx, provider);

        Preference testAction = addActionPref(connCat,
                R.drawable.ic_oui_sync,
                getString(R.string.collections_test_connection),
                testingConnection
                        ? "Sending minimal model metadata check..."
                        : "Runs a minimal synthetic check without collection data. Provider API limits or charges may apply.",
                null,
                () -> runConnectionTest(ctx, h));
        testAction.setEnabled(!testingConnection && hasKey);

        addDiagnosticPref(connCat,
                toDiagState(testState),
                stateTitle(ctx, testState),
                stateDetail(ctx, provider, testState),
                stateBadge(testState),
                () -> showConnectionDetailsDialog(ctx, h));

        // CARD 3 — FEATURES
        PreferenceCategory featCat = addCategory(screen, getString(R.string.collections_cat_features));

        addSwitchPref(featCat,
                R.drawable.ic_oui_list,
                getString(R.string.collections_feat_extract),
                "Pull structured items, links and dates from saved entries",
                CollectionsKeyStore.getFeatureExtract(ctx),
                true,
                checked -> CollectionsKeyStore.setFeatureExtract(ctx, checked));

        addSwitchPref(featCat,
                R.drawable.ic_oui_star_outline,
                getString(R.string.collections_feat_insights),
                "Summarise and group themes across your saved items",
                CollectionsKeyStore.getFeatureInsights(ctx),
                true,
                checked -> CollectionsKeyStore.setFeatureInsights(ctx, checked));

        addSwitchPref(featCat,
                R.drawable.ic_oui_search,
                getString(R.string.collections_feat_ask),
                "Answer questions grounded in saved collection entries",
                CollectionsKeyStore.getFeatureAsk(ctx),
                true,
                checked -> CollectionsKeyStore.setFeatureAsk(ctx, checked));

        addSwitchPref(featCat,
                R.drawable.ic_oui_apps_outline,
                getString(R.string.collections_feat_auto),
                "Off by default. Automatically categorises new saves using your chosen provider",
                CollectionsKeyStore.getFeatureAutoCollections(ctx),
                true,
                checked -> CollectionsKeyStore.setFeatureAutoCollections(ctx, checked));

        // Honest disclosure & integration boundary footer
        Preference boundaryNote = new Preference(ctx);
        boundaryNote.setLayoutResource(R.layout.sesl_preference_caption);
        boundaryNote.setSelectable(false);
        boundaryNote.setTitle(bridgeOn
                ? "External processing notice: selected content is governed by " + providerLabel
                  + "'s privacy policy and billing, separate from local Gemma 4. Integration note: encrypted credentials and connectivity tests are active now; live hook routing inside Samsung My Collection is not yet wired in this build."
                : "Unlike local Gemma 4 Smart Replies, My Collections AI uses an external API provider you choose. Integration note: credentials are encrypted in Android Keystore and connectivity checks are live, while live hook interception inside Samsung My Collection is staged for a future module hook update.");
        screen.addPreference(boundaryNote);

        // CARD 4 — ADVANCED
        PreferenceCategory advCat = addCategory(screen, getString(R.string.collections_cat_advanced));

        addNavigationPref(advCat,
                R.drawable.ic_oui_info_outline,
                getString(R.string.collections_adv_details),
                "Provider, model, Keystore encryption and integration status",
                null,
                () -> showConnectionDetailsDialog(ctx, h));

        addNavigationPref(advCat,
                R.drawable.ic_oui_checkbox_checked_outline,
                getString(R.string.collections_adv_compat),
                "My Collection app, module overlap and Keystore check",
                null,
                () -> showCompatibilityDialog(ctx, h));

        int savedCount = CollectionsKeyStore.countSavedCredentials(ctx);
        Preference removeKeys = addDestructivePref(advCat,
                R.drawable.ic_oui_delete_outline,
                getString(R.string.collections_adv_remove_keys),
                savedCount > 0
                        ? "Removes " + savedCount + " saved API key" + (savedCount == 1 ? "" : "s") + " from Android Keystore storage"
                        : "No saved API keys stored on this device",
                () -> confirmRemoveAllKeys(ctx, h));
        removeKeys.setEnabled(savedCount > 0);
    }

    private void refreshConflictState(SettingsHost h) {
        String modVer = h.pkgVersion(PKG_MEMORY_AI_MODULE);
        boolean installed = modVer != null && !modVer.isEmpty();
        // Unprivileged app cannot inspect whether another module is enabled inside Vector/LSPosed.
        conflictState = CollectionsAiClient.resolveConflictState(installed, null);
    }

    private void showProviderPicker(Context ctx, SettingsHost h, String current) {
        final String[] ids = CollectionsKeyStore.ALL_PROVIDERS;
        final String[] labels = {
                "Gemini",
                "ChatGPT account (Sign in)",
                "OpenAI",
                "Claude",
                "Custom OpenAI-compatible provider"
        };
        int checked = 0;
        for (int i = 0; i < ids.length; i++) {
            if (ids[i].equals(current)) {
                checked = i;
                break;
            }
        }
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                .setTitle(R.string.collections_provider)
                .setSingleChoiceItems(labels, checked, (dlg, which) -> {
                    CollectionsKeyStore.setActiveProvider(ctx, ids[which]);
                    lastHttpDetail = "";
                    OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.CONFIRM);
                    dlg.dismiss();
                    reloadScreen();
                    h.refreshHeaderAndChrome();
                })
                .setNegativeButton("Cancel", null));
    }

    private void showPresetModelPicker(Context ctx, SettingsHost h, String provider, String currentModel) {
        List<String> presets = CollectionsKeyStore.presetModelsFor(provider);
        List<String> labelsList = new ArrayList<>(presets);
        labelsList.add("Custom model ID...");
        final String[] labels = labelsList.toArray(new String[0]);
        int checked = -1;
        for (int i = 0; i < presets.size(); i++) {
            if (presets.get(i).equals(currentModel)) {
                checked = i;
                break;
            }
        }
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                .setTitle(R.string.collections_model)
                .setSingleChoiceItems(labels, checked, (dlg, which) -> {
                    dlg.dismiss();
                    if (which < presets.size()) {
                        CollectionsKeyStore.setModel(ctx, provider, presets.get(which));
                        lastHttpDetail = "";
                        OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.CONFIRM);
                        reloadScreen();
                    } else {
                        showCustomModelDialog(ctx, h, currentModel);
                    }
                })
                .setNegativeButton("Cancel", null));
    }

    private void showCustomModelDialog(Context ctx, SettingsHost h, String currentModel) {
        final String provider = CollectionsKeyStore.getActiveProvider(ctx);
        float d = ctx.getResources().getDisplayMetrics().density;
        EditText input = new androidx.appcompat.widget.AppCompatEditText(ctx);
        input.setHint("e.g. gpt-4.1-mini or gemini-2.5-flash");
        input.setSingleLine(true);
        input.setText(currentModel);
        input.setSelection(input.getText().length());

        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(Math.round(24 * d), Math.round(12 * d), Math.round(24 * d), 0);
        wrap.addView(input);

        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                .setTitle(R.string.collections_custom_model)
                .setView(wrap)
                .setPositiveButton("Save", (dlg, w) -> {
                    String val = input.getText().toString().trim();
                    CollectionsKeyStore.setModel(ctx, provider, val);
                    lastHttpDetail = "";
                    OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.CONFIRM);
                    reloadScreen();
                })
                .setNegativeButton("Cancel", null));
    }

    private void showCustomEndpointDialog(Context ctx, SettingsHost h, String currentUrl) {
        float d = ctx.getResources().getDisplayMetrics().density;
        EditText input = new androidx.appcompat.widget.AppCompatEditText(ctx);
        input.setHint("https://api.example.com/v1");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setSingleLine(true);
        input.setText(currentUrl);
        input.setSelection(input.getText().length());

        TextView helper = new androidx.appcompat.widget.AppCompatTextView(ctx);
        helper.setText("Must use HTTPS. Credentials saved for Custom stay isolated from Gemini, OpenAI and Claude.");
        helper.setTextSize(13f);
        helper.setTextColor(ContextCompat.getColor(ctx, R.color.oneui_text_secondary));
        helper.setPadding(0, Math.round(8 * d), 0, 0);

        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(Math.round(24 * d), Math.round(12 * d), Math.round(24 * d), 0);
        wrap.addView(input);
        wrap.addView(helper);

        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                .setTitle(R.string.collections_custom_endpoint)
                .setView(wrap)
                .setPositiveButton("Save", (dlg, w) -> {
                    String val = input.getText().toString().trim();
                    if (!val.isEmpty() && !CollectionsKeyStore.isValidHttpsEndpoint(val)) {
                        OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.REJECT);
                        h.showToast("Enter a valid https:// endpoint URL.");
                        return;
                    }
                    CollectionsKeyStore.setCustomEndpoint(ctx, val);
                    lastHttpDetail = "";
                    OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.CONFIRM);
                    reloadScreen();
                })
                .setNegativeButton("Cancel", null));
    }

    private void showApiKeyDialog(Context ctx, SettingsHost h, String provider,
                                  String providerLabel, boolean hasExistingKey) {
        float d = ctx.getResources().getDisplayMetrics().density;
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(Math.round(24 * d), Math.round(12 * d), Math.round(24 * d), Math.round(4 * d));

        if (hasExistingKey) {
            TextView existing = new androidx.appcompat.widget.AppCompatTextView(ctx);
            existing.setText("Current key: " + CollectionsKeyStore.getMaskedKeySummary(ctx, provider)
                    + "\nEnter a new key below to replace it, or choose Remove key.");
            existing.setTextSize(13.5f);
            existing.setTextColor(ContextCompat.getColor(ctx, R.color.oneui_text_secondary));
            existing.setPadding(0, 0, 0, Math.round(10 * d));
            wrap.addView(existing);
        }

        // Masked by default; never automatically reads clipboard on dialog open.
        final EditText input = new androidx.appcompat.widget.AppCompatEditText(ctx);
        input.setHint("Paste or type " + providerLabel + " API key");
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        wrap.addView(input);

        LinearLayout controlsRow = new LinearLayout(ctx);
        controlsRow.setOrientation(LinearLayout.HORIZONTAL);
        controlsRow.setPadding(0, Math.round(8 * d), 0, 0);

        CheckBox showToggle = new androidx.appcompat.widget.AppCompatCheckBox(ctx);
        showToggle.setText("Show key");
        showToggle.setTextColor(ContextCompat.getColor(ctx, R.color.oneui_text_secondary));
        showToggle.setOnCheckedChangeListener((btn, visible) -> {
            int pos = input.getSelectionEnd();
            input.setInputType(visible
                    ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                    : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD));
            if (pos >= 0 && pos <= input.getText().length()) {
                input.setSelection(pos);
            }
        });
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        controlsRow.addView(showToggle, cbLp);

        AppCompatButton pasteBtn = new AppCompatButton(ctx);
        pasteBtn.setText("Paste");
        SeslDesignHelper.applySecondaryPill(pasteBtn);
        pasteBtn.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip()) {
                ClipData clip = cm.getPrimaryClip();
                if (clip != null && clip.getItemCount() > 0) {
                    CharSequence cs = clip.getItemAt(0).coerceToText(ctx);
                    if (cs != null && cs.length() > 0) {
                        input.setText(cs.toString().trim());
                        input.setSelection(input.getText().length());
                        return;
                    }
                }
            }
            h.showToast("Clipboard is empty.");
        });
        controlsRow.addView(pasteBtn);
        wrap.addView(controlsRow);

        TextView securityNote = new androidx.appcompat.widget.AppCompatTextView(ctx);
        securityNote.setText("Encrypted with Android Keystore (AES-256-GCM) in app-private storage. Excluded from JSON backups, logs and diagnostics.");
        securityNote.setTextSize(12.5f);
        securityNote.setTextColor(ContextCompat.getColor(ctx, R.color.oneui_text_secondary));
        securityNote.setPadding(0, Math.round(10 * d), 0, 0);
        wrap.addView(securityNote);

        AlertDialog.Builder builder = new AlertDialog.Builder(ctx)
                .setTitle(hasExistingKey ? ("Replace " + providerLabel + " key") : (providerLabel + " API key"))
                .setView(wrap)
                .setPositiveButton(hasExistingKey ? "Replace key" : "Save key", (dlg, w) -> {
                    String entered = input.getText().toString().trim();
                    if (entered.isEmpty()) {
                        OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.REJECT);
                        h.showToast("Enter a key to save.");
                        return;
                    }
                    boolean ok = CollectionsKeyStore.saveApiKey(ctx, provider, entered);
                    lastHttpDetail = "";
                    if (ok) {
                        OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.CONFIRM);
                        h.showToast(providerLabel + " key saved securely.");
                    } else {
                        OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.REJECT);
                        h.showToast("Android Keystore could not encrypt the key on this device.");
                    }
                    reloadScreen();
                })
                .setNegativeButton("Cancel", null);

        if (hasExistingKey) {
            builder.setNeutralButton("Remove key", (dlg, w) -> {
                CollectionsKeyStore.removeApiKey(ctx, provider);
                lastHttpDetail = "";
                OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.CONFIRM);
                h.showToast(providerLabel + " key removed.");
                reloadScreen();
            });
        }

        SeslGlassHelper.showGlassDialog(builder);
    }

    private void promptForText(Context ctx, SettingsHost h, String provider, String model, String label) {
        EditText input = new androidx.appcompat.widget.AppCompatEditText(ctx);
        input.setHint("Type a prompt");
        input.setMinLines(2);
        input.setMaxLines(6);
        input.setSaveEnabled(false);
        input.setFilters(new android.text.InputFilter[]{ new android.text.InputFilter.LengthFilter(6000) });
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                .setTitle("Generate with " + label)
                .setMessage("Only the text you enter goes to " + label + " (" + model
                        + "). API charges may apply. No collection items are read.")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Send", (dialog, which) -> {
                    String prompt = input.getText().toString().trim();
                    if (prompt.isEmpty() || testingConnection) return;
                    Context app = ctx.getApplicationContext();
                    testingConnection = true;
                    reloadScreen();
                    h.runBackground(() -> {
                        String reply = ManualPrompt.generate(provider, model,
                                CollectionsKeyStore.readApiKey(app, provider), prompt);
                        mainHandler.post(() -> {
                            testingConnection = false;
                            if (!isAdded() || getView() == null || !isResumed()) return;
                            reloadScreen();
                            SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                                    .setTitle(label).setMessage(reply)
                                    .setPositiveButton("Close", null)
                                    .setNeutralButton("Copy", (d, w) -> h.copyToClipboard("Response", reply, "Copied")));
                        });
                    });
                }));
    }

    private void runConnectionTest(Context ctx, SettingsHost h) {
        if (testingConnection) return;
        final String provider = CollectionsKeyStore.getActiveProvider(ctx);
        if (!CollectionsKeyStore.hasApiKey(ctx, provider)) {
            OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.REJECT);
            h.showToast(getString(R.string.collections_state_need_key));
            return;
        }
        final String model = CollectionsKeyStore.getModel(ctx, provider);
        if (model.isEmpty()) {
            OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.REJECT);
            h.showToast("Select or enter a model before testing.");
            return;
        }
        final String endpoint = CollectionsKeyStore.getCustomEndpoint(ctx);
        if (CollectionsKeyStore.PROVIDER_CUSTOM.equals(provider)
                && !CollectionsKeyStore.isValidHttpsEndpoint(endpoint)) {
            OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.REJECT);
            h.showToast("Enter a valid https:// endpoint URL first.");
            return;
        }

        testingConnection = true;
        lastHttpDetail = "";
        reloadScreen();

        final Context appCtx = ctx.getApplicationContext();
        h.runBackground(() -> {
            String key = CollectionsKeyStore.readApiKey(appCtx, provider);
            CollectionsAiClient.TestResult res = CollectionsAiClient.testConnection(
                    provider, model, endpoint, key);
            if (res.state == CollectionsAiClient.TestState.VERIFIED) {
                CollectionsKeyStore.recordVerificationSuccess(appCtx, provider);
            } else {
                CollectionsKeyStore.recordTestFailure(appCtx, provider, res.state);
            }
            mainHandler.post(() -> {
                testingConnection = false;
                lastHttpDetail = res.detail;
                if (!isAdded()) return;
                OneUiHaptics.play(requireActivity(),
                        res.state == CollectionsAiClient.TestState.VERIFIED
                                ? OneUiHaptics.Effect.CONFIRM
                                : OneUiHaptics.Effect.REJECT);
                reloadScreen();
            });
        });
    }

    private void showEnableDisclosureDialog(Context ctx, SettingsHost h) {
        String providerLabel = CollectionsKeyStore.providerDisplayName(CollectionsKeyStore.getActiveProvider(ctx));
        String msg = "When My Collections AI processes an item, selected collection text will be sent to "
                + providerLabel + " using your API key. " + providerLabel
                + "'s privacy policy, terms and API charges apply.\n\n"
                + "This is separate from local Gemma 4 Smart Replies, which never leaves your phone.\n\n"
                + "Generate text sends only the prompt you type when you choose Send. "
                + "Live hook interception inside Samsung My Collection is not yet active in this build.";
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                .setTitle("Enable AI bridge preference?")
                .setMessage(msg)
                .setPositiveButton("I understand", (dlg, w) -> {
                    CollectionsKeyStore.setPrivacyAcknowledged(ctx, true);
                    CollectionsKeyStore.setBridgeEnabled(ctx, true);
                    OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.TOGGLE_ON);
                    reloadScreen();
                    h.refreshHeaderAndChrome();
                })
                .setNegativeButton("Cancel", null));
    }

    private void showConfirmedConflictDialog(Context ctx, SettingsHost h) {
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                .setTitle("Conflicting module active")
                .setMessage("Another standalone My Collections module (" + PKG_MEMORY_AI_MODULE
                        + ") is active with overlapping hooks. Disable it in Vector before enabling AI bridge here.")
                .setPositiveButton("Open Vector", (dlg, w) -> h.openXposedManager())
                .setNegativeButton("Close", null));
    }

    private void showPrivacyAndBoundaryDialog(Context ctx) {
        String msg = "How your data is used\n\n"
                + "1. External provider processing\n"
                + "My Collections AI uses the external provider you configure (Gemini, OpenAI, Claude or a custom HTTPS endpoint). "
                + "That provider's privacy policy and billing apply. Unlike Smart Replies (Gemma 4), processing is not on-device.\n\n"
                + "2. Credential storage\n"
                + "Your API keys are encrypted with an Android Keystore AES-256-GCM key and stored in app-private storage, "
                + "separate from shared module preferences. Keys are excluded from JSON backups, live logs, bug reports and crash reports.\n\n"
                + "3. Current integration boundary\n"
                + "Generate text is a manual action. Only what you type is sent when you choose Send. "
                + "Live RPC interception inside Samsung My Collection (" + PKG_MY_COLLECTION + ") is not yet hooked in SpoofHooks.";
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                .setTitle(R.string.collections_intro_privacy)
                .setMessage(msg)
                .setPositiveButton("Close", null));
    }

    private void showConnectionDetailsDialog(Context ctx, SettingsHost h) {
        String provider = CollectionsKeyStore.getActiveProvider(ctx);
        String model = CollectionsKeyStore.getModel(ctx, provider);
        String endpoint = CollectionsKeyStore.PROVIDER_CUSTOM.equals(provider)
                ? CollectionsKeyStore.getCustomEndpoint(ctx)
                : defaultHostFor(provider);
        CollectionsAiClient.TestState state = CollectionsKeyStore.resolveStoredState(ctx, provider);
        long verifiedAt = CollectionsKeyStore.getVerifiedAtMs(ctx, provider);
        String verifiedStr = verifiedAt > 0L
                ? new SimpleDateFormat("dd MMM, HH:mm", Locale.UK).format(new Date(verifiedAt))
                : "Not verified";

        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"Provider", CollectionsKeyStore.providerDisplayName(provider)});
        rows.add(new String[]{"Model", model.isEmpty() ? "Not selected" : model});
        rows.add(new String[]{"Endpoint", endpoint.isEmpty() ? "Not set" : endpoint});
        rows.add(new String[]{"Credentials", CollectionsKeyStore.getMaskedKeySummary(ctx, provider)});
        rows.add(new String[]{"Storage", CollectionsKeyStore.isKeystoreAvailable()
                ? "Android Keystore (AES-256-GCM)" : "Unavailable"});
        rows.add(new String[]{"Status", stateTitle(ctx, state)});
        rows.add(new String[]{"Last verified", verifiedStr});
        rows.add(new String[]{"Live app hook", "Not yet active in SpoofHooks"});
        showAlignedDetailDialog(ctx, getString(R.string.collections_adv_details), rows);
    }

    private void showCompatibilityDialog(Context ctx, SettingsHost h) {
        String memVer = h.pkgVersion(PKG_MY_COLLECTION);
        String modVer = h.pkgVersion(PKG_MEMORY_AI_MODULE);
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"My Collection", memVer != null ? ("Installed (" + memVer + ")") : "Not installed"});
        rows.add(new String[]{"Standalone Memory AI", modVer != null ? ("Installed (" + modVer + ")") : "Not detected"});
        rows.add(new String[]{"Overlap check", conflictState == CollectionsAiClient.ConflictState.NONE ? "Clear"
                : (conflictState == CollectionsAiClient.ConflictState.CONFIRMED_ACTIVE ? "Active overlap" : "Check in Vector")});
        rows.add(new String[]{"Android Keystore", CollectionsKeyStore.isKeystoreAvailable() ? "Available" : "Unavailable"});
        rows.add(new String[]{"Backup exclusion", "Excluded from JSON exports"});
        rows.add(new String[]{"Hook integration", "Staged (not hooking My Collection RPCs yet)"});
        showAlignedDetailDialog(ctx, getString(R.string.collections_adv_compat), rows);
    }

    private void confirmRemoveAllKeys(Context ctx, SettingsHost h) {
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                .setTitle("Remove all saved credentials?")
                .setMessage("Deletes all encrypted API keys for Gemini, OpenAI, Claude and Custom endpoints from Android Keystore storage and turns AI bridge off.")
                .setPositiveButton("Remove", (dlg, w) -> {
                    CollectionsKeyStore.removeAllCredentials(ctx);
                    lastHttpDetail = "";
                    OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.CONFIRM);
                    h.showToast("Saved credentials removed.");
                    reloadScreen();
                    h.refreshHeaderAndChrome();
                })
                .setNegativeButton("Cancel", null));
    }

    private void showAlignedDetailDialog(Context ctx, String title, List<String[]> rows) {
        float d = ctx.getResources().getDisplayMetrics().density;
        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(Math.round(24 * d), Math.round(14 * d), Math.round(24 * d), Math.round(8 * d));
        for (String[] pair : rows) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, Math.round(5 * d), 0, Math.round(5 * d));

            TextView k = new androidx.appcompat.widget.AppCompatTextView(ctx);
            k.setText(pair[0]);
            k.setTextSize(14f);
            k.setTextColor(SeslDesignHelper.isDarkMode(ctx) ? 0xFFD5D5DC : 0xFF45454D);
            row.addView(k, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.44f));

            TextView v = new androidx.appcompat.widget.AppCompatTextView(ctx);
            v.setText(pair[1]);
            v.setTextSize(14f);
            v.setTextColor(SeslDesignHelper.isDarkMode(ctx) ? 0xFFF8F8FC : 0xFF18181D);
            v.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
            row.addView(v, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.56f));

            container.addView(row);
        }
        androidx.core.widget.NestedScrollView scroll = new androidx.core.widget.NestedScrollView(ctx);
        scroll.addView(container);
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                .setTitle(title)
                .setView(scroll)
                .setPositiveButton("Close", null));
    }

    private void showChatGptAccountDialog(Context ctx, SettingsHost h, boolean signedIn) {
        AlertDialog.Builder b = new AlertDialog.Builder(ctx)
                .setTitle("ChatGPT account (Sign in)")
                .setMessage(signedIn
                        ? "Currently signed in (" + ChatGptAuthStore.activeCredentialLabel(ctx)
                                + "). You can sign in again or sign out."
                        : "Opens auth.openai.com in your browser and returns via localhost callback to save your ChatGPT OAuth session in Android Keystore.")
                .setPositiveButton(signedIn ? "Sign in again" : "Sign in", (dlg, w) -> startChatGptOAuth(ctx, h))
                .setNegativeButton("Cancel", null);
        if (signedIn) {
            b.setNeutralButton("Sign out", (dlg, w) -> {
                CollectionsKeyStore.removeApiKey(ctx, CollectionsKeyStore.PROVIDER_CHATGPT_OAUTH);
                lastHttpDetail = "";
                reloadScreen();
                h.refreshHeaderAndChrome();
                h.showToast("Signed out of ChatGPT account.");
            });
        }
        SeslGlassHelper.showGlassDialog(b);
    }

    private void startChatGptOAuth(Context ctx, SettingsHost h) {
        if (activeOAuthHandle != null) {
            try { activeOAuthHandle.close(); } catch (Throwable ignored) {}
            activeOAuthHandle = null;
        }
        final Context appCtx = ctx.getApplicationContext();
        activeOAuthHandle = ChatGptOAuthHelper.startSignInSession(appCtx, new ChatGptOAuthHelper.SignInCallback() {
            @Override
            public void onAuthorizeUrlReady(String url) {
                mainHandler.post(() -> {
                    if (!isAdded()) return;
                    try {
                        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(i);
                        h.showToast("Finish signing in with ChatGPT in your browser...");
                    } catch (Throwable t) {
                        h.showToast("No browser found to open ChatGPT sign-in.");
                    }
                });
            }

            @Override
            public void onCompleted(boolean ok, String message) {
                mainHandler.post(() -> {
                    activeOAuthHandle = null;
                    if (!isAdded()) return;
                    h.showToast(message);
                    reloadScreen();
                    h.refreshHeaderAndChrome();
                });
            }
        });
    }

    private static String defaultHostFor(String provider) {
        if (CollectionsKeyStore.PROVIDER_CHATGPT_OAUTH.equals(provider)) return "api.openai.com (ChatGPT OAuth)";
        if (CollectionsKeyStore.PROVIDER_OPENAI.equals(provider)) return "api.openai.com";
        if (CollectionsKeyStore.PROVIDER_CLAUDE.equals(provider)) return "api.anthropic.com";
        return "generativelanguage.googleapis.com";
    }

    private static DiagState toDiagState(CollectionsAiClient.TestState state) {
        switch (state) {
            case VERIFIED:
                return DiagState.PASSED;
            case CONNECTING:
                return DiagState.CHECKING;
            case REJECTED:
            case MODEL_UNAVAILABLE:
                return DiagState.FAILED;
            case QUOTA_REACHED:
            case NETWORK_UNAVAILABLE:
            case CONFIG_CHANGED:
                return DiagState.WARNING;
            case NEED_KEY:
            case NOT_TESTED:
            default:
                return DiagState.UNKNOWN;
        }
    }

    private static String stateTitle(Context ctx, CollectionsAiClient.TestState state) {
        switch (state) {
            case NEED_KEY: return ctx.getString(R.string.collections_state_need_key);
            case CONNECTING: return ctx.getString(R.string.collections_state_connecting);
            case VERIFIED: return ctx.getString(R.string.collections_state_verified);
            case REJECTED: return ctx.getString(R.string.collections_state_rejected);
            case MODEL_UNAVAILABLE: return ctx.getString(R.string.collections_state_model_unavailable);
            case QUOTA_REACHED: return ctx.getString(R.string.collections_state_quota);
            case NETWORK_UNAVAILABLE: return ctx.getString(R.string.collections_state_network);
            case CONFIG_CHANGED: return ctx.getString(R.string.collections_state_changed);
            case NOT_TESTED:
            default: return ctx.getString(R.string.collections_state_not_tested);
        }
    }

    private String stateDetail(Context ctx, String provider, CollectionsAiClient.TestState state) {
        String suffix = (lastHttpDetail != null && !lastHttpDetail.isEmpty()) ? (" (" + lastHttpDetail + ")") : "";
        switch (state) {
            case NEED_KEY:
                return "Save an API key for " + CollectionsKeyStore.providerDisplayName(provider) + " above";
            case CONNECTING:
                return "Checking provider model endpoint over HTTPS...";
            case VERIFIED:
                return "Provider accepted your key and model" + suffix;
            case REJECTED:
                return "Check that your key is active and has permission" + suffix;
            case MODEL_UNAVAILABLE:
                return "Choose a different model ID supported by this account" + suffix;
            case QUOTA_REACHED:
                return "Check provider billing or rate limits and retry" + suffix;
            case NETWORK_UNAVAILABLE:
                return "Could not reach provider endpoint" + suffix;
            case CONFIG_CHANGED:
                return "Provider, model, endpoint or key changed since last verification";
            case NOT_TESTED:
            default:
                return "Tap Test connection above to verify connectivity";
        }
    }

    private static String stateBadge(CollectionsAiClient.TestState state) {
        if (state == CollectionsAiClient.TestState.REJECTED
                || state == CollectionsAiClient.TestState.MODEL_UNAVAILABLE) {
            return "Failed";
        }
        if (state == CollectionsAiClient.TestState.CONFIG_CHANGED) {
            return "Retest";
        }
        return null;
    }
}
