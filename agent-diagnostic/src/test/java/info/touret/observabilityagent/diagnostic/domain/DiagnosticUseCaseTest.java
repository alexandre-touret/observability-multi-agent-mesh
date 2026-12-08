package info.touret.observabilityagent.diagnostic.domain;

import info.touret.observabilityagent.diagnostic.application.usecase.PerformDiagnosisUseCaseImpl;
import info.touret.observabilityagent.diagnostic.domain.exception.DiagnosisException;
import info.touret.observabilityagent.diagnostic.domain.model.DiagnosticReport;
import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;
import info.touret.observabilityagent.diagnostic.domain.model.TaskId;
import info.touret.observabilityagent.diagnostic.domain.model.TaskStatus;
import info.touret.observabilityagent.diagnostic.domain.model.TelemetrySnapshot;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class DiagnosticUseCaseTest {

    @Test
    void should_diagnose_incident_and_transition_to_working_when_llm_succeeds() {
        // Arrange (Given)
        PerformDiagnosisUseCaseImpl useCase = new PerformDiagnosisUseCaseImpl(
                telemetry -> DiagnosticReport.of(
                        "NullPointerException in PaymentProcessor",
                        "src/main/java/info/touret/mock/PaymentProcessor.java",
                        42,
                        "account is null",
                        0.98
                ),
                ignored -> {}
        );
        IncidentTask task = createSampleTask();

        // Act (When)
        IncidentTask diagnosed = useCase.diagnose(task);

        // Assert (Then)
        assertThat(diagnosed.status().name()).isEqualTo("WORKING");
        assertThat(diagnosed.status()).isInstanceOf(TaskStatus.Working.class);
        assertThat(diagnosed.diagnosis()).isPresent();
        assertThat(diagnosed.diagnosis().get().affectedFile()).isEqualTo("src/main/java/info/touret/mock/PaymentProcessor.java");
        assertThat(diagnosed.diagnosis().get().affectedLine()).isEqualTo(42);
        assertThat(diagnosed.targetAgent()).isEqualTo("agent-remediation");
        assertThat(useCase.getTask(task.taskId().toString())).contains(diagnosed);
    }

    @Test
    void should_transition_to_failed_when_llm_throws_diagnosis_exception() {
        // Arrange (Given)
        PerformDiagnosisUseCaseImpl useCase = new PerformDiagnosisUseCaseImpl(
                telemetry -> {
                    throw new DiagnosisException("LLM analysis failed");
                },
                ignored -> {}
        );
        IncidentTask task = createSampleTask();

        // Act (When)
        IncidentTask failed = useCase.diagnose(task);

        // Assert (Then)
        assertThat(failed.status().name()).isEqualTo("FAILED");
        assertThat(failed.status()).isInstanceOf(TaskStatus.Failed.class);
        assertThat(((TaskStatus.Failed) failed.status()).errorLog()).isEqualTo("LLM analysis failed");
        assertThat(failed.diagnosis()).isEmpty();
    }

    @Test
    void should_handle_unexpected_runtime_exception_gracefully() {
        // Arrange (Given)
        PerformDiagnosisUseCaseImpl useCase = new PerformDiagnosisUseCaseImpl(
                telemetry -> {
                    throw new IllegalStateException("Connection timed out");
                },
                ignored -> {}
        );
        IncidentTask task = createSampleTask();

        // Act (When)
        IncidentTask failed = useCase.diagnose(task);

        // Assert (Then)
        assertThat(failed.status().name()).isEqualTo("FAILED");
        assertThat(failed.status()).isInstanceOf(TaskStatus.Failed.class);
        assertThat(((TaskStatus.Failed) failed.status()).errorLog()).contains("Connection timed out");
        assertThat(failed.diagnosis()).isEmpty();
    }

    private IncidentTask createSampleTask() {
        TelemetrySnapshot snapshot = new TelemetrySnapshot(
                "INC-1234",
                "mock-target-app",
                List.of("NullPointerException on line 42"),
                "2026-11-26 [ERROR] NullPointerException",
                0.25,
                900
        );

        return IncidentTask.submitted(
                TaskId.fromString("11111111-1111-1111-1111-111111111111"),
                "agent-sentinel",
                "agent-diagnostic",
                snapshot
        );
    }
}
