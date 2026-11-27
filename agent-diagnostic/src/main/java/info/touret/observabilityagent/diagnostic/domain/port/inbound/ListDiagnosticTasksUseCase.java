package info.touret.observabilityagent.diagnostic.domain.port.inbound;

import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;

import java.util.List;

public interface ListDiagnosticTasksUseCase {

    List<IncidentTask> listTasks();
}
