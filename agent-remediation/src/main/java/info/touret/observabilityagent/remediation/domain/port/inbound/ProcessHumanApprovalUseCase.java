package info.touret.observabilityagent.remediation.domain.port.inbound;

import info.touret.observabilityagent.remediation.domain.model.ApprovalDecision;
import info.touret.observabilityagent.remediation.domain.model.IncidentTask;

/**
 * Inbound port to process human approval decision on an INPUT_REQUIRED task.
 */
public interface ProcessHumanApprovalUseCase {

    /**
     * Evaluates human decision, applies Git merge/discard, and releases Sentinel deduplication lock.
     *
     * @param taskId task identifier
     * @param decision APPROVE or REJECT
     * @param reviewer identity of reviewer
     * @param notes review comments
     * @return updated IncidentTask in COMPLETED or REJECTED status
     */
    IncidentTask processApproval(String taskId, ApprovalDecision decision, String reviewer, String notes);
}
