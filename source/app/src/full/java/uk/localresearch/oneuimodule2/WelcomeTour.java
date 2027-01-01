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

/** Opening or paging through the tour is read-only. Only an explicit tap can run the root check. */
public final class WelcomeTour extends DialogFragment {
    private static final String TAG="oneui_welcome";
    private static final int[] DEMO={R.drawable.tour_install,R.drawable.tour_module,
            R.drawable.tour_scope,R.drawable.tour_setup,R.drawable.tour_switch,R.drawable.tour_search};
    private static final int[] ICON={R.drawable.ic_oui_security_outline,R.drawable.ic_oui_apps_outline,
            R.drawable.ic_oui_image_outline,R.drawable.ic_oui_help,R.drawable.ic_oui_settings_outline,R.drawable.ic_oui_search};
    private static final int ROOT=0, PHOTO_ASSIST=4;
    private static final String[] TITLE={"Check root access","Enable OneUi Pro","Choose apps","Verify the module",
            "Try Photo Assist","Find a switch"};
    private static final String[] BODY={
        "If your phone is already rooted, use your active root manager. In BakaSU, tap Superuser → Search Apps → OneUi Pro. Check the app ID is " + Config.PKG + ".\n\n"
        + "Under App Profile, turn on Superuser only for a build you trust. This gives broad access until you turn it off.\n\n"
        + "Return here and tap Check root access. Your manager may ask for permission. No logs are collected. Skip this check if you only need Vector.\n\n"
        + "Using 1Root by jonrazta89? Its root ends when the phone restarts, so run it again and then check here. Find it under Home \u2192 Download Modules & Tools.",
        "Open Vector \u2192 Modules and tap OneUi Pro. Turn on the switch at the top right. If you don\u2019t have a working manager yet, open Home \u2192 Download Modules & Tools.",
        "In Vector, select OneUi Pro for its own check. For Photo Assist, also select Gallery and Photo Editor. Missing an app? Tap the filter beside Search apps. Show System apps and Other modules. Clear What the module asks for if needed. Leave banking and sign-in apps out.",
        "Reopen OneUi Pro. Open Home \u2192 Restart & Verify \u2192 Verify module (Spoof Check). Look for \u201cBuilt-in Hook Active: YES\u201d. If it says NO, check that Vector has OneUi Pro enabled and selected in its own app list.",
        "Open Features \u2192 Gallery \u2192 Photo Assist. Save your edits before restarting Gallery and Photo Editor.\n\nGalaxy Labs is optional. If you use it, turn on each feature in only one of the two apps.",
        "Tap the magnifying glass to search across Features and Settings. Try Photo Assist, then tap the result to highlight the switch. This demo won\u2019t change it."
    };
    private int step;
    private ImageView picture, icon;
    private TextView counter, heading, detail;
    private ScrollView scroll;
    private androidx.appcompat.widget.AppCompatButton action;
    private TextView status;
    private boolean checking;
    private String lastCheck;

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
        int position=state==null ? requireContext().getSharedPreferences("setup_tour",Context.MODE_PRIVATE)
                .getInt("resume_step",0) : state.getInt("step",0);
        step=clampStep(position);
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
        action=(androidx.appcompat.widget.AppCompatButton)android.view.LayoutInflater.from(c)
                .inflate(R.layout.view_sesl_btn_secondary,column,false);
        SeslDesignHelper.applySecondaryPill(action);
        action.setMinHeight(dp(48));
        action.setSingleLine(false);
        action.setMaxLines(3);
        action.setOnClickListener(v -> {
            if (step==ROOT && !Config.IS_PREVIEW) checkRoot();
            else if (step==PHOTO_ASSIST)
                ((SettingsActivity)requireActivity()).openUrl(ContributorLinks.LABS_RELEASE);
        });
        column.addView(action);
        status=text(15,R.color.oneui_text_primary,false);
        status.setPadding(0,dp(10),0,dp(6));
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        column.addView(status);
        return new AlertDialog.Builder(c).setView(scroll)
                .setNegativeButton("Skip",null).setNeutralButton("Back",null)
                .setPositiveButton("Next",null).create();
    }

    static int clampStep(int index) { return Math.max(0,Math.min(DEMO.length-1,index)); }

    private void saveStep(int index) {
        requireContext().getSharedPreferences("setup_tour",Context.MODE_PRIVATE)
                .edit().putInt("resume_step",clampStep(index)).apply();
    }

    @Override public void onStart() {
        super.onStart();
        AlertDialog dialog=(AlertDialog)requireDialog();
        SeslGlassHelper.styleDialog(dialog);
        dialog.getButton(-2).setOnClickListener(v -> {
            saveStep(step==DEMO.length-1?0:step);
            dismiss();
        });
        dialog.getButton(-3).setOnClickListener(v->{ if(step>0) {step--; saveStep(step); bind();} });
        dialog.getButton(-1).setOnClickListener(v->{
            if (step<DEMO.length-1) { step++; saveStep(step); bind(); return; }
            SettingsActivity a=(SettingsActivity)requireActivity();
            saveStep(0);
            dismiss();
            a.selectTab(R.id.nav_system);
            a.getSupportFragmentManager().setFragmentResult("practice_search",new Bundle());
        });
        bind();
    }

    private void checkRoot() {
        if (checking) return;
        SettingsActivity host=(SettingsActivity)requireActivity();
        checking=true;
        lastCheck=null;
        bindAction();
        boolean started=host.runExclusiveAsync(() -> {
            String issue;
            try { issue=RootLogBridge.rootIssue(); }
            catch (RuntimeException unavailable) { issue="Couldn’t check this session. Try again in a moment."; }
            ReviewTools.rootObservation(host.getApplicationContext(),issue==null);
            String message=issue==null
                    ? "Root access verified. Tap Next to set up Vector separately."
                    : "Root check incomplete. " + issue + "\n\nCheck the grant for " + Config.PKG
                      + " in your active manager. If Superuser is missing, check the manager is running and compatible.";
            host.runOnUiThread(() -> {
                if (!isAdded() || getActivity()!=host || getDialog()==null) return;
                checking=false;
                lastCheck=message;
                if (step==ROOT) {
                    bindAction();
                    scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
                }
            });
        });
        if (!started) {
            checking=false;
            lastCheck="Another action may still be running. Try again in a moment.";
            bindAction();
        }
    }

    private void bindAction() {
        boolean root=step==ROOT && !Config.IS_PREVIEW;
        action.setVisibility(root || step==PHOTO_ASSIST ? View.VISIBLE : View.GONE);
        action.setEnabled(!root || !checking);
        action.setText(step==PHOTO_ASSIST ? "Download Galaxy Labs"
                : checking ? "Checking…" : lastCheck==null ? "Check root access" : "Check again");
        status.setVisibility(root && lastCheck!=null ? View.VISIBLE : View.GONE);
        status.setText(root ? lastCheck : null);
    }

    private void bind() {
        AlertDialog dialog=(AlertDialog)requireDialog();
        dialog.getButton(-3).setVisibility(step==0 ? View.GONE : View.VISIBLE);
        dialog.getButton(-2).setText(step==DEMO.length-1 ? "Done" : "Skip");
        dialog.getButton(-1).setText(step==DEMO.length-1 ? "Try search" : "Next");
        icon.setImageResource(ICON[step]);
        counter.setText("Getting started   ·   "+(step+1)+" of "+DEMO.length);
        bindAction();
        boolean previewIntro = step == ROOT && Config.IS_PREVIEW;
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
