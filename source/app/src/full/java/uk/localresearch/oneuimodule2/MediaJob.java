package uk.localresearch.oneuimodule2;

import android.app.Application;
import android.net.Uri;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Retain one explicit action across rotation without retaining the Activity. */
public final class MediaJob extends AndroidViewModel {
    interface Task { String run(Application app) throws Exception; }
    final MutableLiveData<String> messages = new MutableLiveData<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    volatile boolean busy;
    volatile Uri saved;
    volatile boolean staged;
    Uri reference;
    boolean portrait = true;

    public MediaJob(Application app) { super(app); }

    void start(String progress, String error, Task task) { start(null,progress,error,task); }

    void start(AiTimeline.Kind kind, String progress, String error, Task task) {
        if (busy) return;
        saved = null;
        busy = true;
        messages.setValue(progress);
        worker.execute(() -> {
            String result;
            try (AiTimeline.Session session=AiTimeline.start(getApplication(),kind)) { result = task.run(getApplication()); }
            catch (java.net.SocketTimeoutException timeout) {
                result = "Request timed out. Check your usage before retrying \u2014 no automatic retry was sent.";
            } catch (Exception failed) { result = error; }
            String message = result;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                busy = false;
                messages.setValue(message);
            });
        });
    }

    @Override protected void onCleared() { worker.shutdownNow(); }
}
