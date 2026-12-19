package uk.localresearch.oneuimodule2;

import java.util.*;
import static uk.localresearch.oneuimodule2.AppTopic.*;

/** Only public setting names are indexed. Never index user-entered values, keys or diagnostics. */
final class FeatureSearch {
    final AppTopic group;
    final String title, key, extras, terms;
    private static final List<FeatureSearch> INDEX = new ArrayList<>();
    private FeatureSearch(AppTopic group, String title, String key, String extras) {
        this.group=group;
        this.title=title;
        this.key=key;
        this.extras=extras;
        this.terms=normalize(title+" "+extras+" "+group.title);
        INDEX.add(this);
    }
    static {
        preset(SELECT,"Enable AI Select & Ask Bixby","aiselect","smart capture screenshot");
        preset(SELECT,"Bixby AI & Voice Wakeup","bixby","wake up");
        new FeatureSearch(SELECT,"Check root access",null,"su bakasu onesu permission");
        new FeatureSearch(SELECT,"Run advanced check",null,"bixby setup onboarding");
        preset(CALLS,"Enable Call, Browsing, Interpreter & Video AI","galaxy_ai_more","audio eraser translate");
        new FeatureSearch(CALLS,"Record calls in other apps (CSC)",Config.K_CALL_RECORDING_OTHER_APPS,"call recording voip");
        new FeatureSearch(CALLS,"Samsung Internet developer menu",Config.K_BROWSER_DEV_MENU,"browser debug");
        new FeatureSearch(GALLERY,"Gallery selection menu",Config.K_GALLERY_AI_MENU,"shorts bottom toolbar");
        new FeatureSearch(GALLERY,"Gen video tab",Config.K_VIDEO_TAB,"generative video genvideo");
        new FeatureSearch(GALLERY,"Photo Assist",Config.K_OBJECT_ERASER,"remaster best face object eraser");
        new FeatureSearch(GALLERY,"3D Live effect",Config.K_LIVE_EFFECT_GS,"3 d depth");
        new FeatureSearch(GALLERY,"Shorts region override",Config.K_GALLERY_SHORTS_COUNTRY,"country");
        new FeatureSearch(GALLERY,"Live wallpapers",Config.K_GALLERY_LIVE_WALLPAPER,"video wallpaper");
        new FeatureSearch(GALLERY,"Zoom Enhancer",Config.K_GALLERY_ZOOM_ENHANCER,"zoom enhance");
        new FeatureSearch(GALLERY,"Smart Lasso & Eraser",Config.K_GALLERY_SMART_LASSO,"");
        new FeatureSearch(GALLERY,"Search result summary",Config.K_GALLERY_SEARCH_SUMMARY,"");
        new FeatureSearch(GALLERY,"Create Movie (experimental)",Config.K_GALLERY_CREATE_MOVIE,"studio story editor");
        new FeatureSearch(GALLERY,"Document Scan Pro Scan",Config.K_PRO_SCAN,"scanner");
        new FeatureSearch(GALLERY,"Shorts and Gen video",null,"gemini arrange offline create from photos");
        new FeatureSearch(GALLERY,"Recompose",null,"move photo adjust");
        new FeatureSearch(GALLERY,"Home screen video",null,"wallpaper loop");
        new FeatureSearch(GEMINI,"Enable Samsung Headline hook",Config.K_SYSUI_HEADLINE,"pill ongoing notification now bar");
        new FeatureSearch(WRITING,"Enable Writing, Transcript & Bixby AI",Config.K_AI_ASSIST_SUITE,"");
        preset(WRITING,"Writing Assist (Keyboard, SCS & IntelliVoice)","writing_assist","");
        preset(WRITING,"Transcript Assist (Voice Recorder)","transcript_assist","transcription");
        new FeatureSearch(WRITING,"Scheduled recording",Config.AppGate.SCHEDULE.key,"schedule");
        new FeatureSearch(BRIEF,"Enable Now Suite AI",Config.K_NOW_SUITE,"nudge ambient wallpaper");
        new FeatureSearch(BRIEF,"PAC Daily Brief",Config.AppGate.DAILY_BRIEF.key,"personal agent core");
        new FeatureSearch(BRIEF,"Weather Personal Data Engine (PDE)",Config.K_WEATHER_PDE,"");
        new FeatureSearch(BRIEF,"Audio brief",Config.AppGate.AUDIO.key,"listen");
        new FeatureSearch(BRIEF,"Weather in the 4×2 widget",Config.AppGate.WEATHER.key,"4x2");
        new FeatureSearch(BRIEF,"Scroll to the selected card",Config.AppGate.SCROLL.key,"widget");
        new FeatureSearch(HEALTH,"Enable Health Assist AI",Config.K_HEALTH_ASSIST,"energy score");
        new FeatureSearch(HEALTH,"Find Mood analysis in Samsung Health",null,"summary diary");
        new FeatureSearch(BETA,"Cinematic look",BetaSupport.CINEMA,"portrait video camera 24 fps");
        new FeatureSearch(BETA,"Galaxy S27 wallpapers",null,"infinity dex");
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
        new FeatureSearch(OTHER,"Open Gate video (1920×1440)",Config.K_CAMERA_OPEN_GATE,"camera opengate torch");
    }

    private static void preset(AppTopic group,String title,String id,String extras) {
        new FeatureSearch(group,title,Config.K_PRESET_PREFIX+id,extras);
    }

    boolean on(Map<String,?> values) {
        if (key == null) return false;
        if (Config.K_HEALTH_ASSIST.equals(key) && Boolean.TRUE.equals(values.get(Config.K_PRESET_PREFIX+"health_assist"))) return true;
        if (Config.K_NOW_SUITE.equals(key) && Boolean.TRUE.equals(values.get(Config.K_PRESET_PREFIX+"now_suite"))) return true;
        if (values.get(key) instanceof Boolean) return Boolean.TRUE.equals(values.get(key));
        if (key.startsWith(Config.K_PRESET_PREFIX)) return Boolean.TRUE.equals(Config.PRESET_DEFAULTS.get(key.substring(Config.K_PRESET_PREFIX.length())));
        return key.equals(Config.K_EDGE_GLOW) || key.equals(Config.K_FEATURES) || key.equals(Config.K_GETPROP) || key.equals(Config.K_AI_VERSION_ON);
    }

    private static String normalize(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+"," ").trim();
    }

    static List<FeatureSearch> find(String text, boolean only, Map<String,?> values) {
        String q=normalize(text);
        List<FeatureSearch> out=new ArrayList<>();
        if (q.isEmpty() && !only) return out;
        String[] words=q.split(" ");
        next: for (FeatureSearch item:INDEX) {
            if (only && !item.on(values)) continue;
            for (String w:words) if (!(" "+item.terms).contains(" "+w)) continue next;
            out.add(item);
        }
        if (!q.isEmpty()) out.sort(Comparator.comparingInt(i -> {
            String name=normalize(i.title);
            return name.equals(q) ? 0 : name.startsWith(q) ? 1 : name.contains(q) ? 2 : i.key!=null ? 3 : 4;
        }));
        return out;
    }
}
