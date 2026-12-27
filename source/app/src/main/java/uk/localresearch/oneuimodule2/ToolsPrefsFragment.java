package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/**
 * Authentic SESL9 PreferenceFragmentCompat for the Tools tab.
 * Delegates flavor-specific tool sets cleanly to FlavorUiBridge while sharing
 * opt-in Crash Reporting, Settings Backup/Restore, and HD Haptics across both flavors.
 */
public final class ToolsPrefsFragment extends BaseSeslPrefsFragment {

    @Override
    protected boolean isTopLevelTab() {
        return getArguments() == null;
    }

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        final SettingsHost h = host();
        if (h == null) return;
        FlavorUiBridge.buildToolsPreferences(this, screen, h);
        ContributorLinks.addTo(this, screen, h);
        // Reuse the same flavour-specific actions, listeners and warning states in detail pages.
        if (!isTopLevelTab()) {
            String section = requireArguments().getString("section");
            for (int i = screen.getPreferenceCount()-1; i >= 0; i--) {
                androidx.preference.Preference group = screen.getPreference(i);
                String source = group.getExtras().getString("section_source", String.valueOf(group.getTitle()));
                if (!android.text.TextUtils.equals(source, section)
                        && !android.text.TextUtils.equals(sectionTitle(source), section)) {
                    screen.removePreference(group);
                }
            }
            return;
        }
        java.util.List<String> sections = new java.util.ArrayList<>();
        java.util.List<String> items = new java.util.ArrayList<>();
        java.util.List<String> parents = new java.util.ArrayList<>();
        for (int i=0; i<screen.getPreferenceCount(); i++) {
            androidx.preference.PreferenceGroup group = (androidx.preference.PreferenceGroup)screen.getPreference(i);
            String title = group.getExtras().getString("section_source", String.valueOf(group.getTitle()));
            if (group.getPreferenceCount()==0) continue;
            String destination = sectionTitle(title);
            if (!sections.contains(destination)) sections.add(destination);
            for (int k=0;k<group.getPreferenceCount();k++) {
                androidx.preference.Preference child=group.getPreference(k);
                if(child.isVisible() && child.getTitle()!=null) {
                    items.add(child.getTitle()+"  ·  "+group.getTitle());
                    parents.add(destination);
                }
            }
        }
        screen.removeAll();
        PreferenceCategory links = addCategory(screen, null);
        if (BuildConfig.IS_PLAY_FLAVOR) {
            addNavigationPref(links, R.drawable.ic_oui_search, getString(R.string.find_tool), null, null, () -> {
                android.widget.LinearLayout box = new android.widget.LinearLayout(requireContext());
                box.setOrientation(android.widget.LinearLayout.VERTICAL);
                android.widget.EditText query = new androidx.appcompat.widget.AppCompatEditText(requireContext());
                query.setHint(R.string.find_tool);
                query.setSingleLine();
                box.addView(query);
                android.widget.ListView list = new android.widget.ListView(requireContext());
                box.addView(list);
                android.widget.ArrayAdapter<String> adapter = new android.widget.ArrayAdapter<>(requireContext(),
                        android.R.layout.simple_list_item_1, new java.util.ArrayList<>(items));
                list.setAdapter(adapter);
                query.addTextChangedListener(new android.text.TextWatcher() {
                    public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                    public void afterTextChanged(android.text.Editable s) {}
                    public void onTextChanged(CharSequence s, int a, int b, int c) { adapter.getFilter().filter(s); }
                });
                AlertDialog dlg = new AlertDialog.Builder(requireContext()).setView(box)
                        .setNegativeButton(android.R.string.cancel, null).show();
                list.setOnItemClickListener((parent, v, pos, id) -> {
                    int index = items.indexOf(adapter.getItem(pos));
                    if (index >= 0) { dlg.dismiss(); openSection(h, parents.get(index)); }
                });
            });
        }
        addNavigationPref(links, R.drawable.ic_oui_settings_outline,
                getString(R.string.app_language), AppLanguage.currentLabel(requireContext()), null,
                () -> AppLanguage.show(requireContext()));
        for (int i = 0; i < sections.size(); i++) {
            String title = sections.get(i);
            String sub = BuildConfig.IS_PLAY_FLAVOR ? null : sectionSubtitle(title);
            androidx.preference.Preference link = addNavigationPref(links, R.drawable.ic_oui_apps_outline,
                    title, sub, null, () -> openSection(h, title));
            MenuArtwork.section(link, title);
        }
    }

    private static String sectionTitle(String title) {
        if (!BuildConfig.IS_PLAY_FLAVOR) {
            if ("Special thanks".equals(title) || "On X".equals(title) || "Open-source credits".equals(title)) {
                return "About & Credits";
            }
            if ("Reset".equals(title)) return "Backup & Reset";
            if ("Crash reports & privacy".equals(title)) return "Updates & Privacy";
            return title;
        }
        if ("Special thanks".equals(title) || "On X".equals(title) || "Open-source credits".equals(title)) return "Credits";
        if ("OneUi Pro".equals(title) || "Updates & about".equals(title)) return "Updates & about";
        return title;
    }

    private String sectionSubtitle(String title) {
        if ("Backup & Reset".equals(title)) return getString(R.string.section_backup_detail);
        if ("Logs & Diagnostics".equals(title)) return getString(R.string.section_logs_detail);
        if ("Appearance & Haptics".equals(title)) return getString(R.string.section_appearance_detail);
        if ("Updates & Privacy".equals(title)) return getString(R.string.section_updates_detail);
        if ("About & Credits".equals(title)) return getString(R.string.section_credits_detail);
        return null;
    }

    private void openSection(SettingsHost h,String title){
        ToolsPrefsFragment page=new ToolsPrefsFragment();
        android.os.Bundle args=new android.os.Bundle();
        args.putString("section",title);
        page.setArguments(args);
        h.navigateToSubPage(page,title,"");
    }

    void addCrashReportSection(@NonNull PreferenceScreen screen,
                               @NonNull final SharedPreferences prefs,
                               @NonNull final SettingsHost h) {
        PreferenceCategory crashCat = addCategory(screen, "Crash reports & privacy");
        addCrashReportInto(crashCat, prefs, h);
    }

    void addCrashReportInto(@NonNull PreferenceCategory crashCat,
                            @NonNull final SharedPreferences prefs,
                            @NonNull final SettingsHost h) {
        final Context ctx = requireContext();
        boolean autoCrash = prefs.getBoolean(Config.K_AUTO_CRASH_REPORTS, Config.D_AUTO_CRASH_REPORTS);
        addSwitchPref(crashCat,
                R.drawable.ic_oui_security_outline,
                getString(R.string.ui_automatic_crash_reports),
                getString(R.string.ui_off_by_default_sends_anonymous_pii_redacted),
                autoCrash,
                true,
                checked -> {
                    prefs.edit().putBoolean(Config.K_AUTO_CRASH_REPORTS, checked).commit();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 160L);
                });

        addNavigationPref(crashCat,
                R.drawable.ic_oui_info_outline,
                getString(R.string.ui_report_status_privacy),
                CrashReporter.formatStatusSummary(ctx, prefs),
                CrashReporter.hasPendingCrash(ctx) ? R.color.oneui_warning : null,
                () -> showCrashPrivacyDialog(ctx, prefs, h));
    }

    private void showCrashPrivacyDialog(@NonNull Context ctx,
                                        @NonNull SharedPreferences prefs,
                                        @NonNull SettingsHost h) {
        AlertDialog.Builder b = new AlertDialog.Builder(ctx)
                .setTitle(getString(R.string.ui_crash_report_status_privacy))
                .setMessage(CrashReporter.buildPrivacyStatusBody(ctx, prefs))
                .setPositiveButton(getString(R.string.ui_common_coffee_close), null)
                .setNeutralButton(getString(R.string.ui_privacy_policy), (d, w) -> h.openUrl(Config.URL_PRIVACY_POLICY));
        if (CrashReporter.hasPendingCrash(ctx)) {
            b.setNegativeButton(getString(R.string.ui_delete_pending), (d, w) -> {
                CrashReporter.deletePendingCrash(ctx);
                h.showToast(getString(R.string.ui_pending_crash_report_deleted));
                reloadScreen();
            });
        }
        SeslGlassHelper.showGlassDialog(b);
    }

    void addBackupSection(@NonNull PreferenceScreen screen, @NonNull final SettingsHost h) {
        PreferenceCategory backupCat = addCategory(screen, "Settings backup & restore");
        addActionPref(backupCat,
                R.drawable.ic_oui_accounts_backup,
                getString(R.string.ui_backup_settings_json),
                getString(R.string.ui_export_preferences_via_android_file_picker_excludes),
                null,
                h::startSettingsBackup);
        addActionPref(backupCat,
                R.drawable.ic_oui_import,
                getString(R.string.ui_restore_settings_json),
                getString(R.string.ui_import_a_saved_oneui_pro_json_backup),
                null,
                h::startSettingsRestore);

        PreferenceCategory resetCat = addCategory(screen, "Reset");
        addDestructivePref(resetCat,
                R.drawable.ic_oui_delete_outline,
                getString(R.string.ui_reset_to_safe_defaults),
                getString(R.string.ui_restores_module_switches_and_presets_to_safe),
                h::promptResetDefaults);
    }

    void addBackupAndResetInto(@NonNull PreferenceCategory cat, @NonNull final SettingsHost h) {
        addActionPref(cat,
                R.drawable.ic_oui_accounts_backup,
                getString(R.string.ui_backup_settings_json),
                getString(R.string.ui_export_preferences_via_android_file_picker_excludes),
                null,
                h::startSettingsBackup);
        addActionPref(cat,
                R.drawable.ic_oui_import,
                getString(R.string.ui_restore_settings_json),
                getString(R.string.ui_import_a_saved_oneui_pro_json_backup),
                null,
                h::startSettingsRestore);
        addDestructivePref(cat,
                R.drawable.ic_oui_delete_outline,
                getString(R.string.ui_reset_to_safe_defaults),
                getString(R.string.ui_restores_module_switches_and_presets_to_safe),
                h::promptResetDefaults);
    }

    void addHapticsSection(@NonNull PreferenceScreen screen, @NonNull final SharedPreferences prefs) {
        PreferenceCategory hapticsCat = addCategory(screen, "Haptics");
        addHapticsPreferencesInto(hapticsCat, prefs);
    }

    void addHapticsPreferencesInto(@NonNull PreferenceCategory cat, @NonNull final SharedPreferences prefs) {
        addSwitchPref(cat,
                R.drawable.ic_oui_vibrate,
                getString(R.string.ui_hd_linear_motor_haptics),
                getString(R.string.ui_crisp_samsung_tactile_primitives_on_switches_taps),
                prefs.getBoolean(Config.K_HAPTICS, Config.D_HAPTICS),
                true,
                checked -> {
                    OneUiHaptics.setEnabledCache(checked);
                    prefs.edit().putBoolean(Config.K_HAPTICS, checked).commit();
                    View rv = getListView();
                    if (checked && rv != null) {
                        OneUiHaptics.playForce(rv, OneUiHaptics.Effect.TOGGLE_ON);
                    }
                });
        addActionPref(cat,
                R.drawable.ic_oui_sound_vibrate,
                getString(R.string.ui_test_haptics_showcase),
                getString(R.string.ui_feel_tap_toggle_aurora_pulse_and_confirmation),
                R.color.oneui_primary,
                () -> {
                    View rv = getListView();
                    if (rv != null) OneUiHaptics.playShowcase(rv);
                });
    }
}
