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
            case "Setup & verification": return R.string.menu_verification;
            case "Device software": return R.string.ai_device_software;
            case "Target software": return R.string.ai_target_software;
            case "Bixby browser bridge": return R.string.bixby_bridge_toggle_title;
            case "Bixby web automation unlock": return R.string.bixby_web_toggle_title;
            case "Advanced": return R.string.collections_cat_advanced;
            case "Features": return R.string.collections_cat_features;
            case "Provider": return R.string.collections_provider;
            case "Smart Replies": return R.string.dest_smart_replies;
            case "Run advanced check": return R.string.diag_run_advanced;
            case "Unavailable": return R.string.diag_state_unavailable;
            case "OneUi Pro": return R.string.drawer_heading;
            case "Installed": return R.string.gemma_badge_installed;
            case "Setup guide": return R.string.home_cta_setup_guide;
            case "Details": return R.string.home_overlap_details;
            case "Quick access": return R.string.home_quick_access;
            case "Active": return R.string.home_status_active;
            case "Inactive": return R.string.home_status_inactive;
            case "PAC Gemini provider unlock": return R.string.pac_gemini_toggle_title;
            case "Review": return R.string.pending_review;
            case "Available": return R.string.proactive_ready_yes;
            case "Proactive assistance": return R.string.proactive_tile_label;
            case "Off": return R.string.proactive_tile_off;
            case "Proactive Assistance (OneUi Pro)": return R.string.proactive_toggle_title;
            case "Check for updates": return R.string.sesl_menu_check_updates;
            case "System": return R.string.sesl_nav_system;
            case "Tools": return R.string.sesl_nav_tools;
            case "Suggestions": return R.string.sheet_suggestions_title;
            case "December snow": return R.string.snow_title;
            case "Manual AI tools": return R.string.sub_collections_ai;
            case "Private suggestions generated on your phone": return R.string.sub_smart_replies_local;
            case "Module hooks": return R.string.switchbar_module_hooks_on;
            case "About OneUi Pro": return R.string.ui_about_oneui_pro;
            case "Actions": return R.string.ui_actions;
            case "Allowed apps": return R.string.ui_allowed_apps;
            case "Automatic crash reports": return R.string.ui_automatic_crash_reports;
            case "Backup settings (JSON)": return R.string.ui_backup_settings_json;
            case "ChatGPT fallback": return R.string.ui_chatgpt_fallback;
            case "Companion apps": return R.string.ui_companion_apps;
            case "Compatibility notice": return R.string.ui_compatibility_notice;
            case "Crash reports & privacy": return R.string.ui_crash_reports_privacy;
            case "Developer": return R.string.ui_developer;
            case "Device": return R.string.ui_device;
            case "Device compatibility": return R.string.ui_device_compatibility;
            case "Follow @frankonedigital on X": return R.string.ui_follow_frankonedigital_on_x;
            case "FrankOneDigital": return R.string.ui_frankonedigital;
            case "FrankOneDigital.com": return R.string.ui_frankonedigital_com;
            case "Gemini fallback": return R.string.ui_gemini_fallback;
            case "Gemma 4 first · Optional ChatGPT": return R.string.ui_gemma_4_first_optional_chatgpt;
            case "Gemma 4 first · Optional Gemini": return R.string.ui_gemma_4_first_optional_gemini;
            case "Gemma 4 model": return R.string.ui_gemma_4_model;
            case "GitHub Releases": return R.string.ui_github_releases;
            case "Google AI Edge LiteRT-LM and Gemma 4 E2B (Apache 2.0)": return R.string.ui_google_ai_edge_litert_lm_and_gemma;
            case "Haptics": return R.string.ui_haptics;
            case "HD linear-motor haptics": return R.string.ui_hd_linear_motor_haptics;
            case "Local auto-pruned history": return R.string.ui_local_auto_pruned_history;
            case "Manual override (advanced)": return R.string.ui_manual_override_advanced;
            case "Notifications eligible for replies": return R.string.ui_notifications_eligible_for_replies;
            case "On-device AI (LiteRT-LM & Gemma 4)": return R.string.ui_on_device_ai_litert_lm_gemma_4;
            case "On-device LiteRT-LM engine": return R.string.ui_on_device_litert_lm_engine;
            case "One UI 3.1 to 9.5 matrix": return R.string.ui_one_ui_3_1_to_9_5;
            case "Open-source credits": return R.string.ui_open_source_credits;
            case "Play the screen-edge aurora animation once": return R.string.ui_play_the_screen_edge_aurora_animation_once;
            case "Preview edge glow": return R.string.ui_preview_edge_glow;
            case "Privacy & community": return R.string.ui_privacy_community;
            case "Privacy Policy": return R.string.ui_privacy_policy;
            case "Ready": return R.string.ui_ready;
            case "Recent suggestion log": return R.string.ui_recent_suggestion_log;
            case "Reset": return R.string.ui_reset;
            case "Reset to safe defaults": return R.string.ui_reset_to_safe_defaults;
            case "Restore settings (JSON)": return R.string.ui_restore_settings_json;
            case "Rules, gates & quiet hours": return R.string.ui_rules_gates_quiet_hours;
            case "Samsung One UI 9 UI (SESL9)": return R.string.ui_samsung_one_ui_9_ui_sesl9;
            case "Schedule, rate limits & safety gates": return R.string.ui_schedule_rate_limits_safety_gates;
            case "Settings backup & restore": return R.string.ui_settings_backup_restore;
            case "Special thanks": return R.string.ui_special_thanks;
            case "tribalfs/sesl-androidx and sesl-material-components-android": return R.string.ui_tribalfs_sesl_androidx_and_sesl_material_components;
            case "Unlock these controls anyway. Use only if you installed custom ports or companion APKs.": return R.string.ui_unlock_these_controls_anyway_use_only_if;
            case "Verified Galaxy & One UI Matrix": return R.string.ui_verified_galaxy_one_ui_matrix;
            case "Version": return R.string.ui_version;
            default: return 0;
        }
    }
}
