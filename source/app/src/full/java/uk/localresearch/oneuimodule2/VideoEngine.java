package uk.localresearch.oneuimodule2;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Pure-Java orchestrator for Gemini video generation.
 *
 * Guarantees:
 * - Never sends a second POST automatically (avoids double-billing).
 * - Persists pending interaction IDs and Google Files API IDs before polling or downloading.
 * - Reports the exact failed stage with short actionable messages and zero secret leakage.
 */
final class VideoEngine {
    static final long PENDING_TTL_MS = 24L * 60L * 60L * 1000L;
    static final int DEFAULT_MAX_POLLS = 6;
    static final long DEFAULT_POLL_DELAY_MS = 5000L;
    static final int DEFAULT_MAX_FILE_POLLS = 6;
    static final long DEFAULT_FILE_POLL_DELAY_MS = 3000L;

    static final class OversizedException extends IOException {
        OversizedException() { super("Response exceeded size limit"); }
    }

    static final class EmptyStreamException extends IOException {
        EmptyStreamException() { super("Empty response stream"); }
    }

    static final class HttpStatusException extends IOException {
        final int code;
        final String body;

        HttpStatusException(int code, String body) {
            super("HTTP " + code);
            this.code = code;
            this.body = body;
        }
    }

    static final class HttpReply {
        final int code;
        final String body;

        HttpReply(int code, String body) {
            this.code = code;
            this.body = body;
        }
    }

    static final class PendingJob {
        final String interactionId;
        final String fileId;
        final long createdAtMs;

        PendingJob(String interactionId, String fileId, long createdAtMs) {
            this.interactionId = interactionId;
            this.fileId = fileId;
            this.createdAtMs = createdAtMs;
        }

        boolean isExpired(long nowMs) {
            return createdAtMs <= 0L || nowMs < createdAtMs || (nowMs - createdAtMs) >= PENDING_TTL_MS;
        }

        boolean hasWork() {
            return (fileId != null && !fileId.isEmpty())
                    || (interactionId != null && !interactionId.isEmpty());
        }
    }

    static final class RunResult {
        final boolean ok;
        final VideoRequest.Outcome outcome;
        final VideoRequest.Stage stage;
        final String savedUri;
        final String userMessage;
        final PendingJob pending;

        private RunResult(boolean ok, VideoRequest.Outcome outcome, VideoRequest.Stage stage,
                          String savedUri, String userMessage, PendingJob pending) {
            this.ok = ok;
            this.outcome = outcome;
            this.stage = stage;
            this.savedUri = savedUri;
            this.userMessage = userMessage;
            this.pending = pending;
        }

        static RunResult success(String savedUri, String message) {
            return new RunResult(true, VideoRequest.Outcome.INLINE_VIDEO, VideoRequest.Stage.SAVE,
                    savedUri, message, null);
        }

        static RunResult failure(VideoRequest.Outcome outcome, VideoRequest.Stage stage,
                                 String message, PendingJob pending) {
            return new RunResult(false, outcome, stage, null, message, pending);
        }

        static RunResult fromParsedError(VideoRequest.ParsedResponse parsed,
                                         VideoRequest.Stage fallbackStage, PendingJob pending) {
            VideoRequest.Stage st = parsed.stage != null ? parsed.stage : fallbackStage;
            return new RunResult(false, parsed.outcome, st, null, parsed.userMessage, pending);
        }
    }

    interface Transport {
        HttpReply postJson(String url, String apiKey, byte[] body, int maxBytes) throws IOException;
        HttpReply getJson(String url, String apiKey, int maxBytes) throws IOException;
        long downloadToFile(String url, String apiKey, File out, long maxBytes) throws IOException;
    }

    interface VideoValidator {
        void validate(File file) throws IOException;
    }

    interface MediaPublisher {
        String publish(File file) throws IOException;
    }

    interface PendingStore {
        void save(PendingJob job);
        PendingJob load();
        void clear();
    }

    interface Sleeper {
        void sleep(long ms) throws InterruptedException;
    }

    interface Clock {
        long nowMs();
    }

