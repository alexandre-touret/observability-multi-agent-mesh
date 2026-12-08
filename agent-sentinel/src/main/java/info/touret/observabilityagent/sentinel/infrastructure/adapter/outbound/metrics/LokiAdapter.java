package info.touret.observabilityagent.sentinel.infrastructure.adapter.outbound.metrics;

import info.touret.observabilityagent.sentinel.domain.port.outbound.LokiLogsPort;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collections;
import java.util.List;

@ApplicationScoped
public final class LokiAdapter implements LokiLogsPort {

    private final String lokiUrl;
    private final HttpClient httpClient;

    public LokiAdapter(@ConfigProperty(name = "loki.url", defaultValue = "http://localhost:3100") String lokiUrl) {
        this.lokiUrl = lokiUrl;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
    }

    @Override
    public List<String> queryRecentLogs(String service, int limit) {
        try {
            String query = "{service=\"" + service + "\"}";
            String endpoint = lokiUrl + "/loki/api/v1/query_range?query=" + java.net.URLEncoder.encode(query, java.nio.charset.StandardCharsets.UTF_8)
                    + "&limit=" + limit;

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                // In a simplified lightweight parser, return response lines
                return List.of(response.body());
            }
        } catch (IOException ignored) {
            // Non-blocking fallback for resilience
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return Collections.emptyList();
    }
}
