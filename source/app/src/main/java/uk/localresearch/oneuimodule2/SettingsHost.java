package uk.localresearch.oneuimodule2;

import android.content.Intent;
import android.content.SharedPreferences;

import androidx.fragment.app.Fragment;

import java.util.List;
import java.util.Map;

/**
 * Clean contract implemented by SettingsActivity so modular SESL9 tabs and sub-fragments
 * share prefs, device diagnostics, navigation, SAF export/import, and root actions without tight coupling.
 */
interface SettingsHost {
    SharedPreferences getSpoofPrefs();
    boolean isWorldReadable();
    boolean isModuleHookActive();
    CompatChecker.DeviceSnapshot getDeviceSnapshot();
    Map<String, CompatChecker.FeatureStatus> getCompatMap();
    List<CompatChecker.DiagnosticTip> getDiagnosticTips();
    RestartHelper.RestartPlan getPendingRestartPlan();
    int getBottomChromeClearancePx();
    void openPendingRestartSheet();
    void applyPendingRestartsDirect();
    void markPendingRestartsAppliedManually();

    interface SubPageSwitchController {
        int getSwitchOnTextRes();
        int getSwitchOffTextRes();
        boolean isSubPageSwitchChecked();
        void onSubPageSwitchChanged(boolean checked);
    }

    boolean isPresetOn(String presetId);
    boolean isCategoryAvailable(String catKey);
    boolean isManualOverrideOn(String catKey);
    boolean isCategoryDimmed(String catKey);
    String unavailableBadge(String catKey, String fallback);
    String pkgVersion(String pkg);
    Intent safeLaunchIntent(String pkg);
    String installedVersionName();
    String getUpdateStatusText();
    boolean isUpdateChecking();

    void onPrefChanged();
    void togglePresetWithFeatureSync(String presetId, boolean checked);
    void pulseGlow(AiEdgeGlowOverlay.PulseKind kind);
    void previewEdgeGlow();
    void refreshAllState();
    void refreshHeaderAndChrome();

    void navigateToSubPage(Fragment fragment, String title, String subtitle);
    void selectTab(int navItemId);

    void runOneTapAutoSetup();
    void switchOffRiskyPresets();
    void promptRestartAllOrPending(boolean forceAll);
    void promptRestartPackages(List<String> pkgs, boolean includeSystemUi);
    void runBugReport();
    void runUpdateCheck();
    void startAiXmlZipExport();
    void startTorchZipExport();
    void startSettingsBackup();
    void startSettingsRestore();
    void promptResetDefaults();

    void openSamsungGalaxyAiSettings();
    void openXposedManager();
    void openUrl(String url);
    void copyToClipboard(String label, String text, String toastMsg);
    void showToast(String message);
    void showMonospaceDialog(String title, String body, String copyLabel);

    boolean runExclusiveAsync(Runnable task);
    void runBackground(Runnable task);
}
