package info.touret.observabilityagent.diagnostic.domain.port.inbound;

import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;

import java.util.Optional;

public interface PerformDiagnosisUseCase {

    IncidentTask diagnose(IncidentTask incomingTask);

    Optional<IncidentTask> getTask(String taskId);
}
