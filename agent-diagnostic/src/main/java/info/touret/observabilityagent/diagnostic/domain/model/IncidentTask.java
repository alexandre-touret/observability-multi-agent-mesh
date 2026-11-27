package info.touret.observabilityagent.diagnostic.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public record IncidentTask(
        TaskId taskId,
        String sourceAgent,
        String targetAgent,
        TaskStatus status,
        Instant createdAt,
        Instant updatedAt,
        TelemetrySnapshot payload,
        Optional<DiagnosticReport> diagnosis
) {
    public IncidentTask {
        Objects.requireNonNull(taskId, "taskId must not be null");
        Objects.requireNonNull(sourceAgent, "sourceAgent must not be null");
        Objects.requireNonNull(targetAgent, "targetAgent must not be null");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        Objects.requireNonNull(payload, "payload must not be null");
        if (diagnosis == null) {
            diagnosis = Optional.empty();
        }
    }

    public IncidentTask withDiagnosis(DiagnosticReport report) {
        return new IncidentTask(
                taskId,
                sourceAgent,
                "agent-remediation",
                new TaskStatus.Working(),
                createdAt,
                Instant.now(),
                payload,
                Optional.ofNullable(report)
        );
    }
}
