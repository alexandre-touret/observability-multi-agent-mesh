package info.touret.observabilityagent.sentinel.domain.port.outbound;

import info.touret.observabilityagent.sentinel.domain.model.IncidentTask;

/**
 * Outbound port for dispatching newly submitted tasks to downstream agents via A2A.
 */
public interface A2aTaskDispatcherPort {

    /**
     * Dispatches an incident task to the target agent.
     *
     * @param task the submitted incident task
     * @return {@code true} if successfully accepted; {@code false} otherwise
     */
    boolean dispatch(IncidentTask task);
}
