package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure-Java device and One UI compatibility evaluator for OneUi Pro.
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
    static final String CAT_HEALTH_ASSIST = "health_assist";
    static final String CAT_NOW_SUITE = "now_suite";
    static final String CAT_MORE_AI = "more_ai";
    static final String CAT_AI_XML_PATCH = "ai_xml_patch";
    static final String CAT_SMART_VIEW = "smart_view";
    static final String CAT_EDGE_PANEL = "edge_panel";

    static final String MIN_SMARTCAPTURE_VER = "6.3.50";
    static final String MIN_BIXBY_VER = "5.0.10.86";

    static final String[] SIGNATURE_WALLPAPER_PACKAGES = {
            "com.samsung.android.wallpaper.content.signature.infinity1",
            "com.samsung.android.wallpaper.content.signature.infinity2",
            "com.samsung.android.wallpaper.content.signature.infinity3",
            "com.samsung.android.wallpaper.content.signature.infinity4",
            "com.samsung.android.wallpaper.content.signature.infinity5",
            "com.samsung.android.wallpaper.content.signature.dex_image1",
            "com.samsung.android.wallpaper.content.signature.dex_image2",
            "com.samsung.android.wallpaper.content.signature.dex_image3",
            "com.samsung.android.wallpaper.content.signature.dex_image4",
            "com.samsung.android.wallpaper.content.signature.dex_image5"
    };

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
        final String shealthVer;
        final String scsVer;
        final String bixbyWakeupVer;
        final String sketchbookVer;
        final String smartSuggestionsVer;
        final String pacVer;
        final String dressroomVer;
        final String liveEffectVer;
        final String spriteWallpaperVer;
        final String smartMirroringVer;
        final boolean wifiDirectSupported;
        final String edgeConfig;
        final String galaxyLabsVer;
        final int systemUiTargetSdk;
        final String androidRelease;
        final boolean floatingXmlExists;
        final boolean floatingXmlPatched;
        final boolean floatingXmlMounted;
        final String sepCategory;
        final boolean apkOnIncrementalFs;
        final String sbrowserVer;
        final String calendarVer;
        final String contactsVer;
        final String galaxyRawVer;
        final String imageEnhancerVer;
        final String fit4PluginVer;
        final String galaxyPremiumVer;
        final String budsUniteMgrVer;
        final List<String> signatureWallpaperPacks;
        final int sdkIntFull;
        final String agentUnderstanderVer;
        final String agentUnderstanderPath;
        final boolean agentUnderstanderStub;
        final String googleAppVer;
        final boolean personalContextPresent;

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
            this(sdkInt, realOneUiInt, realAiInt, smartCaptureVer, bixbyVer, memoryVer,
                    memoryGeminiInstalled, photoEditorVer, cameraXmlExists, torchFlagPresent, torchBindMounted,
                    worldReadable, moduleActive, honeyboardVer, voiceNoteVer, intelliVoiceVer,
                    visualCloudCoreVer, aiCoreVer,
                    null, null, null, null, null, null, null, 0, null, false, false, false);
        }

        DeviceSnapshot(int sdkInt, int realOneUiInt, int realAiInt,
                       String smartCaptureVer, String bixbyVer, String memoryVer,
                       boolean memoryGeminiInstalled, String photoEditorVer,
                       boolean cameraXmlExists, boolean torchFlagPresent, boolean torchBindMounted,
                       boolean worldReadable, boolean moduleActive,
                       String honeyboardVer, String voiceNoteVer, String intelliVoiceVer,
                       String visualCloudCoreVer, String aiCoreVer,
                       String shealthVer, String scsVer, String bixbyWakeupVer,
                       String sketchbookVer, String smartSuggestionsVer, String dressroomVer,
                       String galaxyLabsVer, int systemUiTargetSdk, String androidRelease,
                       boolean floatingXmlExists, boolean floatingXmlPatched, boolean floatingXmlMounted) {
            this(sdkInt, realOneUiInt, realAiInt, smartCaptureVer, bixbyVer, memoryVer,
                    memoryGeminiInstalled, photoEditorVer, cameraXmlExists, torchFlagPresent, torchBindMounted,
                    worldReadable, moduleActive, honeyboardVer, voiceNoteVer, intelliVoiceVer,
                    visualCloudCoreVer, aiCoreVer, shealthVer, scsVer, bixbyWakeupVer,
                    sketchbookVer, smartSuggestionsVer, dressroomVer, galaxyLabsVer,
                    systemUiTargetSdk, androidRelease, floatingXmlExists, floatingXmlPatched,
                    floatingXmlMounted, null);
        }

        DeviceSnapshot(int sdkInt, int realOneUiInt, int realAiInt,
                       String smartCaptureVer, String bixbyVer, String memoryVer,
                       boolean memoryGeminiInstalled, String photoEditorVer,
                       boolean cameraXmlExists, boolean torchFlagPresent, boolean torchBindMounted,
                       boolean worldReadable, boolean moduleActive,
                       String honeyboardVer, String voiceNoteVer, String intelliVoiceVer,
                       String visualCloudCoreVer, String aiCoreVer,
                       String shealthVer, String scsVer, String bixbyWakeupVer,
                       String sketchbookVer, String smartSuggestionsVer, String dressroomVer,
                       String galaxyLabsVer, int systemUiTargetSdk, String androidRelease,
                       boolean floatingXmlExists, boolean floatingXmlPatched, boolean floatingXmlMounted,
                       String sepCategory) {
            this(sdkInt, realOneUiInt, realAiInt, smartCaptureVer, bixbyVer, memoryVer,
                    memoryGeminiInstalled, photoEditorVer, cameraXmlExists, torchFlagPresent, torchBindMounted,
                    worldReadable, moduleActive, honeyboardVer, voiceNoteVer, intelliVoiceVer,
                    visualCloudCoreVer, aiCoreVer, shealthVer, scsVer, bixbyWakeupVer,
                    sketchbookVer, smartSuggestionsVer, dressroomVer, galaxyLabsVer,
                    systemUiTargetSdk, androidRelease, floatingXmlExists, floatingXmlPatched,
                    floatingXmlMounted, sepCategory, false);
        }

        DeviceSnapshot(int sdkInt, int realOneUiInt, int realAiInt,
                       String smartCaptureVer, String bixbyVer, String memoryVer,
                       boolean memoryGeminiInstalled, String photoEditorVer,
                       boolean cameraXmlExists, boolean torchFlagPresent, boolean torchBindMounted,
                       boolean worldReadable, boolean moduleActive,
                       String honeyboardVer, String voiceNoteVer, String intelliVoiceVer,
                       String visualCloudCoreVer, String aiCoreVer,
                       String shealthVer, String scsVer, String bixbyWakeupVer,
                       String sketchbookVer, String smartSuggestionsVer, String dressroomVer,
                       String galaxyLabsVer, int systemUiTargetSdk, String androidRelease,
                       boolean floatingXmlExists, boolean floatingXmlPatched, boolean floatingXmlMounted,
                       String sepCategory, boolean apkOnIncrementalFs) {
            this(sdkInt, realOneUiInt, realAiInt, smartCaptureVer, bixbyVer, memoryVer,
                    memoryGeminiInstalled, photoEditorVer, cameraXmlExists, torchFlagPresent, torchBindMounted,
                    worldReadable, moduleActive, honeyboardVer, voiceNoteVer, intelliVoiceVer,
                    visualCloudCoreVer, aiCoreVer, shealthVer, scsVer, bixbyWakeupVer,
                    sketchbookVer, smartSuggestionsVer, dressroomVer, galaxyLabsVer,
                    systemUiTargetSdk, androidRelease, floatingXmlExists, floatingXmlPatched,
                    floatingXmlMounted, sepCategory, apkOnIncrementalFs, null);
        }

        DeviceSnapshot(int sdkInt, int realOneUiInt, int realAiInt,
                       String smartCaptureVer, String bixbyVer, String memoryVer,
                       boolean memoryGeminiInstalled, String photoEditorVer,
                       boolean cameraXmlExists, boolean torchFlagPresent, boolean torchBindMounted,
                       boolean worldReadable, boolean moduleActive,
                       String honeyboardVer, String voiceNoteVer, String intelliVoiceVer,
                       String visualCloudCoreVer, String aiCoreVer,
                       String shealthVer, String scsVer, String bixbyWakeupVer,
                       String sketchbookVer, String smartSuggestionsVer, String dressroomVer,
                       String galaxyLabsVer, int systemUiTargetSdk, String androidRelease,
                       boolean floatingXmlExists, boolean floatingXmlPatched, boolean floatingXmlMounted,
                       String sepCategory, boolean apkOnIncrementalFs, String pacVer) {
            this(sdkInt, realOneUiInt, realAiInt, smartCaptureVer, bixbyVer, memoryVer,
                    memoryGeminiInstalled, photoEditorVer, cameraXmlExists, torchFlagPresent, torchBindMounted,
                    worldReadable, moduleActive, honeyboardVer, voiceNoteVer, intelliVoiceVer,
                    visualCloudCoreVer, aiCoreVer, shealthVer, scsVer, bixbyWakeupVer,
                    sketchbookVer, smartSuggestionsVer, dressroomVer, galaxyLabsVer,
                    systemUiTargetSdk, androidRelease, floatingXmlExists, floatingXmlPatched, floatingXmlMounted,
                    sepCategory, apkOnIncrementalFs, pacVer,
                    null, null, null, false, "");
        }

        DeviceSnapshot(int sdkInt, int realOneUiInt, int realAiInt,
                       String smartCaptureVer, String bixbyVer, String memoryVer,
                       boolean memoryGeminiInstalled, String photoEditorVer,
                       boolean cameraXmlExists, boolean torchFlagPresent, boolean torchBindMounted,
                       boolean worldReadable, boolean moduleActive,
                       String honeyboardVer, String voiceNoteVer, String intelliVoiceVer,
                       String visualCloudCoreVer, String aiCoreVer,
                       String shealthVer, String scsVer, String bixbyWakeupVer,
                       String sketchbookVer, String smartSuggestionsVer, String dressroomVer,
                       String galaxyLabsVer, int systemUiTargetSdk, String androidRelease,
                       boolean floatingXmlExists, boolean floatingXmlPatched, boolean floatingXmlMounted,
                       String sepCategory, boolean apkOnIncrementalFs, String pacVer,
                       String liveEffectVer, String spriteWallpaperVer, String smartMirroringVer,
                       boolean wifiDirectSupported, String edgeConfig) {
            this(sdkInt, realOneUiInt, realAiInt, smartCaptureVer, bixbyVer, memoryVer,
                    memoryGeminiInstalled, photoEditorVer, cameraXmlExists, torchFlagPresent, torchBindMounted,
                    worldReadable, moduleActive, honeyboardVer, voiceNoteVer, intelliVoiceVer,
                    visualCloudCoreVer, aiCoreVer, shealthVer, scsVer, bixbyWakeupVer,
                    sketchbookVer, smartSuggestionsVer, dressroomVer, galaxyLabsVer,
                    systemUiTargetSdk, androidRelease, floatingXmlExists, floatingXmlPatched,
                    floatingXmlMounted, sepCategory, apkOnIncrementalFs, pacVer,
                    liveEffectVer, spriteWallpaperVer, smartMirroringVer, wifiDirectSupported,
                    edgeConfig, null, null, null, null, null, null, null, null,
                    Collections.emptyList());
        }

        DeviceSnapshot(int sdkInt, int realOneUiInt, int realAiInt,
                       String smartCaptureVer, String bixbyVer, String memoryVer,
                       boolean memoryGeminiInstalled, String photoEditorVer,
                       boolean cameraXmlExists, boolean torchFlagPresent, boolean torchBindMounted,
                       boolean worldReadable, boolean moduleActive,
                       String honeyboardVer, String voiceNoteVer, String intelliVoiceVer,
                       String visualCloudCoreVer, String aiCoreVer,
                       String shealthVer, String scsVer, String bixbyWakeupVer,
                       String sketchbookVer, String smartSuggestionsVer, String dressroomVer,
                       String galaxyLabsVer, int systemUiTargetSdk, String androidRelease,
                       boolean floatingXmlExists, boolean floatingXmlPatched, boolean floatingXmlMounted,
                       String sepCategory, boolean apkOnIncrementalFs, String pacVer,
                       String liveEffectVer, String spriteWallpaperVer, String smartMirroringVer,
                       boolean wifiDirectSupported, String edgeConfig,
                       String sbrowserVer, String calendarVer, String contactsVer,
                       String galaxyRawVer, String imageEnhancerVer, String fit4PluginVer,
                       String galaxyPremiumVer, String budsUniteMgrVer,
                       List<String> signatureWallpaperPacks) {
            this(sdkInt, realOneUiInt, realAiInt, smartCaptureVer, bixbyVer, memoryVer,
                    memoryGeminiInstalled, photoEditorVer, cameraXmlExists, torchFlagPresent, torchBindMounted,
                    worldReadable, moduleActive, honeyboardVer, voiceNoteVer, intelliVoiceVer,
                    visualCloudCoreVer, aiCoreVer, shealthVer, scsVer, bixbyWakeupVer,
                    sketchbookVer, smartSuggestionsVer, dressroomVer, galaxyLabsVer,
                    systemUiTargetSdk, androidRelease, floatingXmlExists, floatingXmlPatched,
                    floatingXmlMounted, sepCategory, apkOnIncrementalFs, pacVer,
                    liveEffectVer, spriteWallpaperVer, smartMirroringVer, wifiDirectSupported,
                    edgeConfig, sbrowserVer, calendarVer, contactsVer, galaxyRawVer, imageEnhancerVer,
                    fit4PluginVer, galaxyPremiumVer, budsUniteMgrVer, signatureWallpaperPacks,
                    0, null, null, false, null, false);
        }

        DeviceSnapshot(int sdkInt, int realOneUiInt, int realAiInt,
                       String smartCaptureVer, String bixbyVer, String memoryVer,
                       boolean memoryGeminiInstalled, String photoEditorVer,
                       boolean cameraXmlExists, boolean torchFlagPresent, boolean torchBindMounted,
                       boolean worldReadable, boolean moduleActive,
                       String honeyboardVer, String voiceNoteVer, String intelliVoiceVer,
                       String visualCloudCoreVer, String aiCoreVer,
                       String shealthVer, String scsVer, String bixbyWakeupVer,
                       String sketchbookVer, String smartSuggestionsVer, String dressroomVer,
                       String galaxyLabsVer, int systemUiTargetSdk, String androidRelease,
                       boolean floatingXmlExists, boolean floatingXmlPatched, boolean floatingXmlMounted,
                       String sepCategory, boolean apkOnIncrementalFs, String pacVer,
                       String liveEffectVer, String spriteWallpaperVer, String smartMirroringVer,
                       boolean wifiDirectSupported, String edgeConfig,
                       String sbrowserVer, String calendarVer, String contactsVer,
                       String galaxyRawVer, String imageEnhancerVer, String fit4PluginVer,
                       String galaxyPremiumVer, String budsUniteMgrVer,
                       List<String> signatureWallpaperPacks,
                       int sdkIntFull, String agentUnderstanderVer, String agentUnderstanderPath,
                       boolean agentUnderstanderStub, String googleAppVer,
                       boolean personalContextPresent) {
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
            this.shealthVer = shealthVer;
            this.scsVer = scsVer;
            this.bixbyWakeupVer = bixbyWakeupVer;
            this.sketchbookVer = sketchbookVer;
            this.smartSuggestionsVer = smartSuggestionsVer;
            this.pacVer = pacVer;
            this.dressroomVer = dressroomVer;
            this.liveEffectVer = liveEffectVer;
            this.spriteWallpaperVer = spriteWallpaperVer;
            this.smartMirroringVer = smartMirroringVer;
            this.wifiDirectSupported = wifiDirectSupported;
            this.edgeConfig = edgeConfig == null ? "" : edgeConfig;
            this.galaxyLabsVer = galaxyLabsVer;
            this.systemUiTargetSdk = systemUiTargetSdk;
            this.androidRelease = androidRelease;
            this.floatingXmlExists = floatingXmlExists;
            this.floatingXmlPatched = floatingXmlPatched;
            this.floatingXmlMounted = floatingXmlMounted;
            this.sepCategory = sepCategory;
            this.apkOnIncrementalFs = apkOnIncrementalFs;
            this.sbrowserVer = sbrowserVer;
            this.calendarVer = calendarVer;
            this.contactsVer = contactsVer;
            this.galaxyRawVer = galaxyRawVer;
            this.imageEnhancerVer = imageEnhancerVer;
            this.fit4PluginVer = fit4PluginVer;
            this.galaxyPremiumVer = galaxyPremiumVer;
            this.budsUniteMgrVer = budsUniteMgrVer;
            this.signatureWallpaperPacks = signatureWallpaperPacks == null
                    ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(signatureWallpaperPacks));
            this.sdkIntFull = sdkIntFull;
            this.agentUnderstanderVer = agentUnderstanderVer;
            this.agentUnderstanderPath = agentUnderstanderPath;
            this.agentUnderstanderStub = agentUnderstanderStub;
            this.googleAppVer = googleAppVer;
            this.personalContextPresent = personalContextPresent;
        }

        boolean isOneUi95OrNewer() {
            return sdkInt >= 37 && (systemUiTargetSdk <= 0 || systemUiTargetSdk >= 37);
        }

        boolean isPortRomMismatch() {
            int relMajor = parseLeadingInt(androidRelease);
            int expectedMajor = expectedAndroidMajorForSdk(sdkInt);
            if (relMajor > 0 && expectedMajor > 0 && relMajor > expectedMajor) {
                return true;
            }
            if (realOneUiInt >= 90500 && sdkInt > 0 && sdkInt < 37) {
                return true;
            }
            if (systemUiTargetSdk > 0 && sdkInt > 0 && systemUiTargetSdk < sdkInt - 1) {
                return true;
            }
            return false;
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

    static final class DiagnosticTip {
        final String severity;
        final String title;
        final String detail;
        final String actionId;

        DiagnosticTip(String severity, String title, String detail, String actionId) {
            this.severity = severity;
            this.title = title;
            this.detail = detail;
            this.actionId = actionId;
        }
    }

    static final class DeviceSummary {
        final String headline;
        final String detail;
        final int availableCount;
        final int unavailableCount;
        final boolean portRom;
        final String androidLabel;

        DeviceSummary(String headline, String detail, int availableCount, int unavailableCount,
                      boolean portRom, String androidLabel) {
            this.headline = headline;
            this.detail = detail;
            this.availableCount = availableCount;
            this.unavailableCount = unavailableCount;
            this.portRom = portRom;
            this.androidLabel = androidLabel;
        }
    }

    static final class CompanionRequirement {
        final String featureName;
        final String packageName;
        final String recommendedVersion;
        final String installedVersion;
        final int minSdk;
        final boolean compatibleWithDevice;
        final boolean installed;
        final String note;

        CompanionRequirement(String featureName, String packageName, String recommendedVersion,
                             String installedVersion, int minSdk, boolean compatibleWithDevice,
                             boolean installed, String note) {
            this.featureName = featureName;
            this.packageName = packageName;
            this.recommendedVersion = recommendedVersion;
            this.installedVersion = installedVersion;
            this.minSdk = minSdk;
            this.compatibleWithDevice = compatibleWithDevice;
            this.installed = installed;
            this.note = note;
        }
    }

    static final class ScopeEntry {
        final String displayName;
        final String packageName;
        final String reason;
        final boolean installed;
        final boolean recommended;

        ScopeEntry(String displayName, String packageName, String reason,
                   boolean installed, boolean recommended) {
            this.displayName = displayName;
            this.packageName = packageName;
            this.reason = reason;
            this.installed = installed;
            this.recommended = recommended;
        }
    }

    /** Verified Galaxy phone and One UI compatibility matrix displayed inside the app. */
    static final String[][] COMPAT_ROWS = {
            {"Galaxy S26 series (One UI 9.5 Beta, Android 17)",
                    "All core unlocks work out of the box: One UI 10 & AI 20271 spoof, Ask Bixby, Samsung Headline, Health Assist, Now Brief/Nudge, Live AI XML Patcher, Torch Fix, and Gemma 4 replies."},
            {"Galaxy S26, S25, S24, S23, Z Fold/Flip (One UI 9.0, Android 16)",
                    "Core spoof, AI 20271, Live AI XML Patcher, Photo/Writing/Health/Now Assist, and Gemma 4 work. Ask Bixby needs Capture 6.3.50 + Bixby 5.0.10.86 (note: S26U Capture 6.3.50 can crash Screen Recorder on One UI 9.0). Headline and My Collections need One UI 9.5."},
            {"Galaxy S25, S24, S23, Fold/Flip, A-series (One UI 8 / 8.5, Android 16)",
                    "Core spoof, AI 20271, Live AI XML Patcher, and Gemma 4 (8 GB+ RAM) work. Capture 6.3.50 and Bixby 5.0.10.86 meet minSdk 35/34, though Screen Recorder may crash on non-9.5 ROMs. Avoid Camera preset."},
            {"Galaxy S24, S23, S22, Fold/Flip, A-series (One UI 7.0, Android 15)",
                    "Core spoof, AI 20271, Live AI XML Patcher, and Gemma 4 work. Capture 6.3.50 meets minSdk 35 (ROM quirks possible). Headline and My Collections require Android 17 / One UI 9.5."},
            {"Galaxy S23, S22, S21 (One UI 6.1, Android 14)",
                    "Version and AI flag spoofing, Writing/Transcript/Photo Assist AI-safe mode, Live AI XML Patcher, and local Smart Replies work. Ask Bixby is unavailable because Capture 6.3.50 requires Android 15 (SDK 35)."},
            {"Galaxy S21, S20, Note 20, Fold/Flip, A-series (One UI 3.1 - 5.1, Android 11 - 13)",
                    "Earliest supported One UI builds (minSdk 30). Core version/AI spoofing, early-One-UI AI-safe mode (skips One UI/SEP spoofing inside AI Assist and Photo Assist apps), Live AI XML Patcher, Torch Fix, and local Smart Replies work cleanly. Galaxy AI apps still require Samsung ROM AI packages."},
            {"Unrooted or non-Samsung ROMs",
                    "Spoofing, Live AI XML Patcher, and Torch Fix require root (KernelSU / Magisk) + LSPosed or Vector. Local Proactive Smart Replies (rules + Gemma 4) still work standalone."}
    };

    static int expectedAndroidMajorForSdk(int sdkInt) {
        if (sdkInt <= 0) return 0;
        if (sdkInt <= 30) return sdkInt - 19;
        if (sdkInt == 31 || sdkInt == 32) return 12;
        return sdkInt - 20;
    }

    private static int parseLeadingInt(String s) {
        if (s == null) return 0;
        String t = s.trim();
        if (t.isEmpty()) return 0;
        int end = 0;
        while (end < t.length() && Character.isDigit(t.charAt(end))) end++;
        if (end == 0) return 0;
        try {
            return Integer.parseInt(t.substring(0, end));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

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
                    "OneUi Pro requires Android 11 (SDK 30) or newer."));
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

        // 2b. Writing & Transcript Assist (Samsung Keyboard, Voice Recorder, IntelliVoice, SCS)
        if (d.honeyboardVer != null || d.voiceNoteVer != null || d.scsVer != null) {
            String badge = (d.honeyboardVer != null && d.voiceNoteVer != null)
                    ? "Keyboard & Recorder ready"
                    : (d.honeyboardVer != null ? "Keyboard ready"
                    : (d.voiceNoteVer != null ? "Voice Recorder ready" : "Core Services ready"));
            out.put(CAT_WRITING_TRANSCRIPT, new FeatureStatus(true, badge,
                    "Spoofs Galaxy AI Writing, Transcript, and Bixby floating features inside Samsung Keyboard, Voice Recorder, IntelliVoice, Core Services, and Bixby. Early-One-UI AI-safe mode automatically skips One UI/SEP spoofing in these apps."));
        } else {
            out.put(CAT_WRITING_TRANSCRIPT, new FeatureStatus(false, "Samsung Keyboard/Recorder missing",
                    "Samsung Keyboard (honeyboard), Voice Recorder (voicenote), and Samsung Core Services (scs) were not detected on this device."));
        }

        // 3. Photo Assist, Remaster, Live Effect & Zoom Enhancer
        if (d.photoEditorVer != null || d.visualCloudCoreVer != null || d.sketchbookVer != null
                || d.liveEffectVer != null || d.imageEnhancerVer != null) {
            String badge = d.photoEditorVer != null
                    ? "Photo Editor " + d.photoEditorVer
                    : (d.imageEnhancerVer != null
                    ? "Galaxy Enhance-X " + d.imageEnhancerVer
                    : (d.liveEffectVer != null
                    ? "Live Effect " + d.liveEffectVer
                    : (d.visualCloudCoreVer != null
                    ? "Visual Cloud Core " + d.visualCloudCoreVer
                    : "Creative Studio " + d.sketchbookVer)));
            out.put(CAT_OBJECT_ERASER, new FeatureStatus(true, badge,
                    "Spoofs Galaxy AI Photo Assist, Remaster, Live Effect, Object Eraser, and opt-in Zoom Enhancer flags across Gallery, Photo Editor, Photo Remaster, Sketchbook, Live Effect, Visual Cloud Core, and AI Core in AI-safe mode."));
        } else {
            out.put(CAT_OBJECT_ERASER, new FeatureStatus(false, "Photo Editor not found",
                    "Samsung Photo Editor (com.sec.android.mimage.photoretouching), Live Effect, Visual Cloud Core, and Creative Studio were not detected on this device."));
        }

        // 3b. Health Assist (Samsung Health)
        if (d.shealthVer != null) {
            out.put(CAT_HEALTH_ASSIST, new FeatureStatus(true, "Samsung Health " + d.shealthVer,
                    "Unlocks Galaxy AI Health Assist flags inside Samsung Health in AI-safe mode (skips One UI/SEP spoofing)."));
        } else {
            out.put(CAT_HEALTH_ASSIST, new FeatureStatus(false, "Samsung Health missing",
                    "Samsung Health (com.sec.android.app.shealth) was not detected on this phone."));
        }

        // 3c. Now Brief, Now Nudge, Personal Agent Core, My Collection & Wallpaper Weather AI
        if (d.smartSuggestionsVer != null || d.pacVer != null || d.memoryVer != null || d.dressroomVer != null || d.spriteWallpaperVer != null) {
            String badge = (d.smartSuggestionsVer != null && (d.dressroomVer != null || d.spriteWallpaperVer != null))
                    ? "Now Suite & Weather AI ready"
                    : (d.smartSuggestionsVer != null
                    ? "Smart Suggestions " + d.smartSuggestionsVer
                    : (d.pacVer != null
                    ? "Personal Agent Core " + d.pacVer
                    : (d.memoryVer != null
                    ? "My Collection " + d.memoryVer
                    : "Wallpaper Weather AI ready")));
            out.put(CAT_NOW_SUITE, new FeatureStatus(true, badge,
                    "Enables Now Brief, Now Nudge, Personal Agent Core (PAC), My Collection, Personalized Data Core, and Wallpaper Weather AI (GENWEATHER + SpriteWallpaper) in AI-safe mode."));
        } else {
            out.put(CAT_NOW_SUITE, new FeatureStatus(false, "Smart Suggestions missing",
                    "Samsung Smart Suggestions (com.samsung.android.smartsuggestions), Personal Agent Core, My Collection, Dressroom, and SpriteWallpaper were not detected on this phone."));
        }

        // 3d. Smart View & Cast
        if (d.smartMirroringVer != null && d.wifiDirectSupported) {
            out.put(CAT_SMART_VIEW, new FeatureStatus(true, "Smart View " + d.smartMirroringVer,
                    "Unlocks Smart View App Cast, D2D Quick Connect, VoIP audio routing, Continuity, and WFD property inside Smart Mirroring in AI-safe mode."));
        } else if (!d.wifiDirectSupported) {
            out.put(CAT_SMART_VIEW, new FeatureStatus(false, "No Wi-Fi Direct",
                    "This device does not declare android.hardware.wifi.direct hardware support required for wireless Smart View casting."));
        } else {
            out.put(CAT_SMART_VIEW, new FeatureStatus(false, "Smart Mirroring missing",
                    "Samsung Smart Mirroring (com.samsung.android.smartmirroring) was not detected on this phone."));
        }

        // 3e. Edge Panel (via AI XML Patcher only, never Xposed-hooking Launcher or Settings)
        boolean edgeMissing = Config.needsEdgePanelBoost(d.edgeConfig);
        if (!edgeMissing) {
            out.put(CAT_EDGE_PANEL, new FeatureStatus(true, "Enabled in ROM",
                    "Your ROM already enables SEC_FLOATING_FEATURE_COMMON_CONFIG_EDGE=panel without blocking Edge panel flags."));
        } else if (d.floatingXmlExists) {
            out.put(CAT_EDGE_PANEL, new FeatureStatus(true, "Boost available",
                    "Edge panel is disabled or omitted in floating_feature.xml. Turn on Edge panel in System > Edge panel and tap Apply live (never hooks Launcher or Settings)."));
        } else {
            out.put(CAT_EDGE_PANEL, new FeatureStatus(false, "System XML missing",
                    "/system/etc/floating_feature.xml is missing; cannot apply Edge panel XML unlock."));
        }

        // 3d. Call, Browsing, Interpreter & Video AI
        if (d.sdkInt >= 30) {
            out.put(CAT_MORE_AI, new FeatureStatus(true, "Optional",
                    "Unlocks Call Assist, Browsing Assist, Interpreter, Audio Eraser, and Video AI flags in supported Samsung apps (AI-safe mode)."));
        } else {
            out.put(CAT_MORE_AI, new FeatureStatus(false, "Requires Android 11+",
                    "Requires Android 11 (SDK 30) or newer."));
        }

        // 3e. Live Galaxy AI XML Patcher (/system/etc/floating_feature.xml)
        if (d.floatingXmlExists) {
            String badge = d.floatingXmlMounted ? "Active" : (d.floatingXmlPatched ? "Patched" : "Ready");
            out.put(CAT_AI_XML_PATCH, new FeatureStatus(true, badge,
                    d.floatingXmlMounted
                            ? "Galaxy AI XML patch bind-mount is live on /system/etc/floating_feature.xml."
                            : (d.floatingXmlPatched
                                    ? "Your floating_feature.xml already includes the Galaxy AI 20271 flags."
                                    : "Patches " + FloatingFeaturePatchHelper.SAFE_AI_TAGS.size()
                                            + " safe Galaxy AI flags into your phone's own floating_feature.xml via live zero-reboot bind-mount (safe for DirtyFrag). Unlocks Settings > Galaxy AI without hooking Android Settings.")));
        } else {
            out.put(CAT_AI_XML_PATCH, new FeatureStatus(false, "System XML missing",
                    "/system/etc/floating_feature.xml was not found on this phone."));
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
        if (d.isOneUi95OrNewer() && !d.isPortRomMismatch()) {
            out.put(CAT_HEADLINE, new FeatureStatus(true, "One UI 9.5 ready",
                    "Enables persist.debug.sysui.headline=true inside System UI without changing One UI version."));
        } else if (d.isPortRomMismatch()) {
            out.put(CAT_HEADLINE, new FeatureStatus(false, "Port ROM mismatch",
                    "This ROM reports newer Android/One UI labels than its real SDK (" + d.sdkInt
                            + (d.systemUiTargetSdk > 0 ? ", System UI targetSdk " + d.systemUiTargetSdk : "")
                            + "). Samsung Headline requires genuine One UI 9.5 (Android 17, SDK 37) System UI."));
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

    /**
     * Pure-Java diagnostic engine surfacing actionable setup warnings and one-tap fixes.
     */
    static List<DiagnosticTip> diagnoseIssues(
            DeviceSnapshot d, boolean enabled, boolean aiAssistOn, boolean photoAssistOn,
            boolean healthOn, boolean nowOn, Map<String, Boolean> presets, boolean anyScoped) {
        return diagnoseIssues(d, enabled, aiAssistOn, photoAssistOn, healthOn, nowOn, presets, anyScoped, false);
    }

    /**
     * Pure-Java diagnostic engine surfacing actionable setup warnings and one-tap fixes,
     * including Gallery Zoom Enhancer Media Provider compatibility warnings.
     */
    static List<DiagnosticTip> diagnoseIssues(
            DeviceSnapshot d, boolean enabled, boolean aiAssistOn, boolean photoAssistOn,
            boolean healthOn, boolean nowOn, Map<String, Boolean> presets, boolean anyScoped,
            boolean zoomEnhancerOn) {
        List<DiagnosticTip> tips = new ArrayList<>();
        if (d == null) return tips;

        if (zoomEnhancerOn) {
            tips.add(new DiagnosticTip(
                    "warn",
                    "Zoom Enhancer enabled (Gallery crash risk)",
                    "Zoom Enhancer can crash Samsung Gallery on timeline load with SQLiteException: no such column: AI.zoom_enhancer on Media Provider builds lacking that column. Live XML ZOOM_2K does not confirm database compatibility. Recover independently under Apps \u2192 Gallery \u2192 Zoom Enhancer and tap Restart Gallery without opening Gallery.",
                    null));
        }

        // 1. ADB incremental-fs (IncFS) Vector mount-namespace blocker, or LSPosed / Vector inactive
        if (!d.moduleActive && d.apkOnIncrementalFs) {
            tips.add(new DiagnosticTip(
                    "error",
                    "APK mounted on incremental-fs (Vector cannot load)",
                    "Vector can’t read this incremental install. Reinstall the same OneUi Pro edition from My Files. "
                            + "For ADB, replace OneUi-Pro.apk with your downloaded file name and run adb install --no-incremental -r OneUi-Pro.apk.",
                    null));
        } else if (!d.moduleActive || !d.worldReadable) {
            String detail = !d.worldReadable
                    ? "Settings sharing is unavailable. Enable OneUi Pro in LSPosed or Vector, then reopen this app so scoped apps can read your settings."
                    : "Check that Vector or LSPosed is active, enable this edition of OneUi Pro in Modules, then reopen it. Galaxy Headline can use Superuser separately.";
            tips.add(new DiagnosticTip("error", "LSPosed / Vector module inactive", detail, null));
        }

        // 2. Port ROM mismatch
        if (d.isPortRomMismatch()) {
            String rel = (d.androidRelease == null || d.androidRelease.trim().isEmpty()) ? "?" : d.androidRelease.trim();
            tips.add(new DiagnosticTip(
                    "warn",
                    "Port ROM version mismatch detected",
                    "ROM reports Android " + rel + " / One UI " + Config.pretty(d.realOneUiInt)
                            + ", while real Android SDK is " + d.sdkInt
                            + (d.systemUiTargetSdk > 0 ? " (System UI targetSdk " + d.systemUiTargetSdk + ")" : "")
                            + ". Keep Samsung Headline off and rely on AI-safe mode to prevent crashes.",
                    null));
        }

        // 3. Eddie's Galaxy Labs co-install
        if (d.galaxyLabsVer != null) {
            tips.add(new DiagnosticTip(
                    "warn",
                    "Galaxy Labs (com.eddie.galaxylabs) also installed",
                    "Detected com.eddie.galaxylabs v" + d.galaxyLabsVer
                            + ". Running two One UI / Galaxy AI spoofers on the same apps can cause conflicting hooks. Avoid scoping the same packages in both modules.",
                    null));
        }

        // 4. Risky presets (samsung_camera, store, settings) or anyScoped
        List<String> riskyActive = new ArrayList<>();
        if (isPresetTrue(presets, "samsung_camera")) riskyActive.add("Samsung Camera");
        if (isPresetTrue(presets, "store")) riskyActive.add("Galaxy Store");
        if (isPresetTrue(presets, "settings")) riskyActive.add("Android Settings");
        if (anyScoped) riskyActive.add("Allow any scoped app");
        if (!riskyActive.isEmpty()) {
            tips.add(new DiagnosticTip(
                    "warn",
                    "Risky presets or custom scope enabled",
                    "Currently on: " + String.join(", ", riskyActive)
                            + ". These can crash Samsung Camera or Settings, or offer incompatible Galaxy Store updates.",
                    "fix_risky"));
        }

        // 5. Missing scs / intellivoiceservice / bixby.wakeup companions
        boolean wantAssist = aiAssistOn || isPresetTrue(presets, "writing_assist") || isPresetTrue(presets, "transcript_assist");
        boolean wantBixby = aiAssistOn || isPresetTrue(presets, "bixby") || isPresetTrue(presets, "aiselect");
        List<String> missingCompanions = new ArrayList<>();
        if (wantAssist && d.scsVer == null) missingCompanions.add("Samsung Core Services (com.samsung.android.scs)");
        if (wantAssist && d.intelliVoiceVer == null) missingCompanions.add("IntelliVoice Service (com.samsung.android.intellivoiceservice)");
        if (wantBixby && d.bixbyWakeupVer == null) missingCompanions.add("Bixby Voice Wakeup (com.samsung.android.bixby.wakeup)");
        if (!missingCompanions.isEmpty()) {
            tips.add(new DiagnosticTip(
                    "warn",
                    "Missing Galaxy AI companion services",
                    "Not detected on this phone: " + String.join(", ", missingCompanions)
                            + ". Writing Assist, Transcript Assist, or Ask Bixby features may stay partial without these Samsung ROM services.",
                    null));
        }

        // 5b. Galaxy A-series sep_lite / sep_lite_new warning when Live XML Patcher is not yet active
        if (isSepLiteCategory(d.sepCategory) && !d.floatingXmlMounted && !d.floatingXmlPatched) {
            String cat = d.sepCategory.trim();
            tips.add(new DiagnosticTip(
                    "warn",
                    "Galaxy A-series " + cat + " detected",
                    "Your ROM uses " + cat + " instead of sep_basic, which hides Bixby AI and Ask Bixby on A-series phones. Open Live Galaxy AI XML Patcher, turn on A-series / Bixby sep_basic boost, and tap Apply live (no reboot).",
                    null));
        }

        // 5c. Live AI XML bind-mounted on disk while Zygote still caches pre-boot SemFloatingFeature
        if (d.floatingXmlMounted && d.floatingXmlPatched && d.realAiInt < 20271) {
            tips.add(new DiagnosticTip(
                    "warn",
                    "Live AI XML active on disk, waiting for boot preload",
                    "Zygote preloads SemFloatingFeature at boot, so Settings > Galaxy AI cannot see a live bind-mount applied after boot. Scoped apps still get AI 20271 via Vector. On permanent root, install the persistent boot module under System \u2192 Live AI XML Patcher and do a full reboot.",
                    null));
        }

        // 5d. One UI 9.5 Photo Editor (4.0.x) sideloaded on One UI 9.0 or older
        if (isOneUi95PhotoEditorOnOlderOneUi(d)) {
            tips.add(new DiagnosticTip(
                    "warn",
                    "One UI 9.5 Photo Editor on One UI " + Config.pretty(d.realOneUiInt),
                    "Photo Editor v" + d.photoEditorVer + " requires One UI 9.5 native image libraries and shows \"This image isn\u2019t supported\" on One UI "
                            + Config.pretty(d.realOneUiInt)
                            + ". Uninstall updates on Samsung Photo Editor (Settings \u2192 Apps \u2192 Photo Editor \u2192 \u22ee \u2192 Uninstall updates) to return to the stock build.",
                    null));
        }

        // 6. Helpful informational checks for enabled features whose target app is missing
        if (!enabled) {
            tips.add(new DiagnosticTip(
                    "info",
                    "Master spoof switch is paused",
                    "Turn on the master switch in Galaxy AI & One UI 10 when you are ready to spoof scoped apps.",
                    null));
        }
        if (healthOn && d.shealthVer == null) {
            tips.add(new DiagnosticTip(
                    "info",
                    "Health Assist enabled without Samsung Health",
                    "Install Samsung Health (com.sec.android.app.shealth) for Health Assist flags to take effect.",
                    null));
        }
        if (nowOn && d.smartSuggestionsVer == null && d.pacVer == null && d.memoryVer == null && d.dressroomVer == null) {
            tips.add(new DiagnosticTip(
                    "info",
                    "Now Suite enabled without Smart Suggestions",
                    "Smart Suggestions (PDI), Personal Agent Core, My Collection, and Wallpaper Dressroom were not detected on this phone.",
                    null));
        }
        if (photoAssistOn && d.photoEditorVer == null && d.visualCloudCoreVer == null && d.sketchbookVer == null) {
            tips.add(new DiagnosticTip(
                    "info",
                    "Photo Assist enabled without Samsung Photo Editor",
                    "Photo Editor, Visual Cloud Core, and Creative Studio were not detected on this phone.",
                    null));
        }

        addAgentUnderstanderTips(tips, d, isPresetTrue(presets, Config.PRESET_GEMINI_AGENT));

        return tips;
    }

    static final int SDK_FULL_37_2 = 37 * 100000 + 2;

    static int effectiveSdkIntFull(int sdkInt, int sdkIntFull) {
        if (sdkIntFull > 0) return sdkIntFull;
        if (sdkInt > 0) return sdkInt * 100000;
        return 0;
    }

    static boolean isSdkAtLeast37_2(int sdkInt, int sdkIntFull) {
        return effectiveSdkIntFull(sdkInt, sdkIntFull) >= SDK_FULL_37_2;
    }

    /** True when the installed Understander APK is the Google no-op stub. */
    static boolean isAgentUnderstanderStub(String versionName, boolean stubMeta) {
        if (stubMeta) return true;
        if (versionName == null) return false;
        String v = versionName.trim().toLowerCase(Locale.ROOT);
        return v.contains(".stub") || v.startsWith("stub.") || v.endsWith(".stub");
    }

    static boolean isPrivAppInstallPath(String path) {
        if (path == null) return false;
        String p = path.trim();
        return p.startsWith("/system/priv-app/")
                || p.startsWith("/system_ext/priv-app/")
                || p.startsWith("/product/priv-app/")
                || p.startsWith("/vendor/priv-app/");
    }

    /**
     * Honest Gemini Understander readiness text. Never claims that spoofing makes the stub work.
     */
    static String describeAgentUnderstander(DeviceSnapshot d) {
        if (d == null) {
            return "Gemini Understander status is unavailable.";
        }
        StringBuilder sb = new StringBuilder();
        if (d.agentUnderstanderVer == null) {
            sb.append("Gemini Understander is not installed.");
        } else if (d.agentUnderstanderStub) {
            sb.append("Gemini Understander is stub-only (")
                    .append(d.agentUnderstanderVer)
                    .append("). The 20 KB no-op stub cannot run Gemini. Spoofing does not make the stub work.");
        } else {
            sb.append("Gemini Understander ")
                    .append(d.agentUnderstanderVer)
                    .append(" is installed and is not marked as a stub.");
        }
        if (d.agentUnderstanderPath != null && !d.agentUnderstanderPath.trim().isEmpty()) {
            sb.append(" Path: ").append(d.agentUnderstanderPath.trim()).append('.');
            if (!isPrivAppInstallPath(d.agentUnderstanderPath)) {
                sb.append(" A user install cannot hold the privileged on-device intelligence permission.");
            }
        }
        if (!isSdkAtLeast37_2(d.sdkInt, d.sdkIntFull)) {
            sb.append(" This phone is below Android SDK 37.2, so Personal Context delegation is unavailable.");
        } else if (!d.personalContextPresent) {
            sb.append(" The Personal Context framework service was not detected.");
        }
        if (d.googleAppVer == null) {
            sb.append(" The Google app is not installed.");
        } else {
            sb.append(" Google app ").append(d.googleAppVer).append(" is installed.");
        }
        sb.append(" Google server-side gates, the default assistant role, and a Google-signed priv-app install still apply.");
        return sb.toString();
    }

    private static void addAgentUnderstanderTips(List<DiagnosticTip> tips, DeviceSnapshot d, boolean geminiAgentOn) {
        if (d == null) return;
        boolean understanderPresent = d.agentUnderstanderVer != null;
        if (!understanderPresent && !geminiAgentOn) return;

        if (d.agentUnderstanderStub) {
            tips.add(new DiagnosticTip(
                    "info",
                    "Gemini Understander is stub-only",
                    describeAgentUnderstander(d),
                    null));
        } else if (!understanderPresent && geminiAgentOn) {
            tips.add(new DiagnosticTip(
                    "info",
                    "Gemini Understander is not installed",
                    describeAgentUnderstander(d),
                    null));
        } else if (understanderPresent && (!isSdkAtLeast37_2(d.sdkInt, d.sdkIntFull) || !d.personalContextPresent
                || d.googleAppVer == null)) {
            tips.add(new DiagnosticTip(
                    "info",
                    "Gemini Understander is not ready on this phone",
                    describeAgentUnderstander(d),
                    null));
        }

        if (geminiAgentOn && d.googleAppVer == null && understanderPresent) {
            tips.add(new DiagnosticTip(
                    "info",
                    "Google app model spoof is on without the Google app",
                    "Install or enable the Google app (com.google.android.googlequicksearchbox). "
                            + "The opt-in preset only spoofs the model for that app when identity spoof is also on.",
                    null));
        }
    }

    private static boolean isPresetTrue(Map<String, Boolean> presets, String key) {
        return presets != null && Boolean.TRUE.equals(presets.get(key));
    }

    /**
     * Pure-Java 1-tap "Auto-set up for my phone" recommendation map.
     * Returns ONLY compatible, installed safe preference keys and values.
     * NEVER enables risky presets (samsung_camera, store, settings), any_scoped, model spoof,
     * or the optional Headline override. Never change an existing Headline choice.
     */
    static Map<String, Object> computeAutoSetupPrefs(DeviceSnapshot d) {
        Map<String, Object> out = new LinkedHashMap<>();
        boolean sdkOk = d == null || d.sdkInt >= 30;
        out.put(Config.K_ENABLED, Boolean.valueOf(sdkOk));
        out.put(Config.K_AI_VERSION_ON, Boolean.valueOf(sdkOk));
        out.put(Config.K_FEATURES, Boolean.TRUE);
        out.put(Config.K_GETPROP, Boolean.TRUE);
        out.put(Config.K_MODEL_ON, Boolean.FALSE);
        out.put(Config.K_ANY_SCOPED, Boolean.FALSE);

        // Risky presets are NEVER enabled by auto-setup
        out.put(Config.K_PRESET_PREFIX + "samsung_camera", Boolean.FALSE);
        out.put(Config.K_PRESET_PREFIX + "store", Boolean.FALSE);
        out.put(Config.K_PRESET_PREFIX + "settings", Boolean.FALSE);
        out.put(Config.K_PRESET_PREFIX + Config.PRESET_GEMINI_AGENT, Boolean.FALSE);

        if (d == null) {
            out.put(Config.K_AI_ASSIST_SUITE, Boolean.FALSE);
            out.put(Config.K_OBJECT_ERASER, Boolean.FALSE);
            out.put(Config.K_HEALTH_ASSIST, Boolean.FALSE);
            out.put(Config.K_NOW_SUITE, Boolean.FALSE);
            out.put(Config.K_PRESET_PREFIX + "test", Boolean.TRUE);
            out.put(Config.K_PRESET_PREFIX + "camera", Boolean.TRUE);
            return out;
        }

        Map<String, FeatureStatus> ev = evaluate(d);

        // AI Select / Ask Bixby only when SDK >= 35 and required versions are installed
        FeatureStatus aiSel = ev.get(CAT_AI_SELECT);
        out.put(Config.K_PRESET_PREFIX + "aiselect", Boolean.valueOf(aiSel != null && aiSel.available));

        // Writing / Transcript / Bixby AI only when their apps exist
        boolean writingInstalled = d.honeyboardVer != null || d.intelliVoiceVer != null || d.scsVer != null;
        boolean transcriptInstalled = d.voiceNoteVer != null;
        boolean bixbyInstalled = d.bixbyVer != null || d.bixbyWakeupVer != null;
        boolean aiAssistReady = sdkOk && (writingInstalled || transcriptInstalled || bixbyInstalled);
        out.put(Config.K_AI_ASSIST_SUITE, Boolean.valueOf(aiAssistReady));
        out.put(Config.K_PRESET_PREFIX + "writing_assist", Boolean.valueOf(sdkOk && writingInstalled));
        out.put(Config.K_PRESET_PREFIX + "transcript_assist", Boolean.valueOf(sdkOk && transcriptInstalled));
        out.put(Config.K_PRESET_PREFIX + "bixby", Boolean.valueOf(sdkOk && bixbyInstalled));

        // Photo Assist / Object Eraser / Live Effect
        boolean photoReady = sdkOk && (d.photoEditorVer != null || d.visualCloudCoreVer != null || d.sketchbookVer != null || d.liveEffectVer != null);
        out.put(Config.K_OBJECT_ERASER, Boolean.valueOf(photoReady));
        out.put(Config.K_PRESET_PREFIX + "photoeditor", Boolean.valueOf(photoReady));
        out.put(Config.K_PRESET_PREFIX + "samsungapps", Boolean.valueOf(photoReady));

        // Health Assist only when Samsung Health is installed
        boolean healthReady = sdkOk && d.shealthVer != null;
        out.put(Config.K_HEALTH_ASSIST, Boolean.valueOf(healthReady));
        out.put(Config.K_PRESET_PREFIX + "health_assist", Boolean.valueOf(healthReady));

        // Now Brief / Now Nudge / Personal Agent Core / My Collection / Wallpaper Weather AI
        boolean nowReady = sdkOk && (d.smartSuggestionsVer != null || d.pacVer != null || d.memoryVer != null || d.dressroomVer != null || d.spriteWallpaperVer != null);
        out.put(Config.K_NOW_SUITE, Boolean.valueOf(nowReady));
        out.put(Config.K_PRESET_PREFIX + "now_suite", Boolean.valueOf(nowReady));

        // Smart View when Smart Mirroring + Wi-Fi Direct hardware are present
        boolean smartViewReady = sdkOk && d.smartMirroringVer != null && d.wifiDirectSupported;
        out.put(Config.K_SMART_VIEW, Boolean.valueOf(smartViewReady));
        out.put(Config.K_PRESET_PREFIX + "smart_view", Boolean.valueOf(smartViewReady));

        // Safe baseline presets
        out.put(Config.K_PRESET_PREFIX + "test", Boolean.valueOf(sdkOk));
        out.put(Config.K_PRESET_PREFIX + "camera", Boolean.valueOf(sdkOk));
        out.put(Config.K_PRESET_PREFIX + "goodlock", Boolean.FALSE);
        out.put(Config.K_PRESET_PREFIX + "galaxy_ai_more", Boolean.FALSE);

        if (isSepLiteCategory(d.sepCategory)) {
            out.put(Config.K_FF_SEP_BASIC_BOOST, Boolean.TRUE);
        }
        if (d.floatingXmlExists && Config.needsEdgePanelBoost(d.edgeConfig)) {
            out.put(Config.K_FF_EDGE_PANEL_BOOST, Boolean.TRUE);
            out.put(Config.K_EDGE_PANEL, Boolean.valueOf(sdkOk));
            out.put(Config.K_PRESET_PREFIX + "edge_panel", Boolean.valueOf(sdkOk));
        }

        return out;
    }

    /**
     * Pure-Java plain-English summary of what works on the given phone, covering
     * genuine One UI 9.5 / Android 17, One UI 9.0, Port ROM mismatches, and older One UI (SDK 30-36).
     */
    static DeviceSummary summarizeForDevice(DeviceSnapshot d) {
        if (d == null) {
            return new DeviceSummary(
                    "Device info unavailable",
                    "Could not read Android or One UI details for this phone yet.",
                    0, 0, false, "Unknown");
        }
        Map<String, FeatureStatus> ev = evaluate(d);
        int avail = 0;
        int unavail = 0;
        for (FeatureStatus st : ev.values()) {
            if (st != null && st.available) avail++;
            else unavail++;
        }

        boolean portRom = d.isPortRomMismatch();
        int expectedMajor = expectedAndroidMajorForSdk(d.sdkInt);
        String rel = (d.androidRelease != null && !d.androidRelease.trim().isEmpty())
                ? d.androidRelease.trim()
                : (expectedMajor > 0 ? String.valueOf(expectedMajor) : "?");
        String oneUiPretty = d.realOneUiInt > 0 ? Config.pretty(d.realOneUiInt) : null;

        String androidLabel;
        if (portRom) {
            androidLabel = "Android " + (expectedMajor > 0 ? expectedMajor : "?")
                    + " base (SDK " + d.sdkInt + ", reports Android " + rel + ")";
        } else {
            androidLabel = "Android " + rel + " (SDK " + d.sdkInt + ")"
                    + (oneUiPretty != null ? " \u00b7 One UI " + oneUiPretty : "");
        }

        if (portRom) {
            String headline = "Port ROM detected (Android "
                    + (expectedMajor > 0 ? expectedMajor : "?") + " base)";
            String detail = "Your ROM reports Android " + rel
                    + (oneUiPretty != null ? " / One UI " + oneUiPretty : "")
                    + ", but the real Android API level is SDK " + d.sdkInt
                    + (d.systemUiTargetSdk > 0 ? " (System UI targetSdk " + d.systemUiTargetSdk + ")" : "")
                    + ". Core Galaxy AI flags, AI-safe mode, and the Live AI XML Patcher work cleanly. "
                    + "Android 17-only features like Samsung Headline stay dimmed to prevent System UI crashes.";
            return new DeviceSummary(headline, detail, avail, unavail, true, androidLabel);
        }

        if (d.isOneUi95OrNewer() && (d.realOneUiInt <= 0 || d.realOneUiInt >= 90500)) {
            String headline = "One UI 9.5 / Android 17: full unlock support";
            String detail = "Your phone runs genuine One UI 9.5 (Android 17). All core unlocks work here, "
                    + "including One UI 10 & AI 20271, Ask Bixby, Samsung Headline, Writing/Transcript/Photo/Health/Now Assist, "
                    + "Live AI XML Patcher, Torch Fix, and Gemma 4. " + avail + " feature groups are ready.";
            return new DeviceSummary(headline, detail, avail, unavail, false, androidLabel);
        }

        if (d.realOneUiInt >= 90000 || d.sdkInt >= 36) {
            String osPart = d.sdkInt >= 37 ? "One UI 9.0 on Android 17" : "One UI 9.0 on Android 16";
            String headline = osPart + ": Galaxy AI unlocks ready";
            String detail = "Core AI 20271 spoofing, Live AI XML Patcher, Writing/Transcript/Photo/Health/Now Assist "
                    + "(AI-safe mode), Torch Fix, and Gemma 4 work cleanly. Ask Bixby needs Capture 6.3.50+ and "
                    + "Bixby 5.0.10.86+. Samsung Headline stays dimmed because it requires One UI 9.5 System UI.";
            return new DeviceSummary(headline, detail, avail, unavail, false, androidLabel);
        }

        if (d.sdkInt >= 35) {
            String headline = "Android 15 (SDK " + d.sdkInt + "): Galaxy AI unlocks ready";
            String detail = "Core AI 20271 spoofing, AI-safe mode, Live AI XML Patcher, Torch Fix, and Gemma 4 "
                    + "work cleanly. Ask Bixby works when Samsung Capture 6.3.50+ and Bixby 5.0.10.86+ are installed. "
                    + "Samsung Headline requires One UI 9.5 (Android 17).";
            return new DeviceSummary(headline, detail, avail, unavail, false, androidLabel);
        }

        if (d.sdkInt >= 30) {
            String headline = "Android " + expectedMajor + " (SDK " + d.sdkInt + "): AI-safe mode ready";
            String detail = "Core AI 20271 spoofing, early-One-UI AI-safe mode (skips One UI/SEP spoofing inside "
                    + "Keyboard, Voice Recorder, Photo Editor, and Bixby), Live AI XML Patcher, Torch Fix, and "
                    + "local Smart Replies work cleanly. Ask Bixby (Android 15+) and Headline (One UI 9.5) stay dimmed.";
            return new DeviceSummary(headline, detail, avail, unavail, false, androidLabel);
        }

        return new DeviceSummary(
                "Android version below minimum (SDK " + d.sdkInt + ")",
                "OneUi Pro requires Android 11 (SDK 30) or newer.",
                avail, unavail, false, androidLabel);
    }

    /** True when One UI 9.5 Photo Editor (4.0.x+) is installed on One UI 9.0 or earlier (< 90500). */
    static boolean isOneUi95PhotoEditorOnOlderOneUi(DeviceSnapshot d) {
        return d != null && d.photoEditorVer != null && !d.photoEditorVer.trim().isEmpty()
                && compareDottedVersion(d.photoEditorVer, "4.0") >= 0
                && d.realOneUiInt > 0 && d.realOneUiInt < 90500;
    }

    /**
     * Pure-Java companion APK compatibility matrix tailored to d.sdkInt.
     * Covers the 14 verified Samsung companion APKs used by Galaxy AI features.
     */
    static List<CompanionRequirement> companionRequirements(DeviceSnapshot d) {
        return companionRequirements(d, null);
    }

    static List<CompanionRequirement> companionRequirements(DeviceSnapshot d, String betaVersion) {
        int sdk = d != null ? d.sdkInt : 0;
        boolean sdk37 = sdk >= 37;
        boolean oneUi95 = sdk37 && (d == null || d.realOneUiInt <= 0 || d.realOneUiInt >= 90500);
        List<CompanionRequirement> list = new ArrayList<>();

        addCompanion(list, "AI Select & Ask Bixby", "com.samsung.android.app.smartcapture",
                "6.3.50", d != null ? d.smartCaptureVer : null, 35, sdk,
                sdk37 ? "Supports Ask Bixby and My Collections on One UI 9.5."
                        : (sdk >= 35
                        ? "Meets minSdk 35 for Ask Bixby; S26U 6.3.50 can crash Screen Recorder on One UI 9.0 or older."
                        : "Requires Android 15 (SDK 35) or newer."));

        addCompanion(list, "Bixby Agent", "com.samsung.android.bixby.agent",
                "5.0.10.86", d != null ? d.bixbyVer : null, 34, sdk,
                "Needed for Ask Bixby and AI Agent flags. Complete Bixby onboarding once; A-series without stock Bixby needs /system/priv-app mount.");

        addCompanion(list, "Bixby Voice Wakeup", "com.samsung.android.bixby.wakeup",
                "2.3+", d != null ? d.bixbyWakeupVer : null, 30, sdk,
                "Companion service for Bixby voice wake and long-key triggers.");

        addCompanion(list, "Samsung Keyboard (Writing Assist)", "com.samsung.android.honeyboard",
                sdk37 ? "5.9.50.10" : "5.9.11.38+", d != null ? d.honeyboardVer : null, 30, sdk,
                sdk37 ? "Android 17 / One UI 9.5 keyboard build for Writing Assist (AI-safe mode)."
                        : "Use 5.9.11.38+ on Android 15-16 or your ROM's stock Samsung Keyboard on older One UI (AI-safe mode).");

        addCompanion(list, "Samsung Voice Recorder (Transcript)", "com.sec.android.app.voicenote",
                "21.5.96.15+", d != null ? d.voiceNoteVer : null, 35, sdk,
                "Provides Transcript Assist, C2PA, and scheduled recording flags (AI-safe mode; yields to Galaxy Labs if active).");

        addCompanion(list, "Samsung Core Services (SCS)", "com.samsung.android.scs",
                "4.x+", d != null ? d.scsVer : null, 30, sdk,
                "Core system AI backend needed by Writing Assist and Transcript Assist.");

        addCompanion(list, "IntelliVoice Service", "com.samsung.android.intellivoiceservice",
                "1.3.10.25+", d != null ? d.intelliVoiceVer : null, 30, sdk,
                "Speech and language engine for Writing Assist and Transcript Assist.");

        addCompanion(list, "Samsung Photo Editor (Photo Assist)", "com.sec.android.mimage.photoretouching",
                oneUi95 ? "4.0.12.0" : (sdk37 ? "3.9.x (stock One UI 9.0)" : "3.6.23.22+"),
                d != null ? d.photoEditorVer : null, 30, sdk,
                oneUi95 ? "Android 17 / One UI 9.5 Photo Editor for Object Eraser, Generative Edit, and Recompose."
                        : (sdk37
                        ? "Keep your ROM's stock One UI 9.0 Photo Editor (3.9.x). Sideloading One UI 9.5 Photo Editor 4.0.x on One UI 9.0 shows 'This image isn't supported' due to missing One UI 9.5 native libraries."
                        : "Use 3.6.23.22+ on Android 15-16 or your stock Photo Editor on older One UI (AI-safe mode)."));

        addCompanion(list, "Visual Cloud Core (Photo Assist)", "com.samsung.android.visual.cloudcore",
                sdk37 ? "3.0.02.16" : "2.1.09.19+", d != null ? d.visualCloudCoreVer : null, 30, sdk,
                "Refreshes Photo Assist options in Settings > Galaxy AI without hooking Android Settings.");

        addCompanion(list, "Samsung Health (Health Assist)", "com.sec.android.app.shealth",
                "7.2.0.061+", d != null ? d.shealthVer : null, 29, sdk,
                "Receives Health Assist, AI_BRIEF_FOR_UT, and C2PA Galaxy AI flags in AI-safe mode.");

        addCompanion(list, "Smart Suggestions (Now Brief & Nudge)", "com.samsung.android.smartsuggestions",
                "7.4.02.9+", d != null ? d.smartSuggestionsVer : null, 34, sdk,
                "Powers Now Brief, Now Nudge, and semantic search; 7.4.02.9+ unlocks One UI 9.5 AI 20271 cards (AI-safe mode).");

        addCompanion(list, "Personal Agent Core (PAC)", "com.samsung.android.pac",
                "1.0.00.75+", d != null ? d.pacVer : null, 36, sdk,
                sdk >= 36 ? "Personal Agent runtime gating AI 20271 features alongside Personal Data Intelligence (AI-safe mode)."
                        : "Personal Agent Core 1.0.00.75+ requires Android 16 (SDK 36) or newer.");

        addCompanion(list, "My Collection", "com.samsung.android.app.memory",
                "1.0.00.60+", d != null ? d.memoryVer : null, 37, sdk,
                sdk37 ? "AI Select and Personal Data Intelligence visual collection app for One UI 9.5 (AI-safe mode)."
                        : "My Collection 1.0.00.60+ requires Android 17 (SDK 37).");

        addCompanion(list, "Samsung AI Core", "com.samsung.android.aicore",
                "2.1.09.57+", d != null ? d.aiCoreVer : null, 37, sdk,
                sdk37 ? "On-device Galaxy AI foundation runtime for Android 17 (SDK 37)."
                        : "S26U AI Core 2.1.09.57+ requires Android 17 (SDK 37); keep your ROM's stock AI Core on Android 16 or earlier.");

        addCompanion(list, "Live Effect Service", "com.samsung.android.liveeffectservice",
                "1.x+", d != null ? d.liveEffectVer : null, 30, sdk,
                "Powers 3D Photo Live Effect chips and bokeh effects in Samsung Gallery (AI-safe mode).");

        addCompanion(list, "Live Wallpaper (Weather AI)", "com.samsung.android.wallpaper.live",
                "1.x+", d != null ? d.spriteWallpaperVer : null, 30, sdk,
                "Provides SpriteWallpaper generative Weather AI lock-screen and home wallpaper effects.");

        addCompanion(list, "Smart Mirroring (Smart View)", "com.samsung.android.smartmirroring",
                "8.x+", d != null ? d.smartMirroringVer : null, 30, sdk,
                "Smart View screen casting, App Cast, and D2D continuity service (AI-safe mode; requires Wi-Fi Direct).");

        addCompanion(list, "Samsung Internet (Browsing Assist)", "com.sec.android.app.sbrowser",
                "31.0.2.58+", d != null ? d.sbrowserVer : null, 30, sdk,
                "Browsing Assist, AI_BRIEF_FOR_UT, Image Translation Overlay, and sep_basic in AI-safe mode.");

        if (betaVersion != null) {
            addCompanion(list, "Samsung Internet Beta", Config.BROWSER_BETA, "31.0.1.8+", betaVersion, 30, sdk,
                    "Optional browser. Select Beta separately in Vector for Browsing Assist or the developer menu.");
        }
        addCompanion(list, "Samsung Calendar", "com.samsung.android.calendar",
                "12.8.05.36+", d != null ? d.calendarVer : null, 35, sdk,
                "Runs in AI-safe mode with yield-safe cal_sync6 projection compat on ROMs missing cal_sync6.");

        addCompanion(list, "Samsung Contacts", "com.samsung.android.app.contacts",
                "16.4.50.3+", d != null ? d.contactsVer : null, 35, sdk,
                "Contacts AI-safe flags (AI_VERSION, BIXBY, PDC, LLM 0.81, sep_basic).");

        addCompanion(list, "Expert RAW", "com.samsung.android.app.galaxyraw",
                "Galaxy Store for your model", d != null ? d.galaxyRawVer : null, 37, sdk,
                "Expert RAW needs a camera profile for your phone. A higher version from another Galaxy family can fail to open.");

        addCompanion(list, "Galaxy Enhance-X", "com.samsung.android.imageenhancer",
                "17.5.00.21+", d != null ? d.imageEnhancerVer : null, 37, sdk,
                "Skips model/version spoofs for NPU safety; provides Photo Assist, C2PA, and Video Clipping flags.");

        addCompanion(list, "Galaxy Fit4 Plugin", "com.samsung.wearable.fit4plugin",
                "2.2.18.26121051+", d != null ? d.fit4PluginVer : null, 33, sdk,
                "Wearable plugin protected by AI-safe version spoof guard.");

        addCompanion(list, "Galaxy Buds Manager", "com.samsung.accessory.budsunitemgr",
                "9.5.00.2704+", d != null ? d.budsUniteMgrVer : null, 31, sdk,
                "AI-safe companion receiving AI_VERSION, COMMON_SUPPORT_AI_AGENT, and COMMON_SUPPORT_BIXBY.");

        addCompanion(list, "Galaxy Premium", "com.samsung.android.galaxypremium",
                "1.0.00.46+", d != null ? d.galaxyPremiumVer : null, 33, sdk,
                "AI-safe version spoof protection only; subscription and billing checks are never altered.");

        addCompanion(list, "Signature Live Wallpapers (Optional)",
                "com.samsung.android.wallpaper.content.signature.infinity1",
                "on4.1010+ / on34.1004+",
                summarizeSignatureWallpaperPacks(d != null ? d.signatureWallpaperPacks : null),
                36, sdk,
                "Optional SM-S958B signature.infinity1..5 & dex_image1..5 packs; any subset is supported and yields cleanly to Galaxy Labs.");

        return list;
    }

    static String summarizeSignatureWallpaperPacks(List<String> installedPacks) {
        if (installedPacks == null || installedPacks.isEmpty()) return null;
        List<String> labels = new ArrayList<>();
        for (String p : installedPacks) {
            if (p == null || p.trim().isEmpty()) continue;
            int colon = p.indexOf(':');
            String pkgOnly = colon >= 0 ? p.substring(0, colon) : p;
            int dot = pkgOnly.lastIndexOf('.');
            String shortName = (dot >= 0 && dot + 1 < pkgOnly.length())
                    ? pkgOnly.substring(dot + 1) : pkgOnly;
            labels.add(shortName);
        }
        if (labels.isEmpty()) return null;
        return labels.size() + "/10 installed (" + String.join(", ", labels) + ")";
    }

    private static void addCompanion(List<CompanionRequirement> out, String featureName,
                                     String pkg, String recVer, String installedVer,
                                     int minSdk, int deviceSdk, String note) {
        boolean installed = installedVer != null && !installedVer.trim().isEmpty();
        boolean compat = deviceSdk >= minSdk;
        out.add(new CompanionRequirement(featureName, pkg, recVer, installed ? installedVer.trim() : null,
                minSdk, compat, installed, note));
    }

    /**
     * Builds an installed-aware LSPosed / Vector scope checklist using plain PackageManager queries (zero su).
     */
    static List<ScopeEntry> buildScopeChecklist(Context ctx, SharedPreferences prefs) {
        Set<String> enabledPresets = new HashSet<>();
        for (Map.Entry<String, Boolean> e : Config.PRESET_DEFAULTS.entrySet()) {
            boolean def = Boolean.TRUE.equals(e.getValue());
            boolean on = prefs != null
                    ? prefs.getBoolean(Config.K_PRESET_PREFIX + e.getKey(), def)
                    : def;
            if (on) enabledPresets.add(e.getKey());
        }
        boolean aiSuite = prefs != null
                ? prefs.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE)
                : Config.D_AI_ASSIST_SUITE;
        boolean photoAssist = prefs != null
                ? prefs.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER)
                : Config.D_OBJECT_ERASER;
        boolean healthAssist = prefs != null
                ? prefs.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST)
                : Config.D_HEALTH_ASSIST;
        boolean nowSuite = prefs != null
                ? prefs.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE)
                : Config.D_NOW_SUITE;
        boolean moreAi = enabledPresets.contains("galaxy_ai_more");
        boolean headline = prefs != null
                ? prefs.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE)
                : Config.D_SYSUI_HEADLINE;
        boolean liveEffectGs = prefs != null
                ? prefs.getBoolean(Config.K_LIVE_EFFECT_GS, Config.D_LIVE_EFFECT_GS)
                : Config.D_LIVE_EFFECT_GS;
        boolean zoomEnhancer = prefs != null
                ? prefs.getBoolean(Config.K_GALLERY_ZOOM_ENHANCER, Config.D_GALLERY_ZOOM_ENHANCER)
                : Config.D_GALLERY_ZOOM_ENHANCER;
        boolean smartView = prefs != null
                ? prefs.getBoolean(Config.K_SMART_VIEW, Config.D_SMART_VIEW)
                : Config.D_SMART_VIEW;
        boolean galleryLiveWallpaper = prefs != null
                ? prefs.getBoolean(Config.K_GALLERY_LIVE_WALLPAPER, Config.D_GALLERY_LIVE_WALLPAPER)
                : Config.D_GALLERY_LIVE_WALLPAPER;
        boolean edgePanel = prefs != null
                ? prefs.getBoolean(Config.K_EDGE_PANEL, Config.D_EDGE_PANEL)
                : Config.D_EDGE_PANEL;
        boolean developerMenu = prefs != null && prefs.getBoolean(Config.K_BROWSER_DEV_MENU, false);
        return collectScope(pkg -> pkgVersion(ctx, pkg) != null, enabledPresets, aiSuite, photoAssist,
                healthAssist, nowSuite, moreAi, headline, liveEffectGs, zoomEnhancer, smartView,
                galleryLiveWallpaper, edgePanel, developerMenu);
    }

    static List<ScopeEntry> buildScopeChecklist(
            Set<String> installedPackages,
            Set<String> enabledPresets,
            boolean aiSuite,
            boolean photoAssist,
            boolean healthAssist,
            boolean nowSuite,
            boolean moreAi,
            boolean headline) {
        return buildScopeChecklist(installedPackages, enabledPresets, aiSuite, photoAssist,
                healthAssist, nowSuite, moreAi, headline, false, false, false, false, false);
    }

    static List<ScopeEntry> buildScopeChecklist(
            Set<String> installedPackages,
            Set<String> enabledPresets,
            boolean aiSuite,
            boolean photoAssist,
            boolean healthAssist,
            boolean nowSuite,
            boolean moreAi,
            boolean headline,
            boolean liveEffectGs,
            boolean zoomEnhancer,
            boolean smartView) {
        return buildScopeChecklist(installedPackages, enabledPresets, aiSuite, photoAssist,
                healthAssist, nowSuite, moreAi, headline, liveEffectGs, zoomEnhancer, smartView, false, false);
    }

    static List<ScopeEntry> buildScopeChecklist(
            Set<String> installedPackages,
            Set<String> enabledPresets,
            boolean aiSuite,
            boolean photoAssist,
            boolean healthAssist,
            boolean nowSuite,
            boolean moreAi,
            boolean headline,
            boolean liveEffectGs,
            boolean zoomEnhancer,
            boolean smartView,
            boolean galleryLiveWallpaper) {
        return buildScopeChecklist(installedPackages, enabledPresets, aiSuite, photoAssist,
                healthAssist, nowSuite, moreAi, headline, liveEffectGs, zoomEnhancer, smartView,
                galleryLiveWallpaper, false);
    }

    /**
     * Pure-Java scope checklist builder mapping active features and safe presets to exact packages
     * the user should tick in LSPosed or Vector. Installed apps appear first; risky/blocked apps are never recommended.
     */
    static List<ScopeEntry> buildScopeChecklist(
            Set<String> installedPackages,
            Set<String> enabledPresets,
            boolean aiSuite,
            boolean photoAssist,
            boolean healthAssist,
            boolean nowSuite,
            boolean moreAi,
            boolean headline,
            boolean liveEffectGs,
            boolean zoomEnhancer,
            boolean smartView,
            boolean galleryLiveWallpaper,
            boolean edgePanel) {
        return collectScope(pkg -> installedPackages != null && installedPackages.contains(pkg),
                enabledPresets, aiSuite, photoAssist, healthAssist, nowSuite, moreAi, headline,
                liveEffectGs, zoomEnhancer, smartView, galleryLiveWallpaper, edgePanel, false);
    }

    // The native setting works before module setup. Reject older firmware and mismatched ports.
    static boolean supportsNativeHeadline(DeviceSnapshot device) {
        return device != null && device.isOneUi95OrNewer() && !device.isPortRomMismatch()
                && (device.realOneUiInt <= 0 || device.realOneUiInt >= 90500);
    }

    // Query only the selected targets. A separate list previously missed Edge panels.
    private static List<ScopeEntry> collectScope(java.util.function.Predicate<String> available,
            Set<String> enabledPresets, boolean aiSuite, boolean photoAssist, boolean healthAssist,
            boolean nowSuite, boolean moreAi, boolean headline, boolean liveEffectGs,
            boolean zoomEnhancer, boolean smartView, boolean galleryLiveWallpaper, boolean edgePanel,
            boolean developerMenu) {
        Map<String, String[]> collected = new LinkedHashMap<>();

        addScope(collected, "OneUi Pro (self-check)", Config.PKG,
                "Shows Active status and powers Built-in Spoof Check");

        boolean wantNow = nowSuite || hasPreset(enabledPresets, "now_suite");
        if (headline || wantNow) {
            String r = (headline && wantNow)
                    ? "Optional Headline override and Now Brief notifications"
                    : (headline ? "Optional Vector override for Galaxy Headline" : "Now Brief notification flags");
            addScope(collected, "System UI", "com.android.systemui", r);
        }

        if (hasPreset(enabledPresets, "aiselect")) {
            addScope(collected, "Samsung Capture (AI Select)", "com.samsung.android.app.smartcapture",
                    "AI Select, Ask Bixby & My Collection");
        }

        boolean wantWriting = aiSuite || hasPreset(enabledPresets, "writing_assist");
        boolean wantTranscript = aiSuite || hasPreset(enabledPresets, "transcript_assist");
        boolean wantBixby = aiSuite || hasPreset(enabledPresets, "bixby") || hasPreset(enabledPresets, "aiselect");

        if (wantWriting) {
            addScope(collected, "Samsung Keyboard", "com.samsung.android.honeyboard",
                    "Writing Assist (AI-safe mode)");
            addScope(collected, "IntelliVoice Service", "com.samsung.android.intellivoiceservice",
                    "Writing & Transcript Assist engine (AI-safe mode)");
            addScope(collected, "Samsung Core Services", "com.samsung.android.scs",
                    "Writing & Transcript Assist backend (AI-safe mode)");
        }
        if (wantTranscript) {
            addScope(collected, "Samsung Voice Recorder", "com.sec.android.app.voicenote",
                    "Transcript Assist (AI-safe mode)");
        }
        if (wantBixby) {
            addScope(collected, "Bixby Agent", "com.samsung.android.bixby.agent",
                    "Ask Bixby & AI Agent flags (AI-safe mode)");
            addScope(collected, "Bixby Voice Wakeup", "com.samsung.android.bixby.wakeup",
                    "Bixby voice wake & long-key flags (AI-safe mode)");
        }

        boolean wantPhoto = photoAssist || liveEffectGs || zoomEnhancer || hasPreset(enabledPresets, "photoeditor");
        if (wantPhoto) {
            addScope(collected, "Samsung Gallery", "com.sec.android.gallery3d",
                    "Remaster, Live Effect, Best Face & Zoom Enhancer");
            addScope(collected, "Samsung Photo Editor", "com.sec.android.mimage.photoretouching",
                    "Object Eraser, Shadow/Reflection Eraser & Sketch to Image");
            addScope(collected, "Visual Cloud Core", "com.samsung.android.visual.cloudcore",
                    "Refreshes Photo Assist in Settings > Galaxy AI");
            addScope(collected, "Samsung AI Core", "com.samsung.android.aicore",
                    "On-device Photo Assist runtime (AI-safe mode)");
            addScope(collected, "Photo Remaster Service", "com.samsung.android.photoremasterservice",
                    "Photo Remaster & AI image cleanup");
            addScope(collected, "Creative Studio (Sketchbook)", "com.samsung.android.app.sketchbook",
                    "Creative Studio & Sketch to Image");
            addScope(collected, "Live Effect Service", "com.samsung.android.liveeffectservice",
                    "3D Photo & Live Effect chips in Gallery (AI-safe mode)");
            addScope(collected, "Galaxy Enhance-X", "com.samsung.android.imageenhancer",
                    "AI upscaling, Live Focus, C2PA & Photo Assist (AI-safe mode)");
        }
        if (galleryLiveWallpaper) {
            addScope(collected, "Samsung Gallery", "com.sec.android.gallery3d",
                    "Gallery Live & Video Wallpapers (yields if Galaxy Labs active)");
            addScope(collected, "Photo Ambient Wallpaper", "com.samsung.android.app.dressroom",
                    "Live Wallpaper style support (yields if Galaxy Labs active)");
            addScope(collected, "Live Wallpaper (Weather AI)", "com.samsung.android.wallpaper.live",
                    "Live Wallpaper surface (AI-safe mode)");
        }

        if (healthAssist || hasPreset(enabledPresets, "health_assist")) {
            addScope(collected, "Samsung Health", "com.sec.android.app.shealth",
                    "Health Assist Galaxy AI flags (AI-safe mode)");
        }

        if (wantNow) {
            addScope(collected, "Samsung Smart Suggestions (PDI)", "com.samsung.android.smartsuggestions",
                    "Now Brief, Now Nudge & Semantic Search (AI-safe mode)");
            addScope(collected, "Personal Agent Core (PAC)", "com.samsung.android.pac",
                    "Personal Agent AI 20271 flags (AI-safe mode)");
            addScope(collected, "My Collection", "com.samsung.android.app.memory",
                    "My Collection, C2PA & Image Translation Overlay flags (AI-safe mode)");
            addScope(collected, "Photo Ambient Wallpaper", "com.samsung.android.app.dressroom",
                    "Time & Weather Ambient Wallpaper (AI-safe mode)");
            addScope(collected, "Live Wallpaper (Weather AI)", "com.samsung.android.wallpaper.live",
                    "SpriteWallpaper generative Weather AI styles (AI-safe mode)");
            addScope(collected, "Customization Service", "com.samsung.android.rubin.app",
                    "Now Brief & Personalized Data Core (AI-safe mode)");
        }

        if (smartView || hasPreset(enabledPresets, "smart_view")) {
            addScope(collected, "Smart Mirroring (Smart View)", "com.samsung.android.smartmirroring",
                    "Smart View Cast, D2D & Continuity (AI-safe mode)");
        }

        if (edgePanel || hasPreset(enabledPresets, "edge_panel")) {
            addScope(collected, "System UI", "com.android.systemui",
                    "Safe Edge panel & Edge Lighting floating-feature flags");
            addScope(collected, "Tasks Edge", "com.samsung.android.app.taskedge",
                    "Edge panel add-on support");
            addScope(collected, "Clipboard Edge", "com.samsung.android.app.clipboardedge",
                    "Edge panel add-on support");
            addScope(collected, "Apps Edge", "com.samsung.android.app.appsedge",
                    "Edge panel add-on support");
            addScope(collected, "Edge Panels", "com.samsung.android.app.cocktailbarservice",
                    "Edge panel service support (older One UI)");
        }

        boolean browserAssist = moreAi || hasPreset(enabledPresets, "galaxy_ai_more");
        if (browserAssist || developerMenu) {
            String reason = developerMenu ? "Internet developer menu" : "Browsing Assist (AI-safe mode)";
            addScope(collected, "Samsung Internet", Config.BROWSER, reason);
            if (available.test(Config.BROWSER_BETA)) {
                addScope(collected, "Samsung Internet Beta", Config.BROWSER_BETA, reason);
            }
        }
        if (browserAssist) {
            addScope(collected, "Samsung Phone / Call UI", "com.samsung.android.app.telephonyui",
                    "Call Assist & Live Translate (AI-safe mode)");
            addScope(collected, "Samsung Call Assist", "com.samsung.android.callassistant",
                    "Call Assist & Live Translate (AI-safe mode)");
            addScope(collected, "Samsung In-Call UI", "com.samsung.android.incallui",
                    "In-call Galaxy AI translation UI (AI-safe mode)");
            addScope(collected, "Samsung Interpreter", "com.samsung.android.app.interpreter",
                    "Interpreter AI flags (AI-safe mode)");
            addScope(collected, "Samsung Video Editor", "com.sec.android.app.vepreload",
                    "Instant Slow-mo & Video AI (AI-safe mode)");
            addScope(collected, "Samsung Video Player", "com.samsung.android.video",
                    "Video AI playback flags (AI-safe mode)");
            addScope(collected, "Audio AI Service", "com.samsung.android.audioaiservice",
                    "Audio Eraser AI flags (AI-safe mode)");
        }

        if (hasPreset(enabledPresets, "test")) {
            addScope(collected, "One UI Version Check", Config.TEST_APP,
                    "Test app preset");
        }
        if (hasPreset(enabledPresets, "camera")) {
            addScope(collected, "Samsung Clock", "com.sec.android.app.clockpackage",
                    "Clock & Weather preset");
            addScope(collected, "Samsung Weather", "com.sec.android.daemonapp",
                    "Clock & Weather preset");
        }
        if (hasPreset(enabledPresets, "goodlock")) {
            addScope(collected, "Good Lock", "com.samsung.android.goodlock", "Good Lock preset");
            addScope(collected, "QuickStar", "com.samsung.android.qstuner", "Good Lock preset");
            addScope(collected, "Home Up", "com.samsung.android.app.homestar", "Good Lock preset");
            addScope(collected, "MultiStar", "com.samsung.android.multistar", "Good Lock preset");
            addScope(collected, "LockStar", "com.samsung.systemui.lockstar", "Good Lock preset");
        }
        if (hasPreset(enabledPresets, "samsungapps")) {
            addScope(collected, "Samsung Tips", "com.samsung.android.app.tips", "Samsung apps preset");
            addScope(collected, "Samsung Notes", "com.samsung.android.app.notes", "Samsung apps preset");
            addScope(collected, "Samsung Members", "com.samsung.android.voc", "Samsung apps preset");
            addScope(collected, "Samsung Gallery", "com.sec.android.gallery3d", "Samsung apps preset");
            addScope(collected, "SoundAlive", "com.sec.android.app.soundalive", "Samsung apps preset");
            addScope(collected, "Samsung Calendar", "com.samsung.android.calendar", "Samsung apps preset (AI-safe + cal_sync6 compat)");
            addScope(collected, "Samsung Contacts", "com.samsung.android.app.contacts", "Samsung apps preset (AI-safe mode)");
            addScope(collected, "Expert RAW", "com.samsung.android.app.galaxyraw", "Samsung apps preset (AI-safe + sensor safe)");
            addScope(collected, "Galaxy Fit4 Plugin", "com.samsung.wearable.fit4plugin", "Samsung apps preset (AI-safe mode)");
            addScope(collected, "Galaxy Premium", "com.samsung.android.galaxypremium", "Samsung apps preset (AI-safe mode)");
            addScope(collected, "Galaxy Buds Manager", "com.samsung.accessory.budsunitemgr", "Samsung apps preset (AI-safe mode)");
        }
        if (hasPreset(enabledPresets, Config.PRESET_GEMINI_AGENT)) {
            addScope(collected, "Google app", Config.PKG_GOOGLE_APP,
                    "Opt-in SM-S958B model spoof only; One UI / SEP version spoof skipped");
        }

        List<ScopeEntry> installedList = new ArrayList<>();
        List<ScopeEntry> missingList = new ArrayList<>();
        for (Map.Entry<String, String[]> e : collected.entrySet()) {
            String pkg = e.getKey();
            String name = e.getValue()[0];
            String reason = e.getValue()[1];
            boolean isInstalled = available.test(pkg);
            ScopeEntry entry = new ScopeEntry(name, pkg, reason, isInstalled, isInstalled);
            if (isInstalled) installedList.add(entry);
            else missingList.add(entry);
        }
        installedList.addAll(missingList);
        return installedList;
    }

    private static boolean hasPreset(Set<String> enabledPresets, String id) {
        return enabledPresets != null && enabledPresets.contains(id);
    }

    private static void addScope(Map<String, String[]> map, String displayName, String pkg, String reason) {
        if (pkg == null || pkg.isEmpty()) return;
        if ("com.sec.android.app.camera".equals(pkg)
                || "com.android.settings".equals(pkg)
                || "com.sec.android.app.samsungapps".equals(pkg)) {
            return;
        }
        String[] prev = map.get(pkg);
        if (prev == null) {
            map.put(pkg, new String[]{displayName, reason});
        } else if (reason != null && !prev[1].contains(reason)) {
            prev[1] = prev[1] + "; " + reason;
        }
    }

    /** Formats a scope checklist into plain text suitable for 1-tap clipboard copy. */
    static String formatScopeChecklistText(List<ScopeEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            return "No scope apps selected yet. Enable at least one feature or preset first.";
        }
        List<ScopeEntry> installed = new ArrayList<>();
        List<ScopeEntry> missing = new ArrayList<>();
        for (ScopeEntry e : entries) {
            if (e == null) continue;
            if (e.installed) installed.add(e);
            else missing.add(e);
        }
        StringBuilder sb = new StringBuilder();
        sb.append("OneUi Pro - LSPosed / Vector Scope Checklist\n");
        if (!installed.isEmpty()) {
            sb.append("\nTick these installed apps (" + installed.size() + "):\n");
            for (ScopeEntry e : installed) {
                sb.append("[x] ").append(e.displayName)
                        .append(" (").append(e.packageName).append(")");
                if (e.reason != null && !e.reason.isEmpty()) {
                    sb.append(" - ").append(e.reason);
                }
                sb.append('\n');
            }
        }
        if (!missing.isEmpty()) {
            sb.append("\nMissing or disabled (" + missing.size() + ", skip):\n");
            for (ScopeEntry e : missing) {
                sb.append("[ ] ").append(e.displayName)
                        .append(" (").append(e.packageName).append(")\n");
            }
        }
        return sb.toString().trim();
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
        String shealth = pkgVersion(ctx, "com.sec.android.app.shealth");
        String scs = pkgVersion(ctx, "com.samsung.android.scs");
        String bixWake = pkgVersion(ctx, "com.samsung.android.bixby.wakeup");
        String sketch = pkgVersion(ctx, "com.samsung.android.app.sketchbook");
        String smartSug = pkgVersion(ctx, "com.samsung.android.smartsuggestions");
        String pac = pkgVersion(ctx, "com.samsung.android.pac");
        String dress = pkgVersion(ctx, "com.samsung.android.app.dressroom");
        String liveEff = pkgVersion(ctx, "com.samsung.android.liveeffectservice");
        String spriteWp = pkgVersion(ctx, "com.samsung.android.wallpaper.live");
        String smartMir = pkgVersion(ctx, "com.samsung.android.smartmirroring");
        String sbrowser = pkgVersion(ctx, "com.sec.android.app.sbrowser");
        String calendar = pkgVersion(ctx, "com.samsung.android.calendar");
        String contacts = pkgVersion(ctx, "com.samsung.android.app.contacts");
        String galaxyRaw = pkgVersion(ctx, "com.samsung.android.app.galaxyraw");
        String imageEnhancer = pkgVersion(ctx, "com.samsung.android.imageenhancer");
        String fit4 = pkgVersion(ctx, "com.samsung.wearable.fit4plugin");
        String premium = pkgVersion(ctx, "com.samsung.android.galaxypremium");
        String buds = pkgVersion(ctx, "com.samsung.accessory.budsunitemgr");
        List<String> sigWp = new ArrayList<>();
        for (String wpPkg : SIGNATURE_WALLPAPER_PACKAGES) {
            String wpVer = pkgVersion(ctx, wpPkg);
            if (wpVer != null) {
                sigWp.add(wpPkg + ":" + wpVer);
            }
        }
        boolean wifiDirect = ctx != null && ctx.getPackageManager() != null
                && ctx.getPackageManager().hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT);
        String galLabs = pkgVersion(ctx, "com.eddie.galaxylabs");
        int sysUiTargetSdk = pkgTargetSdk(ctx, "com.android.systemui");
        String androidRel = Build.VERSION.RELEASE;
        TorchFixHelper.TorchStatus torch = TorchFixHelper.probeReadOnly();
        FloatingFeaturePatchHelper.PatchStatus ff = FloatingFeaturePatchHelper.probeReadOnly();
        String sepCat = readRealFloatingFeatureString(Config.FF_COMMON_SEP_CATEGORY);
        String edgeCfg = readRealFloatingFeatureString(Config.FF_COMMON_CONFIG_EDGE);
        boolean apkIncFs = probeApkIncrementalFs(ctx);
        UnderstanderProbe understander = probeAgentUnderstander(ctx);
        String googleApp = pkgVersion(ctx, Config.PKG_GOOGLE_APP);
        return new DeviceSnapshot(
                Build.VERSION.SDK_INT, realOneUi, realAi,
                cap, bix, mem, memGem, pe,
                torch.xmlExists, torch.flagPresent, torch.bindMounted,
                worldReadable, moduleActive,
                hb, vn, iv, vcc, aic,
                shealth, scs, bixWake, sketch, smartSug, dress,
                galLabs, sysUiTargetSdk, androidRel,
                ff.xmlExists, ff.aiPatched, ff.bindMounted, sepCat, apkIncFs, pac,
                liveEff, spriteWp, smartMir, wifiDirect, edgeCfg,
                sbrowser, calendar, contacts, galaxyRaw, imageEnhancer,
                fit4, premium, buds, sigWp,
                readSdkIntFull(), understander.version, understander.path, understander.stub,
                googleApp, probePersonalContext(ctx));
    }

    static final class UnderstanderProbe {
        final String version;
        final String path;
        final boolean stub;

        UnderstanderProbe(String version, String path, boolean stub) {
            this.version = version;
            this.path = path;
            this.stub = stub;
        }
    }

    /** Read-only PackageManager probe. Never invokes su. */
    static UnderstanderProbe probeAgentUnderstander(Context ctx) {
        if (ctx == null) return new UnderstanderProbe(null, null, false);
        try {
            PackageManager pm = ctx.getPackageManager();
            PackageInfo pi = pm.getPackageInfo(Config.PKG_AGENT_UNDERSTANDER, PackageManager.GET_META_DATA);
            if (pi == null || pi.applicationInfo == null || !pi.applicationInfo.enabled) {
                return new UnderstanderProbe(null, null, false);
            }
            String ver = pi.versionName != null ? pi.versionName : String.valueOf(pi.getLongVersionCode());
            String path = pi.applicationInfo.sourceDir;
            boolean stubMeta = false;
            if (pi.applicationInfo.metaData != null
                    && pi.applicationInfo.metaData.containsKey(Config.META_AGENT_UNDERSTANDER_STUB)) {
                Object raw = pi.applicationInfo.metaData.get(Config.META_AGENT_UNDERSTANDER_STUB);
                stubMeta = Boolean.TRUE.equals(raw) || "true".equalsIgnoreCase(String.valueOf(raw));
            }
            return new UnderstanderProbe(ver, path, isAgentUnderstanderStub(ver, stubMeta));
        } catch (PackageManager.NameNotFoundException e) {
            return new UnderstanderProbe(null, null, false);
        } catch (Throwable t) {
            return new UnderstanderProbe(null, null, false);
        }
    }

    static int readSdkIntFull() {
        if (Build.VERSION.SDK_INT >= 36) {
            try {
                int full = Build.VERSION.SDK_INT_FULL;
                if (full > 0) return full;
            } catch (Throwable ignored) {}
        }
        String prop = readProp("ro.build.version.sdk_full");
        if (prop != null && !prop.trim().isEmpty()) {
            try {
                String t = prop.trim();
                if (t.contains(".")) {
                    String[] parts = t.split("\\.");
                    int major = Integer.parseInt(parts[0]);
                    int minor = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
                    return major * 100000 + minor;
                }
                return Integer.parseInt(t);
            } catch (NumberFormatException ignored) {}
        }
        return Build.VERSION.SDK_INT > 0 ? Build.VERSION.SDK_INT * 100000 : 0;
    }

    /** Read-only Personal Context presence check. Never invokes su. */
    static boolean probePersonalContext(Context ctx) {
        try {
            Class.forName("android.service.personalcontext.understander.ContextUnderstanderService");
            return true;
        } catch (Throwable ignored) {}
        try {
            Class.forName("android.app.personalcontext.PersonalContextManager");
            return true;
        } catch (Throwable ignored) {}
        if (ctx == null) return false;
        try {
            android.content.Intent i = new android.content.Intent("android.settings.PERSONAL_CONTEXT_SETTINGS");
            return i.resolveActivity(ctx.getPackageManager()) != null;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Pure-Java parser for Linux /proc/self/mountinfo that detects whether apkPath sits on
     * an Android ADB incremental-fs (IncFS) mount. Handles optional tags before " - " and
     * standard octal mountinfo escapes (\040, \011, \012, \134). Returns false on null, empty,
     * malformed input, non-IncFS filesystems (e.g. f2fs), or IncFS mounts for other packages.
     */
    static boolean isIncrementalFsMount(String apkPath, String procMountInfo) {
        if (apkPath == null || procMountInfo == null) return false;
        String cleanApk = trimTrailingSlashes(apkPath.trim());
        if (cleanApk.isEmpty() || cleanApk.charAt(0) != '/') return false;
        if (procMountInfo.isEmpty()) return false;

        int bestLen = -1;
        String bestFsType = null;
        String[] lines = procMountInfo.split("\\r?\\n");
        for (String line : lines) {
            if (line == null) continue;
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            String[] parts = trimmed.split("\\s+");
            int sep = -1;
            for (int i = 5; i < parts.length; i++) {
                if ("-".equals(parts[i])) {
                    sep = i;
                    break;
                }
            }
            if (sep < 5 || sep + 1 >= parts.length) continue;
            String mountPoint = trimTrailingSlashes(unescapeMountPath(parts[4]));
            if (mountPoint.isEmpty() || mountPoint.charAt(0) != '/') continue;
            boolean matches = "/".equals(mountPoint)
                    ? cleanApk.startsWith("/")
                    : (cleanApk.equals(mountPoint) || cleanApk.startsWith(mountPoint + "/"));
            if (!matches) continue;
            int len = mountPoint.length();
            if (len >= bestLen) {
                bestLen = len;
                bestFsType = parts[sep + 1];
            }
        }
        return "incremental-fs".equals(bestFsType);
    }

    /**
     * Checks whether this app's own APK resides on an incremental-fs mount by reading
     * ApplicationInfo.sourceDir and /proc/self/mountinfo via plain FileInputStream
     * (zero su, zero extra permissions). Returns false on any error.
     */
    static boolean probeApkIncrementalFs(Context ctx) {
        if (ctx == null) return false;
        try {
            ApplicationInfo ai = ctx.getApplicationInfo();
            String sourceDir = ai != null ? ai.sourceDir : null;
            if (sourceDir == null || sourceDir.trim().isEmpty()) return false;
            String mountInfo = readProcFileBounded("/proc/self/mountinfo", 1024 * 1024);
            if (mountInfo == null || mountInfo.isEmpty()) return false;
            return isIncrementalFsMount(sourceDir, mountInfo);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String readProcFileBounded(String path, int maxBytes) {
        try (FileInputStream fis = new FileInputStream(path)) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream(8192);
            byte[] buf = new byte[4096];
            int total = 0;
            int r;
            while ((r = fis.read(buf)) > 0) {
                int take = Math.min(r, maxBytes - total);
                if (take > 0) {
                    bos.write(buf, 0, take);
                    total += take;
                }
                if (total >= maxBytes) break;
            }
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String trimTrailingSlashes(String path) {
        if (path == null) return "";
        int end = path.length();
        while (end > 1 && path.charAt(end - 1) == '/') {
            end--;
        }
        return end == path.length() ? path : path.substring(0, end);
    }

    private static String unescapeMountPath(String raw) {
        if (raw == null || raw.indexOf('\\') < 0) return raw;
        StringBuilder sb = new StringBuilder(raw.length());
        int n = raw.length();
        for (int i = 0; i < n; i++) {
            char c = raw.charAt(i);
            if (c == '\\' && i + 3 < n) {
                char c1 = raw.charAt(i + 1);
                char c2 = raw.charAt(i + 2);
                char c3 = raw.charAt(i + 3);
                if (c1 == '0' && c2 == '4' && c3 == '0') {
                    sb.append(' ');
                    i += 3;
                    continue;
                }
                if (c1 == '0' && c2 == '1' && c3 == '1') {
                    sb.append('\t');
                    i += 3;
                    continue;
                }
                if (c1 == '0' && c2 == '1' && c3 == '2') {
                    sb.append('\n');
                    i += 3;
                    continue;
                }
                if (c1 == '1' && c2 == '3' && c3 == '4') {
                    sb.append('\\');
                    i += 3;
                    continue;
                }
            }
            sb.append(c);
        }
        return sb.toString();
    }

    static boolean belowRecommendation(String version, String guide) {
        // Some rows summarize a group of wallpaper packs, without a single version.
        return version != null && guide != null && version.matches("[0-9].*")
                && guide.matches("[0-9].*") && compareDottedVersion(version, guide) < 0;
    }

    static boolean isPackageDisabled(Context ctx, String pkg) {
        try {
            return !ctx.getPackageManager().getApplicationInfo(pkg, 0).enabled;
        } catch (PackageManager.NameNotFoundException | SecurityException e) {
            return false;
        }
    }

    static String pkgVersion(Context ctx, String pkg) {
        if (ctx == null) return null;
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(pkg, 0);
            if (pi == null || pi.applicationInfo == null || !pi.applicationInfo.enabled) return null;
            return pi.versionName != null ? pi.versionName : String.valueOf(pi.getLongVersionCode());
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static int pkgTargetSdk(Context ctx, String pkg) {
        if (ctx == null) return 0;
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(pkg, 0);
            if (pi != null && pi.applicationInfo != null) {
                return pi.applicationInfo.targetSdkVersion;
            }
        } catch (Throwable ignored) {}
        return 0;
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

    /** Reads a SemFloatingFeature string safely without su. */
    static String readRealFloatingFeatureString(String key) {
        if (key == null || key.isEmpty()) return "";
        try {
            Class<?> c = Class.forName("com.samsung.android.feature.SemFloatingFeature");
            Object inst = c.getMethod("getInstance").invoke(null);
            Object v;
            try {
                v = c.getMethod("getString", String.class, String.class).invoke(inst, key, "");
            } catch (NoSuchMethodException e) {
                v = c.getMethod("getString", String.class).invoke(inst, key);
            }
            return v == null ? "" : v.toString().trim();
        } catch (Throwable ignored) {}
        return "";
    }

    /** Reads SEC_FLOATING_FEATURE_COMMON_CONFIG_SEP_CATEGORY safely without su. */
    static String readRealSepCategory() {
        return readRealFloatingFeatureString(Config.FF_COMMON_SEP_CATEGORY);
    }

    /** True when the ROM uses Samsung SEP Lite (sep_lite or sep_lite_new) on budget Galaxy A-series. */
    static boolean isSepLiteCategory(String sepCategory) {
        if (sepCategory == null) return false;
        String clean = sepCategory.trim().toLowerCase(Locale.ROOT);
        return clean.startsWith("sep_lite");
    }

    private static int parseIntSafe(String s) {
        try {
            return Integer.parseInt(s == null ? "" : s.trim());
        } catch (Throwable t) {
            return 0;
        }
    }
}
