package info.touret.observabilityagent.remediation.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Core domain aggregate representing the state and artifacts of a remediation task.
 * <p>This object is immutable and unconditionally thread-safe.</p>
 *
 * @param taskId unique task identifier
 * @param sourceAgent originating agent
 * @param targetAgent target agent
 * @param status current lifecycle status
 * @param createdAt creation timestamp
 * @param updatedAt last modification timestamp
 * @param incidentId associated incident identifier
 * @param service affected service name
 * @param diagnosis diagnostic report received from agent-diagnostic
 * @param remediation candidate remediation if generated and tested
 * @param humanApproval human approval gate and decision details
 */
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

    /**
     * Transitions task to INPUT_REQUIRED status with candidate remediation attached.
     *
     * @param candidateRemediation verified remediation patch
     * @return updated IncidentTask in INPUT_REQUIRED status
     */
    public IncidentTask withRemediation(CandidateRemediation candidateRemediation) {
        Objects.requireNonNull(candidateRemediation, "candidateRemediation must not be null");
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

    /**
     * Transitions task to COMPLETED status following human approval.
     *
     * @param decision decision string (APPROVE)
     * @param decidedBy reviewer identity
     * @param notes reviewer notes
     * @return updated IncidentTask in COMPLETED status
     */
    public IncidentTask withCompleted(String decision, String decidedBy, String notes) {
        HumanApprovalRequest updatedApproval = new HumanApprovalRequest(
                false,
                List.of(),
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

    /**
     * Transitions task to REJECTED status following human rejection.
     *
     * @param reason rejection reason
     * @param decidedBy reviewer identity
     * @param notes reviewer notes
     * @return updated IncidentTask in REJECTED status
     */
    public IncidentTask withRejected(String reason, String decidedBy, String notes) {
        HumanApprovalRequest updatedApproval = new HumanApprovalRequest(
                false,
                List.of(),
                "Rejected: " + reason,
                Optional.of("REJECT"),
                Optional.ofNullable(decidedBy),
                Optional.of(Instant.now()),
                Optional.ofNullable(notes)
        );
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
                Optional.of(updatedApproval)
        );
    }

    /**
     * Transitions task to FAILED status.
     *
     * @param errorLog explanation of failure
     * @return updated IncidentTask in FAILED status
     */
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
                humanApproval
        );
    }
}
