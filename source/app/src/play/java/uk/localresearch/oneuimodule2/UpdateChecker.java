package uk.localresearch.oneuimodule2;

/** Play-flavor stub: app updates are delivered strictly through Google Play. */
final class UpdateChecker {
    private UpdateChecker() {}
    static CheckResult fetchChanges() { return fetchLatestRelease(); }

    static final class ReleaseInfo {
        final String tagName = "";
        final String name = "";
        final String htmlUrl = "";
        final String apkDownloadUrl = null;
        final String testApkDownloadUrl = null;
        final String notes = "";
    }

    static final class CheckResult {
        final ReleaseInfo info;
        final String error;

        CheckResult(ReleaseInfo info, String error) {
            this.info = info;
            this.error = error;
        }
    }

    static boolean isNewer(String currentVersion, String latestTag) {
        return false;
    }

    static CheckResult fetchLatestRelease() {
        return new CheckResult(null, "Updates are delivered through Google Play.");
    }
}
