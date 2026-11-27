package info.touret.observabilityagent.remediation.domain.port.inbound;

import info.touret.observabilityagent.remediation.domain.model.ApprovalDecision;
import info.touret.observabilityagent.remediation.domain.model.IncidentTask;

public interface ProcessHumanApprovalUseCase {

    IncidentTask processApproval(String taskId, ApprovalDecision decision, String reviewer, String notes);
}
