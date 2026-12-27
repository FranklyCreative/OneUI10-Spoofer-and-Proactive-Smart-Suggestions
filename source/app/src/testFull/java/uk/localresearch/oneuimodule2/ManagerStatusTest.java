package uk.localresearch.oneuimodule2;

import org.junit.Test;
import static org.junit.Assert.*;
import uk.localresearch.oneuimodule2.FullToolsSubFragments.DownloadOverview;

public final class ManagerStatusTest {
    @Test public void shizukuCountsInDownloadsButCannotSatisfyHookSetup() {
        for (boolean rootManager : new boolean[]{false, true}) {
            DownloadOverview tools = new DownloadOverview(rootManager, false, true, false, false);
            assertTrue(tools.hasHookOrShizuku);
            assertEquals(rootManager ? 2 : 1, tools.installedCount);
            assertFalse(tools.managersInstalled());
            assertTrue(tools.managerSummary().contains("Shizuku"));
        }
    }

    @Test public void installedManagersDoNotProveActivationOrRootAccess() {
        DownloadOverview tools = new DownloadOverview(true, true, false, false, false);
        assertTrue(tools.managersInstalled());
        assertTrue(tools.managerSummary().contains("installed"));
        assertTrue(tools.managerSummary().contains("activation separately"));
        assertTrue(FlavorUiBridge.scopeSummary(false, false, true, 4).contains("Include this app"));
    }

    @Test public void selfHookAndMatchingAppsNeverConfirmAnotherAppsScope() {
        assertTrue(FlavorUiBridge.scopeSummary(true, false, true, 3).contains("settings sharing"));
        assertTrue(FlavorUiBridge.scopeSummary(true, true, false, 3).contains("Turn on Module hooks"));
        assertEquals("Active in this app. Review scope for 3 installed apps.",
                FlavorUiBridge.scopeSummary(true, true, true, 3));
        assertEquals("Active in this app. Review scope for 1 installed app.",
                FlavorUiBridge.scopeSummary(true, true, true, 1));
    }
}
