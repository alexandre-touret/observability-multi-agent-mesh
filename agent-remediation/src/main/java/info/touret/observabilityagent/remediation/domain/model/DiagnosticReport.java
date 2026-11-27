package info.touret.observabilityagent.remediation.domain.model;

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
    }
}
