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

class RejectionAndFailureTest {

    @Test
    void shouldRejectTaskAndDiscardBranch() {
        TaskStore store = new TaskStore();
        AtomicBoolean discarded = new AtomicBoolean(false);
        AtomicBoolean lockReleased = new AtomicBoolean(false);

        GitRepositoryPort gitPort = new GitRepositoryPort() {
            @Override public String cloneAndCreateBranch(String branchName) { return ""; }
            @Override public void applyPatchAndCommit(String branchName, String diff, String commitMessage) {}
            @Override public void mergeAndPush(String branchName) {}
            @Override public void discardBranch(String branchName) { discarded.set(true); }
            @Override public String readSourceFile(String branchName, String relativePath) { return ""; }
        };

        ProcessHumanApprovalUseCaseImpl useCase = new ProcessHumanApprovalUseCaseImpl(
                store,
                gitPort,
                ignored -> lockReleased.set(true)
        );

        String taskIdStr = "77777777-7777-7777-7777-777777777777";
        DiagnosticReport diag = new DiagnosticReport("NPE", "PaymentProcessor.java", 42, "Null account", 0.95);
        CandidateRemediation remediation = new CandidateRemediation("fix/inc-2", "diff", new SandboxTestResult(2, 0, 0, 0, 50));

        IncidentTask task = new IncidentTask(
                TaskId.fromString(taskIdStr),
                "agent-diagnostic",
                "agent-remediation",
                new TaskStatus.InputRequired(),
                Instant.now(),
                Instant.now(),
                "INC-2",
                "mock-target-app",
                diag,
                Optional.of(remediation),
                Optional.of(HumanApprovalRequest.required("INC-2"))
        );
        store.put(task);

        IncidentTask rejected = useCase.processApproval(taskIdStr, ApprovalDecision.REJECT, "alexandre", "Needs better fix");

        assertEquals("REJECTED", rejected.status().name());
        assertTrue(discarded.get());
        assertTrue(lockReleased.get());
    }
}
