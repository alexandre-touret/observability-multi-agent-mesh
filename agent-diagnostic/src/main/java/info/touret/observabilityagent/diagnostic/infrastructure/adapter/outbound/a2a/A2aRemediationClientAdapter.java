package info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.a2a;

import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;
import info.touret.observabilityagent.diagnostic.domain.port.outbound.A2aRemediationDispatcherPort;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Objects;

/**
 * Outbound A2A client adapter to dispatch diagnosed tasks to agent-remediation.
 */
@ApplicationScoped
public final class A2aRemediationClientAdapter implements A2aRemediationDispatcherPort {

    private static final Logger LOG = LoggerFactory.getLogger(A2aRemediationClientAdapter.class);

    private final String remediationUrl;
    private final HttpClient httpClient;

    public A2aRemediationClientAdapter(
            @ConfigProperty(name = "agent.remediation.url", defaultValue = "http://localhost:8083") String remediationUrl) {
        this.remediationUrl = remediationUrl;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
    }

    @Override
    public void dispatchToRemediation(IncidentTask diagnosedTask) {
        Objects.requireNonNull(diagnosedTask, "diagnosedTask must not be null");
        LOG.info("Dispatching task {} to remediation agent at {}", diagnosedTask.taskId(), remediationUrl);

        try {
            String jsonPayload = serializeTask(diagnosedTask);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(remediationUrl + "/api/remediation/tasks"))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(5))
                    .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                LOG.info("Task {} dispatched successfully to remediation: HTTP {}", diagnosedTask.taskId(), response.statusCode());
            } else {
                LOG.warn("Remediation service returned HTTP {} for task {}", response.statusCode(), diagnosedTask.taskId());
            }
        } catch (Exception e) {
            LOG.warn("Could not dispatch task {} to remediation agent (offline or unavailable): {}",
                    diagnosedTask.taskId(), e.getMessage());
        }
    }

    private String serializeTask(IncidentTask task) {
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"taskId\":\"").append(task.taskId()).append("\",");
        sb.append("\"sourceAgent\":\"").append(escapeJson(task.sourceAgent())).append("\",");
        sb.append("\"targetAgent\":\"").append(escapeJson(task.targetAgent())).append("\",");
        sb.append("\"status\":\"").append(task.status().name()).append("\",");
        sb.append("\"incidentId\":\"").append(escapeJson(task.payload().incidentId())).append("\",");
        sb.append("\"service\":\"").append(escapeJson(task.payload().service())).append("\",");

        task.diagnosis().ifPresent(d -> {
            sb.append("\"diagnosis\":{");
            sb.append("\"rootCauseSummary\":\"").append(escapeJson(d.rootCauseSummary())).append("\",");
            sb.append("\"affectedFile\":\"").append(escapeJson(d.affectedFile())).append("\",");
            sb.append("\"affectedLine\":").append(d.affectedLine()).append(",");
            sb.append("\"failureMechanism\":\"").append(escapeJson(d.failureMechanism())).append("\",");
            sb.append("\"confidenceScore\":").append(d.confidenceScore());
            sb.append("},");
        });

        sb.append("\"payload\":{");
        sb.append("\"incidentId\":\"").append(escapeJson(task.payload().incidentId())).append("\",");
        sb.append("\"service\":\"").append(escapeJson(task.payload().service())).append("\",");
        sb.append("\"errorRate\":").append(task.payload().errorRate()).append(",");
        sb.append("\"p99LatencyMs\":").append(task.payload().p99LatencyMs());
        sb.append("}");

        sb.append("}");
        return sb.toString();
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\"", "\\\"").replace("\n", " ");
    }
}
