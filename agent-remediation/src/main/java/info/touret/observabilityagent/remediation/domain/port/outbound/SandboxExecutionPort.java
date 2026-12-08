package info.touret.observabilityagent.remediation.domain.port.outbound;

import info.touret.observabilityagent.remediation.domain.model.SandboxTestResult;

/**
 * Outbound port (SPI) for executing tests in an isolated sandbox container.
 */
public interface SandboxExecutionPort {

    /**
     * Runs test suite in the specified workspace directory.
     *
     * @param workspacePath local path to workspace
     * @return execution test result
     */
    SandboxTestResult runTests(String workspacePath);
}
