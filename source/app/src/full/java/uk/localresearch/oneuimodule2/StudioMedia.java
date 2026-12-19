package uk.localresearch.oneuimodule2;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.provider.MediaStore;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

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

    static long transfer(InputStream in, OutputStream out, long max) throws IOException {
        if (in == null || out == null) throw new IOException();
        byte[] buf = new byte[64 * 1024];
        long total = 0;
        int n;
        while ((n = in.read(buf)) != -1) {
            total += n;
            if (total > max || Thread.currentThread().isInterrupted()) throw new IOException();
            out.write(buf, 0, n);
        }
        if (total == 0) throw new IOException();
        return total;
    }

    static void validateVideo(File file) throws IOException {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(file.getAbsolutePath());
            if (!"yes".equals(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO))
                    || Long.parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)) <= 0)
                throw new IOException();
        } finally { r.release(); }
    }

    static Uri publish(Context ctx, File file, String name, boolean video) throws IOException {
        if (video) validateVideo(file);
        ContentResolver resolver = ctx.getContentResolver();
        ContentValues fields = new ContentValues();
        fields.put(MediaStore.MediaColumns.IS_PENDING, 1);
        fields.put(MediaStore.MediaColumns.RELATIVE_PATH, (video ? "Movies" : "Pictures") + "/Features Unlocker");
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

    /** No redirect or retry. Sending a second POST could produce a second bill. */
    static String generate(Context ctx, String prompt, String image, boolean portrait, File file) throws Exception {
        String key = CollectionsKeyStore.readApiKey(ctx, "gemini");
        if (key == null || key.trim().isEmpty()) return "Add your Gemini API key under My Collection.";
        byte[] body = VideoRequest.body(prompt, image, portrait).toString().getBytes(StandardCharsets.UTF_8);
        HttpURLConnection conn = (HttpURLConnection) new URL(VideoRequest.ENDPOINT).openConnection();
        try {
            conn.setUseCaches(false);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestMethod("POST");
            conn.setFixedLengthStreamingMode(body.length);
            conn.setDoOutput(true);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(240000);
            conn.setRequestProperty("Content-Type","application/json");
            conn.setRequestProperty("x-goog-api-key", key.trim());
            try (OutputStream out = conn.getOutputStream()) { out.write(body); }
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) return VideoRequest.failure(code);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (InputStream in = conn.getInputStream()) {
                transfer(in, bytes, VideoRequest.MAX_RESPONSE);
            }
            String video = VideoRequest.video(new JSONObject(bytes.toString("UTF-8")));
            if (video == null) return "No video returned. Check model availability and Google’s content rules before retrying.";
            try (InputStream in = new android.util.Base64InputStream(
                         new ByteArrayInputStream(video.getBytes(StandardCharsets.US_ASCII)), android.util.Base64.DEFAULT);
                 FileOutputStream out = new FileOutputStream(file)) {
                transfer(in, out, VideoRequest.MAX_RESPONSE);
            }
            return null;
        } finally { conn.disconnect(); }
    }
}
