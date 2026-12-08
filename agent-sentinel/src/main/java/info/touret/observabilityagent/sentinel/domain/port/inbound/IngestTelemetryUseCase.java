package info.touret.observabilityagent.sentinel.domain.port.inbound;

import info.touret.observabilityagent.sentinel.domain.model.IncidentTask;

import java.util.Optional;

/**
 * Inbound port providing log stream ingestion and incident detection.
 */
public interface IngestTelemetryUseCase {

    enum IngestionOutcome {
        TASK_SUBMITTED,
        DROPPED_ALREADY_ACTIVE,
        NORMAL_LOG_IGNORED
    }

    record IngestionResult(IngestionOutcome outcome, Optional<IncidentTask> task) {}

    /**
     * Ingests a single log message, evaluates anomaly triggers, and creates an incident task if required.
     *
     * @param service originating service name
     * @param logMessage raw log line
     * @return result indicating action taken and optional generated task
     */
    IngestionResult ingestLog(String service, String logMessage);
}
