package uk.localresearch.oneuimodule2;

import android.content.Context;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Built-in manager for the Camera Assistant flashlight fix (v2.1).
 * Read-only status checks never call su (zero surprise root prompts on launch).
 * Supports zero-reboot LIVE bind-mount in the global mount namespace so DirtyFrag /
 * temporary root stays 100% intact, plus optional persistent KernelSU/Magisk boot module install.
 */
final class TorchFixHelper {
    private TorchFixHelper() {}

    static final String MODULE_ID = "camera_feature_flashlight";
    static final String ZIP_FILENAME = "camera_feature_flashlight-v2.1.zip";
    static final String CAMERA_FEATURE_PATH = "/system/cameradata/camera-feature.xml";
    static final String LIVE_PATCH_PATH = "/data/local/tmp/camera-feature-torchfix.xml";
    static final String PREV_MOUNT_BACKUP_PATH = "/data/local/tmp/camera-feature-prev.xml";
    static final String FLAG_NAME = "SUPPORT_CAMERA_ASSISTANT_FLASHLIGHT";
    static final String OPEN_GATE_MAP_1920 = "BACK_CAMCORDER_RESOLUTION_FEATURE_MAP_1920X1440";
    static final String OPEN_GATE_NORMAL_LENS = "BACK_CAMERA_OPEN_GATE_RESOLUTION_NORMAL_LENS";
    static final String OPEN_GATE_NORMAL_RES = "1920x1440";

    static final class TorchStatus {
        final boolean xmlExists;
        final boolean flagPresent;
        final boolean bindMounted;

        TorchStatus(boolean xmlExists, boolean flagPresent, boolean bindMounted) {
            this.xmlExists = xmlExists;
            this.flagPresent = flagPresent;
            this.bindMounted = bindMounted;
        }

        String shortLabel() {
            if (bindMounted && flagPresent) return "Active (live bind-mounted)";
            if (flagPresent) return "Active in ROM";
            if (xmlExists) return "Ready to apply (no reboot)";
            return "Camera XML not found";
        }
    }

    static final class ActionResult {
        final boolean ok;
        final boolean rootAvailable;
        final String manager;
        final String message;

        ActionResult(boolean ok, boolean rootAvailable, String manager, String message) {
            this.ok = ok;
            this.rootAvailable = rootAvailable;
            this.manager = manager;
            this.message = message;
        }
    }

    /** Pure-Java check whether camera-feature.xml declares SUPPORT_CAMERA_ASSISTANT_FLASHLIGHT="true". */
    static boolean hasFlashlightFlag(String xmlText) {
        if (xmlText == null || xmlText.isEmpty()) return false;
        int idx = xmlText.indexOf(FLAG_NAME);
        while (idx >= 0) {
            int lineStart = xmlText.lastIndexOf('\n', idx);
            int lineEnd = xmlText.indexOf('\n', idx);
            String line = xmlText.substring(lineStart < 0 ? 0 : lineStart + 1,
                    lineEnd < 0 ? xmlText.length() : lineEnd);
            if (line.contains("name=\"" + FLAG_NAME + "\"") && line.contains("value=\"true\"")) {
                return true;
            }
            idx = xmlText.indexOf(FLAG_NAME, idx + FLAG_NAME.length());
        }
        return false;
    }

    /** Pure-Java check whether camera-feature.xml enables 1920x1440 Open Gate for the rear normal lens. */
    public static boolean hasOpenGateFlags(String xmlText) {
        if (xmlText == null || xmlText.isEmpty()) return false;
        return hasLocalEntryValue(xmlText, OPEN_GATE_MAP_1920, "true")
                && hasLocalEntryValue(xmlText, OPEN_GATE_NORMAL_LENS, OPEN_GATE_NORMAL_RES);
    }

