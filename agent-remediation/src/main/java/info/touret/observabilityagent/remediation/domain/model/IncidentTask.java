package info.touret.observabilityagent.remediation.domain.model;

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
        String incidentId,
        String service,
        DiagnosticReport diagnosis,
        Optional<CandidateRemediation> remediation,
        Optional<HumanApprovalRequest> humanApproval
) {
    public IncidentTask {
        Objects.requireNonNull(taskId, "taskId must not be null");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        if (remediation == null) {
            remediation = Optional.empty();
        }
        if (humanApproval == null) {
            humanApproval = Optional.empty();
        }
    }

    public IncidentTask withRemediation(CandidateRemediation candidateRemediation) {
        return new IncidentTask(
                taskId,
                sourceAgent,
                targetAgent,
                new TaskStatus.InputRequired(),
                createdAt,
                Instant.now(),
                incidentId,
                service,
                diagnosis,
                Optional.of(candidateRemediation),
                Optional.of(HumanApprovalRequest.required(incidentId))
        );
    }

    public IncidentTask withCompleted(String decision, String decidedBy, String notes) {
        HumanApprovalRequest updatedApproval = new HumanApprovalRequest(
                false,
                java.util.Collections.emptyList(),
                "Approved",
                Optional.ofNullable(decision),
                Optional.ofNullable(decidedBy),
                Optional.of(Instant.now()),
                Optional.ofNullable(notes)
        );
        return new IncidentTask(
                taskId,
                sourceAgent,
                targetAgent,
                new TaskStatus.Completed(),
                createdAt,
                Instant.now(),
                incidentId,
                service,
                diagnosis,
                remediation,
                Optional.of(updatedApproval)
        );
    }

    public IncidentTask withRejected(String reason) {
        return new IncidentTask(
                taskId,
                sourceAgent,
                targetAgent,
                new TaskStatus.Rejected(reason),
                createdAt,
                Instant.now(),
                incidentId,
                service,
                diagnosis,
                remediation,
                Optional.empty()
        );
    }

    public IncidentTask withFailed(String errorLog) {
        return new IncidentTask(
                taskId,
                sourceAgent,
                targetAgent,
                new TaskStatus.Failed(errorLog),
                createdAt,
                Instant.now(),
                incidentId,
                service,
                diagnosis,
                remediation,
                Optional.empty()
        );
    }
}
