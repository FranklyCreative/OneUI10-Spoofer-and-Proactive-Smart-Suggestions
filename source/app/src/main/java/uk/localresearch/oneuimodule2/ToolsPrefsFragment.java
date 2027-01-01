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
                if (!android.text.TextUtils.equals(group.getTitle(), section)
                        && !android.text.TextUtils.equals(sectionTitle(String.valueOf(group.getTitle())), section)) {
                    screen.removePreference(group);
                }
            }
            // The toolbar already names a single-section screen. Preserve descriptions
            // and all section headings on pages split into several groups.
            if (screen.getPreferenceCount() == 1
                    && android.text.TextUtils.equals(screen.getPreference(0).getTitle(), section)) {
                screen.getPreference(0).setTitle(null);
            }
            return;
        }
        java.util.List<String> sections = new java.util.ArrayList<>();
        java.util.List<String> items = new java.util.ArrayList<>();
        java.util.List<String> parents = new java.util.ArrayList<>();
        for (int i=0; i<screen.getPreferenceCount(); i++) {
            androidx.preference.PreferenceGroup group = (androidx.preference.PreferenceGroup)screen.getPreference(i);
            String title = String.valueOf(group.getTitle());
            if (group.getPreferenceCount()==0) continue;
            String destination = sectionTitle(title);
            if (!sections.contains(destination)) sections.add(destination);
            for (int k=0;k<group.getPreferenceCount();k++) {
                androidx.preference.Preference child=group.getPreference(k);
                if(child.isVisible() && child.getTitle()!=null) {
                    items.add(UiLabels.text(requireContext(), child.getTitle().toString())
                            +"  ·  "+UiLabels.text(requireContext(), title));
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
        for (int i = 0; i < sections.size(); i++) {
            String title = sections.get(i);
            String sub = BuildConfig.IS_PLAY_FLAVOR ? null : sectionSubtitle(title);
            androidx.preference.Preference link = addNavigationPref(links, R.drawable.ic_oui_apps_outline,
                    sectionLabel(title), sub, null, () -> openSection(h, title));
            MenuArtwork.section(link, title);
        }
        FlavorUiBridge.addReviewLinks(this, links, h);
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

    private String sectionLabel(String title) {
        if ("Backup & Reset".equals(title)) return getString(R.string.tour_backup);
        if ("Logs & Diagnostics".equals(title)) return getString(R.string.tour_logs);
        if ("Appearance & Haptics".equals(title)) return getString(R.string.tour_look);
        if ("Updates & Privacy".equals(title)) return getString(R.string.tour_updates);
        if ("About & Credits".equals(title)) return getString(R.string.tour_about);
        return title;
    }

    private String sectionSubtitle(String title) {
        if ("Backup & Reset".equals(title)) return getString(R.string.tour_b_desc);
        if ("Logs & Diagnostics".equals(title)) return getString(R.string.tour_l_desc);
        if ("Appearance & Haptics".equals(title)) return getString(R.string.ui_display_desc);
        if ("Updates & Privacy".equals(title)) return getString(R.string.tour_u_desc);
        if ("About & Credits".equals(title)) return getString(R.string.tour_a_info);
        return null;
    }

    private void openSection(SettingsHost h,String title){
        ToolsPrefsFragment page=new ToolsPrefsFragment();
        android.os.Bundle args=new android.os.Bundle();
        args.putString("section",title);
        page.setArguments(args);
        h.navigateToSubPage(page,sectionLabel(title),"");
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
                "Automatic crash reports",
                "Off by default \u00b7 Sends anonymous, PII-redacted crash traces only after an app crash (zero GMS)",
                autoCrash,
                true,
                checked -> {
                    prefs.edit().putBoolean(Config.K_AUTO_CRASH_REPORTS, checked).commit();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 160L);
                });

        addNavigationPref(crashCat,
                R.drawable.ic_oui_info_outline,
                "Report status & privacy",
                CrashReporter.formatStatusSummary(ctx, prefs),
                CrashReporter.hasPendingCrash(ctx) ? R.color.oneui_warning : null,
                () -> showCrashPrivacyDialog(ctx, prefs, h));
    }

    private void showCrashPrivacyDialog(@NonNull Context ctx,
                                        @NonNull SharedPreferences prefs,
                                        @NonNull SettingsHost h) {
        AlertDialog.Builder b = new AlertDialog.Builder(ctx)
                .setTitle("Crash Report Status & Privacy")
                .setMessage(CrashReporter.buildPrivacyStatusBody(ctx, prefs))
                .setPositiveButton("Close", null)
                .setNeutralButton("Privacy Policy", (d, w) -> h.openUrl(Config.URL_PRIVACY_POLICY));
        if (CrashReporter.hasPendingCrash(ctx)) {
            b.setNegativeButton("Delete pending", (d, w) -> {
                CrashReporter.deletePendingCrash(ctx);
                h.showToast("Pending crash report deleted.");
                reloadScreen();
            });
        }
        SeslGlassHelper.showGlassDialog(b);
    }

    void addBackupSection(@NonNull PreferenceScreen screen, @NonNull final SettingsHost h) {
        PreferenceCategory backupCat = addCategory(screen, "Settings backup & restore");
        addActionPref(backupCat,
                R.drawable.ic_oui_accounts_backup,
                "Backup settings (JSON)",
                "Export preferences via Android file picker (excludes private credentials)",
                null,
                h::startSettingsBackup);
        addActionPref(backupCat,
                R.drawable.ic_oui_import,
                "Restore settings (JSON)",
                "Import a saved OneUi Pro JSON backup",
                null,
                h::startSettingsRestore);

        PreferenceCategory resetCat = addCategory(screen, "Reset");
        addDestructivePref(resetCat,
                R.drawable.ic_oui_delete_outline,
                "Reset to safe defaults",
                "Restores module switches and presets to safe defaults",
                h::promptResetDefaults);
    }

    void addBackupAndResetInto(@NonNull PreferenceCategory cat, @NonNull final SettingsHost h) {
        addActionPref(cat,
                R.drawable.ic_oui_accounts_backup,
                "Backup settings (JSON)",
                "Export preferences via Android file picker (excludes private credentials)",
                null,
                h::startSettingsBackup);
        addActionPref(cat,
                R.drawable.ic_oui_import,
                "Restore settings (JSON)",
                "Import a saved OneUi Pro JSON backup",
                null,
                h::startSettingsRestore);
        addDestructivePref(cat,
                R.drawable.ic_oui_delete_outline,
                "Reset to safe defaults",
                "Restores module switches and presets to safe defaults",
                h::promptResetDefaults);
    }

    void addHapticsSection(@NonNull PreferenceScreen screen, @NonNull final SharedPreferences prefs) {
        PreferenceCategory hapticsCat = addCategory(screen, "Haptics");
        addHapticsPreferencesInto(hapticsCat, prefs);
    }

    void addHapticsPreferencesInto(@NonNull PreferenceCategory cat, @NonNull final SharedPreferences prefs) {
        androidx.preference.Preference theme = addActionPref(cat, R.drawable.ic_oui_brightness_outline,
                getString(R.string.ui_theme), AppAppearance.label(requireContext()), null,
                () -> AppAppearance.show(requireContext(), () -> {
                    androidx.preference.Preference row = findPreference("app_appearance");
                    if (row != null) row.setSummary(AppAppearance.label(row.getContext()));
                }));
        theme.setKey("app_appearance");
        addActionPref(cat, R.drawable.ic_oui_keyboard_language_nomal,
                getString(R.string.app_language), AppLanguage.currentLabel(requireContext()), null,
                () -> AppLanguage.show(requireContext()));
        addSwitchPref(cat,
                R.drawable.ic_oui_vibrate,
                getString(R.string.ui_feedback),
                getString(R.string.ui_feedback_hint),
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
                getString(R.string.ui_feedback_try),
                null,
                R.color.oneui_primary,
                () -> {
                    View rv = getListView();
                    if (rv != null) OneUiHaptics.playShowcase(rv);
                });
    }
}
