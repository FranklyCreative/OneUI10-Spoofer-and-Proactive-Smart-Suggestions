package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.net.Uri;
import android.os.SystemClock;

import androidx.annotation.MainThread;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * One local model and one job across all settings windows. A fold can destroy
 * an Activity while a copy or a native test is running. The worker only holds
 * the application context. LiveData reconnects the visible window to its state.
 */
final class ModelJobs {
    private ModelJobs() {}

    enum Phase { IDLE, COPYING, TESTING, SAVED, COPY_FAILED, TESTED, TEST_FAILED }

    static final class State {
        final Phase phase;
        final String message;
        final int percent; // -1 for a provider without a known length.
        private boolean feedbackShown;

        State(Phase phase, String message, int percent) {
            this.phase = phase;
            this.message = message;
            this.percent = percent;
        }

        boolean busy() { return phase == Phase.COPYING || phase == Phase.TESTING; }

        @MainThread boolean takeFeedback() {
            if (phase == Phase.IDLE || busy() || feedbackShown) return false;
            feedbackShown = true;
            return true;
        }
    }

    private static final State IDLE = new State(Phase.IDLE, null, 0);
    private static final MutableLiveData<State> updates = new MutableLiveData<>(IDLE);
    private static final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "suggestions-model");
        t.setDaemon(true);
        return t;
    });

    static LiveData<State> state() { return updates; }

    @MainThread static boolean busy() { return updates.getValue().busy(); }

    @MainThread static boolean remove(Context context) {
        if (busy() || !ModelStore.clear(context)) return false;
        updates.setValue(IDLE);
        return true;
    }

    // Start and commit the busy state on the main thread before dispatch, so a
    // second picker result or a second window cannot write the same model.
    @MainThread static boolean startImport(Context context, Uri uri) {
        if (busy()) return false;
        Context app = context.getApplicationContext();
        updates.setValue(new State(Phase.COPYING, "Copying model into app storage…", -1));
        worker.execute(() -> {
            try {
                File file = ModelStore.importUri(app, uri, new CopyProgress());
                updates.postValue(new State(Phase.SAVED, "Saved " + file.getName()
                        + " (" + GemmaRuntime.formatSize(file.length()) + ")", 100));
            } catch (IOException | RuntimeException | LinkageError failure) {
                String detail = failure.getMessage();
                if (detail == null || detail.isEmpty()) detail = "Please choose the file again.";
                updates.postValue(new State(Phase.COPY_FAILED, "Import failed. " + detail, 0));
            }
        });
        return true;
    }

    private static final class CopyProgress implements ModelStore.Progress {
        long nextUpdate;

        @Override public void onProgress(long copied, long total) {
            // A typical model produces about 10,000 callbacks. Only rebind the
            // SESL preference card at most eight times per second.
            long now = SystemClock.uptimeMillis();
            if (now < nextUpdate) return;
            nextUpdate = now + 125;
            String text = "Copying " + GemmaRuntime.formatSize(copied);
            int percent = -1;
            if (total > 0) {
                percent = (int) Math.min(99, copied * 100 / total);
                text += " of " + GemmaRuntime.formatSize(total) + " (" + percent + "%)";
            }
            updates.postValue(new State(Phase.COPYING, text, percent));
        }
    }

    @MainThread static boolean startTest(Context context) {
        if (busy()) return false;
        Context app = context.getApplicationContext();
        updates.setValue(new State(Phase.TESTING,
                "Running a sample prompt. Gemma can take 10 to 60 seconds to load.", 0));
        worker.execute(() -> {
            String result;
            try {
                result = GemmaRuntime.test(app);
            } catch (RuntimeException | LinkageError failure) {
                result = "Run failed. " + failure.getMessage();
            }
            boolean failed = result == null || !result.contains("Latency: ");
            updates.postValue(new State(failed ? Phase.TEST_FAILED : Phase.TESTED, result, 0));
        });
        return true;
    }
}