    private final Transport transport;
    private final VideoValidator validator;
    private final MediaPublisher publisher;
    private final PendingStore pendingStore;
    private final Sleeper sleeper;
    private final Clock clock;
    private final int maxResponseBytes;
    private final long maxVideoBytes;
    private final int maxPolls;
    private final long pollDelayMs;
    private final int maxFilePolls;
    private final long filePollDelayMs;

    VideoEngine(Transport transport, VideoValidator validator, MediaPublisher publisher,
                PendingStore pendingStore, Sleeper sleeper) {
        this(transport, validator, publisher, pendingStore, sleeper, System::currentTimeMillis,
                VideoRequest.MAX_RESPONSE, VideoRequest.MAX_VIDEO_BYTES,
                DEFAULT_MAX_POLLS, DEFAULT_POLL_DELAY_MS,
                DEFAULT_MAX_FILE_POLLS, DEFAULT_FILE_POLL_DELAY_MS);
    }

    VideoEngine(Transport transport, VideoValidator validator, MediaPublisher publisher,
                PendingStore pendingStore, Sleeper sleeper, Clock clock,
                int maxResponseBytes, long maxVideoBytes,
                int maxPolls, long pollDelayMs,
                int maxFilePolls, long filePollDelayMs) {
        this.transport = transport;
        this.validator = validator;
        this.publisher = publisher;
        this.pendingStore = pendingStore;
        this.sleeper = sleeper;
        this.clock = clock;
        this.maxResponseBytes = maxResponseBytes;
        this.maxVideoBytes = maxVideoBytes;
        this.maxPolls = maxPolls;
        this.pollDelayMs = pollDelayMs;
        this.maxFilePolls = maxFilePolls;
        this.filePollDelayMs = filePollDelayMs;
    }

    RunResult generate(String apiKey, String prompt, String jpeg, boolean portrait, File workFile) {
        String key = apiKey == null ? "" : apiKey.trim();
        if (key.isEmpty()) {
            return RunResult.failure(VideoRequest.Outcome.INVALID_KEY, VideoRequest.Stage.PREPARE,
                    "Add your Gemini API key under My Collection.", null);
        }
        PendingJob previous = pendingStore.load();
        if (previous != null && previous.hasWork() && !previous.isExpired(clock.nowMs())) {
            return RunResult.failure(VideoRequest.Outcome.PENDING, VideoRequest.Stage.PREPARE,
                    "You already have a pending video. Check its status before starting another.", previous);
        }
        byte[] bodyBytes;
        try {
            bodyBytes = VideoRequest.body(prompt, jpeg, portrait).toString().getBytes(StandardCharsets.UTF_8);
        } catch (IllegalArgumentException badInput) {
            return RunResult.failure(VideoRequest.Outcome.INVALID_SCHEMA, VideoRequest.Stage.PREPARE,
                    "Request invalid: " + badInput.getMessage() + ". Nothing was sent.", null);
        } catch (Exception jsonError) {
            return RunResult.failure(VideoRequest.Outcome.INVALID_SCHEMA, VideoRequest.Stage.PREPARE,
                    "Request invalid: Could not build the request. Nothing was sent.", null);
        }

        HttpReply reply;
        try {
            reply = transport.postJson(VideoRequest.ENDPOINT, key, bodyBytes, maxResponseBytes);
        } catch (SocketTimeoutException timeout) {
            return RunResult.failure(VideoRequest.Outcome.TIMEOUT, VideoRequest.Stage.REQUEST,
                    "Request timed out waiting for Google. Check your Gemini API usage before retrying \u2014 no automatic retry was sent.",
                    null);
        } catch (OversizedException oversized) {
            return RunResult.failure(VideoRequest.Outcome.OVERSIZED, VideoRequest.Stage.RESPONSE,
                    "Response failed (too large): Google returned a response over the 32 MiB limit.", null);
        } catch (EmptyStreamException empty) {
            return RunResult.failure(VideoRequest.Outcome.MALFORMED_RESPONSE, VideoRequest.Stage.RESPONSE,
                    "Response failed (empty): Google returned an empty response.", null);
        } catch (InterruptedIOException interrupted) {
            return RunResult.failure(VideoRequest.Outcome.NETWORK_ERROR, VideoRequest.Stage.REQUEST,
                    "Request interrupted. Check your Gemini API usage before retrying \u2014 no automatic retry was sent.",
                    null);
        } catch (IOException network) {
            return RunResult.failure(VideoRequest.Outcome.NETWORK_ERROR, VideoRequest.Stage.REQUEST,
                    "Request failed (network): Could not reach Google. Check your connection and API usage before retrying.",
                    null);
        }

        if (reply == null) {
            return RunResult.failure(VideoRequest.Outcome.MALFORMED_RESPONSE, VideoRequest.Stage.RESPONSE,
                    "Response failed (empty): Google returned an empty response.", null);
        }
        if (reply.code < 200 || reply.code >= 300) {
            return RunResult.fromParsedError(VideoRequest.classifyHttpError(reply.code, reply.body),
                    VideoRequest.Stage.REQUEST, null);
        }

        VideoRequest.ParsedResponse parsed = VideoRequest.parseResponse(reply.body);
        if (parsed.outcome == VideoRequest.Outcome.PENDING) {
            if (parsed.interactionId == null) {
                return RunResult.fromParsedError(parsed, VideoRequest.Stage.POLLING, null);
            }
            PendingJob job = new PendingJob(parsed.interactionId, null, clock.nowMs());
            pendingStore.save(job);
            return pollInteractionAndFinish(key, parsed.interactionId, workFile, job);
        }
        if (parsed.outcome != VideoRequest.Outcome.INLINE_VIDEO
                && parsed.outcome != VideoRequest.Outcome.FILE_URI) {
            return RunResult.fromParsedError(parsed, VideoRequest.Stage.RESPONSE, null);
        }
        return deliverAndSave(key, parsed, workFile, null);
    }

