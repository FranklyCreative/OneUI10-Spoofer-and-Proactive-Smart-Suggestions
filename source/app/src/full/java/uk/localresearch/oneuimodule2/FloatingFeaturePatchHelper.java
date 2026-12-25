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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Built-in live & persistent Galaxy AI floating_feature.xml patcher (v3.0).
 * Read-only probes never call su (zero surprise root prompts on launch).
 * Preserves all non-AI hardware, camera, and display tags from the device's own
 * /system/etc/floating_feature.xml and applies changes via DirtyFrag-safe global
 * mount-namespace bind-mount with zero reboot.
 */
final class FloatingFeaturePatchHelper {
    private FloatingFeaturePatchHelper() {}

    static final String MODULE_ID = "galaxy_ai_floating_feature";
    static final String FLOATING_FEATURE_PATH = "/system/etc/floating_feature.xml";
    static final String LIVE_PATCH_PATH = "/data/local/tmp/floating_feature_galaxyai.xml";
    static final String ZIP_FILENAME = "GalaxyAI-FloatingFeature-Fix-v4.0.zip";
    static final String SEP_CATEGORY_KEY = "SEC_FLOATING_FEATURE_COMMON_CONFIG_SEP_CATEGORY";
    static final String SEP_CATEGORY_VALUE = "sep_basic";

    private static final int MAX_XML_BYTES = 2 * 1024 * 1024;
    private static final String XML_OPEN = "<SecFloatingFeatureSet>";
    private static final String XML_CLOSE = "</SecFloatingFeatureSet>";
    private static final Pattern COMMENT_RE = Pattern.compile("<!--.*?-->", Pattern.DOTALL);

