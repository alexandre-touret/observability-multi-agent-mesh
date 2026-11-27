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

import static org.junit.jupiter.api.Assertions.*;

class ApprovalUseCaseTest {

    @Test
    void shouldApproveTaskAndTransitionToCompleted() {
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
        DiagnosticReport diag = new DiagnosticReport("NPE", "PaymentProcessor.java", 42, "Null account", 0.95);
        CandidateRemediation remediation = new CandidateRemediation("fix/inc-1", "diff", new SandboxTestResult(2, 0, 0, 0, 50));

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

        IncidentTask approved = useCase.processApproval(taskIdStr, ApprovalDecision.APPROVE, "alexandre", "Looks good");

        assertEquals("COMPLETED", approved.status().name());
        assertTrue(merged.get());
        assertTrue(lockReleased.get());
    }
}
