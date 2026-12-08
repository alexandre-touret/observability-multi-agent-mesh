package info.touret.observabilityagent.remediation.domain.port.inbound;

import info.touret.observabilityagent.remediation.domain.model.IncidentTask;

import java.util.Optional;

/**
 * Inbound port to query a specific remediation task by ID.
 */
public interface QueryTaskUseCase {

    /**
     * Retrieves task by its string identifier.
     *
     * @param taskId task identifier
     * @return Optional containing task if found
     */
    Optional<IncidentTask> getTask(String taskId);
}
