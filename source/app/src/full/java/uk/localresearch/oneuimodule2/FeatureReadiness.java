package uk.localresearch.oneuimodule2;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import java.util.*;

/** Package visibility is a prerequisite only. A missing result does not prove firmware incompatibility. */
final class FeatureReadiness {
    static final String EDITOR="com.sec.android.mimage.photoretouching", GALLERY="com.sec.android.gallery3d";
    static final String BIXBY="com.samsung.android.bixby.agent", CAPTURE="com.samsung.android.app.smartcapture";
    static final String PDI="com.samsung.android.smartsuggestions", KEYBOARD="com.samsung.android.honeyboard";
    static final String GOOGLE="com.google.android.googlequicksearchbox", RECORDER="com.sec.android.app.voicenote";
    final PackageManager pm;
    private final SettingsHost host;
    private final boolean cameraProfile;
    private final Map<String,Boolean> available=new HashMap<>();
    private final Map<FeatureSearch,Optional<String>> blockers=new IdentityHashMap<>();

    FeatureReadiness(BaseSeslPrefsFragment screen) {
        pm=screen.requireContext().getPackageManager();
        host=screen.host();
        cameraProfile=BetaSupport.matched(screen.requireContext());
    }

    boolean installed(String pkg) {
        return available.computeIfAbsent(pkg, p -> {
            try {
                ApplicationInfo info=pm.getApplicationInfo(p,0);
                return info.enabled && (info.flags & ApplicationInfo.FLAG_SUSPENDED)==0;
            } catch (PackageManager.NameNotFoundException | RuntimeException missing) { return false; }
        });
    }

    static String appName(String pkg) {
        switch (pkg) {
            case EDITOR: return "Photo Editor";
            case GALLERY: return "Gallery";
            case CAPTURE: return "Samsung Capture";
            case BIXBY: return "Bixby";
            case PDI: return "Smart Suggestions";
            case KEYBOARD: return "Samsung Keyboard";
            case RECORDER: return "Voice Recorder";
            case GOOGLE: return "Google";
            case BetaSupport.CAMERA: return "Camera";
            case Config.BROWSER: return "Samsung Internet";
            case Config.BROWSER_BETA: return "Samsung Internet Beta";
            case Config.PKG_VEX_SCANNER: return "Document Scanner";
            case HealthShortcut.PACKAGE: return "Samsung Health";
            case "com.android.systemui": return "System UI";
            default: return pkg;
        }
    }

    private String browser() { return installed(Config.BROWSER) ? Config.BROWSER : Config.BROWSER_BETA; }

    String[] targets(FeatureSearch item) {
        String key=item.key;
        if (Config.K_BROWSER_DEV_MENU.equals(key)) return new String[] {browser()};
        if (Config.K_BIXBY_BROWSER_BRIDGE.equals(key) || Config.K_BIXBY_WEB_AUTOMATION.equals(key))
            return new String[] { BIXBY,browser() };
        if (Config.K_PAC_GEMINI_PROVIDER.equals(key)) return new String[] {"com.samsung.android.pac"};
        switch (item.group) {
            case GALLERY:
                if ("Create video".equals(item.title) || "Home screen video".equals(item.title)) break;
                return Config.K_GALLERY_SEARCH_SUMMARY.equals(key) || Config.K_GALLERY_ZOOM_ENHANCER.equals(key)
                        || Config.K_GALLERY_AI_MENU.equals(key) || Config.K_GALLERY_CREATE_MOVIE.equals(key)
                        ? new String[]{GALLERY} : new String[]{GALLERY,EDITOR};
            case CAMERA: return Config.K_PRO_SCAN.equals(key)
                    ? new String[]{BetaSupport.CAMERA,Config.PKG_VEX_SCANNER} : new String[]{BetaSupport.CAMERA};
            case HEALTH: return new String[]{HealthShortcut.PACKAGE};
            case BRIEF: if (!item.title.equals(BriefPage.TITLE)) return new String[]{PDI}; break;
            case SELECT:
                if ((Config.K_PRESET_PREFIX+"bixby").equals(key)) return new String[]{BIXBY};
                if (key!=null) return new String[]{CAPTURE,BIXBY}; break;
            case WRITING: return new String[]{Config.K_AI_ASSIST_SUITE.equals(key)?KEYBOARD:RECORDER};
            case GEMINI: if (item.title.contains("Gemini") || item.title.contains("Google")) return new String[]{GOOGLE}; break;
            default: break;
        }
        return new String[0];
    }

