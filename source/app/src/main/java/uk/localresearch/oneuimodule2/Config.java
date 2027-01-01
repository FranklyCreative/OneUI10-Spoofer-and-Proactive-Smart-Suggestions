package uk.localresearch.oneuimodule2;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Shared settings keys, defaults, scope presets and the hard blocklist. */
final class Config {
    private Config() {}

    // The Java namespace stays fixed even when the Full preview has a separate package.
    static final String MODULE_NAMESPACE = "uk.localresearch.oneuimodule2";
    static final String PKG_PREVIEW = MODULE_NAMESPACE + ".preview";
    static final String PKG = BuildConfig.IS_PLAY_FLAVOR ? MODULE_NAMESPACE : BuildConfig.APPLICATION_ID;
    static final boolean IS_PREVIEW = PKG_PREVIEW.equals(PKG);
    static final String PKG_PLAY = "com.frankonedigital.featuresunlocker";
    static final String PREFS = "spoof";
    static final String TAG = "OneUI10Spoof";

    // Keys
    static final String K_ENABLED = "enabled";
    static final String K_ONEUI = "oneui";
    static final String K_SEP = "sep";
    static final String K_FEATURES = "features";
    static final String K_GETPROP = "getprop";
    static final String K_AI_VERSION_ON = "ai_version_on";
    static final String K_AI_VERSION = "ai_version";
    static final String K_MODEL_ON = "model_on";
    static final String K_MODEL = "model";
    static final String K_DEVICE = "device";
    static final String K_MARKETNAME = "marketname";
    static final String K_PRODUCT = "product";
    static final String K_ANY_SCOPED = "any_scoped";
    static final String K_VERBOSE = "verbose";
    static final String K_SYSUI_HEADLINE = "sysui_headline_v2";
    static final String K_SYSUI_INLINE_REPLIES = "sysui_inline_replies";
    static final String K_SYSUI_NUDGE_GUS_TEST = "sysui_nudge_gus_test";
    static final String K_SYSUI_NUDGE_GUS_TYPE = "sysui_nudge_gus_type";
    static final String K_HEADLINE_LIGHTING_PRESET = "headline_lighting_preset";
    static final String K_HEADLINE_GEMINI_LIVE = "headline_gemini_live";
    static final String K_NOW_BAR_AGSL_GLOW = "now_bar_agsl_glow";
    static final String K_NOW_BAR_AGSL_SQUIRCLE = "now_bar_agsl_squircle";
    static final String K_NOW_BAR_AGSL_BLUR = "now_bar_agsl_blur";
    static final String K_HEADLINE_AGSL_GLOW = "headline_agsl_glow";
    static final String K_HEADLINE_AGSL_SQUIRCLE = "headline_agsl_squircle";
    static final String K_HEADLINE_AGSL_BLUR = "headline_agsl_blur";
    static final String K_HEADLINE_GOOGLE_ENERGY = "headline_google_energy";
    static final String K_PROACTIVE_ASSISTANCE = "proactive_assistance_enabled";
    static final String K_PROACTIVE_ALLOWLIST = "proactive_assistance_allowlist";
    static final String K_BIXBY_WEB_AUTOMATION = "bixby_web_automation_unlock";
    static final String K_BIXBY_BROWSER_BRIDGE = "bixby_browser_bridge";
    static final String K_BIXBY_SDEVICE_PERMISSION = "bixby_sdevice_permission_spoof";
    static final String K_BIXBY_ONEUI_95000 = "bixby_oneui_95000_spoof";
    static final String K_BIXBY_S27_MARKET = "bixby_s27_market_spoof";
    static final String K_BIXBY_SBROWSER_CONSENT = "bixby_sbrowser_consent_spoof";
    static final String K_BIXBY_WEB_AUTO_TRIGGER = "bixby_web_auto_trigger";
    static final String K_PAC_GEMINI_PROVIDER = "pac_gemini_provider_unlock";
    static final String K_OBJECT_ERASER = "object_eraser";
    static final String K_AI_ASSIST_SUITE = "ai_assist_suite";
    static final String K_HEALTH_ASSIST = "health_assist";
    static final String K_NOW_SUITE = "now_suite";
    static final String K_EDGE_GLOW = "edge_glow";
    static final String K_HAPTICS = "haptics";
    static final String K_SETUP_GUIDE_DISMISSED = "setup_guide_dismissed";
    static final String K_FF_SEP_BASIC_BOOST = "ff_sep_basic_boost";
    static final String K_FF_EDGE_PANEL_BOOST = "ff_edge_panel_boost";
    static final String K_AUTO_CRASH_REPORTS = "auto_crash_reports";
    static final String K_LIVE_EFFECT_GS = "live_effect_gs";
    static final String K_GALLERY_ZOOM_ENHANCER = "gallery_zoom_enhancer";
    static final String K_GALLERY_LIVE_WALLPAPER = "gallery_live_wallpaper";
    static final String K_SMART_VIEW = "smart_view";
    static final String K_EDGE_PANEL = "edge_panel";
    public static final String K_CALL_RECORDING_OTHER_APPS = "call_recording_other_apps";
    public static final String K_GALLERY_SHORTS_COUNTRY = "gallery_shorts_country";
    public static final String K_CAMERA_OPEN_GATE = "camera_open_gate";
    public static final String K_PORTRAIT_24 = "camera_portrait_24fps";
    public static final String K_AUTO_PORTRAIT = "camera_photo_auto_portrait";
    public static final String K_CINEMATIC_LOOK = "portrait_cinematic_native";
    public static final String K_PRO_SCAN = "camera_pro_scan";
    public static final String K_GALLERY_SMART_LASSO = "gallery_smart_lasso";
    public static final String K_GALLERY_SEARCH_SUMMARY = "gallery_search_summary";
    public static final String K_BROWSER_DEV_MENU = "browser_dev_menu";
    public static final String K_GALLERY_CREATE_MOVIE = "gallery_create_movie";
    public static final String K_GALLERY_AI_MENU = "gallery_ai_menu";
    public static final String K_VIDEO_TAB = "photo_assist_video_tab";
    public static final String K_WEATHER_PDE = "weather_pde";
    static final String K_OVERRIDE_PREFIX = "manual_override_";
    static final String K_PRESET_PREFIX = "preset_";

    // Safe defaults
    static final boolean D_ENABLED = !IS_PREVIEW;
    static final int D_ONEUI = 100000;   // One UI 10.0
    static final int D_SEP = 190000;     // SEP / SEM_PLATFORM_INT for One UI 10
    static final boolean D_FEATURES = true;
    static final boolean D_GETPROP = true;
    static final boolean D_AI_VERSION_ON = true;
    static final int D_AI_VERSION = 20271; // Samsung Galaxy AI version (matches Galaxy Labs)
    static final boolean D_MODEL_ON = false; // identity spoof is opt-in
    static final String D_MODEL = "SM-S958B"; // Galaxy S27 Ultra (BIS listing SM-S958B/DS)
    static final String D_DEVICE = "";        // blank = keep real device codename
    static final String D_MARKETNAME = "Galaxy S27 Ultra";
    static final String D_PRODUCT = "";       // blank = keep real product name
    static final boolean D_ANY_SCOPED = false;
    static final boolean D_VERBOSE = false;
    static final boolean D_SYSUI_HEADLINE = false; // opt-in for System UI stability on all builds
    static final boolean D_SYSUI_INLINE_REPLIES = false; // opt-in: off by default so standalone cards use zero System UI hooks
    static final boolean D_SYSUI_NUDGE_GUS_TEST = false; // opt-in System UI GUS nudge test hook
    static final String D_SYSUI_NUDGE_GUS_TYPE = "nudge_action_gus";
    static final String D_HEADLINE_LIGHTING_PRESET = "off"; // in-app preview only; default off so existing users see no change
    static final boolean D_HEADLINE_GEMINI_LIVE = false; // opt-in System UI AI agent flag for Gemini Live Headline
    static final boolean D_NOW_BAR_AGSL_GLOW = false; // opt-in System UI Now Bar AGSL glow; off so existing behaviour is unchanged
    static final boolean D_NOW_BAR_AGSL_SQUIRCLE = false; // roundrect shader unless the user picks squircle
    static final boolean D_NOW_BAR_AGSL_BLUR = true; // crisp Pass 2 halo; ignored while the glow switch is off
    static final boolean D_HEADLINE_AGSL_GLOW = false; // opt-in System UI Headline pill AGSL glow; off by default
    static final boolean D_HEADLINE_AGSL_SQUIRCLE = false; // roundrect shader on Headline pills unless squircle is chosen
    static final boolean D_HEADLINE_AGSL_BLUR = true; // crisp low-radius halo on Headline pills; ignored while glow is off
    static final boolean D_HEADLINE_GOOGLE_ENERGY = false; // opt-in native ZZLF Google Energy shader on active Headline pills
    static final boolean D_PROACTIVE_ASSISTANCE = false; // opt-in OneUi Pro on-device suggestions
    static final boolean D_BIXBY_WEB_AUTOMATION = false; // opt-in Bixby client web-automation report
    static final boolean D_BIXBY_BROWSER_BRIDGE = false; // opt-in Bixby browser bridge, Bixby only
    static final boolean D_BIXBY_SDEVICE_PERMISSION = false; // opt-in ACCESS_SDEVICE_CONTROL spoof inside Bixby
    static final boolean D_BIXBY_ONEUI_95000 = false; // opt-in One UI 9.5 report inside Bixby
    static final boolean D_BIXBY_S27_MARKET = false; // opt-in Galaxy S27 Ultra market name inside Bixby
    static final boolean D_BIXBY_SBROWSER_CONSENT = false; // opt-in Samsung Internet consent spoof; never silent
    static final boolean D_BIXBY_WEB_AUTO_TRIGGER = false; // opt-in locked WEB_AUTO_TRIGGER receiver
    static final boolean D_PAC_GEMINI_PROVIDER = false; // opt-in PAC GOOGLE / GOOGLE_OPENAI policy
    static final boolean D_OBJECT_ERASER = false; // opt-in for Gallery, Photo Editor & Visual Cloud Core
    static final boolean D_AI_ASSIST_SUITE = false; // opt-in for Writing & Transcript Assist
    static final boolean D_HEALTH_ASSIST = false; // opt-in for Samsung Health Assist
    static final boolean D_NOW_SUITE = false; // opt-in for Now Brief, Now Nudge & Ambient Wallpaper
    static final boolean D_EDGE_GLOW = true; // Galaxy AI screen-edge glow
    static final boolean D_HAPTICS = true; // One UI 9.5 HD haptic feedback
    static final boolean D_SETUP_GUIDE_DISMISSED = false;
    static final boolean D_FF_SEP_BASIC_BOOST = false; // optional sep_basic boost in floating_feature.xml patcher
    static final boolean D_FF_EDGE_PANEL_BOOST = false; // optional Edge panel boost in floating_feature.xml patcher
    static final boolean D_AUTO_CRASH_REPORTS = false; // strictly opt-in anonymous crash reporting
    static final boolean D_LIVE_EFFECT_GS = false; // opt-in 3D Photo Gaussian Splatting mode in Live effect
    static final boolean D_GALLERY_ZOOM_ENHANCER = false; // opt-in Gallery Zoom Enhancer toggle (SPAC/camera zoom gate)
    static final boolean D_GALLERY_LIVE_WALLPAPER = false; // opt-in Gallery Live Wallpapers (Live Effect & Video Wallpaper)
    static final boolean D_SMART_VIEW = false; // opt-in Smart View & Cast unlock (AI-safe mode)
    static final boolean D_EDGE_PANEL = false; // opt-in Edge panel & add-ons unlock (AI-safe mode)
    public static final boolean D_CALL_RECORDING_OTHER_APPS = false; // opt-in CSC call recording unlock (preserves consent/Knox)
    public static final boolean D_GALLERY_SHORTS_COUNTRY = false; // opt-in Gallery Shorts regional gate override
    public static final boolean D_CAMERA_OPEN_GATE = false; // opt-in Camera Open Gate 1920x1440
    public static final boolean D_PRO_SCAN = false; // opt-in Document Scan Pro Scan
    public static final boolean D_GALLERY_SMART_LASSO = false; // opt-in Gallery SUPPORT_SMART_LASSO_AND_ERASER
    public static final boolean D_GALLERY_SEARCH_SUMMARY = false; // opt-in Gallery SUPPORT_SEARCH_RESULT_SUMMARY
    public static final boolean D_BROWSER_DEV_MENU = false; // opt-in Samsung Internet Developer menu
    public static final boolean D_GALLERY_CREATE_MOVIE = false; // opt-in Gallery SUPPORT_CREATE_MOVIE (STORYEDITOR=3)
    public static final boolean D_GALLERY_AI_MENU = false;
    public static final boolean D_VIDEO_TAB = false;
    public static final boolean D_WEATHER_PDE = false; // opt-in Weather ProfileFeaturesInfo.getSupportPDE()
    public static final String PKG_VEX_SCANNER = "com.samsung.android.app.vex.scanner";
    public static final String CSC_VOICE_CALL_CONFIG_RECORDING = "CscFeature_VoiceCall_ConfigRecording";
    public static final String DEFAULT_VOICE_CALL_CONFIG_RECORDING = "RecordingAllowedByMenu";
    static final String[] CALL_RECORDING_TARGETS = {
            "com.samsung.android.app.telephonyui",
            "com.samsung.android.dialer",
            "com.samsung.android.incallui",
            "com.sec.android.app.voicenote",
            "com.samsung.android.callassistant"
    };

