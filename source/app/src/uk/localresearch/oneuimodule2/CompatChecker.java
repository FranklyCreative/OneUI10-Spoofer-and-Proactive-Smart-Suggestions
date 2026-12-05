package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pure-Java device and One UI compatibility evaluator for Features Unlocker.
 * Separates features cleanly into Available and Unavailable while letting power users inspect or override.
 */
final class CompatChecker {
    private CompatChecker() {}

    static final String CAT_AI_CORE = "ai_core";
    static final String CAT_AI_SELECT = "ai_select";
    static final String CAT_WRITING_TRANSCRIPT = "writing_transcript";
    static final String CAT_OBJECT_ERASER = "object_eraser";
    static final String CAT_SMART_REPLIES = "smart_replies";
    static final String CAT_TORCH_FIX = "torch_fix";
    static final String CAT_HEADLINE = "headline";
    static final String CAT_APPS = "apps";
    static final String CAT_IDENTITY = "identity";

    static final String MIN_SMARTCAPTURE_VER = "6.3.50";
    static final String MIN_BIXBY_VER = "5.0.10.86";

    static final class DeviceSnapshot {
        final int sdkInt;
        final int realOneUiInt;
        final int realAiInt;
        final String smartCaptureVer;
        final String bixbyVer;
        final String memoryVer;
        final boolean memoryGeminiInstalled;
        final String photoEditorVer;
        final boolean cameraXmlExists;
        final boolean torchFlagPresent;
        final boolean torchBindMounted;
        final boolean worldReadable;
        final boolean moduleActive;
        final String honeyboardVer;
        final String voiceNoteVer;
        final String intelliVoiceVer;
        final String visualCloudCoreVer;
        final String aiCoreVer;

        DeviceSnapshot(int sdkInt, int realOneUiInt, int realAiInt,
                       String smartCaptureVer, String bixbyVer, String memoryVer,
                       boolean memoryGeminiInstalled, String photoEditorVer,
                       boolean cameraXmlExists, boolean torchFlagPresent, boolean torchBindMounted,
                       boolean worldReadable, boolean moduleActive) {
            this(sdkInt, realOneUiInt, realAiInt, smartCaptureVer, bixbyVer, memoryVer,
                    memoryGeminiInstalled, photoEditorVer, cameraXmlExists, torchFlagPresent, torchBindMounted,
                    worldReadable, moduleActive, null, null, null, null, null);
        }

        DeviceSnapshot(int sdkInt, int realOneUiInt, int realAiInt,
                       String smartCaptureVer, String bixbyVer, String memoryVer,
                       boolean memoryGeminiInstalled, String photoEditorVer,
                       boolean cameraXmlExists, boolean torchFlagPresent, boolean torchBindMounted,
                       boolean worldReadable, boolean moduleActive,
                       String honeyboardVer, String voiceNoteVer, String intelliVoiceVer,
                       String visualCloudCoreVer, String aiCoreVer) {
            this.sdkInt = sdkInt;
            this.realOneUiInt = realOneUiInt;
            this.realAiInt = realAiInt;
            this.smartCaptureVer = smartCaptureVer;
            this.bixbyVer = bixbyVer;
            this.memoryVer = memoryVer;
            this.memoryGeminiInstalled = memoryGeminiInstalled;
            this.photoEditorVer = photoEditorVer;
            this.cameraXmlExists = cameraXmlExists;
            this.torchFlagPresent = torchFlagPresent;
            this.torchBindMounted = torchBindMounted;
            this.worldReadable = worldReadable;
            this.moduleActive = moduleActive;
            this.honeyboardVer = honeyboardVer;
            this.voiceNoteVer = voiceNoteVer;
            this.intelliVoiceVer = intelliVoiceVer;
            this.visualCloudCoreVer = visualCloudCoreVer;
            this.aiCoreVer = aiCoreVer;
        }

        boolean isOneUi95OrNewer() {
            return sdkInt >= 37 || realOneUiInt >= 90500;
        }
    }

    static final class FeatureStatus {
        final boolean available;
        final String badge;
        final String detail;

        FeatureStatus(boolean available, String badge, String detail) {
            this.available = available;
            this.badge = badge;
            this.detail = detail;
        }
    }

