package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.util.Map;

/** Samsung owns the live menu, audio, eligibility and consent. Only read saved selections here. */
public abstract class SamsungFeaturePages extends BaseSeslPrefsFragment {
    static final String PHONE = "com.samsung.android.app.telephonyui";
    static final String DIALER = "com.samsung.android.dialer";
    static final String PDI = FeatureReadiness.PDI;
    static final String RECORDER = FeatureReadiness.RECORDER;
    static final String CORE = "com.samsung.android.visual.cloudcore";
    static final String C2PA = "visual.intent.action.BIND_C2PA_SERVICE";

    /** Only translate static labels for search. Switches, app lists and diagnostics stay out. */
    static Map<String, String> aliases(Context ctx) {
        return Map.of(FeatureSearch.CALL_MENU, words(ctx, R.string.sg_panel, R.string.sg_phone,
                        R.string.sg_translate, R.string.sg_record, R.string.sg_scan, R.string.sg_caller,
                        R.string.sg_greeting, R.string.sg_voicemail),
                FeatureSearch.GALAXY_TOOLS, words(ctx, R.string.sg_data, R.string.sg_credentials,
                        R.string.sg_voice, R.string.sg_bixby, R.string.sg_alarm, R.string.sg_hearing,
                        R.string.sg_weather, R.string.sg_torch, R.string.sg_health));
    }

    private static String words(Context ctx, int... labels) {
        StringBuilder result = new StringBuilder();
        for (int label : labels) result.append(ctx.getString(label)).append(' ');
        return result.toString();
    }

    static void link(BaseSeslPrefsFragment parent, PreferenceCategory group, boolean calls) {
        Context ctx = parent.requireContext();
        String name = ctx.getString(calls ? R.string.sg_calls : R.string.sg_labs);
        String detail = ctx.getString(calls ? R.string.sg_calls_hint : R.string.sg_labs_hint);
        Preference row = parent.addNavigationPref(group, calls ? R.drawable.ic_oui_call : R.drawable.ic_oui_labs_outline,
                name, detail, null, () -> {
                    SettingsHost host = parent.host();
                    if (host != null) host.navigateToSubPage(calls ? new Calls() : new Labs(), name, "");
                });
        icon(row, calls ? DIALER : BetaSupport.LABS);
    }

    private static void icon(Preference row, String pkg) {
        PackageManager pm = row.getContext().getPackageManager();
        try {
            ApplicationInfo app = pm.getApplicationInfo(pkg, 0);
            if (app.icon != 0) row.setIcon(pm.getApplicationIcon(app));
        } catch (PackageManager.NameNotFoundException | RuntimeException missing) {
            // Keep the bundled One UI symbol.
        }
    }

    static boolean allowed(Context ctx, Intent route) {
        if (route == null || route.getPackage() == null) return false;
        if (route.getComponent() != null && !route.getPackage().equals(route.getComponent().getPackageName())) return false;
        return BetaFeaturesFragment.canOpen(ctx, route);
    }

    final void route(PreferenceCategory group, int res, int title, String detail, Intent target, String iconPackage) {
        boolean ready = allowed(requireContext(), target);
        Preference row = ready ? addNavigationPref(group, res, getString(title), detail, null, () -> {
            if (allowed(requireContext(), target)) {
                try { startActivity(target); return; }
                catch (RuntimeException changed) { /* The target may have just changed. */ }
            }
            if (host() != null) host().showToast(getString(R.string.sg_unavailable));
            reloadScreen();
        }) : addActionPref(group, res, getString(title), getString(R.string.sg_unavailable), null, null);
        icon(row, iconPackage);
    }

    final void companion(PreferenceCategory group) {
        SettingsHost h = host();
        Intent launch = h == null ? null : h.safeLaunchIntent(BetaSupport.LABS);
        if (launch != null) launch = new Intent(launch).setPackage(BetaSupport.LABS);
        route(group, R.drawable.ic_oui_labs_outline, R.string.tour_openlabs, h == null ? null : h.pkgVersion(BetaSupport.LABS),
                launch, BetaSupport.LABS);
    }

