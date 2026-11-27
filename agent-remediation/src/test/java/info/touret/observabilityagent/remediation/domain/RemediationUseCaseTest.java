package info.touret.observabilityagent.remediation.domain;

import info.touret.observabilityagent.remediation.application.usecase.PrepareRemediationUseCaseImpl;
import info.touret.observabilityagent.remediation.application.usecase.TaskStore;
import info.touret.observabilityagent.remediation.domain.model.DiagnosticReport;
import info.touret.observabilityagent.remediation.domain.model.IncidentTask;
import info.touret.observabilityagent.remediation.domain.model.SandboxTestResult;
import info.touret.observabilityagent.remediation.domain.model.TaskId;
import info.touret.observabilityagent.remediation.domain.model.TaskStatus;
import info.touret.observabilityagent.remediation.domain.port.outbound.GitRepositoryPort;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class RemediationUseCaseTest {

    @Test
    void shouldPrepareRemediationAndTransitionToInputRequiredWhenTestsPass() {
        TaskStore store = new TaskStore();
        PrepareRemediationUseCaseImpl useCase = new PrepareRemediationUseCaseImpl(
                (diag, src) -> "--- a/PaymentProcessor.java\n+++ b/PaymentProcessor.java",
                new MockGitRepositoryPort(),
                ws -> new SandboxTestResult(2, 0, 0, 0, 120),
                t -> {},
                store
        );

        DiagnosticReport diag = new DiagnosticReport(
                "NPE", "PaymentProcessor.java", 42, "Null account", 0.99
        );

        IncidentTask task = new IncidentTask(
                TaskId.fromString("33333333-3333-3333-3333-333333333333"),
                "agent-diagnostic",
                "agent-remediation",
                new TaskStatus.Working(),
                Instant.now(),
                Instant.now(),
                "INC-8492",
                "mock-target-app",
                diag,
                Optional.empty(),
                Optional.empty()
        );

        IncidentTask result = useCase.remediate(task);

        assertEquals("INPUT_REQUIRED", result.status().name());
        assertTrue(result.remediation().isPresent());
        assertEquals("fix/inc-8492", result.remediation().get().gitBranch());
        assertEquals(0, result.remediation().get().testResult().failures());
        assertTrue(result.humanApproval().isPresent());
        assertTrue(result.humanApproval().get().required());
    }

    @Test
    void shouldFailImmediatelyWhenSandboxTestsFailInSinglePassModel() {
        TaskStore store = new TaskStore();
        PrepareRemediationUseCaseImpl useCase = new PrepareRemediationUseCaseImpl(
                (diag, src) -> "invalid diff",
                new MockGitRepositoryPort(),
                ws -> new SandboxTestResult(2, 1, 0, 0, 150), // 1 failure!
                t -> {},
                store
        );

        DiagnosticReport diag = new DiagnosticReport("NPE", "PaymentProcessor.java", 42, "Null account", 0.99);
        IncidentTask task = new IncidentTask(
                TaskId.fromString("44444444-4444-4444-4444-444444444444"),
                "agent-diagnostic", "agent-remediation", new TaskStatus.Working(),
                Instant.now(), Instant.now(), "INC-8493", "mock-target-app",
                diag, Optional.empty(), Optional.empty()
        );

        IncidentTask result = useCase.remediate(task);

        assertEquals("FAILED", result.status().name());
        assertTrue(result.remediation().isEmpty());
    }

    private static class MockGitRepositoryPort implements GitRepositoryPort {
        @Override public String cloneAndCreateBranch(String branchName) { return "/tmp/mock-workspace"; }
        @Override public void applyPatchAndCommit(String branchName, String diff, String commitMessage) {}
        @Override public void mergeAndPush(String branchName) {}
        @Override public void discardBranch(String branchName) {}
        @Override public String readSourceFile(String branchName, String relativePath) { return "class Mock {}"; }
    }
}
