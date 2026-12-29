package uk.localresearch.oneuimodule2;

import android.app.Dialog;
import android.content.*;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.*;

/** A feature revision changes when the tour changes. A patch build alone never replays it. */
public final class WhatsNew {
    private static final String TAG="whats_new";
    static final int NOTES_VERSION=80;
    private WhatsNew() {}

    static final class Policy {
        static boolean shouldShow(int version,int seen,long installed,long updated) {
            return version>=NOTES_VERSION && seen<NOTES_VERSION && installed>0 && updated>=installed;
        }
    }
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences(TAG,Context.MODE_PRIVATE); }

    static boolean showIfUpdated(SettingsActivity a) {
        FragmentManager fm=a.getSupportFragmentManager();
        if(fm.findFragmentByTag(TAG)!=null || fm.findFragmentByTag("oneui_welcome")!=null ||
                fm.findFragmentByTag("verified_update")!=null) return true;
        if (a.isFinishing() || fm.isStateSaved() || a.isInSubPage() ||
                !Intent.ACTION_MAIN.equals(a.getIntent().getAction()) || CrashReporter.hasPendingCrash(a)) return false;
        try {
            android.content.pm.PackageInfo p=a.getPackageManager().getPackageInfo(a.getPackageName(),0);
            if(!Policy.shouldShow(BuildConfig.VERSION_CODE,prefs(a).getInt("seen_version",0),p.firstInstallTime,p.lastUpdateTime)) return false;
            replay(a);
            return true;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) { return false; }
    }

    static void replay(SettingsActivity a) {
        FragmentManager fm=a.getSupportFragmentManager();
        if (!fm.isStateSaved() && fm.findFragmentByTag(TAG)==null) new NotesDialog().show(fm,TAG);
    }

    public static final class NotesDialog extends DialogFragment {
        private int page;
        private static final String[] HEAD={"Check your setup","Save the switches you use","Choose when to catch up","Finish updates in the app"};
        private static final String[] COPY={
            "Features → Search → Getting started\n\nFollow the illustrated setup guide. You can leave it to check another app and come back to the same step.",
            "Features → Search\n\nTouch and hold a result to pin it. In Settings → My setup, compare a saved Camera or Gallery configuration before applying changes.",
            "Features → Search → Notification summaries\n\nSet separate times for weekdays and weekends. Tap a highlight to pause that conversation for 24 hours. You can try a fictional example first.",
            "Settings → Updates & Privacy → Check for updates\n\nReview the changes, then choose Download & install. OneUi Pro checks the APK before Android asks you to install it. Replay this guide in Settings → What’s new."
        };
        private static final int[] ICON={R.drawable.ic_oui_security_outline,R.drawable.ic_oui_apps_outline,
                R.drawable.ic_oui_notification_outline,R.drawable.ic_oui_download_circle_outline};

        @NonNull @Override public Dialog onCreateDialog(Bundle saved) {
            page=saved==null?0:Math.max(0,Math.min(HEAD.length-1,saved.getInt("page")));
            return new AlertDialog.Builder(requireContext()).setTitle(pageTitle()).setIcon(ICON[page]).setMessage(" ")
                    .setPositiveButton("Next",null).setNegativeButton("Skip",(d,i)->acknowledge())
                    .setNeutralButton("Show me",null).create();
        }
        @Override public void onStart() {
            super.onStart();
            AlertDialog d=(AlertDialog)requireDialog();
            SeslGlassHelper.styleDialog(d);
            bind(d);
            d.getButton(-1).setOnClickListener(v->{
                if(++page>=HEAD.length) {acknowledge();dismiss();return;}
                bind(d);
            });
            d.getButton(-3).setOnClickListener(v->{
                SettingsActivity a=(SettingsActivity)requireActivity();
                acknowledge();
                dismiss();
                if(page==0) WelcomeTour.open(a.getSupportFragmentManager());
                else if(page==1) FeatureWorkspace.open(a);
                else if(page==2) BriefPage.open(a);
                else a.selectTab(R.id.nav_tools);
            });
        }
        private String pageTitle() { return "What’s new   ·   "+(page+1)+" / "+HEAD.length; }
        private void bind(AlertDialog d) {
            d.setTitle(pageTitle());
            d.setIcon(ICON[page]);
            d.setMessage(HEAD[page]+"\n\n"+COPY[page]);
            d.getButton(-1).setText(page==HEAD.length-1?"Done":"Next");
            d.getButton(-3).setText(new String[]{"Guide","My setup","Reminders","Settings"}[page]);
            android.view.View message=d.findViewById(android.R.id.message);
            if(message!=null) {
                message.announceForAccessibility(HEAD[page]);
                if (message.getParent() instanceof android.view.View)
                    ((android.view.View)message.getParent()).scrollTo(0,0);
            }
        }
        @Override public void onSaveInstanceState(@NonNull Bundle state) {
            state.putInt("page",page);super.onSaveInstanceState(state);
        }
        @Override public void onCancel(@NonNull DialogInterface d) { acknowledge(); super.onCancel(d); }
        private void acknowledge() {
            Context c=requireContext();
            prefs(c).edit().putInt("seen_version",NOTES_VERSION).apply();
            c.getSharedPreferences("setup_tour",Context.MODE_PRIVATE).edit().putBoolean("seen",true).apply();
        }
    }
}
