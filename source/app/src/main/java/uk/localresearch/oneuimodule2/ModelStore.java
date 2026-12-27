package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/** Copies a user-picked .litertlm model into app-private storage. No network. */
final class ModelStore {
    private ModelStore() {}
    private static final String STAGING_PREFIX = ".oneui-model-import-";

    interface Progress {
        void onProgress(long copied, long total);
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

    static boolean clear(Context c) {
        File f = current(c);
        if (f != null && f.isFile() && !f.delete()) return false;
        GemmaRuntime.release();
        SuggestionsConfig.prefs(c).edit().remove(SuggestionsConfig.K_MODEL_NAME).apply();
        return true;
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
            name = p == null ? "" : p;
        }
        // A generic Android picker can return any document. Never relabel it as a model.
        name = name.replace('\\', '_').replace('/', '_').trim();
        if (name.toLowerCase(Locale.ROOT).endsWith(".litertlm")) {
            name = name.substring(0, name.length() - ".litertlm".length()) + ".litertlm";
        }
        return name;
    }

    static long sizeOf(Context c, Uri uri) {
        try (Cursor cur = c.getContentResolver().query(uri, null, null, null, null)) {
            if (cur != null && cur.moveToFirst()) {
                int i = cur.getColumnIndex(OpenableColumns.SIZE);
                if (i >= 0 && !cur.isNull(i)) return cur.getLong(i);
            }
        } catch (Throwable ignored) {}
        return -1;
    }

    static File importUri(Context c, Uri uri, Progress progress) throws IOException {
        String name = displayName(c, uri);
        if (!name.endsWith(".litertlm") || name.equals(".litertlm")) {
            throw new IOException("Choose a .litertlm file, such as " + GemmaRuntime.RECOMMENDED_MODEL + ".");
        }
        long total = sizeOf(c, uri);
        if (total > GemmaRuntime.MAX_MODEL_BYTES) {
            throw new IOException("File is over the 5 GB limit. Use " + GemmaRuntime.RECOMMENDED_MODEL + ".");
        }
        File dir = modelsDir(c);
        // Only one import can run in this process. If Android killed the
        // previous process mid-copy, recover its staging space before checking
        // the free space for this attempt. Never sweep model files.
        File[] abandoned = dir.listFiles((folder, entry) ->
                entry.startsWith(STAGING_PREFIX) && entry.endsWith(".partial"));
        if (abandoned != null) {
            for (File temp : abandoned) if (temp.isFile()) temp.delete();
        }
        long free = dir.getUsableSpace();
        if (total > 0 && free > 0 && total + 200L * 1024 * 1024 > free) {
            throw new IOException("Not enough free storage to copy the model.");
        }

        // Stage beside the selected model. Never remove or truncate a working copy first.
        File pending = File.createTempFile(STAGING_PREFIX, ".partial", dir);
        try {
            long copied = 0;
            byte[] buf = new byte[256 * 1024];
            try (InputStream in = c.getContentResolver().openInputStream(uri);
                 FileOutputStream fos = new FileOutputStream(pending)) {
                if (in == null) throw new IOException("Could not open the file.");
                int n;
                while ((n = in.read(buf)) != -1) {
                    if (n == 0) throw new IOException("The file provider stopped responding. Try again.");
                    copied += n;
                    if (copied > GemmaRuntime.MAX_MODEL_BYTES) throw new IOException("File is over the 5 GB limit.");
                    if (total >= 0 && copied > total) throw new IOException("File size changed during import. Try again.");
                    fos.write(buf, 0, n);
                    if (progress != null) progress.onProgress(copied, total);
                }
                if (copied == 0 || (total >= 0 && copied != total)) {
                    throw new IOException("The file is empty or incomplete. Check the download and try again.");
                }
                fos.getFD().sync();
            }
            File dest = new File(dir, name);
            Files.move(pending.toPath(), dest.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            SuggestionsConfig.prefs(c).edit().putString(SuggestionsConfig.K_MODEL_NAME, name).apply();
            GemmaRuntime.release();
            return dest;
        } finally {
            if (pending.exists()) pending.delete();
        }
    }
}
