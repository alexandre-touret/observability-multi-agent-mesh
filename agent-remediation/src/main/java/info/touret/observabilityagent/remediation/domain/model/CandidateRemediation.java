package info.touret.observabilityagent.remediation.domain.model;

import java.util.Objects;

public record CandidateRemediation(
        String gitBranch,
        String unifiedDiff,
        SandboxTestResult testResult
) {
    public CandidateRemediation {
        Objects.requireNonNull(gitBranch, "gitBranch must not be null");
        Objects.requireNonNull(unifiedDiff, "unifiedDiff must not be null");
        Objects.requireNonNull(testResult, "testResult must not be null");
    }
}
