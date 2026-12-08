package info.touret.observabilityagent.sentinel.domain.port.outbound;

import java.util.List;

/**
 * Outbound port to query log streams from Grafana Loki.
 */
public interface LokiLogsPort {

    /**
     * Queries recent logs for a given service.
     *
     * @param service target service name
     * @param limit maximum lines to retrieve
     * @return unmodifiable list of log lines
     */
    List<String> queryRecentLogs(String service, int limit);
}
