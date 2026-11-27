package info.touret.observabilityagent.diagnostic.domain.model;

import java.util.Objects;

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
}
