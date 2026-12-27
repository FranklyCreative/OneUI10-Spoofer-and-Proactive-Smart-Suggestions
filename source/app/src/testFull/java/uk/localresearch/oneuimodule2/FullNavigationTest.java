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
    private GalaxyHeadlineFragment openHeadlineTestPage(){
        org.robolectric.shadows.ShadowBuild.setManufacturer("samsung");
        boot();
        a.getSpoofPrefs().edit().putBoolean(Config.K_ENABLED,false)
                .putBoolean(Config.K_SYSUI_HEADLINE,false).commit();
        sample(false);
        click("Galaxy Headline");
        org.robolectric.util.ReflectionHelpers.setField(a,"device",new CompatChecker.DeviceSnapshot(
                37,90500,20263,null,null,null,false,null,false,false,false,false,false));
        return (GalaxyHeadlineFragment)current();
    }
    // Complete only the UI side of the operation. Tests never invoke a real root request.
    private void headlineRead(GalaxyHeadlineFragment page,int token,boolean elevated,String result){
        org.robolectric.util.ReflectionHelpers.setField(page,"generation",token);
        org.robolectric.util.ReflectionHelpers.setField(page,"working",true);
        org.robolectric.util.ReflectionHelpers.setField(page,"needsCheck",elevated);
        page.finishRead(token,elevated,result,false);
    }
    @Test public void headlineSeparatesSavedAndVerifiedValues(){
        GalaxyHeadlineFragment page=openHeadlineTestPage();
        headlineRead(page,90,false,"true");
        assertNotNull(find(page.getPreferenceScreen(),"Saved value · On"));
        assertNull(find(page.getPreferenceScreen(),"Verified with Superuser · On"));
        headlineRead(page,91,true,"true");
        assertNotNull(find(page.getPreferenceScreen(),"Verified with Superuser · On"));
        headlineRead(page,92,false,"true");
        assertNotNull(find(page.getPreferenceScreen(),"Verified with Superuser · On"));
        headlineRead(page,93,false,"false");
        assertNotNull(find(page.getPreferenceScreen(),"Saved value · Off"));
        assertNull(find(page.getPreferenceScreen(),"Verified with Superuser · Off"));
        headlineRead(page,94,false,"");
        assertNotNull(find(page.getPreferenceScreen(),"Check saved value"));
        assertFalse(find(page.getPreferenceScreen(),"Use Galaxy Headline").isEnabled());
        headlineRead(page,95,true,"");
        assertNotNull(find(page.getPreferenceScreen(),"Verified with Superuser · System default"));
        assertTrue(find(page.getPreferenceScreen(),"Use Galaxy Headline").isEnabled());
        assertFalse(a.getSpoofPrefs().getBoolean(Config.K_SYSUI_HEADLINE,true));
    }
    @Test public void headlineWaitsForThePhonePromptAndRejectsUntrustedResults(){
        PermanentOption flag=PermanentOption.HEADLINE;
        assertEquals(45L,PermanentSettings.propertyTimeoutSeconds(flag,true));
        assertEquals(12L,PermanentSettings.propertyTimeoutSeconds(flag,false));
        assertEquals(12L,PermanentSettings.propertyTimeoutSeconds(PermanentOption.BIXBY,true));
        PermanentSettings.PropertyRead valid=new PermanentSettings.PropertyRead(flag,
                new BugReportCollector.ProcResult(0,java.util.Collections.singletonList("true")));
        assertEquals("true",valid.value);
        assertFalse(valid.timedOut);
        for(int code:new int[]{-2,-1,1,126}){
            PermanentSettings.PropertyRead skipped=new PermanentSettings.PropertyRead(flag,
                    new BugReportCollector.ProcResult(code,java.util.Collections.singletonList("true")));
            assertNull(skipped.value);
            assertEquals(code==-2,skipped.timedOut);
        }
        assertNull(new PermanentSettings.PropertyRead(flag,new BugReportCollector.ProcResult(
                0,java.util.Arrays.asList("true","false"))).value);
        assertNull(new PermanentSettings.PropertyRead(flag,new BugReportCollector.ProcResult(
                0,java.util.Collections.singletonList("granted"))).value);
    }
    @Test public void timeoutPreservesTheLastKnownSwitchWithoutAllowingChanges(){
        GalaxyHeadlineFragment page=openHeadlineTestPage();
        headlineRead(page,76,false,"true");
        org.robolectric.util.ReflectionHelpers.setField(page,"generation",77);
        org.robolectric.util.ReflectionHelpers.setField(page,"working",true);
        org.robolectric.util.ReflectionHelpers.setField(page,"needsCheck",true);
        page.reloadScreen();
        assertNotNull(find(page.getPreferenceScreen(),"Waiting for Superuser…"));
        page.finishRead(77,true,null,true);
        Preference status=find(page.getPreferenceScreen(),"Check with Superuser");
        assertTrue(status.getSummary().toString().contains("timed out"));
        androidx.preference.SwitchPreferenceCompat sw=(androidx.preference.SwitchPreferenceCompat)
                find(page.getPreferenceScreen(),"Use Galaxy Headline");
        assertTrue(sw.isChecked());
        assertFalse(sw.isEnabled());
        assertNull(find(page.getPreferenceScreen(),"Verified with Superuser · On"));
        assertFalse(PermanentSettings.originals(a).contains(PermanentOption.HEADLINE.name()));
    }
    @Test public void headlineDeniedOrInterruptedStaysUnconfirmedAcrossRecreation(){
        GalaxyHeadlineFragment page=openHeadlineTestPage();
        headlineRead(page,70,true,null);
        assertNotNull(find(page.getPreferenceScreen(),"Check with Superuser"));
        ctl.pause().resume();idle();
        assertFalse(find(page.getPreferenceScreen(),"Use Galaxy Headline").isEnabled());
        assertNotNull(find(page.getPreferenceScreen(),"Check with Superuser"));
        // Simulate a second explicit check which is still awaiting a response as the phone folds.
        org.robolectric.util.ReflectionHelpers.setField(page,"generation",71);
        org.robolectric.util.ReflectionHelpers.setField(page,"working",true);
        resize("w744dp-h844dp-night-xhdpi");
        page.finishRead(71,true,"true",false);
        GalaxyHeadlineFragment restored=(GalaxyHeadlineFragment)current();
        assertNotSame(page,restored);
        assertNotNull(find(restored.getPreferenceScreen(),"Check with Superuser"));
        assertFalse(find(restored.getPreferenceScreen(),"Use Galaxy Headline").isEnabled());
        assertFalse(PermanentSettings.originals(a).contains(PermanentOption.HEADLINE.name()));
        headlineRead(restored,72,true,"true");
        assertNotNull(find(restored.getPreferenceScreen(),"Verified with Superuser · On"));
        assertFalse(a.getSpoofPrefs().getBoolean(Config.K_ENABLED,true));
        assertFalse(a.getSpoofPrefs().getBoolean(Config.K_SYSUI_HEADLINE,true));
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

    // Optional renders of native views for local visual review. Never capture user data.
    private void render(String name) {
        render(name,a.getWindow().getDecorView());
    }
    private void render(String name, View root) {
        String dir=System.getenv("ONEUI_LAYOUT_PROOFS");
        if(dir==null || dir.isBlank()) return;
        android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(root.getWidth(),root.getHeight(),
                android.graphics.Bitmap.Config.ARGB_8888);
        root.draw(new android.graphics.Canvas(bitmap));
        java.io.File folder=new java.io.File(dir);
        assertTrue(folder.isDirectory() || folder.mkdirs());
        try(java.io.OutputStream out=new java.io.FileOutputStream(new java.io.File(folder,name+".png"))) {
            assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out));
        } catch(java.io.IOException e) {throw new AssertionError(e);}
        finally { bitmap.recycle(); }
    }
    @Test @org.robolectric.annotation.Config(qualifiers="w320dp-h710dp-notnight-xhdpi")
    public void compactCoverAndUnfoldedLandscape(){
        boot();idle();
        render("home-cover");
        sample(false);idle();assertSampleWithinPane();
        render("customise-cover");
        a.collapseForSearch();idle();idle();
        render("customise-cover-pinned");
        resize("w744dp-h844dp-notnight-xhdpi");
        assertSampleWithinPane();
        render("customise-inner");
        resize("w844dp-h366dp-land-night-xhdpi");
        assertSampleWithinPane();
        render("customise-landscape");
        a.selectTab(R.id.nav_home);idle();
        render("home-landscape");
    }

    private static int top(View view) {
        int[] point = new int[2];
        view.getLocationInWindow(point);
        return point[1];
    }

    private void scrollHomeToLink(String proof) {
        androidx.core.widget.NestedScrollView home = a.findViewById(R.id.home_scroll);
        a.collapseForSearch();
        idle();
        home.scrollTo(0, home.getChildAt(0).getHeight());
        idle();
        View reviews = a.findViewById(R.id.galaxy_reviews);
        assertTrue(reviews.isShown());
        assertTrue(reviews.isClickable());
        android.graphics.Rect shown = new android.graphics.Rect();
        assertTrue("Reviews are reachable by scrolling", reviews.getGlobalVisibleRect(shown));
        assertEquals("Link cannot be clipped", reviews.getHeight(), shown.height());
        assertTrue(reviews.getHeight() >= Math.round(48 * a.getResources().getDisplayMetrics().density));
        View nav = a.findViewById(R.id.bottom_chrome_container);
        int end = nav.isShown() ? top(nav) : top(home) + home.getHeight();
        assertTrue("The entire reviews link clears navigation", top(reviews) + reviews.getHeight() <= end);
        assertEquals(View.GONE, a.findViewById(R.id.support_banner).getVisibility());
        assertEquals(0, ((android.view.ViewGroup)a.findViewById(R.id.support_banner)).getChildCount());
        render(proof);
    }

    @Test @org.robolectric.annotation.Config(qualifiers="w320dp-h710dp-notnight-xhdpi")
    public void reviewsAreLocalAndStayClearOfNavigation() {
        boot(); idle();
        scrollHomeToLink("reviews-cover");
        assertTrue(a.findViewById(R.id.galaxy_reviews).performClick());
        android.content.Intent link = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull(link);
        assertEquals(android.content.Intent.ACTION_VIEW, link.getAction());
        assertEquals("https://frankonedigital.com/reviews", link.getDataString());
        resize("w744dp-h844dp-night-xhdpi");
        scrollHomeToLink("reviews-inner");
        resize("w280dp-h450dp-night-xhdpi");
        scrollHomeToLink("reviews-split");
        if (BuildConfig.LOCAL_SUPPORT_PREVIEW) {
            SharedPreferences p = a.getSharedPreferences("reviews_UI", 0);
            p.edit().putBoolean("hidden", true).commit();
            idle();
            assertFalse(a.findViewById(R.id.galaxy_reviews).isShown());
            resize("w360dp-h785dp-night-xhdpi");
            assertFalse(a.findViewById(R.id.galaxy_reviews).isShown());
            p.edit().remove("hidden").commit();
            idle();
            scrollHomeToLink("reviews-restored");
        }
        if (SupportBanner.enabled() && (BuildConfig.DEBUG || Config.IS_PREVIEW)) {
            SharedPreferences p = a.getSharedPreferences("demo_UI", 0);
            p.edit().putBoolean("verified", true).commit();
            idle();
            assertFalse(a.findViewById(R.id.galaxy_reviews).isShown());
            assertFalse(a.findViewById(R.id.support_banner).isShown());
            p.edit().putBoolean("verified", false).putBoolean("test_banner", true).commit();
            idle();
            assertFalse(a.findViewById(R.id.galaxy_reviews).isShown());
            assertEquals(0, a.findViewById(R.id.support_banner).getHeight());
            p.edit().remove("test_banner").remove("verified").commit();
            idle();
            scrollHomeToLink("reviews-restored");
        }
    }

    @Test @org.robolectric.annotation.Config(qualifiers="w720dp-h320dp-land-night-xhdpi")
    public void shortLogsKeepControlsAndResults() {
        boot();
        a.navigateToSubPage(new LiveLogsFragment(), "Live logs", "");
        idle();idle();
        View controls = a.findViewById(R.id.logs_controls);
        View output = a.findViewById(R.id.logs_structured_card);
        assertTrue(output.getHeight() > 0);
        assertTrue(top(controls) + controls.getHeight() <= top(output));
        assertEquals(View.GONE, a.findViewById(R.id.drawer_label).getVisibility());
        a.findViewById(R.id.btn_log_errors).performClick();
        a.findViewById(R.id.btn_log_mode).performClick();
        a.findViewById(R.id.btn_log_pause).performClick();
        idle();
        render("logs-landscape");
        resize("w300dp-h510dp-night-xhdpi");
        assertTrue(a.findViewById(R.id.logs_raw_card).isShown());
        assertTrue(a.findViewById(R.id.logs_raw_card).getHeight() > 0);
        assertEquals(a.getString(R.string.logs_resume),
                ((TextView)a.findViewById(R.id.btn_log_pause)).getText().toString());
        assertFalse(((androidx.appcompat.widget.SwitchCompat)a.findViewById(R.id.switch_log_root)).isChecked());
        render("logs-narrow");
    }

    private void posture(android.graphics.Rect hinge, boolean vertical) {
        View frame=a.findViewById(R.id.settings_pane_host);
        FoldWindow window=(FoldWindow)frame.getTag(R.id.fold_geometry);
        assertNotNull(window);
        windowInsets(frame);
        window.update(hinge,vertical);
        idle();idle();
    }

    private AlertDialog supportOptions() {
        CoffeePrompt.showManual(a);
        idle();
        AlertDialog menu = (AlertDialog) ShadowDialog.getLatestDialog();
        assertNotNull(menu);
        assertTrue(menu.isShowing());
        return menu;
    }

    private void chooseSupport(String label) {
        android.widget.ListView options = supportOptions().getListView();
        assertNotNull(options);
        for (int i=0;i<options.getCount();i++) {
            if (!label.equals(String.valueOf(options.getItemAtPosition(i)))) continue;
            assertTrue(options.performItemClick(options.getChildAt(i),i,options.getItemIdAtPosition(i)));
            idle();
            return;
        }
        fail("Missing support menu choice: " + label);
    }

    @Test public void coffeeReminderAndReviewMenuAreIndependent() {
        boot();
        SharedPreferences prefs = a.getSharedPreferences(CoffeePrompt.PREFS,0);
        prefs.edit().clear().commit();
        assertTrue(CoffeePrompt.showOnStartupIfEligible(a));
        idle();
        AlertDialog reminder = (AlertDialog)ShadowDialog.getLatestDialog();
        assertTrue(reminder.isShowing());
        long shown = prefs.getLong("last_shown",0);
        assertTrue(shown > 0);
        java.util.ArrayList<View> buttons = new java.util.ArrayList<>();
        reminder.getWindow().getDecorView().findViewsWithText(buttons,
                a.getString(R.string.coffee_cta),View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
        assertEquals(1,buttons.size());
        assertTrue(buttons.get(0).performClick());
        idle();
        if (SupportBanner.enabled()) {
            AlertDialog menu = (AlertDialog)ShadowDialog.getLatestDialog();
            assertTrue(menu.isShowing());
            menu.cancel();
        } else {
            android.content.Intent tip = Shadows.shadowOf(a).getNextStartedActivity();
            assertNotNull(tip);
            assertEquals(CoffeePrompt.URL,tip.getDataString());
        }
        assertFalse(prefs.getBoolean("dismissed",false));
        assertEquals(shown,prefs.getLong("last_shown",0));
        assertFalse(CoffeePrompt.showOnStartupIfEligible(a));
        supportOptions().cancel();
        idle();
        if (BuildConfig.LOCAL_SUPPORT_PREVIEW) {
            chooseSupport("Hide Galaxy reviews");
            assertFalse(a.findViewById(R.id.galaxy_reviews).isShown());
            chooseSupport("Show Galaxy reviews");
            assertTrue(a.findViewById(R.id.galaxy_reviews).isShown());
            chooseSupport("Preview supporter mode");
            assertTrue(SupportBanner.adFree(a));
            assertFalse(a.findViewById(R.id.galaxy_reviews).isShown());
            chooseSupport("End supporter preview");
            assertFalse(SupportBanner.adFree(a));
            assertTrue(a.findViewById(R.id.galaxy_reviews).isShown());
        }
        assertFalse(prefs.getBoolean("dismissed",false));
        assertEquals(shown,prefs.getLong("last_shown",0));

        CoffeePrompt explicit = new CoffeePrompt();
        android.os.Bundle args = new android.os.Bundle();
        args.putBoolean("startup",true);
        explicit.setArguments(args);
        explicit.showNow(a.getSupportFragmentManager(),"verifyOptOut");
        ((AlertDialog)explicit.requireDialog()).getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        idle();
        assertTrue(prefs.getBoolean("dismissed",false));
    }

    private void windowInsets(View view) {
        android.view.WindowInsets insets = new android.view.WindowInsets.Builder()
                .setInsets(android.view.WindowInsets.Type.statusBars(),android.graphics.Insets.of(0,48,0,0))
                .setInsets(android.view.WindowInsets.Type.navigationBars(),android.graphics.Insets.of(0,0,0,96))
                .build();
        // FoldWindow requests a fresh window dispatch on every posture change.
        // Supply the taskbar at the window boundary for those later traversals too.
        View parent = (View)view.getParent();
        parent.setOnApplyWindowInsetsListener((v, actual) -> insets);
        parent.dispatchApplyWindowInsets(insets);
    }

    private static int startX(View view) {
        int[] point = new int[2];
        view.getLocationInWindow(point);
        return point[0];
    }

    @Test @org.robolectric.annotation.Config(qualifiers="w744dp-h844dp-notnight-xhdpi")
    public void bookTabletopAndFlatKeepTheSamePage() {
        boot();
        sample(true);
        View frame=a.findViewById(R.id.settings_pane_host);
        View host=a.findViewById(R.id.settings_content_host);
        View drawer=a.findViewById(R.id.responsive_pane_drawer);
        int w=frame.getWidth(), h=frame.getHeight();
        assertTrue(w>0 && h>0);
        int normalWidth=host.getWidth();
        posture(new android.graphics.Rect(w/2-10,0,w/2+10,h),true);
        assertTrue("Detail starts past the hinge", startX(host) >= w/2+10);
        assertTrue("Drawer ends before the hinge", startX(drawer)+drawer.getWidth() <= w/2-10);
        assertEquals("Drawer fills its page with matching gutters",
                w/2-10-16,startX(drawer)+drawer.getWidth());
        assertEquals("Book keeps the taskbar",96,a.getBottomChromeClearancePx());
        assertSampleWithinPane();
        render("book");
        posture(new android.graphics.Rect(0,h/2,w,h/2),false);
        assertTrue("Detail stays above horizontal fold", top(host)+host.getHeight() <= h/2);
        assertEquals("No second taskbar above the fold",0,a.getBottomChromeClearancePx());
        assertSampleWithinPane();
        render("tabletop");
        posture(null, false);
        assertEquals("Original pane width after opening", normalWidth, host.getWidth());
        assertEquals(96,a.getBottomChromeClearancePx());
        assertEquals(R.id.nav_customise,a.getCurrentTabId());
        assertSampleWithinPane();
    }

    @Test @org.robolectric.annotation.Config(qualifiers="w744dp-h844dp-notnight-xhdpi")
    public void previewSheetTracksFoldWhileOpen() {
        boot();
        sample(false);
        View frame = a.findViewById(R.id.settings_pane_host);
        int w = frame.getWidth(), h = frame.getHeight();
        posture(new android.graphics.Rect(w/2-10,0,w/2+10,h),true);
        click("Smart Replies");
        android.app.Dialog dialog = ShadowDialog.getLatestDialog();
        assertTrue(dialog.isShowing());
        View root = dialog.getWindow().getDecorView();
        View editor = root.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        View preview = root.findViewById(R.id.preview_scroll);
        assertNotNull(preview);
        idle();
        assertTrue("Draft is in the reading pane", startX(editor) >= w/2+10);
        assertTrue("No right clipping",startX(editor)+editor.getWidth() <= w);
        measure(root);
        LinearLayout chips = root.findViewById(R.id.sheet_chips);
        assertTrue(chips.getChildAt(0).performClick());
        String draft = ((TextView)root.findViewById(R.id.sheet_title)).getText().toString();
        assertTrue(draft.contains("Draft"));
        render("sheet-book", root);
        posture(new android.graphics.Rect(0,h/2,w,h/2),false);
        assertTrue("Touch controls below the fold", top(editor) > h/2);
        assertTrue("Editor fits on screen", top(editor)+editor.getHeight() <= h);
        assertTrue(preview.getHeight() > 0);
        measure(root);
        assertEquals(draft,((TextView)root.findViewById(R.id.sheet_title)).getText().toString());
        render("sheet-tabletop",root);
        android.view.ViewGroup stack = (android.view.ViewGroup) ((android.view.ViewGroup)preview).getChildAt(0);
        View settings = stack.getChildAt(stack.getChildCount()-1);
        preview.scrollTo(0,stack.getHeight());
        idle();
        assertTrue("Last button reachable",top(settings) >= top(preview)
                && top(settings)+settings.getHeight() <= top(preview)+preview.getHeight());
        assertTrue("Apply remains above system navigation",
                top(root.findViewById(R.id.preview_apply)) >= top(preview));
        render("sheet-tabletop-end",root);
        posture(null,false);
        assertEquals("Centred when flat",w/2,startX(editor)+editor.getWidth()/2,1);
        assertTrue(dialog.isShowing());
        assertEquals(draft,((TextView)root.findViewById(R.id.sheet_title)).getText().toString());
        dialog.dismiss();idle();
        click("Action chips");
        dialog = ShadowDialog.getLatestDialog();
        root = dialog.getWindow().getDecorView();
        posture(new android.graphics.Rect(w/2-10,0,w/2+10,h),true);
        measure(root);
        editor = root.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        assertTrue("Action chips follow book posture",startX(editor) >= w/2+10);
        View outside = root.findViewById(com.google.android.material.R.id.container);
        assertTrue(outside.performClick());
        idle();
        assertFalse("Tap on unused pane closes sheet",dialog.isShowing());
        assertSampleWithinPane();
    }

    @Test @org.robolectric.annotation.Config(qualifiers="fa-rIR-ldrtl-w760dp-h774dp-night-xhdpi")
    public void rtlBookKeepsTheMenuOnTheRight() {
        boot();
        sample(false);
        View frame=a.findViewById(R.id.settings_pane_host);
        int w=frame.getWidth(), h=frame.getHeight();
        assertEquals(View.LAYOUT_DIRECTION_RTL,frame.getLayoutDirection());
        posture(new android.graphics.Rect(w/2,0,w/2,h),true);
        View host=a.findViewById(R.id.settings_content_host);
        View drawer=a.findViewById(R.id.responsive_pane_drawer);
        assertTrue("RTL detail on left",startX(host)+host.getWidth() <= w/2);
        assertTrue("RTL menu on right",startX(drawer) >= w/2);
        assertSampleWithinPane();
        render("book-rtl");
    }
}
