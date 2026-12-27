package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SeslLinearLayoutCompat;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import java.util.*;

/** Read-only until the user explicitly chooses a specific action. */
public final class GalaxyCheckFragment extends BaseSeslPrefsFragment {
    static void open(SettingsHost h) {
        h.refreshAllState();
        h.navigateToSubPage(new GalaxyCheckFragment(), "Check my Galaxy", "Local checks and fixes");
    }

    static int attentionCount(SettingsHost h) {
        int n=0;
        for (CompatChecker.DiagnosticTip t:h.getDiagnosticTips()) if(!"info".equals(t.severity)) n++;
        RestartHelper.RestartPlan p=h.getPendingRestartPlan();
        return n+p.packagesToForceStop.size()+(p.needsSystemUiRestart?1:0);
    }

    static void localSummary(BaseSeslPrefsFragment page, PreferenceScreen screen, SettingsHost h) {
        PreferenceCategory cat=page.addCategory(screen,"On this phone");
        boolean ready=h.isModuleHookActive() && h.isWorldReadable();
        boolean enabled=h.getSpoofPrefs().getBoolean(Config.K_ENABLED,Config.D_ENABLED);
        page.addNavigationPref(cat,R.drawable.ic_oui_checkbox_checked_outline,
                "Module hooks", !ready?"Review activation and app access":enabled?"Active":"Paused on Home",
                null,()->{
                    if(ready) h.selectTab(R.id.nav_home);
                    else h.navigateToSubPage(new FullToolsSubFragments.WalkthroughFragment(),"Setup guide","Activation and access");
                });
        page.addNavigationPref(cat,R.drawable.ic_oui_apps_outline,"Device compatibility",
                SeslDesignHelper.friendlyCurrentDeviceName()+" · "+FlavorUiBridge.formatDeviceSoftwareShort(h.getDeviceSnapshot()),
                null,()->h.navigateToSubPage(new ToolsSubFragments.CompatGuideFragment(),"Device compatibility","Installed apps and services"));
        page.addNavigationPref(cat,R.drawable.ic_oui_security_outline,"Managed apps","Check which apps need access",
                null,()->h.navigateToSubPage(new ScopeChecklistFragment(),"Managed apps","Review app scope"));
    }

    @Override protected void buildPreferences(PreferenceScreen screen) {
        SettingsHost h=host();
        if(h==null)return;
        if(getArguments()!=null && getArguments().getBoolean("favourites")){
            favourites(screen,h);
            return;
        }
        RestartHelper.RestartPlan plan=h.getPendingRestartPlan();
        if(plan.hasActions()){
            PreferenceCategory pending=addCategory(screen,"Review one at a time");
            for(String pkg:plan.packagesToForceStop){
                String label=HomeUiState.friendlyPackageName(pkg);
                try {
                    android.content.pm.PackageManager pm=requireContext().getPackageManager();
                    label=pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString();
                } catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
                addNavigationPref(pending,R.drawable.ic_oui_apps_outline,label,
                        getString(R.string.ui_review_restart_save_any_unsaved_work_first),null,
                        ()->h.promptRestartPackages(Collections.singletonList(pkg),false));
            }
            if(plan.needsSystemUiRestart) addNavigationPref(pending,R.drawable.ic_oui_report,getString(R.string.ui_system_ui),
                    getString(R.string.ui_review_before_reloading_the_status_bar_and),null,
                    ()->h.promptRestartPackages(Collections.emptyList(),true));
        }
        List<CompatChecker.DiagnosticTip> tips=h.getDiagnosticTips();
        for(String level:new String[]{"error","warn","info"}){
            PreferenceCategory section=null;
            for(CompatChecker.DiagnosticTip tip:tips){
                if(!level.equals(tip.severity))continue;
                if(section==null)section=addCategory(screen,level.equals("info")?"Information":level.equals("warn")?"Worth checking":"Needs attention");
                addNavigationPref(section,level.equals("info")?R.drawable.ic_oui_info_outline:R.drawable.ic_oui_report,
                        tip.title,getString(R.string.ui_details_and_next_steps),null,()->review(h,tip));
            }
        }
        localSummary(this,screen,h);
        PreferenceCategory more=addCategory(screen,"Next steps");
        addActionPref(more,R.drawable.ic_oui_checkbox_checked_outline,getString(R.string.ui_check_again),getString(R.string.ui_refresh_local_results),null,h::refreshAllState);
        addNavigationPref(more,R.drawable.ic_oui_help,getString(R.string.ui_setup_help),getString(R.string.ui_offline_guide_and_optional_gemini_help),
                null,()->h.navigateToSubPage(new SetupHelpFragment(),"Setup help","Choose what to share"));
    }

