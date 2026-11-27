package info.touret.observabilityagent.remediation.domain.port.inbound;

import info.touret.observabilityagent.remediation.domain.model.CandidateRemediation;

import java.util.List;

public interface ListRemediationsUseCase {

    record RemediationItem(String taskId, String gitBranch, String diff, int testsRun, int failures, int errors, long executionTimeMs) {}

    List<RemediationItem> listRemediations();
}
