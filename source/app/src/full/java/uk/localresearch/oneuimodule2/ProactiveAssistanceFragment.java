package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * OneUi Pro settings for opt-in on-device Proactive Assistance, Bixby web
 * automation reporting, and PAC Google provider policy. Never hooks Samsung Settings.
 */
public final class ProactiveAssistanceFragment extends BaseSeslPrefsFragment {
    static final String SBROWSER_API_VERSION_META_KEY = "com.samsung.android.sbrowser.automation.API_VERSION";

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        SettingsHost h = host();
        if (h == null) return;
        SharedPreferences prefs = h.getSpoofPrefs();
        Context ctx = requireContext();

        boolean proactiveOn = prefs.getBoolean(Config.K_PROACTIVE_ASSISTANCE, Config.D_PROACTIVE_ASSISTANCE);
        boolean popupOn = prefs.getBoolean(Config.K_PROACTIVE_FLOATING_POPUP, Config.D_PROACTIVE_FLOATING_POPUP);
        PreferenceCategory assist = addCategory(screen, getString(R.string.proactive_cat_assistance));
        addSwitchPref(assist,
                R.drawable.ic_oui_message_bot,
                getString(R.string.proactive_toggle_title),
                getString(R.string.proactive_toggle_summary),
                proactiveOn,
                true,
                checked -> {
                    prefs.edit().putBoolean(Config.K_PROACTIVE_ASSISTANCE, checked).commit();
                    if (!checked && !SysUiBridge.inlineEnabled(ctx)) {
                        SysUiBridge.resetConfirmation();
                    }
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        addSwitchPref(assist,
                R.drawable.ic_oui_edge_light,
                "Floating Proactive popup",
                "Off by default. Shows a glowing One UI 9.5 floating card with actionable chips above other apps via System UI (zero extra permissions; pauses on Lock Screen, keyboard, and blocked/banking apps). Restart System UI after changing it.",
                popupOn,
                proactiveOn,
                checked -> {
                    prefs.edit().putBoolean(Config.K_PROACTIVE_FLOATING_POPUP, checked).commit();
                    h.onPrefChanged();
                });
        addNavigationPref(assist,
                R.drawable.ic_oui_apps_outline,
                getString(R.string.proactive_allowlist_title),
                getString(R.string.proactive_allowlist_summary),
                null,
                () -> h.navigateToSubPage(new AllowlistSubFragment(),
                        getString(R.string.proactive_allowlist_title),
                        getString(R.string.proactive_allowlist_subtitle)));
        boolean aiReady = AiRouter.canUseAi(ctx);
        String bridgeState = SysUiBridge.bridgeConfirmed
                ? "System UI bridge ACKed"
                : "System UI bridge not verified yet";
        addValuePref(assist, R.drawable.ic_oui_info_outline,
                "Proactive pipeline status",
                (aiReady ? AiRouter.activeRouteSummary(ctx) : "Instant rules active (add a Gemini API key for AI replies)")
                        + " · " + bridgeState,
                aiReady ? "AI ready" : "Rules",
                null);
        assist.addPreference(new GlowActionButtonPreference(
                ctx,
                AiGlowButtonFrame.Style.GEMINI,
                "Test proactive popup",
                "Sends sample Calendar, Maps, and Copy chips through the live System UI bridge",
                false,
                () -> runProactivePopupSelfTest(this, ctx, h)));
        assist.addPreference(new GlowActionButtonPreference(
                ctx,
                AiGlowButtonFrame.Style.GEMINI,
                aiReady ? "Manage Gemini AI key" : "Connect Gemini API key",
                aiReady ? AiRouter.activeRouteSummary(ctx)
                        : "Save your Gemini API key so allowlisted chats get glowing Gemini chips",
                true,
                () -> {
                    Intent i = new Intent(ctx, SuggestionsSettingsActivity.class)
                            .putExtra("show_gemini_fallback", true);
                    startActivity(i);
                }));
        addValuePref(assist, R.drawable.ic_oui_info_outline,
                getString(R.string.proactive_tile_hint_title),
                getString(R.string.proactive_tile_hint_summary),
                getString(R.string.proactive_tile_hint_value),
                null);

        PreferenceCategory ready = addCategory(screen, getString(R.string.proactive_cat_readiness));
        addValuePref(ready, 0, getString(R.string.proactive_ready_ai_version),
                null, readAiVersion(), null);
        addValuePref(ready, 0, getString(R.string.proactive_ready_smartsuggestions),
                null, versionOf(ctx, SmartSuggestionsAiLift.TARGET), null);
        boolean personal = personalContextResolves(ctx);
        addValuePref(ready, 0, getString(R.string.proactive_ready_personal_context),
                null,
                getString(personal ? R.string.proactive_ready_yes : R.string.proactive_ready_no),
                null);
        if (personal) {
            addActionPref(ready, R.drawable.ic_oui_settings_outline,
                    getString(R.string.proactive_open_personal_context),
                    getString(R.string.proactive_open_personal_context_summary),
                    null,
                    () -> openPersonalContext(this, ctx));
        }

        PreferenceCategory bixby = addCategory(screen, getString(R.string.proactive_cat_bixby));
        addSwitchPref(bixby,
                R.drawable.ic_oui_message_bot,
                getString(R.string.bixby_web_toggle_title),
                getString(R.string.bixby_web_toggle_summary),
                prefs.getBoolean(Config.K_BIXBY_WEB_AUTOMATION, Config.D_BIXBY_WEB_AUTOMATION),
                true,
                checked -> {
                    prefs.edit().putBoolean(Config.K_BIXBY_WEB_AUTOMATION, checked).commit();
                    h.onPrefChanged();
                });
        addValuePref(bixby, 0, getString(R.string.bixby_ready_version),
                null, versionOf(ctx, BixbyWebAutomationHooks.TARGET), null);
        addValuePref(bixby, 0, getString(R.string.bixby_ready_browser),
                null, browserVersions(ctx), null);
        addValuePref(bixby, 0, getString(R.string.bixby_ready_automation_api),
                null, sbrowserAutomationApi(ctx), null);

        boolean bridgeOn = prefs.getBoolean(Config.K_BIXBY_BROWSER_BRIDGE, Config.D_BIXBY_BROWSER_BRIDGE);
        addSwitchPref(bixby,
                R.drawable.ic_oui_labs_outline,
                getString(R.string.bixby_bridge_toggle_title),
                getString(R.string.bixby_bridge_toggle_summary),
                bridgeOn,
                true,
                checked -> {
                    prefs.edit().putBoolean(Config.K_BIXBY_BROWSER_BRIDGE, checked).commit();
                    h.onPrefChanged();
                    if (getListView() != null) getListView().postDelayed(this::reloadScreen, 180L);
                });
        addSwitchPref(bixby,
                R.drawable.ic_oui_labs_outline,
                getString(R.string.bixby_bridge_permission_title),
                getString(R.string.bixby_bridge_permission_summary),
                prefs.getBoolean(Config.K_BIXBY_SDEVICE_PERMISSION, Config.D_BIXBY_SDEVICE_PERMISSION),
                bridgeOn,
                checked -> {
                    prefs.edit().putBoolean(Config.K_BIXBY_SDEVICE_PERMISSION, checked).commit();
                    h.onPrefChanged();
                });
        addSwitchPref(bixby,
                R.drawable.ic_oui_labs_outline,
                getString(R.string.bixby_bridge_oneui_title),
                getString(R.string.bixby_bridge_oneui_summary),
                prefs.getBoolean(Config.K_BIXBY_ONEUI_95000, Config.D_BIXBY_ONEUI_95000),
                bridgeOn,
                checked -> {
                    prefs.edit().putBoolean(Config.K_BIXBY_ONEUI_95000, checked).commit();
                    h.onPrefChanged();
                });
        addSwitchPref(bixby,
                R.drawable.ic_oui_labs_outline,
                getString(R.string.bixby_bridge_market_title),
                getString(R.string.bixby_bridge_market_summary),
                prefs.getBoolean(Config.K_BIXBY_S27_MARKET, Config.D_BIXBY_S27_MARKET),
                bridgeOn,
                checked -> {
                    prefs.edit().putBoolean(Config.K_BIXBY_S27_MARKET, checked).commit();
                    h.onPrefChanged();
                });
        addSwitchPref(bixby,
                R.drawable.ic_oui_labs_outline,
                getString(R.string.bixby_bridge_consent_title),
                getString(R.string.bixby_bridge_consent_summary),
                prefs.getBoolean(Config.K_BIXBY_SBROWSER_CONSENT, Config.D_BIXBY_SBROWSER_CONSENT),
                bridgeOn,
                checked -> {
                    if (!checked) {
                        prefs.edit().putBoolean(Config.K_BIXBY_SBROWSER_CONSENT, false).commit();
                        h.onPrefChanged();
                        return;
                    }
                    SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                            .setTitle(getString(R.string.bixby_bridge_consent_warning_title))
                            .setMessage(getString(R.string.bixby_bridge_consent_warning))
                            .setPositiveButton("I understand", (dlg, w) -> {
                                prefs.edit().putBoolean(Config.K_BIXBY_SBROWSER_CONSENT, true).commit();
                                h.onPrefChanged();
                                reloadScreen();
                            })
                            .setNegativeButton("Cancel", (dlg, w) -> reloadScreen()));
                });
        addSwitchPref(bixby,
                R.drawable.ic_oui_labs_outline,
                getString(R.string.bixby_bridge_trigger_title),
                getString(R.string.bixby_bridge_trigger_summary),
                prefs.getBoolean(Config.K_BIXBY_WEB_AUTO_TRIGGER, Config.D_BIXBY_WEB_AUTO_TRIGGER),
                bridgeOn,
                checked -> {
                    prefs.edit().putBoolean(Config.K_BIXBY_WEB_AUTO_TRIGGER, checked).commit();
                    h.onPrefChanged();
                });
        String bixVer = versionOf(ctx, BixbyWebAutomationHooks.TARGET);
        addValuePref(bixby, 0, getString(R.string.bixby_bridge_ready_status),
                BixbyBridgePolicy.describeReadiness(
                        !"not installed".equals(bixVer),
                        "not installed".equals(bixVer) ? null : bixVer,
                        bridgeOn,
                        platformSdevicePresent()),
                bridgeOn ? "On" : "Off", null);

        PreferenceCategory pac = addCategory(screen, getString(R.string.proactive_cat_pac));
        addSwitchPref(pac,
                R.drawable.ic_oui_labs_outline,
                getString(R.string.pac_gemini_toggle_title),
                getString(R.string.pac_gemini_toggle_summary),
                prefs.getBoolean(Config.K_PAC_GEMINI_PROVIDER, Config.D_PAC_GEMINI_PROVIDER),
                true,
                checked -> {
                    prefs.edit().putBoolean(Config.K_PAC_GEMINI_PROVIDER, checked).commit();
                    h.onPrefChanged();
                });
        String pacVer = versionOf(ctx, PacProviderHooks.TARGET);
        boolean pacInstalled = !"not installed".equals(pacVer);
        addValuePref(pac, 0, getString(R.string.pac_ready_version),
                null, pacVer, null);
        addValuePref(pac, 0, getString(R.string.pac_ready_status),
                Config.describePacGeminiReadiness(
                        pacInstalled,
                        pacInstalled ? pacVer : null,
                        readAiVersion(),
                        prefs.getBoolean(Config.K_PAC_GEMINI_PROVIDER, Config.D_PAC_GEMINI_PROVIDER)),
                pacInstalled ? "Installed" : "Missing", null);
        addValuePref(pac, 0, getString(R.string.pac_scope_hint),
                null, "Vector", null);
    }

