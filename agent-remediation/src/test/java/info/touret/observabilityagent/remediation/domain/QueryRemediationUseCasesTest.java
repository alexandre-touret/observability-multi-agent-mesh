package info.touret.observabilityagent.remediation.domain;

import info.touret.observabilityagent.remediation.application.usecase.QueryRemediationUseCasesImpl;
import info.touret.observabilityagent.remediation.application.usecase.TaskStore;
import info.touret.observabilityagent.remediation.domain.model.CandidateRemediation;
import info.touret.observabilityagent.remediation.domain.model.DiagnosticReport;
import info.touret.observabilityagent.remediation.domain.model.IncidentTask;
import info.touret.observabilityagent.remediation.domain.model.SandboxTestResult;
import info.touret.observabilityagent.remediation.domain.model.TaskId;
import info.touret.observabilityagent.remediation.domain.model.TaskStatus;
import info.touret.observabilityagent.remediation.domain.port.inbound.ListRemediationsUseCase.RemediationItem;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class QueryRemediationUseCasesTest {

    @Test
    void shouldListRemediationsUsingStream() {
        TaskStore store = new TaskStore();
        QueryRemediationUseCasesImpl queryService = new QueryRemediationUseCasesImpl(store);

        // 1. Task without remediation
        TaskId idWithoutRemediation = new TaskId(UUID.randomUUID());
        IncidentTask task1 = new IncidentTask(
                idWithoutRemediation,
                "agent-diagnostic",
                "agent-remediation",
                new TaskStatus.Working(),
                Instant.now(),
                Instant.now(),
                "INC-101",
                "mock-target-app",
                new DiagnosticReport("NPE", "PaymentProcessor.java", 42, "Null account", 0.95),
                Optional.empty(),
                Optional.empty()
        );
        store.put(task1);

        // 2. Task with remediation
        TaskId idWithRemediation = new TaskId(UUID.randomUUID());
        CandidateRemediation remediation = new CandidateRemediation(
                "fix/INC-102",
                "diff --git a/PaymentProcessor.java",
                new SandboxTestResult(5, 0, 0, 0, 120)
        );
        IncidentTask task2 = new IncidentTask(
                idWithRemediation,
                "agent-diagnostic",
                "agent-remediation",
                new TaskStatus.InputRequired(),
                Instant.now(),
                Instant.now(),
                "INC-102",
                "mock-target-app",
                new DiagnosticReport("NPE", "PaymentProcessor.java", 42, "Null account", 0.95),
                Optional.of(remediation),
                Optional.empty()
        );
        store.put(task2);

        // Execute listRemediations
        List<RemediationItem> items = queryService.listRemediations();

        assertEquals(1, items.size());
        RemediationItem item = items.getFirst();
        assertEquals(idWithRemediation.toString(), item.taskId());
        assertEquals("fix/INC-102", item.gitBranch());
        assertEquals("diff --git a/PaymentProcessor.java", item.diff());
        assertEquals(5, item.testsRun());
        assertEquals(0, item.failures());
        assertEquals(0, item.errors());
        assertEquals(120, item.executionTimeMs());
    }
}