    RunResult resumePending(String apiKey, File workFile) {
        String key = apiKey == null ? "" : apiKey.trim();
        if (key.isEmpty()) {
            return RunResult.failure(VideoRequest.Outcome.INVALID_KEY, VideoRequest.Stage.PREPARE,
                    "Add your Gemini API key under My Collection.", null);
        }
        PendingJob job = pendingStore.load();
        if (job == null || !job.hasWork() || job.isExpired(clock.nowMs())) {
            pendingStore.clear();
            return RunResult.failure(VideoRequest.Outcome.PENDING, VideoRequest.Stage.POLLING,
                    "No pending video job found.", null);
        }
        if (job.fileId != null && !job.fileId.isEmpty()) {
            return downloadValidateAndPublish(key, job.fileId, workFile, job);
        }
        String validId = VideoRequest.validInteractionId(job.interactionId);
        if (validId == null) {
            pendingStore.clear();
            return RunResult.failure(VideoRequest.Outcome.MALFORMED_RESPONSE, VideoRequest.Stage.POLLING,
                    "Pending job ID was invalid and has been cleared.", null);
        }
        return pollInteractionAndFinish(key, validId, workFile, job);
    }

    private RunResult pollInteractionAndFinish(String key, String interactionId,
                                               File workFile, PendingJob currentJob) {
        String url = VideoRequest.interactionUrl(interactionId);
        if (url == null) {
            pendingStore.clear();
            return RunResult.failure(VideoRequest.Outcome.MALFORMED_RESPONSE, VideoRequest.Stage.POLLING,
                    "Pending job ID was invalid and has been cleared.", null);
        }
        for (int attempt = 0; attempt < maxPolls; attempt++) {
            HttpReply reply;
            try {
                reply = transport.getJson(url, key, maxResponseBytes);
            } catch (SocketTimeoutException timeout) {
                return RunResult.failure(VideoRequest.Outcome.TIMEOUT, VideoRequest.Stage.POLLING,
                        "Status check timed out: Pending job saved. Tap Check pending video later \u2014 no new request was sent.",
                        currentJob);
            } catch (OversizedException oversized) {
                pendingStore.clear();
                return RunResult.failure(VideoRequest.Outcome.OVERSIZED, VideoRequest.Stage.POLLING,
                        "Status check failed (too large): Google returned a response over the 32 MiB limit.", null);
            } catch (EmptyStreamException empty) {
                return RunResult.failure(VideoRequest.Outcome.MALFORMED_RESPONSE, VideoRequest.Stage.POLLING,
                        "Status check returned an empty response. Pending job saved \u2014 try Check pending video again.",
                        currentJob);
            } catch (IOException network) {
                return RunResult.failure(VideoRequest.Outcome.NETWORK_ERROR, VideoRequest.Stage.POLLING,
                        "Status check failed (network): Pending job saved. Tap Check pending video later.",
                        currentJob);
            }

            if (reply == null) {
                return RunResult.failure(VideoRequest.Outcome.MALFORMED_RESPONSE, VideoRequest.Stage.POLLING,
                        "Status check returned an empty response. Pending job saved \u2014 try Check pending video again.",
                        currentJob);
            }
            if (reply.code < 200 || reply.code >= 300) {
                VideoRequest.ParsedResponse err = VideoRequest.classifyHttpError(reply.code, reply.body);
                boolean unrecoverable = reply.code == 400 || reply.code == 403 || reply.code == 404;
                if (unrecoverable) {
                    pendingStore.clear();
                    return RunResult.fromParsedError(err, VideoRequest.Stage.POLLING, null);
                }
                return RunResult.fromParsedError(err, VideoRequest.Stage.POLLING, currentJob);
            }

            VideoRequest.ParsedResponse parsed = VideoRequest.parseResponse(reply.body);
            if (parsed.outcome == VideoRequest.Outcome.INLINE_VIDEO
                    || parsed.outcome == VideoRequest.Outcome.FILE_URI) {
                return deliverAndSave(key, parsed, workFile, currentJob);
            }
            if (parsed.outcome != VideoRequest.Outcome.PENDING) {
                pendingStore.clear();
                return RunResult.fromParsedError(parsed, VideoRequest.Stage.POLLING, null);
            }

            if (attempt + 1 < maxPolls && pollDelayMs > 0L) {
                try {
                    sleeper.sleep(pollDelayMs);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return RunResult.failure(VideoRequest.Outcome.PENDING, VideoRequest.Stage.POLLING,
                            "Generation still pending at Google. Tap Check pending video later \u2014 no new request will be sent.",
                            currentJob);
                }
            }
        }
        return RunResult.failure(VideoRequest.Outcome.PENDING, VideoRequest.Stage.POLLING,
                "Generation still running at Google. Tap Check pending video in a moment \u2014 no new request will be sent.",
                currentJob);
    }