    static void runProactivePopupSelfTest(BaseSeslPrefsFragment frag, Context ctx, SettingsHost h) {
        final Context appCtx = ctx.getApplicationContext();
        final boolean aiReady = AiRouter.canUseAi(appCtx);
        h.runBackground(() -> {
            List<Suggestion> sample = new ArrayList<>();
            sample.add(new Suggestion("calendar", "Plan appointment", "Coffee with Sam tomorrow at 10:00",
                    "Plan appointment", "calendar", "Coffee with Sam\nTomorrow 10:00",
                    Config.PKG, "popup_test_cal"));
            sample.add(new Suggestion("navigate", "Plan route", "14 Market Street, Leeds",
                    "Plan route", "navigate", "14 Market Street, Leeds",
                    Config.PKG, "popup_test_nav"));
            sample.add(new Suggestion("otp", "Copy 4820", "4820",
                    "Copy 4820", "copy", "4820",
                    Config.PKG, "popup_test_copy"));
            boolean ok = SysUiBridge.pushProactivePopupTest(
                    appCtx,
                    "Sam (Proactive test)",
                    aiReady ? "Live bridge + Gemini AI ready" : "Sample chips (add Gemini key for AI replies)",
                    sample,
                    1200L);
            if (frag.getActivity() != null) {
                frag.getActivity().runOnUiThread(() -> {
                    if (!frag.isAdded()) return;
                    h.showToast(ok
                            ? "Proactive popup sent (System UI bridge ACKed)."
                            : "System UI bridge did not reply. Tick System UI in Vector, enable Proactive Assistance, and restart System UI.");
                    frag.reloadScreen();
                });
            }
        });
    }

