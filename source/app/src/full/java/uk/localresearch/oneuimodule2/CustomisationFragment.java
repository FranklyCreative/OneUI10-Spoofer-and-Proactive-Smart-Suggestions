package uk.localresearch.oneuimodule2;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;
import androidx.preference.*;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;

/** The sample is local. Real controls use the existing Full settings, opt-ins and access checks. */
public final class CustomisationFragment extends BaseSeslPrefsFragment {
    private static final String CHOICE = "preview_choice";
    private static final String STYLE_SHEET = "notification_style";
    private int sampleChoice = -1;

    @Override public void onCreate(@Nullable Bundle state) {
        if (state != null) sampleChoice = state.getInt(CHOICE, -1);
        super.onCreate(state);
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt(CHOICE, sampleChoice);
    }

    @Override protected boolean isTopLevelTab(){ return true; }
    private SettingsActivity a(){ return (SettingsActivity)requireActivity(); }
    private SharedPreferences prefs(){ return DecemberSnow.preferences(requireContext()); }
    private int dp(int n){ return SeslDesignHelper.dp(requireContext(),n); }
    private Preference nav(PreferenceCategory cat,int icon,String title,String detail,Runnable action){
        return addNavigationPref(cat,icon,title,detail,null,action);
    }
    private void change(String key,boolean value){ prefs().edit().putBoolean(key,value).apply(); }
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
        addSwitchPref(cat,R.drawable.ic_oui_weather_snow,getString(R.string.snow_title),DecemberSnow.summary(a()),
                DecemberSnow.enabled(a()),true,on->{
                    DecemberSnow.setEnabled(a(),on);
                    if(on) a().startLaunchSnow(false);
                    a().invalidateOptionsMenu();
                    if(on && !DecemberSnow.motionAllowed(a())) a().showToast(DecemberSnow.summary(a()));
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


    private void fillSample(View root, boolean chips, boolean shortStyle,
                            int choice, java.util.function.IntConsumer onChoose) {
        TextView heading = root.findViewById(R.id.sheet_title);
        heading.setText(chips ? "Sam · Meeting tomorrow at 6 pm" : "Sam · Can we meet at six?");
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
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            String label = labels[i];
            String result = chips ? (i == 0 ? "Event · Tomorrow at 6 pm" : "Reminder · Tomorrow at 5 pm")
                    : "Draft · " + label;
            if (i == choice) heading.setText(result);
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
                onChoose.accept(index);
                heading.setText(result);
                heading.announceForAccessibility("Preview only. "+label);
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
                if(isAdded()) fillSample(holder.itemView, chips, prefs().getBoolean("short",false),
                        sampleChoice, index -> sampleChoice = index);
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
        FragmentManager manager = getChildFragmentManager();
        if (manager.isStateSaved() || manager.findFragmentByTag(STYLE_SHEET) != null) return;
        StyleSheet sheet = new StyleSheet();
        Bundle args = new Bundle();
        args.putBoolean("chips", chips);
        args.putBoolean("brief", prefs().getBoolean("short", false));
        sheet.setArguments(args);
        sheet.showNow(manager, STYLE_SHEET);
    }

    /** Keep the sheet and its uncommitted sample independent of the saved preference. */
    public static final class StyleSheet extends DialogFragment {
        private boolean brief;
        private int choice;

        @NonNull @Override public BottomSheetDialog onCreateDialog(@Nullable Bundle state) {
            Bundle args = requireArguments();
            brief = state == null ? args.getBoolean("brief") : state.getBoolean("brief");
            choice = state == null ? -1 : state.getInt(CHOICE, -1);
            CustomisationFragment page = (CustomisationFragment) requireParentFragment();
            return page.createStyleSheet(this, args.getBoolean("chips"));
        }

        @Override public void onSaveInstanceState(@NonNull Bundle out) {
            super.onSaveInstanceState(out);
            out.putBoolean("brief", brief);
            out.putInt(CHOICE, choice);
        }

        @Override public void onStart() {
            super.onStart();
            BottomSheetDialog dialog = (BottomSheetDialog) requireDialog();
            ((SettingsActivity) requireActivity()).styleSheet(dialog);
            dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        }
    }

    private BottomSheetDialog createStyleSheet(StyleSheet editor, boolean chips) {
        BottomSheetDialog sheet = new BottomSheetDialog(a());
        int limit = sheet.getBehavior().getMaxWidth();
        if (limit <= 0 || limit > dp(560)) sheet.getBehavior().setMaxWidth(dp(560));
        NestedScrollView scroll = new NestedScrollView(a());
        scroll.setId(R.id.preview_scroll);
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
        fillSample(card, chips, editor.brief, editor.choice, index -> editor.choice = index);
        if(!chips){
            androidx.appcompat.widget.SwitchCompat toggle=new androidx.appcompat.widget.SwitchCompat(a());
            toggle.setId(R.id.preview_brief);
            toggle.setSaveEnabled(false);
            toggle.setText("Brief replies");
            toggle.setTextSize(17);
            toggle.setMinHeight(dp(54));
            toggle.setChecked(editor.brief);
            stack.addView(toggle);
            toggle.setOnCheckedChangeListener((v,b) -> {
                editor.brief = b;
                editor.choice = -1;
                fillSample(card, false, b, -1, index -> editor.choice = index);
            });
        }
        TextView hint=new TextView(a());
        hint.setText(chips?"Tap a chip to preview it. This sample can’t create events or reminders.":
                "Tap a reply to try it. Your messages stay private.");
        hint.setTextColor(color(R.color.oneui_text_secondary));
        hint.setPadding(dp(4),dp(8),dp(4),dp(16));
        stack.addView(hint);
        Button apply=new androidx.appcompat.widget.AppCompatButton(a());
        apply.setId(R.id.preview_apply);
        apply.setText("Use this preview");
        apply.setAllCaps(false);
        apply.setSingleLine(false);
        apply.setOnClickListener(v->{
            SharedPreferences.Editor ed=prefs().edit().putBoolean("chips",chips);
            if(!chips)ed.putBoolean("short",editor.brief);
            ed.apply();
            sampleChoice = editor.choice;
            editor.dismiss();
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
        settings.setSingleLine(false);
        settings.setMinHeight(dp(48));
        settings.setPadding(dp(24),dp(10),dp(24),dp(10));
        SeslDesignHelper.applySecondaryPill(settings);
        LinearLayout.LayoutParams more=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        more.gravity=Gravity.CENTER_HORIZONTAL;
        more.topMargin=dp(8);
        stack.addView(settings,more);
        settings.setOnClickListener(v->{editor.dismiss();openSettings(chips);});
        sheet.setContentView(scroll);
        return sheet;
    }
}
