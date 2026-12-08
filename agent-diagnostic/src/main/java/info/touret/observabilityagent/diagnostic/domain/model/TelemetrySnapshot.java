package info.touret.observabilityagent.diagnostic.domain.model;

import java.util.List;
import java.util.Objects;

/**
 * Immutable Value Object containing telemetry observations associated with an incident.
 * <p>This object is immutable and unconditionally thread-safe.</p>
 *
 * @param incidentId identifier of the incident (e.g. INC-8492)
 * @param service name of the impacted service
 * @param symptoms list of observable symptoms
 * @param logSnippet representative log excerpt illustrating the error
 * @param errorRate observed error rate between 0.0 and 1.0
 * @param p99LatencyMs observed 99th percentile latency in milliseconds
 */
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
        symptoms = List.copyOf(symptoms);
        Objects.requireNonNull(logSnippet, "logSnippet must not be null");
        if (errorRate < 0.0 || errorRate > 1.0) {
            throw new IllegalArgumentException("errorRate must be between 0.0 and 1.0");
        }
        if (p99LatencyMs < 0) {
            throw new IllegalArgumentException("p99LatencyMs must be non-negative");
        }
    }

    /**
     * Predicate indicating whether the observed error rate exceeds the normal threshold (> 0.05).
     *
     * @return {@code true} if degraded; {@code false} otherwise
     */
    public boolean isErrorRateElevated() {
        return errorRate > 0.05;
    }
}
