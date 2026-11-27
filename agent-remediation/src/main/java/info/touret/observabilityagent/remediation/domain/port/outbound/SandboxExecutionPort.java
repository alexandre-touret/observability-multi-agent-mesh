package info.touret.observabilityagent.remediation.domain.port.outbound;

import info.touret.observabilityagent.remediation.domain.model.SandboxTestResult;

public interface SandboxExecutionPort {

    SandboxTestResult runTests(String workspacePath);
}
