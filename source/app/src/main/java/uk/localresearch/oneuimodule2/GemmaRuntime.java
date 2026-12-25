package uk.localresearch.oneuimodule2;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Log;

import com.google.ai.edge.litertlm.Backend;
import com.google.ai.edge.litertlm.Content;
import com.google.ai.edge.litertlm.Contents;
import com.google.ai.edge.litertlm.Conversation;
import com.google.ai.edge.litertlm.ConversationConfig;
import com.google.ai.edge.litertlm.Engine;
import com.google.ai.edge.litertlm.EngineConfig;
import com.google.ai.edge.litertlm.Message;
import com.google.ai.edge.litertlm.SamplerConfig;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * On-device Gemma 4 via LiteRT-LM (com.google.ai.edge.litertlm:litertlm-android 0.20.0).
 * Local only: the model file is read from app-private storage, no network is used.
 * Engine is created lazily on a background thread (GPU first, CPU fallback), freed when
 * idle or on low memory. If anything fails or takes longer than INFER_TIMEOUT_MS the caller
 * falls back to the rules engine.
 */
final class GemmaRuntime {
    private GemmaRuntime() {}

    static final String LIB_CLASS = "com.google.ai.edge.litertlm.Engine";
    static final String LITERTLM_VERSION = "0.20.0";
    static final String RECOMMENDED_MODEL = "gemma-4-E2B-it.litertlm";
    static final String HF_REPO = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm";
    static final long MAX_MODEL_BYTES = 5L * 1000 * 1000 * 1000; // ~5 GB, refuse anything bigger
    static final long MIN_AVAIL_RAM_BYTES = 2_200_000_000L; // require >= 2.2 GB free RAM before loading Gemma
    static final long INFER_TIMEOUT_MS = 8000;
    static final long IDLE_RELEASE_MS = 60_000L; // release RAM/VRAM promptly after 60s idle
    static final int MAX_INFERENCES_PER_HOUR = 60;
    private static final String K_INFER_HITS = "gemma_infer_hits";

    /** Pure-Java free-memory gate so Gemma never starves System UI, Honeyboard, or SmartCapture. */
    static boolean hasEnoughMemory(long availMemBytes, boolean lowMemory) {
        return !lowMemory && availMemBytes >= MIN_AVAIL_RAM_BYTES;
    }

    /**
     * Pure-Java circuit breaker: trips after 2 consecutive timeouts/errors into a 15-minute
     * rules-only cooldown so a struggling GPU/model never freezes the phone repeatedly.
     */
    static final class CircuitBreaker {
        static final int FAILURE_THRESHOLD = 2;
        static final long COOLDOWN_MS = 15L * 60L * 1000L;

        private int consecutiveFailures;
        private long openUntilMs;

        synchronized void recordSuccess() {
            consecutiveFailures = 0;
            openUntilMs = 0L;
        }

        synchronized void recordFailure(long nowMs) {
            consecutiveFailures++;
            if (consecutiveFailures >= FAILURE_THRESHOLD) {
                openUntilMs = nowMs + COOLDOWN_MS;
                consecutiveFailures = 0;
            }
        }

        synchronized boolean isOpen(long nowMs) {
            return openUntilMs > nowMs;
        }

        synchronized long remainingCooldownMs(long nowMs) {
            return openUntilMs > nowMs ? (openUntilMs - nowMs) : 0L;
        }

        synchronized void reset() {
            consecutiveFailures = 0;
            openUntilMs = 0L;
        }
    }

    /**
     * Pure-Java close lifecycle guard so Engine and Conversation never race or double-close:
     * release requests arriving mid-generation are deferred until the active conversation closes.
     */
    static final class CloseGuard {
        private boolean generating;
        private boolean releaseDeferred;

        synchronized boolean beginGenerate() {
            if (generating) return false;
            generating = true;
            return true;
        }

        synchronized void endGenerate() {
            generating = false;
        }

        synchronized boolean isGenerating() {
            return generating;
        }

        /** True if the engine may close immediately; false if a generation is active (deferred). */
        synchronized boolean requestRelease() {
            if (generating) {
                releaseDeferred = true;
                return false;
            }
            releaseDeferred = false;
            return true;
        }

        synchronized boolean consumeDeferredRelease() {
            if (generating || !releaseDeferred) return false;
            releaseDeferred = false;
            return true;
        }

        synchronized void clearDeferred() {
            releaseDeferred = false;
        }

        static boolean closeOnce(AtomicBoolean closed) {
            return closed != null && closed.compareAndSet(false, true);
        }
    }