    private RunResult deliverAndSave(String key, VideoRequest.ParsedResponse parsed,
                                     File workFile, PendingJob activeJob) {
        if (parsed.outcome == VideoRequest.Outcome.FILE_URI) {
            PendingJob fileJob = new PendingJob(
                    parsed.interactionId != null ? parsed.interactionId
                            : (activeJob != null ? activeJob.interactionId : null),
                    parsed.fileId,
                    clock.nowMs());
            pendingStore.save(fileJob);
            return downloadValidateAndPublish(key, parsed.fileId, workFile, fileJob);
        }

        // Inline base64 video decode directly to disk.
        try {
            decodeBase64ToFile(parsed.videoBase64, workFile, maxVideoBytes);
        } catch (OversizedException oversized) {
            safeDelete(workFile);
            pendingStore.clear();
            return RunResult.failure(VideoRequest.Outcome.OVERSIZED, VideoRequest.Stage.DECODE,
                    "Decode failed (too large): Video exceeded the device size limit.", null);
        } catch (IllegalArgumentException | EmptyStreamException badData) {
            safeDelete(workFile);
            pendingStore.clear();
            return RunResult.failure(VideoRequest.Outcome.MALFORMED_RESPONSE, VideoRequest.Stage.DECODE,
                    "Decode failed (malformed video): Google returned invalid video data.", null);
        } catch (IOException io) {
            safeDelete(workFile);
            return RunResult.failure(VideoRequest.Outcome.FAILED_SAVE, VideoRequest.Stage.DECODE,
                    "Decode failed: Could not write temporary video file. Check free storage.", activeJob);
        }

        return validateAndPublish(workFile, activeJob);
    }

