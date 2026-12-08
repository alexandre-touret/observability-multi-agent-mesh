package info.touret.observabilityagent.remediation.domain.port.inbound;

import info.touret.observabilityagent.remediation.domain.model.IncidentTask;

import java.util.List;

/**
 * Inbound port to list remediation tasks with optional status filtering.
 */
public interface ListRemediationTasksUseCase {

    /**
     * Lists tasks filtered by status.
     *
     * @param statusFilter optional status name filter
     * @return unmodifiable list of matching tasks
     */
    List<IncidentTask> listTasks(String statusFilter);
}
