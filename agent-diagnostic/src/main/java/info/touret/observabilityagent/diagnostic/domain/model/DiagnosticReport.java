package info.touret.observabilityagent.diagnostic.domain.model;

import java.util.Objects;

/**
 * Immutable Value Object encapsulating the root cause analysis produced by the diagnostic LLM.
 * <p>This object is immutable and unconditionally thread-safe.</p>
 *
 * @param rootCauseSummary concise synthesis of the root cause
 * @param affectedFile relative repository path to the affected source code file
 * @param affectedLine 1-based source code line number where the defect is located
 * @param failureMechanism technical explanation of how the failure manifested
 * @param confidenceScore confidence value between 0.0 and 1.0 inclusive
 */
public record DiagnosticReport(
        String rootCauseSummary,
        String affectedFile,
        int affectedLine,
        String failureMechanism,
        double confidenceScore
) {
    public DiagnosticReport {
        Objects.requireNonNull(rootCauseSummary, "rootCauseSummary must not be null");
        Objects.requireNonNull(affectedFile, "affectedFile must not be null");
        if (affectedLine <= 0) {
            throw new IllegalArgumentException("affectedLine must be greater than 0");
        }
        Objects.requireNonNull(failureMechanism, "failureMechanism must not be null");
        if (confidenceScore < 0.0 || confidenceScore > 1.0) {
            throw new IllegalArgumentException("confidenceScore must be between 0.0 and 1.0");
        }
    }

    /**
     * Static factory method to instantiate a validated DiagnosticReport.
     *
     * @param rootCauseSummary summary of the defect
     * @param affectedFile path to the defect file
     * @param affectedLine line number of the defect (> 0)
     * @param failureMechanism mechanism of failure
     * @param confidenceScore confidence score between 0.0 and 1.0
     * @return a newly created DiagnosticReport
     */
    public static DiagnosticReport of(String rootCauseSummary, String affectedFile, int affectedLine,
                                     String failureMechanism, double confidenceScore) {
        return new DiagnosticReport(rootCauseSummary, affectedFile, affectedLine, failureMechanism, confidenceScore);
    }
}