    private RunResult downloadValidateAndPublish(String key, String fileId,
                                                 File workFile, PendingJob fileJob) {
        String metaUrl = VideoRequest.fileMetadataUrl(fileId);
        String downloadUrl = VideoRequest.fileDownloadUrl(fileId);
        if (metaUrl == null || downloadUrl == null) {
            pendingStore.clear();
            return RunResult.failure(VideoRequest.Outcome.MALFORMED_RESPONSE, VideoRequest.Stage.DOWNLOAD,
                    "Download failed (invalid media link): Untrusted or malformed video link.", null);
        }

        boolean active = false;
        for (int attempt = 0; attempt < maxFilePolls; attempt++) {
            HttpReply meta;
            try {
                meta = transport.getJson(metaUrl, key, VideoRequest.MAX_ERROR_SNIPPET);
            } catch (SocketTimeoutException timeout) {
                return RunResult.failure(VideoRequest.Outcome.TIMEOUT, VideoRequest.Stage.DOWNLOAD,
                        "Download timed out: Tap Check pending video to retry the download without generating again.",
                        fileJob);
            } catch (IOException network) {
                return RunResult.failure(VideoRequest.Outcome.NETWORK_ERROR, VideoRequest.Stage.DOWNLOAD,
                        "Download failed: Could not check video file status. Tap Check pending video to retry.",
                        fileJob);
            }
            if (meta == null) {
                return RunResult.failure(VideoRequest.Outcome.MALFORMED_RESPONSE, VideoRequest.Stage.DOWNLOAD,
                        "Download failed (malformed): Could not read video file status from Google.", fileJob);
            }
            if (meta.code < 200 || meta.code >= 300) {
                VideoRequest.ParsedResponse err = VideoRequest.classifyHttpError(meta.code, meta.body);
                boolean unrecoverable = meta.code == 400 || meta.code == 403 || meta.code == 404;
                if (unrecoverable) {
                    pendingStore.clear();
                    return RunResult.fromParsedError(err, VideoRequest.Stage.DOWNLOAD, null);
                }
                return RunResult.fromParsedError(err, VideoRequest.Stage.DOWNLOAD, fileJob);
            }
            String state = VideoRequest.parseFileState(meta.body);
            if ("ACTIVE".equals(state)) {
                active = true;
                break;
            }
            if ("FAILED".equals(state)) {
                pendingStore.clear();
                return RunResult.failure(VideoRequest.Outcome.SERVER_ERROR, VideoRequest.Stage.DOWNLOAD,
                        "Download failed: Google could not prepare the video file.", null);
            }
            if (state == null) {
                return RunResult.failure(VideoRequest.Outcome.MALFORMED_RESPONSE, VideoRequest.Stage.DOWNLOAD,
                        "Download failed (malformed): Could not read video file status from Google.", fileJob);
            }
            if (attempt + 1 < maxFilePolls && filePollDelayMs > 0L) {
                try {
                    sleeper.sleep(filePollDelayMs);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return RunResult.failure(VideoRequest.Outcome.PENDING, VideoRequest.Stage.DOWNLOAD,
                            "Download pending: Video file is still processing at Google. Tap Check pending video shortly.",
                            fileJob);
                }
            }
        }
        if (!active) {
            return RunResult.failure(VideoRequest.Outcome.PENDING, VideoRequest.Stage.DOWNLOAD,
                    "Download pending: Video file is still processing at Google. Tap Check pending video shortly.",
                    fileJob);
        }

        try {
            long bytes = transport.downloadToFile(downloadUrl, key, workFile, maxVideoBytes);
            if (bytes <= 0L) {
                safeDelete(workFile);
                return RunResult.failure(VideoRequest.Outcome.MALFORMED_RESPONSE, VideoRequest.Stage.DOWNLOAD,
                        "Download failed (empty): Google returned an empty video file.", fileJob);
            }
        } catch (OversizedException oversized) {
            safeDelete(workFile);
            pendingStore.clear();
            return RunResult.failure(VideoRequest.Outcome.OVERSIZED, VideoRequest.Stage.DOWNLOAD,
                    "Download failed (too large): Video exceeded the size limit.", null);
        } catch (EmptyStreamException empty) {
            safeDelete(workFile);
            return RunResult.failure(VideoRequest.Outcome.MALFORMED_RESPONSE, VideoRequest.Stage.DOWNLOAD,
                    "Download failed (empty): Google returned an empty video file.", fileJob);
        } catch (HttpStatusException http) {
            safeDelete(workFile);
            VideoRequest.ParsedResponse err = VideoRequest.classifyHttpError(http.code, http.body);
            boolean unrecoverable = http.code == 400 || http.code == 403 || http.code == 404;
            if (unrecoverable) {
                pendingStore.clear();
                return RunResult.fromParsedError(err, VideoRequest.Stage.DOWNLOAD, null);
            }
            return RunResult.fromParsedError(err, VideoRequest.Stage.DOWNLOAD, fileJob);
        } catch (SocketTimeoutException timeout) {
            safeDelete(workFile);
            return RunResult.failure(VideoRequest.Outcome.TIMEOUT, VideoRequest.Stage.DOWNLOAD,
                    "Download timed out: Tap Check pending video to retry the download without generating again.",
                    fileJob);
        } catch (IOException network) {
            safeDelete(workFile);
            return RunResult.failure(VideoRequest.Outcome.NETWORK_ERROR, VideoRequest.Stage.DOWNLOAD,
                    "Download failed: Could not fetch the generated video. Tap Check pending video to retry.",
                    fileJob);
        }

        return validateAndPublish(workFile, fileJob);
    }

