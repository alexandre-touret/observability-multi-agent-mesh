package info.touret.observabilityagent.remediation.domain.model;

import java.util.Objects;

/**
 * Value Object describing the diagnostic report received from agent-diagnostic.
 * <p>This object is immutable and unconditionally thread-safe.</p>
 *
 * @param rootCauseSummary summary of the defect
 * @param affectedFile relative repository path of the affected file
 * @param affectedLine defect line number (> 0)
 * @param failureMechanism technical failure description
 * @param confidenceScore confidence value between 0.0 and 1.0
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

    public static DiagnosticReport of(String rootCauseSummary, String affectedFile, int affectedLine,
                                     String failureMechanism, double confidenceScore) {
        return new DiagnosticReport(rootCauseSummary, affectedFile, affectedLine, failureMechanism, confidenceScore);
    }
}
