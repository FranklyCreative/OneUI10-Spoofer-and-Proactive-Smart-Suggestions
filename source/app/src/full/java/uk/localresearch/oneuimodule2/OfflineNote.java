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
            host.showToast(page.getString(R.string.ui_import_a_gemma_4_model_or_enable));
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
        input.setHint(mood ? page.getString(R.string.ui_enter_80_900_characters) : page.getString(R.string.ui_enter_10_900_characters));
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(mood ? page.getString(R.string.ui_reflect_with_ai) : page.getString(R.string.ui_summarise_with_ai))
                .setMessage(gemmaPrimary
                        ? (mood ? page.getString(R.string.ui_runs_on_device_gemma_4_first_gemini)
                                : page.getString(R.string.ui_runs_on_device_gemma_4_first_only))
                        : (mood ? "Gemma 4 is unavailable locally, so your opted-in " + cloudName + " fallback will process only this note. Cannot assess your health."
                                : "Gemma 4 is unavailable locally, so your opted-in " + cloudName + " fallback will process only this note."))
                .setView(input)
                .setNeutralButton(page.getString(R.string.ui_try_sample), null)
                .setNegativeButton(page.getString(R.string.ui_cancel), null)
                .setPositiveButton(mood ? page.getString(R.string.ui_reflect) : page.getString(R.string.ui_summarise), null).create();
        secureShow(dialog);
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            if (input.length() == 0) input.setText(NoteTask.SAMPLE);
            else host.showToast(page.getString(R.string.ui_clear_your_note_first_to_load_the));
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
                            .setMessage(outcome.result).setPositiveButton(page.getString(R.string.ui_done), null).create());
                });
            })) {
                dialog.dismiss();
                host.showToast(gemmaPrimary
                        ? page.getString(R.string.ui_running_gemma_on_this_phone_stay_on)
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
