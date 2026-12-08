package info.touret.observabilityagent.remediation.application.usecase;

import info.touret.observabilityagent.remediation.domain.model.ApprovalDecision;
import info.touret.observabilityagent.remediation.domain.model.CandidateRemediation;
import info.touret.observabilityagent.remediation.domain.model.IncidentTask;
import info.touret.observabilityagent.remediation.domain.port.inbound.ProcessHumanApprovalUseCase;
import info.touret.observabilityagent.remediation.domain.port.outbound.GitRepositoryPort;
import info.touret.observabilityagent.remediation.domain.port.outbound.SentinelLockReleasePort;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.Objects;

/**
 * Application service processing human decisions on candidate remediations.
 */
@ApplicationScoped
public final class ProcessHumanApprovalUseCaseImpl implements ProcessHumanApprovalUseCase {

    private final TaskStore taskStore;
    private final GitRepositoryPort gitRepositoryPort;
    private final SentinelLockReleasePort sentinelLockReleasePort;

    public ProcessHumanApprovalUseCaseImpl(TaskStore taskStore,
                                          GitRepositoryPort gitRepositoryPort,
                                          SentinelLockReleasePort sentinelLockReleasePort) {
        this.taskStore = Objects.requireNonNull(taskStore, "taskStore must not be null");
        this.gitRepositoryPort = Objects.requireNonNull(gitRepositoryPort, "gitRepositoryPort must not be null");
        this.sentinelLockReleasePort = Objects.requireNonNull(sentinelLockReleasePort, "sentinelLockReleasePort must not be null");
    }

    @Override
    public IncidentTask processApproval(String taskId, ApprovalDecision decision, String reviewer, String notes) {
        Objects.requireNonNull(taskId, "taskId must not be null");
        Objects.requireNonNull(decision, "decision must not be null");

        IncidentTask task = taskStore.get(taskId)
                .orElseThrow(() -> new IllegalArgumentException("Task not found with ID: " + taskId));

        if (!"INPUT_REQUIRED".equals(task.status().name())) {
            throw new IllegalStateException("Task is not in INPUT_REQUIRED status. Current status: " + task.status().name());
        }

        String branchName = task.remediation()
                .map(CandidateRemediation::gitBranch)
                .orElse("fix/" + task.incidentId().toLowerCase());

        if (decision == ApprovalDecision.APPROVE) {
            gitRepositoryPort.mergeAndPush(branchName);
            IncidentTask completedTask = task.withCompleted("APPROVE", reviewer, notes);
            finalizeTaskAndReleaseLock(taskId, completedTask);
            return completedTask;
        } else {
            gitRepositoryPort.discardBranch(branchName);
            IncidentTask rejectedTask = task.withRejected("Rejected by " + reviewer + ": " + notes, reviewer, notes);
            finalizeTaskAndReleaseLock(taskId, rejectedTask);
            return rejectedTask;
        }
    }

    private void finalizeTaskAndReleaseLock(String taskId, IncidentTask updatedTask) {
        taskStore.save(updatedTask);
        sentinelLockReleasePort.releaseLock(taskId);
    }
}
