package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.os.SystemClock;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import java.util.Locale;

/** Short-lived timing for explicit tasks. The allowed labels cannot contain a prompt, account, filename or endpoint. */
final class AiTimeline {
    enum Kind {
        VIDEO("Video generation"), STATUS("Video status"), IMAGE("Image edit"),
        SHORT("Short sequencing and export"), PROMPT("Text request"), GUIDE("Setup helper");
        final String title;
        Kind(String title) { this.title=title; }
    }
    private static final int LIMIT=24;
    private static SharedPreferences store(Context app) {
        return app.getSharedPreferences("ai_activity_v1",Context.MODE_PRIVATE);
    }
    private static int battery(Context c) {
        try {
            BatteryManager b=c.getSystemService(BatteryManager.class);
            if (b!=null) {
                int level=b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                if (level>=0 && level<=100) return level;
            }
        } catch (RuntimeException ignored) {}
        return -1;
    }
    static String delta(int start,int end) {
        if (start<0 || start>100 || end<0 || end>100) return "Battery unavailable";
        return "Phone battery "+start+"% → "+end+"%";
    }

    static final class Session implements AutoCloseable {
        private final Context app;
        private final Kind task;
        private final long generation,at,started;
        private final int before;
        private Session(Context context,Kind task) {
            app=context.getApplicationContext();
            this.task=task;
            generation=store(app).getLong("generation",0);
            at=System.currentTimeMillis();
            started=SystemClock.elapsedRealtime();
            before=battery(app);
        }
        @Override public void close() {
            long elapsed=SystemClock.elapsedRealtime()-started;
            int after=battery(app);
            synchronized (AiTimeline.class) {
                SharedPreferences p=store(app);
                if (!p.getBoolean("keep",true) || generation!=p.getLong("generation",0)) return;
                int slot=p.getInt("next",0);
                String line=task.title+"\t"+at+"\t"+elapsed+"\t"+before+"\t"+after;
                p.edit().putString("entry"+slot,line).putInt("next",(slot+1)%LIMIT).apply();
            }
        }
    }

    static Session start(Context context,Kind kind) {
        return kind==null || !store(context).getBoolean("keep",true) ? null : new Session(context,kind);
    }

    static synchronized void clear(Context context) {
        SharedPreferences p=store(context);
        p.edit().clear().putBoolean("keep",p.getBoolean("keep",true))
                .putLong("generation",p.getLong("generation",0)+1).apply();
    }
    static void build(ReviewTools owner, PreferenceScreen screen) {
        PreferenceCategory group=owner.addCategory(screen,"AI activity");
        Context app=owner.requireContext().getApplicationContext();
        SharedPreferences p=store(app);
        owner.addSwitchPref(group,"Keep task timings","Last 24 tasks on this phone. Battery changes include the entire device and charging. Time includes waiting for servers, even on failed requests.",
                p.getBoolean("keep",true),true,on -> p.edit().putBoolean("keep",on).putLong("generation",p.getLong("generation",0)+1).apply());
        owner.addActionPref(group,"Clear timeline","No images, prompts or key details are saved here.",null,() ->
                SeslGlassHelper.showGlassDialog(new androidx.appcompat.app.AlertDialog.Builder(owner.requireContext())
                        .setTitle("Clear AI activity?").setMessage("This deletes the local task timings.")
                        .setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,w) -> {
                            clear(app); owner.reloadScreen();
                        })));
        PreferenceCategory entries=owner.addCategory(screen,"Recent tasks");
        int head=p.getInt("next",0);
        for (int i=1;i<=LIMIT;i++) {
            String row=p.getString("entry"+((head-i+LIMIT)%LIMIT),null);
            if (row==null) continue;
            String[] fields=row.split("\t");
            if (fields.length!=5) continue;
            try {
                String summary=ReviewTools.stamp(Long.parseLong(fields[1]))+" · "
                        +String.format(Locale.getDefault(),"%.1f s",Long.parseLong(fields[2])/1000d)
                        +"\n"+delta(Integer.parseInt(fields[3]),Integer.parseInt(fields[4]));
                owner.addActionPref(entries,fields[0],summary,null,null);
            } catch (NumberFormatException ignored) {}
        }
        if (entries.getPreferenceCount()==0) owner.addActionPref(entries,"No timings yet",
                "After a request, check here to compare duration and phone battery levels.",null,null);
    }
}