    /** The Galaxy AI tags patched into floating_feature.xml (ordered deterministically). */
    static final Map<String, String> SAFE_AI_TAGS;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION", "20271");
        m.put("SEC_FLOATING_FEATURE_COMMON_DISABLE_NATIVE_AI", "FALSE");
        m.put("SEC_FLOATING_FEATURE_COMMON_SUPPORT_GENAI", "TRUE");
        m.put("SEC_FLOATING_FEATURE_COMMON_SUPPORT_BIXBY", "TRUE");
        m.put("SEC_FLOATING_FEATURE_COMMON_SUPPORT_AI_AGENT", "TRUE");
        m.put("SEC_FLOATING_FEATURE_COMMON_SUPPORT_STELLA", "TRUE");
        m.put("SEC_FLOATING_FEATURE_COMMON_CONFIG_AWESOME_INTELLIGENCE", "");
        m.put("SEC_FLOATING_FEATURE_GENAI_CONFIG_LLM_VERSION", "0.81");
        m.put("SEC_FLOATING_FEATURE_GENAI_CONFIG_FOUNDATION_MODEL", "3B");
        m.put("SEC_FLOATING_FEATURE_GENAI_SUPPORT_OFFLINE_LANGUAGEMODEL", "TRUE");
        m.put("SEC_FLOATING_FEATURE_GENAI_SUPPORT_OBJECT_ERASER", "TRUE");
        m.put("SEC_FLOATING_FEATURE_GENAI_SUPPORT_SHADOW_ERASER", "TRUE");
        m.put("SEC_FLOATING_FEATURE_GENAI_SUPPORT_REFLECTION_ERASER", "TRUE");
        m.put("SEC_FLOATING_FEATURE_GENAI_SUPPORT_SPOT_FIXER", "TRUE");
        m.put("SEC_FLOATING_FEATURE_GENAI_SUPPORT_SMART_LASSO", "TRUE");
        m.put("SEC_FLOATING_FEATURE_GENAI_SUPPORT_STYLE_TRANSFER", "TRUE");
        m.put("SEC_FLOATING_FEATURE_GENAI_SUPPORT_C2PA", "TRUE");
        m.put("SEC_FLOATING_FEATURE_GENAI_SUPPORT_MIDAS_PRO", "TRUE");
        m.put("SEC_FLOATING_FEATURE_GALLERY_CONFIG_PBE", "TRUE");
        m.put("SEC_FLOATING_FEATURE_GALLERY_CONFIG_BEST_FACE_MODE", "GENIMAGE");
        m.put("SEC_FLOATING_FEATURE_SAIV_SUPPORT_AI_REVITAL", "TRUE");
        m.put("SEC_FLOATING_FEATURE_SAIV_CONFIG_AI_REVITAL_VERSION", "1.9,4");
        m.put("SEC_FLOATING_FEATURE_MMFW_SUPPORT_AI_UPSCALER", "TRUE");
        m.put("SEC_FLOATING_FEATURE_SAIV_SUPPORT_3DPHOTO", "TRUE");
        m.put("SEC_FLOATING_FEATURE_SAIV_SUPPORT_3DPHOTO_VIEW", "TRUE");
        m.put("SEC_FLOATING_FEATURE_BIXBY_SUPPORT_LONG_KEY_SERVICE", "TRUE");
        m.put("SEC_FLOATING_FEATURE_FRAMEWORK_SUPPORT_PERSONALIZED_DATA_CORE", "TRUE");
        m.put("SEC_FLOATING_FEATURE_FRAMEWORK_CONFIG_NOW_NUDGE_VERSION", "2");
        m.put("SEC_FLOATING_FEATURE_SYSTEMUI_SUPPORT_BRIEF_NOTIFICATION", "TRUE");
        m.put("SEC_FLOATING_FEATURE_GENAI_SUPPORT_TIME_WEATHER_WALLPAPER", "V7");
        m.put("SEC_FLOATING_FEATURE_AUDIO_CONFIG_INTERPRETER", "1");
        m.put("SEC_FLOATING_FEATURE_AUDIO_CONFIG_MULTISOURCE_SEPARATOR", "{FastScanning_6, SourceSeparator_4, Version_1.3.0}");
        m.put("SEC_FLOATING_FEATURE_VIDEO_CONFIG_VIDEO_CLIPPING_MODE", "NPU,unifiedclipper,foundational_segmentation");
        m.put("SEC_FLOATING_FEATURE_SAMSUNG_SEARCH_SEMANTIC_SEARCH_VERSION", "510");
        m.put("SEC_FLOATING_FEATURE_MSCH_SUPPORT_NLSEARCH", "TRUE");
        m.put("SEC_FLOATING_FEATURE_VISION_CONFIG_IMAGE_TRANSLATION_OVERLAY_VERSION", "5");
        m.put("SEC_FLOATING_FEATURE_FRAMEWORK_SUPPORT_AI_BRIEF_FOR_UT", "TRUE");
        m.put("SEC_FLOATING_FEATURE_FRAMEWORK_CONFIG_AI_VERSION", "20271");
        m.put("SEC_FLOATING_FEATURE_BIXBY_CONFIG_BARGEIN_FUNCTION", "2");
        m.put("SEC_FLOATING_FEATURE_SAIV_SUPPORT_3DPHOTO_GS", "TRUE");
        m.put("SEC_FLOATING_FEATURE_MMFW_SUPPORT_TARGET_TRACKING", "TRUE");
        m.put("SEC_FLOATING_FEATURE_MMFW_SUPPORT_MEDIA_CONTEXT_ANALYZER", "TRUE");
        m.put("SEC_FLOATING_FEATURE_MMFW_SUPPORT_VIDEOSERACH", "TRUE");
        m.put("SEC_FLOATING_FEATURE_MMFW_SUPPORT_VIDEO_SEARCH", "TRUE");
        m.put("SEC_FLOATING_FEATURE_MMFW_SUPPORT_LONGEXPOSURE_EFFECT", "TRUE");
        m.put("SEC_FLOATING_FEATURE_MMFW_SUPPORT_PHOTOHDR", "TRUE");
        m.put("SEC_FLOATING_FEATURE_MMFW_SUPPORT_HDR2SDR", "TRUE");
        m.put("SEC_FLOATING_FEATURE_MMFW_SUPPORT_HDR2SDR_MAX_8K", "TRUE");
        m.put("SEC_FLOATING_FEATURE_MMFW_SUPPORT_HDR_2_SDR", "TRUE");
        m.put("SEC_FLOATING_FEATURE_GALLERY_SUPPORT_LOG_CORRECT_COLOR", "TRUE");
        m.put("SEC_FLOATING_FEATURE_GALLERY_SUPPORT_SPC_LOCATION_POI", "TRUE");
        m.put("SEC_FLOATING_FEATURE_GALLERY_SUPPORT_GO_TO_URL", "TRUE");
        m.put("SEC_FLOATING_FEATURE_VISION_CONFIG_STORYGEN", "RECAP");
        m.put("SEC_FLOATING_FEATURE_VISION_CONFIG_SCENE_TEXT_INPAINTING_VERSION", "V1");
        m.put("SEC_FLOATING_FEATURE_VISION_SUPPORT_AI_MY_FAVORITE_CONTENTS", "TRUE");
        m.put("SEC_FLOATING_FEATURE_CAMERA_SUPPORT_AIFRC", "TRUE");
        m.put("SEC_FLOATING_FEATURE_CAMERA_SUPPORT_GALLERY_LR", "TRUE");
        m.put("SEC_FLOATING_FEATURE_SIP_SUPPORT_EMOJI_SHORTCUT", "TRUE");
        m.put("SEC_FLOATING_FEATURE_BIXBY_SUPPORT_VOICE_TO_TEXT_MESSAGE", "TRUE");
        m.put("SEC_FLOATING_FEATURE_GENAI_SUPPORT_IMAGE_CLIPPER", "TRUE");
        m.put("SEC_FLOATING_FEATURE_AUDIO_SUPPORT_MULTI_DEVICE_SOUND", "TRUE");
        SAFE_AI_TAGS = Collections.unmodifiableMap(m);
    }

    static final String[] REFRESH_PACKAGES = {
            "com.android.settings",
            "com.samsung.android.settings.intelligence",
            "com.samsung.android.visual.cloudcore",
            "com.samsung.android.aicore",
            "com.samsung.android.honeyboard",
            "com.sec.android.app.voicenote",
            "com.samsung.android.intellivoiceservice",
            "com.samsung.android.scs",
            "com.samsung.android.bixby.agent",
            "com.samsung.android.bixby.wakeup",
            "com.sec.android.gallery3d",
            "com.sec.android.mimage.photoretouching",
            "com.samsung.android.photoremasterservice",
            "com.samsung.android.app.sketchbook",
            "com.samsung.android.liveeffectservice",
            "com.samsung.android.app.smartcapture",
            "com.sec.android.app.shealth",
            "com.samsung.android.smartsuggestions",
            "com.samsung.android.pac",
            "com.samsung.android.app.memory",
            "com.samsung.android.app.dressroom",
            "com.samsung.android.wallpaper.live",
            "com.samsung.android.smartmirroring",
            "com.samsung.android.rubin.app",
            "com.samsung.android.app.telephonyui",
            "com.samsung.android.dialer",
            "com.samsung.android.callassistant",
            "com.samsung.android.incallui",
            "com.sec.android.app.sbrowser",
            "com.samsung.android.app.interpreter",
            "com.sec.android.app.vepreload",
            "com.samsung.android.video",
            "com.samsung.android.audioaiservice",
            "com.sec.android.app.soundalive",
            "com.samsung.android.imageenhancer",
            "com.samsung.android.app.contacts",
            "com.samsung.android.calendar",
            "com.samsung.android.app.notes",
            "com.samsung.android.app.galaxyraw",
            "com.samsung.android.app.vex.scanner",
            "com.samsung.accessory.budsunitemgr",
            "com.samsung.android.app.taskedge",
            "com.samsung.android.app.clipboardedge",
            "com.samsung.android.app.appsedge",
            "com.samsung.android.app.cocktailbarservice"
    };

    static final class PatchStatus {
        final boolean xmlExists;
        final boolean aiPatched;
        final boolean sepBasicPresent;
        final boolean edgePanelPresent;
        final boolean bindMounted;
        final boolean bootModuleInstalled;

        PatchStatus(boolean xmlExists, boolean aiPatched, boolean sepBasicPresent,
                    boolean bindMounted, boolean bootModuleInstalled) {
            this(xmlExists, aiPatched, sepBasicPresent, false, bindMounted, bootModuleInstalled);
        }

        PatchStatus(boolean xmlExists, boolean aiPatched, boolean sepBasicPresent,
                    boolean edgePanelPresent, boolean bindMounted, boolean bootModuleInstalled) {
            this.xmlExists = xmlExists;
            this.aiPatched = aiPatched;
            this.sepBasicPresent = sepBasicPresent;
            this.edgePanelPresent = edgePanelPresent;
            this.bindMounted = bindMounted;
            this.bootModuleInstalled = bootModuleInstalled;
        }

        String shortLabel() {
            String extras = (sepBasicPresent ? " + sep_basic" : "")
                    + (edgePanelPresent ? " + edge" : "");
            if (bindMounted && aiPatched) {
                return "Active (live bind-mounted" + extras + ")";
            }
            if (aiPatched) {
                return "Active in ROM" + (extras.isEmpty() ? "" : " (" + extras.substring(3) + ")");
            }
            if (bootModuleInstalled) {
                return "Boot module installed (tap Apply live)";
            }
            if (xmlExists) {
                return "Ready to apply (no reboot)";
            }
            return "Floating feature XML not found";
        }
    }

    static final class ActionResult {
        final boolean ok;
        final boolean rootAvailable;
        final String manager;
        final String message;

        ActionResult(boolean ok, String message) {
            this(ok, ok, "", message);
        }

        ActionResult(boolean ok, boolean rootAvailable, String manager, String message) {
            this.ok = ok;
            this.rootAvailable = rootAvailable;
            this.manager = manager;
            this.message = message;
        }
    }

    /**
     * Pure-Java XML patcher for Samsung /system/etc/floating_feature.xml.
     * Verifies <SecFloatingFeatureSet> and </SecFloatingFeatureSet> exist, preserves all
     * non-AI hardware/camera/display tags untouched, and updates existing tags in-place or
     * inserts missing tags before </SecFloatingFeatureSet>.
     * Returns null when originalXml is null or malformed.
     */
    /** Pure-Java XML patcher preserving non-AI tags, updating scalar AI tags, and CSV-merging multi-token tags. */
    static String patchFloatingFeatureXml(String originalXml, boolean includeSepBasic) {
        return patchFloatingFeatureXml(originalXml, includeSepBasic, false);
    }

    /** Complete pure-Java XML patcher with optional sep_basic and opt-in Edge Panel boost. */
    static String patchFloatingFeatureXml(String originalXml, boolean includeSepBasic,
                                          boolean includeEdgePanel) {
        if (originalXml == null || originalXml.isEmpty()) return null;
        int openIdx = originalXml.indexOf(XML_OPEN);
        int closeIdx = originalXml.lastIndexOf(XML_CLOSE);
        if (openIdx < 0 || closeIdx < 0 || closeIdx <= openIdx) return null;

        int bodyStart = openIdx + XML_OPEN.length();
        String prefix = originalXml.substring(0, bodyStart);
        String body = originalXml.substring(bodyStart, closeIdx);
        String suffix = originalXml.substring(closeIdx);

        Map<String, String> targetTags = new LinkedHashMap<>(SAFE_AI_TAGS);
        if (includeSepBasic) {
            targetTags.put(SEP_CATEGORY_KEY, SEP_CATEGORY_VALUE);
        }

        // Non-destructive CSV merges (preserve device tokens outside our required set)
        targetTags.put(Config.FF_LOCKSCREEN_WALLPAPER_STYLE,
                Config.mergeCsvTokens(readTagValue(originalXml, Config.FF_LOCKSCREEN_WALLPAPER_STYLE),
                        Config.WEATHER_WALLPAPER_TOKENS));
        targetTags.put(Config.FF_SAIV_CONFIG_MIDAS,
                Config.mergeCsvTokens(readTagValue(originalXml, Config.FF_SAIV_CONFIG_MIDAS),
                        Config.MIDAS_REQUIRED_TOKENS));
        targetTags.put(Config.FF_GALLERY_LIVEFOCUS_DUAL_BOKEH,
                Config.mergeCsvTokens(readTagValue(originalXml, Config.FF_GALLERY_LIVEFOCUS_DUAL_BOKEH),
                        Config.LIVEFOCUS_REQUIRED_TOKENS));

        // Independent zoom-type fallback; ZOOM_2K does NOT establish Media Provider AI.zoom_enhancer DB compatibility.
        String existingZoom = readTagValue(originalXml, Config.FF_GALLERY_ZOOM_TYPE);
        if (existingZoom == null || existingZoom.trim().isEmpty()) {
            targetTags.put(Config.FF_GALLERY_ZOOM_TYPE, "ZOOM_2K");
        }

        if (includeEdgePanel) {
            targetTags.put(Config.FF_COMMON_CONFIG_EDGE,
                    Config.mergeEdgePanelConfig(readTagValue(originalXml, Config.FF_COMMON_CONFIG_EDGE)));
            targetTags.put(Config.FF_SYSUI_EDGELIGHTING_FRAME_EFFECT, "frame_effect");
        }

        StringBuilder missing = new StringBuilder();
        for (Map.Entry<String, String> entry : targetTags.entrySet()) {
            String key = entry.getKey();
            String val = entry.getValue();
            String replacement = "<" + key + ">" + val + "</" + key + ">";
            ReplaceOutcome outcome = replaceTagOutsideComments(body, key, replacement);
            body = outcome.text;
            if (!outcome.found) {
                missing.append("    ").append(replacement).append('\n');
            }
        }

        if (missing.length() > 0) {
            if (!body.isEmpty() && !body.endsWith("\n")) {
                body = body + "\n";
            }
            body = body + missing;
        }
        return prefix + body + suffix;
    }

    private static final class ReplaceOutcome {
        final String text;
        final boolean found;
        ReplaceOutcome(String text, boolean found) {
            this.text = text;
            this.found = found;
        }
    }

    private static ReplaceOutcome replaceTagOutsideComments(String body, String key, String replacement) {
        String quoted = Pattern.quote(key);
        Pattern p = Pattern.compile(
                "(<!--.*?-->)|(<" + quoted + "(?:\\s*/>|>[^<]*</" + quoted + ">))",
                Pattern.DOTALL);
        Matcher m = p.matcher(body);
        StringBuffer sb = new StringBuffer();
        boolean found = false;
        while (m.find()) {
            if (m.group(1) != null) {
                m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1)));
            } else {
                found = true;
                m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
            }
        }
        m.appendTail(sb);
        return new ReplaceOutcome(sb.toString(), found);
    }

    /** Pure-Java tag reader that ignores XML comments. Returns null if tag is absent. */
    static String readTagValue(String xml, String key) {
        if (xml == null || xml.isEmpty() || key == null || key.isEmpty()) return null;
        String stripped = COMMENT_RE.matcher(xml).replaceAll("");
        String quoted = Pattern.quote(key);
        Pattern p = Pattern.compile("<" + quoted + "(?:\\s*/>|>([^<]*)</" + quoted + ">)", Pattern.DOTALL);
        Matcher m = p.matcher(stripped);
        if (!m.find()) return null;
        String g = m.group(1);
        return g == null ? "" : g.trim();
    }

    /** Pure-Java check whether floating_feature.xml carries the patched Galaxy AI 20271 flags. */
    static boolean hasPatchedAiFlags(String xml) {
        if (xml == null || xml.isEmpty()) return false;
        String aiVerStr = readTagValue(xml, "SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION");
        int aiVer = parseIntSafe(aiVerStr, -1);
        if (aiVer < 20271) return false;
        String genAi = readTagValue(xml, "SEC_FLOATING_FEATURE_COMMON_SUPPORT_GENAI");
        if (!"TRUE".equalsIgnoreCase(genAi)) return false;
        String disableAi = readTagValue(xml, "SEC_FLOATING_FEATURE_COMMON_DISABLE_NATIVE_AI");
        if ("TRUE".equalsIgnoreCase(disableAi)) return false;
        String awesome = readTagValue(xml, "SEC_FLOATING_FEATURE_COMMON_CONFIG_AWESOME_INTELLIGENCE");
        if (awesome != null && !awesome.isEmpty()) return false;
        return true;
    }

    /** Pure-Java check whether floating_feature.xml declares sep_basic. */
    static boolean hasSepBasicFlag(String xml) {
        if (xml == null || xml.isEmpty()) return false;
        return SEP_CATEGORY_VALUE.equalsIgnoreCase(readTagValue(xml, SEP_CATEGORY_KEY));
    }

    /** Pure-Java check whether floating_feature.xml enables Edge Panel ("panel" without "off"/"-edge_panel"). */
    static boolean hasEdgePanelEnabled(String xml) {
        if (xml == null || xml.isEmpty()) return false;
        return !Config.needsEdgePanelBoost(readTagValue(xml, Config.FF_COMMON_CONFIG_EDGE));
    }

    /** Pure-Java check whether /proc/mounts shows a bind mount on /system/etc/floating_feature.xml. */
    static boolean isFloatingFeatureBindMounted(String procMounts) {
        if (procMounts == null || procMounts.isEmpty()) return false;
        return procMounts.contains(" " + FLOATING_FEATURE_PATH + " ");
    }

    /**
     * Pure-Java check whether floating_feature.xml is patched and live bind-mounted on disk
     * while Zygote's pre-boot SemFloatingFeature singleton in memory still reports AI_VERSION < 20271.
     */
    static boolean needsRebootForZygoteCache(boolean xmlPatched, boolean bindMounted, int liveRealAiVersion) {
        return xmlPatched && bindMounted && liveRealAiVersion < 20271;
    }

    /** Pure-Java deterministic ZIP builder for the 3-file KernelSU / Magisk module. */
    static byte[] buildModuleZipBytes(byte[] prop, byte[] cust, byte[] postFs) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            writeZipEntry(zos, "module.prop", prop);
            writeZipEntry(zos, "customize.sh", cust);
            writeZipEntry(zos, "post-fs-data.sh", postFs);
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

    /** Read-only status probe using plain Java file I/O (NEVER invokes su). */
    static PatchStatus probeReadOnly() {
        File xml = new File(FLOATING_FEATURE_PATH);
        boolean exists = xml.exists();
        boolean aiPatched = false;
        boolean sepBasic = false;
        boolean edgePanel = false;
        if (exists && xml.canRead()) {
            String txt = readFileUtf8(xml, MAX_XML_BYTES);
            aiPatched = hasPatchedAiFlags(txt);
            sepBasic = hasSepBasicFlag(txt);
            edgePanel = hasEdgePanelEnabled(txt);
        }
        String mounts = readFileUtf8(new File("/proc/mounts"), 256 * 1024);
        boolean mounted = isFloatingFeatureBindMounted(mounts);

        boolean bootMod = false;
        try {
            File modProp = new File("/data/adb/modules/" + MODULE_ID + "/module.prop");
            File modRemove = new File("/data/adb/modules/" + MODULE_ID + "/remove");
            if (modProp.exists() && !modRemove.exists()) {
                bootMod = true;
            }
        } catch (Throwable ignored) {}
        if (!bootMod && mounted) {
            String mountInfo = readFileUtf8(new File("/proc/self/mountinfo"), 256 * 1024);
            if (mountInfo.contains("/" + MODULE_ID + "/")) {
                bootMod = true;
            }
        }
        return new PatchStatus(exists, aiPatched, sepBasic, edgePanel, mounted, bootMod);
    }

    static byte[] buildZipFromAssets(Context ctx, boolean includeSepBasic) throws IOException {
        return buildZipFromAssets(ctx, includeSepBasic, false);
    }

    static byte[] buildZipFromAssets(Context ctx, boolean includeSepBasic, boolean includeEdgePanel) throws IOException {
        byte[] prop = readAsset(ctx, "ai-ff-fix/module.prop");
        byte[] cust = readAsset(ctx, "ai-ff-fix/customize.sh");
        byte[] post = readAsset(ctx, "ai-ff-fix/post-fs-data.sh");
        if (includeSepBasic || includeEdgePanel) {
            String postStr = new String(post, StandardCharsets.UTF_8);
            if (includeSepBasic) {
                postStr = postStr.replace("INCLUDE_SEP_BASIC=0", "INCLUDE_SEP_BASIC=1");
            }
            if (includeEdgePanel) {
                postStr = postStr.replace("INCLUDE_EDGE_PANEL=0", "INCLUDE_EDGE_PANEL=1");
            }
            post = postStr.getBytes(StandardCharsets.UTF_8);
        }
        return buildModuleZipBytes(prop, cust, post);
    }

    /**
     * Applies the Safe Galaxy AI floating_feature.xml flags LIVE in the global mount namespace
     * with ZERO reboot. Safe for DirtyFrag and temporary root setups.
     */
    static ActionResult applyLiveWithRoot(boolean includeSepBasic) {
        return applyLiveWithRoot(includeSepBasic, false);
    }

    static ActionResult applyLiveWithRoot(boolean includeSepBasic, boolean includeEdgePanel) {
        String idOut = runSu("id");
        if (idOut == null || !idOut.contains("uid=0")) {
            return new ActionResult(false, false, "none",
                    "Root permission was not granted. Grant root in OneSU, KernelSU or Magisk, or tap Save zip.");
        }
        File xml = new File(FLOATING_FEATURE_PATH);
        if (!xml.exists()) {
            return new ActionResult(false, true, "live",
                    "Could not find " + FLOATING_FEATURE_PATH + " on this device.");
        }

        // If already bind-mounted, unmount first so we always patch the genuine stock ROM XML.
        String mounts = readFileUtf8(new File("/proc/mounts"), 256 * 1024);
        if (isFloatingFeatureBindMounted(mounts)) {
            runSuMountMaster("umount -l '" + FLOATING_FEATURE_PATH + "' 2>/dev/null; true");
        }

        String orig = readFileUtf8(xml, MAX_XML_BYTES);
        if (orig.isEmpty()) {
            SuResult readRes = runSuFull("cat '" + FLOATING_FEATURE_PATH + "'");
            if (readRes.exitCode == 0) orig = readRes.output;
        }
        String patched = patchFloatingFeatureXml(orig, includeSepBasic, includeEdgePanel);
        if (patched == null) {
            return new ActionResult(false, true, "live",
                    "Could not patch floating_feature.xml (missing <SecFloatingFeatureSet> wrapper).");
        }

        byte[] payload = patched.getBytes(StandardCharsets.UTF_8);
        StringBuilder stopCmds = new StringBuilder();
        for (String pkg : REFRESH_PACKAGES) {
            stopCmds.append("am force-stop ").append(pkg).append(" 2>/dev/null; ");
        }
        String cmd = "DST='" + FLOATING_FEATURE_PATH + "'; SRC='" + LIVE_PATCH_PATH + "'; "
                + "TMP='" + LIVE_PATCH_PATH + ".tmp'; "
                + "cat > \"$TMP\" || exit 11; "
                + "grep -F '</SecFloatingFeatureSet>' \"$TMP\" >/dev/null 2>&1 || { rm -f \"$TMP\"; exit 13; }; "
                + "mv -f \"$TMP\" \"$SRC\" || exit 14; "
                + "chown 0:0 \"$SRC\"; chmod 0644 \"$SRC\"; chcon u:object_r:system_file:s0 \"$SRC\" 2>/dev/null; "
                + "grep -F \" $DST \" /proc/mounts >/dev/null 2>&1 && umount -l \"$DST\" 2>/dev/null; "
                + "mount --bind \"$SRC\" \"$DST\" || exit 12; "
                + stopCmds
                + "echo LIVE_MOUNT_OK";

        SuResult r = runSuMountMasterWithInput(cmd, payload);
        if (r.exitCode == 0 && r.output.contains("LIVE_MOUNT_OK")) {
            String modeNote = " (Safe Galaxy AI"
                    + (includeSepBasic ? " + sep_basic" : "")
                    + (includeEdgePanel ? " + Edge panel" : "")
                    + ")";
            return new ActionResult(true, true, "live",
                    "Galaxy AI floating_feature.xml patch applied LIVE" + modeNote
                            + " with no reboot needed. Your root stays intact.\n\n"
                            + "Settings and Samsung AI companion apps were refreshed. Reopen Settings > Galaxy AI to check.\n\n"
                            + "Note: On One UI builds where Zygote preloads SemFloatingFeature at boot, unhooked Settings still reads the pre-boot cache until you install the persistent boot module and do a full reboot (permanent root only). Scoped apps still get AI 20271 via Vector.");
        }
        return new ActionResult(false, true, "live",
                "Live bind-mount failed (exit " + r.exitCode + ").\n\n" + trimOutput(r.output));
    }

    /** Installs the persistent KernelSU/Magisk boot module AND applies the bind-mount live right now. */
    static ActionResult installWithRoot(Context ctx, boolean includeSepBasic) {
        return installWithRoot(ctx, includeSepBasic, false);
    }

    static ActionResult installWithRoot(Context ctx, boolean includeSepBasic, boolean includeEdgePanel) {
        String idOut = runSu("id");
        if (idOut == null || !idOut.contains("uid=0")) {
            return new ActionResult(false, false, "none",
                    "Root permission was not granted. Grant root in OneSU, KernelSU or Magisk, or tap Save zip to flash manually.");
        }
        File tmp = new File(ctx.getCacheDir(), ZIP_FILENAME);
        try {
            byte[] zipBytes = buildZipFromAssets(ctx, includeSepBasic, includeEdgePanel);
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
            ActionResult live = applyLiveWithRoot(includeSepBasic, includeEdgePanel);
            String liveNote = live.ok
                    ? "\n\nAlso applied LIVE right now with no reboot required. Do NOT do a full restart if you use DirtyFrag or temporary root."
                    : "\n\nBoot module installed. Do NOT do a full restart if you use DirtyFrag or temporary root; tap Apply AI XML patch live instead.";
            return new ActionResult(true, true, mgr,
                    "Galaxy AI Floating Feature v4.0 boot module installed via " + mgr + "." + liveNote);
        }
        if (r.exitCode == 42 || r.output.contains("MGR:MISSING")) {
            return new ActionResult(false, true, "missing",
                    "Could not find ksud or magisk CLI automatically. Use Apply AI XML patch live (no reboot) or tap Save zip to flash manually.");
        }
        return new ActionResult(false, true, mgr,
                "Install command failed (exit " + r.exitCode + ").\n\n" + trimOutput(r.output));
    }

    /** Unmounts the patched floating_feature.xml live with zero reboot and removes any installed boot module. */
    static ActionResult removeWithRoot() {
        String idOut = runSu("id");
        if (idOut == null || !idOut.contains("uid=0")) {
            return new ActionResult(false, false, "none",
                    "Root permission was not granted.");
        }
        StringBuilder stopCmds = new StringBuilder();
        for (String pkg : REFRESH_PACKAGES) {
            stopCmds.append("am force-stop ").append(pkg).append(" 2>/dev/null; ");
        }
        String cmd = "DST='" + FLOATING_FEATURE_PATH + "'; "
                + "if grep -F \" $DST \" /proc/mounts >/dev/null 2>&1; then umount -l \"$DST\" 2>/dev/null; echo UNMOUNTED; fi; "
                + "rm -f '" + LIVE_PATCH_PATH + "' '" + LIVE_PATCH_PATH + ".tmp' 2>/dev/null; "
                + "if [ -x /data/adb/ksud ]; then /data/adb/ksud module uninstall " + MODULE_ID + " 2>/dev/null; "
                + "elif command -v ksud >/dev/null 2>&1; then ksud module uninstall " + MODULE_ID + " 2>/dev/null; "
                + "elif [ -d /data/adb/modules/" + MODULE_ID + " ]; then touch /data/adb/modules/" + MODULE_ID + "/remove; fi; "
                + stopCmds
                + "echo REMOVE_DONE";
        SuResult r = runSuMountMaster(cmd);
        if (r.exitCode == 0 && r.output.contains("REMOVE_DONE")) {
            return new ActionResult(true, true, "live",
                    "Galaxy AI floating_feature.xml patch removed live with no reboot needed. Stock floating_feature.xml is restored.");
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

    private static int parseIntSafe(String s, int fallback) {
        if (s == null || s.isEmpty()) return fallback;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static final long SU_TIMEOUT_SEC = 15L;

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
        SuResult r = runExec(new String[]{"su", "--mount-master", "-c", cmd}, null);
        if (r.exitCode == 0 || r.exitCode == -2) return r;
        String wrapped = "if command -v nsenter >/dev/null 2>&1; then nsenter -t 1 -m -- sh -c "
                + shellQuote(cmd) + "; else " + cmd + "; fi";
        return runExec(new String[]{"su", "-c", wrapped}, null);
    }

    private static SuResult runSuMountMasterWithInput(String cmd, byte[] stdinBytes) {
        SuResult r = runExec(new String[]{"su", "--mount-master", "-c", cmd}, stdinBytes);
        if (r.exitCode == 0 || r.exitCode == -2) return r;
        String wrapped = "if command -v nsenter >/dev/null 2>&1; then nsenter -t 1 -m -- sh -c "
                + shellQuote(cmd) + "; else " + cmd + "; fi";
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
            Thread writer = null;
            if (stdinBytes != null) {
                writer = new Thread(() -> {
                    try (OutputStream os = proc.getOutputStream()) {
                        os.write(stdinBytes);
                        os.flush();
                    } catch (Throwable ignored) {}
                }, "ff-stdin");
                writer.setDaemon(true);
                writer.start();
            } else {
                try { proc.getOutputStream().close(); } catch (Throwable ignored) {}
            }
            final StringBuilder sb = new StringBuilder();
            Thread reader = new Thread(() -> {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (sb.length() < MAX_XML_BYTES) {
                            sb.append(line).append('\n');
                        }
                    }
                } catch (Throwable ignored) {}
            }, "ff-stdout");
            reader.setDaemon(true);
            reader.start();

            boolean finished = proc.waitFor(SU_TIMEOUT_SEC, TimeUnit.SECONDS);
            if (!finished) {
                proc.destroyForcibly();
                if (writer != null) { try { writer.join(1000L); } catch (InterruptedException ignored) {} }
                try { reader.join(1000L); } catch (InterruptedException ignored) {}
                return new SuResult(-2, "Root command timed out after " + SU_TIMEOUT_SEC + "s.");
            }
            if (writer != null) {
                try { writer.join(1000L); } catch (InterruptedException ignored) {}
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
