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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;

/**
 * Application service generating, testing, and preparing candidate remediations.
 */
@ApplicationScoped
public final class PrepareRemediationUseCaseImpl implements PrepareRemediationUseCase {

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
        this.remediationLlmPort = Objects.requireNonNull(remediationLlmPort, "remediationLlmPort must not be null");
        this.gitRepositoryPort = Objects.requireNonNull(gitRepositoryPort, "gitRepositoryPort must not be null");
        this.sandboxExecutionPort = Objects.requireNonNull(sandboxExecutionPort, "sandboxExecutionPort must not be null");
        this.sentinelLockReleasePort = Objects.requireNonNull(sentinelLockReleasePort, "sentinelLockReleasePort must not be null");
        this.taskStore = Objects.requireNonNull(taskStore, "taskStore must not be null");
    }

    @Override
    public IncidentTask remediate(IncidentTask task) {
        Objects.requireNonNull(task, "task must not be null");
        String branchName = "fix/" + task.incidentId().toLowerCase() + "-" + task.taskId().toString().substring(0, 8);
        LOG.info("Starting remediation for task {} on branch {}", task.taskId(), branchName);

        String workspacePath;
        try {
            workspacePath = gitRepositoryPort.cloneAndCreateBranch(branchName);
        } catch (Exception e) {
            return handleRemediationFailure(task, "Git clone/branch failed: " + e.getMessage());
        }

        String sourceCode;
        try {
            sourceCode = gitRepositoryPort.readSourceFile(branchName, task.diagnosis().affectedFile());
        } catch (Exception e) {
            gitRepositoryPort.discardBranch(branchName);
            return handleRemediationFailure(task, "Failed reading source file: " + e.getMessage());
        }

        String diff;
        try {
            diff = remediationLlmPort.generatePatchDiff(task.diagnosis(), sourceCode);
        } catch (Exception e) {
            gitRepositoryPort.discardBranch(branchName);
            return handleRemediationFailure(task, "LLM patch generation failed: " + e.getMessage());
        }

        try {
            gitRepositoryPort.applyPatchAndCommit(
                    branchName,
                    diff,
                    "fix: automated patch for " + task.incidentId() + " (" + task.diagnosis().rootCauseSummary() + ")"
            );
        } catch (Exception e) {
            gitRepositoryPort.discardBranch(branchName);
            return handleRemediationFailure(task, "Applying patch failed: " + e.getMessage());
        }

        SandboxTestResult testResult;
        try {
            testResult = sandboxExecutionPort.runTests(workspacePath);
        } catch (Exception e) {
            gitRepositoryPort.discardBranch(branchName);
            return handleRemediationFailure(task, "Sandbox test execution error: " + e.getMessage());
        }

        if (!testResult.isSuccess()) {
            LOG.warn("Sandbox tests failed for task {} (failures: {}, errors: {}). Single-pass model: halting immediately.",
                    task.taskId(), testResult.failures(), testResult.errors());
            gitRepositoryPort.discardBranch(branchName);
            return handleRemediationFailure(
                    task,
                    String.format("Sandbox tests failed: %d failures, %d errors out of %d tests run",
                            testResult.failures(), testResult.errors(), testResult.testsRun())
            );
        }

        LOG.info("Sandbox tests passed for task {}! Halting at INPUT_REQUIRED for human approval.", task.taskId());
        CandidateRemediation candidate = new CandidateRemediation(branchName, diff, testResult);
        IncidentTask inputRequiredTask = task.withRemediation(candidate);
        taskStore.save(inputRequiredTask);
        return inputRequiredTask;
    }

    private IncidentTask handleRemediationFailure(IncidentTask task, String errorLog) {
        LOG.error("Remediation failed for task {}: {}", task.taskId(), errorLog);
        IncidentTask failedTask = task.withFailed(errorLog);
        taskStore.save(failedTask);
        sentinelLockReleasePort.releaseLock(task.taskId().toString());
        return failedTask;
    }
}