    String blocker(FeatureSearch item) {
        return blockers.computeIfAbsent(item,i -> Optional.ofNullable(check(i))).orElse(null);
    }

    private String check(FeatureSearch item) {
        for (String pkg:targets(item)) {
            if (!installed(pkg)) return (pkg.equals(Config.BROWSER_BETA)?"Samsung Internet or Beta":appName(pkg))
                    +" missing, disabled or hidden";
        }
        if (item.group==AppTopic.CAMERA && !Config.K_PRO_SCAN.equals(item.key) && !cameraProfile)
            return "Requires a matching Camera build and firmware";
        if (Config.K_VIDEO_TAB.equals(item.key) || Config.K_GALLERY_AI_MENU.equals(item.key)) {
            try {
                if (Config.K_VIDEO_TAB.equals(item.key)) {
                    android.content.pm.PackageInfo editor=pm.getPackageInfo(EDITOR,0);
                    if (!GalleryMenuPolicy.supportsEditor(EDITOR,editor.getLongVersionCode(),editor.versionName))
                        return "Requires Photo Editor 4.0.12.0 (401200100)";
                } else if (!GalleryMenuPolicy.supported(GALLERY,pm.getPackageInfo(GALLERY,0).getLongVersionCode()))
                    return "Requires Gallery 16.0.00.47";
            } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
                return "Unable to check the installed build";
            }
        }
        String category=null;
        if (Config.K_HEALTH_ASSIST.equals(item.key)) category=CompatChecker.CAT_HEALTH_ASSIST;
        if (Config.K_NOW_SUITE.equals(item.key)) category=CompatChecker.CAT_NOW_SUITE;
        if ((Config.K_PRESET_PREFIX+"aiselect").equals(item.key)) category=CompatChecker.CAT_AI_SELECT;
        if (Config.K_OBJECT_ERASER.equals(item.key)) category=CompatChecker.CAT_OBJECT_ERASER;
        if (Config.K_AI_ASSIST_SUITE.equals(item.key)) category=CompatChecker.CAT_WRITING_TRANSCRIPT;
        if (category!=null && host!=null && !host.isCategoryAvailable(category))
            return host.unavailableBadge(category,"Check app compatibility");
        if (item.group==AppTopic.OTHER && item.key!=null && item.key.startsWith(Config.K_PRESET_PREFIX)) {
            String[] candidates=Config.PRESETS.get(item.key.substring(Config.K_PRESET_PREFIX.length()));
            if (candidates!=null && candidates.length>0) {
                for (String pkg:candidates) if (installed(pkg)) return null;
                return "No matching app detected";
            }
        }
        return null;
    }

    static String labKey(String key) {
        if (key==null) return null;
        if (key.equals(Config.K_CAMERA_OPEN_GATE)) return GalaxyLabsOverlapHelper.KEY_CAMERA_OPEN_GATE;
        if (key.equals(Config.K_PRO_SCAN)) return GalaxyLabsOverlapHelper.KEY_CAMERA_PRO_SCAN;
        if (key.equals(Config.K_PORTRAIT_24)) return GalaxyLabsOverlapHelper.KEY_PORTRAIT;
        if (key.equals(BetaSupport.CINEMA)) return GalaxyLabsOverlapHelper.KEY_CINEMA;
        if (key.equals(Config.K_PROACTIVE_ASSISTANCE)) return GalaxyLabsOverlapHelper.KEY_PROACTIVE;
        if (key.equals(Config.K_GALLERY_AI_MENU)) return GalaxyLabsOverlapHelper.KEY_PHOTO_SHORTS;
        if (key.equals(Config.K_GALLERY_ZOOM_ENHANCER)) return GalaxyLabsOverlapHelper.KEY_GALLERY_ZOOM;
        if (key.equals(Config.K_VIDEO_TAB)) return GalaxyLabsOverlapHelper.KEY_PHOTO_GENVIDEO;
        if (key.equals(Config.K_HEALTH_ASSIST)) return GalaxyLabsOverlapHelper.KEY_HEALTH_ENTRY;
        if (key.equals(Config.K_BROWSER_DEV_MENU)) return GalaxyLabsOverlapHelper.KEY_BROWSER_DEV;
        if (key.equals(Config.AppGate.SCHEDULE.key)) return GalaxyLabsOverlapHelper.KEY_VOICE_SCHEDULE;
        if (key.equals(Config.K_AI_VERSION_ON)) return GalaxyLabsOverlapHelper.KEY_AI;
        if (key.equals(Config.K_FEATURES)) return GalaxyLabsOverlapHelper.KEY_ONEUI;
        return null;
    }
}
