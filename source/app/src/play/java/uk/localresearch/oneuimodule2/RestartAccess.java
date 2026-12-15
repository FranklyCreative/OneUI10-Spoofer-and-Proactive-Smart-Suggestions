package uk.localresearch.oneuimodule2;

/** The Play edition never offers privileged app controls. */
final class RestartAccess {
    private RestartAccess() {}
    static boolean offerChoice(SettingsHost host) { return false; }
    static void configure(SettingsHost host, android.app.Dialog sheet, android.widget.Button apps,
                          android.widget.Button root, boolean mixed, Runnable confirmed) {}
    static RestartHelper.ExecResult stopApps(RestartHelper.RestartPlan plan) {
        return new RestartHelper.ExecResult();
    }
}
