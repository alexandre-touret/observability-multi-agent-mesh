package info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.a2a;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;
import info.touret.observabilityagent.diagnostic.domain.port.outbound.A2aRemediationDispatcherPort;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@ApplicationScoped
public class A2aRemediationClientAdapter implements A2aRemediationDispatcherPort {

    private static final Logger LOG = LoggerFactory.getLogger(A2aRemediationClientAdapter.class);

    private final String remediationAgentUrl;
    private final ObjectMapper objectMapper;
    private volatile Client a2aClient;

    public A2aRemediationClientAdapter(
            @ConfigProperty(name = "remediation.agent.url", defaultValue = "http://localhost:8083") String remediationAgentUrl,
            ObjectMapper objectMapper) {
        this.remediationAgentUrl = remediationAgentUrl;
        this.objectMapper = objectMapper;
    }

    private synchronized Client getOrInitClient() {
        if (a2aClient == null) {
            try {
                AgentCard card = A2A.getAgentCard(remediationAgentUrl);
                this.a2aClient = Client.builder(card)
                        .withTransport(RestTransport.class, new RestTransportConfigBuilder())
                        .build();
            } catch (A2AError | A2AException e) {
                LOG.warn("Failed to retrieve AgentCard from {}: {}", remediationAgentUrl, e.getMessage());
            }
        }
        return a2aClient;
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
            Message message = Message.builder()
                    .role(Message.Role.ROLE_USER)
                    .parts(List.of(new TextPart(json)))
                    .build();

            LOG.info("Broadcasting diagnosed task to Remediation agent via A2A: taskId={}, incidentId={}, service={}, affectedComponent={}, rootCause='{}', confidenceScore={}",
                    diagnosedTask.taskId(),
                    diagnosedTask.payload().incidentId(),
                    diagnosedTask.payload().service(),
                    diagnosedTask.diagnosis().map(d -> d.affectedFile() + ":" + d.affectedLine()).orElse("unknown"),
                    diagnosedTask.diagnosis().map(d -> d.rootCauseSummary()).orElse("unknown"),
                    diagnosedTask.diagnosis().map(d -> d.confidenceScore()).orElse(0.0));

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
                        LOG.info("Diagnosed task {} successfully received by Remediation agent via A2A", diagnosedTask.taskId());
                        return;
                    }
                } catch (A2AError | A2AException | ExecutionException | TimeoutException e) {
                    LOG.warn("Attempt {}/{} failed to connect to Remediation agent via A2A at {}: {}",
                            attempt, maxRetries, remediationAgentUrl, e.getMessage());
                    this.a2aClient = null;
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    LOG.warn("Interrupted while waiting for Remediation agent response via A2A");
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

            LOG.error("Failed to dispatch task {} to Remediation agent after {} attempts via A2A",
                    diagnosedTask.taskId(), maxRetries);
        } catch (JsonProcessingException e) {
            LOG.error("Failed to serialize task payload for Remediation A2A dispatch: {}", e.getMessage());
        }
    }
}
