package info.touret.observabilityagent.sentinel.domain.model;

import java.util.List;
import java.util.Objects;

/**
 * Value Object combining log symptoms and Prometheus metrics at incident creation.
 * <p>This object is immutable and unconditionally thread-safe.</p>
 *
 * @param incidentId unique incident identifier (e.g. INC-8492)
 * @param service impacted service name
 * @param symptoms observable list of symptoms
 * @param logSnippet log excerpt exhibiting the anomaly
 * @param metricsSnapshot captured Prometheus metrics
 */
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
        symptoms = List.copyOf(symptoms);
        Objects.requireNonNull(logSnippet, "logSnippet must not be null");
        Objects.requireNonNull(metricsSnapshot, "metricsSnapshot must not be null");
    }
}
