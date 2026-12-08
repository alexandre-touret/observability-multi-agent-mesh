package info.touret.observabilityagent.diagnostic.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Core domain aggregate representing the state and telemetry of an incident task.
 * <p>This object is immutable and unconditionally thread-safe.</p>
 *
 * @param taskId unique A2A task identifier
 * @param sourceAgent identifier of the agent creating the task
 * @param targetAgent identifier of the target processing agent
 * @param status current lifecycle status of the task
 * @param createdAt creation timestamp
 * @param updatedAt last update timestamp
 * @param payload telemetry observations
 * @param diagnosis optional diagnostic report once RCA is completed
 */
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

    /**
     * Static factory method to instantiate a submitted incident task.
     *
     * @param taskId task identifier
     * @param sourceAgent origin agent identifier
     * @param targetAgent destination agent identifier
     * @param payload telemetry payload
     * @return newly submitted IncidentTask
     */
    public static IncidentTask submitted(TaskId taskId, String sourceAgent, String targetAgent, TelemetrySnapshot payload) {
        Instant now = Instant.now();
        return new IncidentTask(taskId, sourceAgent, targetAgent, new TaskStatus.Submitted(), now, now, payload, Optional.empty());
    }

    /**
     * Functional copy transition to WORKING status with an attached diagnostic report.
     *
     * @param report the diagnostic report to attach
     * @return a new IncidentTask instance transitioned to WORKING status
     * @throws NullPointerException if {@code report} is {@code null}
     */
    public IncidentTask withDiagnosis(DiagnosticReport report) {
        Objects.requireNonNull(report, "report must not be null");
        return new IncidentTask(
                taskId,
                sourceAgent,
                "agent-remediation",
                new TaskStatus.Working(),
                createdAt,
                Instant.now(),
                payload,
                Optional.of(report)
        );
    }

    /**
     * Functional copy transition to FAILED status with an attached error log.
     *
     * @param errorLog explanation of the failure
     * @return a new IncidentTask instance transitioned to FAILED status
     * @throws NullPointerException if {@code errorLog} is {@code null}
     */
    public IncidentTask withFailed(String errorLog) {
        Objects.requireNonNull(errorLog, "errorLog must not be null");
        return new IncidentTask(
                taskId,
                sourceAgent,
                "agent-remediation",
                new TaskStatus.Failed(errorLog),
                createdAt,
                Instant.now(),
                payload,
                Optional.empty()
        );
    }
}
