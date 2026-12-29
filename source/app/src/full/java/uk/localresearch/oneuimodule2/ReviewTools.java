package uk.localresearch.oneuimodule2;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatEditText;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import java.util.*;

/** On-device checks, with no automatic permission requests, patch attempts or external reporting. */
public final class ReviewTools extends BaseSeslPrefsFragment {
    private static final String CHECK="Check my setup", GUIDE="Setup checklist", HISTORY="Change history",
            PRACTICE="Practice mode", RECOVER="Recovery guide", AI="AI services", GLASSES="Galaxy glasses",
            HELP="Troubleshooting", RESTART="Pending restarts", REPORT="Support report";
    private static final String TIMELINE="AI activity";
    private static final long WINDOW=20*60*1000L;
    private static SharedPreferences observed;
    private static SharedPreferences.OnSharedPreferenceChangeListener listener;
    private static boolean exitsChecked;
    private String filter="";
    private final Set<String> practice=new HashSet<>();
    private final Map<String,String> models=new HashMap<>();
    private final Set<String> checking=new HashSet<>();

    private static SharedPreferences local(Context c) {
        return c.getSharedPreferences("review_tools_private_v1",Context.MODE_PRIVATE);
    }

    static String stamp(long at) {
        return java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT)
                .format(new Date(at));
    }

    static boolean recentCrash(int reason,long at,long now) {
        return at>0 && at<=now && now-at<=WINDOW
                && (reason==ApplicationExitInfo.REASON_CRASH || reason==ApplicationExitInfo.REASON_CRASH_NATIVE);
    }

    static void attach(Fragment home,SettingsHost host) {
        if (!home.isAdded() || host==null) return;
        Context app=home.requireContext().getApplicationContext();
        if (observed!=host.getSpoofPrefs()) {
            if (observed!=null && listener!=null) observed.unregisterOnSharedPreferenceChangeListener(listener);
            observed=host.getSpoofPrefs();
            listener=(prefs,key) -> {
                if (key==null) return;
                if (Config.K_ENABLED.equals(key)) {
                    ReviewHistory.add(app,true,"Module switch saved");
                    hostFreeRefresh(app);
                    return;
                }
                for (FeatureSearch item:FeatureSearch.all()) {
                    if (key.equals(item.key)) {
                        ReviewHistory.add(app,true,item.title+" · preference changed");
                        break;
                    }
                }
            };
            observed.registerOnSharedPreferenceChangeListener(listener);
            hostFreeRefresh(app);
        }
        if (exitsChecked) return;
        exitsChecked=true;
        host.runBackground(() -> {
            long now=System.currentTimeMillis(), newest=0L;
            int count=0;
            try {
                ActivityManager manager=app.getSystemService(ActivityManager.class);
                if (manager==null) return;
                for (ApplicationExitInfo info:manager.getHistoricalProcessExitReasons(app.getPackageName(),0,16)) {
                    if (app.getPackageName().equals(info.getProcessName()) && recentCrash(info.getReason(),info.getTimestamp(),now)) {
                        count++; newest=Math.max(newest,info.getTimestamp());
                    }
                }
            } catch (RuntimeException unavailable) { return; }
            if (count<2 || newest<=local(app).getLong("offered",0)) return;
            final long incident=newest;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                if (!home.isAdded() || home.getView()==null) { exitsChecked=false; return; }
                home.getView().postDelayed(() -> {
                    if (!home.isResumed() || home.isHidden() || home.getView()==null
                            || !home.getView().hasWindowFocus()) { exitsChecked=false; return; }
                    local(app).edit().putLong("offered",incident).apply();
                    SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(home.requireContext())
                            .setTitle("OneUi Pro closed repeatedly")
                            .setMessage("Review the last changes and check your setup. Nothing will be switched off automatically.")
                            .setNegativeButton("Later",null)
                            .setPositiveButton("Review", (d,w) -> show(host,RECOVER,null)));
                },1000);
            });
        });
    }

    private static void hostFreeRefresh(Context c) {
        try { ModuleHealthWidget.refresh(c); } catch (RuntimeException unavailable) { /* Optional host. */ }
    }

    static void rootObservation(Context app,boolean ok) {
        local(app).edit().putBoolean("root_ok",ok).putLong("root_time",System.currentTimeMillis()).apply();
        ReviewHistory.add(app,ok,"Manual root check");
    }

    static String rootResult(Context c) {
        long at=local(c).getLong("root_time",0);
        return at==0 ? "No check recorded for this edition. A manager alone cannot confirm access."
                : (local(c).getBoolean("root_ok",false) ? "Verified" : "Check incomplete")
                +" · "+stamp(at)+"\nThis was the last manual check. Permissions may since have changed.";
    }

    static String xmlStatus(boolean installed,boolean live,boolean patched) {
        String now=live ? "A live XML mount was detected." : patched ? "AI flags are present in the current XML."
                : "No live AI patch detected in the readable XML.";
        return now+(installed ? " A boot module is present. Check the same flags after a reboot to confirm persistence."
                : " No boot module is visible. A live-only change ends on reboot.");
    }

    static void open(BaseSeslPrefsFragment owner) { show(owner.host(),CHECK,null); }
    static void openItem(BaseSeslPrefsFragment owner,FeatureSearch item) { show(owner.host(),GUIDE,item); }
    static void openAI(BaseSeslPrefsFragment owner) { show(owner.host(),AI,null); }

    private static void show(SettingsHost host,String page,FeatureSearch item) {
        if (host==null) return;
        ReviewTools fragment=new ReviewTools();
        Bundle args=new Bundle();
        args.putString("page",page);
        if (item!=null) { args.putString("item",item.title); args.putString("group",item.group.name()); }
        fragment.setArguments(args);
        host.navigateToSubPage(fragment,item==null?page:item.title,item==null?"OneUi Pro":GUIDE);
    }

    static void addSummaryRows(BaseSeslPrefsFragment owner,PreferenceScreen screen) {
        Context context=owner.requireContext();
        PreferenceCategory info=owner.addCategory(screen,"Summary details");
        String next=!BriefReminder.enabled(context) ? "Daily reminder off"
                : !BriefReminder.allowed(context) ? "Allow notifications to receive reminders"
                : stamp(BriefReminder.nextScheduled(context).getTimeInMillis())
                +" · Approximate local time, including quiet hours. Android may delay delivery.";
        owner.addActionPref(info,"Next reminder",next,null,null);
        owner.addActionPref(info,"What was skipped?",BriefDigest.exclusionSummary()
                +"\nDismissed alerts can’t be read. Unselected apps and other profiles are excluded.",null,null);
    }

    @Override public void onCreate(@Nullable Bundle state) {
        if (state!=null) {
            filter=state.getString("filter","");
            ArrayList<String> switches=state.getStringArrayList("practice");
            if (switches!=null) practice.addAll(switches);
        }
        super.onCreate(state);
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("filter",filter);
        out.putStringArrayList("practice",new ArrayList<>(practice));
    }

    static void afterVectorLaunch(SettingsActivity activity) {
        activity.getLifecycle().addObserver(new androidx.lifecycle.LifecycleEventObserver() {
            boolean paused;
            @Override public void onStateChanged(@NonNull androidx.lifecycle.LifecycleOwner owner,
                                                  @NonNull androidx.lifecycle.Lifecycle.Event event) {
                if (event==androidx.lifecycle.Lifecycle.Event.ON_PAUSE) paused=true;
                if (!paused || event!=androidx.lifecycle.Lifecycle.Event.ON_RESUME) return;
                owner.getLifecycle().removeObserver(this);
                activity.getWindow().getDecorView().post(() -> {
                    if (activity.isFinishing() || activity.isDestroyed() ||
                            !owner.getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) return;
                    String name=Config.IS_PREVIEW?"Preview":"Full";
                    String state=ModuleHealthWidget.status(activity.getSpoofPrefs().getBoolean(Config.K_ENABLED,Config.D_ENABLED),
                            activity.isModuleHookActive());
                    SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(activity)
                            .setTitle("Back from the module manager")
                            .setMessage(name+" · "+state+"\n\nConfirm that you selected this edition and only the intended apps. Reopen the target app, then test the feature. A loaded hook in OneUi Pro alone cannot confirm its scope.")
                            .setNegativeButton("Close",null)
                            .setPositiveButton("Review app list",(d,w) -> activity.navigateToSubPage(
                                    new ScopeChecklistFragment(),"Managed apps","Review the intended apps")));
                });
            }
        });
    }

    private void action(PreferenceCategory group,String title,String summary,Runnable run) {
        addActionPref(group,title,summary,null,run);
    }

    private void go(PreferenceCategory group,String title,String summary) {
        addNavigationPref(group,0,title,summary,null,() -> show(host(),title,null));
    }

    @Override protected void buildPreferences(@NonNull PreferenceScreen screen) {
        if (host()==null) return;
        Bundle args=getArguments();
        String page=args==null?CHECK:args.getString("page",CHECK);
        switch (page) {
            case GUIDE: checklist(screen,args); break;
            case RESTART: restarts(screen); break;
            case HISTORY: history(screen); break;
            case PRACTICE: practice(screen); break;
            case RECOVER: recovery(screen); break;
            case GLASSES: glasses(screen); break;
            case AI: models(screen); break;
            case TIMELINE: AiTimeline.build(this,screen); break;
            case HELP: wizard(screen); break;
            default: overview(screen);
        }
    }

    private String edition() {
        boolean loaded=host().isModuleHookActive();
        boolean on=host().getSpoofPrefs().getBoolean(Config.K_ENABLED,Config.D_ENABLED);
        String current=Config.IS_PREVIEW ? "Preview" : "Full";
        String other=Config.IS_PREVIEW ? "Full" : "Preview";
        String packageName=Config.IS_PREVIEW ? Config.MODULE_NAMESPACE : Config.PKG_PREVIEW;
        String state=current+" · "+ModuleHealthWidget.status(on,loaded);
        try {
            android.content.pm.ApplicationInfo info=requireContext().getPackageManager()
                    .getApplicationInfo(packageName,PackageManager.MATCH_DISABLED_COMPONENTS);
            state+="\n"+other+(info.enabled ? " is installed. Open it to check its hook status." : " is disabled.");
        } catch (PackageManager.NameNotFoundException | RuntimeException ignored) {}
        return state;
    }

    private void overview(PreferenceScreen screen) {
        SettingsHost h=host();
        Context c=requireContext();
        PreferenceCategory status=addCategory(screen,"This installation");
        action(status,"Edition and hook",edition(),null);
        String other=Config.IS_PREVIEW ? Config.MODULE_NAMESPACE : Config.PKG_PREVIEW;
        android.content.Intent launch=h.safeLaunchIntent(other);
        if (launch!=null) action(status,Config.IS_PREVIEW?"Check Full":"Check Preview",
                "Open the other edition to confirm its own hook status. Settings and grants are separate.",() -> {
                    try { startActivity(launch); } catch (RuntimeException ignored) { h.showToast("Open the other edition from Apps."); }
                });
        action(status,"Root",rootResult(c),null);
        RestartAccess.State shizuku=RestartAccess.state();
        action(status,"Shizuku",shizuku==RestartAccess.State.READY ? "Connected and authorised" : shizuku.message,null);
        action(status,"Review Vector scope",
                "Choose this edition in Modules and check only the apps you want to manage. Return for the next steps.",
                h::openXposedManager);
        CompatChecker.DeviceSnapshot device=h.getDeviceSnapshot();
        if (device!=null) {
            action(status,"Galaxy AI XML",device.floatingXmlMounted ? "Mounted now. Open XML details to check the boot module."
                    : device.floatingXmlPatched ? "AI flags present. Persistence needs a separate check."
                    : "No patch detected. System-wide XML changes can affect Wallet.",
                    () -> h.navigateToSubPage(new AiXmlPatchSubFragment(),"Galaxy AI XML","Status and options"));
        }

        PreferenceCategory guide=addCategory(screen,"On this phone");
        FeatureReadiness ready=new FeatureReadiness(this);
        boolean showPhoto=ready.installed(FeatureReadiness.GALLERY);
        boolean showBrief=ready.installed(FeatureReadiness.PDI);
        for (FeatureSearch item:FeatureSearch.all()) {
            if (!(showPhoto && Config.K_OBJECT_ERASER.equals(item.key))
                    && !(showBrief && Config.K_NOW_SUITE.equals(item.key))
                    && !(Config.K_BROWSER_DEV_MENU.equals(item.key)
                    && (ready.installed(Config.BROWSER) || ready.installed(Config.BROWSER_BETA)))
                    && !(Config.K_CAMERA_OPEN_GATE.equals(item.key) && ready.installed(BetaSupport.CAMERA))) continue;
            String block=ready.blocker(item);
            action(guide,item.title,block==null?"Check the installed app, switches and next steps":block,() -> openItem(this,item));
        }
        action(guide,"Other features","Use Search, then tap the info icon beside a result for its checklist.",null);
        go(guide,GLASSES,"Inspect visible Samsung companion apps without scanning for devices");
        go(guide,TIMELINE,"Task durations and phone battery levels");
        go(guide,AI,"Which provider does what, and separate Gemini model checks");
        RestartHelper.RestartPlan plan=h.getPendingRestartPlan();
        go(guide,RESTART,plan.hasActions() ? plan.packagesToForceStop.size()+" apps"+(plan.needsSystemUiRestart?" and System UI":"")
                +" · See why each one needs to reopen" : "No pending changes recorded");

        PreferenceCategory learn=addCategory(screen,"Help and recovery");
        go(learn,PRACTICE,"Try the controls without changing real settings");
        go(learn,HELP,"Follow a symptom to the relevant check. Works offline.");
        go(learn,HISTORY,"Search local changes and results");
        go(learn,RECOVER,"Review recent problems one step at a time");
        action(learn,REPORT,"Edit a private draft before copying. Nothing is sent automatically.",this::support);
    }

    private void checklist(PreferenceScreen screen,Bundle args) {
        FeatureSearch item=null;
        for (FeatureSearch candidate:FeatureSearch.all()) {
            if (candidate.title.equals(args.getString("item")) && candidate.group.name().equals(args.getString("group"))) {
                item=candidate; break;
            }
        }
        if (item==null) { overview(screen); return; }
        SettingsHost h=host();
        final FeatureSearch selected=item;
        Map<String,Object> prefs=new HashMap<>(h.getSpoofPrefs().getAll());
        prefs.put(FeatureSearch.ALERT,ReleaseAlertJob.enabled(requireContext()));
        FeatureReadiness ready=new FeatureReadiness(this);
        String blocker=ready.blocker(item);
        PreferenceCategory checks=addCategory(screen,"Setup checklist");
        action(checks,"1. App compatibility",blocker==null ? "No known local blocker. Firmware and service availability can still vary." : blocker,null);
        for (String pkg:ready.targets(item))
            action(checks,FeatureReadiness.appName(pkg),ready.installed(pkg)?"Installed · "+h.pkgVersion(pkg):"Not available or disabled",null);
        boolean choice=item.key!=null && !Config.K_HEADLINE_LIGHTING_PRESET.equals(item.key);
        String saved=choice?(item.on(prefs)?"Switch on":"Switch off"):"View the options";
        action(checks,"2. "+saved,"Open "+item.title+" in "+item.group.title+".",() -> AppsFragment.openSaved(this,selected));
        boolean module=choice && item.group!=AppTopic.TOOLS && !Config.K_EDGE_GLOW.equals(item.key);
        if (module) {
            action(checks,"3. Module and Vector",edition()+"\nThe app can’t verify another app’s running hooks here.",
                    () -> h.navigateToSubPage(new ScopeChecklistFragment(),"Managed apps","Review Vector scope"));
        }
        String key=FeatureReadiness.labKey(item.key);
        if (key!=null) {
            GalaxyLabsOverlapHelper.OverlapReport report=GalaxyLabsOverlapHelper.detect(requireContext());
            if (report.galaxyLabsInstalled) action(checks,"Galaxy Labs",report.setting(key)+". Use one module for this option.",null);
        }
        if (h.getPendingRestartPlan().hasActions()) go(checks,RESTART,"Review pending apps before testing.");
        String help=advice(item);
        if (help!=null) action(checks,"How to check",help,null);
        String tag="observed."+item.group.name()+"."+item.title;
        SharedPreferences local=local(requireContext());
        long last=local.getLong(tag,0);
        String result=last==0?"No result recorded":(last>0?"You reported it working":"You reported a problem")
                +" · "+stamp(Math.abs(last));
        action(checks,"Your last test",result+". Record a result after trying it yourself.",() -> {
            String[] options={"Worked","Didn’t work","Forget this result"};
            SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext()).setTitle(selected.title)
                    .setItems(options,(d,n) -> {
                        if (!isAdded()) return;
                        long at=System.currentTimeMillis();
                        local.edit().putLong(tag,n==0?at:n==1?-at:0).apply();
                        if (n<2) ReviewHistory.add(requireContext(),n==0,selected.title+" · your test");
                        reloadScreen();
                    }).setNegativeButton("Cancel",null));
        });
    }

    static String advice(FeatureSearch item) {
        if (Config.K_GALLERY_AI_MENU.equals(item.key))
            return "Select 5–30 local items in Gallery. A missing Shorts button points to the app version, menu or scope. A failed export after tapping Create is a separate Gallery or Studio issue. Try a smaller selection and check free storage.";
        if (Config.K_VIDEO_TAB.equals(item.key) || "Gen video settings".equals(item.title))
            return "The switch controls a Photo Editor tab. Samsung handles Generate. If the tab opens but generation fails, check Samsung account, network, region and service support. Your OneUi Pro Gemini key does not authorise Samsung’s service.";
        if ("Recompose".equals(item.title) || Config.K_OBJECT_ERASER.equals(item.key))
            return "Try Photo Assist in Gallery with a local photo. A missing control points to Photo Editor, scope or software compatibility. If Recompose opens but fails, check Samsung account and service access. A successful Gemini check does not test Samsung’s service.";
        if (item.group==AppTopic.CAMERA) return cameraAdvice(item.key);
        if (item.group==AppTopic.GEMINI)
            return "Open the supported activity and put it in the background. Look for its ongoing notification first. A lighting preview alone cannot create a live notification.";
        if (item.group==AppTopic.HEALTH) return "Open Samsung Health → Mindfulness → Mood. Shortcut destinations can vary by version.";
        return null;
    }

    static String cameraAdvice(String key) {
        if (Config.K_CAMERA_OPEN_GATE.equals(key)) return "Use Pro video at 4:3, 1920 × 1440, 30 fps. UHD and 60 fps are different recording profiles.";
        if (BetaSupport.CINEMA.equals(key)) return "Rear Portrait video needs FHD at 24 fps with HDR video off. Enable the 24 fps option first. UHD and HDR conflict with Cinematic look.";
        if (Config.K_PORTRAIT_24.equals(key)) return "Use rear Portrait video → Video size → FHD → 24 fps. Turn off HDR before trying Cinematic look.";
        return "Open the document scanner from Camera and check the two-page option.";
    }

    private void restarts(PreferenceScreen screen) {
        SettingsHost h=host();
        PreferenceCategory group=addCategory(screen,"Apps that need to reload settings");
        RestartHelper.RestartPlan plan=h.getPendingRestartPlan();
        if (!plan.hasActions()) { action(group,"Up to date","No pending restarts recorded.",null); return; }
        Map<String,Set<String>> why=new LinkedHashMap<>();
        SettingsActivity activity=(SettingsActivity)requireActivity();
        PendingRestartStore.State pending=activity.pendingForReview();
        if (pending!=null) {
            RestartHelper.computePlan(pending.baseline,activity.readSnapshot(),why);
            for (String pkg:pending.failedPackages)
                why.computeIfAbsent(pkg,k -> new LinkedHashSet<>()).add("Last restart failed");
        }
        if (plan.needsSystemUiRestart) action(group,"System UI",pending!=null && pending.failedSystemUi ?
                "Previous restart failed" : "Headline or Galaxy AI version changed. The status bar may briefly disappear.",null);
        for (String pkg:plan.packagesToForceStop) {
            String label=FeatureReadiness.appName(pkg);
            try {
                PackageManager pm=requireContext().getPackageManager();
                label=pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString();
            } catch (PackageManager.NameNotFoundException | RuntimeException ignored) {}
            action(group,label,String.join(" · ",why.getOrDefault(pkg,Collections.singleton("Reload changed preferences")))
                    +"\n"+pkg,null);
        }
        action(group,"Review before restarting","Save open work first. A restart can close these apps.",h::openPendingRestartSheet);
    }

    private void practice(PreferenceScreen screen) {
        PreferenceCategory group=addCategory(screen,"Practice only");
        action(group,"Try a switch","These switches are examples. They never save to your real settings, open Samsung apps or restart anything.",null);
        for (String title:new String[]{"Photo Assist","Shorts button","Open Gate","24 fps in Portrait video","Cinematic look"}) {
            boolean depends="Cinematic look".equals(title);
            String text=depends ? "Turn on 24 fps first. Use rear FHD with HDR off." : "Practice setting";
            addSwitchPref(group,title,text,practice.contains(title),!depends || practice.contains("24 fps in Portrait video"),checked -> {
                if (checked) practice.add(title);
                else {
                    practice.remove(title);
                    if ("24 fps in Portrait video".equals(title)) practice.remove("Cinematic look");
                }
                if (getView()!=null) getView().post(this::reloadScreen);
            });
        }
        Set<String> wouldRestart=new LinkedHashSet<>();
        if (practice.contains("Shorts button") || practice.contains("Photo Assist")) wouldRestart.add("Gallery");
        if (practice.contains("Photo Assist")) wouldRestart.add("Photo Editor");
        if (practice.contains("Open Gate") || practice.contains("24 fps in Portrait video")) wouldRestart.add("Camera");
        action(group,"Example review",wouldRestart.isEmpty() ? "Try a switch to see an example." :
                "Example apps that would need to reopen\n"+String.join(", ",wouldRestart),null);
        action(group,"Reset practice","Clear the example selections.",() -> {practice.clear();reloadScreen();});
    }

    private void recovery(PreferenceScreen screen) {
        PreferenceCategory group=addCategory(screen,"Review before changing anything");
        action(group,"1. Protect your settings","Save a local backup of the supported preferences. App data and keys are excluded.",host()::startSettingsBackup);
        go(group,HISTORY,"2. Identify the last switch or failed restart before the problem began.");
        action(group,"3. Review enabled switches","Open Features → Search → Enabled only. Revert one recent change and retest before changing another.",
                () -> host().selectTab(R.id.nav_system));
        go(group,RESTART,"4. Check which apps need reopening. Save work first.");
        action(group,"5. Restore a known backup","Review the exact differences and cancel if anything looks wrong.",host()::startSettingsRestore);
        action(group,REPORT,"Create a private, editable report if the problem returns.",this::support);
    }

    private void wizard(PreferenceScreen screen) {
        PreferenceCategory group=addCategory(screen,"What happened?");
        for (String[] pair:new String[][] {
                {"Shorts won’t create a video","Shorts button"},
                {"Recompose didn’t finish","Recompose"},
                {"Gen video won’t start","Gen video tab"},
                {"Open Gate is missing","Open Gate"},
                {"Cinematic look is missing","Cinematic look in Portrait video"},
                {"Bixby setup failed","Enable AI Select & Ask Bixby"},
                {"A Health shortcut moved","Open Mood summary"},
                {"Gemini Live is missing","Gemini Live in Headline"}}) {
            for (FeatureSearch item:FeatureSearch.all()) if (pair[1].equals(item.title)) {
                action(group,pair[0],"Check "+item.group.title, () -> openItem(this,item));
                break;
            }
        }
        go(group,AI,"AI providers and connection problems");
        go(group,RESTART,"A change hasn’t appeared");
        go(group,RECOVER,"OneUi Pro keeps closing");
    }

    private AppCompatEditText field(String hint,String value,boolean multiline) {
        AppCompatEditText field=new AppCompatEditText(requireContext());
        field.setHint(hint);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | (multiline?InputType.TYPE_TEXT_FLAG_MULTI_LINE:0));
        field.setSingleLine(!multiline);
        field.setMaxLines(multiline ? 11 : 1);
        field.setMinLines(multiline ? 4 : 1);
        field.setMinHeight(Math.round(48*getResources().getDisplayMetrics().density));
        field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        field.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO);
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        field.setSaveEnabled(false);
        field.setText(value);
        return field;
    }

    private LinearLayout form(AppCompatEditText field) {
        LinearLayout box=new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int pad=Math.round(20*getResources().getDisplayMetrics().density);
        box.setPadding(pad,0,pad,0);
        box.addView(field,new LinearLayout.LayoutParams(-1,-2));
        return box;
    }

    private void history(PreferenceScreen screen) {
        Context app=requireContext().getApplicationContext();
        PreferenceCategory tools=addCategory(screen,"This edition only");
        addSwitchPref(tools,"Keep recent changes","Up to "+ReviewHistory.LIMIT+" local results. No setting values or notification content.",
                ReviewHistory.enabled(app),true,on -> ReviewHistory.setEnabled(app,on));
        action(tools,"Search history",filter.isEmpty()?"Search by feature or outcome":filter,() -> {
            AppCompatEditText input=field("For example, Photo Assist or failed",filter,false);
            SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext()).setTitle("Search changes")
                    .setView(form(input)).setPositiveButton("Find",(d,w) -> {filter=String.valueOf(input.getText()).trim();reloadScreen();})
                    .setNeutralButton("Clear filter",(d,w) -> {filter="";reloadScreen();})
                    .setNegativeButton("Cancel",null));
        });
        action(tools,"Clear history","Delete the saved records. Current settings will stay the same.",() ->
                SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext()).setTitle("Clear history?")
                        .setMessage("This cannot be undone.").setNegativeButton("Cancel",null)
                        .setPositiveButton("Clear",(d,w) -> { ReviewHistory.clear(app); filter=""; reloadScreen(); })));
        PreferenceCategory entries=addCategory(screen,"Newest first");
        List<String> results=ReviewHistory.lines(app,filter);
        if (results.isEmpty()) action(entries,"No changes to show",filter.isEmpty()?"Records start with this version.":"Try another search.",null);
        for (String record:results) {
            String[] bits=record.split("\t",3);
            if (bits.length!=3) continue;
            try { action(entries,bits[2],bits[1]+" · "+stamp(Long.parseLong(bits[0])),null); }
            catch (NumberFormatException ignored) {}
        }
    }

    private void support() {
        SettingsHost h=host();
        String report=(Config.IS_PREVIEW?"Preview":"Full")+" "+h.installedVersionName()
                +"\nAndroid "+android.os.Build.VERSION.RELEASE+"\n"
                +ModuleHealthWidget.status(h.getSpoofPrefs().getBoolean(Config.K_ENABLED,Config.D_ENABLED),h.isModuleHookActive())
                +"\nPending app restarts  "+h.getPendingRestartPlan().packagesToForceStop.size()
                +"\n\nWhat I tried\n\nWhat I expected\n\nWhat happened\n";
        AppCompatEditText input=field("Describe what happened",report,true);
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext()).setTitle(REPORT)
                .setMessage("Review the draft and leave out keys, conversations and personal details. Copy puts it on the system clipboard.")
                .setView(form(input)).setPositiveButton("Copy",(d,w) ->
                        h.copyToClipboard(REPORT,String.valueOf(input.getText()),"Report copied"))
                .setNegativeButton("Discard",null));
    }

    static boolean requested(String[] permissions,String name) {
        return permissions!=null && Arrays.asList(permissions).contains(name);
    }

    private void glasses(PreferenceScreen screen) {
        PreferenceCategory apps=addCategory(screen,"Software checks only");
        FeatureReadiness ready=new FeatureReadiness(this);
        String nearby="com.samsung.android.mydevice", manager="com.samsung.wearable.armanager";
        String status="com.samsung.wearable.glasses.permission.CONNECTION_STATUS";
        String access="com.samsung.wearable.manager.permission.ACCESS_AR_MANAGER";
        boolean managerAvailable=ready.installed(manager);
        action(apps,"AR Manager",managerAvailable ? "Installed · "+host().pkgVersion(manager) : "Not detected or disabled",null);
        String result="No visible Nearby devices component.";
        if (ready.installed(nearby)) {
            try {
                android.content.pm.PackageInfo info=ready.pm.getPackageInfo(nearby,PackageManager.GET_PERMISSIONS);
                boolean connection=requested(info.requestedPermissions,status);
                boolean integration=requested(info.requestedPermissions,access);
                action(apps,"Nearby devices",String.valueOf(info.versionName),null);
                action(apps,"Glasses connection status",connection?"Requested by Nearby devices":"Permission request not found",null);
                action(apps,"AR Manager access",integration?"Requested by Nearby devices":"Permission request not found",null);
                result=connection && integration && managerAvailable
                        ? "Both software signals are present. Hardware support and pairing are unverified."
                        : "Some companion software signals are missing. Check for compatible Samsung updates.";
            } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
                result="The component’s declared permissions are unavailable.";
            }
        }
        action(apps,"What this means",result+" No scan, pairing attempt or permission request is made.",null);
    }

    static String modelMessage(CollectionsAiClient.TestState state) {
        switch (state) {
            case VERIFIED: return "Google returned model details. Generation and billing are untested.";
            case NEED_KEY: return "Save a Gemini key in AI provider first.";
            case REJECTED: return "Google rejected access. Check the key and project restrictions.";
            case MODEL_UNAVAILABLE: return "The model isn’t available to this project or region.";
            case QUOTA_REACHED: return "Usage limit reached. Review your quota before trying again.";
            case NETWORK_UNAVAILABLE: return "Couldn’t reach the service. Check your connection.";
            case CONFIG_CHANGED: return "Your settings changed. Check again.";
            default: return "No access result yet.";
        }
    }

    private void models(PreferenceScreen screen) {
        Context c=requireContext();
        PreferenceCategory who=addCategory(screen,"Who handles each action");
        String provider=CollectionsKeyStore.providerDisplayName(CollectionsKeyStore.getActiveProvider(c));
        action(who,"Manual text prompts",provider+" · uses the selected provider and model",null);
        action(who,"Local notification summaries and photo slideshows","OneUi Pro on this phone",null);
        action(who,"Arrange with Gemini, Gemini image edit and video","Google · only when you choose those actions",null);
        action(who,"Gallery Create, Recompose and Generate","Samsung apps and services. OneUi Pro's Gemini key cannot verify Samsung service access.",null);
        action(who,"AI provider","Review provider and key settings.",() ->
                host().navigateToSubPage(new MyCollectionsAiFragment(),"AI provider","Manual prompts and Gemini"));
        PreferenceCategory group=addCategory(screen,"Gemini model checks");
        for (String[] test:new String[][]{{"Text",SetupHelpClient.DEFAULT_MODEL},{"Image",GalleryImage.MODEL},{"Video",VideoRequest.MODEL}}) {
            String type=test[0],model=test[1];
            Preference check=addActionPref(group,type+" access",model+"\n"+models.getOrDefault(type,"Check model availability without generating content."),
                    null,() -> confirmModel(type,model));
            check.setEnabled(!checking.contains(type));
        }
    }

    private void confirmModel(String type,String model) {
        Context app=requireContext().getApplicationContext();
        if (!CollectionsKeyStore.hasApiKey(app,"gemini")) {
            models.put(type,modelMessage(CollectionsAiClient.TestState.NEED_KEY));
            reloadScreen();
            return;
        }
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext()).setTitle("Check "+type.toLowerCase(Locale.ROOT)+" access?")
                .setMessage("Send the saved Gemini credential to Google to request details for "+model+"? No prompt, photo or video will be sent. A successful check does not guarantee generation.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton("Check",(d,w) -> {
                    if (!isResumed() || !checking.add(type)) return;
                    models.put(type,"Checking model…");
                    reloadScreen();
                    android.os.Handler ui=new android.os.Handler(android.os.Looper.getMainLooper());
                    host().runBackground(() -> {
                        String fingerprint=CollectionsKeyStore.currentFingerprint(app,"gemini");
                        CollectionsAiClient.TestResult result=CollectionsAiClient.testConnection("gemini",model,"",
                                CollectionsKeyStore.readApiKey(app,"gemini"));
                        CollectionsAiClient.TestState outcome=Objects.equals(fingerprint,CollectionsKeyStore.currentFingerprint(app,"gemini"))
                                ? result.state : CollectionsAiClient.TestState.CONFIG_CHANGED;
                        ui.post(() -> {
                            checking.remove(type);
                            models.put(type,modelMessage(outcome));
                            if (!isResumed() || getView()==null) return;
                            OneUiHaptics.play(getView(),outcome==CollectionsAiClient.TestState.VERIFIED
                                    ? OneUiHaptics.Effect.CONFIRM : OneUiHaptics.Effect.REJECT);
                            reloadScreen();
                        });
                    });
                }));
    }
}