    static final String TEST_APP = "uk.localresearch.oneuicheck";
    static final String SELF_TEST_PROCESS_SUFFIX = ":spoofcheck";
    static final String FF_AI_VERSION = "SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION";
    static final String FF_FRAMEWORK_AI_VERSION = "SEC_FLOATING_FEATURE_FRAMEWORK_CONFIG_AI_VERSION";
    static final String FF_DISABLE_NATIVE_AI = "SEC_FLOATING_FEATURE_COMMON_DISABLE_NATIVE_AI";
    static final String FF_COMMON_SUPPORT_GENAI = "SEC_FLOATING_FEATURE_COMMON_SUPPORT_GENAI";
    static final String FF_COMMON_SUPPORT_BIXBY = "SEC_FLOATING_FEATURE_COMMON_SUPPORT_BIXBY";
    static final String FF_COMMON_SUPPORT_STELLA = "SEC_FLOATING_FEATURE_COMMON_SUPPORT_STELLA";
    static final String FF_GENAI_LLM_VERSION = "SEC_FLOATING_FEATURE_GENAI_CONFIG_LLM_VERSION";
    static final String FF_GENAI_FOUNDATION_MODEL = "SEC_FLOATING_FEATURE_GENAI_CONFIG_FOUNDATION_MODEL";
    static final String FF_GENAI_OFFLINE_LLM = "SEC_FLOATING_FEATURE_GENAI_SUPPORT_OFFLINE_LANGUAGEMODEL";
    static final String FF_COMMON_AI_AGENT = "SEC_FLOATING_FEATURE_COMMON_SUPPORT_AI_AGENT";
    static final String PKG_SYSTEMUI = "com.android.systemui";
    static final int GEMINI_LIVE_NOTIFICATION_ID = 100;
    static final int GEMINI_LIVE_ALT_NOTIFICATION_ID = 101;
    static final String PKG_GEMINI_APP = "com.google.android.apps.bard";
    static final String GEMINI_LIVE_CHANNEL_ID = "convmode_notification_channel_id";
    static final String GEMINI_MOBILE_CONTROL_CHANNEL_ID = "mobile_control_channel_id";
    static final String SYSUI_BASIC_RUNE = "com.android.systemui.BasicRune";
    static final String SYSUI_BAR_RUNE = "com.android.systemui.BarRune";
    static final String SYSUI_BAR_STATUS_BAR_HEADLINE = "STATUS_BAR_HEADLINE";
    static final String SYSUI_INITIALIZER = "com.android.systemui.SystemUIInitializer";
    static final String SYSUI_APPLICATION_IMPL =
            "com.android.systemui.application.impl.SystemUIApplicationImpl";
    static final String SYSUI_NOTI_RUNE = "com.android.systemui.NotiRune";
    static final String SYSUI_NOTI_ONGOING_GEMINI_DEMO = "NOTI_ONGOING_GEMINI_DEMO";
    static final String SYSUI_NOTI_ONGOING_ACTIVITY_20271_LOOK = "NOTI_ONGOING_ACTIVITY_20271_LOOK";
    static final String SYSUI_NOTI_ONGOING_ACTIVITY_BIXBY_AUTOMATION_EFFECT =
            "NOTI_ONGOING_ACTIVITY_BIXBY_AUTOMATION_EFFECT";
    static final String SYSUI_NOTI_ONGOING_ACTIVITY_AGENT_EFFECT =
            "NOTI_ONGOING_ACTIVITY_AGENT_EFFECT";
    static final String SYSUI_NOTI_ONGOING_ACTIVITY_AUTOMATION_USING_PRESENCE_EFFECT =
            "NOTI_ONGOING_ACTIVITY_AUTOMATION_USING_PRESENCE_EFFECT";
    static final String SYSUI_ONGOING_ACTIVITY_DATA_HELPER =
            "com.android.systemui.statusbar.phone.ongoingactivity.OngoingActivityDataHelper";
    static final String SYSUI_IS_EXCEPTIONAL_ONGOING_ACTIVITY = "isExceptionalOngoingActivity";
    static final String SYSUI_ALLOWED_ONGOING_LIST_MGR =
            "com.android.systemui.statusbar.notification.AllowedOngoingActivityListManager";
    static final String SYSUI_IS_RON_AGENT_APP = "isRonAgentApp";
    static final String SYSUI_HEADLINE_CHIP_VM =
            "com.android.systemui.headline.ui.viewmodel.HeadlineItemViewModel$HeadlineChipItemViewModel";
    static final String SYSUI_HEADLINE_EFFECT =
            "com.android.systemui.headline.ui.viewmodel.HeadlineEffect";
    static final String SYSUI_GOOGLE_SHADER =
            "com.android.systemui.statusbar.phone.ongoingactivity.AgentAutomationEffect$GoogleShader";
    static final String SYSUI_NUDGE_ENERGY_VIEW =
            "com.android.systemui.statusbar.policy.NudgeEnergyEffectView";
    static final String FF_COMMON_AWESOME_INTEL = "SEC_FLOATING_FEATURE_COMMON_CONFIG_AWESOME_INTELLIGENCE";
    static final String FF_COMMON_SEP_CATEGORY = "SEC_FLOATING_FEATURE_COMMON_CONFIG_SEP_CATEGORY";
    static final String FF_BIXBY_LONG_KEY = "SEC_FLOATING_FEATURE_BIXBY_SUPPORT_LONG_KEY_SERVICE";
    static final String FF_BIXBY_BARGEIN_FUNC = "SEC_FLOATING_FEATURE_BIXBY_CONFIG_BARGEIN_FUNCTION";
    static final String FF_FRAMEWORK_PDC = "SEC_FLOATING_FEATURE_FRAMEWORK_SUPPORT_PERSONALIZED_DATA_CORE";
    static final String FF_FRAMEWORK_NOW_NUDGE = "SEC_FLOATING_FEATURE_FRAMEWORK_CONFIG_NOW_NUDGE_VERSION";
    static final String FF_FRAMEWORK_AI_BRIEF_FOR_UT = "SEC_FLOATING_FEATURE_FRAMEWORK_SUPPORT_AI_BRIEF_FOR_UT";
    static final String FF_SYSUI_BRIEF_NOTIF = "SEC_FLOATING_FEATURE_SYSTEMUI_SUPPORT_BRIEF_NOTIFICATION";
    static final String FF_GENAI_TIME_WEATHER_WALLPAPER = "SEC_FLOATING_FEATURE_GENAI_SUPPORT_TIME_WEATHER_WALLPAPER";
    static final String FF_AUDIO_INTERPRETER = "SEC_FLOATING_FEATURE_AUDIO_CONFIG_INTERPRETER";
    static final String FF_AUDIO_MULTISOURCE_SEPARATOR = "SEC_FLOATING_FEATURE_AUDIO_CONFIG_MULTISOURCE_SEPARATOR";
    static final String FF_VIDEO_CLIPPING_MODE = "SEC_FLOATING_FEATURE_VIDEO_CONFIG_VIDEO_CLIPPING_MODE";
    static final String FF_GENAI_OBJECT_ERASER = "SEC_FLOATING_FEATURE_GENAI_SUPPORT_OBJECT_ERASER";
    static final String FF_GENAI_SHADOW_ERASER = "SEC_FLOATING_FEATURE_GENAI_SUPPORT_SHADOW_ERASER";
    static final String FF_GENAI_REFLECTION_ERASER = "SEC_FLOATING_FEATURE_GENAI_SUPPORT_REFLECTION_ERASER";
    static final String FF_GENAI_SPOT_FIXER = "SEC_FLOATING_FEATURE_GENAI_SUPPORT_SPOT_FIXER";
    static final String FF_GENAI_SMART_LASSO = "SEC_FLOATING_FEATURE_GENAI_SUPPORT_SMART_LASSO";
    static final String FF_GENAI_STYLE_TRANSFER = "SEC_FLOATING_FEATURE_GENAI_SUPPORT_STYLE_TRANSFER";
    static final String FF_GENAI_C2PA = "SEC_FLOATING_FEATURE_GENAI_SUPPORT_C2PA";
    static final String FF_GENAI_MIDAS_PRO = "SEC_FLOATING_FEATURE_GENAI_SUPPORT_MIDAS_PRO";
    static final String FF_GALLERY_PBE = "SEC_FLOATING_FEATURE_GALLERY_CONFIG_PBE";
    static final String FF_GALLERY_BEST_FACE = "SEC_FLOATING_FEATURE_GALLERY_CONFIG_BEST_FACE_MODE";
    static final String FF_SAIV_SUPPORT_AI_REVITAL = "SEC_FLOATING_FEATURE_SAIV_SUPPORT_AI_REVITAL";
    static final String FF_SAIV_CONFIG_AI_REVITAL_VERSION = "SEC_FLOATING_FEATURE_SAIV_CONFIG_AI_REVITAL_VERSION";
    static final String FF_SAIV_CONFIG_MIDAS = "SEC_FLOATING_FEATURE_SAIV_CONFIG_MIDAS";
    static final String FF_SAIV_CONFIG_UPSCALE_CAMERA_ZOOM_ENHANCE_RANGE =
            "SEC_FLOATING_FEATURE_SAIV_CONFIG_UPSCALE_CAMERA_ZOOM_ENHANCE_RANGE";
    static final String FF_GALLERY_LIVEFOCUS_DUAL_BOKEH =
            "SEC_FLOATING_FEATURE_GALLERY_CONFIG_LIVEFOCUS_EFFECT_DUAL_BOKEH";
    static final String FF_GALLERY_ZOOM_TYPE = "SEC_FLOATING_FEATURE_GALLERY_CONFIG_ZOOM_TYPE";
    public static final String FF_GALLERY_STORYEDITOR = "SEC_FLOATING_FEATURE_GALLERY_SUPPORT_STORYEDITOR";
    static final String FF_MMFW_SUPPORT_AI_UPSCALER = "SEC_FLOATING_FEATURE_MMFW_SUPPORT_AI_UPSCALER";
    static final String FF_SAIV_SUPPORT_3DPHOTO = "SEC_FLOATING_FEATURE_SAIV_SUPPORT_3DPHOTO";
    static final String FF_SAIV_SUPPORT_3DPHOTO_VIEW = "SEC_FLOATING_FEATURE_SAIV_SUPPORT_3DPHOTO_VIEW";
    static final String FF_SAIV_SUPPORT_3DPHOTO_GS = "SEC_FLOATING_FEATURE_SAIV_SUPPORT_3DPHOTO_GS";
    static final String FF_LOCKSCREEN_WALLPAPER_STYLE = "SEC_FLOATING_FEATURE_LOCKSCREEN_CONFIG_WALLPAPER_STYLE";
    static final String FF_COMMON_CONFIG_EDGE = "SEC_FLOATING_FEATURE_COMMON_CONFIG_EDGE";
    static final String FF_SYSUI_EDGELIGHTING_FRAME_EFFECT =
            "SEC_FLOATING_FEATURE_SYSTEMUI_CONFIG_EDGELIGHTING_FRAME_EFFECT";
    static final String FF_SMART_VIEW_APP_CAST = "SEC_FLOATING_FEATURE_SMART_VIEW_APP_CAST_SUPPORTED";
    static final String FF_QUICKCONNECT_SUPPORT_D2D = "SEC_FLOATING_FEATURE_QUICKCONNECT_SUPPORT_D2D";
    static final String FF_AUDIO_VOIP_VIA_SMART_VIEW = "SEC_FLOATING_FEATURE_AUDIO_SUPPORT_VOIP_VIA_SMART_VIEW";
    static final String FF_MCF_SUPPORT_CONTINUITY = "SEC_FLOATING_FEATURE_MCF_SUPPORT_CONTINUITY";
    static final String FF_ALLSHARE_CONFIG_VERSION = "SEC_FLOATING_FEATURE_ALLSHARE_CONFIG_VERSION";
    static final String FF_SAMSUNG_SEARCH_SEMANTIC_VERSION = "SEC_FLOATING_FEATURE_SAMSUNG_SEARCH_SEMANTIC_SEARCH_VERSION";
    static final String FF_MSCH_NLSEARCH = "SEC_FLOATING_FEATURE_MSCH_SUPPORT_NLSEARCH";
    static final String FF_VISION_IMAGE_TRANSLATION_OVERLAY = "SEC_FLOATING_FEATURE_VISION_CONFIG_IMAGE_TRANSLATION_OVERLAY_VERSION";
    static final String FF_MMFW_SUPPORT_TARGET_TRACKING = "SEC_FLOATING_FEATURE_MMFW_SUPPORT_TARGET_TRACKING";
    static final String FF_MMFW_SUPPORT_MEDIA_CONTEXT_ANALYZER = "SEC_FLOATING_FEATURE_MMFW_SUPPORT_MEDIA_CONTEXT_ANALYZER";
    static final String FF_MMFW_SUPPORT_VIDEOSERACH = "SEC_FLOATING_FEATURE_MMFW_SUPPORT_VIDEOSERACH";
    static final String FF_MMFW_SUPPORT_VIDEO_SEARCH = "SEC_FLOATING_FEATURE_MMFW_SUPPORT_VIDEO_SEARCH";
    static final String FF_MMFW_SUPPORT_LONGEXPOSURE_EFFECT = "SEC_FLOATING_FEATURE_MMFW_SUPPORT_LONGEXPOSURE_EFFECT";
    static final String FF_MMFW_SUPPORT_PHOTOHDR = "SEC_FLOATING_FEATURE_MMFW_SUPPORT_PHOTOHDR";
    static final String FF_MMFW_SUPPORT_HDR2SDR = "SEC_FLOATING_FEATURE_MMFW_SUPPORT_HDR2SDR";
    static final String FF_MMFW_SUPPORT_HDR2SDR_MAX_8K = "SEC_FLOATING_FEATURE_MMFW_SUPPORT_HDR2SDR_MAX_8K";
    static final String FF_MMFW_SUPPORT_HDR_2_SDR = "SEC_FLOATING_FEATURE_MMFW_SUPPORT_HDR_2_SDR";
    static final String FF_GALLERY_SUPPORT_LOG_CORRECT_COLOR = "SEC_FLOATING_FEATURE_GALLERY_SUPPORT_LOG_CORRECT_COLOR";
    static final String FF_GALLERY_SUPPORT_SPC_LOCATION_POI = "SEC_FLOATING_FEATURE_GALLERY_SUPPORT_SPC_LOCATION_POI";
    static final String FF_GALLERY_SUPPORT_GO_TO_URL = "SEC_FLOATING_FEATURE_GALLERY_SUPPORT_GO_TO_URL";
    static final String FF_VISION_CONFIG_STORYGEN = "SEC_FLOATING_FEATURE_VISION_CONFIG_STORYGEN";
    static final String FF_VISION_CONFIG_SCENE_TEXT_INPAINTING_VERSION = "SEC_FLOATING_FEATURE_VISION_CONFIG_SCENE_TEXT_INPAINTING_VERSION";
    static final String FF_VISION_SUPPORT_AI_MY_FAVORITE_CONTENTS = "SEC_FLOATING_FEATURE_VISION_SUPPORT_AI_MY_FAVORITE_CONTENTS";
    static final String FF_CAMERA_SUPPORT_AIFRC = "SEC_FLOATING_FEATURE_CAMERA_SUPPORT_AIFRC";
    static final String FF_CAMERA_SUPPORT_GALLERY_LR = "SEC_FLOATING_FEATURE_CAMERA_SUPPORT_GALLERY_LR";
    static final String FF_SIP_SUPPORT_EMOJI_SHORTCUT = "SEC_FLOATING_FEATURE_SIP_SUPPORT_EMOJI_SHORTCUT";
    static final String FF_BIXBY_SUPPORT_VOICE_TO_TEXT_MESSAGE = "SEC_FLOATING_FEATURE_BIXBY_SUPPORT_VOICE_TO_TEXT_MESSAGE";
    static final String FF_GENAI_SUPPORT_IMAGE_CLIPPER = "SEC_FLOATING_FEATURE_GENAI_SUPPORT_IMAGE_CLIPPER";
    static final String FF_AUDIO_SUPPORT_MULTI_DEVICE_SOUND = "SEC_FLOATING_FEATURE_AUDIO_SUPPORT_MULTI_DEVICE_SOUND";
    static final String PROP_SYSUI_HEADLINE = "persist.debug.sysui.headline";
    static final String PROP_BLOCK_BIXBY_EFFECT = "persist.debug.block_headlin_bixby_automation_effect";
    static final String PROP_WFD_ENABLE = "persist.debug.wfd.enable";

