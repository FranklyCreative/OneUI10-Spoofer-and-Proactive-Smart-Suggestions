package uk.localresearch.oneuimodule2;

/**
 * Distinct diagnostic evaluation states for compatibility and health checks.
 * Never collapses an unverified check into a confirmed green pass.
 */
enum DiagState {
    PASSED,
    WARNING,
    FAILED,
    UNKNOWN,
    UNSUPPORTED,
    CHECKING
}
