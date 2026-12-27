package uk.localresearch.oneuimodule2;

import android.app.Application;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.provider.OpenableColumns;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.fakes.RoboCursor;
import org.robolectric.shadows.ShadowContentResolver;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

/** Synthetic documents only. This exercises storage and the real SESL settings window, never inference. */
@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@org.robolectric.annotation.Config(sdk=35, application=Application.class, qualifiers="w344dp-h882dp-night-xhdpi")
public class ModelImportTest {
    private static final String NAME = "Sam.litertlm";
    private static final byte[] ORIGINAL = {1, 2, 3};
    private static final byte[] REPLACEMENT = {4, 5, 6, 7};
    private Application context;
    private File current;
    private ActivityController<SuggestionsSettingsActivity> window;

    @Before public void setup() throws Exception {
        context = RuntimeEnvironment.getApplication();
        current = new File(ModelStore.modelsDir(context), NAME);
        Files.write(current.toPath(), ORIGINAL);
        SuggestionsConfig.prefs(context).edit().putString(SuggestionsConfig.K_MODEL_NAME, NAME).commit();
    }

    @After public void close() {
        if (window != null) window.pause().stop().destroy();
    }

    private Uri document(String name, Long length, InputStream stream) {
        Uri uri = Uri.parse("content://test.documents/42");
        RoboCursor cursor = new RoboCursor();
        cursor.setColumnNames(Arrays.asList(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE));
        cursor.setResults(new Object[][]{{name, length}});
        ShadowContentResolver resolver = Shadows.shadowOf(context.getContentResolver());
        resolver.setCursor(uri, cursor);
        resolver.registerInputStream(uri, stream);
        return uri;
    }

    private void assertIntact() throws Exception {
        assertEquals(current, ModelStore.current(context));
        assertArrayEquals(ORIGINAL, Files.readAllBytes(current.toPath()));
        File[] partials = current.getParentFile().listFiles((dir, name) -> name.endsWith(".partial"));
        assertNotNull(partials);
        assertEquals(0, partials.length);
    }

    @Test public void invalidImportsDoNotReplaceTheCurrentModel() throws Exception {
        for (Long wrongSize : new Long[]{0L, 1L, 9L, GemmaRuntime.MAX_MODEL_BYTES + 1}) {
            Uri uri = document(NAME, wrongSize, new ByteArrayInputStream(REPLACEMENT));
            assertThrows(IOException.class, () -> ModelStore.importUri(context, uri, null));
            assertIntact();
        }
        Uri empty = document(NAME, null, new ByteArrayInputStream(new byte[0]));
        assertThrows(IOException.class, () -> ModelStore.importUri(context, empty, null));
        assertIntact();
        Uri text = document("Sam.txt", null, new ByteArrayInputStream(REPLACEMENT));
        assertThrows(IOException.class, () -> ModelStore.importUri(context, text, null));
        assertIntact();
    }

    @Test public void interruptedAndFailedRenameLeaveNoPartialCopies() throws Exception {
        Uri interrupted = document(NAME, null, new InputStream() {
            @Override public int read() throws IOException { throw new IOException("Read cancelled"); }
        });
        assertThrows(IOException.class, () -> ModelStore.importUri(context, interrupted, null));
        assertIntact();
        File blocker = new File(ModelStore.modelsDir(context), "reserved.litertlm");
        assertTrue(blocker.mkdir());
        Uri blocked = document(blocker.getName(), null, new ByteArrayInputStream(REPLACEMENT));
        assertThrows(IOException.class, () -> ModelStore.importUri(context, blocked, null));
        assertTrue(blocker.isDirectory());
        assertIntact();
    }