    static final String[] MIDAS_REQUIRED_TOKENS = {
            "UPSCALE", "UPSCALE_ULTRA", "UPSCALE_CAMERA_ZOOM", "LOWLIGHT", "HDR",
            "DEBLUR", "MULTI_FRAME_DEBLUR", "MOIRE", "DENOISE", "SHADOW",
            "REFLECTION", "UWDC", "FLARE", "FACERESTORATION"
    };
    static final String[] LIVEFOCUS_REQUIRED_TOKENS = {
            "BLUR", "EFFECT", "BIGBOKEH", "PORTRAIT", "RELIGHT", "REFOCUS",
            "LIGHT360", "GENERIC_REFOCUS", "GENERIC_REEDIT", "LIGHT_MAP"
    };
    static final String[] WEATHER_WALLPAPER_TOKENS = {"VIDEO", "GENWEATHER"};
    static final String DEFAULT_ZOOM_ENHANCER_RANGE =
            "CAMERA_GEN_SR_CAPTURE:20-100;DEFAULT:PA3,M3,ON4@20-100|?@20-100";
    static final String URL_REPO = "https://github.com/FranklyCreative/OneUI10-Spoofer-and-Proactive-Smart-Suggestions";
    static final String URL_RELEASES = "https://github.com/FranklyCreative/OneUI10-Spoofer-and-Proactive-Smart-Suggestions/releases";
    static final String URL_LATEST_RELEASE = "https://github.com/FranklyCreative/OneUI10-Spoofer-and-Proactive-Smart-Suggestions/releases/latest";
    static final String URL_LATEST_RELEASE_API = "https://api.github.com/repos/FranklyCreative/OneUI10-Spoofer-and-Proactive-Smart-Suggestions/releases/latest";
    static final String URL_PREVIEW_RELEASES_API = "https://api.github.com/repos/FranklyCreative/OneUI10-Spoofer-and-Proactive-Smart-Suggestions/releases?per_page=20";
    static final String ALLOWED_RELEASE_PREFIX = "https://github.com/FranklyCreative/OneUI10-Spoofer-and-Proactive-Smart-Suggestions/releases/";
    static final String ALLOWED_RELEASE_PREFIX_RENAMED = "https://github.com/FranklyCreative/Features-Unlocker/releases/";
    static final String URL_NEW_ISSUE = "https://github.com/FranklyCreative/OneUI10-Spoofer-and-Proactive-Smart-Suggestions/issues/new";
    static final String URL_PRIVACY_POLICY = "https://frankonedigital.com/features-unlocker/privacy";
    static final String URL_GEMMA_MODEL = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/tree/main";
    static final String URL_KERNELSU = "https://github.com/tiann/KernelSU/releases";
    static final String URL_ONESU = "https://github.com/jonrazta89/OneSU/releases";
    static final String URL_1ROOT = "https://github.com/jonrazta89/1Root-S26/releases";
    static final String URL_MAGISK = "https://github.com/topjohnwu/Magisk/releases";
    static final String URL_ZYGISKNEXT = "https://github.com/Dr-TSNG/ZygiskNext/releases";
    static final String URL_VECTOR = "https://github.com/JingMatrix/Vector/releases";
    static final String URL_LSPOSED = "https://github.com/JingMatrix/LSPosed/releases";
    static final String URL_X_PROFILE = "https://x.com/frankonedigital";
    static final String URL_WEBSITE = "https://frankonedigital.com";

    static final String BROWSER = "com.sec.android.app.sbrowser";
    static final String BROWSER_BETA = BROWSER + ".beta";
    static final String PKG_GOOGLE_APP = "com.google.android.googlequicksearchbox";
    static final String PKG_AGENT_UNDERSTANDER = "com.google.android.apps.agentunderstander";
    static final String META_AGENT_UNDERSTANDER_STUB =
            "com.google.android.apps.agentunderstander.IS_STUB_VERSION";
    static final String PRESET_GEMINI_AGENT = "gemini_agent";

    static final String[] DIAGNOSTIC_PACKAGES = {
            "com.android.systemui",
            "com.samsung.android.app.smartcapture",
            "com.samsung.android.app.memory",
            "com.samsung.android.bixby.agent",
            "com.samsung.android.bixby.wakeup",
            "com.sec.android.app.soundalive",
            "com.sec.android.gallery3d",
            "com.sec.android.mimage.photoretouching",
            "com.samsung.android.photoremasterservice",
            "com.samsung.android.app.sketchbook",
            "com.samsung.android.honeyboard",
            "com.sec.android.app.voicenote",
            "com.samsung.android.intellivoiceservice",
            "com.samsung.android.scs",
            "com.samsung.android.visual.cloudcore",
            "com.samsung.android.aicore",
            "com.sec.android.app.shealth",
            "com.samsung.android.app.dressroom",
            BROWSER, BROWSER_BETA,
            "com.samsung.android.app.telephonyui",
            "com.samsung.android.callassistant",
            "com.samsung.android.incallui",
            "com.samsung.android.app.interpreter",
            "com.sec.android.app.vepreload",
            "com.samsung.android.video",
            "com.samsung.android.rubin.app",
            "com.sec.android.app.camera",
            "com.sec.android.app.clockpackage",
            "com.sec.android.daemonapp",
            "com.samsung.android.goodlock",
            "com.samsung.android.qstuner",
            "com.samsung.android.app.homestar",
            "com.samsung.android.multistar",
            "com.samsung.systemui.lockstar",
            "com.samsung.android.app.tips",
            "com.samsung.android.app.notes",
            "com.samsung.android.voc",
            "com.samsung.android.motionphoto.app",
            "com.samsung.android.liveeffectservice",
            "com.samsung.android.wallpaper.live",
            "com.samsung.android.smartmirroring",
            "com.samsung.android.audioaiservice",
            "com.samsung.android.smartsuggestions",
            "com.samsung.android.pac",
            "com.samsung.android.calendar",
            "com.samsung.android.app.contacts",
            "com.samsung.android.app.galaxyraw",
            "com.samsung.android.imageenhancer",
            "com.samsung.wearable.fit4plugin",
            "com.samsung.android.galaxypremium",
            "com.samsung.accessory.budsunitemgr",
            "com.samsung.android.wallpaper.content.signature.infinity1",
            "com.samsung.android.wallpaper.content.signature.dex_image1",
            "uk.localresearch.oneuicheck",
            "com.tjg.memorygemini",
            "com.eddie.galaxylabs",
            PKG_GOOGLE_APP,
            PKG_AGENT_UNDERSTANDER
    };

    static boolean isSelfTestProcess(String pkg, String process) {
        return PKG.equals(pkg) && process != null && process.endsWith(SELF_TEST_PROCESS_SUFFIX);
    }

    /** Model/device spoofing breaks Camera, Expert RAW, and Galaxy Enhance-X sensor/NPU profile lookups. */
    static boolean shouldSkipModelSpoof(String pkg) {
        return "com.sec.android.app.camera".equals(pkg)
                || "com.samsung.android.app.galaxyraw".equals(pkg)
                || "com.samsung.android.imageenhancer".equals(pkg);
    }

    /**
     * Skip One UI / SEP / SEM_PLATFORM_INT version spoofing inside AI Assist, Photo Assist, Health,
     * Now Suite, and extra Galaxy AI packages so older One UI 3.1-9.0 builds never hit missing
     * Android 17 / One UI 10 framework APIs.
     */
    static boolean shouldSkipVersionSpoof(String pkg) {
        return "com.samsung.android.honeyboard".equals(pkg)
                || "com.sec.android.app.voicenote".equals(pkg)
                || "com.samsung.android.intellivoiceservice".equals(pkg)
                || "com.samsung.android.scs".equals(pkg)
                || "com.samsung.android.visual.cloudcore".equals(pkg)
                || "com.samsung.android.aicore".equals(pkg)
                || "com.sec.android.gallery3d".equals(pkg)
                || "com.sec.android.mimage.photoretouching".equals(pkg)
                || "com.samsung.android.photoremasterservice".equals(pkg)
                || "com.samsung.android.app.sketchbook".equals(pkg)
                || "com.samsung.android.liveeffectservice".equals(pkg)
                || "com.samsung.android.bixby.agent".equals(pkg)
                || "com.samsung.android.bixby.wakeup".equals(pkg)
                || "com.sec.android.app.shealth".equals(pkg)
                || "com.samsung.android.smartsuggestions".equals(pkg)
                || "com.samsung.android.pac".equals(pkg)
                || "com.samsung.android.app.memory".equals(pkg)
                || "com.samsung.android.app.dressroom".equals(pkg)
                || "com.samsung.android.wallpaper.live".equals(pkg)
                || "com.samsung.android.rubin.app".equals(pkg)
                || "com.samsung.android.smartmirroring".equals(pkg)
                || isBrowserDevMenuTarget(pkg)
                || "com.samsung.android.app.telephonyui".equals(pkg)
                || "com.samsung.android.dialer".equals(pkg)
                || "com.samsung.android.callassistant".equals(pkg)
                || "com.samsung.android.incallui".equals(pkg)
                || "com.samsung.android.app.interpreter".equals(pkg)
                || "com.sec.android.app.vepreload".equals(pkg)
                || "com.samsung.android.video".equals(pkg)
                || "com.samsung.android.audioaiservice".equals(pkg)
                || "com.samsung.android.calendar".equals(pkg)
                || "com.samsung.android.app.contacts".equals(pkg)
                || "com.samsung.android.app.galaxyraw".equals(pkg)
                || "com.samsung.android.imageenhancer".equals(pkg)
                || "com.samsung.wearable.fit4plugin".equals(pkg)
                || "com.samsung.android.galaxypremium".equals(pkg)
                || "com.samsung.accessory.budsunitemgr".equals(pkg)
                || "com.samsung.android.app.cocktailbarservice".equals(pkg)
                || "com.samsung.android.app.appsedge".equals(pkg)
                || "com.samsung.android.app.taskedge".equals(pkg)
                || "com.samsung.android.app.clipboardedge".equals(pkg)
                || PKG_VEX_SCANNER.equals(pkg)
                || PKG_GOOGLE_APP.equals(pkg)
                || PKG_AGENT_UNDERSTANDER.equals(pkg);
    }