    private static boolean hasLocalEntryValue(String xmlText, String name, String expectedValue) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("<local\\b[^>]*>", java.util.regex.Pattern.DOTALL)
                .matcher(xmlText);
        String nameAttr = "name=\"" + name + "\"";
        String valAttr = "value=\"" + expectedValue + "\"";
        while (m.find()) {
            String tag = m.group();
            if (tag.contains(nameAttr) && tag.contains(valAttr)) return true;
        }
        return false;
    }

    /** Pure-Java XML patcher inserting SUPPORT_CAMERA_ASSISTANT_FLASHLIGHT="true" before </resources>. */
    static String patchCameraFeatureXml(String xmlText) {
        return patchCameraFeatureXml(xmlText, false);
    }

    /**
     * Pure-Java merged camera-feature.xml patcher for the single bind-mount.
     * Always ensures SUPPORT_CAMERA_ASSISTANT_FLASHLIGHT="true". When includeOpenGate is true,
     * flips existing BACK_CAMCORDER_RESOLUTION_FEATURE_MAP_1920X1440 value="false" -> "true"
     * (preserving all attributes) and inserts/fills BACK_CAMERA_OPEN_GATE_RESOLUTION_NORMAL_LENS="1920x1440".
     * Never modifies FRONT_* entries and never fabricates 4000X3000 or 4080X3060 entries.
     */
    public static String patchCameraFeatureXml(String xmlText, boolean includeOpenGate) {
        if (xmlText == null || xmlText.isEmpty()) return null;
        int closeIdx = xmlText.lastIndexOf("</resources>");
        if (closeIdx < 0) return null;

        String out = xmlText;
        StringBuilder inserts = new StringBuilder();
        if (!hasFlashlightFlag(out)) {
            inserts.append("    <local name=\"").append(FLAG_NAME).append("\" value=\"true\"/>\n");
        }
        if (includeOpenGate) {
            java.util.regex.Matcher m1920 = java.util.regex.Pattern
                    .compile("(<local\\b[^>]*\\bname=\"" + OPEN_GATE_MAP_1920 + "\"[^>]*\\bvalue=\")false(\"[^>]*/>)")
                    .matcher(out);
            if (m1920.find()) {
                out = m1920.replaceFirst("$1true$2");
            } else {
                java.util.regex.Matcher m1920Rev = java.util.regex.Pattern
                        .compile("(<local\\b[^>]*\\bvalue=\")false(\"[^>]*\\bname=\"" + OPEN_GATE_MAP_1920 + "\"[^>]*/>)")
                        .matcher(out);
                if (m1920Rev.find()) {
                    out = m1920Rev.replaceFirst("$1true$2");
                }
            }
            if (!hasLocalEntryValue(out, OPEN_GATE_NORMAL_LENS, OPEN_GATE_NORMAL_RES)) {
                java.util.regex.Matcher mLensBlank = java.util.regex.Pattern
                        .compile("(<local\\b[^>]*\\bname=\"" + OPEN_GATE_NORMAL_LENS + "\"[^>]*\\bvalue=\")\\s*(\"[^>]*/>)")
                        .matcher(out);
                if (mLensBlank.find()) {
                    out = mLensBlank.replaceFirst("$1" + OPEN_GATE_NORMAL_RES + "$2");
                } else if (!out.contains("name=\"" + OPEN_GATE_NORMAL_LENS + "\"")) {
                    inserts.append("    <local name=\"").append(OPEN_GATE_NORMAL_LENS)
                            .append("\" value=\"").append(OPEN_GATE_NORMAL_RES).append("\"/>\n");
                }
            }
        }
        if (inserts.length() == 0) return out;
        int curClose = out.lastIndexOf("</resources>");
        if (curClose < 0) return null;
        return out.substring(0, curClose) + inserts + out.substring(curClose);
    }

    /** Pure-Java check whether /proc/mounts shows a bind mount on /system/cameradata/camera-feature.xml. */
    static boolean isCameraFeatureBindMounted(String procMounts) {
        if (procMounts == null || procMounts.isEmpty()) return false;
        return procMounts.contains(" " + CAMERA_FEATURE_PATH + " ");
    }

    /** Pure-Java deterministic ZIP builder for the 3-file KernelSU / Magisk module. */
    static byte[] buildModuleZipBytes(byte[] moduleProp, byte[] customizeSh, byte[] postFsDataSh) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            writeZipEntry(zos, "module.prop", moduleProp);
            writeZipEntry(zos, "customize.sh", customizeSh);
            writeZipEntry(zos, "post-fs-data.sh", postFsDataSh);
        }
        return baos.toByteArray();
    }

    private static void writeZipEntry(ZipOutputStream zos, String name, byte[] data) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        entry.setTime(0L);
        zos.putNextEntry(entry);
        zos.write(data);
        zos.closeEntry();
    }

    /**
     * Shell helpers shared by every live-mount step. restore() does nothing while a mount is active,
     * so it is safe to call after any failure. A file bind-mounted over DST needs the system_file
     * label or the Camera app may not be able to read it, and that includes the rollback copy.
     */
    private static final String MOUNT_HELPERS =
            "DST='" + CAMERA_FEATURE_PATH + "'; SRC='" + LIVE_PATCH_PATH + "'; "
                    + "TMP=\"$SRC.tmp\"; BAK='" + PREV_MOUNT_BACKUP_PATH + "'; "
                    + "mounted() { grep -F \" $DST \" /proc/mounts >/dev/null 2>&1; }; "
                    + "label() { chown 0:0 \"$1\"; chmod 0644 \"$1\"; chcon u:object_r:system_file:s0 \"$1\" 2>/dev/null; }; "
                    + "backup() { cp \"$DST\" \"$BAK.new\" && mv -f \"$BAK.new\" \"$BAK\"; }; "
                    + "unmount_all() { n=0; while mounted; do n=$((n+1)); [ $n -le 8 ] || return 1; "
                    + "umount -l \"$DST\" || return 1; done; }; "
                    + "restore() { mounted && return 0; [ -s \"$BAK\" ] || return 1; "
                    + "label \"$BAK\"; mount --bind \"$BAK\" \"$DST\"; }; ";

    /**
     * Backs up the current mount, unmounts it, then prints the stock XML. Nothing is unmounted unless
     * the backup succeeded. A retry after the unmount keeps the backup from the first attempt.
     */
    static String buildStockReadScript() {
        return MOUNT_HELPERS
                + "if mounted; then backup || exit 20; unmount_all || { restore; exit 21; }; fi; "
                + "cat \"$DST\"";
    }

    /**
     * Reads the patched XML from stdin and mounts it. Linux limits a single command-line argument to
     * 128 KiB, which stdin avoids. The XML goes to a temporary file and is checked before it replaces
     * SRC. Every failure path restores the previous mount.
     */
    static String buildLiveMountScript() {
        return MOUNT_HELPERS
                + "fail() { rm -f \"$TMP\"; restore; exit \"$1\"; }; "
                + "cat > \"$TMP\" || fail 11; "
                + "grep -F '</resources>' \"$TMP\" >/dev/null 2>&1 || fail 13; "
                + "mv -f \"$TMP\" \"$SRC\" || fail 14; "
                + "label \"$SRC\"; "
                + "if mounted; then { [ -s \"$BAK\" ] || backup; } && unmount_all || fail 15; fi; "
                + "mount --bind \"$SRC\" \"$DST\" || fail 12; "
                + "rm -f \"$BAK\"; "
                + "am force-stop com.sec.android.app.camera 2>/dev/null; "
                + "am force-stop com.samsung.android.app.cameraassistant 2>/dev/null; "
                + "echo LIVE_MOUNT_OK";
    }

    static String buildRestoreScript() {
        return MOUNT_HELPERS + "restore && echo RESTORE_OK";
    }

    /** Covers failures the shell cannot handle itself, such as a timeout or su failing to start. */
    private static String restorePreviousMount() {
        SuResult r = runSuMountMaster(buildRestoreScript());
        return r.exitCode == 0 && r.output.contains("RESTORE_OK")
                ? " The previous mount is active."
                : " The previous mount could not be restored, so the stock file is in use.";
    }

    /** Read-only status probe using plain Java file I/O (never triggers a root prompt). */
    static TorchStatus probeReadOnly() {
        File xml = new File(CAMERA_FEATURE_PATH);
        boolean exists = xml.exists();
        boolean flag = false;
        if (exists && xml.canRead()) {
            String txt = readFileUtf8(xml, 512 * 1024);
            flag = hasFlashlightFlag(txt);
        }
        String mounts = readFileUtf8(new File("/proc/mounts"), 256 * 1024);
        boolean mounted = isCameraFeatureBindMounted(mounts);
        return new TorchStatus(exists, flag, mounted);
    }

    static byte[] buildZipFromAssets(Context ctx) throws IOException {
        byte[] prop = readAsset(ctx, "torch-fix/module.prop");
        byte[] cust = readAsset(ctx, "torch-fix/customize.sh");
        byte[] post = readAsset(ctx, "torch-fix/post-fs-data.sh");
        return buildModuleZipBytes(prop, cust, post);
    }

    /** Applies Torch Fix (and optionally Open Gate) via a single live bind-mount with zero reboot. */
    public static ActionResult applyWithRoot(Context ctx, boolean includeOpenGate) {
        return applyLiveWithRoot(includeOpenGate);
    }

    /**
     * Applies Torch Fix LIVE in the global mount namespace with ZERO reboot.
     * Safe for DirtyFrag and temporary root setups that cannot do a full restart.
     */
    static ActionResult applyLiveWithRoot() {
        return applyLiveWithRoot(false);
    }

    /**
     * Applies Torch Fix (and optionally Open Gate 1920x1440) as one atomic live bind-mount.
     * If already mounted, reads the underlying unmounted stock XML first (keeping a rollback backup)
     * so toggling Open Gate OFF restores stock 1920X1440="false" cleanly without leftover tags.
     */
    static ActionResult applyLiveWithRoot(boolean includeOpenGate) {
        String idOut = runSu("id");
        if (idOut == null || !idOut.contains("uid=0")) {
            return new ActionResult(false, false, "none",
                    "Root permission was not granted. Grant root in OneSU, KernelSU or Magisk, or tap Save zip.");
        }
        File xml = new File(CAMERA_FEATURE_PATH);
        if (!xml.exists()) {
            return new ActionResult(false, true, "live",
                    "Could not find " + CAMERA_FEATURE_PATH + " on this device.");
        }
        String mountsBefore = readFileUtf8(new File("/proc/mounts"), 256 * 1024);
        boolean wasMounted = isCameraFeatureBindMounted(mountsBefore);
        // A backup left by an earlier run must never be used for this rollback.
        runSuFull("rm -f '" + PREV_MOUNT_BACKUP_PATH + "'");
        String orig;
        if (wasMounted) {
            SuResult stockRead = runSuMountMaster(buildStockReadScript());
            if (stockRead.exitCode != 0 || stockRead.output == null || !stockRead.output.contains("</resources>")) {
                return new ActionResult(false, true, "live",
                        "Could not read the stock camera-feature.xml (exit " + stockRead.exitCode + ")."
                                + restorePreviousMount());
            }
            orig = stockRead.output;
        } else {
            orig = readFileUtf8(xml, 512 * 1024);
            if (!orig.contains("</resources>")) {
                SuResult readFallback = runSuMountMaster("cat '" + CAMERA_FEATURE_PATH + "'");
                if (readFallback.exitCode == 0 && readFallback.output != null) orig = readFallback.output;
            }
        }
        if (hasFlashlightFlag(orig) && (!includeOpenGate || hasOpenGateFlags(orig)) && !wasMounted) {
            return new ActionResult(true, true, "live",
                    includeOpenGate
                            ? "Flashlight and Open Gate flags are already active in camera-feature.xml. No reboot needed."
                            : "Flashlight flag is already active in camera-feature.xml. No reboot needed.");
        }
        String patched = patchCameraFeatureXml(orig, includeOpenGate);
        if (patched == null) {
            return new ActionResult(false, true, "live",
                    "Could not patch camera-feature.xml (missing </resources> closing tag)."
                            + (wasMounted ? restorePreviousMount() : ""));
        }
        SuResult r = runSuMountMasterWithInput(buildLiveMountScript(), patched.getBytes(StandardCharsets.UTF_8));
        if (r.exitCode == 0 && r.output.contains("LIVE_MOUNT_OK")) {
            String msg = includeOpenGate
                    ? "Torch Fix + Open Gate (1920x1440) applied in one live bind-mount with no reboot needed.\n\nCamera and Camera Assistant were refreshed. Keep Samsung Camera scoped in LSPosed/Vector for the SUPPORT_OPEN_GATE hook."
                    : "Torch Fix applied LIVE with no reboot needed (Open Gate XML off). Your root stays intact.\n\nCamera and Camera Assistant were refreshed.";
            return new ActionResult(true, true, "live", msg);
        }
        return new ActionResult(false, true, "live",
                "Live bind-mount failed (exit " + r.exitCode + ")."
                        + (wasMounted ? restorePreviousMount() : "") + "\n\n" + trimOutput(r.output));
    }

    /** Installs the persistent KernelSU/Magisk boot module AND applies the bind-mount live right now. */
    static ActionResult installWithRoot(Context ctx) {
        String idOut = runSu("id");
        if (idOut == null || !idOut.contains("uid=0")) {
            return new ActionResult(false, false, "none",
                    "Root permission was not granted. Grant root in OneSU, KernelSU or Magisk, or tap Save zip to flash manually.");
        }
        File tmp = new File(ctx.getCacheDir(), ZIP_FILENAME);
        try {
            byte[] zipBytes = buildZipFromAssets(ctx);
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                fos.write(zipBytes);
            }
            tmp.setReadable(true, false);
        } catch (Throwable t) {
            return new ActionResult(false, true, "none", "Could not prepare module zip: " + t.getMessage());
        }

        String path = tmp.getAbsolutePath();
        String cmd = "if [ -x /data/adb/ksud ]; then echo MGR:KernelSU; /data/adb/ksud module install '" + path + "'; "
                + "elif command -v ksud >/dev/null 2>&1; then echo MGR:KernelSU; ksud module install '" + path + "'; "
                + "elif command -v magisk >/dev/null 2>&1; then echo MGR:Magisk; magisk --install-module '" + path + "'; "
                + "else echo MGR:MISSING; exit 42; fi";
        SuResult r = runSuFull(cmd);
        try { tmp.delete(); } catch (Throwable ignored) {}

        String mgr = r.output.contains("MGR:KernelSU") ? RootManager.installedName(ctx)
                : (r.output.contains("MGR:Magisk") ? "Magisk" : "unknown");
        if (r.exitCode == 0) {
            ActionResult live = applyLiveWithRoot();
            String liveNote = live.ok
                    ? "\n\nAlso applied LIVE right now — no reboot required. Do NOT do a full restart if you use DirtyFrag or temporary root."
                    : "\n\nBoot module installed. Do NOT do a full restart if you use DirtyFrag or temporary root; tap Apply Torch Fix live instead.";
            return new ActionResult(true, true, mgr,
                    "Torch Fix v2.1 boot module installed via " + mgr + "." + liveNote);
        }
        if (r.exitCode == 42 || r.output.contains("MGR:MISSING")) {
            return new ActionResult(false, true, "missing",
                    "Could not find ksud or magisk CLI automatically. Use Apply Torch Fix live (no reboot) or tap Save zip to flash manually.");
        }
        return new ActionResult(false, true, mgr,
                "Install command failed (exit " + r.exitCode + ").\n\n" + trimOutput(r.output));
    }

    /** Unmounts Torch Fix live with zero reboot and marks any installed boot module for removal. */
    static ActionResult removeWithRoot() {
        String idOut = runSu("id");
        if (idOut == null || !idOut.contains("uid=0")) {
            return new ActionResult(false, false, "none",
                    "Root permission was not granted.");
        }
        String cmd = "DST='" + CAMERA_FEATURE_PATH + "'; "
                + "if grep -F \" $DST \" /proc/mounts >/dev/null 2>&1; then umount -l \"$DST\" 2>/dev/null; echo UNMOUNTED; fi; "
                + "rm -f '" + LIVE_PATCH_PATH + "' '" + LIVE_PATCH_PATH + ".tmp' '"
                + PREV_MOUNT_BACKUP_PATH + "' 2>/dev/null; "
                + "if [ -x /data/adb/ksud ]; then /data/adb/ksud module uninstall " + MODULE_ID + " 2>/dev/null; "
                + "elif command -v ksud >/dev/null 2>&1; then ksud module uninstall " + MODULE_ID + " 2>/dev/null; "
                + "elif [ -d /data/adb/modules/" + MODULE_ID + " ]; then touch /data/adb/modules/" + MODULE_ID + "/remove; fi; "
                + "am force-stop com.sec.android.app.camera 2>/dev/null; "
                + "am force-stop com.samsung.android.app.cameraassistant 2>/dev/null; "
                + "echo REMOVE_DONE";
        SuResult r = runSuMountMaster(cmd);
        if (r.exitCode == 0 && r.output.contains("REMOVE_DONE")) {
            return new ActionResult(true, true, "live",
                    "Torch Fix removed live with no reboot needed. Stock camera-feature.xml is restored.");
        }
        return new ActionResult(false, true, "live",
                "Remove command failed (exit " + r.exitCode + ").\n\n" + trimOutput(r.output));
    }

    private static byte[] readAsset(Context ctx, String path) throws IOException {
        try (InputStream is = ctx.getAssets().open(path);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    private static String readFileUtf8(File f, int maxBytes) {
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int total = 0;
            int n;
            while ((n = fis.read(buf)) > 0 && total < maxBytes) {
                int take = Math.min(n, maxBytes - total);
                out.write(buf, 0, take);
                total += take;
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return "";
        }
    }

    private static final long SU_TIMEOUT_SEC = 15L;
    private static final int MAX_EXEC_OUT_CHARS = 256 * 1024;

    private static final class SuResult {
        final int exitCode;
        final String output;
        SuResult(int exitCode, String output) {
            this.exitCode = exitCode;
            this.output = output;
        }
    }

    private static String runSu(String cmd) {
        SuResult r = runSuFull(cmd);
        return r.exitCode == 0 ? r.output : null;
    }

    private static SuResult runSuMountMaster(String cmd) {
        return runSuMountMasterWithInput(cmd, null);
    }

    private static SuResult runSuMountMasterWithInput(String cmd, byte[] stdinBytes) {
        SuResult r = runExec(new String[]{"su", "--mount-master", "-c", cmd}, stdinBytes);
        if (r.exitCode == 0 || r.exitCode == -2) return r;
        // Fallback for su implementations without --mount-master
        String wrapped = "if command -v nsenter >/dev/null 2>&1; then nsenter -t 1 -m -- sh -c " + shellQuote(cmd) + "; else " + cmd + "; fi";
        return runExec(new String[]{"su", "-c", wrapped}, stdinBytes);
    }

    private static String shellQuote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    private static SuResult runSuFull(String cmd) {
        return runExec(new String[]{"su", "-c", cmd}, null);
    }

    private static SuResult runExec(String[] argv, final byte[] stdinBytes) {
        Process p = null;
        try {
            p = new ProcessBuilder(argv).redirectErrorStream(true).start();
            final Process proc = p;
            // Written on its own thread so a full pipe cannot hold up the timeout below.
            Thread writer = new Thread(() -> {
                try (OutputStream os = proc.getOutputStream()) {
                    if (stdinBytes != null) os.write(stdinBytes);
                } catch (Throwable ignored) {}
            }, "torch-exec-write");
            writer.setDaemon(true);
            writer.start();
            final StringBuilder sb = new StringBuilder();
            Thread reader = new Thread(() -> {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (sb.length() < MAX_EXEC_OUT_CHARS) {
                            sb.append(line).append('\n');
                        }
                    }
                } catch (Throwable ignored) {}
            }, "torch-exec-read");
            reader.setDaemon(true);
            reader.start();

            boolean finished = proc.waitFor(SU_TIMEOUT_SEC, TimeUnit.SECONDS);
            if (!finished) {
                proc.destroyForcibly();
                try { reader.join(1000L); } catch (InterruptedException ignored) {}
                return new SuResult(-2, "Root command timed out after " + SU_TIMEOUT_SEC + "s.");
            }
            try { reader.join(2000L); } catch (InterruptedException ignored) {}
            return new SuResult(proc.exitValue(), sb.toString());
        } catch (Throwable t) {
            if (p != null) { try { p.destroyForcibly(); } catch (Throwable ignored) {} }
            return new SuResult(-1, String.valueOf(t.getMessage()));
        } finally {
            if (p != null) {
                try { p.getInputStream().close(); } catch (Throwable ignored) {}
                try { p.getOutputStream().close(); } catch (Throwable ignored) {}
                try { p.getErrorStream().close(); } catch (Throwable ignored) {}
                if (p.isAlive()) { try { p.destroyForcibly(); } catch (Throwable ignored) {} }
            }
        }
    }

    private static String trimOutput(String s) {
        if (s == null) return "";
        String t = s.trim();
        return t.length() > 360 ? t.substring(0, 360) + "..." : t;
    }
}
