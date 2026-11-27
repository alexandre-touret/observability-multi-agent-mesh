package info.touret.observabilityagent.diagnostic.domain.model;

import java.util.List;
import java.util.Objects;

public record TelemetrySnapshot(
        String incidentId,
        String service,
        List<String> symptoms,
        String logSnippet,
        double errorRate,
        long p99LatencyMs
) {
    public TelemetrySnapshot {
        Objects.requireNonNull(incidentId, "incidentId must not be null");
        Objects.requireNonNull(service, "service must not be null");
        Objects.requireNonNull(symptoms, "symptoms must not be null");
        if (symptoms.isEmpty()) {
            throw new IllegalArgumentException("symptoms must not be empty");
        }
        Objects.requireNonNull(logSnippet, "logSnippet must not be null");
    }
}
