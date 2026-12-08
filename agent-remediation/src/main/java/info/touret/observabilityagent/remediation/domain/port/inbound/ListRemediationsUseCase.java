package info.touret.observabilityagent.remediation.domain.port.inbound;

import java.util.List;

/**
 * Inbound port to list candidate remediations.
 */
public interface ListRemediationsUseCase {

    record RemediationItem(String taskId, String gitBranch, String diff, int testsRun, int failures, int errors, long executionTimeMs) {}

    /**
     * Lists all remediation items currently available.
     *
     * @return list of remediation items
     */
    List<RemediationItem> listRemediations();
}
