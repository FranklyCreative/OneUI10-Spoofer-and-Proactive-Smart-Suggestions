package uk.localresearch.oneuimodule2;

import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/**
 * Dedicated SESL9 sub-page separating Safe App Presets (test, camera, goodlock, samsungapps)
 * from Caution / Experimental Presets (samsung_camera, any_scoped).
 */
public final class AppPresetsSubFragment extends BaseSeslPrefsFragment {

    private static final String ARG_RISKY = "risky_mode";
    private boolean expandedUnavailable;

    static AppPresetsSubFragment newInstance(boolean riskyMode) {
        AppPresetsSubFragment f = new AppPresetsSubFragment();
        Bundle args = new Bundle();
        args.putBoolean(ARG_RISKY, riskyMode);
        f.setArguments(args);
        return f;
    }

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        final SettingsHost h = host();
        if (h == null) return;
        boolean riskyMode = getArguments() != null && getArguments().getBoolean(ARG_RISKY, false);
        if (riskyMode) {
            buildRiskyPresets(screen, h);
        } else {
            buildSafePresets(screen, h);
        }
    }

    private void buildSafePresets(PreferenceScreen screen, SettingsHost h) {
        PreferenceCategory cat = addCategory(screen, "Safe App Presets");
        addPresetSwitch(cat, h, "test", getString(R.string.ui_standalone_spoof_check_app),
                "Optional companion verification app (uk.localresearch.oneuicheck)");
        addPresetSwitch(cat, h, "camera", getString(R.string.ui_clock_weather),
                getString(R.string.ui_samsung_clock_and_samsung_weather));
        addPresetSwitch(cat, h, "goodlock", getString(R.string.ui_good_lock_modules),
                getString(R.string.ui_good_lock_quickstar_home_up_multistar_lockstar));
        addPresetSwitch(cat, h, "samsungapps", getString(R.string.ui_samsung_apps),
                getString(R.string.ui_tips_notes_members_gallery_soundalive));
        addPresetSwitch(cat, h, "smart_view", getString(R.string.ui_smart_view_cast_ai_safe),
                getString(R.string.ui_smart_mirroring_app_cast_d2d_quick_connect));
        addPresetSwitch(cat, h, "edge_panel", getString(R.string.ui_edge_panel_add_ons_ai_safe),
                getString(R.string.ui_tasks_edge_clipboard_edge_apps_edge_cocktailbar));

        PreferenceCategory noteCat = addCategory(screen, "Built-in Safety Blocklist");
        addActionPref(noteCat,
                getString(R.string.ui_apps_excluded_from_version_changes),
                getString(R.string.ui_the_list_includes_android_settings_galaxy_store),
                null,
                null);

        PreferenceCategory unavailCat = addCategory(screen, "Unavailable on this phone");
        java.util.List<String[]> missing = new java.util.ArrayList<>();
        checkMissing(h, missing, "Gallery & Photo Editor", "com.sec.android.gallery3d");
        checkMissing(h, missing, "Samsung Camera", BetaSupport.CAMERA);
        checkMissing(h, missing, "Samsung Health", "com.sec.android.app.shealth");
        checkMissing(h, missing, "Smart Suggestions (Now Brief)", "com.samsung.android.smartsuggestions");
        checkMissing(h, missing, "Bixby Agent", "com.samsung.android.bixby.agent");
        checkMissing(h, missing, "My Collection (Memory)", "com.samsung.android.app.memory");
        if (missing.isEmpty()) {
            addActionPref(unavailCat, R.drawable.ic_oui_checkbox_checked_outline,
                    getString(R.string.ui_all_core_samsung_apps_detected),
                    getString(R.string.ui_no_missing_companion_packages_on_this_device), R.color.oneui_success, null);
        } else {
            addNavigationPref(unavailCat, R.drawable.ic_oui_apps_outline,
                    expandedUnavailable ? getString(R.string.ui_hide_unavailable_apps)
                            : "Show unavailable apps (" + missing.size() + ")",
                    getString(R.string.ui_packages_not_installed_or_disabled_on_this),
                    null, () -> {
                        expandedUnavailable = !expandedUnavailable;
                        reloadScreen();
                    });
            if (expandedUnavailable) {
                for (String[] m : missing) {
                    InstalledAppIcons.bind(addActionPref(unavailCat, m[0],
                            "Package missing or disabled: " + m[1], null, null), m[1]);
                }
            }
        }

        FullToolsSubFragments.addContextualDownloadRow(this, screen, h,
                FullToolsSubFragments.SEC_COMPANIONS,
                getString(R.string.ui_companion_samsung_apk_matrix_galaxy_labs_built));
    }

    private void checkMissing(SettingsHost h, java.util.List<String[]> out, String label, String pkg) {
        boolean ok = h.pkgVersion(pkg) != null && !CompatChecker.isPackageDisabled(requireContext(), pkg);
        if (!ok) out.add(new String[]{label, pkg});
    }

    private void buildRiskyPresets(PreferenceScreen screen, SettingsHost h) {
        final SharedPreferences prefs = h.getSpoofPrefs();

        PreferenceCategory warnCat = addCategory(screen, "Caution");
        addActionPref(warnCat,
                getString(R.string.ui_keep_these_off_unless_testing),
                getString(R.string.ui_spoofing_samsung_camera_galaxy_store_or_android),
                R.color.oneui_warning,
                null);

        boolean anyRiskyOn = h.isPresetOn("samsung_camera")
                || prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED);
        if (anyRiskyOn) {
            addActionPref(warnCat,
                    getString(R.string.ui_switch_off_all_risky_presets),
                    getString(R.string.ui_turns_off_samsung_camera_and_allow_any),
                    R.color.oneui_error,
                    () -> {
                        h.switchOffRiskyPresets();
                        reloadScreen();
                    });
        }

        PreferenceCategory cat = addCategory(screen, "Experimental & High-Risk Presets");
        addPresetSwitch(cat, h, "samsung_camera", getString(R.string.ui_samsung_camera_experimental),
                getString(R.string.ui_non_s26_camera_builds_can_crash_when));
        addSwitchPref(cat,
                getString(R.string.ui_allow_any_other_scoped_app),
                getString(R.string.ui_applies_to_other_unblocked_apps_selected_in),
                prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED),
                true,
                checked -> {
                    prefs.edit().putBoolean(Config.K_ANY_SCOPED, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        addActionPref(cat,
                getString(R.string.ui_galaxy_store_android_settings_blocked),
                getString(R.string.ui_hard_blocked_for_safety_in_config_blocked),
                null,
                null);
    }

    private void addPresetSwitch(PreferenceCategory cat, SettingsHost h, String id, String title, String desc) {
        String[] pkgs = Config.PRESETS.get(id);
        int installed = 0;
        int total = pkgs == null ? 0 : pkgs.length;
        if (pkgs != null) {
            for (String p : pkgs) {
                if (h.pkgVersion(p) != null) installed++;
            }
        }
        String installBadge = installed > 0
                ? (total > 1 ? ("Installed (" + installed + "/" + total + ")") : "Installed")
                : "Missing or disabled";
        androidx.preference.Preference row = addSwitchPref(cat,
                title,
                desc + " \u00b7 " + installBadge,
                h.isPresetOn(id),
                true,
                checked -> {
                    h.togglePresetWithFeatureSync(id, checked);
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        if ("samsungapps".equals(id) || pkgs == null) InstalledAppIcons.bind(row);
        else InstalledAppIcons.bind(row, pkgs);
    }
}
