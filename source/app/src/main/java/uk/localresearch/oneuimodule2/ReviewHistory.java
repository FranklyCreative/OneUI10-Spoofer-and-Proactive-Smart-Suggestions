package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Device-local journal of setting names and outcomes only. No values, data, package lists or diagnostics. */
final class ReviewHistory {
    static final int LIMIT=80;
    private static final String FILE="feature_review_history_v1";
    private static SharedPreferences store(Context c) { return c.getSharedPreferences(FILE,Context.MODE_PRIVATE); }

    static synchronized void add(Context c, boolean ok, String label) {
        if (BuildConfig.IS_PLAY_FLAVOR) return;
        SharedPreferences prefs=store(c);
        if (!prefs.getBoolean("enabled",true)) return;
        int slot=prefs.getInt("head",0);
        String line=System.currentTimeMillis()+"\t"+(ok ? "Success" : "Failed")+"\t"+label;
        prefs.edit().putString("change"+slot,line).putInt("head",(slot+1)%LIMIT).apply();
    }

    static synchronized List<String> lines(Context c,String query) {
        SharedPreferences p=store(c);
        List<String> out=new ArrayList<>();
        int head=p.getInt("head",0);
        for (int i=1;i<=LIMIT;i++) {
            String record=p.getString("change"+((head+LIMIT-i)%LIMIT),null);
            if (record!=null && record.toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT)))
                out.add(record);
        }
        return out;
    }

    static boolean enabled(Context c) { return store(c).getBoolean("enabled",true); }
    static void setEnabled(Context c,boolean value) { store(c).edit().putBoolean("enabled",value).apply(); }
    static synchronized void clear(Context c) {
        boolean enabled=enabled(c);
        store(c).edit().clear().putBoolean("enabled",enabled).apply();
    }
}
