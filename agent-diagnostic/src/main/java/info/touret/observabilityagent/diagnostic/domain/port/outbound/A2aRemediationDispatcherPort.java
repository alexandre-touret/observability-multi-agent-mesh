package info.touret.observabilityagent.diagnostic.domain.port.outbound;

import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;

/**
 * Outbound port (SPI) for dispatching diagnosed tasks to the remediation agent.
 */
public interface A2aRemediationDispatcherPort {

    /**
     * Dispatches an A2A task containing a diagnostic report to the downstream remediation agent.
     *
     * @param diagnosedTask task enriched with diagnostic report
     * @throws NullPointerException if {@code diagnosedTask} is {@code null}
     */
    void dispatchToRemediation(IncidentTask diagnosedTask);
}
