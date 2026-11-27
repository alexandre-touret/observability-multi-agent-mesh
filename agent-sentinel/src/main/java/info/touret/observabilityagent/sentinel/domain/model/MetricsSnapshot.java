package info.touret.observabilityagent.sentinel.domain.model;

public record MetricsSnapshot(double errorRate, long p99LatencyMs) {

    public MetricsSnapshot {
        if (errorRate < 0.0 || errorRate > 1.0) {
            throw new IllegalArgumentException("errorRate must be between 0.0 and 1.0");
        }
        if (p99LatencyMs < 0) {
            throw new IllegalArgumentException("p99LatencyMs must be greater than or equal to 0");
        }
    }

    public static MetricsSnapshot empty() {
        return new MetricsSnapshot(0.0, 0);
    }
}
