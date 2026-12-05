package uk.localresearch.oneuimodule2;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Computes which scoped apps or System UI need restarting after settings change,
 * and executes safe root force-stop / System UI restart commands when the user taps Yes.
 * Never performs a soft reboot.
 */
final class RestartHelper {
    private RestartHelper() {}

    static final class PrefsSnapshot {
        final boolean enabled;
        final int oneui;
        final int sep;
        final boolean features;
        final boolean getprop;
        final boolean aiVersionOn;
        final int aiVersion;
        final boolean sysuiHeadline;
        final boolean modelOn;
        final String model;
        final String marketName;
        final String device;
        final String product;
        final boolean anyScoped;
        final Map<String, Boolean> presets;
        final boolean objectEraser;
        final boolean aiAssistSuite;

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets) {
            this(enabled, oneui, sep, features, getprop, aiVersionOn, aiVersion, sysuiHeadline,
                    modelOn, model, marketName, device, product, anyScoped, presets,
                    Config.D_OBJECT_ERASER, Config.D_AI_ASSIST_SUITE);
        }

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser) {
            this(enabled, oneui, sep, features, getprop, aiVersionOn, aiVersion, sysuiHeadline,
                    modelOn, model, marketName, device, product, anyScoped, presets,
                    objectEraser, Config.D_AI_ASSIST_SUITE);
        }

        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser,
                      boolean aiAssistSuite) {
            this.enabled = enabled;
            this.oneui = oneui;
            this.sep = sep;
            this.features = features;
            this.getprop = getprop;
            this.aiVersionOn = aiVersionOn;
            this.aiVersion = aiVersion;
            this.sysuiHeadline = sysuiHeadline;
            this.modelOn = modelOn;
            this.model = model == null ? "" : model;
            this.marketName = marketName == null ? "" : marketName;
            this.device = device == null ? "" : device;
            this.product = product == null ? "" : product;
            this.anyScoped = anyScoped;
            this.presets = presets == null ? Collections.emptyMap() : new LinkedHashMap<>(presets);
            this.objectEraser = objectEraser;
            this.aiAssistSuite = aiAssistSuite;
        }
    }

    static final class RestartPlan {
        final List<String> packagesToForceStop;
        final boolean needsSystemUiRestart;

        RestartPlan(List<String> packagesToForceStop, boolean needsSystemUiRestart) {
            this.packagesToForceStop = Collections.unmodifiableList(new ArrayList<>(packagesToForceStop));
            this.needsSystemUiRestart = needsSystemUiRestart;
        }

        boolean hasActions() {
            return needsSystemUiRestart || !packagesToForceStop.isEmpty();
        }

        String describeForUser() {
            StringBuilder sb = new StringBuilder();
            sb.append("To apply your changes now:\n");
            if (!packagesToForceStop.isEmpty()) {
                sb.append("\n\u2022 Force-stop ").append(packagesToForceStop.size())
                        .append(packagesToForceStop.size() == 1 ? " app:\n  " : " apps:\n  ");
                int show = Math.min(packagesToForceStop.size(), 8);
                for (int i = 0; i < show; i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(packagesToForceStop.get(i));
                }
                if (packagesToForceStop.size() > show) {
                    sb.append(" (and ").append(packagesToForceStop.size() - show).append(" more)");
                }
            }
            if (needsSystemUiRestart) {
                sb.append("\n\u2022 Restart System UI (status bar flashes for ~2 seconds)");
            }
            return sb.toString();
        }
    }

    static final class ExecResult {
        final boolean rootAvailable;
        final int stoppedCount;
        final boolean systemUiRestarted;
        final String message;

        ExecResult(boolean rootAvailable, int stoppedCount, boolean systemUiRestarted, String message) {
            this.rootAvailable = rootAvailable;
            this.stoppedCount = stoppedCount;
            this.systemUiRestarted = systemUiRestarted;
            this.message = message;
        }
    }

    /** Strict package allow check before passing to su/am force-stop. */
    static boolean isSafePackageToStop(String pkg) {
        if (pkg == null || !pkg.matches("[a-zA-Z0-9._]{3,128}")) return false;
        if (Config.PKG.equals(pkg)) return false;
        if ("android".equals(pkg) || "system".equals(pkg)
                || "com.android.systemui".equals(pkg)
                || "com.android.settings".equals(pkg)
                || "com.sec.android.app.launcher".equals(pkg)) {
            return false;
        }
        return !Config.isBlocked(pkg, pkg);
    }

    /** Computes minimal reset/restart actions needed between before and after snapshots (or all enabled if before == null). */
    static RestartPlan computePlan(PrefsSnapshot before, PrefsSnapshot after) {
        if (after == null) return new RestartPlan(Collections.emptyList(), false);

        boolean needsSystemUi;
        boolean spoofGlobalsChanged;
        if (before == null) {
            needsSystemUi = after.sysuiHeadline;
            spoofGlobalsChanged = true;
        } else {
            needsSystemUi = (before.sysuiHeadline != after.sysuiHeadline)
                    || (after.sysuiHeadline && (before.aiVersion != after.aiVersion || before.aiVersionOn != after.aiVersionOn));
            spoofGlobalsChanged = before.enabled != after.enabled
                    || before.oneui != after.oneui
                    || before.sep != after.sep
                    || before.features != after.features
                    || before.getprop != after.getprop
                    || before.aiVersionOn != after.aiVersionOn
                    || before.aiVersion != after.aiVersion
                    || before.modelOn != after.modelOn
                    || !Objects.equals(before.model, after.model)
                    || !Objects.equals(before.marketName, after.marketName)
                    || !Objects.equals(before.device, after.device)
                    || !Objects.equals(before.product, after.product)
                    || before.anyScoped != after.anyScoped;
        }

        Set<String> pkgs = new LinkedHashSet<>();
        for (Map.Entry<String, String[]> e : Config.PRESETS.entrySet()) {
            String id = e.getKey();
            boolean def = Boolean.TRUE.equals(Config.PRESET_DEFAULTS.get(id));
            boolean afterOn = after.presets.containsKey(id) ? Boolean.TRUE.equals(after.presets.get(id)) : def;
            boolean beforeOn = before != null && (before.presets.containsKey(id) ? Boolean.TRUE.equals(before.presets.get(id)) : def);

            boolean includePreset = (spoofGlobalsChanged && afterOn) || (before != null && beforeOn != afterOn);
            if (!includePreset) continue;
            for (String p : e.getValue()) {
                if (isSafePackageToStop(p)) pkgs.add(p);
            }
        }
        boolean eraserChanged = (before == null && after.objectEraser)
                || (before != null && before.objectEraser != after.objectEraser);
        if (eraserChanged) {
            if (isSafePackageToStop("com.sec.android.gallery3d")) pkgs.add("com.sec.android.gallery3d");
            if (isSafePackageToStop("com.sec.android.mimage.photoretouching")) pkgs.add("com.sec.android.mimage.photoretouching");
            if (isSafePackageToStop("com.samsung.android.visual.cloudcore")) pkgs.add("com.samsung.android.visual.cloudcore");
            if (isSafePackageToStop("com.samsung.android.aicore")) pkgs.add("com.samsung.android.aicore");
        }
        boolean aiAssistChanged = (before == null && after.aiAssistSuite)
                || (before != null && before.aiAssistSuite != after.aiAssistSuite);
        if (aiAssistChanged) {
            if (isSafePackageToStop("com.samsung.android.honeyboard")) pkgs.add("com.samsung.android.honeyboard");
            if (isSafePackageToStop("com.sec.android.app.voicenote")) pkgs.add("com.sec.android.app.voicenote");
            if (isSafePackageToStop("com.samsung.android.intellivoiceservice")) pkgs.add("com.samsung.android.intellivoiceservice");
            if (isSafePackageToStop("com.samsung.android.bixby.agent")) pkgs.add("com.samsung.android.bixby.agent");
        }
        return new RestartPlan(new ArrayList<>(pkgs), needsSystemUi);
    }

    /** Executes force-stops and optional System UI restart via su. Call only from a background thread after user taps Yes. */
    static ExecResult executeWithRoot(RestartPlan plan) {
        if (plan == null || !plan.hasActions()) {
            return new ExecResult(true, 0, false, "Nothing needed restarting.");
        }
        String idOut = runSu("id");
        if (idOut == null || !idOut.contains("uid=0")) {
            return new ExecResult(false, 0, false,
                    "Root permission was not granted to Features Unlocker. Grant root in KernelSU or Magisk for automatic resets, or force-stop the ticked apps manually.");
        }

        int stopped = 0;
        for (String pkg : plan.packagesToForceStop) {
            if (!isSafePackageToStop(pkg)) continue;
            if (runSuCode("am force-stop " + pkg) == 0) {
                stopped++;
            }
        }

        boolean sysuiDone = false;
        if (plan.needsSystemUiRestart) {
            // Restart System UI strictly last; never do a soft reboot.
            if (runSuCode("kill $(pidof com.android.systemui)") == 0) {
                sysuiDone = true;
            }
        }

        StringBuilder msg = new StringBuilder("Done: ");
        msg.append("force-stopped ").append(stopped).append(stopped == 1 ? " app" : " apps");
        if (plan.needsSystemUiRestart) {
            msg.append(sysuiDone ? " and restarted System UI." : " (System UI restart command failed).");
        } else {
            msg.append(".");
        }
        return new ExecResult(true, stopped, sysuiDone, msg.toString());
    }

    private static String runSu(String cmd) {
        Process p = null;
        try {
            p = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line).append('\n');
                }
            }
            int rc = p.waitFor();
            return rc == 0 ? sb.toString() : null;
        } catch (Throwable t) {
            return null;
        } finally {
            if (p != null) { try { p.destroy(); } catch (Throwable ignored) {} }
        }
    }

    private static int runSuCode(String cmd) {
        Process p = null;
        try {
            p = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                while (br.readLine() != null) { /* drain */ }
            }
            return p.waitFor();
        } catch (Throwable t) {
            return -1;
        } finally {
            if (p != null) { try { p.destroy(); } catch (Throwable ignored) {} }
        }
    }
}
