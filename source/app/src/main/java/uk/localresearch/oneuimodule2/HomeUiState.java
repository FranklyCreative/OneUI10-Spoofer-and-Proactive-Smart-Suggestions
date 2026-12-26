package uk.localresearch.oneuimodule2;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure-Java adaptive Home dashboard state resolver and friendly label mapper.
 * Enforces strict One UI 9.5 state priority:
 *   1. Blocking installation or activation problem (IncFS / Inactive)
 *   2. Setup required (first run)
 *   3. Intentional module-off state
 *   4. Pending changes (restart required)
 *   5. Healthy & synchronised state
 */
final class HomeUiState {
    private HomeUiState() {}

    enum Mode {
        BLOCKED_INCFS,
        BLOCKED_INACTIVE,
        SETUP_REQUIRED,
        PAUSED_BY_USER,
        CHANGES_PENDING,
        HEALTHY
    }

    static final class Snapshot {
        final Mode mode;
        final int pendingAppCount;
        final boolean pendingSystemUi;

        Snapshot(Mode mode, int pendingAppCount, boolean pendingSystemUi) {
            this.mode = mode;
            this.pendingAppCount = Math.max(0, pendingAppCount);
            this.pendingSystemUi = pendingSystemUi;
        }

        boolean hasPendingRestarts() {
            return pendingAppCount > 0 || pendingSystemUi;
        }
    }

    /**
     * Resolves the adaptive Home state strictly following priority order 1 -> 5.
     */
    static Snapshot resolve(boolean moduleActive,
                            boolean worldReadable,
                            boolean apkOnIncrementalFs,
                            boolean moduleHooksEnabled,
                            boolean setupCompleted,
                            int pendingAppCount,
                            boolean pendingSystemUi) {
        if (!moduleActive && apkOnIncrementalFs) {
            return new Snapshot(Mode.BLOCKED_INCFS, pendingAppCount, pendingSystemUi);
        }
        if (!moduleActive || !worldReadable) {
            return new Snapshot(Mode.BLOCKED_INACTIVE, pendingAppCount, pendingSystemUi);
        }
        if (!setupCompleted) {
            return new Snapshot(Mode.SETUP_REQUIRED, pendingAppCount, pendingSystemUi);
        }
        if (!moduleHooksEnabled) {
            return new Snapshot(Mode.PAUSED_BY_USER, pendingAppCount, pendingSystemUi);
        }
        if (pendingAppCount > 0 || pendingSystemUi) {
            return new Snapshot(Mode.CHANGES_PENDING, pendingAppCount, pendingSystemUi);
        }
        return new Snapshot(Mode.HEALTHY, 0, false);
    }

    /**
     * Auto-collapses the 3-step Home setup checklist once hooks are active and enabled,
     * unless the user tapped the 1-row summary to expand and review it.
     */
    static boolean shouldAutoCollapseSetupChecklist(boolean moduleActive,
                                                    boolean worldReadable,
                                                    boolean hooksEnabled,
                                                    boolean userExpanded) {
        return moduleActive && worldReadable && hooksEnabled && !userExpanded;
    }

    /** Compact Installed / Missing summary for the Home Download Hub quick link. */
    static String formatDownloadHubSummary(int installed, int missing) {
        int ok = Math.max(0, installed);
        int miss = Math.max(0, missing);
        if (miss == 0) {
            return ok + " installed \u00b7 All core tools detected";
        }
        return ok + " installed \u00b7 " + miss + " missing";
    }

    /** Formats a calm, concise floating-bar summary for pending restarts. */
    static String formatPendingBarLabel(int appCount, boolean needsSystemUi) {
        if (needsSystemUi && appCount > 0) {
            return "Restart System UI & " + appCount + (appCount == 1 ? " app" : " apps");
        }
        if (needsSystemUi) {
            return "Restart required for System UI";
        }
        if (appCount == 1) {
            return "Restart required for 1 app";
        }
        return "Restart required for " + appCount + " apps";
    }

    /** Formats the Home pending-restart card body summary. */
    static String formatPendingCardSummary(int appCount, boolean needsSystemUi) {
        if (needsSystemUi && appCount > 0) {
            return "Restart " + appCount + (appCount == 1 ? " app" : " apps")
                    + " and System UI to use your latest settings.";
        }
        if (needsSystemUi) {
            return "Restart System UI to use your latest settings.";
        }
        if (appCount == 1) {
            return "Restart 1 app to use your latest settings.";
        }
        return "Restart " + appCount + " apps to use your latest settings.";
    }

    /** Formats a compact comma-separated list of friendly app names (max 4 inline + "and N more"). */
    static String formatFriendlyAppList(List<String> friendlyNames, int maxInline) {
        if (friendlyNames == null || friendlyNames.isEmpty()) return "";
        int limit = Math.max(1, maxInline);
        StringBuilder sb = new StringBuilder();
        int show = Math.min(friendlyNames.size(), limit);
        for (int i = 0; i < show; i++) {
            if (i > 0) sb.append(", ");
            sb.append(friendlyNames.get(i));
        }
        if (friendlyNames.size() > show) {
            sb.append(" and ").append(friendlyNames.size() - show).append(" more");
        }
        return sb.toString();
    }

