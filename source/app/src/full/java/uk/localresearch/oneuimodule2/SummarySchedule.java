package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Calendar;
import java.util.Map;
import java.util.UUID;

final class SummarySchedule {
    static boolean quiet(SharedPreferences p, Calendar time) {
        if (!p.getBoolean("quiet",false)) return false;
        int a=p.getInt("from",1320), b=p.getInt("to",420);
        int m=time.get(Calendar.HOUR_OF_DAY)*60+time.get(Calendar.MINUTE);
        return a<b ? m>=a && m<b : a>b && (m>=a || m<b);
    }

    static Calendar next(SharedPreferences p, Calendar now) {
        // Check yesterday too. A reminder deferred overnight must survive an early reboot.
        Calendar best=null;
        for(int i=-1;i<=2;i++) {
            Calendar time=(Calendar) now.clone();
            time.add(Calendar.DAY_OF_YEAR,i);
            int d=time.get(Calendar.DAY_OF_WEEK);
            int weekday=p.getInt("minute",1080);
            int m=d==Calendar.SATURDAY || d==Calendar.SUNDAY ? p.getInt("weekend",weekday) : weekday;
            time.set(Calendar.HOUR_OF_DAY,m/60);
            time.set(Calendar.MINUTE,m%60);
            time.set(Calendar.SECOND,0);
            time.set(Calendar.MILLISECOND,0);
            if (quiet(p,time)) time=BriefReminder.next(time,p.getInt("to",420));
            if(time.after(now) && (best==null || time.before(best))) best=time;
        }
        return best;
    }

    private static SharedPreferences pauses(Context c) {
        return c.getSharedPreferences("summary_pauses",Context.MODE_PRIVATE);
    }
    private static String id(Context c,String pkg,String title) {
        SharedPreferences p=pauses(c);
        String seed=p.getString("salt",null);
        if(seed==null) { seed=UUID.randomUUID().toString(); p.edit().putString("salt",seed).apply(); }
        try {
            return Base64.encodeToString(MessageDigest.getInstance("SHA-256")
                    .digest((seed+"\n"+pkg+"\n"+title).getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
        } catch (java.security.NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }
    static void mute(Context c,String pkg,String title) {
        pauses(c).edit().putLong(id(c,pkg,title),System.currentTimeMillis()+86400000L).apply();
    }
    static boolean paused(Context c,String pkg,String title) {
        if (title.isEmpty() || !pauses(c).contains("salt")) return false;
        return pauses(c).getLong(id(c,pkg,title),0L)>System.currentTimeMillis();
    }
    static int prune(Context c) {
        SharedPreferences p=pauses(c);
        int active=0;
        for(Map.Entry<String,?> e:p.getAll().entrySet()) {
            if(!(e.getValue() instanceof Long)) continue;
            if((Long)e.getValue()<=System.currentTimeMillis()) p.edit().remove(e.getKey()).apply();
            else active++;
        }
        return active;
    }
    static void reset(Context c) { pauses(c).edit().clear().apply(); }
}