    /** Google app host for opt-in Galaxy S27 model spoof. Never receives One UI / SEP version spoofing. */
    static boolean isGeminiAgentTarget(String pkg) {
        return PKG_GOOGLE_APP.equals(pkg);
    }

    /** Gemini Understander is never scoped for Samsung floating-feature spoofing. */
    static boolean isAgentUnderstanderPackage(String pkg) {
        return PKG_AGENT_UNDERSTANDER.equals(pkg);
    }

    /**
     * SDK-aware version-spoof guard: on Android < 17 / SDK < 37 (One UI 3.1-9.0 and Port ROMs),
     * also keep SmartCapture (AI Select / Screenshots) in AI-safe mode without spoofing SEM_PLATFORM_INT=190000
     * so screenshots never break while Ask Bixby and AI 20271 remain active.
     */
    static boolean shouldSkipVersionSpoof(String pkg, int realSdkInt) {
        return shouldSkipVersionSpoof(pkg)
                || ("com.samsung.android.app.smartcapture".equals(pkg)
                        && realSdkInt > 0 && realSdkInt < 37);
    }

    /** Smart Capture and Bixby packages that need COMMON_SUPPORT_BIXBY for Ask Bixby (e.g. Galaxy A-series). */
    static boolean isBixbyOrCaptureTarget(String pkg) {
        return "com.samsung.android.app.smartcapture".equals(pkg)
                || "com.samsung.android.bixby.agent".equals(pkg)
                || "com.samsung.android.bixby.wakeup".equals(pkg);
    }

    /** Packages that receive optional Writing Assist, Transcript Assist, SCS, and Bixby AI floating-feature flags. */
    static boolean isAiAssistTarget(String pkg) {
        return "com.samsung.android.honeyboard".equals(pkg)
                || "com.sec.android.app.voicenote".equals(pkg)
                || "com.samsung.android.intellivoiceservice".equals(pkg)
                || "com.samsung.android.scs".equals(pkg)
                || "com.samsung.android.bixby.agent".equals(pkg)
                || "com.samsung.android.bixby.wakeup".equals(pkg);
    }

    /** Gallery, Photo Editor, Photo Remaster, Enhance-X, Creative Studio, Live Effect, Visual Cloud Core, and AI Core receive optional Photo Assist, Remaster & Live Effect flags. */
    static boolean isObjectEraserTarget(String pkg) {
        return "com.sec.android.gallery3d".equals(pkg)
                || "com.sec.android.mimage.photoretouching".equals(pkg)
                || "com.samsung.android.visual.cloudcore".equals(pkg)
                || "com.samsung.android.aicore".equals(pkg)
                || "com.samsung.android.photoremasterservice".equals(pkg)
                || "com.samsung.android.app.sketchbook".equals(pkg)
                || "com.samsung.android.liveeffectservice".equals(pkg)
                || "com.samsung.android.imageenhancer".equals(pkg);
    }

    /** Gallery, Dressroom, and Live Wallpaper packages involved in Gallery Live Wallpapers. */
    static boolean isGalleryLiveWallpaperTarget(String pkg) {
        return "com.sec.android.gallery3d".equals(pkg)
                || "com.samsung.android.app.dressroom".equals(pkg)
                || "com.samsung.android.wallpaper.live".equals(pkg);
    }

    /** Samsung Health receives optional Health Assist floating-feature flags. */
    static boolean isHealthAssistTarget(String pkg) {
        return "com.sec.android.app.shealth".equals(pkg);
    }

    /** Smart Suggestions (PDI), Personal Agent Core (PAC), My Collection, Customization Service, Dressroom, and Live Wallpaper receive optional Now Suite & Wallpaper Weather AI flags. */
    static boolean isNowSuiteTarget(String pkg) {
        return "com.samsung.android.smartsuggestions".equals(pkg)
                || "com.samsung.android.pac".equals(pkg)
                || "com.samsung.android.app.memory".equals(pkg)
                || "com.samsung.android.app.dressroom".equals(pkg)
                || "com.samsung.android.wallpaper.live".equals(pkg)
                || "com.samsung.android.rubin.app".equals(pkg);
    }

    /** Smart Mirroring (Smart View & Cast) receives optional AI-safe Smart View flags and WFD property. */
    static boolean isSmartViewTarget(String pkg) {
        return "com.samsung.android.smartmirroring".equals(pkg);
    }

    /** Edge Panel add-on packages that may receive non-blocking Edge panel flags (never hooks Launcher or Settings). */
    static boolean isEdgePanelTarget(String pkg) {
        return "com.samsung.android.app.cocktailbarservice".equals(pkg)
                || "com.samsung.android.app.appsedge".equals(pkg)
                || "com.samsung.android.app.taskedge".equals(pkg)
                || "com.samsung.android.app.clipboardedge".equals(pkg)
                || PKG_VEX_SCANNER.equals(pkg);
    }

    /**
     * Browser, Call/Telephony/Dialer/InCallUI/CallAssistant, Interpreter, Video Editor, Video Player,
     * and Audio Eraser Galaxy AI targets.
     */
    static boolean isMoreAiTarget(String pkg) {
        return isBrowserDevMenuTarget(pkg)
                || "com.samsung.android.app.telephonyui".equals(pkg)
                || "com.samsung.android.dialer".equals(pkg)
                || "com.samsung.android.callassistant".equals(pkg)
                || "com.samsung.android.incallui".equals(pkg)
                || "com.samsung.android.app.interpreter".equals(pkg)
                || "com.sec.android.app.vepreload".equals(pkg)
                || "com.samsung.android.video".equals(pkg)
                || "com.samsung.android.audioaiservice".equals(pkg);
    }

    /** Phone, Dialer, InCallUI, Voice Recorder, and Call Assistant targets for opt-in CSC call recording. */
    public static boolean isCallRecordingTarget(String pkg) {
        return "com.samsung.android.app.telephonyui".equals(pkg)
                || "com.samsung.android.dialer".equals(pkg)
                || "com.samsung.android.incallui".equals(pkg)
                || "com.sec.android.app.voicenote".equals(pkg)
                || "com.samsung.android.callassistant".equals(pkg);
    }

    /** Pure-Java resolver for SemCscFeature call-recording gate. Never overwrites existing allowed values. */
    public static String resolveCscFeature(String pkg, String key, String origVal, boolean callRecordingOn) {
        if (!callRecordingOn || !isCallRecordingTarget(pkg) || !CSC_VOICE_CALL_CONFIG_RECORDING.equals(key)) {
            return null;
        }
        if (origVal != null
                && (origVal.contains("RecordingAllowed") || origVal.contains("RecordingAllowedByMenu"))) {
            return null;
        }
        return DEFAULT_VOICE_CALL_CONFIG_RECORDING;
    }

    static final String CSC_SCAM = "CscFeature_VoiceCall_ConfigScamDetectionSolution";
    /** Languages named by Samsung's Google scam-detection checks in One UI 9.5. */
    private static final String[] SCAM_LANGUAGES = {
            "en-GB", "en-US", "en-AU", "en-IN", "de-DE", "es-MX", "fr-FR", "fr-CA", "hi-IN", "ja-JP"};

    /** Fills an empty regional value only. A value set by Samsung or the carrier always wins. */
    static String resolveScamSolution(String pkg, String key, String original, String language, String country) {
        if (!CSC_SCAM.equals(key) || !CallGate.SCAM.targets(pkg)) return null;
        if (original != null && !original.trim().isEmpty()) return null;
        String exact = language + "-" + country;
        String close = null;
        for (String tag : SCAM_LANGUAGES) {
            if (tag.equals(exact)) return "google_scam," + tag;
            if (close == null && tag.startsWith(language + "-")) close = tag;
        }
        return close == null ? null : "google_scam," + close;
    }

    /** Samsung call options limited by region. All are off by default and work without an app preset. */
    enum CallGate {
        SCAM("call_scam_region", null, "com.samsung.android.app.telephonyui", "com.samsung.android.dialer",
                "com.samsung.android.incallui", "com.samsung.android.callassistant"),
        GREETING("call_screen_greeting", "CALL_SCREENING_GREETINGS", "com.samsung.android.app.telephonyui"),
        VOICEMAIL("call_voicemail_greeting", "ON_DEVICE_VOICEMAIL_GREETINGS", "com.samsung.android.app.telephonyui");

        final String key, menu;
        final String[] packages;

        CallGate(String key, String menu, String... packages) {
            this.key = key;
            this.menu = menu;
            this.packages = packages;
        }

        boolean targets(String pkg) {
            for (String p : packages) if (p.equals(pkg)) return true;
            return false;
        }

        boolean applies(String pkg, Map<String, ?> prefs) {
            return targets(pkg) && prefs != null && Boolean.TRUE.equals(prefs.get(key));
        }
    }

    /** Preset id -> packages. Order is the order shown in the settings screen. */
    static final Map<String, String[]> PRESETS = new LinkedHashMap<>();
    static final Map<String, String> PRESET_LABELS = new LinkedHashMap<>();
    static final Map<String, Boolean> PRESET_DEFAULTS = new LinkedHashMap<>();
    static {
        add("test", "Test app (One UI version check) - safe", true, TEST_APP);
        add("aiselect", "AI Select / Samsung Capture (Ask Bixby & My Collection)", true,
                "com.samsung.android.app.smartcapture");
        add("goodlock", "Good Lock + modules (QuickStar, Home Up, MultiStar, LockStar)", false,
                "com.samsung.android.goodlock", "com.samsung.android.qstuner",
                "com.samsung.android.app.homestar", "com.samsung.android.multistar",
                "com.samsung.systemui.lockstar");
        add("samsungapps", "Samsung apps (Tips, Notes, Members, Gallery, SoundAlive, Calendar, Contacts, Expert RAW & Wearables)", false,
                "com.samsung.android.app.tips", "com.samsung.android.app.notes",
                "com.samsung.android.voc", "com.sec.android.gallery3d",
                "com.sec.android.app.soundalive", "com.samsung.android.calendar",
                "com.samsung.android.app.contacts", "com.samsung.android.app.galaxyraw",
                "com.samsung.wearable.fit4plugin", "com.samsung.android.galaxypremium",
                "com.samsung.accessory.budsunitemgr");
        add("photoeditor", "Photo Assist, Remaster, Enhance-X & Live Effect (Photo Editor, Remaster, Enhance-X, Sketchbook, Live Effect, Cloud Core, AI Core)", false,
                "com.sec.android.mimage.photoretouching",
                "com.samsung.android.photoremasterservice",
                "com.samsung.android.imageenhancer",
                "com.samsung.android.app.sketchbook",
                "com.samsung.android.liveeffectservice",
                "com.samsung.android.visual.cloudcore",
                "com.samsung.android.aicore");
        add("writing_assist", "Writing Assist (Samsung Keyboard, IntelliVoice & Core Services)", false,
                "com.samsung.android.honeyboard",
                "com.samsung.android.intellivoiceservice",
                "com.samsung.android.scs");
        add("transcript_assist", "Transcript Assist (Samsung Voice Recorder)", false,
                "com.sec.android.app.voicenote");
        add("bixby", "Bixby AI (Agent & Voice Wakeup - AI-safe mode)", false,
                "com.samsung.android.bixby.agent",
                "com.samsung.android.bixby.wakeup");
        add("health_assist", "Health Assist (Samsung Health)", false,
                "com.sec.android.app.shealth");
        add("now_suite", "Now Brief, Now Nudge, Personal Agent, My Collection & Wallpaper Weather AI", false,
                "com.samsung.android.smartsuggestions",
                "com.samsung.android.pac",
                "com.samsung.android.app.memory",
                "com.samsung.android.app.dressroom",
                "com.samsung.android.wallpaper.live",
                "com.samsung.android.rubin.app");
        add("smart_view", "Smart View & Cast (Smart Mirroring - AI-safe mode)", false,
                "com.samsung.android.smartmirroring");
        add("edge_panel", "Edge panel add-ons (Tasks Edge, Clipboard Edge, Apps Edge)", false,
                "com.samsung.android.app.cocktailbarservice",
                "com.samsung.android.app.appsedge",
                "com.samsung.android.app.taskedge",
                "com.samsung.android.app.clipboardedge");
        add("galaxy_ai_more", "Call, Browsing, Interpreter & Video AI", false,
                BROWSER, BROWSER_BETA,
                "com.samsung.android.app.telephonyui",
                "com.samsung.android.dialer",
                "com.samsung.android.callassistant",
                "com.samsung.android.incallui",
                "com.samsung.android.app.interpreter",
                "com.sec.android.app.vepreload",
                "com.samsung.android.video",
                "com.samsung.android.audioaiservice");
        add("camera", "Clock and Weather", true,
                "com.sec.android.app.clockpackage", "com.sec.android.daemonapp");
        add(PRESET_GEMINI_AGENT, "Google app model spoof (Gemini Understander prep)", false,
                PKG_GOOGLE_APP);
        add("samsung_camera", "Samsung Camera (experimental - can crash on some phones/ROMs)", false,
                "com.sec.android.app.camera");
        add("store", "Galaxy Store - may offer apps that won't run", false,
                "com.sec.android.app.samsungapps");
        add("settings", "Settings - RISKY, can crash Settings", false,
                "com.android.settings");
    }

    private static void add(String id, String label, boolean def, String... pkgs) {
        PRESETS.put(id, pkgs);
        PRESET_LABELS.put(id, label);
        PRESET_DEFAULTS.put(id, def);
    }

