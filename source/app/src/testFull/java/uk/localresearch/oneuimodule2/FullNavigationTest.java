package uk.localresearch.oneuimodule2;

import android.app.Application;
import android.content.SharedPreferences;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;
import java.util.Calendar;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowDialog;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@org.robolectric.annotation.Config(sdk=35,application=Application.class,qualifiers="w384dp-h832dp-notnight-xhdpi")
public class FullNavigationTest {
    SettingsActivity a;
    ActivityController<SettingsActivity> ctl;
    void idle() {
        for (int i=0;i<3;i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(180,TimeUnit.MILLISECONDS);
            a.getSupportFragmentManager().executePendingTransactions();
        }
    }
    void boot() {
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16));
        org.robolectric.shadows.ShadowChoreographer.setPaused(true);
        Application c=RuntimeEnvironment.getApplication();
        c.getSharedPreferences("setup_tour",0).edit().putBoolean("seen",true).apply();
        c.getSharedPreferences("release_alert_settings",0).edit().putBoolean("asked",true).apply();
        c.getSharedPreferences("coffee_prompt",0).edit().putBoolean("dismissed",true).apply();
        DecemberSnow.preferences(c).edit().putBoolean("december_snow",false).apply();
        ctl=Robolectric.buildActivity(SettingsActivity.class).setup().visible();
        a=ctl.get();
        idle();
    }
    @After public void release() {if(ctl!=null)ctl.pause().stop().destroy();}
    BaseSeslPrefsFragment current() {
        for(Fragment f:a.getSupportFragmentManager().getFragments())
            if(f instanceof BaseSeslPrefsFragment && !f.isHidden() && f.isAdded())return (BaseSeslPrefsFragment)f;
        throw new AssertionError("Missing page");
    }
    void sample(boolean actions) {
        DecemberSnow.preferences(a).edit().putBoolean("chips",actions).apply();
        a.selectTab(R.id.nav_customise);
        idle();
    }
    Preference find(PreferenceGroup group,String label) {
        for(int i=0;i<group.getPreferenceCount();i++){
            Preference p=group.getPreference(i);
            if(label.contentEquals(p.getTitle()==null?"":p.getTitle()))return p;
            if(p instanceof PreferenceGroup) {
                Preference result=find((PreferenceGroup)p,label);
                if(result!=null)return result;
            }
        }
        return null;
    }
    void click(String label) {
        Preference p=find(current().getPreferenceScreen(),label);
        assertNotNull(label,p);
        assertNotNull(label,p.getOnPreferenceClickListener());
        assertTrue(p.getOnPreferenceClickListener().onPreferenceClick(p));
        idle();
    }
    void measure(View root) {
        LinearLayout chips=root.findViewById(R.id.sheet_chips);
        assertNotNull(chips);
        assertEquals(2,chips.getChildCount());
        assertTrue(chips.getWidth()>0);
        for(int i=0;i<2;i++){
            TextView cell=(TextView)chips.getChildAt(i);
            assertEquals(chips.getWidth(),cell.getWidth());
            assertEquals(0,cell.getLeft());
            assertEquals(chips.getWidth(),cell.getRight());
            assertEquals(0,cell.getLayout().getEllipsisCount(0));
        }
        assertEquals(root.findViewById(R.id.sheet_gradient_bar).getWidth(),chips.getWidth());
    }
    @Test public void nativeTabsAndReplies(){
        boot();
        assertTrue(a.findViewById(R.id.home_check_row).isShown());
        a.selectTab(R.id.nav_system);idle();assertTrue(current() instanceof AppsFragment);
        a.selectTab(R.id.nav_tools);idle();assertTrue(current() instanceof ToolsPrefsFragment);
        a.selectTab(R.id.nav_customise);idle();assertTrue(current() instanceof CustomisationFragment);
        View root=a.getWindow().getDecorView();
        measure(root);
        LinearLayout chips=root.findViewById(R.id.sheet_chips);
        assertTrue(chips.getChildAt(0).performClick());
        assertTrue(((TextView)root.findViewById(R.id.sheet_title)).getText().toString().contains("Draft"));
        click("Action chips");
        android.app.Dialog sheet=ShadowDialog.getLatestDialog();
        assertTrue(sheet.isShowing());
        measure(sheet.getWindow().getDecorView());
        sheet.dismiss();idle();
        sample(true);idle();
        measure(root);
        assertEquals("Add event",((TextView)((LinearLayout)root.findViewById(R.id.sheet_chips)).getChildAt(0)).getText().toString());
    }
    @Test @org.robolectric.annotation.Config(qualifiers="w320dp-h720dp-night-xhdpi")
    public void narrowDarkSheet(){
        boot();
        sample(false);idle();measure(a.getWindow().getDecorView());
        click("Smart Replies");
        android.app.Dialog sheet=ShadowDialog.getLatestDialog();
        measure(sheet.getWindow().getDecorView());
        sheet.dismiss();
    }
    @Test public void realCheckAndSettings(){
        boot();
        a.findViewById(R.id.home_check_row).performClick();idle();
        assertTrue(current() instanceof GalaxyCheckFragment);
        click("Setup help");
        assertTrue(current() instanceof SetupHelpFragment);
        assertNotNull(find(current().getPreferenceScreen(),"Device compatibility"));
        sample(false);
        click("Notification settings");
        assertTrue(current() instanceof FeatureHubFragments.ProactiveSmartFeatureFragment);
    }
    @Test public void headlineIsReachableWithoutVector(){
        boot();
        assertFalse(a.isModuleHookActive());
        a.selectTab(R.id.nav_system);
        idle();
        click("Galaxy Headline");
        assertTrue(current() instanceof GalaxyHeadlineFragment);
        sample(false);
        click("Galaxy Headline");
        assertTrue(current() instanceof GalaxyHeadlineFragment);
        assertNotNull(find(current().getPreferenceScreen(),"Unavailable here"));
        assertNull(find(current().getPreferenceScreen(),"Use Galaxy Headline"));
    }
    @Test @org.robolectric.annotation.Config(qualifiers="w320dp-h720dp-night-xhdpi")
    public void headlineOffersASeparateConfirmationAndReview(){
        org.robolectric.shadows.ShadowBuild.setManufacturer("samsung");
        boot();
        assertFalse(a.isModuleHookActive());
        a.getSpoofPrefs().edit().putBoolean(Config.K_ENABLED,false)
                .putBoolean(Config.K_SYSUI_HEADLINE,false).commit();
        sample(false);
        click("Galaxy Headline");
        GalaxyHeadlineFragment page=(GalaxyHeadlineFragment)current();
        assertNotNull(find(page.getPreferenceScreen(),"No Vector required"));
        // Supply a supported device and an observed phone value. Never invoke su in this test.
        org.robolectric.util.ReflectionHelpers.setField(a,"device",new CompatChecker.DeviceSnapshot(
                37,90500,20263,null,null,null,false,null,false,false,false,false,false));
        org.robolectric.util.ReflectionHelpers.setField(page,"generation",99);
        org.robolectric.util.ReflectionHelpers.setField(page,"working",false);
        org.robolectric.util.ReflectionHelpers.setField(page,"value","false");
        page.reloadScreen();
        Preference sw=find(page.getPreferenceScreen(),"Use Galaxy Headline");
        assertTrue(sw.isEnabled());
        assertFalse(sw.callChangeListener(true));
        AlertDialog dialog=(AlertDialog)ShadowDialog.getLatestDialog();
        assertTrue(dialog.isShowing());
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        idle();
        assertFalse(a.getSpoofPrefs().getBoolean(Config.K_ENABLED,true));
        assertFalse(a.getSpoofPrefs().getBoolean(Config.K_SYSUI_HEADLINE,true));
        assertFalse(PermanentSettings.originals(a).contains(PermanentOption.HEADLINE.name()));
        click("Restart System UI");
        android.app.Dialog review=ShadowDialog.getLatestDialog();
        assertTrue(review.isShowing());
        assertEquals(View.VISIBLE,review.findViewById(R.id.sheet_sysui_section).getVisibility());
        assertEquals(View.GONE,review.findViewById(R.id.sheet_apps_section).getVisibility());
        review.findViewById(R.id.sheet_btn_later).performClick();
        idle();
        assertFalse(review.isShowing());
    }
    @Test public void snowAndCalendar() {
        assertTrue(DecemberSnow.eligible(Calendar.DECEMBER,true,true));
        assertFalse(DecemberSnow.eligible(Calendar.NOVEMBER,true,true));
        assertFalse(DecemberSnow.eligible(Calendar.DECEMBER,true,false));
        assertTrue(DecemberSnow.projectedTilt(-7f,0f,0)>0);
        assertTrue(DecemberSnow.projectedTilt(7f,0f,0)<0);
        assertTrue(DecemberSnow.projectedTilt(0,7f,1)>0);
        assertFalse(android.view.ViewGroup.class.isAssignableFrom(DecemberSnow.class));
        SnowDrift d=new SnowDrift(9f);
        d.fit(384f);
        for(int i=0;i<9;i++)d.deposit(.45f,.8f);
        float initial=centre(d);
        for(int i=0;i<12;i++)d.traceTilt(.85f,9f);
        assertTrue(centre(d)>initial);
        float f=centre(d)/d.segments();
        float before=d.surface(f);
        assertTrue(d.disturb(f,34f,.8f)>0f);
        assertTrue(d.surface(f)<before);
    }
    float centre(SnowDrift d) {
        float x=0f,sum=0f;
        for(int i=0;i<d.segments();i++){x+=i*d.height(i);sum+=d.height(i);}
        return x/sum;
    }
    @Test public void coffeeReminder(){
        long last=1234567L, day=86400000L;
        assertFalse(CoffeePromptPolicy.shouldShowOnStartup(false,false,last,last+3*day-1));
        assertTrue(CoffeePromptPolicy.shouldShowOnStartup(false,false,last,last+3*day));
        assertFalse(CoffeePromptPolicy.shouldShowOnStartup(true,false,last,last+4*day));
    }
    void resize(String size) {
        android.os.Bundle state = new android.os.Bundle();
        ctl.pause().saveInstanceState(state).stop().destroy();
        ctl=null;
        RuntimeEnvironment.setQualifiers(size);
        ctl=Robolectric.buildActivity(SettingsActivity.class);
        ctl.create(state).start().restoreInstanceState(state).postCreate(state).resume().visible();
        a=ctl.get();
        idle();
    }
    void assertSampleWithinPane(){
        View root=a.getWindow().getDecorView();
        // PreferenceViewHolder replaces the root id when it binds a row.
        View chips=root.findViewById(R.id.sheet_chips);
        assertNotNull("Notification options",chips);
        View card=(View)chips.getParent();
        View pane=root.findViewById(R.id.settings_content_host);
        int[] c=new int[2],p=new int[2];
        card.getLocationInWindow(c);
        pane.getLocationInWindow(p);
        assertTrue("Card left",c[0]>=p[0]);
        assertTrue("Card right",c[0]+card.getWidth()<=p[0]+pane.getWidth());
        assertTrue("Card visible",card.isShown());
        measure(root);
    }
    @Test @org.robolectric.annotation.Config(qualifiers="w344dp-h882dp-notnight-xhdpi")
    public void foldCoverToInnerAndBack(){
        boot();
        assertTrue(a.findViewById(R.id.bottom_navigation).isShown());
        sample(true);idle();
        assertSampleWithinPane();
        resize("w744dp-h844dp-notnight-xhdpi");
        assertEquals(744,a.getResources().getConfiguration().screenWidthDp);
        assertFalse(a.findViewById(R.id.bottom_navigation).isShown());
        android.view.ViewGroup rows=a.findViewById(R.id.drawer_destinations);
        assertNotNull("Drawer",rows);
        assertEquals(4,rows.getChildCount());
        assertEquals(R.id.nav_customise,a.getCurrentTabId());
        assertTrue(current() instanceof CustomisationFragment);
        assertSampleWithinPane();
        assertTrue(rows.getChildAt(3).performClick());idle();
        assertTrue(current() instanceof ToolsPrefsFragment);
        assertTrue(rows.getChildAt(2).performClick());idle();
        assertTrue(current() instanceof CustomisationFragment);
        resize("w344dp-h882dp-notnight-xhdpi");
        assertNull(a.findViewById(R.id.drawer_destinations));
        assertTrue(a.findViewById(R.id.bottom_navigation).isShown());
        assertEquals(R.id.nav_customise,a.getCurrentTabId());
        assertTrue(current() instanceof CustomisationFragment);
        assertSampleWithinPane();
        LinearLayout chips=a.findViewById(R.id.sheet_chips);
        assertEquals("Add event",((TextView)chips.getChildAt(0)).getText().toString());
    }
    @Test @org.robolectric.annotation.Config(qualifiers="w615dp-h770dp-night-xhdpi")
    public void foldRailAndSubpage(){
        boot();
        assertNotNull(a.findViewById(R.id.drawer_destinations));
        sample(false);idle();
        assertSampleWithinPane();
        click("Appearance and haptics");idle();
        resize("w360dp-h812dp-night-xhdpi");
        assertTrue(current() instanceof ToolsPrefsFragment);
        a.getSupportFragmentManager().popBackStackImmediate();idle();
        assertTrue(current() instanceof CustomisationFragment);
        assertSampleWithinPane();
    }
}
