package info.touret.observabilityagent.remediation.domain.port.inbound;

import info.touret.observabilityagent.remediation.domain.model.IncidentTask;

/**
 * Inbound port providing patch generation, sandbox execution, and HITL transition.
 */
public interface PrepareRemediationUseCase {

    /**
     * Prepares candidate remediation for the diagnosed incident task.
     *
     * @param task task in WORKING status containing diagnostic report
     * @return task transitioned to INPUT_REQUIRED or FAILED
     */
    IncidentTask remediate(IncidentTask task);
}
