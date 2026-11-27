package info.touret.observabilityagent.remediation.domain.model;

public record SandboxTestResult(
        int testsRun,
        int failures,
        int errors,
        int skipped,
        long executionTimeMs
) {
    public SandboxTestResult {
        if (testsRun < 0 || failures < 0 || errors < 0 || skipped < 0 || executionTimeMs < 0) {
            throw new IllegalArgumentException("Test execution counts and times must be non-negative");
        }
    }

    public boolean isSuccess() {
        return testsRun > 0 && failures == 0 && errors == 0;
    }
}
