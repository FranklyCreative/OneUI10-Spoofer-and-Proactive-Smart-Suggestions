package uk.localresearch.oneuimodule2;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Play-flavor zero-root stub (never invokes shell or force-stops external packages). */
final class RestartHelper {
    private RestartHelper() {}

    static final class PrefsSnapshot {
        PrefsSnapshot(boolean enabled, int oneui, int sep, boolean features, boolean getprop,
                      boolean aiVersionOn, int aiVersion, boolean sysuiHeadline,
                      boolean modelOn, String model, String marketName, String device, String product,
                      boolean anyScoped, Map<String, Boolean> presets, boolean objectEraser,
                      boolean aiAssistSuite, boolean healthAssist, boolean nowSuite) {}
    }

    static final class RestartPlan {
        final List<String> packagesToForceStop = Collections.emptyList();
        final boolean needsSystemUiRestart = false;

        boolean hasActions() {
            return false;
        }

        String describeForUser() {
            return "";
        }
    }

    static final class ExecResult {
        final boolean rootAvailable = false;
        final int stoppedCount = 0;
        final boolean systemUiRestarted = false;
        final String message = "Unavailable in standard non-root edition.";
    }

    static RestartPlan computePlan(PrefsSnapshot before, PrefsSnapshot after) {
        return new RestartPlan();
    }

    static RestartPlan planForPackages(Collection<String> pkgs, boolean includeSystemUi) {
        return new RestartPlan();
    }

    static ExecResult executeWithRoot(RestartPlan plan) {
        return new ExecResult();
    }
}
