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

import static org.assertj.core.api.Assertions.assertThat;

class QueryRemediationUseCasesTest {

    @Test
    void should_list_remediations_using_stream() {
        // Arrange (Given)
        TaskStore store = new TaskStore();
        QueryRemediationUseCasesImpl queryService = new QueryRemediationUseCasesImpl(store);

        // 1. Task without remediation
        TaskId idWithoutRemediation = TaskId.generate();
        IncidentTask task1 = new IncidentTask(
                idWithoutRemediation,
                "agent-diagnostic",
                "agent-remediation",
                new TaskStatus.Working(),
                Instant.now(),
                Instant.now(),
                "INC-101",
                "mock-target-app",
                DiagnosticReport.of("NPE", "PaymentProcessor.java", 42, "Null account", 0.95),
                Optional.empty(),
                Optional.empty()
        );
        store.put(task1);

        // 2. Task with remediation
        TaskId idWithRemediation = TaskId.generate();
        CandidateRemediation remediation = CandidateRemediation.of(
                "fix/INC-102",
                "diff --git a/PaymentProcessor.java",
                SandboxTestResult.passed(5, 120)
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
                DiagnosticReport.of("NPE", "PaymentProcessor.java", 42, "Null account", 0.95),
                Optional.of(remediation),
                Optional.empty()
        );
        store.put(task2);

        // Act (When)
        List<RemediationItem> items = queryService.listRemediations();

        // Assert (Then)
        assertThat(items).hasSize(1);
        RemediationItem item = items.getFirst();
        assertThat(item.taskId()).isEqualTo(idWithRemediation.toString());
        assertThat(item.gitBranch()).isEqualTo("fix/INC-102");
        assertThat(item.diff()).isEqualTo("diff --git a/PaymentProcessor.java");
        assertThat(item.testsRun()).isEqualTo(5);
        assertThat(item.failures()).isEqualTo(0);
        assertThat(item.errors()).isEqualTo(0);
        assertThat(item.executionTimeMs()).isEqualTo(120);
    }
}
