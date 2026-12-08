package info.touret.observabilityagent.remediation.domain;

import info.touret.observabilityagent.remediation.application.usecase.ProcessHumanApprovalUseCaseImpl;
import info.touret.observabilityagent.remediation.application.usecase.TaskStore;
import info.touret.observabilityagent.remediation.domain.model.ApprovalDecision;
import info.touret.observabilityagent.remediation.domain.model.CandidateRemediation;
import info.touret.observabilityagent.remediation.domain.model.DiagnosticReport;
import info.touret.observabilityagent.remediation.domain.model.HumanApprovalRequest;
import info.touret.observabilityagent.remediation.domain.model.IncidentTask;
import info.touret.observabilityagent.remediation.domain.model.SandboxTestResult;
import info.touret.observabilityagent.remediation.domain.model.TaskId;
import info.touret.observabilityagent.remediation.domain.model.TaskStatus;
import info.touret.observabilityagent.remediation.domain.port.outbound.GitRepositoryPort;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class ApprovalUseCaseTest {

    @Test
    void should_approve_task_and_transition_to_completed_when_human_approves() {
        // Arrange (Given)
        TaskStore store = new TaskStore();
        AtomicBoolean merged = new AtomicBoolean(false);
        AtomicBoolean lockReleased = new AtomicBoolean(false);

        GitRepositoryPort gitPort = new GitRepositoryPort() {
            @Override public String cloneAndCreateBranch(String branchName) { return ""; }
            @Override public void applyPatchAndCommit(String branchName, String diff, String commitMessage) {}
            @Override public void mergeAndPush(String branchName) { merged.set(true); }
            @Override public void discardBranch(String branchName) {}
            @Override public String readSourceFile(String branchName, String relativePath) { return ""; }
        };

        ProcessHumanApprovalUseCaseImpl useCase = new ProcessHumanApprovalUseCaseImpl(
                store,
                gitPort,
                ignored -> lockReleased.set(true)
        );

        String taskIdStr = "66666666-6666-6666-6666-666666666666";
        DiagnosticReport diag = DiagnosticReport.of("NPE", "PaymentProcessor.java", 42, "Null account", 0.95);
        CandidateRemediation remediation = CandidateRemediation.of("fix/inc-1", "diff", SandboxTestResult.passed(2, 50));

        IncidentTask task = new IncidentTask(
                TaskId.fromString(taskIdStr),
                "agent-diagnostic",
                "agent-remediation",
                new TaskStatus.InputRequired(),
                Instant.now(),
                Instant.now(),
                "INC-1",
                "mock-target-app",
                diag,
                Optional.of(remediation),
                Optional.of(HumanApprovalRequest.required("INC-1"))
        );
        store.put(task);

        // Act (When)
        IncidentTask approved = useCase.processApproval(taskIdStr, ApprovalDecision.APPROVE, "alexandre", "Looks good");

        // Assert (Then)
        assertThat(approved.status().name()).isEqualTo("COMPLETED");
        assertThat(approved.status()).isInstanceOf(TaskStatus.Completed.class);
        assertThat(merged.get()).isTrue();
        assertThat(lockReleased.get()).isTrue();
    }
}
