package info.touret.observabilityagent.sentinel.domain.port.inbound;

import info.touret.observabilityagent.sentinel.domain.model.TaskId;

import java.util.Optional;

/**
 * Inbound port to query Sentinel active state and release the deduplication lock.
 */
public interface QuerySentinelStatusUseCase {

    record SentinelStatus(boolean activeIncident, Optional<TaskId> activeTaskId) {}

    /**
     * Queries the current operational status of the Sentinel agent.
     *
     * @return status indicating whether an incident is currently being processed
     */
    SentinelStatus getStatus();

    /**
     * Releases the active incident deduplication lock.
     *
     * @param taskId identifier of the task being resolved
     */
    void releaseLock(TaskId taskId);
}
