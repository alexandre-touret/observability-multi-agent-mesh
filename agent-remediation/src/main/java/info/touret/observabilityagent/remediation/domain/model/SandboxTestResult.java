package info.touret.observabilityagent.remediation.domain.model;

/**
 * Value Object capturing test execution results inside the ephemeral sandbox container.
 * <p>This object is immutable and unconditionally thread-safe.</p>
 *
 * @param testsRun number of tests executed
 * @param failures number of test assertion failures
 * @param errors number of test execution errors
 * @param skipped number of skipped tests
 * @param executionTimeMs duration of test execution in milliseconds
 */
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

    /**
     * Static factory creating a successful test result with 0 failures and 0 errors.
     *
     * @param testsRun count of tests executed (> 0)
     * @param executionTimeMs duration in milliseconds
     * @return a successful SandboxTestResult
     */
    public static SandboxTestResult passed(int testsRun, long executionTimeMs) {
        return new SandboxTestResult(testsRun, 0, 0, 0, executionTimeMs);
    }

    /**
     * Static factory creating a failed test result.
     *
     * @param testsRun count of tests executed
     * @param failures failure count
     * @param errors error count
     * @param executionTimeMs duration in milliseconds
     * @return a failed SandboxTestResult
     */
    public static SandboxTestResult failed(int testsRun, int failures, int errors, long executionTimeMs) {
        return new SandboxTestResult(testsRun, failures, errors, 0, executionTimeMs);
    }

    /**
     * Predicate evaluating if the sandbox execution passed without defects.
     *
     * @return {@code true} if at least one test ran and both failures and errors are 0; {@code false} otherwise
     */
    public boolean isSuccess() {
        return testsRun > 0 && failures == 0 && errors == 0;
    }
}
