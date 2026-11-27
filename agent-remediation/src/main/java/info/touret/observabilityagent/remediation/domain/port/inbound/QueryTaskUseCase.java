package info.touret.observabilityagent.remediation.domain.port.inbound;

import info.touret.observabilityagent.remediation.domain.model.IncidentTask;

import java.util.Optional;

public interface QueryTaskUseCase {

    Optional<IncidentTask> getTask(String taskId);
}
