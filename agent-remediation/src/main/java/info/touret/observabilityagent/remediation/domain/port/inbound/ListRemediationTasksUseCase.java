package info.touret.observabilityagent.remediation.domain.port.inbound;

import info.touret.observabilityagent.remediation.domain.model.IncidentTask;

import java.util.List;

public interface ListRemediationTasksUseCase {

    List<IncidentTask> listTasks(String statusFilter);
}
