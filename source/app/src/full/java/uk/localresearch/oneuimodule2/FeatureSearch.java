package uk.localresearch.oneuimodule2;

import java.util.*;
import static uk.localresearch.oneuimodule2.AppTopic.*;

/** Only public setting names are indexed. Never index user-entered values, keys or diagnostics. */
final class FeatureSearch {
    final AppTopic group;
    final String title, key, extras, terms, section;
    static final String GALLERY_MORE="More Gallery features";
    static final String GALLERY_HELP="Settings and help";
    static final String CALL_MENU = "Call features";
    static final String GALAXY_TOOLS = "Galaxy Labs features";
    static final String ALERT = "_ui_update_alerts";
    private static void tool(String section, String title, String key, String terms) {
        new FeatureSearch(TOOLS, title, key, terms, section);
    }
    private static final List<FeatureSearch> INDEX = new ArrayList<>();
    private FeatureSearch(AppTopic group, String title, String key, String extras) {
        this(group, title, key, extras, null);
    }
    private FeatureSearch(AppTopic group, String title, String key, String extras, String section) {
        this.section=section;
        this.group=group;
        this.title=title;
        this.key=key;
        this.extras=extras;
        // Samsung Internet shares a legacy group with Phone. Only index its own terms.
        String category = Config.K_BROWSER_DEV_MENU.equals(key) ? "" : group.title;
        this.terms=normalize(title+" "+extras+" "+category+(section==null ? "" : " "+section));
        INDEX.add(this);
    }
    static {
        String setup="Setup & verification", diagnostics="Diagnostics & maintenance";
        tool(setup,"Getting started",null,"installation install how to steps tour guide animations walkthrough vector lsposed root grant superuser bakasu");
        tool(setup,"Check my setup",null,"working compatibility review guide root shizuku vector installed practice recovery report galaxy glasses restart history");
        tool(setup,"Setup overview",null,"status");
        tool(setup,"Setup guide",null,"instructions");
        tool(setup,"Gemini setup helper",null,"troubleshoot ask help");
        tool(setup,"Setup & downloads",null,"shizuku vector lsposed galaxy labs download eddie kernelsu onesu 1root jonrazta89 magisk gemma gemini key root managers hook frameworks companion");
        tool(setup,"Managed apps",null,"scope");
        tool(setup,"Companion apps",null,"versions");
        tool(setup,"Device compatibility",null,"support");
        tool(setup,"Verify module",null,"status active");
        tool(diagnostics,"Diagnostics & bug report",null,"report issue");
        tool(diagnostics,"Module logs",null,"errors");
        tool(diagnostics,"Detailed logging",Config.K_VERBOSE,"verbose");
        tool(diagnostics,"Restart managed apps",null,"force stop");
        tool("Crash reports & privacy","Automatic crash reports",Config.K_AUTO_CRASH_REPORTS,"");
        tool("Settings backup & restore","Backup settings (JSON)",null,"export");
        tool("Settings backup & restore","Restore settings (JSON)",null,"import");
        tool("Settings backup & restore","Reset to safe defaults",null,"reset factory defaults");
        tool("Haptics","Theme",null,"light dark display night appearance colours mode");
        tool("Haptics","App language",null,"language locale translation");
        tool("Haptics","HD linear-motor haptics",Config.K_HAPTICS,"touch vibration feedback");
        tool("Haptics","Test haptics showcase",null,"test vibration");
        tool("Haptics","December snow",null,"snow winter flakes appearance");
        String about=Config.IS_PREVIEW ? "Preview" : "Updates & about";
        tool(about,"Check for updates",null,"github version");
        tool(about,"Automatic update alerts",ALERT,"notifications");
        tool(about,"Buy Me a Coffee",null,"tip support donate");
        tool(about,"About OneUi Pro",null,"credits cipher");
        new FeatureSearch(SYSTEM,"Permanent unlocks",null,"saved");
        new FeatureSearch(SYSTEM,"Smart Replies",null,"suggestions");
        new FeatureSearch(SYSTEM,"Smart View & Cast",null,"mirror");
        new FeatureSearch(SYSTEM,"Edge panel",null,"");
        new FeatureSearch(SYSTEM,"Galaxy AI configuration",null,"xml patch");
        new FeatureSearch(SYSTEM,"Torch fix",null,"flashlight");
        new FeatureSearch(COLLECTION,"Provider",null,"ai provider gemini api key model my collection");
        preset(SELECT,"Enable AI Select & Ask Bixby","aiselect","smart capture screenshot");
        preset(SELECT,"Bixby AI & Voice Wakeup","bixby","wake up");
        new FeatureSearch(SELECT,"Check root access",null,"su bakasu onesu permission");
        new FeatureSearch(SELECT,"Run advanced check",null,"bixby setup onboarding");
        new FeatureSearch(CALLS,CALL_MENU,null,"samsung phone call assist live translate record call " +
                "quick panel whatsapp voip scam detection scamguard scam guard start checking for scams " +
                "voice phishing caller device voicemail call screening greetings");
        new FeatureSearch(BETA,GALAXY_TOOLS,null,"galaxy labs data to use personal data intelligence pdi " +
                "content credentials camera voice recorder c2pa visual cloud core hearing care buds " +
                "weather destination flashlight health perimenopause alarms clock");
        preset(CALLS,"Enable Call, Browsing, Interpreter & Video AI","galaxy_ai_more","audio eraser translate");
        new FeatureSearch(CALLS,"Record calls in other apps (CSC)",Config.K_CALL_RECORDING_OTHER_APPS,"call recording voip");
        new FeatureSearch(CALLS,"Scam detection and caller check",Config.CallGate.SCAM.key,"region csc fake call");
        new FeatureSearch(CALLS,"Call screening greeting",Config.CallGate.GREETING.key,"region");
        new FeatureSearch(CALLS,"Voicemail greeting",Config.CallGate.VOICEMAIL.key,"region");
        new FeatureSearch(CALLS,"Samsung Internet developer menu",Config.K_BROWSER_DEV_MENU,"browser beta samsung internet debug");
        new FeatureSearch(GALLERY,"Shorts button",Config.K_GALLERY_AI_MENU,"gallery selection menu bottom toolbar");
        new FeatureSearch(GALLERY,"Gen video tab",Config.K_VIDEO_TAB,"generative video genvideo");
        new FeatureSearch(GALLERY,"Photo Assist",Config.K_OBJECT_ERASER,"remaster best face object eraser");
        new FeatureSearch(GALLERY,"3D Live effect",Config.K_LIVE_EFFECT_GS,"3 d depth", GALLERY_MORE);
        new FeatureSearch(GALLERY,"Shorts region override",Config.K_GALLERY_SHORTS_COUNTRY,"country", GALLERY_MORE);
        new FeatureSearch(GALLERY,"Live wallpapers",Config.K_GALLERY_LIVE_WALLPAPER,"video wallpaper", GALLERY_MORE);
        new FeatureSearch(GALLERY,"Zoom Enhancer",Config.K_GALLERY_ZOOM_ENHANCER,"zoom enhance", GALLERY_MORE);
        new FeatureSearch(GALLERY,"Smart Lasso & Eraser",Config.K_GALLERY_SMART_LASSO,"", GALLERY_MORE);
        new FeatureSearch(GALLERY,"Search result summary",Config.K_GALLERY_SEARCH_SUMMARY,"");
        new FeatureSearch(GALLERY,"Create Movie (experimental)",Config.K_GALLERY_CREATE_MOVIE,"studio story editor", GALLERY_MORE);
        new FeatureSearch(CAMERA,"Enable ProScan",Config.K_PRO_SCAN,"pro scan document scanner pdf");
        new FeatureSearch(CAMERA,"Open Gate",Config.K_CAMERA_OPEN_GATE,"opengate torch 4:3 1920 1440 30 fps");
        new FeatureSearch(CAMERA,"Auto portrait in Photo mode",Config.K_AUTO_PORTRAIT,"portrait effect background blur bokeh people humans pets cats dogs");
        new FeatureSearch(CAMERA,"24 fps in Portrait video",Config.K_PORTRAIT_24,"24fps frame rate rear fhd");
        new FeatureSearch(CAMERA,"Cinematic look in Portrait video",BetaSupport.CINEMA,"cinema rear fhd 24 fps hdr");
        new FeatureSearch(GALLERY,"Create video",null,"gemini arrange offline create from photos shorts and gen video");
        new FeatureSearch(GALLERY,"Restart Gallery and Photo Editor",null,"refresh apply");
        new FeatureSearch(GALLERY,"Gen video settings",null,"samsung",GALLERY_HELP);
        new FeatureSearch(GALLERY,"Recompose",null,"move photo adjust", GALLERY_HELP);
        new FeatureSearch(GALLERY,"Home screen video",null,"wallpaper loop", GALLERY_MORE);
        new FeatureSearch(GEMINI,"Enable Samsung Headline hook",Config.K_SYSUI_HEADLINE,"pill ongoing notification now bar");
        new FeatureSearch(GEMINI,"Headline lighting preview",Config.K_HEADLINE_LIGHTING_PRESET,"nudge now bar google headline glow guiding light gus");
        new FeatureSearch(GEMINI,"GUS nudge test hook",Config.K_SYSUI_NUDGE_GUS_TEST,"nudge_action_gus nudge_recall_gus SmartReplyNudge");
        new FeatureSearch(GEMINI,"Gemini Live in Headline",Config.K_HEADLINE_GEMINI_LIVE,"ai agent floating feature live notification google shader automation energy");
        new FeatureSearch(GEMINI,"Now Bar AGSL glow",Config.K_NOW_BAR_AGSL_GLOW,"now bar shader roundrect squircle agsl glow");
        new FeatureSearch(GEMINI,"Headline pill AGSL glow (test)",Config.K_HEADLINE_AGSL_GLOW,"headline pill status bar shader roundrect squircle agsl glow test ai agent");
        new FeatureSearch(GEMINI,"Google Energy glow (Gemini & Nudge)",Config.K_HEADLINE_GOOGLE_ENERGY,"google shader automation energy effect view gemini animation headline nudge");
        preset(GEMINI,"Google app model spoof","gemini_agent","gemini understander agentunderstander google app sm-s958b");
        new FeatureSearch(GEMINI,"Gemini Understander readiness",null,"stub personal context sdk 37.2 googlequicksearchbox");
        new FeatureSearch(WRITING,"Enable Writing, Transcript & Bixby AI",Config.K_AI_ASSIST_SUITE,"");
        preset(WRITING,"Writing Assist (Keyboard, SCS & IntelliVoice)","writing_assist","");
        preset(WRITING,"Transcript Assist (Voice Recorder)","transcript_assist","transcription");
        new FeatureSearch(WRITING,"Scheduled recording",Config.AppGate.SCHEDULE.key,"schedule");
        new FeatureSearch(BRIEF,BriefPage.TITLE,null,"notification summary digest highlights whatsapp telegram reminder");
        new FeatureSearch(BRIEF,"Enable Now Suite AI",Config.K_NOW_SUITE,"nudge ambient wallpaper");
        new FeatureSearch(BRIEF,"PAC Daily Brief",Config.AppGate.DAILY_BRIEF.key,"personal agent core");
        new FeatureSearch(BRIEF,"Weather Personal Data Engine (PDE)",Config.K_WEATHER_PDE,"");
        new FeatureSearch(BRIEF,"Audio brief",Config.AppGate.AUDIO.key,"listen");
        new FeatureSearch(BRIEF,"Weather in the 4×2 widget",Config.AppGate.WEATHER.key,"4x2");
        new FeatureSearch(BRIEF,"Scroll to the selected card",Config.AppGate.SCROLL.key,"widget");
        new FeatureSearch(HEALTH,"Enable Health Assist AI",Config.K_HEALTH_ASSIST,"energy score");
        for (HealthShortcut page : HealthShortcut.values())
            new FeatureSearch(HEALTH, page.title, null, page.searchTerms);
        new FeatureSearch(BETA,"Galaxy S27 wallpapers",null,"infinity dex");
        new FeatureSearch(BETA,"Proactive Assistance (OneUi Pro)",Config.K_PROACTIVE_ASSISTANCE,"on-device suggestions allowlist quick panel");
        new FeatureSearch(BETA,"Connect Gemini API key",null,"gemini api key studio proactive chips");
        new FeatureSearch(BETA,"Bixby web automation unlock",Config.K_BIXBY_WEB_AUTOMATION,"sbrowser automation");
        new FeatureSearch(BETA,"Bixby browser bridge",Config.K_BIXBY_BROWSER_BRIDGE,"sdevicecontrol web automation 5.0.20.14");
        new FeatureSearch(BETA,"PAC Gemini provider unlock",Config.K_PAC_GEMINI_PROVIDER,"google openai personal agent");
        new FeatureSearch(SETTINGS,"Galaxy AI edge glow",Config.K_EDGE_GLOW,"sparkles effects");
        new FeatureSearch(SETTINGS,"Enable Galaxy AI version spoof",Config.K_AI_VERSION_ON,"target");
        new FeatureSearch(SETTINGS,"One UI 10 system features",Config.K_FEATURES,"version");
        new FeatureSearch(SETTINGS,"System property & getprop hooks",Config.K_GETPROP,"");
        new FeatureSearch(SETTINGS,"Spoof device model",Config.K_MODEL_ON,"identity");
        preset(OTHER,"Standalone Spoof Check App","test","companion");
        preset(OTHER,"Clock & Weather","camera","alarm");
        preset(OTHER,"Good Lock & Modules","goodlock","quickstar home up multistar lockstar");
        preset(OTHER,"Samsung Apps","samsungapps","tips notes members soundalive calendar expert raw");
        preset(OTHER,"Smart View & Cast (AI-safe)","smart_view","mirroring");
        preset(OTHER,"Edge panel add-ons (AI-safe)","edge_panel","clipboard");
    }

