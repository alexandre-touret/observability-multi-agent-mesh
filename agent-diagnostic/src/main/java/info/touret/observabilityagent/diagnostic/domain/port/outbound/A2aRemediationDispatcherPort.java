package info.touret.observabilityagent.diagnostic.domain.port.outbound;

import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;

public interface A2aRemediationDispatcherPort {

    void dispatchToRemediation(IncidentTask diagnosedTask);
}
