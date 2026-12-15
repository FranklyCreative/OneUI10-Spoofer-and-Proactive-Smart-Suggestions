package uk.localresearch.oneuimodule2;

import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/**
 * Dedicated SESL9 sub-page separating Safe App Presets (test, camera, goodlock, samsungapps)
 * from Caution / Experimental Presets (samsung_camera, store, settings, any_scoped).
 */
public final class AppPresetsSubFragment extends BaseSeslPrefsFragment {

    private static final String ARG_RISKY = "risky_mode";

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
                "The list includes Android Settings, Galaxy Store, Samsung Pay, Samsung Wallet and Google Play services. It does not cover every banking app. Keep banking and authentication apps out of the module scope.",
                null,
                null);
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
                || h.isPresetOn("store")
                || h.isPresetOn("settings")
                || prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED);
        if (anyRiskyOn) {
            addActionPref(warnCat,
                    "Switch off all risky presets",
                    "Turns off Samsung Camera, Galaxy Store, Android Settings, and Allow any scoped app",
                    R.color.oneui_error,
                    () -> {
                        h.switchOffRiskyPresets();
                        reloadScreen();
                    });
        }

        PreferenceCategory cat = addCategory(screen, "Experimental & High-Risk Presets");
        addPresetSwitch(cat, h, "samsung_camera", "Samsung Camera (experimental)",
                "Non-S26 camera builds can crash when spoofed. Model spoof is always skipped inside Camera.");
        addPresetSwitch(cat, h, "store", "Galaxy Store (risky)",
                "May offer app updates that will not run on your phone.");
        addPresetSwitch(cat, h, "settings", "Android Settings (risky)",
                "Can crash Android Settings. Use Live Galaxy AI XML Patcher instead.");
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
                ? (total > 1 ? ("Enabled (" + installed + "/" + total + ")") : "Enabled")
                : "Missing or disabled";
        addSwitchPref(cat,
                title,
                desc + " \u00b7 " + installBadge,
                h.isPresetOn(id),
                true,
                checked -> {
                    h.togglePresetWithFeatureSync(id, checked);
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
    }
}