    private static void preset(AppTopic group,String title,String id,String extras) {
        new FeatureSearch(group,title,Config.K_PRESET_PREFIX+id,extras);
    }

    boolean on(Map<String,?> values) {
        if (key == null) return false;
        if (Config.K_HEALTH_ASSIST.equals(key) && Boolean.TRUE.equals(values.get(Config.K_PRESET_PREFIX+"health_assist"))) return true;
        if (Config.K_NOW_SUITE.equals(key) && Boolean.TRUE.equals(values.get(Config.K_PRESET_PREFIX+"now_suite"))) return true;
        if (Config.K_HAPTICS.equals(key) && !values.containsKey(key)) return Config.D_HAPTICS;
        if (values.get(key) instanceof Boolean) return Boolean.TRUE.equals(values.get(key));
        if (key.startsWith(Config.K_PRESET_PREFIX)) return Boolean.TRUE.equals(Config.PRESET_DEFAULTS.get(key.substring(Config.K_PRESET_PREFIX.length())));
        return key.equals(Config.K_EDGE_GLOW) || key.equals(Config.K_FEATURES) || key.equals(Config.K_GETPROP) || key.equals(Config.K_AI_VERSION_ON);
    }

    private static String normalize(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}]+"," ").trim();
    }

    static List<FeatureSearch> all() { return Collections.unmodifiableList(INDEX); }

    // Only public feature names participate. Never use typed searches to train or persist suggestions.
    private static String canonical(String s) {
        return s.replace("wide gate","open gate")
                .replace("portrait movie","portrait video")
                .replace("short video","shorts").replace("highlights reel","shorts")
                .replace("remove objects","object eraser").replace("magic eraser","object eraser")
                .replace("move subject","recompose").replace("generate video","gen video")
                .replace("video generation","gen video").replace("make a movie","create movie")
                .replace("smart select","ai select").replace("status pill","headline")
                .replace("chat summary","notification summary").replace("message digest","notification summary")
                .replace("voice assistant","bixby").replace("google assistant","gemini")
                .replace("mood diary","mood").replace("vibrate","haptics");
    }

    // A single missing, extra, replaced or transposed letter. Avoid fuzzy matching short words,
    // package codes and numbers such as 24 fps. Only use this fallback after exact search fails.
    static boolean typo(String word, String token) {
        int a=word.length(), b=token.length();
        if (a<5 || b<4 || Math.abs(a-b)>1) return false;
        for (int n=0;n<a;n++) if (!Character.isLetter(word.charAt(n))) return false;
        for (int n=0;n<b;n++) if (!Character.isLetter(token.charAt(n))) return false;
        int i=0;
        while (i<a && i<b && word.charAt(i)==token.charAt(i)) i++;
        if (i==a || i==b) return true;
        if (a!=b) return word.regionMatches(i+(a>b?1:0),token,i+(b>a?1:0),Math.min(a,b)-i);
        return word.regionMatches(i+1,token,i+1,a-i-1)
                || (i+1<a && word.charAt(i)==token.charAt(i+1) && word.charAt(i+1)==token.charAt(i)
                && word.regionMatches(i+2,token,i+2,a-i-2));
    }

    private static boolean matches(String terms, String[] words, boolean fuzzy) {
        for (String w: words) {
            if ((" "+terms).contains(" "+w)) continue;
            if (!fuzzy || w.length()<5) return false;
            boolean matched=false;
            for (String token:terms.split(" ")) if (typo(w,token)) { matched=true; break; }
            if (!matched) return false;
        }
        return true;
    }

    static List<FeatureSearch> find(String text, boolean only, Map<String,?> values) {
        return find(text, only, values, Collections.emptyMap());
    }

    // User data never enters this index. Labels are recreated for the active UI language.
    static List<FeatureSearch> find(String text, boolean only, Map<String,?> values,
                                    Map<FeatureSearch, String> labels) {
        return find(text, only, values, labels, Collections.emptyMap());
    }

    static List<FeatureSearch> find(String text, boolean only, Map<String,?> values,
                                    Map<FeatureSearch, String> labels, Map<String, String> aliases) {
        String q=canonical(normalize(text));
        List<FeatureSearch> out=new ArrayList<>();
        if (q.isEmpty() && !only) return out;
        String[] words=q.split(" ");
        for (int pass=0;pass<2 && out.isEmpty();pass++) for (FeatureSearch item:INDEX) {
            if (only && !item.on(values)) continue;
            String display = labels.get(item);
            String terms = display == null ? item.terms : item.terms+" "+normalize(display);
            String extra = aliases.get(item.title);
            if (extra != null) terms += " " + normalize(extra);
            if (!matches(terms,words,pass>0)) continue;
            out.add(item);
        }
        if (!q.isEmpty()) out.sort(Comparator.comparingInt(i -> {
            String name=normalize(labels.getOrDefault(i, i.title));
            return name.equals(q) ? 0 : name.startsWith(q) ? 1 : name.contains(q) ? 2 : i.key!=null ? 3 : 4;
        }));
        return out;
    }
}
