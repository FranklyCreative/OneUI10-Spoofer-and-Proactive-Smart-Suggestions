package uk.localresearch.oneuimodule2;

import android.app.Application;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.res.Configuration;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.Config(sdk=35,application=Application.class,qualifiers="en-rGB-w384dp-h832dp-xhdpi")
public final class ReviewToolsTest {
    private static FeatureSearch hit(String text) {
        List<FeatureSearch> matches=FeatureSearch.find(text,false,Collections.emptyMap());
        assertFalse(text,matches.isEmpty());
        return matches.get(0);
    }

    @Test public void searchKeepsExactRoutesAndDoesNotGuessShortCodes() {
        assertEquals("Recompose",hit("Recompose").title);
        assertEquals("Recompose",hit("move subject").title);
        assertEquals(Config.K_OBJECT_ERASER,hit("magic eraser").key);
        assertEquals(Config.K_CAMERA_OPEN_GATE,hit("wide gate").key);
        assertEquals(Config.K_GALLERY_ZOOM_ENHANCER,hit("zoom enhnacer").key);
        assertEquals(Config.K_VIDEO_TAB,hit("video generation").key);
        assertFalse(FeatureSearch.typo("30fps","24fps"));
        assertFalse(FeatureSearch.typo("raw","ram"));
        assertTrue(FeatureSearch.typo("assisst","assist"));
        assertTrue(FeatureSearch.typo("galery","gallery"));
        assertTrue(FeatureSearch.find("zoom enhnacer",true,Collections.emptyMap()).isEmpty());
    }

    @Test public void backupPreviewOnlyUsesValidatedChanges() {
        Map<String,Object> incoming=new LinkedHashMap<>();
        incoming.put(Config.K_ENABLED,false);
        incoming.put(Config.K_PRO_SCAN,true);
        incoming.put("other_private_setting","PRIVATE");
        incoming.put(Config.K_MODEL,"malformed\nfield");
        String preview=SettingsBackupHelper.previewChanges(Collections.singletonMap(Config.K_ENABLED,true),incoming);
        assertTrue(preview.contains("On → Off"));
        assertFalse(preview.contains("PRIVATE"));
        assertFalse(preview.contains("malformed\nfield"));
        assertTrue(SettingsBackupHelper.previewChanges(incoming,incoming).isEmpty());
    }

    @Test public void guideAndRecoveryBoundaries() {
        assertEquals(0,WelcomeTour.clampStep(-1));
        assertEquals(1,WelcomeTour.clampStep(1));
        assertTrue(WelcomeTour.clampStep(Integer.MAX_VALUE)<20);
        long now=1_900_000_000_000L;
        assertTrue(ReviewTools.recentCrash(ApplicationExitInfo.REASON_CRASH,now-10_000,now));
        assertTrue(ReviewTools.recentCrash(ApplicationExitInfo.REASON_CRASH_NATIVE,now-40_000,now));
        assertFalse(ReviewTools.recentCrash(ApplicationExitInfo.REASON_USER_REQUESTED,now-1,now));
        assertFalse(ReviewTools.recentCrash(ApplicationExitInfo.REASON_CRASH,now+10_000,now));
        assertFalse(ReviewTools.recentCrash(ApplicationExitInfo.REASON_CRASH,now-1_800_000,now));
    }

    @Test public void summaryAndWidgetDistinguishPrivateAndUnknownFacts() {
        assertNotEquals(ModuleHealthWidget.status(false,true),ModuleHealthWidget.status(true,true));
        assertFalse(ModuleHealthWidget.status(true,false).contains("loaded"));
        assertTrue(ReviewTools.xmlStatus(false,true,true).contains("ends on reboot"));
        assertTrue(ReviewTools.xmlStatus(true,false,false).contains("confirm"));
        assertTrue(ReviewTools.advice(hit("shorts button")).contains("5–30"));
        assertTrue(ReviewTools.advice(hit("gen video tab")).contains("Samsung"));
        assertTrue(ReviewTools.cameraAdvice(BetaSupport.CINEMA).contains("HDR"));
        assertFalse(ReviewTools.requested(null,"sample"));
        assertFalse(ReviewTools.requested(new String[]{"sample.Other"},"sample"));
        assertTrue(ReviewTools.requested(new String[]{"sample","other"},"sample"));
        assertEquals(GalaxyLabsOverlapHelper.KEY_CAMERA_OPEN_GATE,FeatureReadiness.labKey(Config.K_CAMERA_OPEN_GATE));
        assertNull(FeatureReadiness.labKey(Config.K_HAPTICS));
        assertTrue(ReviewablePrefs.wallet(Config.K_AI_VERSION_ON));
        assertFalse(ReviewablePrefs.wallet(Config.K_HAPTICS));
    }

