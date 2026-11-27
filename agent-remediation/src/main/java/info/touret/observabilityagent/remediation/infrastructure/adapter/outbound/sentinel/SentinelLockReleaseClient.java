package info.touret.observabilityagent.remediation.infrastructure.adapter.outbound.sentinel;

import com.fasterxml.jackson.databind.ObjectMapper;
import info.touret.observabilityagent.remediation.domain.port.outbound.SentinelLockReleasePort;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

@ApplicationScoped
public class SentinelLockReleaseClient implements SentinelLockReleasePort {

    private final String sentinelUrl;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public SentinelLockReleaseClient(
            @ConfigProperty(name = "sentinel.agent.url", defaultValue = "http://localhost:8081") String sentinelUrl,
            ObjectMapper objectMapper) {
        this.sentinelUrl = sentinelUrl;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    }

    @Override
    public void releaseLock(String taskId) {
        try {
            String json = objectMapper.writeValueAsString(Map.of("taskId", taskId != null ? taskId : ""));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(sentinelUrl + "/api/sentinel/lock/release"))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(4))
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            httpClient.sendAsync(request, HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignored) {
            // Non-blocking lock release
        }
    }
}
