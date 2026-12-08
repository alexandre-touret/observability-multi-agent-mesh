package info.touret.observabilityagent.diagnostic.application.usecase;

import info.touret.observabilityagent.diagnostic.domain.exception.DiagnosisException;
import info.touret.observabilityagent.diagnostic.domain.model.DiagnosticReport;
import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;
import info.touret.observabilityagent.diagnostic.domain.port.inbound.ListDiagnosticTasksUseCase;
import info.touret.observabilityagent.diagnostic.domain.port.inbound.PerformDiagnosisUseCase;
import info.touret.observabilityagent.diagnostic.domain.port.outbound.A2aRemediationDispatcherPort;
import info.touret.observabilityagent.diagnostic.domain.port.outbound.DiagnosticLlmPort;
import jakarta.enterprise.context.ApplicationScoped;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Application service orchestrating Root Cause Analysis and A2A dispatching.
 * <p>This class is unconditionally thread-safe.</p>
 */
@ApplicationScoped
public final class PerformDiagnosisUseCaseImpl implements PerformDiagnosisUseCase, ListDiagnosticTasksUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(PerformDiagnosisUseCaseImpl.class);

    private final DiagnosticLlmPort diagnosticLlmPort;
    private final A2aRemediationDispatcherPort a2aRemediationDispatcherPort;
    private final Map<String, IncidentTask> taskRegistry = new ConcurrentHashMap<>();

    public PerformDiagnosisUseCaseImpl(DiagnosticLlmPort diagnosticLlmPort,
                                       A2aRemediationDispatcherPort a2aRemediationDispatcherPort) {
        this.diagnosticLlmPort = Objects.requireNonNull(diagnosticLlmPort, "diagnosticLlmPort must not be null");
        this.a2aRemediationDispatcherPort = Objects.requireNonNull(a2aRemediationDispatcherPort, "a2aRemediationDispatcherPort must not be null");
    }

    @Override
    public IncidentTask diagnose(IncidentTask incomingTask) {
        Objects.requireNonNull(incomingTask, "incomingTask must not be null");
        saveTask(incomingTask);

        try {
            DiagnosticReport report = diagnosticLlmPort.analyzeRootCause(incomingTask.payload());
            IncidentTask diagnosedTask = incomingTask.withDiagnosis(report);
            saveTask(diagnosedTask);
            a2aRemediationDispatcherPort.dispatchToRemediation(diagnosedTask);
            return diagnosedTask;
        } catch (DiagnosisException e) {
            LOG.error("Diagnostic failed for task {}: {}", incomingTask.taskId(), e.getMessage());
            IncidentTask failedTask = incomingTask.withFailed(e.getMessage());
            saveTask(failedTask);
            return failedTask;
        } catch (RuntimeException e) {
            LOG.error("Unexpected error during diagnosis for task {}: {}", incomingTask.taskId(), e.getMessage(), e);
            IncidentTask failedTask = incomingTask.withFailed("Unexpected error during diagnosis: " + e.getMessage());
            saveTask(failedTask);
            return failedTask;
        }
    }

    @Override
    public Optional<IncidentTask> getTask(String taskId) {
        if (taskId == null || taskId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(taskRegistry.get(taskId));
    }

    @Override
    public List<IncidentTask> listTasks() {
        return List.copyOf(taskRegistry.values());
    }

    private void saveTask(IncidentTask task) {
        taskRegistry.put(task.taskId().toString(), task);
    }
}
