package info.touret.observabilityagent.sentinel.domain.model;

/**
 * Value Object capturing Prometheus telemetry metrics at a specific observation point.
 * <p>This object is immutable and unconditionally thread-safe.</p>
 *
 * @param errorRate observed error rate ratio between 0.0 and 1.0
 * @param p99LatencyMs observed 99th percentile latency in milliseconds
 */
public record MetricsSnapshot(double errorRate, long p99LatencyMs) {

    public MetricsSnapshot {
        if (errorRate < 0.0 || errorRate > 1.0) {
            throw new IllegalArgumentException("errorRate must be between 0.0 and 1.0");
        }
        if (p99LatencyMs < 0) {
            throw new IllegalArgumentException("p99LatencyMs must be greater than or equal to 0");
        }
    }

    /**
     * Creates an empty/baseline metrics snapshot with zero error rate and zero latency.
     *
     * @return baseline metrics snapshot
     */
    public static MetricsSnapshot empty() {
        return new MetricsSnapshot(0.0, 0);
    }

    /**
     * Predicate evaluating whether observed metrics represent an outage or high degradation.
     *
     * @return {@code true} if errorRate exceeds 0.05 or latency exceeds 2000ms; {@code false} otherwise
     */
    public boolean isDegraded() {
        return errorRate > 0.05 || p99LatencyMs > 2000;
    }
}