    final void option(PreferenceCategory cat, Map<String, ?> snapshot, int name, String key) {
        int text;
        switch (SamsungStatus.selection(snapshot, key)) {
            case SELECTED: text = R.string.sg_selected; break;
            case UNSELECTED: text = R.string.sg_unselected; break;
            case DISABLED: text = R.string.sg_off; break;
            default: text = 0;
        }
        addActionPref(cat, getString(name), text == 0 ? null : getString(text), null, null);
    }

    final PreferenceCategory companionOptions(PreferenceScreen screen, Map<String, ?> flags) {
        boolean visible = host() != null && host().safeLaunchIntent(BetaSupport.LABS) != null;
        if (!visible && flags.isEmpty()) return null;
        return addCategory(screen, flags.isEmpty() ? getString(R.string.sg_in_labs) : "Galaxy Labs");
    }

    public static final class Calls extends SamsungFeaturePages {
        private String read(boolean global, String key) {
            try {
                return global ? Settings.Global.getString(requireContext().getContentResolver(), key)
                        : Settings.System.getString(requireContext().getContentResolver(), key);
            } catch (RuntimeException restricted) { return null; }
        }

        private void status(PreferenceCategory cat, int title, int label, String value, String packages) {
            int list;
            switch (SamsungStatus.whatsApp(packages)) {
                case INCLUDED: list = R.string.sg_included; break;
                case EXCLUDED: list = R.string.sg_excluded; break;
                default: list = R.string.sg_unknown;
            }
            String state = "1".equals(value) ? getString(R.string.sg_yes)
                    : "0".equals(value) ? getString(R.string.sg_no) : getString(R.string.sg_unknown);
            addActionPref(cat, getString(title), getString(label, state) + "\n" + getString(R.string.sg_whatsapp, getString(list)),
                    null, null);
        }

        @Override protected void buildPreferences(@NonNull PreferenceScreen screen) {
            PreferenceCategory phone = addCategory(screen, getString(R.string.sg_panel));
            route(phone, R.drawable.ic_oui_call, R.string.sg_phone, getString(R.string.sg_phone_hint),
                    new Intent("com.samsung.android.app.telephonyui.action.OPEN_CALL_SETTINGS").setPackage(PHONE), DIALER);
            PreferenceCategory saved = addCategory(screen, getString(R.string.sg_saved));
            status(saved, R.string.sg_translate, R.string.sg_switch, read(true, "translate_during_calls"),
                    read(true, "translate_during_allow_apps"));
            status(saved, R.string.sg_record, R.string.sg_override, read(true, "call_recording_support"),
                    read(false, "record_calls_in_other_apps_allow_apps"));
            status(saved, R.string.sg_scan, R.string.sg_switch, read(false, "voice_phishing_detection"),
                    read(false, "scam_detection_allow_apps"));
            addActionPref(saved, R.drawable.ic_oui_info_outline, getString(R.string.sg_limits),
                    getString(R.string.sg_eligibility), null, null);
            Map<String, ?> flags = GalaxyLabsOverlapHelper.readGalaxyLabsPrefsSafe();
            PreferenceCategory options = companionOptions(screen, flags);
            if (options == null) return;
            companion(options);
            option(options, flags, R.string.sg_caller, "phone.caller");
            option(options, flags, R.string.sg_greeting, "phone.greetings");
            option(options, flags, R.string.sg_voicemail, "phone.voicemail");
        }
    }

    public static final class Labs extends SamsungFeaturePages {
        static Intent dataRoute() {
            return new Intent().setClassName(PDI, "com.samsung.android.moneta.app.settings.datatouse.DataToUseActivity")
                    .setPackage(PDI);
        }

        static Intent fallbackRoute() {
            return new Intent("com.samsung.android.settings.action.INTELLIGENCE_SERVICE_SETTINGS").setPackage("com.android.settings");
        }

        static boolean enabled(PackageManager pm, String pkg) {
            try { return pm.getApplicationInfo(pkg, 0).enabled; }
            catch (PackageManager.NameNotFoundException missing) { return false; }
        }

