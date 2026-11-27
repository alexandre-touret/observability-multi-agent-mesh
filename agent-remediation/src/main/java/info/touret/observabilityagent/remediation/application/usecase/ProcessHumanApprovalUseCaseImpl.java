package info.touret.observabilityagent.remediation.application.usecase;

import info.touret.observabilityagent.remediation.domain.model.ApprovalDecision;
import info.touret.observabilityagent.remediation.domain.model.IncidentTask;
import info.touret.observabilityagent.remediation.domain.port.inbound.ProcessHumanApprovalUseCase;
import info.touret.observabilityagent.remediation.domain.port.outbound.GitRepositoryPort;
import info.touret.observabilityagent.remediation.domain.port.outbound.SentinelLockReleasePort;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class ProcessHumanApprovalUseCaseImpl implements ProcessHumanApprovalUseCase {

    private final TaskStore taskStore;
    private final GitRepositoryPort gitRepositoryPort;
    private final SentinelLockReleasePort sentinelLockReleasePort;

    public ProcessHumanApprovalUseCaseImpl(TaskStore taskStore,
                                          GitRepositoryPort gitRepositoryPort,
                                          SentinelLockReleasePort sentinelLockReleasePort) {
        this.taskStore = taskStore;
        this.gitRepositoryPort = gitRepositoryPort;
        this.sentinelLockReleasePort = sentinelLockReleasePort;
    }

    @Override
    public IncidentTask processApproval(String taskId, ApprovalDecision decision, String reviewer, String notes) {
        IncidentTask task = taskStore.get(taskId)
                .orElseThrow(() -> new IllegalArgumentException("Task not found with ID: " + taskId));

        if (!"INPUT_REQUIRED".equals(task.status().name())) {
            throw new IllegalStateException("Task is not in INPUT_REQUIRED status. Current status: " + task.status().name());
        }

        String branchName = task.remediation()
                .map(r -> r.gitBranch())
                .orElse("fix/" + task.incidentId().toLowerCase());

        if (decision == ApprovalDecision.APPROVE) {
            gitRepositoryPort.mergeAndPush(branchName);
            IncidentTask completedTask = task.withCompleted("APPROVE", reviewer, notes);
            taskStore.put(completedTask);
            if (sentinelLockReleasePort != null) {
                sentinelLockReleasePort.releaseLock(taskId);
            }
            return completedTask;
        } else {
            gitRepositoryPort.discardBranch(branchName);
            IncidentTask rejectedTask = task.withRejected(notes != null ? notes : "Rejected by reviewer");
            taskStore.put(rejectedTask);
            if (sentinelLockReleasePort != null) {
                sentinelLockReleasePort.releaseLock(taskId);
            }
            return rejectedTask;
        }
    }
}