    private static final Object LOCK = new Object();
    private static final CloseGuard CLOSE_GUARD = new CloseGuard();
    private static final CircuitBreaker CIRCUIT = new CircuitBreaker();
    private static Thread daemonThread(Runnable r, String name) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        return t;
    }

    // All native LiteRT-LM operations (Engine init/close and Conversation create/send/close) share ONE daemon thread.
    private static final ExecutorService ENGINE_EXEC = Executors.newSingleThreadExecutor(r -> daemonThread(r, "gemma-engine"));
    private static final ScheduledExecutorService TIMER = Executors.newSingleThreadScheduledExecutor(r -> daemonThread(r, "gemma-idle"));

    private static Engine engine;
    private static String engineModelPath;
    private static String engineBackend = "none";
    private static volatile boolean gpuDemoted;
    private static boolean initInFlight;
    private static String lastError;
    private static long lastInitMs;
    private static ScheduledFuture<?> idleTask;

    static boolean isCircuitOpen() {
        return CIRCUIT.isOpen(System.currentTimeMillis());
    }

    static long circuitCooldownSec() {
        long ms = CIRCUIT.remainingCooldownMs(System.currentTimeMillis());
        return ms <= 0L ? 0L : ((ms + 999L) / 1000L);
    }

    static void resetCircuitBreaker() {
        CIRCUIT.reset();
        synchronized (LOCK) {
            gpuDemoted = false;
        }
    }

    static boolean isEngineLoaded() {
        synchronized (LOCK) {
            return engine != null;
        }
    }

    static boolean isInitInFlight() {
        synchronized (LOCK) {
            return initInFlight;
        }
    }

    static String activeBackend() {
        synchronized (LOCK) {
            return engineBackend != null ? engineBackend : "none";
        }
    }

    static long lastInitDurationMs() {
        synchronized (LOCK) {
            return lastInitMs;
        }
    }

    static String lastErrorMessage() {
        synchronized (LOCK) {
            return lastError;
        }
    }

    static void onBackendPreferenceChanged(String mode) {
        synchronized (LOCK) {
            if ("gpu".equals(mode) || "auto".equals(mode)) {
                gpuDemoted = false;
            }
        }
        release();
    }

    private static boolean hasEnoughMemory(Context c) {
        if (c == null) return true;
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return true;
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            return hasEnoughMemory(mi.availMem, mi.lowMemory);
        } catch (Throwable ignored) {
            return true;
        }
    }

    static final String SYSTEM_PROMPT =
            "You turn one phone notification into at most two helpful action suggestions. "
            + "Reply with JSON only, no prose and no code fences, exactly in this form: "
            + "{\"suggestions\":[{\"type\":\"...\",\"label\":\"...\",\"payload\":\"...\"}]}. "
            + "type must be one of: otp, calendar, parcel, call, navigate, reminder, link. "
            + "label is a short button title of at most 40 characters in British English. "
            + "payload: otp = the code digits only; calendar = event title, then a newline, then date and time as written; "
            + "parcel = the tracking URL if present, otherwise the tracking number; call = the phone number; "
            + "navigate = a street address or UK postcode copied exactly from the text, only if one is written there; "
            + "reminder = what to remember; link = a safe http(s) URL copied exactly from the text. "
            + "Never invent numbers, codes, addresses or URLs that are not in the notification. "
            + "Screenshots, system alerts, adverts and app status messages get no suggestions. "
            + "If nothing useful applies, reply {\"suggestions\":[]}.";

    static final String REPLY_SYSTEM_PROMPT =
            "You suggest replies for the phone's owner to send next in a chat. Write exactly 3 different short replies "
            + "in casual British English, like real texts from a friendly person in the UK: natural, warm, no formal sign-offs, "
            + "no hashtags, at most 15 words each. Mirror the other person's tone and energy, and only use emoji if they did. "
            + "Answer what was actually said in the latest messages. Pay attention to the current time and any travel or prep "
            + "time they mention, so never suggest a time that is already impossible. Never invent facts, plans, times, places, names, prices or "
            + "promises that are not in the conversation; if something is unknown, ask about it instead. "
            + "Make the three options genuinely different, for example one warm or enthusiastic, one that asks a natural follow-up "
            + "question, and one short and easy. If the latest message is a photo, video, sticker, GIF or voice note, react to that "
            + "naturally without claiming to know what it shows beyond any caption. If it is a reaction to one of the owner's "
            + "messages, a light acknowledgement is fine. Do not repeat their message back. "
            + "Reply with JSON only, no code fences: {\"replies\":[\"...\",\"...\",\"...\"]}";

    static boolean usable(Context c) { return libraryPresent() && pickModel(c) != null; }

    static boolean libraryPresent() {
        try {
            Class.forName(LIB_CLASS);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Picks the model to use. Prefers an E2B file, refuses anything over ~5 GB. */
    static File pickModel(Context c) {
        File chosen = ModelStore.current(c);
        if (chosen != null && chosen.length() <= MAX_MODEL_BYTES) return chosen;
        File[] files = ModelStore.modelsDir(c).listFiles((d, n) -> n.endsWith(".litertlm"));
        if (files == null) return null;
        File best = null;
        for (File f : files) {
            if (!f.isFile() || f.length() > MAX_MODEL_BYTES) continue;
            boolean e2b = f.getName().toLowerCase(Locale.ROOT).contains("e2b");
            if (best == null || (e2b && !best.getName().toLowerCase(Locale.ROOT).contains("e2b"))) best = f;
        }
        return best;
    }

    static String status(Context c) {
        StringBuilder sb = new StringBuilder();
        sb.append(libraryPresent()
                ? "LiteRT-LM " + LITERTLM_VERSION + " is bundled (on-device, no network). "
                : "LiteRT-LM is missing from this build, so the rules engine is used. ");
        File current = ModelStore.current(c);
        File use = pickModel(c);
        if (current != null && current.length() > MAX_MODEL_BYTES) {
            sb.append("Warning: imported file ").append(current.getName()).append(" is ")
                    .append(formatSize(current.length()))
                    .append(", too big for this phone (limit about 5 GB). It will not be loaded. Remove it and import ")
                    .append(RECOMMENDED_MODEL).append(". ");
        }
        if (use == null) {
            sb.append("No usable Gemma 4 model imported. Import ").append(RECOMMENDED_MODEL)
                    .append(" (about 2.58 GB, Apache 2.0) from Downloads.");
        } else {
            sb.append("Model: ").append(use.getName()).append(" (").append(formatSize(use.length())).append(").");
            if (!use.getName().toLowerCase(Locale.ROOT).contains("e2b")) {
                sb.append(" This is not the E2B file, so it may be slow.");
            }
        }
        synchronized (LOCK) {
            sb.append(" Engine: ");
            if (engine != null) sb.append("loaded on ").append(engineBackend).append(" in ").append(lastInitMs).append(" ms.");
            else if (initInFlight) sb.append("loading\u2026");
            else sb.append("not loaded (loads on first use).");
            if (isCircuitOpen()) {
                sb.append(" Safety pause active (").append(circuitCooldownSec()).append("s left, using instant rules).");
            }
            if (lastError != null) sb.append(" Last error: ").append(lastError);
        }
        return sb.toString();
    }

    /** Starts loading in the background if needed. Returns true if the engine is ready now. */
    static boolean ensureStarted(Context c) {
        if (!libraryPresent()) return false;
        if (CIRCUIT.isOpen(System.currentTimeMillis())) return false;
        final File model = pickModel(c);
        if (model == null) return false;
        final String path = model.getAbsolutePath();
        final String cacheDir = c.getCacheDir().getAbsolutePath();
        final String backendPref = SuggestionsConfig.gemmaBackend(c);
        synchronized (LOCK) {
            boolean backendMatches = engine != null && path.equals(engineModelPath)
                    && !("cpu".equals(backendPref) && "GPU".equals(engineBackend))
                    && !("auto".equals(backendPref) && gpuDemoted && "GPU".equals(engineBackend));
            if (backendMatches) {
                CLOSE_GUARD.clearDeferred();
                touch();
                return true;
            }
            if (initInFlight) return false;
            if (!hasEnoughMemory(c)) {
                lastError = "low-memory (< 2.2 GB free RAM)";
                record(c, "engine", "low-memory", 0);
                Log.w(SuggestionsConfig.TAG, "Skipping Gemma load due to low free RAM; using rules.");
                return false;
            }
            initInFlight = true;
        }
        ENGINE_EXEC.execute(() -> {
            closeEngineOnThread();
            load(path, cacheDir, backendPref);
        });
        return false;
    }

    private static void load(String path, String cacheDir, String backendPref) {
        long t0 = SystemClock.elapsedRealtime();
        Engine e = null;
        String used = null;
        String err = null;
        boolean forceCpu = "cpu".equals(backendPref) || ("auto".equals(backendPref) && gpuDemoted);
        if (!forceCpu) {
            try {
                e = new Engine(new EngineConfig(path, new Backend.GPU(), null, null, 2048, null, cacheDir));
                e.initialize();
                used = "GPU";
            } catch (Throwable gpuErr) {
                err = "GPU: " + shortMsg(gpuErr);
                if ("auto".equals(backendPref)) gpuDemoted = true;
                Log.w(SuggestionsConfig.TAG, "Gemma GPU init failed, trying CPU: " + gpuErr);
                try { if (e != null) e.close(); } catch (Throwable ignored) {}
                e = null;
            }
        }
        if (e == null) {
            try {
                e = new Engine(new EngineConfig(path, new Backend.CPU(), null, null, 2048, null, cacheDir));
                e.initialize();
                used = "CPU";
            } catch (Throwable cpuErr) {
                err = (err == null ? "" : err + "; ") + "CPU: " + shortMsg(cpuErr);
                Log.w(SuggestionsConfig.TAG, "Gemma CPU init failed: " + cpuErr);
                try { if (e != null) e.close(); } catch (Throwable ignored) {}
                e = null;
            }
        }
        synchronized (LOCK) {
            initInFlight = false;
            lastInitMs = SystemClock.elapsedRealtime() - t0;
            if (e != null) {
                engine = e;
                engineModelPath = path;
                engineBackend = used;
                lastError = used.equals("CPU") ? err : null;
                touch();
                Log.w(SuggestionsConfig.TAG, "Gemma loaded on " + used + " in " + lastInitMs + " ms (pref=" + backendPref + ")");
            } else {
                lastError = err;
            }
        }
    }

    /** Blocks until the engine is loaded or the timeout passes. Only call off the main thread. */
    static boolean waitReady(Context c, long timeoutMs) {
        long end = SystemClock.elapsedRealtime() + timeoutMs;
        while (SystemClock.elapsedRealtime() < end) {
            if (CIRCUIT.isOpen(System.currentTimeMillis())) return false;
            if (ensureStarted(c)) return true;
            synchronized (LOCK) { if (!initInFlight && engine == null && lastError != null) return false; }
            SystemClock.sleep(250);
        }
        return ensureStarted(c);
    }

    private static void touch() {
        if (idleTask != null) idleTask.cancel(false);
        idleTask = TIMER.schedule(GemmaRuntime::release, IDLE_RELEASE_MS, TimeUnit.MILLISECONDS);
    }

    /** Frees the engine and its memory on the engine thread, strictly after any active generation closes. */
    static void release() {
        synchronized (LOCK) {
            if (idleTask != null) { idleTask.cancel(false); idleTask = null; }
        }
        if (CLOSE_GUARD.requestRelease()) {
            ENGINE_EXEC.execute(GemmaRuntime::closeEngineOnThread);
        }
    }

    private static void closeEngineOnThread() {
        if (CLOSE_GUARD.isGenerating()) return;
        final Engine toClose;
        synchronized (LOCK) {
            toClose = engine;
            engine = null;
            engineModelPath = null;
            engineBackend = "none";
            if (idleTask != null) { idleTask.cancel(false); idleTask = null; }
        }
        if (toClose != null) {
            try { toClose.close(); } catch (Throwable ignored) {}
            Log.i(SuggestionsConfig.TAG, "Gemma engine released");
        }
    }

    static String buildPrompt(String pkg, String title, String text) {
        String now = new SimpleDateFormat("EEEE d MMMM yyyy, HH:mm", Locale.UK).format(new Date());
        return "Current time: " + now + "\n"
                + "App: " + clip(pkg, 80) + "\n"
                + "Title: " + clip(title, 200) + "\n"
                + "Text: " + clip(text, 800) + "\n"
                + "Return the JSON now.";
    }

    /** Runs one prompt with a hard timeout. Returns raw model text, or throws. */
    static String runNote(String system, String note) throws Exception {
        try {
            String result = run(system, note, 45000L, 0.1);
            CIRCUIT.recordSuccess();
            return result;
        } catch (Exception | LinkageError failure) {
            CIRCUIT.recordFailure(System.currentTimeMillis());
            throw failure;
        }
    }

    static String run(final String prompt, long timeoutMs) throws Exception {
        return run(SYSTEM_PROMPT, prompt, timeoutMs, 0.1);
    }

    static String run(final String system, final String prompt, long timeoutMs, final double temperature) throws Exception {
        synchronized (LOCK) {
            if (engine == null) throw new IllegalStateException("engine not loaded");
            CLOSE_GUARD.clearDeferred();
            touch();
        }
        final AtomicReference<Conversation> holder = new AtomicReference<>();
        Future<String> f = ENGINE_EXEC.submit(() -> {
            final Engine e;
            synchronized (LOCK) {
                e = engine;
                if (e == null) throw new IllegalStateException("engine not loaded");
            }
            if (!CLOSE_GUARD.beginGenerate()) throw new IllegalStateException("generation already active");
            Conversation conv = null;
            AtomicBoolean convClosed = new AtomicBoolean(false);
            try {
                ConversationConfig cfg = new ConversationConfig(
                        Contents.Companion.of(system),
                        new ArrayList<Message>(),
                        new ArrayList<>(),
                        temperature <= 0.15 ? new SamplerConfig(1, 0.95, temperature, 0)
                                : new SamplerConfig(40, 0.95, temperature, (int) (System.nanoTime() & 0x7fffffff)));
                conv = e.createConversation(cfg);
                holder.set(conv);
                Message m = conv.sendMessage(prompt);
                return textOf(m);
            } finally {
                holder.set(null);
                if (conv != null && CloseGuard.closeOnce(convClosed)) {
                    try { conv.close(); } catch (Throwable ignored) {}
                }
                CLOSE_GUARD.endGenerate();
                if (CLOSE_GUARD.consumeDeferredRelease()) {
                    closeEngineOnThread();
                }
            }
        });
        try {
            return f.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (TimeoutException te) {
            Conversation conv = holder.get();
            if (conv != null) { try { conv.cancelProcess(); } catch (Throwable ignored) {} }
            synchronized (LOCK) {
                if ("GPU".equals(engineBackend)) {
                    gpuDemoted = true;
                }
            }
            if (CLOSE_GUARD.requestRelease()) {
                ENGINE_EXEC.execute(GemmaRuntime::closeEngineOnThread);
            }
            // Never interrupt the native JNI thread via f.cancel(true); let ENGINE_EXEC finish closing conv and releasing engine cleanly.
            throw te;
        }
    }

    static String textOf(Message m) {
        if (m == null) return "";
        StringBuilder sb = new StringBuilder();
        try {
            for (Content c : m.getContents().getContents()) {
                if (c instanceof Content.Text) sb.append(((Content.Text) c).getText());
            }
        } catch (Throwable ignored) {}
        if (sb.length() == 0) return String.valueOf(m);
        return sb.toString();
    }

    /**
     * Model suggestions for one notification, or null to fall back to rules.
     * Caller has already checked the master toggle, allowlist, quiet hours and charge-only.
     */
    static List<Suggestion> infer(Context c, String pkg, String title, String text) {
        try {
            if (!libraryPresent()) return null;
            if (CIRCUIT.isOpen(System.currentTimeMillis())) {
                record(c, "actions", "circuit-open", 0);
                return null;
            }
            if (SuggestionsConfig.isSystemNoise(pkg, null, title, text, false)) return new ArrayList<>();
            if (!ensureStarted(c)) return null; // loading in background or low RAM, rules for now
            if (!inferenceBudget(c)) return null;
            long t0 = SystemClock.elapsedRealtime();
            String raw = run(buildPrompt(pkg, title, text), INFER_TIMEOUT_MS);
            CIRCUIT.recordSuccess();
            List<Suggestion> out = parse(raw, pkg, title + "\n" + text);
            record(c, "actions", out == null ? "rejected" : "ok:" + out.size(), SystemClock.elapsedRealtime() - t0);
            if (out == null) Log.w(SuggestionsConfig.TAG, "Gemma output rejected, using rules");
            return out;
        } catch (TimeoutException te) {
            CIRCUIT.recordFailure(System.currentTimeMillis());
            record(c, "actions", "timeout", INFER_TIMEOUT_MS);
            Log.w(SuggestionsConfig.TAG, "Gemma timed out after " + INFER_TIMEOUT_MS + " ms, using rules");
            return null;
        } catch (Throwable t) {
            CIRCUIT.recordFailure(System.currentTimeMillis());
            synchronized (LOCK) { lastError = "infer: " + shortMsg(t); }
            record(c, "actions", "error", 0);
            Log.w(SuggestionsConfig.TAG, "Gemma infer failed: " + t);
            return null;
        }
    }

    static final long REPLY_TIMEOUT_MS = 12000;

    /** Three reply drafts for a chat, or null. Waits up to waitMs for the engine to load. */
    static List<String> inferReplies(Context c, NotifContext x, long waitMs) {
        try {
            if (!usable(c)) return null;
            if (CIRCUIT.isOpen(System.currentTimeMillis())) {
                record(c, "replies", "circuit-open", 0);
                return null;
            }
            if (!waitReady(c, waitMs)) { record(c, "replies", "engine-not-ready", 0); return null; }
            if (!inferenceBudget(c)) { record(c, "replies", "hourly-cap", 0); return null; }
            long t0 = SystemClock.elapsedRealtime();
            String raw = run(REPLY_SYSTEM_PROMPT, buildReplyPrompt(x), REPLY_TIMEOUT_MS, 0.7);
            CIRCUIT.recordSuccess();
            List<String> out = parseReplies(raw, x.allText(), lastIncoming(x));
            record(c, "replies", out == null ? "rejected" : "ok:" + out.size(), SystemClock.elapsedRealtime() - t0);
            return out;
        } catch (TimeoutException te) {
            CIRCUIT.recordFailure(System.currentTimeMillis());
            record(c, "replies", "timeout", REPLY_TIMEOUT_MS);
            return null;
        } catch (Throwable t) {
            CIRCUIT.recordFailure(System.currentTimeMillis());
            synchronized (LOCK) { lastError = "replies: " + shortMsg(t); }
            record(c, "replies", "error", 0);
            return null;
        }
    }

    static String lastIncoming(NotifContext x) {
        for (int i = x.messages.size() - 1; i >= 0; i--) {
            NotifContext.Msg m = x.messages.get(i);
            if (m.sender != null) return m.text == null ? "" : m.text;
        }
        return x.text;
    }

    static String buildReplyPrompt(NotifContext x) {
        String now = new SimpleDateFormat("EEEE d MMMM yyyy, HH:mm", Locale.UK).format(new Date());
        StringBuilder sb = new StringBuilder();
        sb.append("Current time: ").append(now).append("\n");
        sb.append("App: ").append(x.appLabel).append("\n");
        sb.append(x.isGroup ? "Group chat: " : "Chat with: ").append(clip(x.who(), 80)).append("\n");
        if (x.selfName != null && x.selfName.length() > 0) sb.append("The owner appears as: ").append(clip(x.selfName, 40)).append("\n");
        sb.append("Recent messages (oldest first, \"Me\" is the owner):\n").append(x.transcript());
        sb.append("Write the JSON with 3 replies now.");
        return sb.toString();
    }

    private static final java.util.regex.Pattern DIGITS = java.util.regex.Pattern.compile("\\d{3,}");
    private static final java.util.regex.Pattern URLISH = java.util.regex.Pattern.compile("(?i)(https?://|www\\.)\\S+");
    private static final java.util.regex.Pattern AI_TALK = java.util.regex.Pattern.compile(
            "(?i)\\b(as an ai|language model|i'?m an ai|i cannot|i can't help|reply \\d|option \\d)\\b");

    /** Strict reply validation. Null means nothing usable. */
    static List<String> parseReplies(String raw, String context, String lastIncoming) {
        if (raw == null) return null;
        String s = raw.trim();
        JSONArray arr = null;
        try {
            int a = s.indexOf('{'), b = s.lastIndexOf('}');
            if (a >= 0 && b > a) {
                JSONObject o = new JSONObject(s.substring(a, b + 1));
                arr = o.optJSONArray("replies");
            }
            if (arr == null) {
                int a2 = s.indexOf('['), b2 = s.lastIndexOf(']');
                if (a2 >= 0 && b2 > a2) arr = new JSONArray(s.substring(a2, b2 + 1));
            }
        } catch (Throwable t) {
            return null;
        }
        if (arr == null) return null;
        String ctx = context == null ? "" : context;
        String ctxDigits = ctx.replaceAll("[^0-9]", " ");
        String last = lastIncoming == null ? "" : lastIncoming.trim().toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < arr.length() && out.size() < 3; i++) {
            Object v = arr.opt(i);
            if (!(v instanceof String)) continue;
            String r = ((String) v).replaceAll("[\\r\\n]+", " ").replaceAll("\\s+", " ").trim();
            r = r.replaceAll("^[\"'“”‘’]+|[\"'“”‘’]+$", "").trim();
            if (r.length() < 1 || r.length() > 140) continue;
            if (AI_TALK.matcher(r).find()) continue;
            java.util.regex.Matcher u = URLISH.matcher(r);
            boolean bad = false;
            while (u.find()) if (!ctx.contains(u.group())) { bad = true; break; }
            java.util.regex.Matcher d = DIGITS.matcher(r);
            while (!bad && d.find()) if (!ctxDigits.contains(d.group())) bad = true;
            if (bad) continue;
            String key = r.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", "").trim();
            if (key.length() == 0 && r.codePointCount(0, r.length()) > 3) continue;
            if (!last.isEmpty() && r.toLowerCase(Locale.ROOT).equals(last)) continue;
            if (!seen.add(key.isEmpty() ? r : key)) continue;
            out.add(r);
        }
        return out.isEmpty() ? null : out;
    }

    // ---- small status file so results can be checked without logcat (no message content) ----
    static void record(Context c, String kind, String result, long ms) {
        try {
            JSONObject o = new JSONObject();
            synchronized (LOCK) {
                o.put("backend", engineBackend);
                o.put("initMs", lastInitMs);
                o.put("lastError", lastError == null ? "" : lastError);
            }
            o.put("kind", kind);
            o.put("result", result);
            o.put("ms", ms);
            o.put("t", System.currentTimeMillis());
            java.io.File f = new java.io.File(c.getFilesDir(), "gemma-status.json");
            JSONArray arr;
            try {
                arr = new JSONArray(new String(java.nio.file.Files.readAllBytes(f.toPath()), java.nio.charset.StandardCharsets.UTF_8));
            } catch (Throwable t) { arr = new JSONArray(); }
            JSONArray kept = new JSONArray();
            for (int i = Math.max(0, arr.length() - 29); i < arr.length(); i++) kept.put(arr.get(i));
            kept.put(o);
            java.nio.file.Files.write(f.toPath(), kept.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            Log.w(SuggestionsConfig.TAG, "gemma " + kind + " " + result + " " + ms + "ms backend=" + o.optString("backend"));
        } catch (Throwable ignored) {}
    }

    private static synchronized boolean inferenceBudget(Context c) {
        SharedPreferences p = SuggestionsConfig.prefs(c);
        long now = System.currentTimeMillis();
        JSONArray kept = new JSONArray();
        try {
            JSONArray arr = new JSONArray(p.getString(K_INFER_HITS, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                long t = arr.optLong(i, 0);
                if (now - t < 3600_000L) kept.put(t);
            }
        } catch (Throwable ignored) {}
        if (kept.length() >= MAX_INFERENCES_PER_HOUR) return false;
        kept.put(now);
        p.edit().putString(K_INFER_HITS, kept.toString()).apply();
        return true;
    }

    /** Strict validation against the schema. Returns null if invalid (fall back to rules). */
    static List<Suggestion> parse(String raw, String pkg, String source) {
        if (raw == null) return null;
        String s = raw.trim();
        int a = s.indexOf('{');
        int b = s.lastIndexOf('}');
        if (a < 0 || b <= a) return null;
        s = s.substring(a, b + 1);
        JSONArray arr;
        try {
            JSONObject root = new JSONObject(s);
            arr = root.optJSONArray("suggestions");
            if (arr == null) return null;
        } catch (Throwable t) {
            return null;
        }
        List<Suggestion> out = new ArrayList<>();
        String src = source == null ? "" : source;
        String srcDigits = src.replaceAll("[^0-9]", "");
        for (int i = 0; i < arr.length() && out.size() < 2; i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String type = o.optString("type", "").trim().toLowerCase(Locale.ROOT);
            String label = clip(o.optString("label", "").trim(), 40);
            String payload = o.optString("payload", "").trim();
            if (payload.length() == 0 || payload.length() > 400) continue;
            if (label.length() == 0) label = defaultLabel(type);
            // v2.9: never "Add to calendar" for something that already comes from a calendar app
            if (("calendar".equals(type) || "event".equals(type)) && CalendarGate.isCalendarSource(pkg, null)) continue;
            Suggestion sug = toSuggestion(type, label, payload, pkg, src, srcDigits);
            if (sug != null) out.add(sug);
        }
        return out; // empty list = model says nothing useful; caller falls back to rules
    }

    private static Suggestion toSuggestion(String type, String label, String payload, String pkg,
                                           String src, String srcDigits) {
        switch (type) {
            case "otp": {
                String code = payload.replaceAll("[^0-9]", "");
                if (code.length() < 4 || code.length() > 8 || !srcDigits.contains(code)) return null;
                return new Suggestion("otp", "Copy verification code", code, "Copy code", "copy", code, pkg, pkg + "|otp|" + code);
            }
            case "copy": {
                if (payload.length() > 64 || SysUiPayload.hasUnsafeScheme(payload)) return null;
                String code = payload.replaceAll("[^0-9]", "");
                if (code.length() >= 4 && code.length() <= 8 && code.equals(payload) && srcDigits.contains(code)) {
                    return new Suggestion("otp", "Copy verification code", code, "Copy code", "copy", code, pkg, pkg + "|otp|" + code);
                }
                if (!src.contains(payload)) return null;
                return new Suggestion("copy", label, payload, label, "copy", payload, pkg, pkg + "|copy|" + payload.hashCode());
            }
            case "call":
            case "dial": {
                String num = payload.replaceAll("[^0-9+]", "");
                if (num.length() < 7 || !srcDigits.contains(num.replace("+", "").replaceFirst("^44", ""))) return null;
                return new Suggestion("call", label, num, "Call", "dial", num, pkg, pkg + "|dial|" + num);
            }
            case "parcel": {
                boolean url = payload.startsWith("https://") || payload.startsWith("http://");
                if (url && (!ProactiveSuggestionExtractor.isSafeHttpUrl(payload) || !src.contains(payload))) return null;
                if (!url && !src.replaceAll("\\s+", "").contains(payload.replaceAll("\\s+", ""))) return null;
                if (!PARCEL_CUE.matcher(src).find()) return null;
                return new Suggestion("parcel", label, payload, url ? "Open tracking" : "Copy details",
                        url ? "view_url" : "copy", payload, pkg, pkg + "|parcel|" + payload.hashCode());
            }
            case "link":
            case "view_url": {
                if (!ProactiveSuggestionExtractor.isSafeHttpUrl(payload) || !src.contains(payload)) return null;
                return new Suggestion("link", label, payload, label, "view_url", payload, pkg,
                        pkg + "|link|" + payload.hashCode());
            }
            case "calendar":
            case "event":
                if (!TIME_CUE.matcher(src).find()) return null;
                return new Suggestion("calendar", label, payload.replace('\n', ' '), "Add event", "calendar",
                        payload, pkg, pkg + "|cal|" + payload.hashCode());
            case "navigate":
            case "route": {
                // Maps only for a real address or postcode that is written in the notification.
                String inSrc = SuggestionRules.addressIn(src);
                String inPayload = SuggestionRules.addressIn(payload);
                if (inSrc == null || inPayload == null) return null;
                if (!src.toLowerCase(Locale.ROOT).replaceAll("\\s+", "").contains(inPayload.toLowerCase(Locale.ROOT).replaceAll("\\s+", ""))) return null;
                return new Suggestion("navigate", label, payload, "Open Maps", "navigate", payload, pkg,
                        pkg + "|nav|" + payload.hashCode());
            }
            case "reminder":
                if (!REMINDER_CUE.matcher(src).find()) return null;
                return new Suggestion("reminder", label, payload, "Remind me", "reminder", payload, pkg,
                        pkg + "|rem|" + payload.hashCode());
            default:
                return null;
        }
    }

    private static final java.util.regex.Pattern TIME_CUE = java.util.regex.Pattern.compile(
            "(?i)\\b(today|tonight|tomorrow|monday|tuesday|wednesday|thursday|friday|saturday|sunday|mon|tue|wed|thu|fri|sat|sun|"
            + "jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec|next week|\\d{1,2}(:|\\.)\\d{2}|\\d{1,2}\\s?(am|pm)|\\d{1,2}(st|nd|rd|th))\\b");
    private static final java.util.regex.Pattern REMINDER_CUE = java.util.regex.Pattern.compile(
            "(?i)\\b(remind|don't forget|do not forget|remember to|due|deadline|expires?|renew|by (today|tomorrow|monday|tuesday|wednesday|thursday|friday|saturday|sunday))\\b");
    private static final java.util.regex.Pattern PARCEL_CUE = java.util.regex.Pattern.compile(
            "(?i)\\b(parcel|package|delivery|delivered|courier|shipment|shipped|dispatched|tracking|order)\\b");

    private static String defaultLabel(String type) {
        switch (type) {
            case "otp": return "Copy verification code";
            case "copy": return "Copy details";
            case "call":
            case "dial": return "Call back";
            case "parcel": return "Parcel update";
            case "link":
            case "view_url": return "Open link";
            case "calendar":
            case "event": return "Add to calendar";
            case "navigate":
            case "route": return "Navigate";
            case "reminder": return "Set a reminder";
            case "reply": return "Suggested reply";
            default: return "Suggestion";
        }
    }

    /** For the Test Gemma button. Runs off the main thread. */
    static String test(Context c) {
        StringBuilder sb = new StringBuilder();
        if (!libraryPresent()) return "LiteRT-LM is not in this build.";
        if (isCircuitOpen()) {
            return "Safety pause active (" + circuitCooldownSec()
                    + "s remaining after repeated timeouts/errors). Tap Reset safety pause or switch to CPU Safe Mode to retry.";
        }
        File model = pickModel(c);
        if (model == null) return "No usable model. " + status(c);
        sb.append("Model: ").append(model.getName()).append(" (").append(formatSize(model.length())).append(")\n");
        long t0 = SystemClock.elapsedRealtime();
        boolean ready = waitReady(c, 120_000);
        long tReady = SystemClock.elapsedRealtime() - t0;
        synchronized (LOCK) {
            sb.append("Engine: ").append(ready ? "ready on " + engineBackend : "NOT ready")
                    .append(" after ").append(tReady).append(" ms (load ").append(lastInitMs).append(" ms)\n");
            if (lastError != null) sb.append("Note: ").append(lastError).append("\n");
        }
        if (!ready) return sb.toString();
        String prompt = buildPrompt("com.royalmail.app", "Your parcel is out for delivery",
                "Hi Sam, parcel RR123456785GB will arrive today between 13:00 and 15:00. Track at https://www.royalmail.com/track-your-item#/tracking-results/RR123456785GB");
        long t1 = SystemClock.elapsedRealtime();
        try {
            String raw = run(prompt, 30_000);
            long ms = SystemClock.elapsedRealtime() - t1;
            List<Suggestion> parsed = parse(raw, "com.royalmail.app", prompt);
            sb.append("Latency: ").append(ms).append(" ms\n");
            sb.append("Valid JSON suggestions: ").append(parsed == null ? "no (would fall back to rules)" : parsed.size()).append("\n");
            if (parsed != null) for (Suggestion s : parsed) sb.append(" - ").append(s.type).append(": ").append(s.title).append(" -> ").append(s.actionData).append("\n");
            sb.append("Raw output:\n").append(raw);
        } catch (Throwable t) {
            sb.append("Run failed after ").append(SystemClock.elapsedRealtime() - t1).append(" ms: ").append(shortMsg(t));
        }
        return sb.toString();
    }

    private static String shortMsg(Throwable t) {
        String m = t.getMessage();
        String s = t.getClass().getSimpleName() + (m == null ? "" : ": " + m);
        return s.length() > 300 ? s.substring(0, 300) : s;
    }

    private static String clip(String s, int n) {
        if (s == null) return "";
        String t = s.replaceAll("\\s+", " ").trim();
        return t.length() <= n ? t : t.substring(0, n);
    }

    static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        if (bytes < 1024L * 1024 * 1024) return String.format(Locale.UK, "%.1f MB", bytes / (1024.0 * 1024));
        return String.format(Locale.UK, "%.2f GB", bytes / (1024.0 * 1024 * 1024));
    }
}
