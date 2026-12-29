package uk.localresearch.oneuimodule2;

import static org.junit.Assert.*;
import android.content.*;
import java.util.*;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=android.app.Application.class)
public class UpdateAndSetupTest {
    private Context c;
    @Before public void init() { c=RuntimeEnvironment.getApplication(); }
    @Test public void tourOnlyOnceForEachFeature() {
        int v=WhatsNew.NOTES_VERSION;
        assertTrue(WhatsNew.Policy.shouldShow(v,0,1,1));
        assertTrue(WhatsNew.Policy.shouldShow(v,v-1,1,2));
        assertFalse(WhatsNew.Policy.shouldShow(v+1,v,1,3));
        assertFalse(WhatsNew.Policy.shouldShow(v-1,v,1,3));
    }
    private JSONObject release(String tag,String sha) throws Exception {
        String file="OneUi-Pro-"+tag+".apk";
        String root=uk.localresearch.oneuimodule2.Config.ALLOWED_RELEASE_PREFIX;
        return new JSONObject().put("tag_name",tag).put("html_url",root+"tag/"+tag)
            .put("body","Change "+tag).put("assets",new JSONArray().put(new JSONObject().put("name",file)
            .put("size",200).put("digest",sha).put("browser_download_url",root+"download/"+tag+"/"+file)));
    }
    @Test public void releaseBindsCorrectChannelAndDigest() throws Exception {
        String sha="sha256:"+"a".repeat(64);
        String json=new JSONArray().put(release("v4.8.0","wrong")).put(release("v4.8.2",sha))
                .put(release("v4.8.1","earlier")).put(release("v5.1.1-preview",sha).put("prerelease",true)).toString();
        UpdateChecker.ReleaseInfo info=UpdateChecker.changesSince(json,"4.8.0",false);
        assertEquals("v4.8.2",info.tagName);
        assertTrue(info.notes.contains("Change v4.8.1"));
        assertFalse(info.notes.contains("Change v4.8.0"));
        assertTrue(VerifiedUpdate.validMetadata(info.apkDownloadUrl,info.tagName,info.digest,info.bytes,false));
        assertFalse(VerifiedUpdate.validMetadata(info.apkDownloadUrl,info.tagName,info.digest,info.bytes,true));
        assertFalse(VerifiedUpdate.validMetadata(info.apkDownloadUrl,info.tagName,"",info.bytes,false));
        assertFalse(VerifiedUpdate.validMetadata("https://example.com/not.apk",info.tagName,sha,200,false));
        assertFalse(VerifiedUpdate.validMetadata(info.apkDownloadUrl,info.tagName,sha,300000000L,false));
    }
    @Test public void profileSharingOnlyIncludesPublicSwitches() throws Exception {
        JSONObject input=new JSONObject().put("name","private label").put("apiKey","secret").put("root",true)
            .put(FeatureWorkspace.CAMERA[0],true).put(FeatureWorkspace.CAMERA[1],"private value");
        JSONObject output=new JSONObject(FeatureWorkspace.share(input));
        assertEquals(1,output.length());
        assertTrue(output.getBoolean(FeatureWorkspace.CAMERA[0]));
        assertTrue(FeatureWorkspace.differences(output,new JSONObject()).contains("→ On"));
    }
    @Test public void weekendAndQuietHoursSurviveMidnight() {
        SharedPreferences p=BriefPage.prefs(c);
        p.edit().putInt("minute",23*60).putInt("weekend",11*60).putBoolean("quiet",true).commit();
        Calendar now=new GregorianCalendar(2026,Calendar.DECEMBER,25,19,0);
        Calendar time=SummarySchedule.next(p,now);
        assertEquals(Calendar.SATURDAY,time.get(Calendar.DAY_OF_WEEK));
        assertEquals(7,time.get(Calendar.HOUR_OF_DAY));
        assertEquals(11,SummarySchedule.next(p,time).get(Calendar.HOUR_OF_DAY));
    }
    @Test public void pauseDoesNotStoreChatLabels() {
        SummarySchedule.mute(c,"app","Example 123");
        assertTrue(SummarySchedule.paused(c,"app","Example 123"));
        assertFalse(SummarySchedule.paused(c,"other","Example 123"));
        assertFalse(c.getSharedPreferences("summary_pauses",0).getAll().toString().contains("Example 123"));
        SummarySchedule.reset(c);
        assertFalse(SummarySchedule.paused(c,"app","Example 123"));
    }
}
