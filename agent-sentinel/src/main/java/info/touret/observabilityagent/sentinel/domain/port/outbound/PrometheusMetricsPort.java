package info.touret.observabilityagent.sentinel.domain.port.outbound;

import info.touret.observabilityagent.sentinel.domain.model.MetricsSnapshot;

public interface PrometheusMetricsPort {

    MetricsSnapshot queryCurrentMetrics(String service);
}
