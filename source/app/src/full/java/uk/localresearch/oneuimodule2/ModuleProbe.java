package uk.localresearch.oneuimodule2;

/** Read-only snapshot for Setup & downloads. Never execute module scripts or source module.prop. */
final class ModuleProbe {
    static final String NEXT = "zygisksu";
    static final String VECTOR = "zygisk_vector";

    // Only fixed IDs and process names. No paths, commands or arguments from the UI or metadata.
    static final String COMMAND = String.join("\n",
            "probe() {",
            "  d=/data/adb/modules/$1; prop=$d/module.prop",
            "  state=unknown; version=; daemon=unverified",
            "  if [ -f \"$prop\" ] && [ -r \"$prop\" ] && /system/bin/grep -qx \"id=$1\" \"$prop\"; then",
            "    state=installed",
            "    version=$(/system/bin/sed -n 's/^version=//p' \"$prop\" | /system/bin/head -n 1 | /system/bin/head -c 80)",
            "    if [ -f \"$d/remove\" ]; then state=removing",
            "    elif [ -f \"$d/disable\" ]; then state=disabled",
            "    elif [ -f \"$d/update\" ]; then state=updating; fi",
            "  elif [ -f /data/adb/modules_update/$1/module.prop ]; then state=pending;",
            "  elif [ -r /data/adb/modules ] && [ -x /data/adb/modules ] && [ ! -e \"$d\" ]; then state=absent; fi",
            "  if /system/bin/pidof \"$2\" >/dev/null 2>&1; then daemon=seen; fi",
            "  printf 'module|%s|%s|%s|%s\\n' \"$1\" \"$state\" \"$daemon\" \"$version\"",
            "}",
            "probe " + NEXT + " zn-daemon",
            "probe " + VECTOR + " vectord");

    final String summary;
    final boolean detected;

    private ModuleProbe(String summary, boolean detected) {
        this.summary = summary;
        this.detected = detected;
    }

    static ModuleProbe read(String output, String id, String managerVersion) {
        String fallback = managerVersion == null || managerVersion.trim().isEmpty()
                ? "Module status unknown" : "Manager " + managerVersion + " installed · Module status unknown";
        if (output == null) return new ModuleProbe(fallback, false);
        for (String line : output.split("\n")) {
            String[] fields = line.split("\\|", 5);
            if (fields.length != 5 || !"module".equals(fields[0]) || !id.equals(fields[1])) continue;
            boolean running = "seen".equals(fields[3]);
            String version = fields[4].trim();
            String suffix = version.matches("[A-Za-z0-9 ._()+:/-]{1,80}") ? " (" + version + ")" : "";
            String state;
            boolean installed = false;
            switch (fields[2]) {
                case "installed": state = "Installed" + suffix; installed = true; break;
                case "disabled": state = "Disabled" + suffix; break;
                case "removing": state = "Removal pending" + suffix; break;
                case "updating": state = "Update pending" + suffix; break;
                case "pending": state = "Installation pending"; break;
                case "absent":
                    if (!running) return new ModuleProbe("Module not found in standard location", false);
                    // A temporary module can run without a persistent installation.
                case "unknown":
                    return new ModuleProbe(running ? "Daemon running · Version unknown" : fallback, running);
                default: continue;
            }
            if (running) state += " · Daemon running";
            else if (installed) state += " · Runtime unverified";
            return new ModuleProbe(state, installed);
        }
        return new ModuleProbe(fallback, false);
    }
}
