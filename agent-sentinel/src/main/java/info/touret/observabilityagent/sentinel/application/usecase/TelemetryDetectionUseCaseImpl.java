package info.touret.observabilityagent.sentinel.application.usecase;

import info.touret.observabilityagent.sentinel.domain.model.AgentId;
import info.touret.observabilityagent.sentinel.domain.model.IncidentTask;
import info.touret.observabilityagent.sentinel.domain.model.MetricsSnapshot;
import info.touret.observabilityagent.sentinel.domain.model.TaskId;
import info.touret.observabilityagent.sentinel.domain.model.TelemetrySnapshot;
import info.touret.observabilityagent.sentinel.domain.port.inbound.IngestTelemetryUseCase;
import info.touret.observabilityagent.sentinel.domain.port.inbound.ListSentinelTasksUseCase;
import info.touret.observabilityagent.sentinel.domain.port.inbound.QuerySentinelStatusUseCase;
import info.touret.observabilityagent.sentinel.domain.port.outbound.A2aTaskDispatcherPort;
import info.touret.observabilityagent.sentinel.domain.port.outbound.PrometheusMetricsPort;
import jakarta.enterprise.context.ApplicationScoped;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Application service implementing detection, deduplication lock, and task dispatching.
 * <p>This class is unconditionally thread-safe.</p>
 */
@ApplicationScoped
public final class TelemetryDetectionUseCaseImpl implements IngestTelemetryUseCase, QuerySentinelStatusUseCase, ListSentinelTasksUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(TelemetryDetectionUseCaseImpl.class);
    private static final Duration LOCK_EXPIRATION = Duration.ofMinutes(10);

    private final PrometheusMetricsPort prometheusMetricsPort;
    private final A2aTaskDispatcherPort a2aTaskDispatcherPort;

    private final AtomicReference<TaskId> activeTaskId = new AtomicReference<>(null);
    private final AtomicReference<Instant> lockTimestamp = new AtomicReference<>(null);
    private final List<IncidentTask> storedTasks = new CopyOnWriteArrayList<>();

    public TelemetryDetectionUseCaseImpl(PrometheusMetricsPort prometheusMetricsPort,
                                        A2aTaskDispatcherPort a2aTaskDispatcherPort) {
        this.prometheusMetricsPort = Objects.requireNonNull(prometheusMetricsPort, "prometheusMetricsPort must not be null");
        this.a2aTaskDispatcherPort = Objects.requireNonNull(a2aTaskDispatcherPort, "a2aTaskDispatcherPort must not be null");
    }

    @Override
    public IngestionResult ingestLog(String service, String logMessage) {
        Objects.requireNonNull(service, "service must not be null");
        Objects.requireNonNull(logMessage, "logMessage must not be null");

        if (!containsErrorKeyword(logMessage)) {
            LOG.trace("Log line from service '{}' does not contain ERROR: {}", service, logMessage);
            return new IngestionResult(IngestionOutcome.NORMAL_LOG_IGNORED, Optional.empty());
        }

        LOG.warn("Anomaly detected in service '{}': {}", service, logMessage);
        checkAndCleanExpiredLock();

        TaskId newTaskId = TaskId.generate();
        boolean acquired = activeTaskId.compareAndSet(null, newTaskId);

        if (!acquired) {
            TaskId currentLock = activeTaskId.get();
            LOG.info("Incident detection dropped - another incident is already active: {}", currentLock);
            return new IngestionResult(IngestionOutcome.DROPPED_ALREADY_ACTIVE, Optional.empty());
        }

        lockTimestamp.set(Instant.now());
        LOG.info("Deduplication lock acquired with taskId: {}", newTaskId);

        MetricsSnapshot metrics = queryMetricsSafely(service);
        TelemetrySnapshot payload = new TelemetrySnapshot(
                "INC-" + newTaskId.toString().substring(0, 8).toUpperCase(),
                service,
                List.of("ERROR log keyword matched: " + truncate(logMessage, 120)),
                logMessage,
                metrics
        );

        IncidentTask task = IncidentTask.createSubmitted(newTaskId, AgentId.DIAGNOSTIC, payload);
        storedTasks.add(task);

        boolean dispatched = a2aTaskDispatcherPort.dispatch(task);
        if (!dispatched) {
            LOG.warn("Failed to dispatch task {} to agent-diagnostic via A2A; lock remains held for investigation", newTaskId);
        } else {
            LOG.info("Incident task {} dispatched to agent-diagnostic successfully", newTaskId);
        }

        return new IngestionResult(IngestionOutcome.TASK_SUBMITTED, Optional.of(task));
    }

    @Override
    public SentinelStatus getStatus() {
        checkAndCleanExpiredLock();
        TaskId current = activeTaskId.get();
        return new SentinelStatus(current != null, Optional.ofNullable(current));
    }

    @Override
    public void releaseLock(TaskId taskId) {
        if (taskId == null) {
            TaskId previous = activeTaskId.getAndSet(null);
            lockTimestamp.set(null);
            LOG.info("Lock released unconditionally; previously held by: {}", previous);
            return;
        }

        boolean released = activeTaskId.compareAndSet(taskId, null);
        if (released) {
            lockTimestamp.set(null);
            LOG.info("Lock successfully released for taskId: {}", taskId);
        } else {
            LOG.warn("Attempted to release lock for taskId {} but current lock is held by: {}",
                    taskId, activeTaskId.get());
        }
    }

    @Override
    public List<IncidentTask> listTasks() {
        return List.copyOf(storedTasks);
    }

    private boolean containsErrorKeyword(String message) {
        return message != null && message.contains("ERROR");
    }

    private MetricsSnapshot queryMetricsSafely(String service) {
        try {
            return prometheusMetricsPort.queryCurrentMetrics(service);
        } catch (Exception e) {
            LOG.warn("Failed to query Prometheus metrics for service '{}'; using empty snapshot: {}",
                    service, e.getMessage());
            return MetricsSnapshot.empty();
        }
    }

    private void checkAndCleanExpiredLock() {
        Instant acquiredAt = lockTimestamp.get();
        if (acquiredAt != null && Duration.between(acquiredAt, Instant.now()).compareTo(LOCK_EXPIRATION) > 0) {
            TaskId expired = activeTaskId.getAndSet(null);
            lockTimestamp.set(null);
            LOG.warn("Lock held by taskId {} expired after {} minutes; auto-released",
                    expired, LOCK_EXPIRATION.toMinutes());
        }
    }

    private String truncate(String s, int maxLen) {
        return s.length() <= maxLen ? s : s.substring(0, maxLen) + "...";
    }
}
