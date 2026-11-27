package info.touret.observabilityagent.sentinel.domain.port.inbound;

import info.touret.observabilityagent.sentinel.domain.model.IncidentTask;

import java.util.Optional;

public interface IngestTelemetryUseCase {

    enum IngestionOutcome {
        TASK_SUBMITTED,
        DROPPED_ALREADY_ACTIVE,
        NORMAL_LOG_IGNORED
    }

    record IngestionResult(IngestionOutcome outcome, Optional<IncidentTask> task) {}

    IngestionResult ingestLog(String service, String logMessage);
}
