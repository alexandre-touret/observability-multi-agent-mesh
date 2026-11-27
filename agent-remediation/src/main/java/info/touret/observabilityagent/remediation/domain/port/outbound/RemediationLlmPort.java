package info.touret.observabilityagent.remediation.domain.port.outbound;

import info.touret.observabilityagent.remediation.domain.model.DiagnosticReport;

public interface RemediationLlmPort {

    String generatePatchDiff(DiagnosticReport diagnosis, String sourceCode);
}
