package info.touret.observabilityagent.sentinel.domain;

import info.touret.observabilityagent.sentinel.application.usecase.TelemetryDetectionUseCaseImpl;
import info.touret.observabilityagent.sentinel.domain.model.MetricsSnapshot;
import info.touret.observabilityagent.sentinel.domain.model.TaskId;
import info.touret.observabilityagent.sentinel.domain.port.inbound.IngestTelemetryUseCase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IncidentDetectionTest {

    @Test
    void shouldTriggerIncidentWhenLogErrorKeywordPresent() {
        TelemetryDetectionUseCaseImpl useCase = new TelemetryDetectionUseCaseImpl(
                svc -> new MetricsSnapshot(0.42, 1200),
                task -> true
        );

        IngestTelemetryUseCase.IngestionResult result = useCase.ingestLog(
                "mock-target-app",
                "2026-11-26 10:00:00 [ERROR] NullPointerException in PaymentProcessor.java:42"
        );

        assertEquals(IngestTelemetryUseCase.IngestionOutcome.TASK_SUBMITTED, result.outcome());
        assertTrue(result.task().isPresent());
        assertEquals("mock-target-app", result.task().get().payload().service());
        assertTrue(useCase.getStatus().activeIncident());
    }

    @Test
    void shouldIgnoreNormalLogEntriesWithoutError() {
        TelemetryDetectionUseCaseImpl useCase = new TelemetryDetectionUseCaseImpl(
                svc -> MetricsSnapshot.empty(),
                task -> true
        );

        IngestTelemetryUseCase.IngestionResult result = useCase.ingestLog(
                "mock-target-app",
                "2026-11-26 10:00:00 [INFO] Payment completed successfully"
        );

        assertEquals(IngestTelemetryUseCase.IngestionOutcome.NORMAL_LOG_IGNORED, result.outcome());
        assertTrue(result.task().isEmpty());
        assertFalse(useCase.getStatus().activeIncident());
    }

    @Test
    void shouldDropNewTriggersWhenIncidentIsAlreadyActive() {
        TelemetryDetectionUseCaseImpl useCase = new TelemetryDetectionUseCaseImpl(
                svc -> new MetricsSnapshot(0.10, 500),
                task -> true
        );

        // First error
        useCase.ingestLog("mock-target-app", "2026-11-26 10:00:00 [ERROR] Crash 1");
        assertTrue(useCase.getStatus().activeIncident());
        TaskId activeTaskId = useCase.getStatus().activeTaskId().orElseThrow();

        // Second error while first is active
        IngestTelemetryUseCase.IngestionResult secondResult = useCase.ingestLog(
                "mock-target-app",
                "2026-11-26 10:00:01 [ERROR] Crash 2"
        );
        assertEquals(IngestTelemetryUseCase.IngestionOutcome.DROPPED_ALREADY_ACTIVE, secondResult.outcome());

        // Release lock
        useCase.releaseLock(activeTaskId);
        assertFalse(useCase.getStatus().activeIncident());

        // Now third error succeeds
        IngestTelemetryUseCase.IngestionResult thirdResult = useCase.ingestLog(
                "mock-target-app",
                "2026-11-26 10:00:02 [ERROR] Crash 3"
        );
        assertEquals(IngestTelemetryUseCase.IngestionOutcome.TASK_SUBMITTED, thirdResult.outcome());
    }
}
