package uk.localresearch.oneuimodule2;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure-Java 3-gate diagnostic evaluator for AI Select & Ask Bixby.
 * Strictly separates verified checks (PASSED) from unverified onboarding (UNKNOWN)
 * and recoverable issues (WARNING) so unverified states are never displayed as confirmed green.
 */
final class AskBixbyDiagnostics {
    enum OnboardingState {
        UNVERIFIED,
        VERIFIED,
        INCOMPLETE,
        CHECK_FAILED
    }

    private AskBixbyDiagnostics() {}

    static final class GateResult {
        final DiagState state;
        final String title;
        final String summary;
        @Nullable final String badge;
        final List<String[]> detailRows;

        GateResult(DiagState state, String title, String summary,
                   @Nullable String badge, List<String[]> detailRows) {
            this.state = state;
            this.title = title;
            this.summary = summary;
            this.badge = badge;
            this.detailRows = Collections.unmodifiableList(new ArrayList<>(detailRows));
        }

        String formatTechnicalDetails() {
            StringBuilder sb = new StringBuilder();
            sb.append(title).append("\n");
            sb.append("Status: ").append(state.name()).append("\n\n");
            for (String[] row : detailRows) {
                if (row != null && row.length >= 2) {
                    sb.append(row[0]).append(": ").append(row[1]).append("\n");
                }
            }
            return sb.toString().trim();
        }
    }

    static final class Report {
        final List<GateResult> gates;
        final int passedCount;

        Report(List<GateResult> gates, int passedCount) {
            this.gates = Collections.unmodifiableList(new ArrayList<>(gates));
            this.passedCount = passedCount;
        }

        String headerSummary() {
            return passedCount + " of " + gates.size() + " checks passed";
        }
    }

    static Report evaluate(int sdkInt,
                           int realAiInt,
                           boolean xmlPatchedOrMounted,
                           String xmlStatusLabel,
                           @Nullable String captureVer,
                           @Nullable String bixbyVer,
                           String bixbyInstallTier,
                           boolean bixbyPrivileged,
                           boolean launchProviderPresent,
                           boolean settingsProviderPresent,
                           boolean signatureMatch,
                           @Nullable String sepCategory,
                           @Nullable Boolean onboardingVerified) {
        OnboardingState state = onboardingVerified == null
                ? OnboardingState.UNVERIFIED
                : (onboardingVerified ? OnboardingState.VERIFIED : OnboardingState.INCOMPLETE);
        return evaluateState(sdkInt, realAiInt, xmlPatchedOrMounted, xmlStatusLabel, captureVer, bixbyVer,
                bixbyInstallTier, bixbyPrivileged, launchProviderPresent, settingsProviderPresent,
                signatureMatch, sepCategory, state);
    }