    /** Verified Galaxy phone and One UI compatibility matrix displayed inside the app. */
    static final String[][] COMPAT_ROWS = {
            {"Galaxy S26 series (One UI 9.5 Beta, Android 17)",
                    "All core unlocks work out of the box: One UI 10 & AI 20271 spoof, Ask Bixby, Samsung Headline, Torch Fix, and Gemma 4 replies. My Collections works with Samsung Memory APK + Memory Gemini."},
            {"Galaxy S26, S25, S24, S23, Z Fold/Flip (One UI 9.0, Android 16)",
                    "Core spoof, AI 20271, Object Eraser flags, and Gemma 4 work. Ask Bixby needs Capture 6.3.50 + Bixby 5.0.10.86 (note: S26U Capture 6.3.50 can crash Screen Recorder on One UI 9.0). Headline and My Collections need One UI 9.5."},
            {"Galaxy S25, S24, S23, Fold/Flip, A-series (One UI 8 / 8.5, Android 16)",
                    "Core spoof, AI 20271, and Gemma 4 (8 GB+ RAM) work. Capture 6.3.50 and Bixby 5.0.10.86 meet minSdk 35/34, though Screen Recorder may crash on non-9.5 ROMs. Avoid Camera preset."},
            {"Galaxy S24, S23, S22, Fold/Flip, A-series (One UI 7.0, Android 15)",
                    "Core spoof, AI 20271, and Gemma 4 work. Capture 6.3.50 meets minSdk 35 (ROM quirks possible). Headline and My Collections require Android 17 / One UI 9.5."},
            {"Galaxy S23, S22, S21 (One UI 6.1, Android 14)",
                    "Version and AI flag spoofing, Writing/Transcript/Photo Assist AI-safe mode, and local Smart Replies work. Ask Bixby is unavailable because Capture 6.3.50 requires Android 15 (SDK 35)."},
            {"Galaxy S21, S20, Note 20, Fold/Flip, A-series (One UI 3.1 - 5.1, Android 11 - 13)",
                    "Earliest supported One UI builds (minSdk 30). Core version/AI spoofing, early-One-UI AI-safe mode (skips One UI/SEP spoofing inside Keyboard, Voice Recorder, and Photo Editor), Torch Fix, and local Smart Replies work cleanly. Galaxy AI apps still require Samsung ROM AI packages."},
            {"Unrooted or non-Samsung ROMs",
                    "Spoofing and Torch Fix require root (KernelSU / Magisk) + LSPosed or Vector. Local Proactive Smart Replies (rules + Gemma 4) still work standalone."}
    };

    /** Compares dotted version strings like "6.3.50" vs "6.3.49" or "5.0.10.86" vs "5.0.9.99". */
    static int compareDottedVersion(String actual, String required) {
        if (actual == null && required == null) return 0;
        if (actual == null) return -1;
        if (required == null) return 1;
        int[] a = parseVersionParts(actual);
        int[] b = parseVersionParts(required);
        int len = Math.max(a.length, b.length);
        for (int i = 0; i < len; i++) {
            int av = i < a.length ? a[i] : 0;
            int bv = i < b.length ? b[i] : 0;
            if (av != bv) return Integer.compare(av, bv);
        }
        return 0;
    }

