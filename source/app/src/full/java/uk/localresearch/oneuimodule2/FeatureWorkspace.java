package uk.localresearch.oneuimodule2;

import android.content.*;
import android.os.Build;
import android.text.InputFilter;
import android.widget.EditText;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.*;
import java.util.*;
import org.json.*;

/** A private, versioned whitelist, deliberately separate from global backup, credentials and permissions. */
public final class FeatureWorkspace extends BaseSeslPrefsFragment {
    static final String[] CAMERA={Config.K_PRO_SCAN,Config.K_CAMERA_OPEN_GATE,Config.K_PORTRAIT_24,Config.K_CINEMATIC_LOOK,Config.K_AUTO_PORTRAIT};
    private static final String[] AI={Config.K_GALLERY_AI_MENU,Config.K_GALLERY_SMART_LASSO,Config.K_GALLERY_SEARCH_SUMMARY,
            Config.K_GALLERY_CREATE_MOVIE,Config.K_OBJECT_ERASER,Config.K_VIDEO_TAB,Config.K_LIVE_EFFECT_GS};
    private static final String[] DAILY={Config.K_GALLERY_LIVE_WALLPAPER,Config.K_SMART_VIEW,
            Config.K_HEALTH_ASSIST,Config.K_EDGE_PANEL,Config.K_PROACTIVE_ASSISTANCE};
    private static final Set<String> ALLOWED=new LinkedHashSet<>();
    static { for(String[] group:new String[][]{CAMERA,AI,DAILY}) Collections.addAll(ALLOWED,group); }
    private static final String PINS="pins",PROFILE="profile:",FIRMWARE="baseline";
    private static SharedPreferences observed;
    private static SharedPreferences.OnSharedPreferenceChangeListener listener;
    private static Map<String,Object> last;
    private static long stamp;
    static void open(SettingsHost h) { h.navigateToSubPage(new FeatureWorkspace(),"My setup","Favourites and comparisons"); }
    private static SharedPreferences local(Context c) { return c.getSharedPreferences("my_setup_v1",Context.MODE_PRIVATE); }

    private static String identity(FeatureSearch f) { return f.group.name()+"|"+(f.key==null?f.title:f.key); }
    static void togglePin(BaseSeslPrefsFragment owner,FeatureSearch item) {
        SharedPreferences p=local(owner.requireContext());
        Set<String> list=new HashSet<>(p.getStringSet(PINS,Collections.emptySet()));
        boolean add=list.add(identity(item));
        if(!add) list.remove(identity(item));
        p.edit().putStringSet(PINS,list).apply();
        owner.host().showToast(add?"Saved in Settings → My setup":"Removed from favourites");
    }

    static Map<String,Object> safe(Map<String,?> all,Collection<String> keys) {
        Map<String,Object> result=new LinkedHashMap<>();
        for(String k:keys) if(ALLOWED.contains(k)) {
            Object v=all.get(k);
            // Null means inherit the installed default. It is not the same as false.
            result.put(k,v instanceof Boolean?v:JSONObject.NULL);
        }
        return result;
    }
    static void attach(Context context,SharedPreferences prefs) {
        if(prefs==null || prefs==observed) return;
        if(observed!=null) observed.unregisterOnSharedPreferenceChangeListener(listener);
        SharedPreferences storage=local(context);
        observed=prefs;
        last=safe(prefs.getAll(),ALLOWED);
        listener=(p,key)->{
            if(key!=null && !ALLOWED.contains(key)) return;
            Map<String,Object> after=safe(p.getAll(),ALLOWED);
            if(last.equals(after)) return;
            long now=android.os.SystemClock.elapsedRealtime();
            if(stamp==0 || now-stamp>650) storage.edit().putString("undo",new JSONObject(last).toString()).apply();
            stamp=now;
            last=after;
        };
        observed.registerOnSharedPreferenceChangeListener(listener);
    }

