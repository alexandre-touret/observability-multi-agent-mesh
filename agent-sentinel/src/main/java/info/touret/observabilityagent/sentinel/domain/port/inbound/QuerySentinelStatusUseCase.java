package info.touret.observabilityagent.sentinel.domain.port.inbound;

import info.touret.observabilityagent.sentinel.domain.model.TaskId;

import java.util.Optional;

public interface QuerySentinelStatusUseCase {

    record SentinelStatus(boolean activeIncident, Optional<TaskId> activeTaskId) {}

    SentinelStatus getStatus();

    void releaseLock(TaskId taskId);
}