    private static final Map<String, String> FRIENDLY_PKG_NAMES;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("com.android.systemui", "System UI");
        m.put("com.samsung.android.app.smartcapture", "Samsung Capture");
        m.put("com.samsung.android.bixby.agent", "Bixby");
        m.put("com.samsung.android.bixby.wakeup", "Bixby Voice Wakeup");
        m.put("com.sec.android.gallery3d", "Gallery");
        m.put("com.sec.android.mimage.photoretouching", "Photo Editor");
        m.put("com.samsung.android.photoremasterservice", "Photo Remaster");
        m.put("com.samsung.android.app.sketchbook", "Creative Studio");
        m.put("com.samsung.android.visual.cloudcore", "Visual Cloud Core");
        m.put("com.samsung.android.aicore", "Samsung AI Core");
        m.put("com.samsung.android.honeyboard", "Samsung Keyboard");
        m.put("com.sec.android.app.voicenote", "Voice Recorder");
        m.put("com.samsung.android.intellivoiceservice", "IntelliVoice");
        m.put("com.samsung.android.scs", "Samsung Core Services");
        m.put("com.sec.android.app.shealth", "Samsung Health");
        m.put("com.samsung.android.smartsuggestions", "Smart Suggestions");
        m.put("com.samsung.android.pac", "Personal Agent Core");
        m.put("com.samsung.android.app.memory", "My Collection");
        m.put("com.samsung.android.app.dressroom", "Wallpaper & Style");
        m.put("com.samsung.android.rubin.app", "Customization Service");
        m.put(Config.BROWSER, "Samsung Internet");
        m.put(Config.BROWSER_BETA, "Samsung Internet Beta");
        m.put("com.samsung.android.app.telephonyui", "Phone");
        m.put("com.samsung.android.callassistant", "Call Assist");
        m.put("com.samsung.android.incallui", "In-Call UI");
        m.put("com.samsung.android.app.interpreter", "Interpreter");
        m.put("com.sec.android.app.vepreload", "Studio");
        m.put("com.samsung.android.video", "Video Player");
        m.put("com.samsung.android.audioaiservice", "Audio Eraser");
        m.put("com.sec.android.app.clockpackage", "Clock");
        m.put("com.sec.android.daemonapp", "Weather");
        m.put("com.samsung.android.goodlock", "Good Lock");
        m.put("com.samsung.android.qstuner", "QuickStar");
        m.put("com.samsung.android.app.homestar", "Home Up");
        m.put("com.samsung.android.multistar", "MultiStar");
        m.put("com.samsung.systemui.lockstar", "LockStar");
        m.put("com.samsung.android.app.tips", "Samsung Tips");
        m.put("com.samsung.android.app.notes", "Samsung Notes");
        m.put("com.samsung.android.voc", "Samsung Members");
        m.put("com.sec.android.app.soundalive", "SoundAlive");
        m.put("com.sec.android.app.camera", "Camera");
        m.put("com.sec.android.app.samsungapps", "Galaxy Store");
        m.put("com.samsung.android.liveeffectservice", "Live Effect");
        m.put("com.samsung.android.wallpaper.live", "Live Wallpaper");
        m.put("com.samsung.android.smartmirroring", "Smart Mirroring");
        m.put("com.samsung.android.app.cocktailbarservice", "Edge Panels");
        m.put("com.samsung.android.app.appsedge", "Apps Edge");
        m.put("com.samsung.android.app.taskedge", "Tasks Edge");
        m.put("com.samsung.android.app.clipboardedge", "Clipboard Edge");
        m.put("com.samsung.android.calendar", "Calendar");
        m.put("com.samsung.android.app.contacts", "Contacts");
        m.put("com.samsung.android.app.galaxyraw", "Expert RAW");
        m.put("com.samsung.android.imageenhancer", "Galaxy Enhance-X");
        m.put("com.samsung.wearable.fit4plugin", "Galaxy Fit4 Plugin");
        m.put("com.samsung.android.galaxypremium", "Galaxy Premium");
        m.put("com.samsung.accessory.budsunitemgr", "Galaxy Buds Manager");
        m.put(Config.PKG_GOOGLE_APP, "Google app");
        m.put("com.samsung.android.wallpaper.content.signature.infinity1", "Signature Infinity Wallpapers");
        m.put("com.samsung.android.wallpaper.content.signature.dex_image1", "Signature DeX Wallpapers");
        m.put("uk.localresearch.oneuicheck", "One UI Check");
        FRIENDLY_PKG_NAMES = Collections.unmodifiableMap(m);
    }

    static String friendlyPackageName(String pkg) {
        if (pkg == null || pkg.trim().isEmpty()) return "App";
        String mapped = FRIENDLY_PKG_NAMES.get(pkg.trim());
        if (mapped != null) return mapped;
        int idx = pkg.lastIndexOf('.');
        if (idx >= 0 && idx + 1 < pkg.length()) {
            String tail = pkg.substring(idx + 1);
            return Character.toUpperCase(tail.charAt(0)) + tail.substring(1);
        }
        return pkg;
    }

    static List<String> friendlyNamesFor(List<String> pkgs) {
        if (pkgs == null || pkgs.isEmpty()) return Collections.emptyList();
        List<String> out = new ArrayList<>(pkgs.size());
        for (String p : pkgs) {
            out.add(friendlyPackageName(p));
        }
        return out;
    }
}
