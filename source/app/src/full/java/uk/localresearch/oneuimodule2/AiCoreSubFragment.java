package uk.localresearch.oneuimodule2;

import android.content.SharedPreferences;
import android.os.Build;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

/**
 * Dedicated SESL9 sub-page for AI Core hooks, custom One UI / SEP / AI targets,
 * and opt-in Device Identity (Galaxy S27 Ultra) spoofing.
 */
public final class AiCoreSubFragment extends BaseSeslPrefsFragment {

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        final SettingsHost h = host();
        if (h == null) return;
        final SharedPreferences prefs = h.getSpoofPrefs();
        final CompatChecker.DeviceSnapshot device = h.getDeviceSnapshot();
        final boolean unlocked = addAvailabilityGateIfNeeded(screen, CompatChecker.CAT_AI_CORE);

        // Actual vs Configured software clarity
        PreferenceCategory swCat = addCategory(screen, "Software overview");
        addValuePref(swCat, R.drawable.ic_oui_device_outline,
                getString(R.string.ai_device_software), "Real phone firmware (SDK " + Build.VERSION.SDK_INT + ")",
                FlavorUiBridge.formatDeviceSoftwareFull(device), null);
        int oneUi = prefs.getInt(Config.K_ONEUI, Config.D_ONEUI);
        int sep = prefs.getInt(Config.K_SEP, Config.D_SEP);
        int aiVer = prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION);
        addValuePref(swCat, R.drawable.ic_oui_star_outline,
                getString(R.string.ai_target_software), "SEP " + sep,
                "One UI " + Config.pretty(oneUi) + " \u00b7 AI " + aiVer, null);

        // Core Hooks
        PreferenceCategory hooksCat = addCategory(screen, "Core spoof hooks");
        addSwitchPref(hooksCat,
                "Enable Galaxy AI version spoof (AI " + prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION) + ")",
                "Hooks SemFloatingFeature AI version, GenAI support, and native AI flags inside scoped apps",
                prefs.getBoolean(Config.K_AI_VERSION_ON, Config.D_AI_VERSION_ON),
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_AI_VERSION_ON, checked).commit();
                    h.onPrefChanged();
                });

        addSwitchPref(hooksCat,
                "One UI 10 system features",
                "Reports One UI 10 / SEP system capability checks as supported in scoped apps",
                prefs.getBoolean(Config.K_FEATURES, Config.D_FEATURES),
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_FEATURES, checked).commit();
                    h.onPrefChanged();
                });

        addSwitchPref(hooksCat,
                "System property & getprop hooks",
                "Returns matching One UI and SEP values for SystemProperties and shell getprop queries",
                prefs.getBoolean(Config.K_GETPROP, Config.D_GETPROP),
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_GETPROP, checked).commit();
                    h.onPrefChanged();
                });

        // Custom Target Values
        PreferenceCategory targetCat = addCategory(screen, "Target versions");
        addNavigationPref(targetCat,
                R.drawable.ic_oui_settings_outline,
                "Edit One UI, SEP & AI version targets",
                "One UI " + Config.pretty(oneUi) + " (" + oneUi + ") \u00b7 SEP " + sep + " \u00b7 AI " + aiVer,
                null,
                unlocked ? () -> showTargetValuesDialog(h) : () -> {});

        // Device Identity (Opt-in)
        PreferenceCategory idCat = addCategory(screen, "Device Identity (Opt-in)");
        boolean modelOn = prefs.getBoolean(Config.K_MODEL_ON, Config.D_MODEL_ON);
        addSwitchPref(idCat,
                "Spoof device model",
                "Off by default. Automatically skipped inside Samsung Camera to protect sensor profiles.",
                modelOn,
                unlocked,
                checked -> {
                    prefs.edit().putBoolean(Config.K_MODEL_ON, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });

        String curModel = prefs.getString(Config.K_MODEL, Config.D_MODEL);
        String curMarket = prefs.getString(Config.K_MARKETNAME, Config.D_MARKETNAME);
        String curDev = prefs.getString(Config.K_DEVICE, Config.D_DEVICE);
        String idSummary = modelOn
                ? (curModel + (curMarket.isEmpty() ? "" : (" \u00b7 " + curMarket))
                + (curDev.isEmpty() ? "" : (" \u00b7 " + curDev)))
                : ("Keeping real phone identity (" + Build.MODEL + ")");
        addActionPref(idCat,
                "Edit model, marketing name & codename",
                idSummary,
                modelOn ? R.color.oneui_primary : null,
                unlocked ? () -> showIdentityDialog(h) : null);

        // Quick Actions & Technical Flags
        PreferenceCategory actCat = addCategory(screen, "Quick Actions");
        addActionPref(actCat,
                "Open Samsung Galaxy AI settings",
                "Jump straight to Settings > Galaxy AI",
                R.color.oneui_primary,
                h::openSamsungGalaxyAiSettings);
        addActionPref(actCat,
                "Apply & restart scoped apps",
                "Force-stop active targets so new values take effect immediately",
                null,
                () -> h.promptRestartAllOrPending(false));
        addActionPref(actCat,
                "View technical flags",
                "Inspect exact SystemProperties and SemFloatingFeature keys",
                null,
                () -> h.showMonospaceDialog(
                        "AI Core Technical Flags",
                        "ro.build.version.oneui = " + prefs.getInt(Config.K_ONEUI, Config.D_ONEUI) + "\n"
                                + "ro.build.version.sep / SEM_PLATFORM_INT = " + prefs.getInt(Config.K_SEP, Config.D_SEP) + "\n"
                                + "hasSystemFeature: com.samsung.android.oneui.version.*\n"
                                + Config.FF_AI_VERSION + " = " + prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION) + "\n"
                                + Config.FF_FRAMEWORK_AI_VERSION + " = " + prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION) + "\n"
                                + Config.FF_DISABLE_NATIVE_AI + " = FALSE\n"
                                + Config.FF_COMMON_SUPPORT_GENAI + " = TRUE\n"
                                + "Model spoof active: " + prefs.getBoolean(Config.K_MODEL_ON, Config.D_MODEL_ON)
                                + " (" + prefs.getString(Config.K_MODEL, Config.D_MODEL) + ")",
                        "AI Core Flags"));
    }

    private void showTargetValuesDialog(final SettingsHost h) {
        final SharedPreferences prefs = h.getSpoofPrefs();
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_ai_target_values, null);
        final EditText etAi = view.findViewById(R.id.input_ai_version);
        final EditText etOneUi = view.findViewById(R.id.input_oneui_version);
        final EditText etSep = view.findViewById(R.id.input_sep_version);

        etAi.setText(String.valueOf(prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION)));
        etOneUi.setText(String.valueOf(prefs.getInt(Config.K_ONEUI, Config.D_ONEUI)));
        etSep.setText(String.valueOf(prefs.getInt(Config.K_SEP, Config.D_SEP)));

        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle("Custom Target Versions")
                .setView(view)
                .setPositiveButton("Save", (d, w) -> {
                    int ai = parseInt(etAi.getText().toString());
                    int o = parseInt(etOneUi.getText().toString());
                    int s = parseInt(etSep.getText().toString());
                    if (o < 10000 || o > 990000 || s < 100000 || s > 990000) {
                        h.showToast("Values out of range. Use numbers like 100000 and 190000.");
                        return;
                    }
                    if (!Config.validAiVersion(ai)) {
                        h.showToast("AI version must be 5 digits like 20271 (20200 to 20999).");
                        return;
                    }
                    prefs.edit()
                            .putInt(Config.K_ONEUI, o)
                            .putInt(Config.K_SEP, s)
                            .putInt(Config.K_AI_VERSION, ai)
                            .commit();
                    h.onPrefChanged();
                    reloadScreen();
                    h.showToast("Target versions saved.");
                })
                .setNeutralButton("Defaults", (d, w) -> {
                    prefs.edit()
                            .putInt(Config.K_ONEUI, Config.D_ONEUI)
                            .putInt(Config.K_SEP, Config.D_SEP)
                            .putInt(Config.K_AI_VERSION, Config.D_AI_VERSION)
                            .commit();
                    h.onPrefChanged();
                    reloadScreen();
                    h.showToast("Restored default targets (One UI 10.0 · SEP 190000 · AI 20271).");
                })
                .setNegativeButton("Cancel", null));
    }

    private void showIdentityDialog(final SettingsHost h) {
        final SharedPreferences prefs = h.getSpoofPrefs();
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_device_identity, null);
        final EditText etModel = view.findViewById(R.id.input_model);
        final EditText etMarket = view.findViewById(R.id.input_marketname);
        final EditText etDev = view.findViewById(R.id.input_device);
        final EditText etProd = view.findViewById(R.id.input_product);

        etModel.setText(prefs.getString(Config.K_MODEL, Config.D_MODEL));
        etMarket.setText(prefs.getString(Config.K_MARKETNAME, Config.D_MARKETNAME));
        etDev.setText(prefs.getString(Config.K_DEVICE, Config.D_DEVICE));
        etProd.setText(prefs.getString(Config.K_PRODUCT, Config.D_PRODUCT));

        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                .setTitle("Device Identity Spoof")
                .setView(view)
                .setPositiveButton("Save", (d, w) -> {
                    String dev = etDev.getText().toString().trim();
                    if (!dev.isEmpty() && !Config.validDevice(dev)) {
                        h.showToast("Device codename must use lowercase letters, numbers, and _ only.");
                        return;
                    }
                    String prod = etProd.getText().toString().trim();
                    if (!prod.isEmpty() && !Config.validDevice(prod)) {
                        h.showToast("Product name must use lowercase letters, numbers, and _ only.");
                        return;
                    }
                    prefs.edit()
                            .putString(Config.K_MODEL, etModel.getText().toString().trim())
                            .putString(Config.K_MARKETNAME, etMarket.getText().toString().trim())
                            .putString(Config.K_DEVICE, dev)
                            .putString(Config.K_PRODUCT, prod)
                            .commit();
                    h.onPrefChanged();
                    reloadScreen();
                    h.showToast("Device identity values saved.");
                })
                .setNegativeButton("Cancel", null));
    }

    private static int parseInt(String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (Throwable t) {
            return -1;
        }
    }
}
