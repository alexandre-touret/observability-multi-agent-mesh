package info.touret.observabilityagent.remediation.domain.port.outbound;

public interface SentinelLockReleasePort {

    void releaseLock(String taskId);
}
