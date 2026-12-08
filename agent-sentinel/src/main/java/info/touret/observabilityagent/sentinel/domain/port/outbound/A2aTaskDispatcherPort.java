package info.touret.observabilityagent.sentinel.domain.port.outbound;

import info.touret.observabilityagent.sentinel.domain.model.IncidentTask;

public interface A2aTaskDispatcherPort {

    boolean dispatch(IncidentTask task);
}
