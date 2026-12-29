package uk.localresearch.oneuimodule2;

import android.app.Application;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModelProvider;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Full-edition only opt-in Gemini Setup Helper.
 * Sends strictly non-personal setup status plus the user's question after explicit confirmation.
 * Offline setup guides remain available whenever no Gemini API key is configured.
 */
public final class SetupHelpFragment extends BaseSeslPrefsFragment {

    public static final class SetupHelpModel extends AndroidViewModel {
        final MutableLiveData<Integer> updates = new MutableLiveData<>(0);
        private final ExecutorService worker = Executors.newSingleThreadExecutor();
        volatile boolean busy;
        volatile String lastTopic;
        volatile String lastAnswer;
        volatile boolean pendingPopup;

        public SetupHelpModel(@NonNull Application app) {
            super(app);
        }

        void ask(String topic, String contextSummary, String question) {
            if (busy) return;
            busy = true;
            lastTopic = topic;
            pendingPopup = false;
            updates.setValue((updates.getValue() == null ? 0 : updates.getValue()) + 1);
            Handler ui = new Handler(Looper.getMainLooper());
            worker.execute(() -> {
                String answer;
                try (AiTimeline.Session session=AiTimeline.start(getApplication(),AiTimeline.Kind.GUIDE)) {
                    String key = CollectionsKeyStore.readApiKey(getApplication(), CollectionsKeyStore.PROVIDER_GEMINI);
                    String model = CollectionsKeyStore.getModel(getApplication(), CollectionsKeyStore.PROVIDER_GEMINI);
                    answer = SetupHelpClient.ask(key, model, contextSummary, question);
                } catch (Exception failed) {
                    answer = "Could not complete the request. Check your network and Gemini key settings.";
                }
                String finalAnswer = answer;
                ui.post(() -> {
                    busy = false;
                    lastAnswer = finalAnswer;
                    pendingPopup = true;
                    updates.setValue((updates.getValue() == null ? 0 : updates.getValue()) + 1);
                });
            });
        }

        @Override
        protected void onCleared() {
            worker.shutdownNow();
        }
    }

