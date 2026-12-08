package info.touret.observabilityagent.remediation.application.usecase;

import info.touret.observabilityagent.remediation.domain.model.CandidateRemediation;
import info.touret.observabilityagent.remediation.domain.model.IncidentTask;
import info.touret.observabilityagent.remediation.domain.port.inbound.ListRemediationTasksUseCase;
import info.touret.observabilityagent.remediation.domain.port.inbound.ListRemediationsUseCase;
import info.touret.observabilityagent.remediation.domain.port.inbound.QueryTaskUseCase;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Application service implementing remediation queries and task listing.
 */
@ApplicationScoped
public final class QueryRemediationUseCasesImpl implements QueryTaskUseCase, ListRemediationTasksUseCase, ListRemediationsUseCase {

    private final TaskStore taskStore;

    public QueryRemediationUseCasesImpl(TaskStore taskStore) {
        this.taskStore = Objects.requireNonNull(taskStore, "taskStore must not be null");
    }

    @Override
    public Optional<IncidentTask> getTask(String taskId) {
        return taskStore.get(taskId);
    }

    @Override
    public List<IncidentTask> listTasks(String statusFilter) {
        List<IncidentTask> all = taskStore.all();
        if (statusFilter == null || statusFilter.isBlank()) {
            return all;
        }
        return all.stream()
                .filter(t -> t.status().name().equalsIgnoreCase(statusFilter.trim()))
                .toList();
    }

    @Override
    public List<RemediationItem> listRemediations() {
        return taskStore.all().stream()
                .flatMap(task -> task.remediation().stream()
                        .map(r -> new RemediationItem(
                                task.taskId().toString(),
                                r.gitBranch(),
                                r.unifiedDiff(),
                                r.testResult().testsRun(),
                                r.testResult().failures(),
                                r.testResult().errors(),
                                r.testResult().executionTimeMs()
                        )))
                .toList();
    }
}
