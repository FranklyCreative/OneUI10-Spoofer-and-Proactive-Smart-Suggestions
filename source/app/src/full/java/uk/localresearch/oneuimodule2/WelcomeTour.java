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
    private static final int[] DEMO={R.drawable.tour_install,R.drawable.tour_module,
            R.drawable.tour_scope,R.drawable.tour_setup,R.drawable.tour_switch,R.drawable.tour_search};
    private static final int[] ICON={R.drawable.ic_oui_security_outline,R.drawable.ic_oui_apps_outline,
            R.drawable.ic_oui_image_outline,R.drawable.ic_oui_help,R.drawable.ic_oui_settings_outline,R.drawable.ic_oui_search};
    private static final String[] TITLE={"Check root access","Enable OneUi Pro","Choose apps","Verify the module",
            "Try Photo Assist","Find a switch"};
    private static final String[] BODY={
        "On a rooted phone, only grant access to a build you trust. In BakaSU, tap Superuser → Search Apps → OneUi Pro (uk.localresearch.oneuimodule2). In App Profile, turn on Superuser. Check it in OneUi Pro → Apps → AI Select → Check root access. Only see Home and Settings? Check your active root manager first.",
        "Open Vector → Modules and tap OneUi Pro. Turn on the switch at the top right. If you don’t have a working manager yet, see Tools → Setup & verification → Setup & downloads.",
        "In Vector, select OneUi Pro for its own check. For Photo Assist, also select Gallery and Photo Editor. Missing an app? Tap the filter beside Search apps. Show System apps and Other modules. Clear What the module asks for if needed. Leave banking and sign-in apps out.",
        "Reopen OneUi Pro. Go to Tools → Setup & verification → Verify module. Look for “Built-in Hook Active: YES”. If it says NO, check that Vector has OneUi Pro enabled and selected in its own app list.",
        "Go to Apps → Gallery. Use one module for Photo Assist. Once it’s on, save your edits before you restart Gallery and Photo Editor. Camera features have their own page in Apps → Camera.",
        "Tap the magnifying glass to search across Apps, System and Tools. Try Photo Assist, then tap the result to highlight the switch. This demo won’t change it."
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
        if (state!=null) step=Math.max(0,Math.min(DEMO.length-1,state.getInt("step",0)));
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
        picture.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline out) {
                int w=Math.min(v.getWidth(),Math.round(v.getHeight()*640f/316));
                int h=Math.min(v.getHeight(),Math.round(v.getWidth()*316f/640));
                int x=(v.getWidth()-w)/2, y=(v.getHeight()-h)/2;
                out.setRoundRect(x,y,x+w,y+h,dp(20));
            }
        });
        picture.setClipToOutline(true);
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
        dialog.getButton(-2).setText(step==DEMO.length-1 ? "Done" : "Skip");
        dialog.getButton(-1).setText(step==DEMO.length-1 ? "Try search" : "Next");
        icon.setImageResource(ICON[step]);
        counter.setText("Getting started   ·   "+(step+1)+" of "+DEMO.length);
        boolean previewIntro = step == 0 && Config.IS_PREVIEW;
        heading.setText(previewIntro ? "OneUi Pro Preview" : TITLE[step]);
        detail.setText(previewIntro
                ? "You’re using Preview. Use Preview updates only. The Full app is a separate installation."
                : BODY[step]);
        stopDemo();
        if (previewIntro) {
            picture.setImageDrawable(requireContext().getApplicationInfo().loadIcon(requireContext().getPackageManager()));
        } else try {
            Drawable gif=ImageDecoder.decodeDrawable(ImageDecoder.createSource(getResources(),DEMO[step]));
            picture.setImageDrawable(gif);
            if (gif instanceof Animatable && android.animation.ValueAnimator.areAnimatorsEnabled())
                ((Animatable)gif).start();
        } catch(java.io.IOException e) { picture.setImageResource(ICON[step]); }
        scroll.post(()->scroll.scrollTo(0,0));
        heading.announceForAccessibility(heading.getText());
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