    private static int[] parseVersionParts(String ver) {
        String clean = ver.trim();
        int cut = -1;
        for (int i = 0; i < clean.length(); i++) {
            char c = clean.charAt(i);
            if (!Character.isDigit(c) && c != '.') {
                cut = i;
                break;
            }
        }
        if (cut >= 0) clean = clean.substring(0, cut);
        if (clean.isEmpty()) return new int[]{0};
        String[] parts = clean.split("\\.");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                out[i] = parts[i].isEmpty() ? 0 : Integer.parseInt(parts[i]);
            } catch (NumberFormatException e) {
                out[i] = 0;
            }
        }
        return out;
    }

    /** Evaluates availability and honest status hints for every category on the given device. */
    static Map<String, FeatureStatus> evaluate(DeviceSnapshot d) {
        Map<String, FeatureStatus> out = new LinkedHashMap<>();

        // 1. Galaxy AI & One UI 10 Core
        if (d.sdkInt >= 30) {
            out.put(CAT_AI_CORE, new FeatureStatus(true, "Supported",
                    "Works on Android 11+ with LSPosed or Vector."));
        } else {
            out.put(CAT_AI_CORE, new FeatureStatus(false, "Requires Android 11+",
                    "Features Unlocker requires Android 11 (SDK 30) or newer."));
        }

        // 2. AI Select & Ask Bixby
        if (d.sdkInt < 35) {
            out.put(CAT_AI_SELECT, new FeatureStatus(false, "Requires Android 15+",
                    "Samsung Capture 6.3.50 requires Android 15 (SDK 35) or newer for Ask Bixby."));
        } else {
            boolean capOk = d.smartCaptureVer != null && compareDottedVersion(d.smartCaptureVer, MIN_SMARTCAPTURE_VER) >= 0;
            boolean bixOk = d.bixbyVer != null && compareDottedVersion(d.bixbyVer, MIN_BIXBY_VER) >= 0;
            if (capOk && bixOk) {
                String extra = d.isOneUi95OrNewer()
                        ? "Capture " + d.smartCaptureVer + " and Bixby " + d.bixbyVer + " ready."
                        : "Capture " + d.smartCaptureVer + " and Bixby " + d.bixbyVer + " detected. Note: S26U Capture 6.3.50 can crash Screen Recorder on One UI 9.0 or earlier.";
                out.put(CAT_AI_SELECT, new FeatureStatus(true, "Ready", extra));
            } else if (!capOk) {
                String cur = d.smartCaptureVer == null ? "not detected" : d.smartCaptureVer;
                out.put(CAT_AI_SELECT, new FeatureStatus(false, "Needs Capture 6.3.50+",
                        "Installed Samsung Capture: " + cur + ". Ask Bixby needs 6.3.50+ (note: S26U 6.3.50 can crash Screen Recorder on One UI 9.0 or older)."));
            } else {
                String cur = d.bixbyVer == null ? "not detected" : d.bixbyVer;
                out.put(CAT_AI_SELECT, new FeatureStatus(false, "Needs Bixby 5.0.10.86+",
                        "Installed Bixby: " + cur + ". Update Bixby to 5.0.10.86+ and complete onboarding once."));
            }
        }

        // 2b. Writing & Transcript Assist (Samsung Keyboard, Voice Recorder, IntelliVoice)
        if (d.honeyboardVer != null || d.voiceNoteVer != null) {
            String badge = (d.honeyboardVer != null && d.voiceNoteVer != null)
                    ? "Keyboard & Recorder ready"
                    : (d.honeyboardVer != null ? "Keyboard ready" : "Voice Recorder ready");
            out.put(CAT_WRITING_TRANSCRIPT, new FeatureStatus(true, badge,
                    "Spoofs Galaxy AI Writing and Transcript Assist floating features inside Samsung Keyboard, Voice Recorder, and IntelliVoice. Early-One-UI AI-safe mode automatically skips One UI/SEP spoofing in these apps."));
        } else {
            out.put(CAT_WRITING_TRANSCRIPT, new FeatureStatus(false, "Samsung Keyboard/Recorder missing",
                    "Samsung Keyboard (honeyboard) and Voice Recorder (voicenote) were not detected on this device."));
        }

        // 3. Photo Assist & Object Eraser (Gallery, Photo Editor, Visual Cloud Core, AI Core)
        if (d.photoEditorVer != null || d.visualCloudCoreVer != null) {
            String badge = d.photoEditorVer != null
                    ? "Photo Editor " + d.photoEditorVer
                    : "Visual Cloud Core " + d.visualCloudCoreVer;
            out.put(CAT_OBJECT_ERASER, new FeatureStatus(true, badge,
                    "Spoofs Galaxy AI Photo Assist and Object Eraser flags inside Gallery, Photo Editor, Visual Cloud Core, and AI Core. Early-One-UI AI-safe mode skips One UI/SEP spoofing inside Photo Editor, Visual Cloud Core, and AI Core."));
        } else {
            out.put(CAT_OBJECT_ERASER, new FeatureStatus(false, "Photo Editor not found",
                    "Samsung Photo Editor (com.sec.android.mimage.photoretouching) and Visual Cloud Core were not detected on this device."));
        }

        // 4. Proactive Smart Replies (Gemma 4 + Rules)
        out.put(CAT_SMART_REPLIES, new FeatureStatus(true, "Local on-device",
                "Rules work on any Android 11+ phone; Gemma 4 E2B works best with 8 GB+ RAM."));

        // 5. Camera Assistant Torch Fix
        if (d.cameraXmlExists) {
            String badge = d.torchBindMounted ? "Active" : (d.torchFlagPresent ? "In ROM" : "Ready");
            out.put(CAT_TORCH_FIX, new FeatureStatus(true, badge,
                    d.torchBindMounted
                            ? "Torch Fix bind-mount is live on /system/cameradata/camera-feature.xml."
                            : (d.torchFlagPresent
                                    ? "Your ROM already includes SUPPORT_CAMERA_ASSISTANT_FLASHLIGHT=true."
                                    : "Patches your phone's own camera-feature.xml via live zero-reboot bind-mount (safe for DirtyFrag and temporary root).")));
        } else {
            out.put(CAT_TORCH_FIX, new FeatureStatus(false, "Samsung XML missing",
                    "/system/cameradata/camera-feature.xml was not found on this phone."));
        }

        // 6. Samsung Headline (System UI pill)
        if (d.isOneUi95OrNewer()) {
            out.put(CAT_HEADLINE, new FeatureStatus(true, "One UI 9.5 ready",
                    "Enables persist.debug.sysui.headline=true inside System UI without changing One UI version."));
        } else {
            out.put(CAT_HEADLINE, new FeatureStatus(false, "Requires One UI 9.5",
                    "Samsung Headline status bar pill code only exists in One UI 9.5 (Android 17) System UI builds."));
        }

        // 7. Apps & Scope Presets
        out.put(CAT_APPS, new FeatureStatus(true, "Presets",
                "Choose which Samsung apps receive spoofing. Keep Camera off unless testing on S26 One UI 9.5."));

        // 8. Device Identity & Version
        out.put(CAT_IDENTITY, new FeatureStatus(true, "Optional",
                "Optional Galaxy S27 Ultra identity spoof and custom One UI / SEP / AI numbers."));

        return out;
    }

    /** Probes the real device cleanly without invoking su. */
    static DeviceSnapshot probe(Context ctx, boolean worldReadable, boolean moduleActive) {
        int realOneUi = parseIntSafe(readProp("ro.build.version.oneui"));
        int realAi = readRealAiVersion();
        String cap = pkgVersion(ctx, "com.samsung.android.app.smartcapture");
        String bix = pkgVersion(ctx, "com.samsung.android.bixby.agent");
        String mem = pkgVersion(ctx, "com.samsung.android.app.memory");
        boolean memGem = pkgVersion(ctx, "com.tjg.memorygemini") != null;
        String pe = pkgVersion(ctx, "com.sec.android.mimage.photoretouching");
        String hb = pkgVersion(ctx, "com.samsung.android.honeyboard");
        String vn = pkgVersion(ctx, "com.sec.android.app.voicenote");
        String iv = pkgVersion(ctx, "com.samsung.android.intellivoiceservice");
        String vcc = pkgVersion(ctx, "com.samsung.android.visual.cloudcore");
        String aic = pkgVersion(ctx, "com.samsung.android.aicore");
        TorchFixHelper.TorchStatus torch = TorchFixHelper.probeReadOnly();
        return new DeviceSnapshot(
                Build.VERSION.SDK_INT, realOneUi, realAi,
                cap, bix, mem, memGem, pe,
                torch.xmlExists, torch.flagPresent, torch.bindMounted,
                worldReadable, moduleActive,
                hb, vn, iv, vcc, aic);
    }

    private static String pkgVersion(Context ctx, String pkg) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(pkg, 0);
            if (pi == null) return null;
            return pi.versionName != null ? pi.versionName : String.valueOf(pi.getLongVersionCode());
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        } catch (Throwable t) {
            return null;
        }
    }

    static String readProp(String key) {
        try {
            Class<?> c = Class.forName("android.os.SystemProperties");
            Object v = c.getMethod("get", String.class, String.class).invoke(null, key, "");
            return v == null ? "" : v.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    static int readRealAiVersion() {
        try {
            Class<?> c = Class.forName("com.samsung.android.feature.SemFloatingFeature");
            Object inst = c.getMethod("getInstance").invoke(null);
            Object v = c.getMethod("getInt", String.class, int.class).invoke(inst, Config.FF_AI_VERSION, -1);
            if (v instanceof Integer) return (Integer) v;
        } catch (Throwable ignored) {}
        return -1;
    }

    private static int parseIntSafe(String s) {
        try {
            return Integer.parseInt(s == null ? "" : s.trim());
        } catch (Throwable t) {
            return 0;
        }
    }
}
