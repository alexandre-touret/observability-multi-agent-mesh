package info.touret.observabilityagent.diagnostic.domain.port.inbound;

import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;

import java.util.List;

/**
 * Inbound port providing query access to diagnostic tasks.
 */
public interface ListDiagnosticTasksUseCase {

    /**
     * Returns an unmodifiable list of all diagnosed tasks currently in memory.
     *
     * @return unmodifiable list of tasks, never {@code null}
     */
    List<IncidentTask> listTasks();
}
