package info.touret.observabilityagent.sentinel.domain.port.outbound;

import info.touret.observabilityagent.sentinel.domain.model.MetricsSnapshot;

/**
 * Outbound port to query metrics from Prometheus.
 */
public interface PrometheusMetricsPort {

    /**
     * Queries current error rate and p99 latency metrics for a service.
     *
     * @param service target service name
     * @return captured MetricsSnapshot
     */
    MetricsSnapshot queryCurrentMetrics(String service);
}
