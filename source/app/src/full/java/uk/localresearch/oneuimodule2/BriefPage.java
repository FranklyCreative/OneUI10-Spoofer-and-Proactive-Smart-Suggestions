package uk.localresearch.oneuimodule2;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.text.format.DateFormat;
import android.view.WindowManager;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class BriefPage extends BaseSeslPrefsFragment {
    static final String TITLE="Notification summaries";
    static final String PDI="com.samsung.android.smartsuggestions";
    static final String PDI_SETTINGS=PDI+".feature.aisuggestion.briefsettings.";
    private static final ExecutorService TASKS=Executors.newSingleThreadExecutor();
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final int SECURE=WindowManager.LayoutParams.FLAG_SECURE;
    private int request;
    private boolean reading, sample, secureAdded;
    private String status;
    private List<BriefDigest.ThreadSummary> highlights;

    static void open(SettingsHost h) {
        h.navigateToSubPage(new BriefPage(),TITLE,"On this phone");
    }
    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("local_brief",Context.MODE_PRIVATE);
    }
    static Set<String> selected(Context c) {
        Set<String> saved=new HashSet<>(prefs(c).getStringSet("sources",Set.of(BriefDigest.WA,BriefDigest.TG)));
        saved.removeIf(p -> !BriefDigest.allowed(p));
        return saved;
    }
    static boolean access(Context c) {
        return c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(
                new ComponentName(c,SuggestionsListenerService.class));
    }
    static String label(Context c,String pkg) {
        if(BriefDigest.WA.equals(pkg)) return "WhatsApp";
        if(BriefDigest.TG.equals(pkg)) return "Telegram";
        try {
            PackageManager pm=c.getPackageManager();
            return BriefDigest.clip(BriefDigest.clean(pm.getApplicationLabel(pm.getApplicationInfo(pkg,0))),42);
        } catch(PackageManager.NameNotFoundException | SecurityException e) { return pkg; }
    }
    static String sources(Context c, Set<String> apps) {
        if(apps.isEmpty()) return "No apps selected";
        List<String> names=new ArrayList<>();
        for(String p:apps) names.add(label(c,p));
        Collections.sort(names,String.CASE_INSENSITIVE_ORDER);
        return names.size()==1?names.get(0):String.join(" · ",names.subList(0,2))
                +(names.size()>2?" and "+(names.size()-2)+" more":"");
    }
    private void launch(Intent intent, Intent alternate) {
        try { startActivity(intent); }
        catch(ActivityNotFoundException | SecurityException e) {
            try { startActivity(alternate); }
            catch(ActivityNotFoundException | SecurityException ignored) { host().showToast("Settings unavailable on this phone."); }
        }
    }
    private void notificationAccess() {
        launch(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                        new ComponentName(requireContext(),SuggestionsListenerService.class).flattenToString()),
                new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
    }
    private void reminder(boolean on) {
        Context c=requireContext();
        prefs(c).edit().putBoolean("daily",on).apply();
        BriefReminder.sync(c);
        MAIN.post(()->{ if(isResumed()) reloadScreen(); });
    }
    private void timePicker() {
        Context c=requireContext();
        int t=BriefReminder.minute(c);
        new TimePickerDialog(c,(v,h,m)->{
            prefs(c).edit().putInt("minute",60*h+m).apply();
            if(BriefReminder.enabled(c)) BriefReminder.sync(c);
            if(isAdded()) reloadScreen();
        }, t/60,t%60,DateFormat.is24HourFormat(c)).show();
    }
    private void clear() {
        request++;
        reading=false;
        highlights=null;
        status=null;
        sample=false;
    }
    @Override public void onPause() {
        clear();
        if(getPreferenceScreen()!=null) getPreferenceScreen().removeAll();
        super.onPause();
    }
    @Override public void onStop() {
        super.onStop();
        if(secureAdded && getActivity()!=null) requireActivity().getWindow().clearFlags(SECURE);
        secureAdded=false;
    }
    @Override public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if(hidden) { clear(); if(getPreferenceScreen()!=null)getPreferenceScreen().removeAll(); }
        else if(isResumed()) reloadScreen();
    }
    private void read() {
        Context c=requireContext();
        if(!access(c)) { notificationAccess(); return; }
        if(c.getSystemService(KeyguardManager.class).isDeviceLocked()) {
            host().showToast("Unlock your phone first.");return;
        }
        Set<String> apps=selected(c);
        if(apps.isEmpty()) { pick();return; }
        clear();
        int job=request;
        if((requireActivity().getWindow().getAttributes().flags & SECURE)==0) {
            requireActivity().getWindow().addFlags(SECURE);
            secureAdded=true;
        }
        reading=true;reloadScreen();
        TASKS.execute(()->{
            StatusBarNotification[] active=SuggestionsListenerService.currentForBrief();
            List<BriefDigest.ThreadSummary> result=active==null?null:BriefDigest.collect(c.getApplicationContext(),active,apps);
            MAIN.post(()->{
                if(job!=request || !isResumed() || isHidden())return;
                reading=false;
                if(!access(c) || c.getSystemService(KeyguardManager.class).isDeviceLocked()) clear();
                else if(result==null) status="Notification access is reconnecting. Try again in a moment.";
                else if(result.isEmpty()) status="No matching previews. Leave a notification in the shade and try again.";
                else highlights=result;
                reloadScreen();
                if(getListView()!=null) getListView().scrollToPosition(0);
            });
        });
    }
    private void pick() {
        clear();
        host().navigateToSubPage(new Apps(),"Choose apps","Notification summaries");
    }
    @Override protected void buildPreferences(PreferenceScreen screen) {
        Context c=requireContext();
        boolean granted=access(c);
        Set<String> apps=selected(c);
        if(highlights!=null) {
            PreferenceCategory results=addCategory(screen,sample?"Example · fictional messages":"Highlights · on this phone");
            for(BriefDigest.ThreadSummary t:highlights) {
                String app=label(c,t.pkg);
                String name=t.title.isEmpty() || t.title.equals(app)?app:app+" · "+t.title;
                addActionPref(results,name+(t.count()>1?" ("+t.count()+")":""),t.summary(),null,sample || t.title.isEmpty() ? null : () -> {
                    new androidx.appcompat.app.AlertDialog.Builder(c)
                            .setTitle("Pause this conversation for 24 hours?")
                            .setMessage("This matches the app and conversation title. Other chats with the same title will also be paused. Messages stay in the original app.")
                            .setPositiveButton("Pause",(d,w)->{SummarySchedule.mute(c,t.pkg,t.title);clear();reloadScreen();})
                            .setNegativeButton("Cancel",null).show();
                });
            }
            addActionPref(results,sample?"Close example":"Clear highlights",null,null,()->{clear();reloadScreen();});
        }
        PreferenceCategory local=addCategory(screen,"Local summary");
        if(!granted) addNavigationPref(local,R.drawable.ic_oui_notification_outline,"Notification access",
                "Allow OneUi Pro in Android settings. This gives the app visibility of notifications across apps.",null,this::notificationAccess);
        if(status!=null) addActionPref(local,"No highlights yet",status,null,null);
        addActionPref(local,reading?"Checking notifications…":"Summarise now",
                "Picks key lines from current notification previews. Nothing is uploaded or saved by this summary.",
                null,reading?null:this::read);
        addNavigationPref(local,0,"Choose apps",sources(c,apps),null,this::pick);
        if(highlights==null && !reading) addActionPref(local,"Try an example","See sample messages without reading yours.",null,()->{
            clear();sample=true;highlights=BriefDigest.sample();reloadScreen();
            if(getListView()!=null)getListView().scrollToPosition(0);
        });

        if (!sample && highlights!=null && !highlights.isEmpty())
            addActionPref(local,"Pause a conversation","Tap a highlight to pause matching notifications for 24 hours.",null,null);
        if (SummarySchedule.prune(c)>0)
            addActionPref(local,"Resume paused conversations","Clear all local pauses.",null,()->{
                SummarySchedule.reset(c);clear();reloadScreen();
            });
        PreferenceCategory schedule=addCategory(screen,"Reminder");
        boolean allowed=BriefReminder.allowed(c);
        boolean daily=BriefReminder.enabled(c);
        if(!allowed) {
            addNavigationPref(schedule,0,"Allow reminders","Allow OneUi Pro notifications in Android settings.",null,
                    ()->launch(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,c.getPackageName()),new Intent(Settings.ACTION_SETTINGS)));
        }
        addSwitchPref(schedule,"Daily reminder","A private reminder to check your summary. No message text is shown.",
                daily,allowed || daily,this::reminder);
        int m=BriefReminder.minute(c);
        String time=DateFormat.getTimeFormat(c).format(BriefReminder.next(Calendar.getInstance(),m).getTime());
        addActionPref(schedule,"Weekday reminder",time+" · Delivery may vary with battery settings.",null,this::timePicker);
        String[] keys={"weekend","from","to"};
        String[] labels={"Weekend reminder","Quiet hours start","Quiet hours end"};
        int[] defaults={m,22*60,7*60};
        for (int i=0;i<keys.length;i++) {
            final String key=keys[i];
            final int value=prefs(c).getInt(key,defaults[i]);
            String clock=DateFormat.getTimeFormat(c).format(BriefReminder.next(Calendar.getInstance(),value).getTime());
            addActionPref(schedule,labels[i],clock,null,()->new TimePickerDialog(c,(v,h,min)->{
                prefs(c).edit().putInt(key,h*60+min).apply();
                BriefReminder.sync(c);
                if(isAdded())reloadScreen();
            },value/60,value%60,DateFormat.is24HourFormat(c)).show());
        }
        addSwitchPref(schedule,"Use quiet hours","Delay reminders until quiet hours end. Matching start and end times disable this delay.",
                prefs(c).getBoolean("quiet",false),true,on->{
                    prefs(c).edit().putBoolean("quiet",on).apply(); BriefReminder.sync(c);reloadScreen();
                });
        ReviewTools.addSummaryRows(this,screen);
        if(granted) addActionPref(addCategory(screen,"Privacy"),"Notification access","Allowed · Manage in Android settings",null,this::notificationAccess);
    }

    public static final class Apps extends BaseSeslPrefsFragment {
        private Map<String,String> labels;
        private boolean loading;
        @Override protected void buildPreferences(PreferenceScreen screen) {
            Context c=requireContext();
            if(labels==null) {
                addActionPref(addCategory(screen,"Choose apps"),"Finding apps…",null,null,null);
                if(loading)return;
                loading=true;
                Context app=c.getApplicationContext();
                TASKS.execute(()->{
                    Map<String,String> items=new LinkedHashMap<>();
                    try {
                        PackageManager pm=app.getPackageManager();
                        Intent launcher=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                        for(ResolveInfo info:pm.queryIntentActivities(launcher,0)) {
                            if(info.activityInfo==null) continue;
                            String p=info.activityInfo.packageName;
                            if(BriefDigest.allowed(p) && !items.containsKey(p)) items.put(p,label(app,p));
                        }
                    } catch(RuntimeException unavailable) { /* Keep saved selections available. */ }
                    for(String p:selected(app)) if(!items.containsKey(p)) items.put(p,label(app,p));
                    MAIN.post(()->{ labels=items; if(isResumed()) reloadScreen(); });
                });
                return;
            }
            Set<String> on=selected(c);
            List<String> packages=new ArrayList<>(labels.keySet());
            packages.sort(Comparator.comparing((String p)->!on.contains(p))
                    .thenComparing(labels::get,String.CASE_INSENSITIVE_ORDER).thenComparing(p->p));
            PreferenceCategory group=addCategory(screen,"Include in summaries");
            for(String p:packages) {
                String name=labels.get(p);
                String sub=Collections.frequency(labels.values(),name)>1?p:null;
                addSwitchPref(group,name,sub,on.contains(p),true,value->{
                    Set<String> picked=selected(c);
                    if(value) picked.add(p); else picked.remove(p);
                    prefs(c).edit().putStringSet("sources",picked).apply();
                });
            }
        }
    }
}
