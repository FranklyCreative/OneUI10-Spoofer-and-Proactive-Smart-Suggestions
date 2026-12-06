package uk.localresearch.oneuimodule2;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Pure-Java crash-loop circuit breaker for System UI Headline hooks.
 * If com.android.systemui restarts 3+ times inside 30 seconds while Headline is enabled,
 * Headline hooks automatically bypass into safe mode so the screen can never get stuck flashing.
 */
final class SysUiCrashGuard {
    private SysUiCrashGuard() {}

    static final long WINDOW_MS = 30_000L;
    static final int THRESHOLD = 3;
    static final int MAX_KEEP = 8;
    static final String STATE_PATH = "/data/user_de/0/com.android.systemui/cache/oneui10_hl_starts.txt";
    private static final long RM_TIMEOUT_SEC = 10L;

    static List<Long> parse(String text) {
        List<Long> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        for (String line : text.split("\n")) {
            String t = line.trim();
            if (t.isEmpty()) continue;
            try {
                long v = Long.parseLong(t);
                if (v > 0L) out.add(v);
            } catch (NumberFormatException ignored) {}
        }
        return out;
    }

    static String serialize(List<Long> timestamps) {
        if (timestamps == null || timestamps.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Long v : timestamps) {
            if (v != null && v > 0L) sb.append(v).append('\n');
        }
        return sb.toString();
    }

    static List<Long> pruneAndAppend(List<Long> previousMs, long nowMs, long windowMs, int maxKeep) {
        List<Long> out = new ArrayList<>();
        long cutoff = nowMs - Math.max(1000L, windowMs);
        if (previousMs != null) {
            for (Long ts : previousMs) {
                if (ts != null && ts >= cutoff && ts <= nowMs + 5000L) {
                    out.add(ts);
                }
            }
        }
        out.add(nowMs);
        while (out.size() > Math.max(1, maxKeep)) {
            out.remove(0);
        }
        return out;
    }

    static boolean isCrashLoop(List<Long> recentStartsMs, long nowMs, long windowMs, int threshold) {
        if (recentStartsMs == null || threshold <= 0) return false;
        long cutoff = nowMs - Math.max(1000L, windowMs);
        int count = 0;
        for (Long ts : recentStartsMs) {
            if (ts != null && ts >= cutoff && ts <= nowMs + 5000L) {
                count++;
            }
        }
        return count >= threshold;
    }

    /** Records a System UI Headline startup attempt and returns true if safe-mode bypass should trigger. */
    static boolean recordAndCheckBypass(File stateFile, long nowMs) {
        if (stateFile == null) return false;
        try {
            String prev = readUtf8(stateFile);
            List<Long> updated = pruneAndAppend(parse(prev), nowMs, WINDOW_MS, MAX_KEEP);
            writeUtf8(stateFile, serialize(updated));
            return isCrashLoop(updated, nowMs, WINDOW_MS, THRESHOLD);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Pure-Java check whether the given state file records a recent crash-loop bypass cluster. */
    static boolean isPausedFile(File stateFile) {
        if (stateFile == null || !stateFile.exists() || !stateFile.canRead()) return false;
        List<Long> starts = parse(readUtf8(stateFile));
        if (starts.size() < THRESHOLD) return false;
        long latest = 0L;
        for (Long ts : starts) {
            if (ts != null && ts > latest) latest = ts;
        }
        return latest > 0L && isCrashLoop(starts, latest, WINDOW_MS, THRESHOLD);
    }

    /** Read-only check whether System UI Headline safe-mode pause is active. Never invokes su. */
    static boolean isPaused(Context ctx) {
        try {
            if (isPausedFile(new File(STATE_PATH))) return true;
            if (ctx != null) {
                File local = new File(ctx.getCacheDir(), "oneui10_hl_starts.txt");
                if (isPausedFile(local)) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    /** Pure-Java helper that removes or empties a crash-guard state file. */
    static boolean clearPauseFile(File stateFile) {
        if (stateFile == null) return false;
        try {
            if (!stateFile.exists()) return true;
            if (stateFile.delete()) return true;
            writeUtf8(stateFile, "");
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Clears System UI Headline crash-loop pause state. Call only on explicit user action. */
    static void clearPause(Context ctx) {
        clearPauseFile(new File(STATE_PATH));
        if (ctx != null) {
            try {
                clearPauseFile(new File(ctx.getCacheDir(), "oneui10_hl_starts.txt"));
            } catch (Throwable ignored) {}
            Process p = null;
            try {
                p = new ProcessBuilder("su", "-c", "rm -f '" + STATE_PATH + "'")
                        .redirectErrorStream(true).start();
                final Process proc = p;
                try { proc.getOutputStream().close(); } catch (Throwable ignored) {}
                Thread drainer = new Thread(() -> {
                    try (InputStream is = proc.getInputStream()) {
                        byte[] buf = new byte[256];
                        while (is.read(buf) != -1) { /* drain */ }
                    } catch (Throwable ignored) {}
                }, "crashguard-rm");
                drainer.setDaemon(true);
                drainer.start();
                boolean finished = proc.waitFor(RM_TIMEOUT_SEC, TimeUnit.SECONDS);
                if (!finished) {
                    proc.destroyForcibly();
                }
                try { drainer.join(1000L); } catch (InterruptedException ignored) {}
            } catch (Throwable ignored) {
                if (p != null) { try { p.destroyForcibly(); } catch (Throwable ignored2) {} }
            } finally {
                if (p != null) {
                    try { p.getInputStream().close(); } catch (Throwable ignored) {}
                    try { p.getOutputStream().close(); } catch (Throwable ignored) {}
                    try { p.getErrorStream().close(); } catch (Throwable ignored) {}
                    if (p.isAlive()) { try { p.destroyForcibly(); } catch (Throwable ignored) {} }
                }
            }
        }
    }

    private static String readUtf8(File f) {
        if (!f.exists() || !f.canRead()) return "";
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[512];
            int n;
            int total = 0;
            while ((n = fis.read(buf)) > 0 && total < 4096) {
                out.write(buf, 0, n);
                total += n;
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static void writeUtf8(File f, String content) {
        try {
            File parent = f.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            try (FileOutputStream fos = new FileOutputStream(f, false)) {
                fos.write(content.getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {}
    }
}
