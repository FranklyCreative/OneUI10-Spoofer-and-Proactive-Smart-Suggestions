package uk.localresearch.oneuimodule2;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.ImageDecoder;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;

/** Read-only setup tour. No permission prompts, restarts, selected apps or settings changes. */
public final class WelcomeTour extends DialogFragment {
    private static final String TAG="oneui_welcome";
    private static final int[] DEMO={R.drawable.tour_setup,R.drawable.tour_scope,R.drawable.tour_switch,R.drawable.tour_search};
    private static final int[] ICON={R.drawable.ic_oui_help,R.drawable.ic_oui_apps_outline,R.drawable.ic_oui_settings_outline,R.drawable.ic_oui_search};
    private static final String[] TITLE={"Welcome to OneUi Pro","Choose the apps you use","Apply one change at a time","Find the exact switch"};
    private static final String[] BODY={
        "Start in Tools → Setup overview. Review compatibility and check whether the module is active. You can explore the menus before granting any permissions.",
        "For features that need Vector or LSPosed, enable OneUi Pro there. Select only the apps the feature needs. For example, start with Gallery. Leave banking and authentication apps out.",
        "Turn on a feature in Apps. Save your work before tapping Apply now. Check the listed apps, then choose a restart method. If Galaxy Labs is installed, compare the switches under Feature sources.",
        "Try a search for Zoom. Tap Zoom Enhancer to see its location in Gallery settings. The highlight fades without changing the switch. Leave Zoom Enhancer off on this beta."
    };
    private int step;
    private ImageView picture, icon;
    private TextView counter, heading, detail;
    private ScrollView scroll;

    static boolean showIfNew(SettingsActivity a) {
        FragmentManager fm=a.getSupportFragmentManager();
        if (fm.findFragmentByTag(TAG)!=null) return true;
        SharedPreferences prefs=a.getSharedPreferences("setup_tour",Context.MODE_PRIVATE);
        if (prefs.getBoolean("seen",false) || fm.isStateSaved() || a.isFinishing()) return false;
        boolean first=!FlavorUiBridge.isSetupCompleted(a.getSpoofPrefs())
                && !a.getSharedPreferences("release_alert_settings",Context.MODE_PRIVATE).getBoolean("asked",false);
        prefs.edit().putBoolean("seen",true).apply();
        if (first) open(fm);
        return first;
    }

    static void open(FragmentManager fm) {
        if (!fm.isStateSaved() && fm.findFragmentByTag(TAG)==null) new WelcomeTour().show(fm,TAG);
    }

    private int dp(int value) { return Math.round(getResources().getDisplayMetrics().density*value); }

    private TextView text(int sp,int color,boolean bold) {
        TextView view=new androidx.appcompat.widget.AppCompatTextView(requireContext());
        view.setTextColor(requireContext().getColor(color));
        view.setTextSize(sp);
        if (bold) view.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
        view.setLineSpacing(dp(3),1f);
        return view;
    }

    @NonNull @Override public Dialog onCreateDialog(Bundle state) {
        if (state!=null) step=state.getInt("step",0);
        Context c=requireContext();
        scroll=new ScrollView(c);
        LinearLayout column=new LinearLayout(c);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(22),dp(20),dp(22),dp(8));
        scroll.addView(column);
        LinearLayout row=new LinearLayout(c);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        icon=new ImageView(c);
        icon.setColorFilter(c.getColor(R.color.oneui_text_primary));
        row.addView(icon,dp(24),dp(24));
        counter=text(14,R.color.oneui_text_secondary,true);
        counter.setPadding(dp(10),0,0,0);
        row.addView(counter);
        column.addView(row);
        heading=text(24,R.color.oneui_text_primary,true);
        heading.setPadding(0,dp(12),0,dp(16));
        column.addView(heading);
        picture=new ImageView(c);
        picture.setAdjustViewBounds(true);
        picture.setMaxHeight(dp(185));
        picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
        picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        column.addView(picture,-1,-2);
        detail=text(16,R.color.oneui_text_primary,false);
        detail.setPadding(0,dp(14),0,dp(6));
        column.addView(detail);
        return new AlertDialog.Builder(c).setView(scroll)
                .setNegativeButton("Skip",null).setNeutralButton("Back",null)
                .setPositiveButton("Next",null).create();
    }

    @Override public void onStart() {
        super.onStart();
        AlertDialog dialog=(AlertDialog)requireDialog();
        SeslGlassHelper.styleDialog(dialog);
        dialog.getButton(-3).setOnClickListener(v->{ if(step>0) {step--; bind();} });
        dialog.getButton(-1).setOnClickListener(v->{
            if (step<DEMO.length-1) { step++; bind(); return; }
            SettingsActivity a=(SettingsActivity)requireActivity();
            dismiss();
            a.selectTab(R.id.nav_home);
            a.getSupportFragmentManager().setFragmentResult("practice_search",new Bundle());
        });
        bind();
    }

    private void bind() {
        AlertDialog dialog=(AlertDialog)requireDialog();
        dialog.getButton(-3).setVisibility(step==0 ? View.GONE : View.VISIBLE);
        dialog.getButton(-2).setText(step==3 ? "Done" : "Skip");
        dialog.getButton(-1).setText(step==3 ? "Try search" : "Next");
        icon.setImageResource(ICON[step]);
        counter.setText("Getting started   ·   "+(step+1)+" of "+DEMO.length);
        heading.setText(TITLE[step]);
        detail.setText(BODY[step]);
        stopDemo();
        try {
            Drawable gif=ImageDecoder.decodeDrawable(ImageDecoder.createSource(getResources(),DEMO[step]));
            picture.setImageDrawable(gif);
            if (gif instanceof Animatable && android.animation.ValueAnimator.areAnimatorsEnabled())
                ((Animatable)gif).start();
        } catch(java.io.IOException e) { picture.setImageResource(ICON[step]); }
        scroll.post(()->scroll.scrollTo(0,0));
        heading.announceForAccessibility(TITLE[step]);
    }

    private void stopDemo() {
        if (picture!=null && picture.getDrawable() instanceof Animatable)
            ((Animatable)picture.getDrawable()).stop();
    }

    @Override public void onStop() { stopDemo(); super.onStop(); }
    @Override public void onSaveInstanceState(@NonNull Bundle state) {
        state.putInt("step",step);
        super.onSaveInstanceState(state);
    }
}
