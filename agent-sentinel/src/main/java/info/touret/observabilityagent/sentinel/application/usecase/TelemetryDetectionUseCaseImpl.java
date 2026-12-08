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

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

@ApplicationScoped
public class TelemetryDetectionUseCaseImpl implements IngestTelemetryUseCase, QuerySentinelStatusUseCase, ListSentinelTasksUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(TelemetryDetectionUseCaseImpl.class);

    private final PrometheusMetricsPort prometheusMetricsPort;
    private final A2aTaskDispatcherPort a2aTaskDispatcherPort;

    private final AtomicReference<TaskId> activeTaskId = new AtomicReference<>(null);
    private final AtomicReference<java.time.Instant> lockTimestamp = new AtomicReference<>(null);
    private final List<IncidentTask> storedTasks = new CopyOnWriteArrayList<>();

    public TelemetryDetectionUseCaseImpl(PrometheusMetricsPort prometheusMetricsPort,
                                        A2aTaskDispatcherPort a2aTaskDispatcherPort) {
        this.prometheusMetricsPort = prometheusMetricsPort;
        this.a2aTaskDispatcherPort = a2aTaskDispatcherPort;
    }

    @Override
    public IngestionResult ingestLog(String service, String logMessage) {
        if (logMessage == null || !logMessage.contains("ERROR")) {
            return new IngestionResult(IngestionOutcome.NORMAL_LOG_IGNORED, Optional.empty());
        }

        // Single active incident policy: reject if already processing an incident
        TaskId current = activeTaskId.get();
        java.time.Instant acquired = lockTimestamp.get();
        if (current != null) {
            // Self-healing: if lock was held for over 2 minutes without resolution, auto-expire
            if (acquired != null && java.time.Duration.between(acquired, java.time.Instant.now()).toSeconds() > 120) {
                LOG.warn("Auto-expiring stale active incident lock: taskId={}, duration={}s",
                        current, java.time.Duration.between(acquired, java.time.Instant.now()).toSeconds());
                activeTaskId.compareAndSet(current, null);
                lockTimestamp.set(null);
            } else {
                LOG.info("Ignoring detected error: an incident is already active (activeTaskId={})", current);
                return new IngestionResult(IngestionOutcome.DROPPED_ALREADY_ACTIVE, Optional.empty());
            }
        }

        TaskId newTaskId = TaskId.generate();
        if (!activeTaskId.compareAndSet(null, newTaskId)) {
            LOG.info("Concurrent lock acquisition failed, incident dropped for task {}", newTaskId);
            return new IngestionResult(IngestionOutcome.DROPPED_ALREADY_ACTIVE, Optional.empty());
        }
        lockTimestamp.set(java.time.Instant.now());

        MetricsSnapshot metrics = prometheusMetricsPort != null
                ? prometheusMetricsPort.queryCurrentMetrics(service)
                : MetricsSnapshot.empty();

        TelemetrySnapshot snapshot = new TelemetrySnapshot(
                "INC-" + newTaskId.toString().substring(0, 8).toUpperCase(),
                service != null ? service : "mock-target-app",
                List.of(logMessage.trim()),
                logMessage.trim(),
                metrics
        );

        LOG.warn("Incident detected! Service='{}', incidentId={}, taskId={}, errorRate={}, p99LatencyMs={}ms, symptoms={}, log='{}'",
                snapshot.service(),
                snapshot.incidentId(),
                newTaskId,
                snapshot.metricsSnapshot().errorRate(),
                snapshot.metricsSnapshot().p99LatencyMs(),
                snapshot.symptoms(),
                snapshot.logSnippet());

        IncidentTask task = IncidentTask.createSubmitted(newTaskId, AgentId.DIAGNOSTIC, snapshot);
        storedTasks.add(task);

        if (a2aTaskDispatcherPort != null) {
            boolean dispatched = a2aTaskDispatcherPort.dispatch(task);
            if (!dispatched) {
                LOG.error("Failed to dispatch task {} to Diagnostic agent. Releasing active lock.", newTaskId);
                activeTaskId.compareAndSet(newTaskId, null);
                lockTimestamp.set(null);
            }
        }

        return new IngestionResult(IngestionOutcome.TASK_SUBMITTED, Optional.of(task));
    }

    @Override
    public SentinelStatus getStatus() {
        TaskId current = activeTaskId.get();
        return new SentinelStatus(current != null, Optional.ofNullable(current));
    }

    @Override
    public void releaseLock(TaskId taskId) {
        if (taskId != null) {
            TaskId current = activeTaskId.get();
            if (current != null && current.equals(taskId)) {
                activeTaskId.set(null);
                lockTimestamp.set(null);
            }
        } else {
            activeTaskId.set(null);
            lockTimestamp.set(null);
        }
    }

    @Override
    public List<IncidentTask> listTasks() {
        return Collections.unmodifiableList(storedTasks);
    }
}