    static Report evaluateState(int sdkInt,
                           int realAiInt,
                           boolean xmlPatchedOrMounted,
                           String xmlStatusLabel,
                           @Nullable String captureVer,
                           @Nullable String bixbyVer,
                           String bixbyInstallTier,
                           boolean bixbyPrivileged,
                           boolean launchProviderPresent,
                           boolean settingsProviderPresent,
                           boolean signatureMatch,
                           @Nullable String sepCategory,
                           @NonNull OnboardingState onboardingState) {
        OnboardingState state = onboardingState != null ? onboardingState : OnboardingState.UNVERIFIED;
        List<GateResult> gates = new ArrayList<>(3);

        // Gate 1: Galaxy AI configuration
        boolean gate1Ok = realAiInt >= 20271 || xmlPatchedOrMounted;
        List<String[]> g1Rows = new ArrayList<>();
        g1Rows.add(new String[]{"AI version (ROM)", realAiInt > 0 ? String.valueOf(realAiInt) : "Unset"});
        g1Rows.add(new String[]{"Required minimum", "20271"});
        g1Rows.add(new String[]{"Floating feature XML", xmlStatusLabel != null ? xmlStatusLabel : "Unknown"});
        gates.add(new GateResult(
                gate1Ok ? DiagState.PASSED : DiagState.WARNING,
                "Galaxy AI configuration",
                gate1Ok ? "Requirements met" : "Apply Live Galaxy AI XML Patcher",
                gate1Ok ? null : "Needs setup",
                g1Rows));

        // Gate 2: Required Samsung apps
        boolean sdkOk = sdkInt >= 35;
        boolean capOk = captureVer != null && CompatChecker.compareDottedVersion(captureVer, CompatChecker.MIN_SMARTCAPTURE_VER) >= 0;
        boolean bixOk = bixbyVer != null && CompatChecker.compareDottedVersion(bixbyVer, CompatChecker.MIN_BIXBY_VER) >= 0;
        boolean providersOk = launchProviderPresent && settingsProviderPresent && signatureMatch;
        DiagState g2State;
        String g2Summary;
        String g2Badge;
        if (!sdkOk) {
            g2State = DiagState.UNSUPPORTED;
            g2Summary = "Requires Android 15 or newer";
            g2Badge = "Unavailable";
        } else if (capOk && bixOk && providersOk && bixbyPrivileged) {
            g2State = DiagState.PASSED;
            g2Summary = "Capture and Bixby detected";
            g2Badge = null;
        } else if (!capOk || !bixOk) {
            g2State = DiagState.FAILED;
            g2Summary = !capOk ? "Update Samsung Capture to 6.3.50+" : "Update Bixby to 5.0.10.86+";
            g2Badge = "Failed";
        } else {
            g2State = DiagState.WARNING;
            g2Summary = !signatureMatch ? "Signature mismatch between Capture and Bixby"
                    : (!bixbyPrivileged ? "Bixby installed outside system partition"
                    : "Bixby provider check incomplete");
            g2Badge = "Needs setup";
        }
        List<String[]> g2Rows = new ArrayList<>();
        g2Rows.add(new String[]{"Samsung Capture", captureVer != null ? captureVer : "Not installed"});
        g2Rows.add(new String[]{"Bixby Agent", bixbyVer != null ? bixbyVer : "Not installed"});
        g2Rows.add(new String[]{"Installation", bixbyInstallTier != null ? bixbyInstallTier : "Unknown"});
        g2Rows.add(new String[]{"Launch provider", launchProviderPresent ? "Available" : "Missing"});
        g2Rows.add(new String[]{"Settings provider", settingsProviderPresent ? "Available" : "Missing"});
        g2Rows.add(new String[]{"Signature", signatureMatch ? "Matches" : "Mismatch"});
        gates.add(new GateResult(g2State, "Required Samsung apps", g2Summary, g2Badge, g2Rows));

        // Gate 3: Bixby setup (NEVER shows green PASSED until onboarding is genuinely verified)
        String sep = (sepCategory != null && !sepCategory.trim().isEmpty()) ? sepCategory.trim() : "Unset";
        boolean sepLite = CompatChecker.isSepLiteCategory(sep);
        DiagState g3State;
        String g3Summary;
        String g3Badge;
        String onboardingText;
        if (sepLite) {
            g3State = DiagState.WARNING;
            g3Summary = "Enable sep_basic boost in Live XML Patcher";
            g3Badge = "Needs setup";
            if (state == OnboardingState.VERIFIED) onboardingText = "Completed";
            else if (state == OnboardingState.INCOMPLETE) onboardingText = "Not completed";
            else if (state == OnboardingState.CHECK_FAILED) onboardingText = "Check failed";
            else onboardingText = "Not checked";
        } else if (state == OnboardingState.VERIFIED) {
            g3State = DiagState.PASSED;
            g3Summary = "Onboarding verified";
            g3Badge = null;
            onboardingText = "Completed (verified)";
        } else if (state == OnboardingState.INCOMPLETE) {
            g3State = DiagState.WARNING;
            g3Summary = "Complete Bixby onboarding once";
            g3Badge = "Needs setup";
            onboardingText = "Not completed";
        } else if (state == OnboardingState.CHECK_FAILED) {
            g3State = DiagState.FAILED;
            g3Summary = "Advanced check could not read Bixby setup";
            g3Badge = "Check failed";
            onboardingText = "Check failed (run advanced check again)";
        } else {
            g3State = DiagState.UNKNOWN;
            g3Summary = "Onboarding not verified";
            g3Badge = "Not verified";
            onboardingText = "Not checked (run advanced check)";
        }
        List<String[]> g3Rows = new ArrayList<>();
        g3Rows.add(new String[]{"SEP category", sep});
        g3Rows.add(new String[]{"Bixby onboarding", onboardingText});
        g3Rows.add(new String[]{"Requirement", "bixby_provision_completed = true"});
        gates.add(new GateResult(g3State, "Bixby setup", g3Summary, g3Badge, g3Rows));

        int passed = 0;
        for (GateResult g : gates) {
            if (g.state == DiagState.PASSED) passed++;
        }
        return new Report(gates, passed);
    }

