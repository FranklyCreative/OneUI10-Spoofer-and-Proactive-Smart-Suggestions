package uk.localresearch.oneuimodule2;

import android.os.Binder;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

/** Short-lived Shizuku UserService. No arbitrary commands, arguments or cross-user targets. */
public final class AppStopService extends IAppStopService.Stub {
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