    @Test public void unknownProviderLengthMayStillReplaceTheFile() throws Exception {
        File dir = ModelStore.modelsDir(context);
        File orphan = File.createTempFile(".oneui-model-import-", ".partial", dir);
        File unrelated = File.createTempFile("Sam", ".partial", dir);
        Uri uri = document("Sam.LITERTLM", null, new ByteArrayInputStream(REPLACEMENT));
        assertEquals(current, ModelStore.importUri(context, uri, null));
        assertFalse(orphan.exists());
        assertTrue(unrelated.isFile());
        assertArrayEquals(REPLACEMENT, Files.readAllBytes(current.toPath()));
        assertEquals(current, ModelStore.current(context));
    }

    private void awaitCompletion() throws InterruptedException {
        for (int attempt = 0; attempt < 2000 && ModelJobs.busy(); attempt++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(5);
        }
        assertFalse("Model worker did not finish", ModelJobs.busy());
    }

    @Test public void failedCopyReleasesBusyStateForRetry() throws Exception {
        Uri truncated = document(NAME, 5L, new ByteArrayInputStream(REPLACEMENT));
        assertTrue(ModelJobs.startImport(context, truncated));
        awaitCompletion();
        assertEquals(ModelJobs.Phase.COPY_FAILED, ModelJobs.state().getValue().phase);
        assertIntact();
        Uri valid = document(NAME, 4L, new ByteArrayInputStream(REPLACEMENT));
        assertTrue(ModelJobs.startImport(context, valid));
        awaitCompletion();
        assertEquals(ModelJobs.Phase.SAVED, ModelJobs.state().getValue().phase);
        assertArrayEquals(REPLACEMENT, Files.readAllBytes(current.toPath()));
    }

    @Test public void foldingDuringImportRetainsOneCopyAndOneResult() throws Exception {
        CountDownLatch reading = new CountDownLatch(1);
        CountDownLatch resume = new CountDownLatch(1);
        Uri uri = document(NAME, 4L, new ByteArrayInputStream(REPLACEMENT) {
            @Override public synchronized int read(byte[] dst, int off, int len) {
                reading.countDown();
                try {
                    if (!resume.await(60, TimeUnit.SECONDS)) return -1;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return -1;
                }
                return super.read(dst, off, len);
            }
        });
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
        window = Robolectric.buildActivity(SuggestionsSettingsActivity.class).setup().visible();
        window.get().pushSubPage(new SuggestionsPrefsFragment.GemmaModelSubFragment(), "Gemma", "Local model");
        window.get().getSupportFragmentManager().executePendingTransactions();
        try {
            assertTrue(ModelJobs.startImport(window.get(), uri));
            assertTrue(reading.await(10, TimeUnit.SECONDS));
            assertTrue(window.get().importActive);
            Bundle saved = new Bundle();
            window.pause().saveInstanceState(saved).stop().destroy();
            window = null;
            RuntimeEnvironment.setQualifiers("w744dp-h844dp-night-xhdpi");
            window = Robolectric.buildActivity(SuggestionsSettingsActivity.class);
            window.create(saved).start().restoreInstanceState(saved).postCreate(saved).resume().visible();
            assertTrue(window.get().importActive);
            assertTrue(window.get().getSupportFragmentManager()
                    .findFragmentById(R.id.suggestions_fragment_container) instanceof SuggestionsPrefsFragment.GemmaModelSubFragment);
            assertFalse(ModelJobs.startImport(window.get(), uri));
            assertFalse(ModelJobs.startTest(window.get()));
            assertFalse(ModelJobs.remove(window.get()));
            assertArrayEquals(ORIGINAL, Files.readAllBytes(current.toPath()));
        } finally {
            resume.countDown();
            awaitCompletion();
        }
        assertFalse(window.get().importActive);
        assertEquals(ModelJobs.Phase.SAVED, ModelJobs.state().getValue().phase);
        assertFalse(ModelJobs.state().getValue().takeFeedback());
        assertArrayEquals(REPLACEMENT, Files.readAllBytes(current.toPath()));
        assertTrue(ModelJobs.remove(window.get()));
        assertNull(window.get().importMessage);
    }
}
