package uk.localresearch.oneuimodule2;

/** The entire allowlist. Neither Binder nor saved preferences can supply a key or command. */
enum PermanentOption {
    SPLIT("global", "open_in_split_screen_view", "Swipe for split screen", "Use two fingers to start split screen."),
    POPUP("global", "open_in_pop_up_view", "Swipe for pop-up view", "Swipe diagonally from a top corner."),
    MENU("global", "multi_window_menu_in_full_screen", "Multi window menu", "Show the menu in full-screen apps."),
    RESIZE("global", "enable_non_resizable_multi_window", "Multi window for all apps", "Some apps may display incorrectly."),
    WALLPAPER("system", "aod_show_lockscreen_wallpaper", "Always On Display wallpaper", "Requires a compatible display and wallpaper."),
    VIBRATE("secure", "status_bar_show_vibrate_icon", "Vibrate icon", "Show the status bar icon in vibrate mode."),
    ONE_HAND("system", "any_screen_enabled", "One-handed mode", "Shrink the display for easier reach."),
    CONTROL("system", "multi_control_enabled", "Multi Control", "Requires another compatible Galaxy device and Samsung account setup."),
    HEADLINE(null, Config.PROP_SYSUI_HEADLINE, "Samsung Headline", "Status bar pill. The separate Vector switch can override this value."),
    BIXBY(null, Config.PROP_BLOCK_BIXBY_EFFECT, "Bixby automation effects", "Experimental. Clears the block flag when on. Requires Headline and a supported routine."),
    WFD(null, Config.PROP_WFD_ENABLE, "Wireless display flag", "Experimental. Does not enable every Smart View feature.");

    final String table, key, title, detail;

    PermanentOption(String table, String key, String title, String detail) {
        this.table = table;
        this.key = key;
        this.title = title;
        this.detail = detail;
    }

    boolean needsRoot() { return table == null; }

    String encode(boolean on) {
        if (this == BIXBY) return Boolean.toString(!on);
        if (this == HEADLINE) return Boolean.toString(on);
        return on ? "1" : "0";
    }

    boolean accepts(String value) {
        return "1".equals(value) || "0".equals(value)
                || (needsRoot() && ("".equals(value) || "true".equals(value) || "false".equals(value)));
    }

    boolean enabled(String value) {
        if (!accepts(value) || value.isEmpty()) return false;
        boolean set = "1".equals(value) || "true".equals(value);
        return this == BIXBY ? !set : set;
    }

    String describe(String value) {
        if (!accepts(value)) return "Unavailable";
        if (value.isEmpty()) return "System default";
        return enabled(value) ? "On" : "Off";
    }

    static PermanentOption setting(String id) {
        for (PermanentOption option : values()) {
            if (!option.needsRoot() && option.name().equals(id)) return option;
        }
        return null;
    }

    interface Access {
        String read();
        boolean write(String value);
    }

    interface Backup {
        String original();
        boolean save(String value);
    }

    enum Result {
        VERIFIED("Saved and verified."),
        STALE("The setting changed or could not be read. Refresh and try again."),
        BACKUP_FAILED("Could not save the original value. Nothing changed."),
        UNVERIFIED("Could not verify the change. Refresh before retrying. The original value is saved."),
        UNAVAILABLE("Access unavailable. Check permissions and try again.");

        final String message;
        Result(String message) { this.message = message; }
    }

    // Empty means the default property value. Never create an absent Android setting.
    Result apply(Access access, Backup backup, String expected, String target) {
        if (!accepts(expected) || !accepts(target) || !expected.equals(access.read())) return Result.STALE;
        String original = backup.original();
        if (original != null && !accepts(original)) return Result.BACKUP_FAILED;
        if (!expected.equals(target)) {
            if (original == null && !backup.save(expected)) return Result.BACKUP_FAILED;
            if (!access.write(target) || !target.equals(access.read())) return Result.UNVERIFIED;
        }
        if (target.equals(original)) backup.save(null);
        return Result.VERIFIED;
    }
}
