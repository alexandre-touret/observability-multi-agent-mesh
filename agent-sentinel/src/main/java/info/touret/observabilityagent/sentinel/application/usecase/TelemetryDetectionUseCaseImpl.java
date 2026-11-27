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

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

@ApplicationScoped
public class TelemetryDetectionUseCaseImpl implements IngestTelemetryUseCase, QuerySentinelStatusUseCase, ListSentinelTasksUseCase {

    private final PrometheusMetricsPort prometheusMetricsPort;
    private final A2aTaskDispatcherPort a2aTaskDispatcherPort;

    private final AtomicReference<TaskId> activeTaskId = new AtomicReference<>(null);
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
        if (activeTaskId.get() != null) {
            return new IngestionResult(IngestionOutcome.DROPPED_ALREADY_ACTIVE, Optional.empty());
        }

        TaskId newTaskId = TaskId.generate();
        if (!activeTaskId.compareAndSet(null, newTaskId)) {
            return new IngestionResult(IngestionOutcome.DROPPED_ALREADY_ACTIVE, Optional.empty());
        }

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

        IncidentTask task = IncidentTask.createSubmitted(newTaskId, AgentId.DIAGNOSTIC, snapshot);
        storedTasks.add(task);

        if (a2aTaskDispatcherPort != null) {
            a2aTaskDispatcherPort.dispatch(task);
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
            activeTaskId.compareAndSet(taskId, null);
        } else {
            activeTaskId.set(null);
        }
    }

    @Override
    public List<IncidentTask> listTasks() {
        return Collections.unmodifiableList(storedTasks);
    }
}