    /** Never hooked, even if someone ticks them in Vector. */
    static final Set<String> BLOCKED = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "android", "system", "com.android.systemui", "com.android.phone",
            "com.android.settings", "com.samsung.android.settings", "com.sec.android.app.samsungapps",
            "com.samsung.android.spay", "com.samsung.android.samsungpay.gear",
            "com.samsung.android.spayfw", "com.samsung.android.wallet",
            "com.samsung.android.samsungpass",
            "com.google.android.gms", "com.google.android.gsf", "com.android.vending",
            "com.google.android.apps.walletnfcrel", "com.google.android.apps.nbu.paisa.user",
            "com.samsung.android.knox.attestation", "com.samsung.android.knox.containercore",
            "com.samsung.android.kgclient", "com.samsung.android.fmm",
            "com.osp.app.signin", "com.samsung.android.mobileservice",
            "com.sec.android.app.launcher", "com.samsung.android.biometrics.app.setting",
            "com.android.providers.settings", "com.sec.android.soagent",
            "com.wssyncmldm", "com.samsung.android.authfw")));

    static boolean isBlocked(String pkg, String process) {
        if (pkg == null) return true;
        if ((IS_PREVIEW ? MODULE_NAMESPACE : PKG_PREVIEW).equals(pkg)) return true;
        if (BLOCKED.contains(pkg)) return true;
        if (process != null && (process.equals("system_server") || process.equals("android")
                || process.startsWith("com.android.systemui"))) return true;
        return pkg.startsWith("com.samsung.android.knox") || pkg.contains("spay")
                || pkg.startsWith("com.google.android.gms");
    }

    /** Device codenames look like "m3q": lowercase letters, digits, underscore. Blank = keep real. */
    static boolean validDevice(String d) {
        return d != null && d.matches("[a-z0-9_]{1,32}");
    }

    /** Samsung AI version numbers look like 20263 or 20271. */
    static boolean validAiVersion(int v) {
        return v >= 20200 && v <= 20999;
    }

    /** Pure-Java non-destructive CSV token merge preserving existing tokens and order. */
    static String mergeCsvTokens(String existing, String... required) {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        if (existing != null) {
            for (String part : existing.split(",")) {
                String t = part == null ? "" : part.trim();
                if (!t.isEmpty()) out.add(t);
            }
        }
        if (required != null) {
            for (String req : required) {
                String t = req == null ? "" : req.trim();
                if (!t.isEmpty()) out.add(t);
            }
        }
        return String.join(",", out);
    }

    /** Pure-Java non-destructive Edge Panel config merge: strips off/-edge_panel, preserves other tokens, ensures panel. */
    static String mergeEdgePanelConfig(String existing) {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        boolean hasPanel = false;
        if (existing != null) {
            for (String part : existing.split(",")) {
                String t = part == null ? "" : part.trim();
                if (t.isEmpty() || "off".equalsIgnoreCase(t) || "-edge_panel".equalsIgnoreCase(t)) continue;
                if ("panel".equalsIgnoreCase(t)) hasPanel = true;
                out.add(t);
            }
        }
        if (!hasPanel) out.add("panel");
        return String.join(",", out);
    }

    /** True when SEC_FLOATING_FEATURE_COMMON_CONFIG_EDGE disables Edge Panel or omits "panel". */
    static boolean needsEdgePanelBoost(String existing) {
        if (existing == null || existing.trim().isEmpty()) return true;
        boolean hasPanel = false;
        for (String part : existing.split(",")) {
            String t = part == null ? "" : part.trim();
            if ("off".equalsIgnoreCase(t) || "-edge_panel".equalsIgnoreCase(t)) return true;
            if ("panel".equalsIgnoreCase(t)) hasPanel = true;
        }
        return !hasPanel;
    }

    /** True when enum constant name is a Gallery Zoom Enhancer feature flag. */
    static boolean isGalleryZoomEnhancerFeatureName(String name) {
        return "SUPPORT_REMASTER_ZOOM_ENHANCER".equals(name)
                || "SUPPORT_ZOOM_ENHANCER_TIMESTAMP".equals(name);
    }

    /** True when enum constant name is a Gallery Live / Video Wallpaper feature flag. */
    static boolean isGalleryLiveWallpaperFeatureName(String name) {
        return "SUPPORT_LIVE_EFFECT_WALLPAPER".equals(name)
                || "USE_SET_AS_VIDEO_WALLPAPER".equals(name);
    }

    /** True when enum constant name is Gallery's Smart Lasso & Eraser flag. */
    public static boolean isGallerySmartLassoFeatureName(String name) {
        return "SUPPORT_SMART_LASSO_AND_ERASER".equals(name);
    }

    /** True when enum constant name is Gallery's Search Result Summary flag. */
    public static boolean isGallerySearchSummaryFeatureName(String name) {
        return "SUPPORT_SEARCH_RESULT_SUMMARY".equals(name);
    }

    /** Target package for opt-in Samsung Document Scan Pro Scan hook. */
    public static boolean isProScanTarget(String pkg) {
        return PKG_VEX_SCANNER.equals(pkg);
    }

    /** Target package for opt-in Samsung Camera Open Gate hook. */
    public static boolean isCameraOpenGateTarget(String pkg) {
        return "com.sec.android.app.camera".equals(pkg);
    }

    /** Target package for opt-in Samsung Internet Developer menu hook. */
    public static boolean isBrowserDevMenuTarget(String pkg) {
        return BROWSER.equals(pkg) || BROWSER_BETA.equals(pkg);
    }

    /** Target package for opt-in Samsung Weather PDE hook. */
    public static boolean isWeatherPdeTarget(String pkg) {
        return "com.sec.android.daemonapp".equals(pkg);
    }

    /** Pure-Java resolver for Samsung SemFloatingFeature AI overrides. Returns null when not overridden. */
    static Object resolveFloatingFeature(String methodName, String key, int aiVersion) {
        return resolveFloatingFeature(methodName, key, aiVersion, true, false, false, false, false,
                null, null, false, false, false, false);
    }

    /** Extended pure-Java resolver supporting AI version and optional Photo Assist / Object Eraser flags. */
    static Object resolveFloatingFeature(String methodName, String key, int aiVersion,
                                         boolean aiVersionOn, boolean objectEraserOn, String pkg) {
        return resolveFloatingFeature(methodName, key, aiVersion, aiVersionOn, objectEraserOn, false, false, false,
                pkg, null, false, false, false, false);
    }

    /** Pure-Java resolver supporting AI version, Photo Assist / Object Eraser, and Writing / Transcript Assist flags. */
    static Object resolveFloatingFeature(String methodName, String key, int aiVersion,
                                         boolean aiVersionOn, boolean objectEraserOn, boolean aiAssistOn, String pkg) {
        return resolveFloatingFeature(methodName, key, aiVersion, aiVersionOn, objectEraserOn, aiAssistOn, false, false,
                pkg, null, false, false, false, false);
    }

    /** Full pure-Java resolver supporting AI version, Photo Assist, Writing/Transcript/Bixby Assist, Health Assist, Now Suite, and More AI flags. */
    static Object resolveFloatingFeature(String methodName, String key, int aiVersion,
                                         boolean aiVersionOn, boolean objectEraserOn, boolean aiAssistOn,
                                         boolean healthAssistOn, boolean nowSuiteOn, String pkg) {
        return resolveFloatingFeature(methodName, key, aiVersion, aiVersionOn, objectEraserOn, aiAssistOn,
                healthAssistOn, nowSuiteOn, pkg, null, false, false, false, false);
    }

    /** Pure-Java resolver including real-result CSV merging, Live Effect GS, Zoom Enhancer, and Smart View. */
    static Object resolveFloatingFeature(String methodName, String key, int aiVersion,
                                         boolean aiVersionOn, boolean objectEraserOn, boolean aiAssistOn,
                                         boolean healthAssistOn, boolean nowSuiteOn, String pkg,
                                         Object realResult, boolean liveEffectGsOn,
                                         boolean zoomEnhancerOn, boolean smartViewOn) {
        return resolveFloatingFeature(methodName, key, aiVersion, aiVersionOn, objectEraserOn, aiAssistOn,
                healthAssistOn, nowSuiteOn, pkg, realResult, liveEffectGsOn, zoomEnhancerOn, smartViewOn, false);
    }

    /** Complete pure-Java resolver including real-result CSV merging, Live Effect GS, Zoom Enhancer, Smart View, and Gallery Live Wallpapers. */
    static Object resolveFloatingFeature(String methodName, String key, int aiVersion,
                                         boolean aiVersionOn, boolean objectEraserOn, boolean aiAssistOn,
                                         boolean healthAssistOn, boolean nowSuiteOn, String pkg,
                                         Object realResult, boolean liveEffectGsOn,
                                         boolean zoomEnhancerOn, boolean smartViewOn,
                                         boolean galleryLiveWallpaperOn) {
        return resolveFloatingFeature(methodName, key, aiVersion, aiVersionOn, objectEraserOn, aiAssistOn,
                healthAssistOn, nowSuiteOn, pkg, realResult, liveEffectGsOn, zoomEnhancerOn, smartViewOn,
                galleryLiveWallpaperOn, false);
    }

    /** Full pure-Java resolver including Edge panel add-on support. */
    static Object resolveFloatingFeature(String methodName, String key, int aiVersion,
                                         boolean aiVersionOn, boolean objectEraserOn, boolean aiAssistOn,
                                         boolean healthAssistOn, boolean nowSuiteOn, String pkg,
                                         Object realResult, boolean liveEffectGsOn,
                                         boolean zoomEnhancerOn, boolean smartViewOn,
                                         boolean galleryLiveWallpaperOn, boolean edgePanelOn) {
        return resolveFloatingFeature(methodName, key, aiVersion, aiVersionOn, objectEraserOn, aiAssistOn,
                healthAssistOn, nowSuiteOn, pkg, realResult, liveEffectGsOn, zoomEnhancerOn, smartViewOn,
                galleryLiveWallpaperOn, edgePanelOn, false);
    }

    /** Complete pure-Java resolver including Edge panel and opt-in Gallery Create Movie (STORYEDITOR=3). */
    static Object resolveFloatingFeature(String methodName, String key, int aiVersion,
                                         boolean aiVersionOn, boolean objectEraserOn, boolean aiAssistOn,
                                         boolean healthAssistOn, boolean nowSuiteOn, String pkg,
                                         Object realResult, boolean liveEffectGsOn,
                                         boolean zoomEnhancerOn, boolean smartViewOn,
                                         boolean galleryLiveWallpaperOn, boolean edgePanelOn,
                                         boolean galleryCreateMovieOn) {
        if (methodName == null || key == null) return null;
        if (galleryCreateMovieOn && "com.sec.android.gallery3d".equals(pkg) && FF_GALLERY_STORYEDITOR.equals(key)) {
            if ("getInt".equals(methodName)) return Integer.valueOf(3);
            if ("getString".equals(methodName)) return "3";
            return null;
        }
        if (aiVersionOn) {
            if (FF_AI_VERSION.equals(key) || FF_FRAMEWORK_AI_VERSION.equals(key)) {
                if ("getInt".equals(methodName)) return Integer.valueOf(aiVersion);
                if ("getString".equals(methodName)) return String.valueOf(aiVersion);
                return null;
            }
            if (FF_DISABLE_NATIVE_AI.equals(key)) {
                if ("getBoolean".equals(methodName)) return Boolean.FALSE;
                if ("getString".equals(methodName)) return "FALSE";
                return null;
            }
            if (FF_COMMON_SUPPORT_GENAI.equals(key) || FF_COMMON_SUPPORT_STELLA.equals(key)) {
                if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                if ("getString".equals(methodName)) return "TRUE";
                return null;
            }
            if (isBixbyOrCaptureTarget(pkg)) {
                if (FF_COMMON_SUPPORT_BIXBY.equals(key) || FF_GENAI_SUPPORT_IMAGE_CLIPPER.equals(key)) {
                    if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                    if ("getString".equals(methodName)) return "TRUE";
                    return null;
                }
            }
            if ("com.sec.android.app.soundalive".equals(pkg) && FF_AUDIO_SUPPORT_MULTI_DEVICE_SOUND.equals(key)) {
                if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                if ("getString".equals(methodName)) return "TRUE";
                return null;
            }
            if ("com.samsung.android.app.notes".equals(pkg) && FF_VISION_IMAGE_TRANSLATION_OVERLAY.equals(key)) {
                if ("getInt".equals(methodName)) return Integer.valueOf(5);
                if ("getString".equals(methodName)) return "5";
                return null;
            }
            if ("com.samsung.android.app.galaxyraw".equals(pkg)) {
                if (FF_COMMON_SUPPORT_BIXBY.equals(key) || FF_GENAI_C2PA.equals(key)) {
                    if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                    if ("getString".equals(methodName)) return "TRUE";
                    return null;
                }
            }
            if ("com.samsung.accessory.budsunitemgr".equals(pkg)) {
                if (FF_COMMON_AI_AGENT.equals(key) || FF_COMMON_SUPPORT_BIXBY.equals(key)) {
                    if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                    if ("getString".equals(methodName)) return "TRUE";
                    return null;
                }
            }
            if ("com.samsung.android.imageenhancer".equals(pkg) && FF_VIDEO_CLIPPING_MODE.equals(key)) {
                if ("getString".equals(methodName)) return "NPU,unifiedclipper,foundational_segmentation";
                return null;
            }
            if ("com.samsung.android.app.contacts".equals(pkg)) {
                if (FF_COMMON_SUPPORT_BIXBY.equals(key) || FF_FRAMEWORK_PDC.equals(key)) {
                    if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                    if ("getString".equals(methodName)) return "TRUE";
                    return null;
                }
                if (FF_GENAI_LLM_VERSION.equals(key)) {
                    if ("getString".equals(methodName)) return "0.81";
                    return null;
                }
                if (FF_COMMON_SEP_CATEGORY.equals(key)) {
                    if ("getString".equals(methodName)) return "sep_basic";
                    return null;
                }
                if (FF_VIDEO_CLIPPING_MODE.equals(key)) {
                    if ("getString".equals(methodName)) return "NPU,unifiedclipper,foundational_segmentation";
                    return null;
                }
                if (FF_COMMON_AWESOME_INTEL.equals(key)) {
                    if ("getString".equals(methodName)) return "";
                    if ("getBoolean".equals(methodName)) return Boolean.FALSE;
                    if ("getInt".equals(methodName)) return Integer.valueOf(0);
                    return null;
                }
            }
            if (isMoreAiTarget(pkg)) {
                if (isBrowserDevMenuTarget(pkg)) {
                    if (FF_FRAMEWORK_AI_BRIEF_FOR_UT.equals(key)) {
                        if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                        if ("getString".equals(methodName)) return "TRUE";
                        return null;
                    }
                    if (FF_VISION_IMAGE_TRANSLATION_OVERLAY.equals(key)) {
                        if ("getInt".equals(methodName)) return Integer.valueOf(5);
                        if ("getString".equals(methodName)) return "5";
                        return null;
                    }
                    if (FF_COMMON_SEP_CATEGORY.equals(key)) {
                        if ("getString".equals(methodName)) return "sep_basic";
                        return null;
                    }
                }
                if (FF_AUDIO_INTERPRETER.equals(key)) {
                    if ("getInt".equals(methodName)) return Integer.valueOf(1);
                    if ("getString".equals(methodName)) return "1";
                    return null;
                }
                if (FF_GENAI_LLM_VERSION.equals(key)) {
                    if ("getString".equals(methodName)) return "0.81";
                    return null;
                }
                if (FF_GENAI_FOUNDATION_MODEL.equals(key)) {
                    if ("getString".equals(methodName)) return "3B";
                    return null;
                }
                if (FF_COMMON_AI_AGENT.equals(key)) {
                    if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                    if ("getString".equals(methodName)) return "TRUE";
                    return null;
                }
                if (FF_AUDIO_MULTISOURCE_SEPARATOR.equals(key)) {
                    if ("getString".equals(methodName)) return "{FastScanning_6, SourceSeparator_4, Version_1.3.0}";
                    return null;
                }
                if (FF_VIDEO_CLIPPING_MODE.equals(key)) {
                    if ("getString".equals(methodName)) return "NPU,unifiedclipper,foundational_segmentation";
                    return null;
                }
                if (FF_COMMON_AWESOME_INTEL.equals(key)) {
                    if ("getString".equals(methodName)) return "";
                    if ("getBoolean".equals(methodName)) return Boolean.FALSE;
                    if ("getInt".equals(methodName)) return Integer.valueOf(0);
                    return null;
                }
                if (FF_MMFW_SUPPORT_TARGET_TRACKING.equals(key)
                        || FF_MMFW_SUPPORT_MEDIA_CONTEXT_ANALYZER.equals(key)
                        || FF_MMFW_SUPPORT_VIDEOSERACH.equals(key)
                        || FF_MMFW_SUPPORT_VIDEO_SEARCH.equals(key)
                        || FF_MMFW_SUPPORT_LONGEXPOSURE_EFFECT.equals(key)
                        || FF_MMFW_SUPPORT_PHOTOHDR.equals(key)
                        || FF_MMFW_SUPPORT_HDR2SDR.equals(key)
                        || FF_MMFW_SUPPORT_HDR2SDR_MAX_8K.equals(key)
                        || FF_MMFW_SUPPORT_HDR_2_SDR.equals(key)
                        || FF_CAMERA_SUPPORT_AIFRC.equals(key)
                        || FF_BIXBY_SUPPORT_VOICE_TO_TEXT_MESSAGE.equals(key)
                        || FF_AUDIO_SUPPORT_MULTI_DEVICE_SOUND.equals(key)) {
                    if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                    if ("getString".equals(methodName)) return "TRUE";
                    return null;
                }
                if (FF_VISION_CONFIG_STORYGEN.equals(key)) {
                    if ("getString".equals(methodName)) return "RECAP";
                    return null;
                }
            }
        }
        if ((galleryLiveWallpaperOn || objectEraserOn) && isGalleryLiveWallpaperTarget(pkg)) {
            if (FF_SAIV_SUPPORT_3DPHOTO.equals(key) || FF_SAIV_SUPPORT_3DPHOTO_VIEW.equals(key)) {
                if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                if ("getString".equals(methodName)) return "TRUE";
                return null;
            }
            if (FF_LOCKSCREEN_WALLPAPER_STYLE.equals(key)) {
                if ("getString".equals(methodName)) {
                    String cur = realResult instanceof String ? (String) realResult : null;
                    return nowSuiteOn
                            ? mergeCsvTokens(cur, WEATHER_WALLPAPER_TOKENS)
                            : mergeCsvTokens(cur, "VIDEO");
                }
                return null;
            }
        }
        if ((objectEraserOn || liveEffectGsOn || zoomEnhancerOn) && isObjectEraserTarget(pkg)) {
            if (objectEraserOn) {
                if ("com.samsung.android.imageenhancer".equals(pkg) && FF_VIDEO_CLIPPING_MODE.equals(key)) {
                    if ("getString".equals(methodName)) return "NPU,unifiedclipper,foundational_segmentation";
                    return null;
                }
                if (FF_GENAI_OBJECT_ERASER.equals(key)
                        || FF_GENAI_SHADOW_ERASER.equals(key)
                        || FF_GENAI_REFLECTION_ERASER.equals(key)
                        || FF_GENAI_SPOT_FIXER.equals(key)
                        || FF_GENAI_SMART_LASSO.equals(key)
                        || FF_GENAI_STYLE_TRANSFER.equals(key)
                        || FF_GENAI_C2PA.equals(key)
                        || FF_GENAI_MIDAS_PRO.equals(key)
                        || FF_GALLERY_PBE.equals(key)
                        || FF_SAIV_SUPPORT_AI_REVITAL.equals(key)
                        || FF_MMFW_SUPPORT_AI_UPSCALER.equals(key)
                        || FF_SAIV_SUPPORT_3DPHOTO.equals(key)
                        || FF_SAIV_SUPPORT_3DPHOTO_VIEW.equals(key)
                        || FF_MMFW_SUPPORT_TARGET_TRACKING.equals(key)
                        || FF_MMFW_SUPPORT_MEDIA_CONTEXT_ANALYZER.equals(key)
                        || FF_MMFW_SUPPORT_VIDEOSERACH.equals(key)
                        || FF_MMFW_SUPPORT_VIDEO_SEARCH.equals(key)
                        || FF_MMFW_SUPPORT_LONGEXPOSURE_EFFECT.equals(key)
                        || FF_MMFW_SUPPORT_PHOTOHDR.equals(key)
                        || FF_MMFW_SUPPORT_HDR2SDR.equals(key)
                        || FF_MMFW_SUPPORT_HDR2SDR_MAX_8K.equals(key)
                        || FF_MMFW_SUPPORT_HDR_2_SDR.equals(key)
                        || FF_GALLERY_SUPPORT_LOG_CORRECT_COLOR.equals(key)
                        || FF_GALLERY_SUPPORT_SPC_LOCATION_POI.equals(key)
                        || FF_GALLERY_SUPPORT_GO_TO_URL.equals(key)
                        || FF_VISION_SUPPORT_AI_MY_FAVORITE_CONTENTS.equals(key)
                        || FF_CAMERA_SUPPORT_AIFRC.equals(key)
                        || FF_CAMERA_SUPPORT_GALLERY_LR.equals(key)
                        || FF_GENAI_SUPPORT_IMAGE_CLIPPER.equals(key)) {
                    if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                    if ("getString".equals(methodName)) return "TRUE";
                    return null;
                }
                if (FF_VISION_CONFIG_STORYGEN.equals(key)) {
                    if ("getString".equals(methodName)) return "RECAP";
                    return null;
                }
                if (FF_VISION_CONFIG_SCENE_TEXT_INPAINTING_VERSION.equals(key)) {
                    if ("getString".equals(methodName)) return "V1";
                    return null;
                }
                if (FF_GALLERY_BEST_FACE.equals(key)) {
                    if ("getString".equals(methodName)) return "GENIMAGE";
                    return null;
                }
                if (FF_SAIV_CONFIG_AI_REVITAL_VERSION.equals(key)) {
                    if ("getString".equals(methodName)) return "1.9,4";
                    return null;
                }
                if (FF_SAIV_CONFIG_MIDAS.equals(key)) {
                    if ("getString".equals(methodName)) {
                        String cur = realResult instanceof String ? (String) realResult : null;
                        return mergeCsvTokens(cur, MIDAS_REQUIRED_TOKENS);
                    }
                    return null;
                }
                if (FF_GALLERY_LIVEFOCUS_DUAL_BOKEH.equals(key)) {
                    if ("getString".equals(methodName)) {
                        String cur = realResult instanceof String ? (String) realResult : null;
                        return mergeCsvTokens(cur, LIVEFOCUS_REQUIRED_TOKENS);
                    }
                    return null;
                }
                if (FF_GALLERY_ZOOM_TYPE.equals(key)) {
                    if ("getString".equals(methodName)) {
                        String cur = realResult instanceof String ? ((String) realResult).trim() : "";
                        return cur.isEmpty() ? "ZOOM_2K" : null;
                    }
                    return null;
                }
                if (FF_GENAI_LLM_VERSION.equals(key)) {
                    if ("getString".equals(methodName)) return "0.81";
                    return null;
                }
                if (FF_GENAI_FOUNDATION_MODEL.equals(key)) {
                    if ("getString".equals(methodName)) return "3B";
                    return null;
                }
            }
            if ((objectEraserOn || liveEffectGsOn) && FF_SAIV_SUPPORT_3DPHOTO_GS.equals(key)) {
                if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                if ("getString".equals(methodName)) return "TRUE";
                return null;
            }
            if (zoomEnhancerOn && FF_SAIV_CONFIG_UPSCALE_CAMERA_ZOOM_ENHANCE_RANGE.equals(key)) {
                if ("getString".equals(methodName)) return DEFAULT_ZOOM_ENHANCER_RANGE;
                return null;
            }
        }
        if (aiAssistOn && isAiAssistTarget(pkg)) {
            boolean isHoneyboard = "com.samsung.android.honeyboard".equals(pkg);
            if (FF_GENAI_LLM_VERSION.equals(key)) {
                if ("getString".equals(methodName)) return "0.81";
                return null;
            }
            if (!isHoneyboard && FF_GENAI_FOUNDATION_MODEL.equals(key)) {
                if ("getString".equals(methodName)) return "3B";
                return null;
            }
            if ((!isHoneyboard && FF_GENAI_OFFLINE_LLM.equals(key))
                    || FF_COMMON_AI_AGENT.equals(key)
                    || FF_COMMON_SUPPORT_GENAI.equals(key)
                    || FF_SIP_SUPPORT_EMOJI_SHORTCUT.equals(key)) {
                if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                if ("getString".equals(methodName)) return "TRUE";
                return null;
            }
            if (FF_COMMON_AWESOME_INTEL.equals(key)) {
                if ("getString".equals(methodName)) return "";
                if ("getBoolean".equals(methodName)) return Boolean.FALSE;
                if ("getInt".equals(methodName)) return Integer.valueOf(0);
                return null;
            }
            if ("com.sec.android.app.voicenote".equals(pkg) && FF_AUDIO_MULTISOURCE_SEPARATOR.equals(key)) {
                if ("getString".equals(methodName)) return "{FastScanning_6, SourceSeparator_4, Version_1.3.0}";
                return null;
            }
            if ("com.sec.android.app.voicenote".equals(pkg) && FF_GENAI_C2PA.equals(key)) {
                if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                if ("getString".equals(methodName)) return "TRUE";
                return null;
            }
            if ("com.samsung.android.bixby.agent".equals(pkg)
                    || "com.samsung.android.bixby.wakeup".equals(pkg)) {
                if (FF_COMMON_SUPPORT_BIXBY.equals(key)
                        || FF_BIXBY_LONG_KEY.equals(key)
                        || FF_FRAMEWORK_PDC.equals(key)
                        || FF_BIXBY_SUPPORT_VOICE_TO_TEXT_MESSAGE.equals(key)) {
                    if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                    if ("getString".equals(methodName)) return "TRUE";
                    return null;
                }
                if (FF_COMMON_SEP_CATEGORY.equals(key)) {
                    if ("getString".equals(methodName)) return "sep_basic";
                    return null;
                }
                if (FF_BIXBY_BARGEIN_FUNC.equals(key)) {
                    if ("getInt".equals(methodName)) return Integer.valueOf(2);
                    if ("getString".equals(methodName)) return "2";
                    return null;
                }
            }
        }
        if (healthAssistOn && isHealthAssistTarget(pkg)) {
            if (FF_GENAI_LLM_VERSION.equals(key)) {
                if ("getString".equals(methodName)) return "0.81";
                return null;
            }
            if (FF_GENAI_FOUNDATION_MODEL.equals(key)) {
                if ("getString".equals(methodName)) return "3B";
                return null;
            }
            if (FF_COMMON_SUPPORT_GENAI.equals(key)
                    || FF_FRAMEWORK_PDC.equals(key)
                    || FF_GENAI_OFFLINE_LLM.equals(key)
                    || FF_FRAMEWORK_AI_BRIEF_FOR_UT.equals(key)
                    || FF_GENAI_C2PA.equals(key)) {
                if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                if ("getString".equals(methodName)) return "TRUE";
                return null;
            }
            if (FF_COMMON_AWESOME_INTEL.equals(key)) {
                if ("getString".equals(methodName)) return "";
                if ("getBoolean".equals(methodName)) return Boolean.FALSE;
                if ("getInt".equals(methodName)) return Integer.valueOf(0);
                return null;
            }
        }
        if (nowSuiteOn && isNowSuiteTarget(pkg)) {
            if (FF_FRAMEWORK_NOW_NUDGE.equals(key)) {
                if ("getInt".equals(methodName)) return Integer.valueOf(2);
                if ("getString".equals(methodName)) return "2";
                return null;
            }
            if (FF_SAMSUNG_SEARCH_SEMANTIC_VERSION.equals(key)) {
                if ("getInt".equals(methodName)) return Integer.valueOf(510);
                if ("getString".equals(methodName)) return "510";
                return null;
            }
            if (FF_VISION_IMAGE_TRANSLATION_OVERLAY.equals(key)) {
                if ("getInt".equals(methodName)) return Integer.valueOf(5);
                if ("getString".equals(methodName)) return "5";
                return null;
            }
            if (FF_FRAMEWORK_PDC.equals(key)
                    || FF_SYSUI_BRIEF_NOTIF.equals(key)
                    || FF_FRAMEWORK_AI_BRIEF_FOR_UT.equals(key)
                    || FF_GENAI_OFFLINE_LLM.equals(key)
                    || FF_COMMON_SUPPORT_GENAI.equals(key)
                    || FF_COMMON_AI_AGENT.equals(key)
                    || FF_MSCH_NLSEARCH.equals(key)
                    || FF_GENAI_C2PA.equals(key)
                    || FF_VISION_SUPPORT_AI_MY_FAVORITE_CONTENTS.equals(key)) {
                if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                if ("getString".equals(methodName)) return "TRUE";
                return null;
            }
            if (FF_GENAI_LLM_VERSION.equals(key)) {
                if ("getString".equals(methodName)) return "0.81";
                return null;
            }
            if (FF_GENAI_FOUNDATION_MODEL.equals(key)) {
                if ("getString".equals(methodName)) return "3B";
                return null;
            }
            if (FF_COMMON_SEP_CATEGORY.equals(key)) {
                if ("getString".equals(methodName)) return "sep_basic";
                return null;
            }
            if (FF_GENAI_TIME_WEATHER_WALLPAPER.equals(key)) {
                if ("getString".equals(methodName)) return "V7";
                return null;
            }
            if (FF_LOCKSCREEN_WALLPAPER_STYLE.equals(key)) {
                if ("getString".equals(methodName)) {
                    String cur = realResult instanceof String ? (String) realResult : null;
                    return mergeCsvTokens(cur, WEATHER_WALLPAPER_TOKENS);
                }
                return null;
            }
            if (FF_VIDEO_CLIPPING_MODE.equals(key)) {
                if ("getString".equals(methodName)) return "NPU,unifiedclipper,foundational_segmentation";
                return null;
            }
            if (FF_COMMON_AWESOME_INTEL.equals(key)) {
                if ("getString".equals(methodName)) return "";
                if ("getBoolean".equals(methodName)) return Boolean.FALSE;
                if ("getInt".equals(methodName)) return Integer.valueOf(0);
                return null;
            }
        }
        if (smartViewOn && isSmartViewTarget(pkg)) {
            if (FF_SMART_VIEW_APP_CAST.equals(key)
                    || FF_QUICKCONNECT_SUPPORT_D2D.equals(key)
                    || FF_AUDIO_VOIP_VIA_SMART_VIEW.equals(key)) {
                if ("getBoolean".equals(methodName)) return Boolean.TRUE;
                if ("getString".equals(methodName)) return "TRUE";
                return null;
            }
            if (FF_MCF_SUPPORT_CONTINUITY.equals(key)) {
                int current = 0;
                if (realResult instanceof Number) {
                    current = ((Number) realResult).intValue();
                } else if (realResult instanceof String) {
                    try { current = Integer.parseInt(((String) realResult).trim()); } catch (NumberFormatException ignored) {}
                }
                int target = Math.max(current, 15);
                if ("getInt".equals(methodName)) return Integer.valueOf(target);
                if ("getString".equals(methodName)) return String.valueOf(target);
                return null;
            }
            if (FF_ALLSHARE_CONFIG_VERSION.equals(key)) {
                if ("getString".equals(methodName)) {
                    String cur = realResult instanceof String ? ((String) realResult).trim() : "";
                    if (cur.isEmpty() || "NONE".equalsIgnoreCase(cur)) return "DMC_ONLY";
                    return null;
                }
                return null;
            }
        }
        if (edgePanelOn && isEdgePanelTarget(pkg)) {
            if (FF_COMMON_CONFIG_EDGE.equals(key)) {
                if ("getString".equals(methodName)) {
                    String real = realResult instanceof String ? (String) realResult : null;
                    if (needsEdgePanelBoost(real)) {
                        return mergeEdgePanelConfig(real);
                    }
                    return null;
                }
                return null;
            }
            if (FF_SYSUI_EDGELIGHTING_FRAME_EFFECT.equals(key)) {
                if ("getString".equals(methodName)) {
                    String cur = realResult instanceof String ? ((String) realResult).trim() : "";
                    return cur.isEmpty() ? "frame_effect" : null;
                }
                return null;
            }
        }
        return null;
    }

    /** Pure-Java resolver for Smart View system-property overrides inside Smart Mirroring. */
    static Object resolveSmartViewProp(String methodName, String key, boolean smartViewEnabled) {
        if (!smartViewEnabled || methodName == null || key == null) return null;
        if (PROP_WFD_ENABLE.equals(key)) {
            if ("getInt".equals(methodName)) return Integer.valueOf(1);
            if ("getLong".equals(methodName)) return Long.valueOf(1L);
            if ("getBoolean".equals(methodName)) return Boolean.TRUE;
            if ("get".equals(methodName)) return "1";
        }
        return null;
    }

    /** Pure-Java resolver for Samsung Headline system-property overrides inside System UI. */
    static Object resolveHeadlineProp(String methodName, String key, boolean headlineEnabled) {
        if (!headlineEnabled || methodName == null || key == null) return null;
        if (PROP_SYSUI_HEADLINE.equals(key)) {
            if ("getBoolean".equals(methodName)) return Boolean.TRUE;
            if ("get".equals(methodName)) return "true";
            return null;
        }
        if (PROP_BLOCK_BIXBY_EFFECT.equals(key)) {
            if ("getBoolean".equals(methodName)) return Boolean.FALSE;
            if ("get".equals(methodName)) return "false";
            return null;
        }
        return null;
    }

    /** Pure-Java resolver for Samsung Headline SemFloatingFeature AI_VERSION inside System UI. */
    static Object resolveHeadlineFloatingFeature(String methodName, String key, boolean headlineEnabled, int aiVersion) {
        return resolveHeadlineFloatingFeature(methodName, key, headlineEnabled, false, aiVersion);
    }

    /** Pure-Java resolver for Samsung Headline AI_VERSION and Now Brief notification flag inside System UI. */
    static Object resolveHeadlineFloatingFeature(String methodName, String key,
                                                 boolean headlineEnabled, boolean nowSuiteEnabled, int aiVersion) {
        return resolveHeadlineFloatingFeature(methodName, key, headlineEnabled, nowSuiteEnabled, false, aiVersion, null);
    }

    /** Pure-Java resolver for System UI Samsung Headline, Now Brief notifications, and Edge Panel flags. */
    static Object resolveHeadlineFloatingFeature(String methodName, String key,
                                                 boolean headlineEnabled, boolean nowSuiteEnabled,
                                                 boolean edgePanelEnabled, int aiVersion, Object realResult) {
        return resolveHeadlineFloatingFeature(methodName, key, headlineEnabled, nowSuiteEnabled,
                edgePanelEnabled, aiVersion, realResult, false);
    }

    /**
     * Pure-Java resolver for System UI Headline flags, including the opt-in Gemini Live
     * {@code SEC_FLOATING_FEATURE_COMMON_SUPPORT_AI_AGENT} override. Applies whenever the opt-in
     * Gemini Live switch is enabled (even when Headline is enabled natively via Permanent Unlocks).
     * Callers must keep this inside {@code com.android.systemui}.
     */
    static Object resolveHeadlineFloatingFeature(String methodName, String key,
                                                 boolean headlineEnabled, boolean nowSuiteEnabled,
                                                 boolean edgePanelEnabled, int aiVersion, Object realResult,
                                                 boolean geminiLiveEnabled) {
        if ((!headlineEnabled && !nowSuiteEnabled && !edgePanelEnabled && !geminiLiveEnabled)
                || methodName == null || key == null) return null;
        if (geminiLiveEnabled && FF_COMMON_AI_AGENT.equals(key)) {
            if ("getBoolean".equals(methodName)) return Boolean.TRUE;
            if ("getString".equals(methodName)) return "TRUE";
            return null;
        }
        if ((headlineEnabled || geminiLiveEnabled) && FF_AI_VERSION.equals(key)) {
            int effective = aiVersion >= D_AI_VERSION ? aiVersion : D_AI_VERSION;
            if ("getInt".equals(methodName)) return Integer.valueOf(effective);
            if ("getString".equals(methodName)) return String.valueOf(effective);
            return null;
        }
        if ((headlineEnabled || nowSuiteEnabled) && FF_SYSUI_BRIEF_NOTIF.equals(key)) {
            if ("getBoolean".equals(methodName)) return Boolean.TRUE;
            if ("getString".equals(methodName)) return "TRUE";
            return null;
        }
        if (edgePanelEnabled && FF_COMMON_CONFIG_EDGE.equals(key)) {
            if ("getString".equals(methodName)) {
                String real = realResult instanceof String ? (String) realResult : null;
                return needsEdgePanelBoost(real) ? mergeEdgePanelConfig(real) : null;
            }
            return null;
        }
        if (edgePanelEnabled && FF_SYSUI_EDGELIGHTING_FRAME_EFFECT.equals(key)) {
            if ("getString".equals(methodName)) {
                String cur = realResult instanceof String ? ((String) realResult).trim() : "";
                return cur.isEmpty() ? "frame_effect" : null;
            }
            return null;
        }
        return null;
    }

    /** Normalises a saved Headline lighting preset. Unknown values fall back to off. */
    static String normalizeHeadlineLightingPreset(String raw) {
        if (raw == null) return D_HEADLINE_LIGHTING_PRESET;
        String key = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if ("nudge".equals(key) || "nowbar".equals(key) || "google_headline".equals(key)
                || "guiding_light".equals(key) || "google_nudge".equals(key) || "off".equals(key)) {
            return key;
        }
        return D_HEADLINE_LIGHTING_PRESET;
    }

    static boolean isHeadlineLightingPreset(String raw) {
        if (raw == null) return false;
        String key = raw.trim().toLowerCase(java.util.Locale.ROOT);
        return "off".equals(key) || "nudge".equals(key) || "nowbar".equals(key)
                || "google_headline".equals(key) || "guiding_light".equals(key)
                || "google_nudge".equals(key);
    }

    static String normalizeGusNudgeType(String raw) {
        if (raw == null) return D_SYSUI_NUDGE_GUS_TYPE;
        String key = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if ("nudge_recall_gus".equals(key) || "nudge_action_gus".equals(key)) return key;
        return D_SYSUI_NUDGE_GUS_TYPE;
    }

    static boolean isGusNudgeType(String raw) {
        if (raw == null) return false;
        String key = raw.trim().toLowerCase(java.util.Locale.ROOT);
        return "nudge_action_gus".equals(key) || "nudge_recall_gus".equals(key);
    }

    /**
     * Honest PAC Gemini readiness copy. Native SCS_AI migration needs AI_VERSION 20271.
     * Google providers still need a key typed in PAC. This hook is unverified on-device.
     */
    static String describePacGeminiReadiness(boolean installed, String versionName,
                                             String aiVersion, boolean hookOn) {
        StringBuilder sb = new StringBuilder();
        if (!installed) {
            sb.append("Personal Agent Core (com.samsung.android.pac) is not installed. ");
            sb.append("The Google provider hook stays idle. ");
        } else {
            String ver = versionName == null || versionName.trim().isEmpty() ? "installed" : versionName.trim();
            sb.append("PAC ").append(ver).append(" is installed. ");
            if ("1.0.00.75".equals(ver)) {
                sb.append("This matches the 1.0.00.75 runtime that contains GeminiNative and Gemini OpenAI. ");
            } else {
                sb.append("Class names can differ from 1.0.00.75, so the hook leaves PAC unchanged if signatures do not match. ");
            }
        }
        String ai = aiVersion == null ? "" : aiVersion.trim();
        if ("20271".equals(ai) || ai.startsWith("20271")) {
            sb.append("AI_VERSION is 20271, so SCS_AI can migrate from ARCANE natively. ");
        } else {
            sb.append("SCS_AI auto-migration from ARCANE needs AI_VERSION 20271. Current AI_VERSION is ")
                    .append(ai.isEmpty() ? "unavailable" : ai).append(". ");
        }
        if (hookOn) {
            sb.append("The opt-in hook is on. Tick com.samsung.android.pac in Vector, then restart PAC. ");
        } else {
            sb.append("The opt-in hook is off. ");
        }
        sb.append("GOOGLE and GOOGLE_OPENAI still need an API key you type in PAC. OneUi Pro stores no PAC key. ");
        sb.append("This hook has not been verified on a phone yet.");
        return sb.toString();
    }

    /**
     * True when a notification matches the One UI 9.5 Gemini Live ongoing activity that
     * System UI promotes into Headline: Google app, id 100, channel convmode_notification_channel_id.
     */
    static boolean isGeminiLiveHeadlineNotification(String pkg, int id, String channelId) {
        return PKG_GOOGLE_APP.equals(pkg)
                && id == GEMINI_LIVE_NOTIFICATION_ID
                && GEMINI_LIVE_CHANNEL_ID.equals(channelId);
    }

    /** True for ZZLF NotificationEntry.GEMINI_NOTIF_IDS ({100, 101}). */
    static boolean isGeminiLiveOngoingId(int id) {
        return id == GEMINI_LIVE_NOTIFICATION_ID || id == GEMINI_LIVE_ALT_NOTIFICATION_ID;
    }

    /** Matches Google Live ongoing notifications (id 100 or 101 on convmode_notification_channel_id). */
    static boolean isGeminiOngoingNotification(String pkg, int id, String channelId) {
        return PKG_GOOGLE_APP.equals(pkg)
                && isGeminiLiveOngoingId(id)
                && GEMINI_LIVE_CHANNEL_ID.equals(channelId);
    }

    /** Packages guaranteed to resolve to AgentAutomationEffect.Type.GOOGLE_SHADER when Gemini Live is on. */
    static boolean isGeminiRonAgentPackage(String pkg) {
        return PKG_GOOGLE_APP.equals(pkg) || PKG_GEMINI_APP.equals(pkg);
    }

    /**
     * Pure-Java matcher for System UI {@code isExceptionalOngoingActivity}. Every field must be
     * present. Other notifications stay unmatched so the original method can run.
     */
    static boolean isGeminiLiveExceptionalOngoing(boolean sbnPresent, String pkg, int id,
                                                  boolean rankingPresent, boolean channelPresent,
                                                  String channelId) {
        return sbnPresent && rankingPresent && channelPresent
                && isGeminiOngoingNotification(pkg, id, channelId);
    }

    /**
     * Google {@code mobile_control_channel_id} is listed in System UI Gemini channel IDs, but it
     * does not drive the Headline pill. Only {@code convmode_notification_channel_id} does.
     */
    static boolean isGeminiMobileControlNotification(String pkg, String channelId) {
        return PKG_GOOGLE_APP.equals(pkg) && GEMINI_MOBILE_CONTROL_CHANNEL_ID.equals(channelId);
    }

    static boolean shouldForceSysUiGeminiDemo(boolean headlineEnabled, boolean geminiLiveEnabled) {
        return shouldOverrideSysUiAiAgent(headlineEnabled, geminiLiveEnabled);
    }

    /** Headline hook already forces the Bixby automation block prop off; mirror that on NotiRune. */
    static boolean shouldForceSysUiBixbyAutomationEffect(boolean headlineEnabled) {
        return headlineEnabled;
    }

    /** Forces ZZLF NotiRune agent/presence effect flags when Headline, Gemini Live, or Google Energy is enabled. */
    static boolean shouldForceSysUiAgentEffects(boolean headlineEnabled,
                                                boolean geminiLiveEnabled,
                                                boolean googleEnergyEnabled) {
        return headlineEnabled || geminiLiveEnabled || googleEnergyEnabled;
    }

    /**
     * System UI *Rune classes (NotiRune -> BarRune -> BasicRune -> LsRune) call
     * DeviceType.isFbeSupported() -> ActivityThread.getApplication() inside <clinit>.
     * Never touch any *Rune static field until ActivityThread has a bound Application.
     */
    static boolean canTouchSystemUiRunes(boolean hasBoundApplication) {
        return hasBoundApplication;
    }

    /** True when native System UI NudgeEnergyEffectView should use Google/Gemini 4-colour AGSL. */
    static boolean shouldForceNudgeGoogleColors(boolean googleEnergyOn, boolean gusTestOn) {
        return googleEnergyOn || gusTestOn;
    }

    /** True when the GUS nudge test hook should inject via Ranking.getNudgeActions (Notification.Action). */
    static boolean gusInjectsActionNudges(String gusType) {
        return !"nudge_recall_gus".equals(normalizeGusNudgeType(gusType));
    }

    /** True when the GUS nudge test hook should inject via Ranking.getTextNudges (Notification.Action). */
    static boolean gusInjectsTextNudges(String gusType) {
        return "nudge_recall_gus".equals(normalizeGusNudgeType(gusType));
    }

    /** Pure-Java gate deciding whether SysUiReplyHooks should install any hooks in System UI. */
    static boolean anySysUiFeatureEnabled(boolean headlineOn, boolean nowSuiteOn, boolean edgePanelOn,
                                          boolean inlineRepliesOn, boolean proactiveOn, boolean gusTestOn,
                                          boolean geminiLiveOn, boolean nowBarGlowOn,
                                          boolean headlineAgslGlowOn, boolean headlineGoogleEnergyOn) {
        return headlineOn || nowSuiteOn || edgePanelOn || inlineRepliesOn || proactiveOn
                || gusTestOn || geminiLiveOn || nowBarGlowOn || headlineAgslGlowOn
                || headlineGoogleEnergyOn;
    }

    /**
     * True when the System UI Gemini Live flag override should be requested.
     * Works independently of the optional Headline hook switch so Permanent Unlocks users
     * can enable Gemini Live in Headline without forcing extra Headline property hooks.
     */
    static boolean shouldOverrideSysUiAiAgent(boolean headlineEnabled, boolean geminiLiveEnabled) {
        return geminiLiveEnabled;
    }

    /** Read-only summary for the Gemini Live in Headline readiness row. */
    static String describeGeminiLiveHeadlineReadiness(boolean headlineHookOn, boolean geminiLiveOn,
                                                      boolean listenerGranted, Boolean liveNotificationPresent) {
        StringBuilder sb = new StringBuilder();
        if (shouldOverrideSysUiAiAgent(headlineHookOn, geminiLiveOn)) {
            sb.append("Gemini Live in Headline is on");
            if (headlineHookOn) {
                sb.append(" alongside the Headline hook");
            } else {
                sb.append(" (works with native Headline or Permanent unlocks even while the Headline hook is off)");
            }
            sb.append(", so System UI will be asked for ")
                    .append(FF_COMMON_AI_AGENT)
                    .append(", NotiRune.NOTI_ONGOING_GEMINI_DEMO, NOTI_ONGOING_ACTIVITY_AGENT_EFFECT, ")
                    .append("AllowedOngoingActivityListManager.isRonAgentApp, and the Google Live ongoing-activity match. ");
        } else {
            sb.append("Gemini Live in Headline is off. ")
                    .append(FF_COMMON_AI_AGENT).append(" is not requested. ");
        }
        if (!listenerGranted) {
            sb.append("Notification access is not granted, so the Google Live notification cannot be checked. ");
        } else if (liveNotificationPresent == null) {
            sb.append("Notification access is granted, but the listener is not connected yet. ");
        } else if (Boolean.TRUE.equals(liveNotificationPresent)) {
            sb.append("Google currently has an active Live notification (id 100, channel ")
                    .append(GEMINI_LIVE_CHANNEL_ID).append("). ");
        } else {
            sb.append("No active Google Live notification with id 100 on channel ")
                    .append(GEMINI_LIVE_CHANNEL_ID).append(" was found. ");
        }
        sb.append("The separate gemini_agent Google app model spoof is for Gemini Understander prep and does not control the Headline pill. ");
        sb.append("com.samsung.android.pac has no Headline or Now Bar hooks and is not used here.");
        return sb.toString();
    }

    /** Separate read-only diagnostic. This channel does not drive the Headline pill. */
    static String describeGeminiMobileControlDiagnostic(boolean listenerGranted, Boolean mobileControlPresent) {
        if (!listenerGranted) {
            return "Notification access is not granted, so mobile_control_channel_id cannot be checked. "
                    + "This channel does not drive the Headline pill.";
        }
        if (mobileControlPresent == null) {
            return "Notification access is granted, but the listener is not connected yet. "
                    + "mobile_control_channel_id does not drive the Headline pill.";
        }
        if (Boolean.TRUE.equals(mobileControlPresent)) {
            return "Google currently has an active notification on mobile_control_channel_id. "
                    + "This channel does not drive the Headline pill. Only id 100 on convmode_notification_channel_id does.";
        }
        return "No active Google notification on mobile_control_channel_id was found. "
                + "This channel does not drive the Headline pill.";
    }

    // Independently opted in. The "any scoped app" fallback cannot activate these.
    enum AppGate {
        DAILY_BRIEF("pac_daily_brief", "now_suite", "com.samsung.android.smartsuggestions",
                "com.samsung.android.smartsuggestions.featureconfig.rune.Rune", "getSUPPORT_PAC_DAILY_BRIEF"),
        AUDIO("brief_audio", "now_suite", "com.samsung.android.smartsuggestions",
                "com.samsung.android.smartsuggestions.featureconfig.rune.Rune", "getSUPPORT_AI_SUGGESTION_LISTEN_BRIEF"),
        WEATHER("brief_weather", "now_suite", "com.samsung.android.smartsuggestions",
                "com.samsung.android.smartsuggestions.featureconfig.rune.Rune", "getSUPPORT_4x2_WIDGET_WEATHER_INFO"),
        SCROLL("brief_scroll", "now_suite", "com.samsung.android.smartsuggestions",
                "com.samsung.android.smartsuggestions.featureconfig.rune.Rune", "getSUPPORT_AI_SUGGESTION_SCROLL_TO_WIDGET"),
        SCHEDULE("voice_schedule", "transcript_assist", "com.sec.android.app.voicenote",
                "com.sec.android.app.voicenote.common.util.VoiceNoteFeature", "isSupportScheduleRecording");

        final String key, preset, pkg, owner, method;
        AppGate(String key, String preset, String pkg, String owner, String method) {
            this.key = key;
            this.preset = preset;
            this.pkg = pkg;
            this.owner = owner;
            this.method = method;
        }

        boolean applies(String target, boolean presetOn, boolean suiteOn, Map<String, ?> prefs) {
            return presetOn && suiteOn && pkg.equals(target) && preset.equals(presetFor(target))
                    && prefs != null && Boolean.TRUE.equals(prefs.get(key));
        }
    }

    static String presetFor(String pkg) {
        for (Map.Entry<String, String[]> e : PRESETS.entrySet()) {
            for (String p : e.getValue()) if (p.equals(pkg)) return e.getKey();
        }
        return null;
    }

    /** "100000" -> "10.0", "90500" -> "9.5" */
    static String pretty(int oneui) {
        if (oneui <= 0) return "?";
        int major = oneui / 10000;
        int minor = (oneui % 10000) / 100;
        return major + "." + (minor % 10 == 0 ? String.valueOf(minor / 10) : String.valueOf(minor));
    }

    private static final String[] MODEL_PARTS = {
            "", "system.", "vendor.", "odm.", "product.", "system_ext.", "bootimage.", "system_dlkm.", "vendor_dlkm."
    };
    private static final String[] MARKETNAME_PARTS = {
            "", "system.", "vendor.", "odm.", "product."
    };

    /** Builds the complete system-property override map (pure Java for JVM unit tests). */
    static Map<String, String> buildPropertyOverrides(
            int oneui, int sep, boolean modelOn, String model, String device, String marketName, String product) {
        Map<String, String> out = new LinkedHashMap<>();
        out.put("ro.build.version.oneui", String.valueOf(oneui));
        out.put("ro.build.version.sep", String.valueOf(sep));
        if (!modelOn) return out;
        String m = model == null ? "" : model.trim();
        if (m.length() > 0) {
            for (String part : MODEL_PARTS) out.put("ro.product." + part + "model", m);
            out.put("ro.boot.em.model", m);
            out.put("ro.product.model_for_attestation", m);
        }
        String d = device == null ? "" : device.trim();
        if (d.length() > 0 && validDevice(d)) {
            for (String part : MODEL_PARTS) out.put("ro.product." + part + "device", d);
            out.put("ro.product.device_for_attestation", d);
        }
        String mn = marketName == null ? "" : marketName.trim();
        if (mn.length() > 0) {
            for (String part : MARKETNAME_PARTS) out.put("ro.product." + part + "marketname", mn);
            out.put("ro.config.marketing_name", mn);
        }
        String pr = product == null ? "" : product.trim();
        if (pr.length() > 0 && validDevice(pr)) {
            for (String part : MODEL_PARTS) out.put("ro.product." + part + "name", pr);
            out.put("ro.product.name_for_attestation", pr);
        }
        return out;
    }
}
