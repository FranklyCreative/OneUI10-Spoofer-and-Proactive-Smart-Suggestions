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

import java.util.Set;

/**
 * Dedicated Google Play flavor Smart Replies tab.
 * Shares presentation and state formatting via SmartRepliesUiModel with SuggestionsSettingsActivity.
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
        final boolean listenerGranted = hasListenerAccess(ctx);
        final boolean postAllowed = hasPostNotificationPermission(ctx);

        // Category 1: Permissions & privacy
        PreferenceCategory permCat = addCategory(screen, "Permissions & privacy");

        if (listenerGranted) {
            addNavigationPref(permCat,
                    R.drawable.ic_oui_notification_outline,
                    "Notification access",
                    "Granted \u00b7 Processes allowlisted chat alerts strictly on your phone",
                    null,
                    () -> openListenerWithDisclosure(ctx, true, h));
        } else {
            addBadgeNavigationPref(permCat,
                    R.drawable.ic_oui_notification_outline,
                    "Notification access",
                    "Required for Smart Replies \u00b7 Review disclosure to enable",
                    getString(R.string.diag_state_needs_setup),
                    R.color.oneui_warning, R.color.oneui_warning_container,
                    () -> openListenerWithDisclosure(ctx, false, h));
        }

        if (Build.VERSION.SDK_INT >= 33) {
            if (postAllowed) {
                addNavigationPref(permCat,
                        R.drawable.ic_oui_notice,
                        "Suggestion notifications",
                        "Allowed \u00b7 Standalone quick-reply cards can appear",
                        null,
                        () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));
            } else {
                addBadgeNavigationPref(permCat,
                        R.drawable.ic_oui_notice,
                        "Suggestion notifications",
                        "Allow notifications so suggestion cards can appear",
                        getString(R.string.diag_state_needs_setup),
                        R.color.oneui_warning, R.color.oneui_warning_container,
                        () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));
            }
        }

        // Category 2: On-device intelligence & filtering
        PreferenceCategory aiCat = addCategory(screen, "On-device AI engine");

        SmartRepliesUiModel.GemmaCardInfo gemmaInfo = SmartRepliesUiModel.inspectGemma(ctx);
        if (gemmaInfo.badgeState == DiagState.WARNING) {
            addBadgeNavigationPref(aiCat,
                    R.drawable.ic_oui_star_outline,
                    "Gemma 4 model & settings",
                    SmartRepliesUiModel.gemmaCompactSummary(ctx),
                    gemmaInfo.badgeText,
                    R.color.oneui_warning, R.color.oneui_warning_container,
                    () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));
        } else {
            addNavigationPref(aiCat,
                    R.drawable.ic_oui_star_outline,
                    "Gemma 4 model & settings",
                    SmartRepliesUiModel.gemmaCompactSummary(ctx),
                    null,
                    () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));
        }

        addNavigationPref(aiCat,
                R.drawable.ic_oui_star_outline,
                "Gemini fallback (Gemma 4 first)",
                GeminiAuthStore.isFallbackActive(ctx)
                        ? AiRouter.activeRouteSummary(ctx)
                        : "Off by default \u00b7 Uses a Gemini API key you type on this phone",
                null,
                () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));

        addNavigationPref(aiCat,
                R.drawable.ic_oui_labs_outline,
                "ChatGPT fallback (Gemma 4 first)",
                ChatGptAuthStore.isFallbackActive(ctx)
                        ? AiRouter.activeRouteSummary(ctx)
                        : "Off by default \u00b7 Optional fallback if Gemma 4 cannot run",
                null,
                () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));

        Set<String> allowed = SuggestionsConfig.allowlist(ctx);
        Set<String> seen = SuggestionsConfig.seenApps(ctx);
        seen.addAll(allowed);
        String appsSummary = seen.isEmpty()
                ? "No chat apps discovered yet \u00b7 Opt in per app after granting access"
                : (allowed.size() + " allowed \u00b7 " + seen.size() + " discovered");
        addNavigationPref(aiCat,
                R.drawable.ic_oui_apps_outline,
                "Allowed messaging apps",
                appsSummary,
                null,
                () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));

        addNavigationPref(aiCat,
                R.drawable.ic_oui_settings_outline,
                "Rules, quiet hours & rate limits",
                SmartRepliesUiModel.gatesCompactSummary(sp),
                null,
                () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));

        int logCount = SuggestionLog.size(ctx);
        addNavigationPref(aiCat,
                R.drawable.ic_oui_list,
                "Recent local suggestion log",
                logCount + " auto-pruned local card" + (logCount == 1 ? "" : "s"),
                null,
                () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));

        // Category 3: On-device privacy
        PreferenceCategory privCat = addCategory(screen, "On-device privacy");
        addNavigationPref(privCat,
                R.drawable.ic_oui_security_outline,
                "How Smart Replies handles notifications",
                "Messages from chosen apps are processed strictly locally using rules or an optional local Gemma 4 model. Notification text never leaves your phone.",
                null,
                () -> h.openUrl(Config.URL_PRIVACY_POLICY));
    }

    private void openListenerWithDisclosure(Context ctx, boolean granted, SettingsHost h) {
        FlavorUiBridge.openNotificationAccessWithDisclosure(ctx, granted, () -> {
            try {
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            } catch (Throwable t) {
                h.showToast("Could not open Notification Access settings.");
            }
        });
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
