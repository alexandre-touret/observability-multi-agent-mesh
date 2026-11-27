package info.touret.observabilityagent.remediation.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public record HumanApprovalRequest(
        boolean required,
        List<String> actionsAllowed,
        String promptMessage,
        Optional<String> decision,
        Optional<String> decidedBy,
        Optional<Instant> decidedAt,
        Optional<String> reviewerNotes
) {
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
