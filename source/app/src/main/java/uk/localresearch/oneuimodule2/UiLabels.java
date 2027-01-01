package uk.localresearch.oneuimodule2;

/** Resolves fixed UI labels only. Preference keys, search routes and saved values remain unchanged. */
final class UiLabels {
    private UiLabels() {}

    static String text(android.content.Context context, String original) {
        if (original == null || original.isEmpty()) return original;
        int res = id(original);
        if (res == 0) res = EditionLabels.id(original);
        return res == 0 ? original : context.getString(res);
    }

    static int id(String label) {
        switch (label) {
            case "Backup & Reset": return R.string.menu_backup;
            case "Logs & Diagnostics": return R.string.menu_logs;
            case "Appearance & Haptics": return R.string.menu_appearance;
            case "Updates & Privacy": return R.string.menu_updates;
            case "About & Credits": return R.string.menu_about;
            case "Credits": return R.string.menu_credits;
            case "Updates & about": return R.string.menu_updates_about;
            case "Smart Replies": return R.string.dest_smart_replies;
            case "Unavailable": return R.string.diag_state_unavailable;
            case "OneUi Pro": return R.string.drawer_heading;
            case "Installed": return R.string.gemma_badge_installed;
            case "Active": return R.string.home_status_active;
            case "Off": return R.string.proactive_tile_off;
            case "System": return R.string.sesl_nav_system;
            case "Suggestions": return R.string.sheet_suggestions_title;
            case "Module hooks": return R.string.switchbar_module_hooks_on;
            case "Actions": return R.string.ui_actions;
            case "Allowed apps": return R.string.ui_allowed_apps;
            case "Automatic crash reports": return R.string.ui_automatic_crash_reports;
            case "Backup settings (JSON)": return R.string.ui_backup_settings_json;
            case "ChatGPT fallback": return R.string.ui_chatgpt_fallback;
            case "Compatibility notice": return R.string.ui_compatibility_notice;
            case "Crash reports & privacy": return R.string.ui_crash_reports_privacy;
            case "Gemini fallback": return R.string.ui_gemini_fallback;
            case "Gemma 4 model": return R.string.ui_gemma_4_model;
            case "GitHub Releases": return R.string.ui_github_releases;
            case "Haptics": return R.string.ui_haptics;
            case "Theme": return R.string.ui_theme;
            case "App language": return R.string.app_language;
            case "HD linear-motor haptics": return R.string.ui_feedback;
            case "Test haptics showcase": return R.string.ui_feedback_try;
            case "December snow": return R.string.snow_title;
            case "Tools": return R.string.dest_tools;
            case "Local auto-pruned history": return R.string.ui_local_auto_pruned_history;
            case "Manual override (advanced)": return R.string.ui_manual_override_advanced;
            case "Notifications eligible for replies": return R.string.ui_notifications_eligible_for_replies;
            case "On-device LiteRT-LM engine": return R.string.ui_on_device_litert_lm_engine;
            case "Open-source credits": return R.string.ui_open_source_credits;
            case "Privacy Policy": return R.string.ui_privacy_policy;
            case "Ready": return R.string.ui_ready;
            case "Recent suggestion log": return R.string.ui_recent_suggestion_log;
            case "Reset": return R.string.ui_reset;
            case "Reset to safe defaults": return R.string.ui_reset_to_safe_defaults;
            case "Restore settings (JSON)": return R.string.ui_restore_settings_json;
            case "Rules, gates & quiet hours": return R.string.ui_rules_gates_quiet_hours;
            case "Schedule, rate limits & safety gates": return R.string.ui_schedule_rate_limits_safety_gates;
            case "Settings backup & restore": return R.string.ui_settings_backup_restore;
            case "Special thanks": return R.string.ui_special_thanks;
            case "Unlock these controls anyway. Use only if you installed custom ports or companion APKs.": return R.string.ui_unlock_these_controls_anyway_use_only_if;
            case "Verified Galaxy & One UI Matrix": return R.string.ui_verified_galaxy_one_ui_matrix;
            default: return 0;
        }
    }
}
