package info.touret.observabilityagent.remediation.domain.port.inbound;

import info.touret.observabilityagent.remediation.domain.model.IncidentTask;

public interface PrepareRemediationUseCase {

    IncidentTask remediate(IncidentTask task);
}
