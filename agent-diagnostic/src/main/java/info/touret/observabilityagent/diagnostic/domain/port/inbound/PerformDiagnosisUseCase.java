package info.touret.observabilityagent.diagnostic.domain.port.inbound;

import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;
import info.touret.observabilityagent.diagnostic.domain.model.TaskId;

import java.util.Optional;

/**
 * Inbound port providing Root Cause Analysis orchestration for incoming A2A incident tasks.
 */
public interface PerformDiagnosisUseCase {

    /**
     * Executes root cause analysis on the provided incident task and dispatches the result to remediation.
     *
     * @param incomingTask the A2A task containing telemetry to diagnose
     * @return the diagnosed task transitioned to WORKING or FAILED status
     * @throws NullPointerException if {@code incomingTask} is {@code null}
     */
    IncidentTask diagnose(IncidentTask incomingTask);

    /**
     * Retrieves an incident task by its string identifier.
     *
     * @param taskId the task identifier string
     * @return an {@link Optional} containing the task if found, or {@link Optional#empty()}
     */
    Optional<IncidentTask> getTask(String taskId);

    /**
     * Retrieves an incident task by its strongly-typed {@link TaskId}.
     *
     * @param taskId the strongly-typed task identifier
     * @return an {@link Optional} containing the task if found, or {@link Optional#empty()}
     */
    default Optional<IncidentTask> getTask(TaskId taskId) {
        return taskId != null ? getTask(taskId.toString()) : Optional.empty();
    }
}