    private SetupHelpModel model;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        model = new ViewModelProvider(requireActivity()).get(SetupHelpModel.class);
        super.onCreatePreferences(savedInstanceState, rootKey);
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        model.updates.observe(getViewLifecycleOwner(), ignored -> {
            reloadScreen();
            if (model.pendingPopup && !model.busy && model.lastAnswer != null && isResumed() && host() != null) {
                model.pendingPopup = false;
                showGuidanceDialog(host(),
                        model.lastTopic != null ? model.lastTopic : "Gemini setup guidance",
                        model.lastAnswer);
            }
        });
    }

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        SettingsHost h = host();
        if (h == null) return;
        Context ctx = requireContext();
        boolean hasKey = CollectionsKeyStore.hasApiKey(ctx, CollectionsKeyStore.PROVIDER_GEMINI);

        if (model.busy) {
            PreferenceCategory working = addCategory(screen, "Working");
            addActionPref(working, R.drawable.ic_oui_star_outline,
                    "Asking Gemini for setup steps\u2026",
                    "You can leave this page while it runs.", null, null);
            return;
        }

        if (model.lastAnswer != null && !model.lastAnswer.isEmpty()) {
            PreferenceCategory latest = addCategory(screen, "Latest guidance");
            String preview = model.lastAnswer.replace('\n', ' ').trim();
            if (preview.length() > 120) preview = preview.substring(0, 120) + "\u2026";
            addNavigationPref(latest, R.drawable.ic_oui_info_outline,
                    model.lastTopic != null ? model.lastTopic : "Setup guidance",
                    preview, null,
                    () -> showGuidanceDialog(h,
                            model.lastTopic != null ? model.lastTopic : "Setup guidance",
                            model.lastAnswer));
        }

        if (!hasKey) {
            PreferenceCategory empty = addCategory(screen, "Gemini setup helper");
            addNavigationPref(empty, R.drawable.ic_oui_security_outline,
                    "Add your Gemini API key",
                    "Save a Gemini key under AI provider to unlock tailored AI setup help. Offline guides below always work without a key.",
                    null,
                    () -> h.navigateToSubPage(new MyCollectionsAiFragment(), "AI provider", "Gemini settings"));
            addNavigationPref(empty, R.drawable.ic_oui_help,
                    "Offline setup guide",
                    "3-step walkthrough for " + SeslDesignHelper.friendlyCurrentDeviceName(),
                    null,
                    () -> h.navigateToSubPage(new FullToolsSubFragments.WalkthroughFragment(),
                            "Setup guide", "3-step walkthrough"));
            return;
        }

        PreferenceCategory quick = addCategory(screen, "Quick setup help");
        for (String[] preset : SetupHelpClient.PRESETS) {
            final String title = preset[0];
            final String question = preset[1];
            addActionPref(quick, R.drawable.ic_oui_star_outline,
                    title, "Uses your saved Gemini key. Confirm before anything is sent.",
                    null, () -> confirmAndAsk(h, title, question));
        }
        addActionPref(quick, R.drawable.ic_oui_help,
                "Ask your own setup question",
                "Describe what isn\u2019t working and get tailored steps.",
                null, () -> askCustomQuestion(h));

        String resolvedModel = SetupHelpClient.resolveModel(
                CollectionsKeyStore.getModel(ctx, CollectionsKeyStore.PROVIDER_GEMINI));
        PreferenceCategory settings = addCategory(screen, "Settings");
        addNavigationPref(settings, R.drawable.ic_oui_security_outline,
                "Gemini API key & model",
                "Model: " + resolvedModel,
                null,
                () -> h.navigateToSubPage(new MyCollectionsAiFragment(), "AI provider", "Gemini settings"));
    }

    private String collectSafeContext(SettingsHost h) {
        CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
        FloatingFeaturePatchHelper.PatchStatus ff = FloatingFeaturePatchHelper.probeReadOnly();
        RestartHelper.RestartPlan pending = h.getPendingRestartPlan();
        int pendingCount = pending.packagesToForceStop.size() + (pending.needsSystemUiRestart ? 1 : 0);
        List<CompatChecker.ScopeEntry> scope = CompatChecker.buildScopeChecklist(requireContext(), h.getSpoofPrefs());
        int installedScoped = 0;
        for (CompatChecker.ScopeEntry e : scope) {
            if (e.installed) installedScoped++;
        }
        String oneUiLabel = (device != null && device.realOneUiInt > 0)
                ? Config.pretty(device.realOneUiInt) : "Unknown";
        boolean incFs = !h.isModuleHookActive() && device != null && device.apkOnIncrementalFs;
        boolean galaxyLabs = h.pkgVersion(GalaxyLabsOverlapHelper.GALAXY_LABS_PKG) != null;
        return SetupHelpClient.buildContextSummary(
                Build.MODEL,
                device != null ? device.sdkInt : Build.VERSION.SDK_INT,
                oneUiLabel,
                device != null ? device.realAiInt : 0,
                h.isModuleHookActive(),
                h.isWorldReadable(),
                incFs,
                ff.aiPatched || ff.bindMounted,
                galaxyLabs,
                pendingCount,
                installedScoped);
    }

    private void confirmAndAsk(SettingsHost h, String topic, String question) {
        if (!isResumed() || isHidden() || model.busy) return;
        String ctxSummary = collectSafeContext(h);
        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(topic)
                .setMessage("Send your question and device, module and app setup details to Google Gemini? Your API project may be charged. Leave out keys and personal information.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Send to Gemini", (d, w) -> {
                    if (!isResumed() || isHidden() || model.busy) return;
                    model.ask(topic, ctxSummary, question);
                })
                .create();
        dialog.show();
        SeslGlassHelper.styleDialog(dialog);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setFilterTouchesWhenObscured(true);
    }

    private void askCustomQuestion(SettingsHost h) {
        if (!isResumed() || isHidden() || model.busy) return;
        EditText input = new androidx.appcompat.widget.AppCompatEditText(requireContext());
        input.setSaveEnabled(false);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO);
        input.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setMinLines(2);
        input.setMaxLines(5);
        input.setHint("Describe the setup issue (avoid personal details)");
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(SetupHelpClient.MAX_QUESTION)});

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("Ask Gemini for setup help")
                .setMessage("Send your question and device, module and app setup details to Google Gemini? Your API project may be charged. Leave out keys and personal information.")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Send to Gemini", null)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
        dialog.show();
        SeslGlassHelper.styleDialog(dialog);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setFilterTouchesWhenObscured(true);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String q = input.getText().toString().trim();
            if (SetupHelpClient.mayContainCredential(q)) {
                input.setError("Remove private keys before sending");
                return;
            }
            if (q.isEmpty()) {
                input.setError("Enter a setup question");
                return;
            }
            if (!isResumed() || isHidden() || model.busy) return;
            String ctxSummary = collectSafeContext(h);
            dialog.dismiss();
            model.ask("Custom setup question", ctxSummary, q);
        });
    }

    private void showGuidanceDialog(SettingsHost h, String title, String content) {
        Context ctx = requireContext();
        int pad = SeslDesignHelper.dp(ctx, 20f);
        ScrollView scroll = new ScrollView(ctx);
        TextView tv = new AppCompatTextView(ctx);
        tv.setText(content);
        tv.setTextSize(15);
        tv.setTextColor(ctx.getColor(R.color.oneui_text_primary));
        tv.setTextIsSelectable(true);
        tv.setLineSpacing(SeslDesignHelper.dp(ctx, 3f), 1f);
        tv.setPadding(pad, SeslDesignHelper.dp(ctx, 12f), pad, SeslDesignHelper.dp(ctx, 8f));
        scroll.addView(tv);
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(ctx)
                .setTitle(title)
                .setView(scroll)
                .setNeutralButton("Copy", (d, w) -> h.copyToClipboard(title, content, "Setup steps copied."))
                .setPositiveButton("Close", null));
    }
}
