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
    private static final int[] TITLE={R.string.tour_root_title, R.string.tour_enable_title, R.string.tour_apps_title,
            R.string.tour_verify_title, R.string.tour_photo_title, R.string.tour_find_title};
    private static final int[] BODY={R.string.tour_root, R.string.tour_enable, R.string.tour_apps,
            R.string.tour_verify, R.string.tour_photo, R.string.tour_find};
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
        counter.setPaddingRelative(dp(10),0,0,0);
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
            if (step==ROOT && Config.IS_PREVIEW) {
                SettingsActivity a=(SettingsActivity)requireActivity();
                dismiss();
                a.getWindow().getDecorView().post(() -> {
                    if (!a.isFinishing() && !a.isDestroyed() && !a.getSupportFragmentManager().isStateSaved())
                        GalaxyHeadlineFragment.open(a);
                });
            } else if (step==ROOT) checkRoot();
            else if (step==PHOTO_ASSIST)
                ((SettingsActivity)requireActivity()).openUrl(ContributorLinks.LABS_RELEASE);
        });
        column.addView(action);
        status=text(15,R.color.oneui_text_primary,false);
        status.setPadding(0,dp(10),0,dp(6));
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        column.addView(status);
        return new AlertDialog.Builder(c).setView(scroll)
                .setNegativeButton(getString(R.string.ui_skip),null).setNeutralButton(getString(R.string.ui_back),null)
                .setPositiveButton(getString(R.string.ui_next),null).create();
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
            catch (RuntimeException unavailable) { issue=host.getString(R.string.tour_try_again); }
            String message=issue==null ? host.getString(R.string.tour_verified)
                    : host.getString(R.string.tour_incomplete, issue, Config.PKG);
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
            lastCheck=getString(R.string.tour_wait);
            bindAction();
        }
    }

    private void bindAction() {
        boolean root=step==ROOT && !Config.IS_PREVIEW;
        action.setVisibility(step==ROOT || step==PHOTO_ASSIST ? View.VISIBLE : View.GONE);
        action.setEnabled(!root || !checking);
        action.setText(step==PHOTO_ASSIST ? getString(R.string.ui_download_galaxy_labs)
                : Config.IS_PREVIEW ? getString(R.string.ui_open_galaxy_headline)
                : checking ? getString(R.string.ui_checking_2) : lastCheck==null ? getString(R.string.tour_root_title) : getString(R.string.ui_check_again));
        status.setVisibility(root && lastCheck!=null ? View.VISIBLE : View.GONE);
        status.setText(root ? lastCheck : null);
    }

    private void bind() {
        AlertDialog dialog=(AlertDialog)requireDialog();
        dialog.getButton(-3).setVisibility(step==0 ? View.GONE : View.VISIBLE);
        dialog.getButton(-2).setText(step==DEMO.length-1 ? getString(R.string.ui_done) : getString(R.string.ui_skip));
        dialog.getButton(-1).setText(step==DEMO.length-1 ? getString(R.string.ui_try_search) : getString(R.string.ui_next));
        icon.setImageResource(ICON[step]);
        counter.setText(getString(R.string.tour_counter, step + 1, DEMO.length));
        bindAction();
        boolean previewIntro = step == ROOT && Config.IS_PREVIEW;
        heading.setText(previewIntro ? "OneUi Pro Preview" : getString(TITLE[step]));
        detail.setText(previewIntro
                ? getString(R.string.ui_galaxy_headline_only_needs_superuser_on_supported)
                : getString(BODY[step], Config.PKG));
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
