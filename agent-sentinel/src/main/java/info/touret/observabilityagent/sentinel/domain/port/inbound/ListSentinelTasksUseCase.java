package info.touret.observabilityagent.sentinel.domain.port.inbound;

import info.touret.observabilityagent.sentinel.domain.model.IncidentTask;

import java.util.List;

public interface ListSentinelTasksUseCase {

    List<IncidentTask> listTasks();
}