    static boolean platformSdevicePresent() {
        try {
            return new java.io.File(BixbyBridgePolicy.PLATFORM_JAR).isFile();
        } catch (Throwable t) {
            return false;
        }
    }

    static void openPersonalContext(BaseSeslPrefsFragment frag, Context ctx) {
        try {
            Intent i = new Intent(BetaSupport.PERSONAL);
            frag.startActivity(i);
        } catch (RuntimeException blocked) {
            if (frag.host() != null) frag.host().showToast(frag.getString(R.string.proactive_open_personal_failed));
        }
    }

    static boolean personalContextResolves(Context ctx) {
        try {
            Intent i = new Intent(BetaSupport.PERSONAL);
            return i.resolveActivity(ctx.getPackageManager()) != null;
        } catch (Throwable t) {
            return false;
        }
    }

    static String readAiVersion() {
        try {
            Class<?> cls = Class.forName("com.samsung.android.feature.SemFloatingFeature");
            Object inst = cls.getMethod("getInstance").invoke(null);
            Object v = cls.getMethod("getString", String.class).invoke(inst, Config.FF_AI_VERSION);
            return v == null ? "unavailable" : String.valueOf(v);
        } catch (Throwable ignored) {}
        try {
            Class<?> cls = Class.forName("com.samsung.android.feature.FloatingFeature");
            Object inst = cls.getMethod("getInstance").invoke(null);
            Object v = cls.getMethod("getString", String.class).invoke(inst, Config.FF_AI_VERSION);
            return v == null ? "unavailable" : String.valueOf(v);
        } catch (Throwable t) {
            return "unavailable";
        }
    }

