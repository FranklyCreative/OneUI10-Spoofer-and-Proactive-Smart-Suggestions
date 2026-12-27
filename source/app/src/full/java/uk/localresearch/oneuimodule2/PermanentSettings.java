package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.RemoteException;
import android.provider.Settings;

import java.util.EnumMap;

/** Blocking operations run on the settings worker. Backups stay private to the Full edition. */
final class PermanentSettings {
    private PermanentSettings() {}

    static SharedPreferences originals(Context context) {
        return context.getSharedPreferences("original_one_ui_values", Context.MODE_PRIVATE);
    }

    static EnumMap<PermanentOption, String> scan(Context context, boolean elevatedRead) {
        EnumMap<PermanentOption, String> values = new EnumMap<>(PermanentOption.class);
        for (PermanentOption option : PermanentOption.values()) {
            if (option.needsRoot()) {
                values.put(option, readProperty(option, elevatedRead).value);
                continue;
            }
            try {
                String raw;
                switch (option.table) {
                    case "global": raw = Settings.Global.getString(context.getContentResolver(), option.key); break;
                    case "secure": raw = Settings.Secure.getString(context.getContentResolver(), option.key); break;
                    default: raw = Settings.System.getString(context.getContentResolver(), option.key);
                }
                if (option.accepts(raw)) values.put(option, raw);
            } catch (SecurityException hidden) {
                // Some firmware only exposes these values to shell.
            }
        }
        if (RestartAccess.state() == RestartAccess.State.READY) {
            RestartAccess.withService(service -> {
                for (PermanentOption option : PermanentOption.values()) {
                    if (option.needsRoot()) continue;
                    try {
                        values.put(option, service.readSetting(option.name()));
                    } catch (RemoteException | RuntimeException disconnected) {
                        break;
                    }
                }
                return true;
            }, false);
        }
        return values;
    }

    static boolean headlineSaved() {
        return PermanentOption.HEADLINE.enabled(readHeadline(false).value);
    }

    // The Superuser request on the S26 Ultra stays open for 30 seconds. Give the
    // manager time to return its decision before closing the calling process.
    static long propertyTimeoutSeconds(PermanentOption option, boolean elevated) {
        return elevated && option == PermanentOption.HEADLINE ? 45L : 12L;
    }

    static final class PropertyRead {
        final String value;
        final boolean timedOut;

        PropertyRead(PermanentOption option, BugReportCollector.ProcResult result) {
            timedOut = result.exitCode == -2;
            String raw = result.exitCode == 0 && result.lines.size() == 1
                    ? result.lines.get(0).trim() : null;
            value = option.accepts(raw) ? raw : null;
        }
    }

    /** A single-property probe. No Shizuku, app scope, or module state is needed. */
    static PropertyRead readHeadline(boolean withSuperuser) {
        return readProperty(PermanentOption.HEADLINE, withSuperuser);
    }

    private static PropertyRead readProperty(PermanentOption option, boolean elevated) {
        if (!option.needsRoot()) throw new IllegalArgumentException("Expected a property");
        String[] args = elevated ? new String[]{"su", "-c", "/system/bin/getprop " + option.key}
                : new String[]{"/system/bin/getprop", option.key};
        // A root manager can print diagnostics to stderr. Only trust one value from stdout.
        return new PropertyRead(option, BugReportCollector.runBoundedLines(
                args, 2, propertyTimeoutSeconds(option, elevated), option != PermanentOption.HEADLINE));
    }

    static PermanentOption.Result change(Context context, PermanentOption option, String before, String target) {
        SharedPreferences prefs = originals(context);
        PermanentOption.Backup backup = new PermanentOption.Backup() {
            public String original() { return prefs.getString(option.name(), null); }
            public boolean save(String value) { return prefs.edit().putString(option.name(), value).commit(); }
        };
        if (option.needsRoot()) {
            return option.apply(new PermanentOption.Access() {
                public String read() { return readProperty(option, true).value; }
                public boolean write(String value) {
                    if (!option.accepts(value)) return false;
                    // Both operands come from the fixed property list and its binary value set.
                    String command = "/system/bin/setprop " + option.key + " '" + value + "'";
                    return BugReportCollector.runBoundedLines(
                            new String[]{"su", "-c", command}, 2, propertyTimeoutSeconds(option, true), true).exitCode == 0;
                }
            }, backup, before, target);
        }
        return RestartAccess.withService(service -> option.apply(new PermanentOption.Access() {
            public String read() {
                try { return service.readSetting(option.name()); }
                catch (RemoteException | RuntimeException e) { return null; }
            }
            public boolean write(String value) {
                if (RestartAccess.state() != RestartAccess.State.READY) return false;
                try { return service.writeSetting(option.name(), before, value); }
                catch (RemoteException | RuntimeException e) { return false; }
            }
        }, backup, before, target), PermanentOption.Result.UNAVAILABLE);
    }
}
