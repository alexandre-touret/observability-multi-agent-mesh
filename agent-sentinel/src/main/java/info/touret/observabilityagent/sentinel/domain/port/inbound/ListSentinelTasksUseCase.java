package info.touret.observabilityagent.sentinel.domain.port.inbound;

import info.touret.observabilityagent.sentinel.domain.model.IncidentTask;

import java.util.List;

/**
 * Inbound port to list all incident tasks submitted by Sentinel.
 */
public interface ListSentinelTasksUseCase {

    /**
     * Returns an unmodifiable list of tasks submitted by Sentinel.
     *
     * @return unmodifiable task list, never {@code null}
     */
    List<IncidentTask> listTasks();
}