        static SamsungStatus.Access check(PackageManager pm, String target) {
            try {
                boolean installed = enabled(pm, target);
                boolean core = enabled(pm, CORE);
                ServiceInfo service = null;
                if (core && installed) {
                    ResolveInfo result = pm.resolveService(new Intent(C2PA).setPackage(CORE), 0);
                    if (result != null) service = result.serviceInfo;
                }
                boolean found = service != null && CORE.equals(service.packageName) && service.enabled && service.exported;
                boolean grant = found && service.permission != null && !service.permission.isEmpty()
                        && pm.checkPermission(service.permission, target) == PackageManager.PERMISSION_GRANTED;
                if (found && (service.permission == null || service.permission.isEmpty())) return SamsungStatus.Access.UNKNOWN;
                return SamsungStatus.credentials(installed, core, found, grant);
            } catch (RuntimeException hidden) { return SamsungStatus.Access.UNKNOWN; }
        }

        private void credentials(PreferenceCategory group, int title, String target, Map<String, ?> flags) {
            int msg;
            switch (check(requireContext().getPackageManager(), target)) {
                case MISSING_APP: msg = R.string.sg_unavailable; break;
                case MISSING_CORE: msg = R.string.sg_core; break;
                case MISSING_SERVICE: msg = R.string.sg_service; break;
                case NO_GRANT: msg = R.string.sg_permission; break;
                case GRANTED: msg = R.string.sg_granted; break;
                default: msg = R.string.sg_unknown;
            }
            String detail = getString(msg);
            if (msg == R.string.sg_granted) {
                String key = RECORDER.equals(target) ? "voicerecorder.credentials" : "camera.credentials";
                switch (SamsungStatus.selection(flags, key)) {
                    case SELECTED: detail += "\n" + getString(R.string.sg_selected); break;
                    case UNSELECTED: detail += "\n" + getString(R.string.sg_unselected); break;
                    default: break;
                }
            }
            if (RECORDER.equals(target) && msg == R.string.sg_granted) {
                Intent consent = new Intent().setClassName(RECORDER, RECORDER + ".activity.ContentCredentialsActivity")
                        .setPackage(RECORDER);
                if (allowed(requireContext(), consent)) {
                    route(group, R.drawable.ic_oui_info_outline, title, detail, consent, target);
                    return;
                }
            }
            Preference row = addActionPref(group, R.drawable.ic_oui_info_outline, getString(title), detail, null, null);
            icon(row, target);
        }

        @Override protected void buildPreferences(@NonNull PreferenceScreen screen) {
            PreferenceCategory shortcuts = addCategory(screen, null);
            Intent data = dataRoute();
            boolean direct = allowed(requireContext(), data);
            route(shortcuts, R.drawable.ic_oui_settings_outline, direct ? R.string.sg_data : R.string.sg_ai,
                    direct ? null : getString(R.string.sg_data_hint), direct ? data : fallbackRoute(),
                    direct ? PDI : "com.android.settings");
            link(this, shortcuts, true);
            companion(shortcuts);
            PreferenceCategory content = addCategory(screen, getString(R.string.sg_credentials));
            Map<String, ?> flags = GalaxyLabsOverlapHelper.readGalaxyLabsPrefsSafe();
            credentials(content, R.string.sg_camera, BetaSupport.CAMERA, flags);
            credentials(content, R.string.sg_voice, RECORDER, flags);
            PreferenceCategory recent = companionOptions(screen, flags);
            if (recent == null) return;
            option(recent, flags, R.string.sg_bixby, "browser.webagent");
            option(recent, flags, R.string.sg_hearing, "hearingcare.screens");
            option(recent, flags, R.string.sg_alarm, "clock.poweron");
            option(recent, flags, R.string.sg_weather, "weather.destination");
            option(recent, flags, R.string.sg_torch, "assistant.flashlight");
            option(recent, flags, R.string.sg_health, "health.perimenopause");
        }
    }
}
