package info.touret.observabilityagent.sentinel.domain.model;

import java.time.Instant;
import java.util.Objects;

/**
 * Domain entity representing an incident task created by Sentinel and dispatched via A2A.
 * <p>This object is immutable and unconditionally thread-safe.</p>
 *
 * @param taskId unique task identifier
 * @param sourceAgent originating agent (agent-sentinel)
 * @param targetAgent recipient agent (agent-diagnostic)
 * @param status current lifecycle status
 * @param createdAt creation timestamp
 * @param updatedAt last update timestamp
 * @param payload telemetry observations
 */
public record IncidentTask(
        TaskId taskId,
        AgentId sourceAgent,
        AgentId targetAgent,
        TaskStatus status,
        Instant createdAt,
        Instant updatedAt,
        TelemetrySnapshot payload
) {
    public IncidentTask {
        Objects.requireNonNull(taskId, "taskId must not be null");
        Objects.requireNonNull(sourceAgent, "sourceAgent must not be null");
        Objects.requireNonNull(targetAgent, "targetAgent must not be null");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        Objects.requireNonNull(payload, "payload must not be null");
    }

    /**
     * Static factory to instantiate a new IncidentTask in SUBMITTED status.
     *
     * @param taskId task identifier
     * @param targetAgent destination agent identifier
     * @param payload captured telemetry
     * @return newly submitted IncidentTask
     */
    public static IncidentTask createSubmitted(TaskId taskId, AgentId targetAgent, TelemetrySnapshot payload) {
        Instant now = Instant.now();
        return new IncidentTask(
                taskId,
                AgentId.SENTINEL,
                targetAgent,
                new TaskStatus.Submitted(),
                now,
                now,
                payload
        );
    }
}