    // This is a dated observation, never a permanent claim about Bixby setup.
    static final long MAX_AGE_MS = 24L * 60 * 60 * 1000;

    static Boolean lastObservation(String installation, String recordedInstallation,
                                   long checkedAt, long now, Boolean result) {
        if (installation == null || installation.isEmpty() || !installation.equals(recordedInstallation)
                || checkedAt <= 0 || checkedAt > now || now - checkedAt >= MAX_AGE_MS) return null;
        return result;
    }

    @NonNull
    static OnboardingState lastObservationState(String installation, String recordedInstallation,
                                                long checkedAt, long now,
                                                @Nullable String status, @Nullable Boolean legacyResult) {
        if (installation == null || installation.isEmpty() || !installation.equals(recordedInstallation)
                || checkedAt <= 0 || checkedAt > now || now - checkedAt >= MAX_AGE_MS) {
            return OnboardingState.UNVERIFIED;
        }
        if ("verified".equals(status)) return OnboardingState.VERIFIED;
        if ("incomplete".equals(status)) return OnboardingState.INCOMPLETE;
        if ("failed".equals(status)) return OnboardingState.CHECK_FAILED;
        if (status == null && legacyResult != null) {
            return legacyResult ? OnboardingState.VERIFIED : OnboardingState.INCOMPLETE;
        }
        return OnboardingState.UNVERIFIED;
    }

    private static final String PROBE_LABEL = "Live bixby_provision_completed (su): ";
    private static final java.util.regex.Pattern VALUE = java.util.regex.Pattern.compile(
            "(?:^|[\\s,])bixby_provision_completed\\s*[:=]\\s*(true|false|1|0)(?=$|[\\s,])",
            java.util.regex.Pattern.CASE_INSENSITIVE);

    /** Only the provider response counts. Crash logs can contain historical results. */
    @Nullable
    static Boolean parseOnboardingFromProbe(@Nullable String output) {
        if (output == null) return null;
        if (output.startsWith("[Ask Bixby Live Root Probes (su)]")) {
            int start = output.indexOf("\n" + PROBE_LABEL);
            int logs = output.indexOf("\n[Opt-in Root");
            if (start < 0 || (logs >= 0 && start >= logs)) return null;
            start += PROBE_LABEL.length() + 1;
            int end = output.indexOf('\n', start);
            output = output.substring(start, end < 0 ? output.length() : end);
        } else if (!output.trim().startsWith("bixby_provision_completed")) {
            return null;
        }
        java.util.regex.Matcher match = VALUE.matcher(output);
        if (!match.find()) return null;
        String value = match.group(1);
        if (match.find()) return null;
        return "1".equals(value) || "true".equalsIgnoreCase(value);
    }
}
