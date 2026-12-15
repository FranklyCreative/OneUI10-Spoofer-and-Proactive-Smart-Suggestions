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
    static final String FLAG_NAME = "SUPPORT_CAMERA_ASSISTANT_FLASHLIGHT";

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

    /** Pure-Java XML patcher inserting SUPPORT_CAMERA_ASSISTANT_FLASHLIGHT="true" before </resources>. */
    static String patchCameraFeatureXml(String xmlText) {
        if (xmlText == null || xmlText.isEmpty()) return null;
        if (hasFlashlightFlag(xmlText)) return xmlText;
        int closeIdx = xmlText.lastIndexOf("</resources>");
        if (closeIdx < 0) return null;
        String insert = "    <local name=\"" + FLAG_NAME + "\" value=\"true\"/>\n";
        return xmlText.substring(0, closeIdx) + insert + xmlText.substring(closeIdx);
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

    /**
     * Applies Torch Fix LIVE in the global mount namespace with ZERO reboot.
     * Safe for DirtyFrag and temporary root setups that cannot do a full restart.
     */
    static ActionResult applyLiveWithRoot() {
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
        String orig = readFileUtf8(xml, 512 * 1024);
        if (hasFlashlightFlag(orig)) {
            return new ActionResult(true, true, "live",
                    "Flashlight flag is already active in camera-feature.xml. No reboot needed.");
        }
        String patched = patchCameraFeatureXml(orig);
        if (patched == null) {
            return new ActionResult(false, true, "live",
                    "Could not patch camera-feature.xml (missing </resources> closing tag).");
        }
        String b64 = android.util.Base64.encodeToString(
                patched.getBytes(StandardCharsets.UTF_8), android.util.Base64.NO_WRAP);
        String cmd = "DST='" + CAMERA_FEATURE_PATH + "'; SRC='" + LIVE_PATCH_PATH + "'; "
                + "echo '" + b64 + "' | base64 -d > \"$SRC\" || exit 11; "
                + "chown 0:0 \"$SRC\"; chmod 0644 \"$SRC\"; chcon u:object_r:system_file:s0 \"$SRC\" 2>/dev/null; "
                + "grep -F \" $DST \" /proc/mounts >/dev/null 2>&1 || mount --bind \"$SRC\" \"$DST\" || exit 12; "
                + "am force-stop com.sec.android.app.camera 2>/dev/null; "
                + "am force-stop com.samsung.android.app.cameraassistant 2>/dev/null; "
                + "echo LIVE_MOUNT_OK";
        SuResult r = runSuMountMaster(cmd);
        if (r.exitCode == 0 && r.output.contains("LIVE_MOUNT_OK")) {
            return new ActionResult(true, true, "live",
                    "Torch Fix applied LIVE with no reboot needed. Your root stays intact.\n\nCamera and Camera Assistant were refreshed. Test the flashlight now.");
        }
        return new ActionResult(false, true, "live",
                "Live bind-mount failed (exit " + r.exitCode + ").\n\n" + trimOutput(r.output));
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
                + "rm -f '" + LIVE_PATCH_PATH + "' 2>/dev/null; "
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
        SuResult r = runExec(new String[]{"su", "--mount-master", "-c", cmd});
        if (r.exitCode == 0 || r.exitCode == -2) return r;
        // Fallback for su implementations without --mount-master
        String wrapped = "if command -v nsenter >/dev/null 2>&1; then nsenter -t 1 -m -- sh -c " + shellQuote(cmd) + "; else " + cmd + "; fi";
        return runExec(new String[]{"su", "-c", wrapped});
    }

    private static String shellQuote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    private static SuResult runSuFull(String cmd) {
        return runExec(new String[]{"su", "-c", cmd});
    }

    private static SuResult runExec(String[] argv) {
        Process p = null;
        try {
            p = new ProcessBuilder(argv).redirectErrorStream(true).start();
            final Process proc = p;
            try { proc.getOutputStream().close(); } catch (Throwable ignored) {}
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
