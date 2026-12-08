package info.touret.observabilityagent.remediation.infrastructure.adapter.outbound.sentinel;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import info.touret.observabilityagent.remediation.domain.port.outbound.SentinelLockReleasePort;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

@ApplicationScoped
public final class SentinelLockReleaseClient implements SentinelLockReleasePort {

    private static final Logger LOG = LoggerFactory.getLogger(SentinelLockReleaseClient.class);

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
            String endpoint = sentinelUrl + "/api/sentinel/lock/release";
            LOG.info("Broadcasting lock release notification to Sentinel agent: taskId={}, endpoint={}", taskId, endpoint);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(4))
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                LOG.info("Successfully notified Sentinel to release lock for task {}", taskId);
            } else {
                LOG.warn("Sentinel returned HTTP {} when releasing lock: {}", response.statusCode(), response.body());
            }
        } catch (JsonProcessingException e) {
            LOG.error("Failed to serialize lock release request for task {}: {}", taskId, e.getMessage());
        } catch (IOException e) {
            LOG.warn("Failed to communicate lock release to Sentinel at {}: {}", sentinelUrl, e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LOG.warn("Interrupted while communicating lock release to Sentinel for task {}", taskId);
        }
    }
}
