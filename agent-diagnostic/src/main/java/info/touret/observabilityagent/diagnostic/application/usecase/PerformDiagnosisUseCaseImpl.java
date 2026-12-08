package info.touret.observabilityagent.diagnostic.application.usecase;

import info.touret.observabilityagent.diagnostic.domain.exception.DiagnosisException;
import info.touret.observabilityagent.diagnostic.domain.model.DiagnosticReport;
import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;
import info.touret.observabilityagent.diagnostic.domain.model.TaskStatus;
import info.touret.observabilityagent.diagnostic.domain.port.inbound.ListDiagnosticTasksUseCase;
import info.touret.observabilityagent.diagnostic.domain.port.inbound.PerformDiagnosisUseCase;
import info.touret.observabilityagent.diagnostic.domain.port.outbound.A2aRemediationDispatcherPort;
import info.touret.observabilityagent.diagnostic.domain.port.outbound.DiagnosticLlmPort;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class PerformDiagnosisUseCaseImpl implements PerformDiagnosisUseCase, ListDiagnosticTasksUseCase {

    private final DiagnosticLlmPort diagnosticLlmPort;
    private final A2aRemediationDispatcherPort a2aRemediationDispatcherPort;
    private final Map<String, IncidentTask> taskRegistry = new ConcurrentHashMap<>();

    public PerformDiagnosisUseCaseImpl(DiagnosticLlmPort diagnosticLlmPort,
                                       A2aRemediationDispatcherPort a2aRemediationDispatcherPort) {
        this.diagnosticLlmPort = diagnosticLlmPort;
        this.a2aRemediationDispatcherPort = a2aRemediationDispatcherPort;
    }

    @Override
    public IncidentTask diagnose(IncidentTask incomingTask) {
        taskRegistry.put(incomingTask.taskId().toString(), incomingTask);

        try {
            DiagnosticReport report = diagnosticLlmPort.analyzeRootCause(incomingTask.payload());
            IncidentTask diagnosedTask = incomingTask.withDiagnosis(report);
            taskRegistry.put(diagnosedTask.taskId().toString(), diagnosedTask);

            if (a2aRemediationDispatcherPort != null) {
                a2aRemediationDispatcherPort.dispatchToRemediation(diagnosedTask);
            }
            return diagnosedTask;
        } catch (DiagnosisException e) {
            IncidentTask failedTask = new IncidentTask(
                    incomingTask.taskId(),
                    incomingTask.sourceAgent(),
                    "agent-remediation",
                    new TaskStatus.Failed(e.getMessage() != null ? e.getMessage() : "Diagnostic analysis error"),
                    incomingTask.createdAt(),
                    Instant.now(),
                    incomingTask.payload(),
                    Optional.empty()
            );
            taskRegistry.put(failedTask.taskId().toString(), failedTask);
            return failedTask;
        } catch (RuntimeException e) {
            IncidentTask failedTask = new IncidentTask(
                    incomingTask.taskId(),
                    incomingTask.sourceAgent(),
                    "agent-remediation",
                    new TaskStatus.Failed("Unexpected diagnostic error: " + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName())),
                    incomingTask.createdAt(),
                    Instant.now(),
                    incomingTask.payload(),
                    Optional.empty()
            );
            taskRegistry.put(failedTask.taskId().toString(), failedTask);
            return failedTask;
        }
    }

    @Override
    public Optional<IncidentTask> getTask(String taskId) {
        return Optional.ofNullable(taskRegistry.get(taskId));
    }

    @Override
    public List<IncidentTask> listTasks() {
        return Collections.unmodifiableList(new ArrayList<>(taskRegistry.values()));
    }
}