    static String versionOf(Context ctx, String pkg) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(pkg, 0);
            return pi.versionName == null ? "installed" : pi.versionName;
        } catch (Throwable t) {
            return "not installed";
        }
    }

    static String browserVersions(Context ctx) {
        return versionOf(ctx, Config.BROWSER) + " / beta " + versionOf(ctx, Config.BROWSER_BETA);
    }

    static String sbrowserAutomationApi(Context ctx) {
        String[] pkgs = {Config.BROWSER, Config.BROWSER_BETA};
        for (String pkg : pkgs) {
            try {
                PackageInfo pi = ctx.getPackageManager().getPackageInfo(pkg, PackageManager.GET_SERVICES
                        | PackageManager.GET_META_DATA);
                if (pi.services == null) continue;
                for (ServiceInfo si : pi.services) {
                    if (si == null || si.name == null) continue;
                    if (!si.name.contains("SBrowserAutomationService")) continue;
                    String api = meta(si, SBROWSER_API_VERSION_META_KEY);
                    if (api == null) api = meta(si, "API_VERSION");
                    if (api == null && si.metaData != null) {
                        Object raw = si.metaData.get(SBROWSER_API_VERSION_META_KEY);
                        if (raw == null) raw = si.metaData.get("API_VERSION");
                        if (raw != null) api = String.valueOf(raw);
                    }
                    boolean ok = ProactiveSuggestionExtractor.apiVersionAtLeast(api, 8);
                    return (api == null ? "missing" : api) + (ok ? " (>= 8)" : " (< 8)");
                }
            } catch (Throwable ignored) {}
        }
        return "SBrowserAutomationService not declared";
    }

    private static String meta(ServiceInfo si, String key) {
        try {
            Bundle md = si.metaData;
            if (md == null || !md.containsKey(key)) return null;
            Object v = md.get(key);
            return v == null ? null : String.valueOf(v);
        } catch (Throwable t) {
            return null;
        }
    }

    public static final class AllowlistSubFragment extends BaseSeslPrefsFragment {
        @Override
        protected void buildPreferences(@NonNull PreferenceScreen screen) {
            SettingsHost h = host();
            if (h == null) return;
            SharedPreferences prefs = h.getSpoofPrefs();
            Context ctx = requireContext();
            PreferenceCategory cat = addCategory(screen, getString(R.string.proactive_allowlist_title));
            Preference note = new Preference(ctx);
            note.setSelectable(false);
            note.setTitle(getString(R.string.proactive_allowlist_note));
            screen.addPreference(note);

            Set<String> allow = readAllowlist(prefs);
            List<String[]> rows = new ArrayList<String[]>();
            PackageManager pm = ctx.getPackageManager();
            Set<String> pkgs = new HashSet<String>(allow);
            pkgs.addAll(ProactiveSuggestionExtractor.defaultAllowlist());
            try {
                pkgs.addAll(SuggestionsConfig.seenApps(ctx));
            } catch (Throwable ignored) {}
            for (String pkg : pkgs) {
                if (ProactiveSuggestionExtractor.isHardDenied(pkg)) continue;
                String label = pkg;
                try {
                    CharSequence cs = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
                    if (cs != null && cs.length() > 0) label = cs.toString();
                } catch (Throwable ignored) {}
                rows.add(new String[]{label, pkg});
            }
            Collections.sort(rows, (a, b) -> a[0].compareToIgnoreCase(b[0]));
            for (String[] row : rows) {
                final String pkg = row[1];
                SwitchPreferenceCompat sw = new SwitchPreferenceCompat(ctx);
                sw.setTitle(row[0]);
                sw.setSummary(pkg);
                sw.setPersistent(false);
                sw.setChecked(allow.contains(pkg) && !ProactiveSuggestionExtractor.isHardDenied(pkg));
                sw.setOnPreferenceChangeListener((p, newVal) -> {
                    if (ProactiveSuggestionExtractor.isHardDenied(pkg)) return false;
                    boolean checked = Boolean.TRUE.equals(newVal);
                    Set<String> updated = readAllowlist(prefs);
                    if (checked) updated.add(pkg);
                    else updated.remove(pkg);
                    updated.removeIf(ProactiveSuggestionExtractor::isHardDenied);
                    prefs.edit().putStringSet(Config.K_PROACTIVE_ALLOWLIST, updated).commit();
                    return true;
                });
                cat.addPreference(sw);
            }
        }

        static Set<String> readAllowlist(SharedPreferences prefs) {
            Set<String> stored = prefs.getStringSet(Config.K_PROACTIVE_ALLOWLIST, null);
            Set<String> out = stored == null
                    ? ProactiveSuggestionExtractor.defaultAllowlist()
                    : new HashSet<String>(stored);
            out.removeIf(ProactiveSuggestionExtractor::isHardDenied);
            return out;
        }
    }
}
