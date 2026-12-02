package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/** Copies a user-picked .litertlm model into app-private storage. No network. */
final class ModelStore {
    private ModelStore() {}

    interface Progress {
        void onProgress(long copied, long total);
        void onDone(File file);
        void onError(String message);
    }

    static File modelsDir(Context c) {
        File d = new File(c.getFilesDir(), "models");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    static File current(Context c) {
        String name = SuggestionsConfig.prefs(c).getString(SuggestionsConfig.K_MODEL_NAME, null);
        if (name == null || name.length() == 0) {
            File[] files = modelsDir(c).listFiles((dir, n) -> n.endsWith(".litertlm") || n.endsWith(".task"));
            if (files != null && files.length > 0) return files[0];
            return null;
        }
        File f = new File(modelsDir(c), name);
        return f.isFile() ? f : null;
    }

    static void clear(Context c) {
        GemmaRuntime.release();
        File f = current(c);
        if (f != null && f.isFile()) f.delete();
        SuggestionsConfig.prefs(c).edit().remove(SuggestionsConfig.K_MODEL_NAME).apply();
    }

    static String displayName(Context c, Uri uri) {
        String name = null;
        try (Cursor cur = c.getContentResolver().query(uri, null, null, null, null)) {
            if (cur != null && cur.moveToFirst()) {
                int i = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) name = cur.getString(i);
            }
        } catch (Throwable ignored) {}
        if (name == null || name.length() == 0) {
            String p = uri.getLastPathSegment();
            name = p == null ? "model.litertlm" : p;
        }
        // Keep the name in the models folder, no path separators
        name = name.replace('\\', '_').replace('/', '_');
        if (!name.endsWith(".litertlm") && !name.endsWith(".task")) name = name + ".litertlm";
        return name;
    }

    static long sizeOf(Context c, Uri uri) {
        try (Cursor cur = c.getContentResolver().query(uri, null, null, null, null)) {
            if (cur != null && cur.moveToFirst()) {
                int i = cur.getColumnIndex(OpenableColumns.SIZE);
                if (i >= 0) return cur.getLong(i);
            }
        } catch (Throwable ignored) {}
        return -1;
    }

    static void importUri(Context c, Uri uri, Progress cb) {
        File out = null;
        try {
            String name = displayName(c, uri);
            long total = sizeOf(c, uri);
            if (total > GemmaRuntime.MAX_MODEL_BYTES) {
                throw new IllegalStateException("File is " + GemmaRuntime.formatSize(total)
                        + ", too big for on-device use (limit about 5 GB). Use " + GemmaRuntime.RECOMMENDED_MODEL + ".");
            }
            if (!name.endsWith(".litertlm")) {
                throw new IllegalStateException("Only .litertlm files work with LiteRT-LM. Use " + GemmaRuntime.RECOMMENDED_MODEL + ".");
            }
            long free = modelsDir(c).getUsableSpace();
            if (total > 0 && free > 0 && total + 200L * 1024 * 1024 > free) {
                throw new IllegalStateException("Not enough free storage to copy the model.");
            }
            GemmaRuntime.release();
            out = new File(modelsDir(c), name + ".partial");
            long copied = 0;
            byte[] buf = new byte[256 * 1024];
            try (InputStream in = c.getContentResolver().openInputStream(uri);
                 FileOutputStream fos = new FileOutputStream(out)) {
                if (in == null) throw new IllegalStateException("Could not open the file");
                int n;
                while ((n = in.read(buf)) >= 0) {
                    if (n == 0) continue;
                    fos.write(buf, 0, n);
                    copied += n;
                    if (copied > GemmaRuntime.MAX_MODEL_BYTES) throw new IllegalStateException("File is over the 5 GB limit");
                    if (cb != null) cb.onProgress(copied, total);
                }
                fos.flush();
            }
            File dest = new File(modelsDir(c), name);
            if (dest.exists()) dest.delete();
            if (!out.renameTo(dest)) {
                throw new IllegalStateException("Could not finish saving the model file");
            }
            SuggestionsConfig.prefs(c).edit().putString(SuggestionsConfig.K_MODEL_NAME, name).apply();
            if (cb != null) cb.onDone(dest);
        } catch (Throwable t) {
            if (out != null && out.exists()) out.delete();
            if (cb != null) cb.onError(t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage());
        }
    }
}
