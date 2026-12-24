package uk.localresearch.oneuimodule2;

import android.app.Activity;
import android.content.Context;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

/** Explicit foreground action only. No IPC, saved text, or interaction with Samsung data. */
final class OfflineNote {
    private OfflineNote() {}

    static void show(Fragment page, SettingsHost host, boolean mood) {
        Activity activity = page.requireActivity();
        Context app = activity.getApplicationContext();
        if (!AiRouter.canUseAi(app)) {
            host.showToast("Import a Gemma 4 model, or enable Gemini or ChatGPT fallback under System → Proactive Smart Replies.");
            return;
        }
        boolean gemmaPrimary = AiRouter.isGemmaAvailableNow(app) && ChatGptAuthStore.isGemmaFirst(app);
        boolean geminiReady = GeminiAuthStore.isFallbackActive(app);
        String cloudName = geminiReady ? "Gemini" : "ChatGPT";
        EditText input = new EditText(activity);
        input.setSaveEnabled(false);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO);
        input.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(NoteTask.MAX)});
        input.setMinLines(3);
        input.setMaxLines(6);
        input.setHint(mood ? "Enter 80–900 characters" : "Enter 10–900 characters");
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(mood ? "Reflect with AI" : "Summarise with AI")
                .setMessage(gemmaPrimary
                        ? (mood ? "Runs on-device Gemma 4 first (Gemini or ChatGPT fallback only if opted in and Gemma cannot run). Cannot assess your health."
                                : "Runs on-device Gemma 4 first. Only this text is processed. Check the result for mistakes.")
                        : (mood ? "Gemma 4 is unavailable locally, so your opted-in " + cloudName + " fallback will process only this note. Cannot assess your health."
                                : "Gemma 4 is unavailable locally, so your opted-in " + cloudName + " fallback will process only this note."))
                .setView(input)
                .setNeutralButton("Try sample", null)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(mood ? "Reflect" : "Summarise", null).create();
        secureShow(dialog);
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            if (input.length() == 0) input.setText(NoteTask.SAMPLE);
            else host.showToast("Clear your note first to load the sample.");
        });
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String text = input.getText().toString().trim();
            if (!NoteTask.valid(text, mood)) {
                input.setError(input.getHint());
                return;
            }
            if (host.runExclusiveAsync(() -> {
                AiRouter.NoteOutcome outcome = AiRouter.generateNote(
                        app, NoteTask.instruction(mood), text, raw -> NoteTask.parse(raw, mood));
                activity.runOnUiThread(() -> {
                    if (!page.isResumed() || page.getActivity() != activity || activity.isFinishing()
                            || activity.isDestroyed()) return;
                    secureShow(new AlertDialog.Builder(activity)
                            .setTitle((mood ? "Tone of the note · " : "Summary · ") + outcome.sourceLabel)
                            .setMessage(outcome.result).setPositiveButton("Done", null).create());
                });
            })) {
                dialog.dismiss();
                host.showToast(gemmaPrimary
                        ? "Running Gemma on this phone. Stay on this page for the result."
                        : "Running AI note (" + cloudName + " fallback). Stay on this page for the result.");
            }
        });
    }

    private static void secureShow(AlertDialog dialog) {
        if (dialog.getWindow() != null)
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        SeslGlassHelper.styleDialog(dialog);
    }
}
