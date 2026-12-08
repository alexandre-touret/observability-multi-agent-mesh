package info.touret.observabilityagent.sentinel.infrastructure.scheduler;

import info.touret.observabilityagent.sentinel.domain.port.inbound.IngestTelemetryUseCase;
import info.touret.observabilityagent.sentinel.domain.port.outbound.LokiLogsPort;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@ApplicationScoped
public final class TelemetryPollingScheduler {

    private final LokiLogsPort lokiLogsPort;
    private final IngestTelemetryUseCase ingestTelemetryUseCase;

    public TelemetryPollingScheduler(LokiLogsPort lokiLogsPort, IngestTelemetryUseCase ingestTelemetryUseCase) {
        this.lokiLogsPort = lokiLogsPort;
        this.ingestTelemetryUseCase = ingestTelemetryUseCase;
    }

    @Scheduled(every = "10s", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void pollLoki() {
        if (lokiLogsPort == null) {
            return;
        }
        List<String> logs = lokiLogsPort.queryRecentLogs("mock-target-app", 10);
        for (String logLine : logs) {
            if (logLine != null && logLine.contains("ERROR")) {
                ingestTelemetryUseCase.ingestLog("mock-target-app", logLine);
            }
        }
    }
}
