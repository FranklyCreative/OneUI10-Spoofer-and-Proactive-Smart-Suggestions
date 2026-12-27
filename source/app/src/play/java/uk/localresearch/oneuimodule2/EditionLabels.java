package uk.localresearch.oneuimodule2;

/** Resolves fixed UI labels only. Preference keys, search routes and saved values remain unchanged. */
final class EditionLabels {
    private EditionLabels() {}

    static int id(String label) {
        switch (label) {
            case "About": return R.string.ui_about;
            case "App logs": return R.string.ui_app_logs;
            case "Appearance & haptics": return R.string.ui_appearance_haptics;
            case "Compatibility & diagnostics": return R.string.ui_compatibility_diagnostics;
            case "Device diagnostics report": return R.string.ui_device_diagnostics_report_2;
            case "Device status": return R.string.ui_device_status;
            case "Galaxy S, Z, and A-series One UI 3.1 to 9.5 overview": return R.string.ui_galaxy_s_z_and_a_series_one;
            case "Galaxy S, Z, and A-series support from One UI 3.1 to 9.5": return R.string.ui_galaxy_s_z_and_a_series_support;
            case "Google Play edition": return R.string.ui_google_play_edition;
            case "Guides and projects": return R.string.ui_guides_and_projects;
            case "How OneUi Pro keeps notifications and diagnostics private": return R.string.ui_how_oneui_pro_keeps_notifications_and_diagnostics;
            case "On-device AI engine": return R.string.ui_on_device_ai_engine;
            case "On-device privacy": return R.string.ui_on_device_privacy;
            case "Permissions & privacy": return R.string.ui_permissions_privacy;
            case "Privacy-sanitised read-only device and companion report": return R.string.ui_privacy_sanitised_read_only_device_and_companion;
            case "Release news and One UI guides": return R.string.ui_release_news_and_one_ui_guides;
            case "Running locally on this device": return R.string.ui_running_locally_on_this_device;
            case "Sanitised app logs": return R.string.ui_sanitised_app_logs;
            case "Screen-edge aurora glow": return R.string.ui_screen_edge_aurora_glow;
            case "Structured local app-sandbox logs (sanitised)": return R.string.ui_structured_local_app_sandbox_logs_sanitised;
            case "Subtle bezel pulse on launch and major actions": return R.string.ui_subtle_bezel_pulse_on_launch_and_major;
            case "Zero ads, zero tracking, on-device notification processing": return R.string.ui_zero_ads_zero_tracking_on_device_notification;
            default: return 0;
        }
    }
}
