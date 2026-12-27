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
 * Manual provider requests only. Samsung My Collection uses its own integration.
 */
public final class MyCollectionsAiFragment extends BaseSeslPrefsFragment {

    static final String PKG_MY_COLLECTION = "com.samsung.android.app.memory";
    static final String PKG_MEMORY_AI_MODULE = "com.tjg.memorygemini";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile boolean testingConnection = false;
    private volatile String lastHttpDetail = "";
    private AutoCloseable activeOAuthHandle;

    @Override
    public void onDestroyView() {
        if (activeOAuthHandle != null) {
            try { activeOAuthHandle.close(); } catch (Throwable ignored) {}
            activeOAuthHandle = null;
        }
        super.onDestroyView();
    }

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        final SettingsHost h = host();
        if (h == null) return;
        final Context ctx = requireContext();

        final String provider = CollectionsKeyStore.getActiveProvider(ctx);
        final String providerLabel = CollectionsKeyStore.providerDisplayName(provider);
        final boolean isCustom = CollectionsKeyStore.PROVIDER_CUSTOM.equals(provider);
        final String model = CollectionsKeyStore.getModel(ctx, provider);
        final String customEndpoint = CollectionsKeyStore.getCustomEndpoint(ctx);
        final boolean hasKey = CollectionsKeyStore.hasApiKey(ctx, provider);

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
                getString(R.string.ui_what_you_send_key_storage_and_possible),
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
                    model.isEmpty() ? getString(R.string.ui_select_model) : model,
                    null,
                    () -> showPresetModelPicker(ctx, h, provider, model));
        } else {
            addNavigationPref(connCat,
                    R.drawable.ic_oui_info_outline,
                    getString(R.string.collections_custom_endpoint),
                    customEndpoint.isEmpty() ? getString(R.string.ui_enter_https_base_url) : customEndpoint,
                    null,
                    () -> showCustomEndpointDialog(ctx, h, customEndpoint));
            addNavigationPref(connCat,
                    R.drawable.ic_oui_labs_outline,
                    getString(R.string.collections_custom_model),
                    model.isEmpty() ? getString(R.string.ui_enter_model_id) : model,
                    null,
                    () -> showCustomModelDialog(ctx, h, model));
        }

        final boolean isOAuthProvider = CollectionsKeyStore.PROVIDER_CHATGPT_OAUTH.equals(provider);
        addNavigationPref(connCat,
                R.drawable.ic_oui_security_outline,
                isOAuthProvider ? getString(R.string.ui_chatgpt_account) : getString(R.string.collections_api_key),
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
            Preference send = addActionPref(connCat, R.drawable.ic_oui_labs_outline, getString(R.string.ui_generate_text),
                    hasKey && !model.isEmpty() ? "Type a prompt for " + providerLabel + " · " + model
                            : getString(R.string.ui_choose_a_model_and_add_a_key), null,
                    () -> promptForText(ctx, h, provider, model, providerLabel));
            send.setEnabled(hasKey && !model.isEmpty() && !testingConnection);
        }
        PreferenceCategory accounts = addCategory(screen, "Provider accounts");
        addNavigationPref(accounts, 0, getString(R.string.ui_open_chatgpt), getString(R.string.ui_sign_in_on_chatgpt_com_api_access),
                null, () -> h.openUrl("https://chatgpt.com/auth/login"));
        addNavigationPref(accounts, 0, getString(R.string.ui_open_claude), getString(R.string.ui_sign_in_on_claude_ai_api_access),
                null, () -> h.openUrl("https://claude.ai/login"));

        // Connection test trigger & inline live state
        CollectionsAiClient.TestState testState = testingConnection
                ? CollectionsAiClient.TestState.CONNECTING
                : CollectionsKeyStore.resolveStoredState(ctx, provider);

        Preference testAction = addActionPref(connCat,
                R.drawable.ic_oui_sync,
                getString(R.string.collections_test_connection),
                testingConnection
                        ? getString(R.string.ui_sending_minimal_model_metadata_check)
                        : getString(R.string.ui_runs_a_minimal_synthetic_check_without_collection),
                null,
                () -> runConnectionTest(ctx, h));
        testAction.setEnabled(!testingConnection && hasKey);

        addDiagnosticPref(connCat,
                toDiagState(testState),
                stateTitle(ctx, testState),
                stateDetail(ctx, provider, testState),
                stateBadge(testState),
                () -> showConnectionDetailsDialog(ctx, h));

        PreferenceCategory samsung = addCategory(screen, "Samsung My Collection");
        addActionPref(samsung, getString(R.string.ui_summarise_a_shared_item),
                getString(R.string.ui_select_text_in_my_collection_or_another),
                null, null);
        android.content.Intent memory = h.safeLaunchIntent(PKG_MEMORY_AI_MODULE);
        if (memory != null) {
            addNavigationPref(samsung, R.drawable.ic_oui_apps_outline, getString(R.string.ui_open_memory_ai),
                    getString(R.string.ui_set_up_one_provider_there_memory_ai),
                    null, () -> {
                        try { startActivity(memory); }
                        catch (RuntimeException e) { h.showToast(getString(R.string.ui_could_not_open_memory_ai)); }
                    });
        } else {
            addActionPref(samsung, getString(R.string.ui_separate_setup_required),
                    getString(R.string.ui_samsung_my_collection_cannot_use_the_key),
                    null, null);
        }

        // CARD 4 — ADVANCED
        PreferenceCategory advCat = addCategory(screen, getString(R.string.collections_cat_advanced));

        addNavigationPref(advCat,
                R.drawable.ic_oui_info_outline,
                getString(R.string.collections_adv_details),
                getString(R.string.ui_provider_model_keystore_encryption_and_integration_status),
                null,
                () -> showConnectionDetailsDialog(ctx, h));

        addNavigationPref(advCat,
                R.drawable.ic_oui_checkbox_checked_outline,
                getString(R.string.collections_adv_compat),
                getString(R.string.ui_my_collection_memory_ai_and_key_storage),
                null,
                () -> showCompatibilityDialog(ctx, h));

        int savedCount = CollectionsKeyStore.countSavedCredentials(ctx);
        Preference removeKeys = addDestructivePref(advCat,
                R.drawable.ic_oui_delete_outline,
                getString(R.string.collections_adv_remove_keys),
                savedCount > 0
                        ? "Removes " + savedCount + " saved API key" + (savedCount == 1 ? "" : "s") + " from Android Keystore storage"
                        : getString(R.string.ui_no_saved_api_keys_stored_on_this),
                () -> confirmRemoveAllKeys(ctx, h));
        removeKeys.setEnabled(savedCount > 0);
    }

    private void showProviderPicker(Context ctx, SettingsHost h, String current) {
        final String[] ids = CollectionsKeyStore.ALL_PROVIDERS;
        final String[] labels = {
                "Gemini",
                getString(R.string.ui_chatgpt_account_sign_in),
                "OpenAI",
                "Claude",
                getString(R.string.ui_custom_openai_compatible_provider)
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
                .setNegativeButton(getString(R.string.ui_cancel), null));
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
                .setNegativeButton(getString(R.string.ui_cancel), null));
    }

    private void showCustomModelDialog(Context ctx, SettingsHost h, String currentModel) {
        final String provider = CollectionsKeyStore.getActiveProvider(ctx);
        float d = ctx.getResources().getDisplayMetrics().density;
        EditText input = new androidx.appcompat.widget.AppCompatEditText(ctx);
        input.setHint(getString(R.string.ui_e_g_gpt_4_1_mini_or));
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
                .setPositiveButton(getString(R.string.ui_save), (dlg, w) -> {
                    String val = input.getText().toString().trim();
                    CollectionsKeyStore.setModel(ctx, provider, val);
                    lastHttpDetail = "";
                    OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.CONFIRM);
                    reloadScreen();
                })
                .setNegativeButton(getString(R.string.ui_cancel), null));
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
        helper.setText(getString(R.string.ui_must_use_https_credentials_saved_for_custom));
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
                .setPositiveButton(getString(R.string.ui_save), (dlg, w) -> {
                    String val = input.getText().toString().trim();
                    if (!val.isEmpty() && !CollectionsKeyStore.isValidHttpsEndpoint(val)) {
                        OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.REJECT);
                        h.showToast(getString(R.string.ui_enter_a_valid_https_endpoint_url));
                        return;
                    }
                    CollectionsKeyStore.setCustomEndpoint(ctx, val);
                    lastHttpDetail = "";
                    OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.CONFIRM);
                    reloadScreen();
                })
                .setNegativeButton(getString(R.string.ui_cancel), null));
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
        showToggle.setText(getString(R.string.ui_show_key));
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
        pasteBtn.setText(getString(R.string.ui_paste));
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
            h.showToast(getString(R.string.ui_clipboard_is_empty));
        });
        controlsRow.addView(pasteBtn);
        wrap.addView(controlsRow);

        TextView securityNote = new androidx.appcompat.widget.AppCompatTextView(ctx);
        securityNote.setText(getString(R.string.ui_encrypted_with_android_keystore_aes_256_gcm));
        securityNote.setTextSize(12.5f);
        securityNote.setTextColor(ContextCompat.getColor(ctx, R.color.oneui_text_secondary));
        securityNote.setPadding(0, Math.round(10 * d), 0, 0);
        wrap.addView(securityNote);

        AlertDialog.Builder builder = new AlertDialog.Builder(ctx)
                .setTitle(hasExistingKey ? ("Replace " + providerLabel + " key") : (providerLabel + " API key"))
                .setView(wrap)
                .setPositiveButton(hasExistingKey ? getString(R.string.ui_replace_key) : getString(R.string.ui_save_key), (dlg, w) -> {
                    String entered = input.getText().toString().trim();
                    if (entered.isEmpty()) {
                        OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.REJECT);
                        h.showToast(getString(R.string.ui_enter_a_key_to_save));
                        return;
                    }
                    boolean ok = CollectionsKeyStore.saveApiKey(ctx, provider, entered);
                    lastHttpDetail = "";
                    if (ok) {
                        OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.CONFIRM);
                        h.showToast(providerLabel + " key saved securely.");
                    } else {
                        OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.REJECT);
                        h.showToast(getString(R.string.ui_android_keystore_could_not_encrypt_the_key));
                    }
                    reloadScreen();
                })
                .setNegativeButton(getString(R.string.ui_cancel), null);

        if (hasExistingKey) {
            builder.setNeutralButton(getString(R.string.ui_remove_key), (dlg, w) -> {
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
        input.setHint(getString(R.string.ui_type_a_prompt));
        input.setMinLines(2);
        input.setMaxLines(6);
        input.setSaveEnabled(false);
        input.setFilters(new android.text.InputFilter[]{ new android.text.InputFilter.LengthFilter(6000) });
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                .setTitle("Generate with " + label)
                .setMessage("Only the text you enter goes to " + label + " (" + model
                        + "). API charges may apply. No collection items are read.")
                .setView(input)
                .setNegativeButton(getString(R.string.ui_cancel), null)
                .setPositiveButton(getString(R.string.ui_send), (dialog, which) -> {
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
                                    .setPositiveButton(getString(R.string.ui_common_coffee_close), null)
                                    .setNeutralButton(getString(R.string.ui_copy), (d, w) -> h.copyToClipboard("Response", reply, "Copied")));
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
            h.showToast(getString(R.string.ui_select_or_enter_a_model_before_testing));
            return;
        }
        final String endpoint = CollectionsKeyStore.getCustomEndpoint(ctx);
        if (CollectionsKeyStore.PROVIDER_CUSTOM.equals(provider)
                && !CollectionsKeyStore.isValidHttpsEndpoint(endpoint)) {
            OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.REJECT);
            h.showToast(getString(R.string.ui_enter_a_valid_https_endpoint_url_first));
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

    private void showPrivacyAndBoundaryDialog(Context ctx) {
        String msg = "How your data is used\n\n"
                + "1. External provider processing\n"
                + "My Collections AI uses the external provider you configure (Gemini, OpenAI, Claude or a custom HTTPS endpoint). "
                + "That provider's privacy policy and billing apply. Unlike Smart Replies (Gemma 4), processing is not on-device.\n\n"
                + "2. Credential storage\n"
                + "Your API keys are encrypted with an Android Keystore AES-256-GCM key and stored in app-private storage, "
                + "separate from shared module preferences. Keys are excluded from JSON backups, live logs, bug reports and crash reports.\n\n"
                + "3. Manual requests\n"
                + "Test connection sends a test request. Generate text sends the prompt you enter. "
                + "Neither action reads Samsung My Collection or configures Memory AI.";
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                .setTitle(R.string.collections_intro_privacy)
                .setMessage(msg)
                .setPositiveButton(getString(R.string.ui_common_coffee_close), null));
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
        rows.add(new String[]{"Samsung My Collection", "Separate setup"});
        showAlignedDetailDialog(ctx, getString(R.string.collections_adv_details), rows);
    }

    private void showCompatibilityDialog(Context ctx, SettingsHost h) {
        String memVer = h.pkgVersion(PKG_MY_COLLECTION);
        String modVer = h.pkgVersion(PKG_MEMORY_AI_MODULE);
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"My Collection", memVer != null ? ("Installed (" + memVer + ")") : "Not installed"});
        rows.add(new String[]{"Standalone Memory AI", modVer != null ? ("Installed (" + modVer + ")") : "Not detected"});
        rows.add(new String[]{"Android Keystore", CollectionsKeyStore.isKeystoreAvailable() ? "Available" : "Unavailable"});
        rows.add(new String[]{"Backup exclusion", "Excluded from JSON exports"});
        rows.add(new String[]{"Samsung integration", "Separate setup"});
        showAlignedDetailDialog(ctx, getString(R.string.collections_adv_compat), rows);
    }

    private void confirmRemoveAllKeys(Context ctx, SettingsHost h) {
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                .setTitle(getString(R.string.ui_remove_all_saved_credentials))
                .setMessage(getString(R.string.ui_deletes_all_encrypted_api_keys_for_gemini))
                .setPositiveButton(getString(R.string.ui_remove), (dlg, w) -> {
                    CollectionsKeyStore.removeAllCredentials(ctx);
                    lastHttpDetail = "";
                    OneUiHaptics.play(requireActivity(), OneUiHaptics.Effect.CONFIRM);
                    h.showToast(getString(R.string.ui_saved_credentials_removed));
                    reloadScreen();
                    h.refreshHeaderAndChrome();
                })
                .setNegativeButton(getString(R.string.ui_cancel), null));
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
                .setPositiveButton(getString(R.string.ui_common_coffee_close), null));
    }

    private void showChatGptAccountDialog(Context ctx, SettingsHost h, boolean signedIn) {
        AlertDialog.Builder b = new AlertDialog.Builder(ctx)
                .setTitle(getString(R.string.ui_chatgpt_account_sign_in))
                .setMessage(signedIn
                        ? "Currently signed in (" + ChatGptAuthStore.activeCredentialLabel(ctx)
                                + "). You can sign in again or sign out."
                        : "Opens auth.openai.com in your browser and returns via localhost callback to save your ChatGPT OAuth session in Android Keystore.")
                .setPositiveButton(signedIn ? getString(R.string.ui_sign_in_again) : getString(R.string.ui_sign_in), (dlg, w) -> startChatGptOAuth(ctx, h))
                .setNegativeButton(getString(R.string.ui_cancel), null);
        if (signedIn) {
            b.setNeutralButton(getString(R.string.ui_sign_out), (dlg, w) -> {
                CollectionsKeyStore.removeApiKey(ctx, CollectionsKeyStore.PROVIDER_CHATGPT_OAUTH);
                lastHttpDetail = "";
                reloadScreen();
                h.refreshHeaderAndChrome();
                h.showToast(getString(R.string.ui_signed_out_of_chatgpt_account));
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
                        h.showToast(getString(R.string.ui_finish_signing_in_with_chatgpt_in_your));
                    } catch (Throwable t) {
                        h.showToast(getString(R.string.ui_no_browser_found_to_open_chatgpt_sign));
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