    @Test public void modelChecksAndBatteryAreHonestAboutTheirLimits() {
        assertNotEquals(GalleryImage.MODEL,VideoRequest.MODEL);
        assertNotEquals(SetupHelpClient.DEFAULT_MODEL,GalleryImage.MODEL);
        assertTrue(GalleryImage.URL.contains(GalleryImage.MODEL));
        for (CollectionsAiClient.TestState state:CollectionsAiClient.TestState.values()) {
            String text=ReviewTools.modelMessage(state);
            assertFalse(text.isEmpty());
            assertFalse(text.contains("http"));
        }
        assertTrue(ReviewTools.modelMessage(CollectionsAiClient.TestState.VERIFIED).contains("untested"));
        assertTrue(AiTimeline.delta(42,41).contains("42% → 41%"));
        assertTrue(AiTimeline.delta(7,12).contains("7% → 12%"));
        assertFalse(AiTimeline.delta(-1,77).contains("%"));
        assertFalse(Arrays.equals(OneUiHaptics.primitiveSequenceFor(OneUiHaptics.Effect.CONFIRM),
                OneUiHaptics.primitiveSequenceFor(OneUiHaptics.Effect.REJECT)));
    }

    @Test public void clearingTimelineCancelsInFlightEntry() {
        Context app=RuntimeEnvironment.getApplication();
        AiTimeline.clear(app);
        AiTimeline.Session task=AiTimeline.start(app,AiTimeline.Kind.IMAGE);
        assertNotNull(task);
        AiTimeline.clear(app);
        task.close();
        assertFalse(app.getSharedPreferences("ai_activity_v1",0).contains("entry0"));
        try (AiTimeline.Session session=AiTimeline.start(app,AiTimeline.Kind.VIDEO)) { assertNotNull(session); }
        assertTrue(app.getSharedPreferences("ai_activity_v1",0).contains("entry0"));
        AiTimeline.clear(app);
    }

    @Test public void openGateRequiresDimensionsAndUsableSampleTiming() {
        long[] times=new long[301];
        for (int i=0;i<times.length;i++) times[i]=Math.round(i*1000000d/29.97);
        long swap=times[10]; times[10]=times[11]; times[11]=swap;
        assertEquals(29.97,LocalInspection.rate(times,times.length),0.001);
        assertTrue(LocalInspection.matches(1920,1440,LocalInspection.rate(times,times.length)));
        assertTrue(LocalInspection.matches(1440,1920,30));
        assertFalse(LocalInspection.matches(1920,1080,30));
        assertFalse(LocalInspection.matches(1920,1440,24));
        assertFalse(LocalInspection.matches(1920,1440,Double.NaN));
        assertTrue(Double.isNaN(LocalInspection.rate(times,4)));
        times[2]=times[1];
        assertTrue(Double.isNaN(LocalInspection.rate(times,times.length)));
    }

    @Test public void apkChecksRejectWrongBuildAndReadOnlyLibEntries() throws Exception {
        assertTrue(LocalInspection.profile(GalleryMenuPolicy.PACKAGE,1600000047L,"16.0.00.47").contains("matches"));
        assertTrue(LocalInspection.profile(GalleryMenuPolicy.EDITOR,401200100L,"wrong").contains("outside"));
        assertTrue(LocalInspection.compare(7,9).contains("older"));
        java.io.File archive=java.io.File.createTempFile("review-",".apk",RuntimeEnvironment.getApplication().getCacheDir());
        try {
            try (java.util.zip.ZipOutputStream zip=new java.util.zip.ZipOutputStream(new java.io.FileOutputStream(archive))) {
                for (String name:new String[]{"AndroidManifest.xml","lib/arm64-v8a/libdemo.so",
                        "assets/lib/x86/bad.so","lib/arm64-v8a/subdir/ignore.so","lib/../ignore.so"}) {
                    zip.putNextEntry(new java.util.zip.ZipEntry(name));
                    zip.closeEntry();
                }
            }
            assertEquals(Collections.singleton("arm64-v8a"),LocalInspection.abis(archive));
        } finally { assertTrue(archive.delete()); }
    }