    private static String title(String key) {
        for(FeatureSearch hit:FeatureSearch.all()) if(key.equals(hit.key)) return hit.title;
        String label=key.replace('_',' ');
        return Character.toUpperCase(label.charAt(0))+label.substring(1);
    }
    private static String value(Object v) { return v instanceof Boolean ? ((Boolean)v?"On":"Off") : "Default"; }
    private JSONObject switches() { return new JSONObject(safe(host().getSpoofPrefs().getAll(),ALLOWED)); }
    static String differences(JSONObject target,JSONObject current) {
        StringBuilder b=new StringBuilder();
        for(String k:ALLOWED) {
            Object next=target.opt(k);
            if(!(next instanceof Boolean) && next!=JSONObject.NULL) continue;
            if(!Objects.equals(current.opt(k),next))
                b.append(title(k)).append("  ·  ").append(value(current.opt(k))).append(" → ").append(value(next)).append('\n');
        }
        return b.toString();
    }
    private void show(String title,String body) {
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext()).setTitle(title)
                .setMessage(body).setPositiveButton("Close",null));
    }
    private void preview(String title,JSONObject target) {
        String delta=differences(target,switches());
        if(delta.isEmpty()) { show(title,"These switches already match.");return; }
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext()).setTitle(title)
            .setMessage(delta+"\nOnly the listed app switches will change. Review pending restarts afterwards. No root commands or XML patches will run.")
            .setPositiveButton("Apply switches",(d,w)->{
                if(!isAdded())return;
                JSONObject now=switches();
                if(!delta.equals(differences(target,now))) {preview(title,target);return;}
                local(requireContext()).edit().putString("undo",now.toString()).apply();
                stamp=0;
                SharedPreferences.Editor e=host().getSpoofPrefs().edit();
                for(String key:ALLOWED) {
                    Object v=target.opt(key);
                    if(v==JSONObject.NULL) e.remove(key);
                    else if(v instanceof Boolean) e.putBoolean(key,(Boolean)v);
                }
                e.apply();
                ReviewHistory.add(requireContext(),true,"Applied reviewed switches");
                host().onPrefChanged(); host().refreshAllState(); reloadScreen();
            }).setNegativeButton("Cancel",null));
    }
    private void save() {
        Context c=requireContext();
        EditText name=new EditText(c);
        name.setSingleLine(true);
        name.setHint("Name your setup");
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(36)});
        String[] groups={"Camera","Gallery AI","Everyday","All supported switches"};
        int[] choice={0};
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(c).setTitle("Save setup")
            .setView(name).setSingleChoiceItems(groups,0,(d,i)->choice[0]=i)
            .setPositiveButton("Save",(d,w)->{
                String label=name.getText().toString().trim();
                if(label.isEmpty())label=groups[choice[0]];
                String key=PROFILE+label;
                if(local(c).contains(key)) {host().showToast("That name is in use. Choose a different name."); return;}
                Collection<String> keys=choice[0]==3 ? ALLOWED : Arrays.asList(new String[][]{CAMERA,AI,DAILY}[choice[0]]);
                local(c).edit().putString(key,new JSONObject(safe(host().getSpoofPrefs().getAll(),keys)).toString()).apply();
                reloadScreen();
            }).setNegativeButton("Cancel",null));
    }
    private void profile(String key) {
        Context c=requireContext();
        String label=key.substring(PROFILE.length());
        JSONObject selected=read(local(c).getString(key,"{}"));
        String[] actions={"Compare and apply","Share switches only","Delete setup"};
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(c).setTitle(label).setItems(actions,(d,i)->{
            if(i==0) preview(label,selected);
            else if(i==1) {
                String data=share(selected);
                SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(c).setTitle("Review before sharing")
                    .setMessage(data).setNegativeButton("Cancel",null).setPositiveButton("Share",(v,w)->{
                        Intent share=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,data);
                        startActivity(Intent.createChooser(share,"Share setup"));
                    }));
            } else SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(c).setTitle("Delete saved setup?")
                    .setPositiveButton("Delete",(v,w)->{local(c).edit().remove(key).apply();reloadScreen();})
                    .setNegativeButton("Cancel",null));
        }));
    }
    static String share(JSONObject selected) {
        JSONObject copy=new JSONObject();
        try {
            for(String key:ALLOWED) {
                Object v=selected.opt(key);
                if(v instanceof Boolean || v==JSONObject.NULL) copy.put(key,v);
            }
            return copy.toString(2);
        } catch(JSONException e) { return "{}"; }
    }
    private static JSONObject read(String value) {
        try { return new JSONObject(value); } catch(Exception e) { return new JSONObject(); }
    }

    static final String[] SAMSUNG={"com.sec.android.app.camera","com.samsung.android.app.galaxyraw",
            "com.sec.android.gallery3d","com.sec.android.mimage.photoretouching","com.samsung.android.app.notes",
            "com.samsung.android.app.spage","com.samsung.android.app.smartcapture","com.samsung.android.smartsuggestions",
            "com.samsung.android.bixby.agent","com.sec.android.app.sbrowser","com.sec.android.app.sbrowser.beta",
            "com.sec.android.app.shealth","com.samsung.android.honeyboard","com.samsung.android.app.cameraassistant"};
    private JSONObject snapshot() {
        JSONObject result=new JSONObject();
        try {
            result.put("Firmware",Build.DISPLAY);
            result.put("Android",Build.VERSION.RELEASE);
            result.put("Switches",switches());
            for(String pkg:SAMSUNG) result.put(pkg,Objects.toString(host().pkgVersion(pkg),"Unavailable"));
        } catch(JSONException ignored) { }
        return result;
    }
    private void compare(boolean apps) {
        JSONObject old=read(local(requireContext()).getString(FIRMWARE,"{}")), now=snapshot();
        StringBuilder report=new StringBuilder();
        if(!apps) {
            report.append(old.optString("Firmware")).append(" → ").append(Build.DISPLAY)
                .append("\nAndroid ").append(old.optString("Android")).append(" → ").append(Build.VERSION.RELEASE)
                .append("\n\nSwitch changes\n");
            String changed=differences(switches(),old.optJSONObject("Switches"));
            report.append(changed.isEmpty()?"No changes":changed);
        } else for(String pkg:SAMSUNG) if(!now.optString(pkg).equals(old.optString(pkg))) {
            String name=pkg;
            try { android.content.pm.PackageManager pm=requireContext().getPackageManager();
                name=pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString(); } catch(Exception ignored) {}
            report.append(name).append("\n").append(old.optString(pkg)).append(" → ").append(now.optString(pkg)).append("\n\n");
        }
        show(apps?"Samsung app changes":"Before and after the beta",report.length()==0?"No version changes found.":report.toString());
    }

    private final LocalInspection inspect=new LocalInspection(this);
    @Override protected void buildPreferences(PreferenceScreen screen) {
        Context c=requireContext();
        SharedPreferences p=local(c);
        PreferenceCategory favourites=addCategory(screen,"Favourites");
        Set<String> ids=p.getStringSet(PINS,Collections.emptySet());
        if(ids.isEmpty()) addActionPref(favourites,"Pin a favourite","Touch and hold a search result to put it here.",null,()->host().selectTab(R.id.nav_system));
        for(FeatureSearch hit:FeatureSearch.all()) if(ids.contains(identity(hit))) {
            addActionPref(favourites,hit.title,hit.group.title,null,()-> AppsFragment.openSaved(this,hit));
        }
        PreferenceCategory profile=addCategory(screen,"Saved setups");
        addActionPref(profile,"Save current setup","Camera, Gallery AI or everyday switches. Excludes accounts, keys, root actions and live patches.",null,this::save);
        for(String key:new TreeSet<>(p.getAll().keySet())) if(key.startsWith(PROFILE))
            addActionPref(profile,key.substring(PROFILE.length()),"Compare, apply or share",null,()->profile(key));
        if(p.contains("undo")) addActionPref(profile,"Undo last changes","Review the previous group of supported switches.",null,
                ()->preview("Undo changes",read(p.getString("undo","{}"))));
        PreferenceCategory compare=addCategory(screen,"Before and after");
        if(p.contains(FIRMWARE)) {
            addActionPref(compare,"Compare firmware and switches","Review changes since your snapshot.",null,()->compare(false));
            addActionPref(compare,"Samsung app changes","Compare versions of supported apps.",null,()->compare(true));
        }
        addActionPref(compare,p.contains(FIRMWARE)?"Replace snapshot":"Save a snapshot",
            "Remember this software version and setup before an update.",null,()->{
                Runnable take=()->{p.edit().putString(FIRMWARE,snapshot().toString()).apply(); reloadScreen();};
                if(!p.contains(FIRMWARE))take.run();
                else SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(c).setTitle("Replace your previous snapshot?")
                        .setNegativeButton("Cancel",null).setPositiveButton("Replace",(d,w)->take.run()));
            });
        PreferenceCategory check=addCategory(screen,"Check a file");
        addActionPref(check,"Inspect a Samsung APK","Compare an app with the installed version without installing it.",null,inspect::apk);
        addActionPref(check,"Check Open Gate","Read frame timing and dimensions from a selected clip.",null,inspect::clip);
    }
}
