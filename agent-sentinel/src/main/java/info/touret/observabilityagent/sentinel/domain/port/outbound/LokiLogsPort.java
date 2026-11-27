package info.touret.observabilityagent.sentinel.domain.port.outbound;

import java.util.List;

public interface LokiLogsPort {

    List<String> queryRecentLogs(String service, int limit);
}