    @Test public void journalIsBoundedSearchableAndPausable() {
        Context app=RuntimeEnvironment.getApplication();
        ReviewHistory.setEnabled(app,true);
        ReviewHistory.clear(app);
        for (int i=0;i<100;i++) ReviewHistory.add(app,i%2==0,"Switch "+i);
        assertEquals(ReviewHistory.LIMIT,ReviewHistory.lines(app,"").size());
        assertEquals(ReviewHistory.LIMIT/2,ReviewHistory.lines(app,"FAILED").size());
        assertTrue(ReviewHistory.lines(app,"switch 99").get(0).endsWith("Switch 99"));
        ReviewHistory.setEnabled(app,false);
        ReviewHistory.clear(app);
        ReviewHistory.add(app,true,"ignored");
        assertTrue(ReviewHistory.lines(app,"").isEmpty());
        ReviewHistory.setEnabled(app,true);
    }

    @Test public void explanationDoesNotAddTargets() {
        Map<String,Boolean> prefs=new HashMap<>();
        RestartHelper.PrefsSnapshot before=snapshot(prefs);
        prefs.put(Config.AppGate.SCHEDULE.key,true);
        RestartHelper.PrefsSnapshot after=snapshot(prefs);
        Map<String,Set<String>> why=new LinkedHashMap<>();
        RestartHelper.RestartPlan plain=RestartHelper.computePlan(before,after);
        RestartHelper.RestartPlan explained=RestartHelper.computePlan(before,after,why);
        assertEquals(plain.packagesToForceStop,explained.packagesToForceStop);
        assertEquals(explained.packagesToForceStop,new ArrayList<>(why.keySet()));
        assertTrue(why.containsKey(Config.AppGate.SCHEDULE.pkg));
    }

    private static RestartHelper.PrefsSnapshot snapshot(Map<String,Boolean> prefs) {
        return new RestartHelper.PrefsSnapshot(true,100000,190000,true,true,true,20271,true,false,
                "SM-S958B","Demo","","",false,new HashMap<>(prefs));
    }

    @Test public void filtersAndBannerKeepTouchTargetsWithinCoverAndTabletWidths() {
        Application app=RuntimeEnvironment.getApplication();
        for (int width:new int[]{300,360,740}) for (float font:new float[]{1f,1.4f}) {
            Configuration cfg=new Configuration(app.getResources().getConfiguration());
            cfg.screenWidthDp=width;
            cfg.fontScale=font;
            Context ctx=new ContextThemeWrapper(app.createConfigurationContext(cfg),R.style.Theme_FeaturesUnlocker);
            float density=ctx.getResources().getDisplayMetrics().density;
            assertEquals(width<380 || font>1.25f,BaseSeslPrefsFragment.stackDetails(width,font));
            for (int layout:new int[]{R.layout.apps_directory,R.layout.pref_info_banner}) {
                View root=LayoutInflater.from(ctx).inflate(layout,null);
                boolean banner=layout==R.layout.pref_info_banner;
                if (banner) root.findViewById(R.id.pref_banner_actions).setVisibility(View.VISIBLE);
                int[] ids=banner ? new int[]{R.id.pref_banner_primary,R.id.pref_banner_secondary}
                        : new int[]{R.id.apps_available_only,R.id.apps_selected_only};
                for (int id:ids) {
                    TextView target=root.findViewById(id);
                    target.setVisibility(View.VISIBLE);
                    if (banner) target.setText("Review application settings");
                }
                root.measure(View.MeasureSpec.makeMeasureSpec(Math.round(width*density),View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
                root.layout(0,0,root.getMeasuredWidth(),root.getMeasuredHeight());
                for (int id:ids) {
                    View target=root.findViewById(id);
                    View parent=(View)target.getParent();
                    assertTrue(width+" "+id,target.getLeft()>=0 && target.getRight()<=parent.getWidth());
                    assertTrue(width+" "+id+" "+target.getHeight(),target.getHeight()>=Math.round(48*density));
                }
            }
        }
    }
}
