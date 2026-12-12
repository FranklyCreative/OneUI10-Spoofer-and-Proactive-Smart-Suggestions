package uk.localresearch.oneuimodule2;

import android.Manifest;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import java.io.File;
import java.util.Set;

/**
 * Dedicated Google Play flavor Smart Replies tab.
 * Presents on-device Gemma 4 + Rules Proactive Smart Replies with a Google Play compliant
 * prominent in-app NotificationListenerService disclosure before opening Notification Access.
 * Contains zero System UI hooks, zero root controls, and zero external APK downloads.
 */
public final class PlaySmartRepliesTabFragment extends BaseSeslPrefsFragment {

    @Override
    protected boolean isTopLevelTab() {
        return true;
    }

    @Override
    protected void buildPreferences(@NonNull PreferenceScreen screen) {
        final SettingsHost h = host();
        if (h == null) return;
        final Context ctx = requireContext();
        final SharedPreferences sp = SuggestionsConfig.prefs(ctx);
        final boolean enabled = sp.getBoolean(SuggestionsConfig.K_ENABLED, SuggestionsConfig.D_ENABLED);
        final boolean listenerGranted = hasListenerAccess(ctx);
        final boolean postAllowed = hasPostNotificationPermission(ctx);

        // Category 1: Permissions & Disclosure
        PreferenceCategory permCat = addCategory(screen, "Permissions & Privacy");

        addActionPref(permCat,
                R.drawable.ic_oui_notification_outline,
                "Notification access",
                listenerGranted
                        ? "Granted \u00b7 Processes allowlisted chat alerts strictly on-device"
                        : "Required for Smart Replies \u00b7 Tap to review disclosure & enable",
                listenerGranted ? R.color.oneui_success : R.color.oneui_warning,
                () -> FlavorUiBridge.openNotificationAccessWithDisclosure(ctx, listenerGranted, () -> {
                    try {
                        startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
                    } catch (Throwable t) {
                        h.showToast("Could not open Notification Access settings.");
                    }
                }));

        if (Build.VERSION.SDK_INT >= 33) {
            addActionPref(permCat,
                    R.drawable.ic_oui_notice,
                    "Suggestion notifications",
                    postAllowed
                            ? "Allowed \u00b7 Standalone quick-reply cards can appear"
                            : "Tap to configure in Proactive Smart Replies settings",
                    postAllowed ? R.color.oneui_success : R.color.oneui_warning,
                    () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));
        }

        // Category 2: On-Device Gemma 4 & Rules Engine
        PreferenceCategory aiCat = addCategory(screen, "On-Device AI Engine");

        File model = GemmaRuntime.pickModel(ctx);
        String backend = SuggestionsPrefsFragment.backendShortLabel(SuggestionsConfig.gemmaBackend(ctx));
        String modelSummary;
        Integer modelColor;
        if (GemmaRuntime.isCircuitOpen()) {
            long mins = Math.max(1L, (GemmaRuntime.circuitCooldownSec() + 59L) / 60L);
            modelSummary = "Safety pause active (" + mins + " min left) \u00b7 Using instant rules";
            modelColor = R.color.oneui_warning;
        } else if (model != null) {
            modelSummary = model.getName() + " (" + GemmaRuntime.formatSize(model.length()) + ") \u00b7 " + backend;
            modelColor = R.color.oneui_primary;
        } else {
            modelSummary = "No Gemma 4 model imported yet \u00b7 Instant rules engine ready \u00b7 " + backend;
            modelColor = null;
        }
        addActionPref(aiCat,
                R.drawable.ic_oui_star_outline,
                "Gemma 4 model & full settings",
                modelSummary,
                modelColor,
                () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));

        Set<String> allowed = SuggestionsConfig.allowlist(ctx);
        Set<String> seen = SuggestionsConfig.seenApps(ctx);
        seen.addAll(allowed);
        String appsSummary = seen.isEmpty()
                ? "No chat apps discovered yet \u00b7 Opt-in per app after granting access"
                : (allowed.size() + " allowed \u00b7 " + seen.size() + " discovered");
        addActionPref(aiCat,
                R.drawable.ic_oui_apps_outline,
                "Allowed messaging apps",
                appsSummary,
                null,
                () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));

        boolean quietOn = sp.getBoolean(SuggestionsConfig.K_QUIET, SuggestionsConfig.D_QUIET);
        int maxHr = sp.getInt(SuggestionsConfig.K_MAX_PER_HOUR, SuggestionsConfig.D_MAX_PER_HOUR);
        int debSec = sp.getInt(SuggestionsConfig.K_DEBOUNCE_SEC, SuggestionsConfig.D_DEBOUNCE_SEC);
        String quietPart = quietOn
                ? ("Quiet " + SuggestionsConfig.formatMinutes(sp.getInt(SuggestionsConfig.K_QUIET_START, SuggestionsConfig.D_QUIET_START))
                + "-" + SuggestionsConfig.formatMinutes(sp.getInt(SuggestionsConfig.K_QUIET_END, SuggestionsConfig.D_QUIET_END)))
                : "Quiet hours off";
        addActionPref(aiCat,
                R.drawable.ic_oui_settings_outline,
                "Rules, quiet hours & rate limits",
                quietPart + " \u00b7 Max " + maxHr + "/hr \u00b7 " + debSec + "s debounce",
                null,
                () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));

        int logCount = SuggestionLog.size(ctx);
        addActionPref(aiCat,
                R.drawable.ic_oui_list,
                "Recent local suggestion log",
                logCount + " auto-pruned local card" + (logCount == 1 ? "" : "s")
                        + (enabled ? " \u00b7 Master switch ON" : " \u00b7 Master switch OFF"),
                null,
                () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));

        // Category 3: On-Device Privacy Guarantee
        PreferenceCategory privCat = addCategory(screen, "100% On-Device Privacy");
        addActionPref(privCat,
                R.drawable.ic_oui_security_outline,
                "How Proactive Smart Replies handles notifications",
                "Incoming messages from your chosen apps are processed strictly locally on this device using deterministic rules or an optional local Gemma 4 model. Notification text is never uploaded, logged to crash reports, or shared.",
                null,
                () -> h.openUrl(Config.URL_PRIVACY_POLICY));
    }

    static boolean hasListenerAccess(Context ctx) {
        if (ctx == null) return false;
        try {
            ComponentName cn = new ComponentName(ctx, SuggestionsListenerService.class);
            if (Build.VERSION.SDK_INT >= 27) {
                NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) return nm.isNotificationListenerAccessGranted(cn);
            }
            String flat = Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners");
            return flat != null && (flat.contains(cn.flattenToString()) || flat.contains(ctx.getPackageName()));
        } catch (Throwable ignored) {
            return false;
        }
    }

    static boolean hasPostNotificationPermission(Context ctx) {
        if (ctx == null || Build.VERSION.SDK_INT < 33) return true;
        return ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }
}
