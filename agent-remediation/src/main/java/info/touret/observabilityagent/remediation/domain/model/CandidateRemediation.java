package info.touret.observabilityagent.remediation.domain.model;

import java.util.Objects;

/**
 * Value Object encapsulating a verified candidate source patch.
 * <p>This object is immutable and unconditionally thread-safe.</p>
 *
 * @param gitBranch dedicated fix branch name
 * @param unifiedDiff unified git diff of the patch
 * @param testResult verified sandbox test execution result
 */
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

    public static CandidateRemediation of(String gitBranch, String unifiedDiff, SandboxTestResult testResult) {
        return new CandidateRemediation(gitBranch, unifiedDiff, testResult);
    }
}
