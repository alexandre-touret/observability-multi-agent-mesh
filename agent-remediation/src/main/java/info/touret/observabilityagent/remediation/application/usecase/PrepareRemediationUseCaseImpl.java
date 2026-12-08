package info.touret.observabilityagent.remediation.application.usecase;

import info.touret.observabilityagent.remediation.domain.exception.RemediationException;
import info.touret.observabilityagent.remediation.domain.model.CandidateRemediation;
import info.touret.observabilityagent.remediation.domain.model.IncidentTask;
import info.touret.observabilityagent.remediation.domain.model.SandboxTestResult;
import info.touret.observabilityagent.remediation.domain.port.inbound.PrepareRemediationUseCase;
import info.touret.observabilityagent.remediation.domain.port.outbound.GitRepositoryPort;
import info.touret.observabilityagent.remediation.domain.port.outbound.RemediationLlmPort;
import info.touret.observabilityagent.remediation.domain.port.outbound.SandboxExecutionPort;
import info.touret.observabilityagent.remediation.domain.port.outbound.SentinelLockReleasePort;
import jakarta.enterprise.context.ApplicationScoped;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;

@ApplicationScoped
public class PrepareRemediationUseCaseImpl implements PrepareRemediationUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(PrepareRemediationUseCaseImpl.class);

    private final RemediationLlmPort remediationLlmPort;
    private final GitRepositoryPort gitRepositoryPort;
    private final SandboxExecutionPort sandboxExecutionPort;
    private final SentinelLockReleasePort sentinelLockReleasePort;
    private final TaskStore taskStore;

    public PrepareRemediationUseCaseImpl(RemediationLlmPort remediationLlmPort,
                                        GitRepositoryPort gitRepositoryPort,
                                        SandboxExecutionPort sandboxExecutionPort,
                                        SentinelLockReleasePort sentinelLockReleasePort,
                                        TaskStore taskStore) {
        this.remediationLlmPort = remediationLlmPort;
        this.gitRepositoryPort = gitRepositoryPort;
        this.sandboxExecutionPort = sandboxExecutionPort;
        this.sentinelLockReleasePort = sentinelLockReleasePort;
        this.taskStore = taskStore;
    }

    @Override
    public IncidentTask remediate(IncidentTask task) {
        String branchName = "fix/" + (task.incidentId() != null ? task.incidentId().toLowerCase() : task.taskId().toString().substring(0, 8));

        try {
            LOG.info("Starting remediation for task {}, incidentId={}, affectedFile={}",
                    task.taskId(), task.incidentId(), task.diagnosis().affectedFile());

            String workspace = gitRepositoryPort.cloneAndCreateBranch(branchName);
            String affectedFile = task.diagnosis().affectedFile();
            String sourceContent = gitRepositoryPort.readSourceFile(branchName, affectedFile);

            String patchDiff = remediationLlmPort.generatePatchDiff(task.diagnosis(), sourceContent);
            gitRepositoryPort.applyPatchAndCommit(branchName, patchDiff, "fix(" + task.incidentId() + "): apply automated null guard");

            SandboxTestResult testResult = sandboxExecutionPort.runTests(workspace);

            if (testResult.isSuccess()) {
                LOG.info("Sandbox verification SUCCEEDED for task {}: {} tests passed, 0 failures. Transitioning to INPUT_REQUIRED for human approval.",
                        task.taskId(), testResult.testsRun());
                CandidateRemediation candidate = new CandidateRemediation(branchName, patchDiff, testResult);
                IncidentTask inputRequiredTask = task.withRemediation(candidate);
                taskStore.put(inputRequiredTask);
                return inputRequiredTask;
            } else {
                LOG.warn("Sandbox verification FAILED for task {}: failures={}, errors={}. Discarding branch and releasing Sentinel lock.",
                        task.taskId(), testResult.failures(), testResult.errors());
                // Verification failure in single-pass model -> immediate FAILED
                gitRepositoryPort.discardBranch(branchName);
                if (sentinelLockReleasePort != null) {
                    sentinelLockReleasePort.releaseLock(task.taskId().toString());
                }
                IncidentTask failedTask = task.withFailed("Sandbox tests failed: failures=" + testResult.failures() + ", errors=" + testResult.errors());
                taskStore.put(failedTask);
                return failedTask;
            }
        } catch (RemediationException e) {
            return getIncidentTask(task,"Remediation execution failed for task {}: {}",e,branchName);
        } catch (RuntimeException e) {
            return getIncidentTask(task, "Unexpected runtime error during remediation execution for task {}: {}",e, branchName);
        }
    }

    private @NonNull IncidentTask getIncidentTask(IncidentTask task,String message, RuntimeException e, String branchName) {
        Objects.requireNonNullElse(message,"Unexpected error {} : {}");
        LOG.error(message, task.taskId(), e.getMessage(), e);
        gitRepositoryPort.discardBranch(branchName);
        if (sentinelLockReleasePort != null) {
            sentinelLockReleasePort.releaseLock(task.taskId().toString());
        }
        IncidentTask failedTask = task.withFailed("Remediation execution failed: " + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()));
        taskStore.put(failedTask);
        return failedTask;
    }
}