    private void review(SettingsHost h,CompatChecker.DiagnosticTip tip){
        AlertDialog.Builder dialog=new AlertDialog.Builder(requireContext()).setTitle(tip.title)
                .setMessage(tip.detail).setNegativeButton(android.R.string.cancel,null);
        String title=tip.title.toLowerCase(Locale.ROOT);
        if("fix_risky".equals(tip.actionId)){
            dialog.setPositiveButton(getString(R.string.ui_review_presets),(d,w)->reviewPresets(h));
        }else if(title.contains("zoom enhancer")){
            dialog.setPositiveButton(getString(R.string.ui_gallery_settings),(d,w)->shortcut(h,0));
        }else if(title.contains("galaxy labs")){
            dialog.setPositiveButton(getString(R.string.ui_managed_apps_2),(d,w)->h.navigateToSubPage(new ScopeChecklistFragment(),"Managed apps","Review overlap"));
        }else if(title.contains("sep_lite") || title.contains("live ai xml")){
            dialog.setPositiveButton(getString(R.string.ui_review_settings),(d,w)->h.navigateToSubPage(new AiXmlPatchSubFragment(),"Live AI XML Patcher","Current status"));
        }else if(title.contains("companion")){
            dialog.setPositiveButton(getString(R.string.ui_downloads),(d,w)->h.navigateToSubPage(new FullToolsSubFragments.SetupDownloadsFragment(),"Download Modules & Tools","Official links"));
        }else{
            dialog.setPositiveButton(getString(R.string.home_cta_setup_guide),(d,w)->h.navigateToSubPage(new FullToolsSubFragments.WalkthroughFragment(),"Setup guide","Activation and access"));
        }
        SeslGlassHelper.showGlassDialog(dialog);
    }

    private void reviewPresets(SettingsHost h) {
        SharedPreferences p=h.getSpoofPrefs();
        String[] keys={Config.K_PRESET_PREFIX+"samsung_camera",Config.K_PRESET_PREFIX+"store",Config.K_PRESET_PREFIX+"settings",Config.K_ANY_SCOPED};
        String[] names={"Samsung Camera preset","Store preset","Settings preset","Any scoped app"};
        ArrayList<String> found=new ArrayList<>(),labels=new ArrayList<>();
        for(int i=0;i<keys.length;i++) if(p.getBoolean(keys[i],false)){found.add(keys[i]);labels.add(names[i]);}
        if(found.isEmpty()){h.refreshAllState();return;}
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext()).setTitle(getString(R.string.ui_choose_a_preset))
                .setItems(labels.toArray(new String[0]),(dlg,index)->
                    SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                        .setTitle("Switch off "+labels.get(index)+"?")
                        .setMessage(getString(R.string.ui_only_this_preset_will_change_you_can))
                        .setNegativeButton(android.R.string.cancel,null)
                        .setPositiveButton(getString(R.string.ui_switch_off),(d,w)->{
                            p.edit().putBoolean(found.get(index),false).apply();
                            h.onPrefChanged();
                            h.refreshAllState();
                        })))
                .setNegativeButton(android.R.string.cancel,null));
    }

    private static final String[] NAMES={"Gallery","Camera","Samsung Health","Voice Recorder","Smart Replies","Customisation"};
    private static boolean pinned(Context c,int i){return DecemberSnow.preferences(c).getBoolean("pinned_"+i,i<2);}
    static void addFavourites(HomeFragment frag,SeslLinearLayoutCompat parent, SettingsHost h){
        ArrayList<String> names=new ArrayList<>();
        for(int i=0;i<NAMES.length;i++)if(pinned(frag.requireContext(),i))names.add(NAMES[i]);
        frag.addQuickRow(parent,R.drawable.ic_oui_star_outline,"Favourites",
                names.isEmpty()?"Choose shortcuts":String.join(", ",names),null,0,0,()->{
                    GalaxyCheckFragment f=new GalaxyCheckFragment();
                    Bundle args=new Bundle();args.putBoolean("favourites",true);f.setArguments(args);
                    h.navigateToSubPage(f,"Favourites","Quick access");
                },true);
    }
    private void favourites(PreferenceScreen screen,SettingsHost h){
        PreferenceCategory cat=addCategory(screen,"Quick access");
        boolean[] selected=new boolean[NAMES.length];
        for(int i=0;i<NAMES.length;i++){
            final int id=i;
            selected[i]=pinned(requireContext(),i);
            if(selected[i])addNavigationPref(cat,R.drawable.ic_oui_star_outline,NAMES[i],null,null,()->shortcut(h,id));
        }
        addActionPref(cat,R.drawable.ic_oui_edit,getString(R.string.ui_edit_favourites),null,null,()->{
            boolean[] copy=selected.clone();
            SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext()).setTitle(getString(R.string.ui_favourites))
                    .setMultiChoiceItems(NAMES,copy,(d,i,on)->copy[i]=on)
                    .setNegativeButton(android.R.string.cancel,null).setPositiveButton(getString(R.string.ui_save),(d,w)->{
                        SharedPreferences.Editor ed=DecemberSnow.preferences(requireContext()).edit();
                        for(int i=0;i<copy.length;i++)ed.putBoolean("pinned_"+i,copy[i]);
                        ed.apply();reloadScreen();
                    }));
        });
    }
    private void shortcut(SettingsHost h,int id){
        switch(id){
        case 0:h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_PHOTO),"Gallery","Photo Assist and editing");break;
        case 1:h.navigateToSubPage(new CameraPrefsFragment(),"Camera","Camera features");break;
        case 2:h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_HEALTH),"Samsung Health","Health Assist and Mood analysis");break;
        case 3:h.navigateToSubPage(AiSuiteSubFragment.newInstance(AiSuiteSubFragment.SUITE_WRITING),"Voice Recorder","Transcript Assist and writing");break;
        case 4:startActivity(new android.content.Intent(requireContext(),SuggestionsSettingsActivity.class));break;
        case 5:h.selectTab(R.id.nav_customise);break;
        }
    }
}
