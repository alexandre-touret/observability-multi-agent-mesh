package info.touret.observabilityagent.sentinel.infrastructure.adapter.outbound.a2a;

import com.fasterxml.jackson.databind.ObjectMapper;
import info.touret.observabilityagent.sentinel.domain.model.IncidentTask;
import info.touret.observabilityagent.sentinel.domain.port.outbound.A2aTaskDispatcherPort;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

@ApplicationScoped
public class A2aDiagnosticClientAdapter implements A2aTaskDispatcherPort {

    private final String diagnosticAgentUrl;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public A2aDiagnosticClientAdapter(
            @ConfigProperty(name = "diagnostic.agent.url", defaultValue = "http://localhost:8082") String diagnosticAgentUrl,
            ObjectMapper objectMapper) {
        this.diagnosticAgentUrl = diagnosticAgentUrl;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(4))
                .build();
    }

    @Override
    public void dispatch(IncidentTask task) {
        try {
            Map<String, Object> payloadMap = Map.of(
                    "taskId", task.taskId().toString(),
                    "sourceAgent", task.sourceAgent().name(),
                    "targetAgent", task.targetAgent().name(),
                    "status", task.status().name(),
                    "createdAt", task.createdAt().toString(),
                    "updatedAt", task.updatedAt().toString(),
                    "payload", Map.of(
                            "incidentId", task.payload().incidentId(),
                            "service", task.payload().service(),
                            "symptoms", task.payload().symptoms(),
                            "logSnippet", task.payload().logSnippet(),
                            "metricsSnapshot", Map.of(
                                    "errorRate", task.payload().metricsSnapshot().errorRate(),
                                    "p99LatencyMs", task.payload().metricsSnapshot().p99LatencyMs()
                            )
                    )
            );

            String json = objectMapper.writeValueAsString(payloadMap);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(diagnosticAgentUrl + "/api/diagnostic/tasks"))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            // Fire and forget or async send
            httpClient.sendAsync(request, HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignored) {
            // Non-blocking dispatch failure handling
        }
    }
}
