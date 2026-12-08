package info.touret.observabilityagent.remediation.domain;

import info.touret.observabilityagent.remediation.application.usecase.PrepareRemediationUseCaseImpl;
import info.touret.observabilityagent.remediation.application.usecase.TaskStore;
import info.touret.observabilityagent.remediation.domain.model.CandidateRemediation;
import info.touret.observabilityagent.remediation.domain.model.DiagnosticReport;
import info.touret.observabilityagent.remediation.domain.model.IncidentTask;
import info.touret.observabilityagent.remediation.domain.model.SandboxTestResult;
import info.touret.observabilityagent.remediation.domain.model.TaskId;
import info.touret.observabilityagent.remediation.domain.model.TaskStatus;
import info.touret.observabilityagent.remediation.domain.port.outbound.GitRepositoryPort;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class RemediationUseCaseTest {

    @Test
    void should_prepare_remediation_and_transition_to_input_required_when_tests_pass() {
        // Arrange (Given)
        TaskStore store = new TaskStore();
        PrepareRemediationUseCaseImpl useCase = new PrepareRemediationUseCaseImpl(
                (diag, src) -> "--- a/PaymentProcessor.java\n+++ b/PaymentProcessor.java",
                new MockGitRepositoryPort(),
                ws -> SandboxTestResult.passed(2, 120),
                t -> {},
                store
        );

        DiagnosticReport diag = DiagnosticReport.of(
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

        // Act (When)
        IncidentTask result = useCase.remediate(task);

        // Assert (Then)
        assertThat(result.status().name()).isEqualTo("INPUT_REQUIRED");
        assertThat(result.status()).isInstanceOf(TaskStatus.InputRequired.class);
        assertThat(result.remediation()).isPresent();
        assertThat(result.humanApproval()).isPresent();
        assertThat(result.humanApproval().get().required()).isTrue();
        assertThat(store.get(task.taskId().toString())).contains(result);
    }

    @Test
    void should_fail_immediately_when_sandbox_tests_fail_in_single_pass_model() {
        // Arrange (Given)
        TaskStore store = new TaskStore();
        MockGitRepositoryPort gitPort = new MockGitRepositoryPort();
        PrepareRemediationUseCaseImpl useCase = new PrepareRemediationUseCaseImpl(
                (diag, src) -> "--- bad patch",
                gitPort,
                ws -> SandboxTestResult.failed(2, 1, 0, 100),
                t -> {},
                store
        );

        DiagnosticReport diag = DiagnosticReport.of(
                "NPE", "PaymentProcessor.java", 42, "Null account", 0.99
        );

        IncidentTask task = new IncidentTask(
                TaskId.fromString("44444444-4444-4444-4444-444444444444"),
                "agent-diagnostic",
                "agent-remediation",
                new TaskStatus.Working(),
                Instant.now(),
                Instant.now(),
                "INC-8493",
                "mock-target-app",
                diag,
                Optional.empty(),
                Optional.empty()
        );

        // Act (When)
        IncidentTask result = useCase.remediate(task);

        // Assert (Then)
        assertThat(result.status().name()).isEqualTo("FAILED");
        assertThat(result.status()).isInstanceOf(TaskStatus.Failed.class);
        assertThat(result.remediation()).isEmpty();
        assertThat(gitPort.discardedBranch).isNotNull();
    }

    static class MockGitRepositoryPort implements GitRepositoryPort {
        String discardedBranch;

        @Override
        public String cloneAndCreateBranch(String branchName) {
            return "/tmp/mock-repo";
        }

        @Override
        public void applyPatchAndCommit(String branchName, String diff, String commitMessage) {}

        @Override
        public void mergeAndPush(String branchName) {}

        @Override
        public void discardBranch(String branchName) {
            this.discardedBranch = branchName;
        }

        @Override
        public String readSourceFile(String branchName, String relativePath) {
            return "public class PaymentProcessor { ... }";
        }
    }
}
