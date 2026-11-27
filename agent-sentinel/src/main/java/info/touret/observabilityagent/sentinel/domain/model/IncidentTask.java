package info.touret.observabilityagent.sentinel.domain.model;

import java.time.Instant;
import java.util.Objects;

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
