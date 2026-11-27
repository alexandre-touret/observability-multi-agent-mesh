package info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.a2a;

import com.fasterxml.jackson.databind.ObjectMapper;
import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;
import info.touret.observabilityagent.diagnostic.domain.port.outbound.A2aRemediationDispatcherPort;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@ApplicationScoped
public class A2aRemediationClientAdapter implements A2aRemediationDispatcherPort {

    private final String remediationAgentUrl;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public A2aRemediationClientAdapter(
            @ConfigProperty(name = "remediation.agent.url", defaultValue = "http://localhost:8083") String remediationAgentUrl,
            ObjectMapper objectMapper) {
        this.remediationAgentUrl = remediationAgentUrl;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(4))
                .build();
    }

    @Override
    public void dispatchToRemediation(IncidentTask diagnosedTask) {
        try {
            Map<String, Object> payloadMap = new HashMap<>();
            payloadMap.put("taskId", diagnosedTask.taskId().toString());
            payloadMap.put("sourceAgent", diagnosedTask.sourceAgent());
            payloadMap.put("targetAgent", diagnosedTask.targetAgent());
            payloadMap.put("status", diagnosedTask.status().name());
            payloadMap.put("createdAt", diagnosedTask.createdAt().toString());
            payloadMap.put("updatedAt", diagnosedTask.updatedAt().toString());
            payloadMap.put("payload", Map.of(
                    "incidentId", diagnosedTask.payload().incidentId(),
                    "service", diagnosedTask.payload().service(),
                    "symptoms", diagnosedTask.payload().symptoms(),
                    "logSnippet", diagnosedTask.payload().logSnippet(),
                    "metricsSnapshot", Map.of(
                            "errorRate", diagnosedTask.payload().errorRate(),
                            "p99LatencyMs", diagnosedTask.payload().p99LatencyMs()
                    )
            ));

            diagnosedTask.diagnosis().ifPresent(report -> payloadMap.put("diagnosis", Map.of(
                    "rootCauseSummary", report.rootCauseSummary(),
                    "affectedFile", report.affectedFile(),
                    "affectedLine", report.affectedLine(),
                    "failureMechanism", report.failureMechanism(),
                    "confidenceScore", report.confidenceScore()
            )));

            String json = objectMapper.writeValueAsString(payloadMap);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(remediationAgentUrl + "/api/remediation/tasks"))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            httpClient.sendAsync(request, HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignored) {
            // Non-blocking dispatch resilience
        }
    }
}
