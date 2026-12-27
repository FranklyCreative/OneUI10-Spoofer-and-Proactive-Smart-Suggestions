package uk.localresearch.oneuimodule2;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import androidx.core.content.ContextCompat;
import androidx.preference.*;
import java.util.Calendar;

/** The sample is local. Real controls use the existing Full settings, opt-ins and access checks. */
public final class CustomisationFragment extends BaseSeslPrefsFragment {
    @Override protected boolean isTopLevelTab(){ return true; }
    private SettingsActivity a(){ return (SettingsActivity)requireActivity(); }
    private SharedPreferences prefs(){ return DecemberSnow.preferences(requireContext()); }
    private int dp(int n){ return SeslDesignHelper.dp(requireContext(),n); }
    private Preference nav(PreferenceCategory cat,int icon,String title,String detail,Runnable action){
        return addNavigationPref(cat,icon,title,detail,null,action);
    }
    private void change(String key,boolean value){ prefs().edit().putBoolean(key,value).apply(); }
    private static void text(View root,int id,String text){ ((TextView)root.findViewById(id)).setText(text); }
    private void openLighting(){
        host().navigateToSubPage(new FeatureHubFragments.SystemUiFeatureFragment(),
                "System UI & Lock Screen","Now Bar, Gemini Live and lighting");
    }
    private void openAppearance(){
        ToolsPrefsFragment page = new ToolsPrefsFragment();
        android.os.Bundle args = new android.os.Bundle();
        args.putString("section",FlavorUiBridge.SETTINGS_APPEARANCE);
        page.setArguments(args);
        host().navigateToSubPage(page,FlavorUiBridge.SETTINGS_APPEARANCE,"");
    }
    private void openSettings(boolean actions){
        if(actions) host().navigateToSubPage(new FeatureHubFragments.ProactiveSmartFeatureFragment(),
                "Smart Suggestions & Proactive","Notification chips and services");
        else startActivity(new Intent(requireContext(),SuggestionsSettingsActivity.class));
    }
    private void snowToggle(PreferenceCategory cat){
        addSwitchPref(cat,R.drawable.ic_oui_weather_snow,"December snow",getString(R.string.snow_summary),
                DecemberSnow.enabled(a()),true,on->{
                    DecemberSnow.setEnabled(a(),on);
                    if(on) a().startLaunchSnow(false);
                    a().invalidateOptionsMenu();
                    if(on && OneUiSparkleView.isReduceMotion(a())) a().showToast("Snow pauses in power saving or with reduced motion.");
                });
    }
    private TextView createChip(String text, int trailingIconRes) {
        TextView t = new androidx.appcompat.widget.AppCompatTextView(requireContext());
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        t.setTypeface(Typeface.create(getString(R.string.sesl_font_family_medium), Typeface.NORMAL));
        t.setTextColor(ContextCompat.getColor(requireContext(), R.color.oneui_text_primary));
        t.setBackgroundResource(R.drawable.sesl_sub_chip_bg);
        Drawable rawStar = ContextCompat.getDrawable(requireContext(), R.drawable.sparkle_vec);
        Drawable startDrawable = null;
        if (rawStar != null) {
            startDrawable = rawStar.mutate();
            startDrawable.setBounds(0, 0, dp(16), dp(16));
        }
        Drawable endDrawable = null;
        if (trailingIconRes != 0) {
            Drawable rawEnd = SeslDesignHelper.tintedIcon(requireContext(), trailingIconRes, R.color.oneui_text_secondary);
            if (rawEnd != null) {
                endDrawable = rawEnd;
                endDrawable.setBounds(0, 0, dp(16), dp(16));
            }
        }
        t.setCompoundDrawablesRelative(startDrawable, null, endDrawable, null);
        t.setCompoundDrawablePadding(dp(10));
        t.setMinHeight(dp(48));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(14), dp(10), dp(16), dp(10));
        t.setClickable(true);
        t.setFocusable(true);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(8);
        t.setLayoutParams(p);
        return t;
    }


    private void fillSample(View root,boolean chips,boolean shortStyle){
        TextView heading = root.findViewById(R.id.sheet_title);
        heading.setMaxLines(2);
        text(root,R.id.sheet_title,chips?"Sam · Meeting tomorrow at 6 pm":"Sam · Can we meet at six?");
        ImageView star=root.findViewById(R.id.sheet_card_star);
        if(!(star instanceof OneUiSparkleView)){
            ViewGroup parent=(ViewGroup) star.getParent();
            int index=parent.indexOfChild(star);
            OneUiSparkleView live=new OneUiSparkleView(requireContext(), OneUiSparkleView.Mode.FULL_COLOR);
            live.setId(star.getId());
            parent.removeViewAt(index);
            parent.addView(live,index,star.getLayoutParams());
        }
        LinearLayout answers=root.findViewById(R.id.sheet_chips);
        answers.removeAllViews();
        String[] labels=chips?new String[]{"Add event","Add reminder"}:
                shortStyle?new String[]{"Sounds good","Maybe later"}:new String[]{"Yes, six works","How about seven?"};
        for(String label:labels){
            TextView option=createChip(label,chips?0:R.drawable.ic_oui_send);
            // Let the parent measure each pill against the same padded content box.
            LinearLayout.LayoutParams cell=(LinearLayout.LayoutParams)option.getLayoutParams();
            cell.width=ViewGroup.LayoutParams.MATCH_PARENT;
            cell.height=ViewGroup.LayoutParams.WRAP_CONTENT;
            option.setLayoutParams(cell);
            option.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            option.setPaddingRelative(dp(16),dp(10),dp(16),dp(10));
            option.setSingleLine(false);
            option.setHorizontallyScrolling(false);
            option.setMinHeight(dp(48));
            option.setClipToOutline(true);
            option.setOnClickListener(v->{
                OneUiHaptics.play(v,OneUiHaptics.Effect.TAP);
                text(root,R.id.sheet_title,chips?(label.equals("Add event")?"Event · Tomorrow at 6 pm":"Reminder · Tomorrow at 5 pm"):"Draft · "+label);
                root.findViewById(R.id.sheet_title).announceForAccessibility("Preview only. "+label);
                a().pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
            });
            answers.addView(option);
        }
    }
    @Override protected void buildPreferences(PreferenceScreen s){
        boolean chips=prefs().getBoolean("chips",false);
        PreferenceCategory preview=addCategory(s,"Notification preview");
        Preference sample=new Preference(requireContext()){
            @Override public void onBindViewHolder(PreferenceViewHolder holder) {
                super.onBindViewHolder(holder);
                holder.setDividerAllowedBelow(false);
                holder.setDividerAllowedAbove(false);
                if(isAdded()) fillSample(holder.itemView,chips,prefs().getBoolean("short",false));
            }
        };
        sample.setPersistent(false);
        sample.setSelectable(false);
        sample.setLayoutResource(R.layout.five_sample);
        preview.addPreference(sample);
        PreferenceCategory alerts=addCategory(s,"Notifications");
        GalaxyHeadlineFragment.addEntry(this, alerts);
        nav(alerts,R.drawable.ic_oui_message_bot,"Smart Replies",chips?"Reply style and suggestions":
            prefs().getBoolean("short",false)?"Showing brief replies":"Showing conversational replies",()->showStyle(false));
        nav(alerts,R.drawable.ic_oui_star_outline,"Action chips",chips?"Showing events and reminders":"Events, reminders and more",()->showStyle(true));
        boolean repliesOn=SuggestionsConfig.enabled(requireContext());
        boolean actionsOn=host().getSpoofPrefs().getBoolean(Config.K_PROACTIVE_ASSISTANCE, Config.D_PROACTIVE_ASSISTANCE);
        nav(alerts,R.drawable.ic_oui_settings_outline,"Notification settings",
                "Smart Replies " + (repliesOn?"on":"off") + " · Proactive Assistance " + (actionsOn?"on":"off"),
                ()->openSettings(true));
        PreferenceCategory effects=addCategory(s,"Lighting and effects");
        nav(effects,R.drawable.ic_oui_edge_light,"Now Bar and Gemini Live","Lighting and animations",this::openLighting);
        snowToggle(effects);
        addSwitchPref(effects,R.drawable.ic_buy_me_coffee,"Coffee glow","Gently light up the toolbar icon",
                prefs().getBoolean("coffee_glow",true),true,b->change("coffee_glow",b)).setIcon(R.drawable.ic_buy_me_coffee);
        SharedPreferences coffee = requireContext().getSharedPreferences(CoffeePrompt.PREFS, android.content.Context.MODE_PRIVATE);
        addSwitchPref(effects, R.drawable.ic_oui_info_outline, "Coffee reminder", "At startup, at most once every three days",
                !coffee.getBoolean("dismissed",false), true, b->coffee.edit().putBoolean("dismissed",!b).apply());
        nav(effects,R.drawable.ic_oui_palette,"Appearance and haptics","Feedback, animations and vibration",this::openAppearance);
    }
    private void showStyle(boolean chips){
        com.google.android.material.bottomsheet.BottomSheetDialog sheet=new com.google.android.material.bottomsheet.BottomSheetDialog(a());
        ScrollView scroll=new ScrollView(a());
        LinearLayout stack=new LinearLayout(a());
        stack.setOrientation(LinearLayout.VERTICAL);
        stack.setPadding(dp(20),dp(12),dp(20),dp(24));
        scroll.addView(stack);
        View grip=new View(a());
        grip.setBackground(SeslDesignHelper.pillDrawable(a(),color(R.color.oneui_text_secondary),null,3f));
        grip.setAlpha(.5f);
        LinearLayout.LayoutParams bar=new LinearLayout.LayoutParams(dp(40),dp(4));
        bar.gravity=Gravity.CENTER_HORIZONTAL;
        stack.addView(grip,bar);
        TextView title=new androidx.appcompat.widget.AppCompatTextView(a());
        title.setText(chips?"Action chips":"Smart Replies");
        title.setTextColor(color(R.color.oneui_text_primary));
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(20);
        title.setPadding(dp(4),dp(20),dp(4),dp(10));
        stack.addView(title);
        View card=LayoutInflater.from(a()).inflate(R.layout.five_sample,stack,false);
        stack.addView(card);
        boolean brief=prefs().getBoolean("short",false);
        fillSample(card,chips,brief);
        androidx.appcompat.widget.SwitchCompat toggle=new androidx.appcompat.widget.SwitchCompat(a());
        if(!chips){
            toggle.setText("Brief replies");
            toggle.setTextSize(17);
            toggle.setMinHeight(dp(54));
            toggle.setChecked(brief);
            stack.addView(toggle);
            toggle.setOnCheckedChangeListener((v,b)->fillSample(card,false,b));
        }
        TextView hint=new TextView(a());
        hint.setText(chips?"Tap a chip to preview it. This sample can’t create events or reminders.":
                "Tap a reply to try it. Your messages stay private.");
        hint.setTextColor(color(R.color.oneui_text_secondary));
        hint.setPadding(dp(4),dp(8),dp(4),dp(16));
        stack.addView(hint);
        Button apply=new androidx.appcompat.widget.AppCompatButton(a());
        apply.setText("Use this preview");
        apply.setAllCaps(false);
        apply.setOnClickListener(v->{
            SharedPreferences.Editor ed=prefs().edit().putBoolean("chips",chips);
            if(!chips)ed.putBoolean("short",toggle.isChecked());
            ed.apply();
            sheet.dismiss();
            reloadScreen();
            getListView().post(()->{if(isAdded() && getView()!=null)getListView().scrollToPosition(0);});
        });
        SeslDesignHelper.applyPrimaryPill(apply);
        LinearLayout.LayoutParams btn=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        btn.gravity=Gravity.CENTER_HORIZONTAL;
        apply.setMinHeight(dp(48));
        apply.setPadding(dp(32),dp(10),dp(32),dp(10));
        stack.addView(apply,btn);
        Button settings=new androidx.appcompat.widget.AppCompatButton(a());
        settings.setText(chips?"Action chip settings":"Smart Reply settings");
        settings.setAllCaps(false);
        settings.setMinHeight(dp(48));
        settings.setPadding(dp(24),dp(10),dp(24),dp(10));
        SeslDesignHelper.applySecondaryPill(settings);
        LinearLayout.LayoutParams more=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        more.gravity=Gravity.CENTER_HORIZONTAL;
        more.topMargin=dp(8);
        stack.addView(settings,more);
        settings.setOnClickListener(v->{sheet.dismiss();openSettings(chips);});
        sheet.setContentView(scroll);
        sheet.show();
        SeslGlassHelper.styleBottomSheet(sheet);
        sheet.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
    }
}
