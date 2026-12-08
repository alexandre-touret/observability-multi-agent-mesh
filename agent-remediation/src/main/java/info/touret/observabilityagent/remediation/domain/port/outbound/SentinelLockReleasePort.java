package info.touret.observabilityagent.remediation.domain.port.outbound;

/**
 * Outbound port (SPI) to notify Sentinel to release its active incident deduplication lock.
 */
public interface SentinelLockReleasePort {

    /**
     * Releases deduplication lock for the given task.
     *
     * @param taskId task identifier
     */
    void releaseLock(String taskId);
}
