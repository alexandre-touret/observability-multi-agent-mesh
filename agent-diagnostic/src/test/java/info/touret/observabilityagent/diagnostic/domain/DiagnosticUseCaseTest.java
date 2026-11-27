package info.touret.observabilityagent.diagnostic.domain;

import info.touret.observabilityagent.diagnostic.application.usecase.PerformDiagnosisUseCaseImpl;
import info.touret.observabilityagent.diagnostic.domain.model.DiagnosticReport;
import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;
import info.touret.observabilityagent.diagnostic.domain.model.TaskId;
import info.touret.observabilityagent.diagnostic.domain.model.TaskStatus;
import info.touret.observabilityagent.diagnostic.domain.model.TelemetrySnapshot;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DiagnosticUseCaseTest {

    @Test
    void shouldDiagnoseIncidentAndTransitionToWorking() {
        PerformDiagnosisUseCaseImpl useCase = new PerformDiagnosisUseCaseImpl(
                telemetry -> new DiagnosticReport(
                        "NullPointerException in PaymentProcessor",
                        "src/main/java/info/touret/mock/PaymentProcessor.java",
                        42,
                        "account is null",
                        0.98
                ),
                ignored -> {}
        );

        TelemetrySnapshot snapshot = new TelemetrySnapshot(
                "INC-1234",
                "mock-target-app",
                List.of("NullPointerException on line 42"),
                "2026-11-26 [ERROR] NullPointerException",
                0.25,
                900
        );

        IncidentTask task = new IncidentTask(
                TaskId.fromString("11111111-1111-1111-1111-111111111111"),
                "agent-sentinel",
                "agent-diagnostic",
                new TaskStatus.Submitted(),
                Instant.now(),
                Instant.now(),
                snapshot,
                Optional.empty()
        );

        IncidentTask diagnosed = useCase.diagnose(task);

        assertEquals("WORKING", diagnosed.status().name());
        assertTrue(diagnosed.diagnosis().isPresent());
        assertEquals("src/main/java/info/touret/mock/PaymentProcessor.java", diagnosed.diagnosis().get().affectedFile());
        assertEquals(42, diagnosed.diagnosis().get().affectedLine());
        assertEquals("agent-remediation", diagnosed.targetAgent());
    }
}
