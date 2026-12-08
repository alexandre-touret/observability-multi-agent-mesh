package info.touret.observabilityagent.sentinel.domain;

import info.touret.observabilityagent.sentinel.application.usecase.TelemetryDetectionUseCaseImpl;
import info.touret.observabilityagent.sentinel.domain.model.MetricsSnapshot;
import info.touret.observabilityagent.sentinel.domain.model.TaskId;
import info.touret.observabilityagent.sentinel.domain.port.inbound.IngestTelemetryUseCase;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IncidentDetectionTest {

    @Test
    void should_trigger_incident_when_log_contains_error_keyword() {
        // Arrange (Given)
        TelemetryDetectionUseCaseImpl useCase = new TelemetryDetectionUseCaseImpl(
                svc -> new MetricsSnapshot(0.42, 1200),
                task -> true
        );

        // Act (When)
        IngestTelemetryUseCase.IngestionResult result = useCase.ingestLog(
                "mock-target-app",
                "2026-11-26 10:00:00 [ERROR] NullPointerException in PaymentProcessor.java:42"
        );

        // Assert (Then)
        assertThat(result.outcome()).isEqualTo(IngestTelemetryUseCase.IngestionOutcome.TASK_SUBMITTED);
        assertThat(result.task()).isPresent();
        assertThat(result.task().get().payload().service()).isEqualTo("mock-target-app");
        assertThat(useCase.getStatus().activeIncident()).isTrue();
    }

    @Test
    void should_ignore_normal_log_entries_without_error() {
        // Arrange (Given)
        TelemetryDetectionUseCaseImpl useCase = new TelemetryDetectionUseCaseImpl(
                svc -> MetricsSnapshot.empty(),
                task -> true
        );

        // Act (When)
        IngestTelemetryUseCase.IngestionResult result = useCase.ingestLog(
                "mock-target-app",
                "2026-11-26 10:00:00 [INFO] Payment completed successfully"
        );

        // Assert (Then)
        assertThat(result.outcome()).isEqualTo(IngestTelemetryUseCase.IngestionOutcome.NORMAL_LOG_IGNORED);
        assertThat(result.task()).isEmpty();
        assertThat(useCase.getStatus().activeIncident()).isFalse();
    }

    @Test
    void should_drop_new_triggers_when_incident_is_already_active() {
        // Arrange (Given)
        TelemetryDetectionUseCaseImpl useCase = new TelemetryDetectionUseCaseImpl(
                svc -> new MetricsSnapshot(0.10, 500),
                task -> true
        );

        // Act & Assert First error
        useCase.ingestLog("mock-target-app", "2026-11-26 10:00:00 [ERROR] Crash 1");
        assertThat(useCase.getStatus().activeIncident()).isTrue();
        TaskId activeTaskId = useCase.getStatus().activeTaskId().orElseThrow();

        // Act & Assert Second error while first is active
        IngestTelemetryUseCase.IngestionResult secondResult = useCase.ingestLog(
                "mock-target-app",
                "2026-11-26 10:00:01 [ERROR] Crash 2"
        );
        assertThat(secondResult.outcome()).isEqualTo(IngestTelemetryUseCase.IngestionOutcome.DROPPED_ALREADY_ACTIVE);

        // Act: Release lock
        useCase.releaseLock(activeTaskId);
        assertThat(useCase.getStatus().activeIncident()).isFalse();

        // Act & Assert: Third error succeeds after lock release
        IngestTelemetryUseCase.IngestionResult thirdResult = useCase.ingestLog(
                "mock-target-app",
                "2026-11-26 10:00:02 [ERROR] Crash 3"
        );
        assertThat(thirdResult.outcome()).isEqualTo(IngestTelemetryUseCase.IngestionOutcome.TASK_SUBMITTED);
    }
}
