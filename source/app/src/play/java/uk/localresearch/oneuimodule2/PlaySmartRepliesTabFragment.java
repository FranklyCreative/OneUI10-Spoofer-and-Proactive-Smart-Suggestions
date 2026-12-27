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
                    getString(R.string.ui_notification_access),
                    getString(R.string.ui_granted_processes_allowlisted_chat_alerts_strictly_on),
                    null,
                    () -> openListenerWithDisclosure(ctx, true, h));
        } else {
            addBadgeNavigationPref(permCat,
                    R.drawable.ic_oui_notification_outline,
                    getString(R.string.ui_notification_access),
                    getString(R.string.ui_required_for_smart_replies_review_disclosure_to),
                    getString(R.string.diag_state_needs_setup),
                    R.color.oneui_warning, R.color.oneui_warning_container,
                    () -> openListenerWithDisclosure(ctx, false, h));
        }

        if (Build.VERSION.SDK_INT >= 33) {
            if (postAllowed) {
                addNavigationPref(permCat,
                        R.drawable.ic_oui_notice,
                        getString(R.string.ui_suggestion_notifications),
                        getString(R.string.ui_allowed_standalone_quick_reply_cards_can_appear),
                        null,
                        () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));
            } else {
                addBadgeNavigationPref(permCat,
                        R.drawable.ic_oui_notice,
                        getString(R.string.ui_suggestion_notifications),
                        getString(R.string.ui_allow_notifications_so_suggestion_cards_can_appear),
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
                    getString(R.string.ui_gemma_4_model_settings),
                    SmartRepliesUiModel.gemmaCompactSummary(ctx),
                    gemmaInfo.badgeText,
                    R.color.oneui_warning, R.color.oneui_warning_container,
                    () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));
        } else {
            addNavigationPref(aiCat,
                    R.drawable.ic_oui_star_outline,
                    getString(R.string.ui_gemma_4_model_settings),
                    SmartRepliesUiModel.gemmaCompactSummary(ctx),
                    null,
                    () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));
        }

        addNavigationPref(aiCat,
                R.drawable.ic_oui_star_outline,
                getString(R.string.ui_gemini_fallback_gemma_4_first),
                GeminiAuthStore.isFallbackActive(ctx)
                        ? AiRouter.activeRouteSummary(ctx)
                        : getString(R.string.ui_off_by_default_uses_a_gemini_api),
                null,
                () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));

        addNavigationPref(aiCat,
                R.drawable.ic_oui_labs_outline,
                getString(R.string.ui_chatgpt_fallback_gemma_4_first),
                ChatGptAuthStore.isFallbackActive(ctx)
                        ? AiRouter.activeRouteSummary(ctx)
                        : getString(R.string.ui_off_by_default_optional_fallback_if_gemma),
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
                getString(R.string.ui_allowed_messaging_apps),
                appsSummary,
                null,
                () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));

        addNavigationPref(aiCat,
                R.drawable.ic_oui_settings_outline,
                getString(R.string.ui_rules_quiet_hours_rate_limits),
                SmartRepliesUiModel.gatesCompactSummary(sp),
                null,
                () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));

        int logCount = SuggestionLog.size(ctx);
        addNavigationPref(aiCat,
                R.drawable.ic_oui_list,
                getString(R.string.ui_recent_local_suggestion_log),
                logCount + " auto-pruned local card" + (logCount == 1 ? "" : "s"),
                null,
                () -> startActivity(new Intent(ctx, SuggestionsSettingsActivity.class)));

        // Category 3: On-device privacy
        PreferenceCategory privCat = addCategory(screen, "On-device privacy");
        addNavigationPref(privCat,
                R.drawable.ic_oui_security_outline,
                getString(R.string.ui_how_smart_replies_handles_notifications),
                getString(R.string.ui_messages_from_chosen_apps_are_processed_strictly),
                null,
                () -> h.openUrl(Config.URL_PRIVACY_POLICY));
    }

    private void openListenerWithDisclosure(Context ctx, boolean granted, SettingsHost h) {
        FlavorUiBridge.openNotificationAccessWithDisclosure(ctx, granted, () -> {
            try {
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            } catch (Throwable t) {
                h.showToast(getString(R.string.ui_could_not_open_notification_access_settings));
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