    private RunResult validateAndPublish(File workFile, PendingJob activeJob) {
        try {
            validator.validate(workFile);
        } catch (IOException invalidVideo) {
            safeDelete(workFile);
            pendingStore.clear();
            return RunResult.failure(VideoRequest.Outcome.FAILED_SAVE, VideoRequest.Stage.VALIDATE,
                    "Validation failed: Generated file was not a playable MP4. Nothing was saved.", null);
        }

        String savedUri;
        try {
            savedUri = publisher.publish(workFile);
            if (savedUri == null || savedUri.isEmpty()) {
                throw new IOException("Empty MediaStore URI");
            }
        } catch (IOException saveFailed) {
            return RunResult.failure(VideoRequest.Outcome.FAILED_SAVE, VideoRequest.Stage.SAVE,
                    "Save failed: Could not write the video to Gallery \u2192 OneUi Pro. Check free storage and try again.",
                    activeJob);
        }

        pendingStore.clear();
        return RunResult.success(savedUri, "Generated video saved in Gallery \u2192 OneUi Pro.");
    }

    /** Chunked strict base64 decoding straight to disk to avoid giant heap spikes. */
    static long decodeBase64ToFile(String base64, File out, long maxBytes) throws IOException {
        if (base64 == null) throw new IllegalArgumentException("Missing base64");
        Base64.Decoder decoder = Base64.getDecoder();
        char[] quad = new char[4];
        int qLen = 0;
        boolean sawPadding = false;
        long total = 0L;
        try (OutputStream fos = new FileOutputStream(out)) {
            int len = base64.length();
            for (int i = 0; i < len; i++) {
                char c = base64.charAt(i);
                if (c == '\r' || c == '\n' || c == ' ' || c == '\t') continue;
                if (sawPadding) {
                    throw new IllegalArgumentException("Unexpected data after base64 padding");
                }
                quad[qLen++] = c;
                if (qLen == 4) {
                    if (quad[2] == '=' || quad[3] == '=') sawPadding = true;
                    byte[] chunk = decoder.decode(new String(quad, 0, 4));
                    total += chunk.length;
                    if (total > maxBytes) throw new OversizedException();
                    fos.write(chunk);
                    qLen = 0;
                }
            }
            if (qLen != 0) throw new IllegalArgumentException("Truncated base64");
        }
        if (total == 0L) throw new EmptyStreamException();
        return total;
    }

    private static void safeDelete(File file) {
        if (file != null && file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }
}
