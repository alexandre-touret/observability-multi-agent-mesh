package info.touret.observabilityagent.sentinel.domain.model;

import java.util.List;
import java.util.Objects;

public record TelemetrySnapshot(
        String incidentId,
        String service,
        List<String> symptoms,
        String logSnippet,
        MetricsSnapshot metricsSnapshot
) {
    public TelemetrySnapshot {
        Objects.requireNonNull(incidentId, "incidentId must not be null");
        Objects.requireNonNull(service, "service must not be null");
        Objects.requireNonNull(symptoms, "symptoms must not be null");
        if (symptoms.isEmpty()) {
            throw new IllegalArgumentException("symptoms must contain at least one symptom");
        }
        Objects.requireNonNull(logSnippet, "logSnippet must not be null");
        if (logSnippet.isBlank()) {
            throw new IllegalArgumentException("logSnippet must not be blank");
        }
        if (metricsSnapshot == null) {
            metricsSnapshot = MetricsSnapshot.empty();
        }
    }
}
