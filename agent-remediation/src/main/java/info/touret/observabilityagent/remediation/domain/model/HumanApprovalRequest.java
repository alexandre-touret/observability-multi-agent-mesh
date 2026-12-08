package info.touret.observabilityagent.remediation.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Value Object representing a Human-in-the-Loop approval gate and audit history.
 * <p>This object is immutable and unconditionally thread-safe.</p>
 *
 * @param required whether human validation is currently blocking the task
 * @param actionsAllowed list of allowed actions (e.g. APPROVE, REJECT)
 * @param promptMessage message displayed to the human reviewer
 * @param decision final decision if recorded
 * @param decidedBy reviewer identity
 * @param decidedAt decision timestamp
 * @param reviewerNotes optional notes from the reviewer
 */
public record HumanApprovalRequest(
        boolean required,
        List<String> actionsAllowed,
        String promptMessage,
        Optional<String> decision,
        Optional<String> decidedBy,
        Optional<Instant> decidedAt,
        Optional<String> reviewerNotes
) {
    public HumanApprovalRequest {
        actionsAllowed = actionsAllowed != null ? List.copyOf(actionsAllowed) : List.of();
        promptMessage = promptMessage != null ? promptMessage : "";
        if (decision == null) decision = Optional.empty();
        if (decidedBy == null) decidedBy = Optional.empty();
        if (decidedAt == null) decidedAt = Optional.empty();
        if (reviewerNotes == null) reviewerNotes = Optional.empty();
    }

    /**
     * Creates a standard pending approval request for a given incident.
     *
     * @param incidentId identifier of the incident
     * @return a pending HumanApprovalRequest
     */
    public static HumanApprovalRequest required(String incidentId) {
        return new HumanApprovalRequest(
                true,
                List.of("APPROVE", "REJECT"),
                "Review the patch for " + incidentId + ". Do you approve deployment?",
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty()
        );
    }
}
