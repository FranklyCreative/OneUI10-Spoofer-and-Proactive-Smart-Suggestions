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
        addPresetSwitch(cat, h, "test", "Standalone Spoof Check App",
                "Optional companion verification app (uk.localresearch.oneuicheck)");
        addPresetSwitch(cat, h, "camera", "Clock & Weather",
                "Samsung Clock and Samsung Weather");
        addPresetSwitch(cat, h, "goodlock", "Good Lock & Modules",
                "Good Lock, QuickStar, Home Up, MultiStar & LockStar");
        addPresetSwitch(cat, h, "samsungapps", "Samsung Apps",
                "Tips, Notes, Members, Gallery & SoundAlive");
        addPresetSwitch(cat, h, "smart_view", "Smart View & Cast (AI-safe)",
                "Smart Mirroring App Cast, D2D Quick Connect & wireless display support");
        addPresetSwitch(cat, h, "edge_panel", "Edge panel add-ons (AI-safe)",
                "Tasks Edge, Clipboard Edge, Apps Edge & CocktailBar support");

        PreferenceCategory noteCat = addCategory(screen, "Built-in Safety Blocklist");
        addActionPref(noteCat,
                "Apps excluded from version changes",
                "The list includes Android Settings, Galaxy Store, Samsung Pay, Samsung Wallet, Samsung Pass and Google Play services. It does not cover every banking app. Keep banking and authentication apps out of the module scope.",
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
                    "All core Samsung apps detected",
                    "No missing companion packages on this device.", R.color.oneui_success, null);
        } else {
            addNavigationPref(unavailCat, R.drawable.ic_oui_apps_outline,
                    expandedUnavailable ? "Hide unavailable apps"
                            : "Show unavailable apps (" + missing.size() + ")",
                    "Packages not installed or disabled on this phone",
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
                "Companion Samsung APK Matrix, Galaxy Labs & built-in modules");
    }

    private void checkMissing(SettingsHost h, java.util.List<String[]> out, String label, String pkg) {
        boolean ok = h.pkgVersion(pkg) != null && !CompatChecker.isPackageDisabled(requireContext(), pkg);
        if (!ok) out.add(new String[]{label, pkg});
    }

    private void buildRiskyPresets(PreferenceScreen screen, SettingsHost h) {
        final SharedPreferences prefs = h.getSpoofPrefs();

        PreferenceCategory warnCat = addCategory(screen, "Caution");
        addActionPref(warnCat,
                "Keep these off unless testing",
                "Spoofing Samsung Camera, Galaxy Store, or Android Settings can crash those apps or offer incompatible updates. Use Live Galaxy AI XML Patcher instead of hooking Settings.",
                R.color.oneui_warning,
                null);

        boolean anyRiskyOn = h.isPresetOn("samsung_camera")
                || prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED);
        if (anyRiskyOn) {
            addActionPref(warnCat,
                    "Switch off all risky presets",
                    "Turns off Samsung Camera and Allow any scoped app",
                    R.color.oneui_error,
                    () -> {
                        h.switchOffRiskyPresets();
                        reloadScreen();
                    });
        }

        PreferenceCategory cat = addCategory(screen, "Experimental & High-Risk Presets");
        addPresetSwitch(cat, h, "samsung_camera", "Samsung Camera (experimental)",
                "Non-S26 camera builds can crash when spoofed. Model spoof is always skipped inside Camera.");
        addSwitchPref(cat,
                "Allow any other scoped app",
                "Applies to other unblocked apps selected in Vector or LSPosed. Leave this off to use only the listed presets.",
                prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED),
                true,
                checked -> {
                    prefs.edit().putBoolean(Config.K_ANY_SCOPED, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        addActionPref(cat,
                "Galaxy Store & Android Settings blocked",
                "Hard-blocked for safety in Config.BLOCKED. Use Live Galaxy AI XML Patcher instead of hooking Settings.",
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
