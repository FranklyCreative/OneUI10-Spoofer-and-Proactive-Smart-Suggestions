package uk.localresearch.oneuimodule2;

import android.os.Binder;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

/** Short-lived Shizuku UserService. No arbitrary commands, arguments or cross-user targets. */
public final class AppStopService extends IAppStopService.Stub {
    @Override public String readSetting(String id) {
        PermanentOption option = PermanentOption.setting(id);
        if (option == null || Binder.getCallingUid() / 100000 != 0) return null;
        BugReportCollector.ProcResult result = BugReportCollector.runBoundedLines(
                new String[]{"/system/bin/settings", "--user", "0", "get", option.table, option.key},
                2, 4, true);
        if (result.exitCode != 0 || result.lines.size() != 1) return null;
        String raw = result.lines.get(0).trim();
        return option.accepts(raw) ? raw : null;
    }

    @Override public boolean writeSetting(String id, String expected, String value) {
        PermanentOption option = PermanentOption.setting(id);
        if (option == null || !option.accepts(expected) || !option.accepts(value)
                || !expected.equals(readSetting(id))) return false;
        return BugReportCollector.runBoundedLines(new String[]{"/system/bin/settings", "--user", "0",
                "put", option.table, option.key, value}, 2, 4, true).exitCode == 0;
    }

    @Override public boolean stopApp(String packageName) {
        if (!RestartHelper.isSafePackageToStop(packageName)) return false;
        // Android assigns 100,000 UIDs per user. Derive the profile from the calling app.
        int user = Binder.getCallingUid() / 100000;
        Process process = null;
        try {
            process = new ProcessBuilder("/system/bin/am", "force-stop", "--user",
                    Integer.toString(user), packageName)
                    .redirectErrorStream(true).redirectOutput(new File("/dev/null")).start();
            process.getOutputStream().close();
            return process.waitFor(8, TimeUnit.SECONDS) && process.exitValue() == 0;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (IOException | RuntimeException e) {
            return false;
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
        }
    }

    @Override public void destroy() {
        System.exit(0);
    }
}
