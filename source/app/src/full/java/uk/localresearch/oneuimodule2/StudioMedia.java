package uk.localresearch.oneuimodule2;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.provider.MediaStore;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** App-private work files. Make a MediaStore entry visible only after a successful export. */
final class StudioMedia {
    private StudioMedia() {}

    static Bitmap photo(Context ctx, Uri uri) throws IOException {
        if (!"content".equals(uri.getScheme())) throw new IOException();
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.getContentResolver(), uri),
                (decoder, info, source) -> {
                    int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                    double ratio = Math.min(1.0, 1600.0 / Math.max(w,h));
                    decoder.setTargetSize(Math.max(1,(int)(w*ratio)),Math.max(1,(int)(h*ratio)));
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    decoder.setTargetColorSpace(android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.SRGB));
                });
    }

    private static final String PENDING_PREFS = "studio_video_job";
    private static final String KEY_INTERACTION_ID = "interaction_id";
    private static final String KEY_FILE_ID = "file_id";
    private static final String KEY_CREATED_AT = "created_at";

    static long transfer(InputStream in, OutputStream out, long max) throws IOException {
        if (in == null || out == null) throw new IOException("Missing stream");
        byte[] buf = new byte[64 * 1024];
        long total = 0;
        int n;
        while ((n = in.read(buf)) != -1) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("Interrupted");
            total += n;
            if (total > max) throw new VideoEngine.OversizedException();
            out.write(buf, 0, n);
        }
        if (total == 0) throw new VideoEngine.EmptyStreamException();
        return total;
    }

    static void validateVideo(File file) throws IOException {
        if (file == null || !file.isFile() || file.length() <= 0L) {
            throw new IOException("Empty video file");
        }
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(file.getAbsolutePath());
            String hasVideo = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO);
            String durText = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (!"yes".equals(hasVideo) || durText == null) {
                throw new IOException("Invalid video metadata");
            }
            long durationMs;
            try {
                durationMs = Long.parseLong(durText);
            } catch (NumberFormatException invalid) {
                throw new IOException("Invalid video duration", invalid);
            }
            if (durationMs <= 0L) {
                throw new IOException("Zero-duration video");
            }
        } catch (RuntimeException badMedia) {
            throw new IOException("Unreadable video file", badMedia);
        } finally {
            try {
                r.release();
            } catch (IOException ignored) {
                // Best-effort cleanup.
            }
        }
    }

    static Uri publish(Context ctx, File file, String name, boolean video) throws IOException {
        if (video) validateVideo(file);
        ContentResolver resolver = ctx.getContentResolver();
        ContentValues fields = new ContentValues();
        fields.put(MediaStore.MediaColumns.IS_PENDING, 1);
        fields.put(MediaStore.MediaColumns.RELATIVE_PATH, (video ? "Movies" : "Pictures") + "/OneUi Pro");
        fields.put(MediaStore.MediaColumns.MIME_TYPE, video ? "video/mp4" : "image/webp");
        fields.put(MediaStore.MediaColumns.DISPLAY_NAME, name + "-" + System.currentTimeMillis()
                + (video ? ".mp4" : ".webp"));
        Uri uri = resolver.insert(video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                : MediaStore.Images.Media.EXTERNAL_CONTENT_URI, fields);
        if (uri == null) throw new IOException();
        boolean complete = false;
        try {
            try (InputStream in = new FileInputStream(file); OutputStream out = resolver.openOutputStream(uri)) {
                transfer(in, out, file.length());
            }
            fields.clear();
            fields.put(MediaStore.MediaColumns.IS_PENDING, 0);
            if (resolver.update(uri, fields, null, null) != 1) throw new IOException();
            complete = true;
            return uri;
        } finally {
            if (!complete) resolver.delete(uri, null, null);
        }
    }

    static String jpeg(Context context, Uri source) throws IOException {
        if (source == null) return null;
        Bitmap image = photo(context, source);
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            if (!image.compress(Bitmap.CompressFormat.JPEG, 88, bytes)) throw new IOException();
            return android.util.Base64.encodeToString(bytes.toByteArray(), android.util.Base64.NO_WRAP);
        } finally {
            image.recycle();
        }
    }

    private static String readBoundedSnippet(InputStream in, int maxBytes) {
        if (in == null) return "";
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buf = new byte[2048];
        int total = 0;
        try (InputStream stream = in) {
            int n;
            while (total < maxBytes && (n = stream.read(buf, 0, Math.min(buf.length, maxBytes - total))) != -1) {
                bytes.write(buf, 0, n);
                total += n;
            }
        } catch (IOException ignored) {
            return "";
        }
        return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
    }

    private static final class HttpTransport implements VideoEngine.Transport {
        @Override
        public VideoEngine.HttpReply postJson(String url, String apiKey, byte[] body, int maxBytes) throws IOException {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            try {
                conn.setUseCaches(false);
                conn.setInstanceFollowRedirects(false);
                conn.setRequestMethod("POST");
                conn.setFixedLengthStreamingMode(body.length);
                conn.setDoOutput(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(240000);
                conn.setRequestProperty("Content-Type", "application/json");
                if (VideoRequest.shouldSendApiKey(url)) {
                    conn.setRequestProperty("x-goog-api-key", apiKey);
                }
                try (OutputStream out = conn.getOutputStream()) {
                    out.write(body);
                }
                int code = conn.getResponseCode();
                if (code < 200 || code >= 300) {
                    return new VideoEngine.HttpReply(code, readBoundedSnippet(conn.getErrorStream(), VideoRequest.MAX_ERROR_SNIPPET));
                }
                long contentLength = conn.getContentLengthLong();
                if (contentLength > maxBytes) throw new VideoEngine.OversizedException();
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                try (InputStream in = conn.getInputStream()) {
                    transfer(in, bytes, maxBytes);
                }
                return new VideoEngine.HttpReply(code, new String(bytes.toByteArray(), StandardCharsets.UTF_8));
            } finally {
                conn.disconnect();
            }
        }

        @Override
        public VideoEngine.HttpReply getJson(String url, String apiKey, int maxBytes) throws IOException {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            try {
                conn.setUseCaches(false);
                conn.setInstanceFollowRedirects(false);
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(60000);
                if (VideoRequest.shouldSendApiKey(url)) {
                    conn.setRequestProperty("x-goog-api-key", apiKey);
                }
                int code = conn.getResponseCode();
                if (code < 200 || code >= 300) {
                    return new VideoEngine.HttpReply(code, readBoundedSnippet(conn.getErrorStream(), VideoRequest.MAX_ERROR_SNIPPET));
                }
                long contentLength = conn.getContentLengthLong();
                if (contentLength > maxBytes) throw new VideoEngine.OversizedException();
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                try (InputStream in = conn.getInputStream()) {
                    transfer(in, bytes, maxBytes);
                }
                return new VideoEngine.HttpReply(code, new String(bytes.toByteArray(), StandardCharsets.UTF_8));
            } finally {
                conn.disconnect();
            }
        }

        @Override
        public long downloadToFile(String url, String apiKey, File out, long maxBytes) throws IOException {
            String currentUrl = url;
            for (int redirects = 0; redirects <= 2; redirects++) {
                HttpURLConnection conn = (HttpURLConnection) new URL(currentUrl).openConnection();
                try {
                    conn.setUseCaches(false);
                    conn.setInstanceFollowRedirects(false);
                    conn.setRequestMethod("GET");
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(120000);
                    // Never send the API key to redirected storage hosts.
                    if (VideoRequest.shouldSendApiKey(currentUrl)) {
                        conn.setRequestProperty("x-goog-api-key", apiKey);
                    }
                    int code = conn.getResponseCode();
                    if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                        String location = conn.getHeaderField("Location");
                        if (redirects == 2 || !VideoRequest.isSafeDownloadRedirect(location)) {
                            throw new IOException("Unsafe or excessive download redirect");
                        }
                        currentUrl = location.trim();
                        continue;
                    }
                    if (code < 200 || code >= 300) {
                        throw new VideoEngine.HttpStatusException(code,
                                readBoundedSnippet(conn.getErrorStream(), VideoRequest.MAX_ERROR_SNIPPET));
                    }
                    long contentLength = conn.getContentLengthLong();
                    if (contentLength > maxBytes) throw new VideoEngine.OversizedException();
                    try (InputStream in = conn.getInputStream();
                         FileOutputStream fos = new FileOutputStream(out)) {
                        return transfer(in, fos, maxBytes);
                    }
                } finally {
                    conn.disconnect();
                }
            }
            throw new IOException("Excessive download redirects");
        }
    }

    private static VideoEngine.PendingStore pendingStore(Context ctx) {
        SharedPreferences prefs = ctx.getApplicationContext().getSharedPreferences(PENDING_PREFS, Context.MODE_PRIVATE);
        return new VideoEngine.PendingStore() {
            @Override
            public void save(VideoEngine.PendingJob job) {
                if (job == null || !job.hasWork()) {
                    clear();
                    return;
                }
                SharedPreferences.Editor ed = prefs.edit();
                if (job.interactionId != null && !job.interactionId.isEmpty()) {
                    ed.putString(KEY_INTERACTION_ID, job.interactionId);
                } else {
                    ed.remove(KEY_INTERACTION_ID);
                }
                if (job.fileId != null && !job.fileId.isEmpty()) {
                    ed.putString(KEY_FILE_ID, job.fileId);
                } else {
                    ed.remove(KEY_FILE_ID);
                }
                ed.putLong(KEY_CREATED_AT, job.createdAtMs).commit();
            }

            @Override
            public VideoEngine.PendingJob load() {
                String interactionId = prefs.getString(KEY_INTERACTION_ID, null);
                String fileId = prefs.getString(KEY_FILE_ID, null);
                long createdAt = prefs.getLong(KEY_CREATED_AT, 0L);
                VideoEngine.PendingJob job = new VideoEngine.PendingJob(interactionId, fileId, createdAt);
                if (!job.hasWork() || job.isExpired(System.currentTimeMillis())) {
                    if (interactionId != null || fileId != null || createdAt != 0L) clear();
                    return null;
                }
                return job;
            }

            @Override
            public void clear() {
                prefs.edit().clear().commit();
            }
        };
    }

    static VideoEngine.PendingJob loadPendingJob(Context ctx) {
        return pendingStore(ctx).load();
    }

    static void clearPendingJob(Context ctx) {
        pendingStore(ctx).clear();
    }

    private static VideoEngine buildEngine(Context ctx) {
        Context app = ctx.getApplicationContext();
        return new VideoEngine(
                new HttpTransport(),
                StudioMedia::validateVideo,
                file -> publish(app, file, "Gemini", true).toString(),
                pendingStore(app),
                Thread::sleep);
    }

    static final class EditFailure extends Exception {
        EditFailure(String message) { super(message); }
    }

    static Uri editPhoto(Context ctx, String prompt, String jpeg) throws Exception {
        String key = CollectionsKeyStore.readApiKey(ctx, "gemini");
        if (key == null || key.isEmpty()) throw new EditFailure("Add a Gemini key in OneUi Pro.");
        byte[] request = GalleryImage.request(prompt, jpeg).toString().getBytes(StandardCharsets.UTF_8);
        VideoEngine.HttpReply reply = new HttpTransport().postJson(GalleryImage.URL, key, request, GalleryImage.MAX_REPLY);
        if (reply.code != 200) throw new EditFailure(GalleryImage.problem(reply.code));
        byte[] result = GalleryImage.result(reply.body);
        if (result == null || result.length == 0) throw new EditFailure("No image came back. Check Google usage before trying again.");
        android.graphics.BitmapFactory.Options info = new android.graphics.BitmapFactory.Options();
        info.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeByteArray(result,0,result.length,info);
        if (info.outWidth <= 0 || info.outHeight <= 0 || (long)info.outWidth * info.outHeight > 12_000_000L)
            throw new EditFailure("Google returned an unreadable or oversized image.");
        File out = File.createTempFile("photo-", ".webp", ctx.getCacheDir());
        try {
            Bitmap image = android.graphics.BitmapFactory.decodeByteArray(result,0,result.length);
            if (image == null) throw new EditFailure("Could not read the image from Google.");
            try (FileOutputStream stream = new FileOutputStream(out)) {
                if (!image.compress(Bitmap.CompressFormat.WEBP_LOSSLESS,100,stream)) throw new IOException();
            } finally {
                image.recycle();
            }
            return publish(ctx,out,"Gemini",false);
        } finally { out.delete(); }
    }

    private static final java.util.concurrent.atomic.AtomicBoolean videoBusy =
            new java.util.concurrent.atomic.AtomicBoolean();

    private static VideoEngine.RunResult alreadyRunning() {
        return VideoEngine.RunResult.failure(VideoRequest.Outcome.PENDING, VideoRequest.Stage.PREPARE,
                "A video is already running. Check its progress before starting another.",null);
    }

    /** Single POST (never auto-retried). Tracks pending interaction/file IDs for safe recovery. */
    static VideoEngine.RunResult generateAndPublish(Context ctx, String prompt, String image,
                                                    boolean portrait, File file) {
        if (!videoBusy.compareAndSet(false,true)) return alreadyRunning();
        try {
            String key = CollectionsKeyStore.readApiKey(ctx, "gemini");
            return buildEngine(ctx).generate(key, prompt, image, portrait, file);
        } finally { videoBusy.set(false); }
    }

    /** Read-only recovery of an existing pending interaction or file download (never sends POST). */
    static VideoEngine.RunResult resumePendingAndPublish(Context ctx, File file) {
        if (!videoBusy.compareAndSet(false,true)) return alreadyRunning();
        try {
            String key = CollectionsKeyStore.readApiKey(ctx, "gemini");
            return buildEngine(ctx).resumePending(key, file);
        } finally { videoBusy.set(false); }
    }
}
