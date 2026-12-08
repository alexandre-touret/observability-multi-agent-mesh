package info.touret.observabilityagent.sentinel.infrastructure.adapter.outbound.a2a;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import info.touret.observabilityagent.sentinel.domain.model.IncidentTask;
import info.touret.observabilityagent.sentinel.domain.port.outbound.A2aTaskDispatcherPort;
import jakarta.enterprise.context.ApplicationScoped;
import org.a2aproject.sdk.A2A;
import org.a2aproject.sdk.client.Client;
import org.a2aproject.sdk.client.MessageEvent;
import org.a2aproject.sdk.client.TaskEvent;
import org.a2aproject.sdk.client.transport.rest.RestTransport;
import org.a2aproject.sdk.client.transport.rest.RestTransportConfigBuilder;
import org.a2aproject.sdk.spec.A2AError;
import org.a2aproject.sdk.spec.A2AException;
import org.a2aproject.sdk.spec.AgentCard;
import org.a2aproject.sdk.spec.Message;
import org.a2aproject.sdk.spec.TextPart;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@ApplicationScoped
public final class A2aDiagnosticClientAdapter implements A2aTaskDispatcherPort {

    private static final Logger LOG = LoggerFactory.getLogger(A2aDiagnosticClientAdapter.class);

    private final String diagnosticAgentUrl;
    private final ObjectMapper objectMapper;
    private volatile Client a2aClient;

    public A2aDiagnosticClientAdapter(
            @ConfigProperty(name = "diagnostic.agent.url", defaultValue = "http://localhost:8082") String diagnosticAgentUrl,
            ObjectMapper objectMapper) {
        this.diagnosticAgentUrl = diagnosticAgentUrl;
        this.objectMapper = objectMapper;
    }

    private synchronized Client getOrInitClient() {
        if (a2aClient == null) {
            try {
                AgentCard card = A2A.getAgentCard(diagnosticAgentUrl);
                this.a2aClient = Client.builder(card)
                        .withTransport(RestTransport.class, new RestTransportConfigBuilder())
                        .build();
            } catch (A2AError | A2AException e) {
                LOG.warn("Failed to retrieve AgentCard from {}: {}", diagnosticAgentUrl, e.getMessage());
            }
        }
        return a2aClient;
    }

    @Override
    public boolean dispatch(IncidentTask task) {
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
            Message message = Message.builder()
                    .role(Message.Role.ROLE_USER)
                    .parts(List.of(new TextPart(json)))
                    .build();

            LOG.info("Broadcasting task to Diagnostic agent via A2A: taskId={}, incidentId={}, service={}, sourceAgent={}, targetAgent={}",
                    task.taskId(),
                    task.payload().incidentId(),
                    task.payload().service(),
                    task.sourceAgent().name(),
                    task.targetAgent().name());

            int maxRetries = 3;
            for (int attempt = 1; attempt <= maxRetries; attempt++) {
                try {
                    Client client = getOrInitClient();
                    if (client != null) {
                        CompletableFuture<Boolean> future = new CompletableFuture<>();
                        client.sendMessage(
                                message,
                                List.of((event, card) -> {
                                    if (event instanceof TaskEvent || event instanceof MessageEvent) {
                                        future.complete(true);
                                    }
                                }),
                                future::completeExceptionally,
                                null
                        );
                        future.get(10, TimeUnit.SECONDS);
                        LOG.info("Task {} successfully accepted by Diagnostic agent via A2A", task.taskId());
                        return true;
                    }
                } catch (A2AError | A2AException | ExecutionException | TimeoutException e) {
                    LOG.warn("Attempt {}/{} failed to dispatch via A2A SDK to {}: {}",
                            attempt, maxRetries, diagnosticAgentUrl, e.getMessage());
                    this.a2aClient = null; // reset to re-resolve card
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    LOG.warn("Interrupted while waiting for Diagnostic agent response via A2A");
                    break;
                }

                if (attempt < maxRetries) {
                    try {
                        Thread.sleep(500);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }

            LOG.error("Failed to dispatch task {} to Diagnostic agent at {} via A2A after {} attempts",
                    task.taskId(), diagnosticAgentUrl, maxRetries);
            return false;
        } catch (JsonProcessingException e) {
            LOG.error("Unexpected error serializing task {} for A2A dispatch: {}", task.taskId(), e.getMessage());
            return false;
        }
    }
}
