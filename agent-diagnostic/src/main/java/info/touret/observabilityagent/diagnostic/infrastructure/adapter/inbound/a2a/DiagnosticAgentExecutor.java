package info.touret.observabilityagent.diagnostic.infrastructure.adapter.inbound.a2a;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;
import info.touret.observabilityagent.diagnostic.domain.model.TaskId;
import info.touret.observabilityagent.diagnostic.domain.model.TaskStatus;
import info.touret.observabilityagent.diagnostic.domain.model.TelemetrySnapshot;
import info.touret.observabilityagent.diagnostic.domain.port.inbound.PerformDiagnosisUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import org.a2aproject.sdk.server.agentexecution.AgentExecutor;
import org.a2aproject.sdk.server.agentexecution.RequestContext;
import org.a2aproject.sdk.server.tasks.AgentEmitter;
import org.a2aproject.sdk.spec.A2AError;
import org.a2aproject.sdk.spec.DataPart;
import org.a2aproject.sdk.spec.Part;
import org.a2aproject.sdk.spec.TextPart;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@ApplicationScoped
public final class DiagnosticAgentExecutor implements AgentExecutor {

    private static final Logger LOG = LoggerFactory.getLogger(DiagnosticAgentExecutor.class);

    private final PerformDiagnosisUseCase performDiagnosisUseCase;
    private final ObjectMapper objectMapper;

    public DiagnosticAgentExecutor(PerformDiagnosisUseCase performDiagnosisUseCase, ObjectMapper objectMapper) {
        this.performDiagnosisUseCase = performDiagnosisUseCase;
        this.objectMapper = objectMapper;
    }

    @Override
    public void execute(RequestContext context, AgentEmitter agentEmitter) throws A2AError {
        try {
            agentEmitter.submit();
            agentEmitter.startWork();

            String jsonPayload = extractJson(context);
            if (jsonPayload == null || jsonPayload.isBlank()) {
                agentEmitter.fail();
                return;
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> rawTask = objectMapper.readValue(jsonPayload, Map.class);
            IncidentTask task = mapToIncidentTask(rawTask);

            LOG.info("A2A DiagnosticAgentExecutor processing task: {}", task.taskId());
            IncidentTask diagnosed = performDiagnosisUseCase.diagnose(task);

            String diagnosedJson = objectMapper.writeValueAsString(diagnosed);
            org.a2aproject.sdk.spec.Message resultMessage = org.a2aproject.sdk.spec.Message.builder()
                    .role(org.a2aproject.sdk.spec.Message.Role.ROLE_AGENT)
                    .parts(List.of(new TextPart(diagnosedJson)))
                    .build();
            agentEmitter.complete(resultMessage);
        } catch (JsonProcessingException e) {
            LOG.error("Failed to parse or serialize task payload in A2A Diagnostic executor", e);
            agentEmitter.fail();
        } catch (RuntimeException e) {
            LOG.error("Runtime error executing diagnostic task via A2A", e);
            agentEmitter.fail();
        }
    }

    private String extractJson(RequestContext context) {
        if (context.getMessage() != null && context.getMessage().parts() != null) {
            for (Part<?> part : context.getMessage().parts()) {
                if (part instanceof TextPart tp) {
                    return tp.text();
                } else if (part instanceof DataPart dp) {
                    if (dp.data() instanceof String s) {
                        return s;
                    }
                    try {
                        return objectMapper.writeValueAsString(dp.data());
                    } catch (JsonProcessingException ignored) {}
                }
            }
        }
        return context.getUserInput();
    }

    @SuppressWarnings("unchecked")
    private IncidentTask mapToIncidentTask(Map<String, Object> rawTask) {
        TaskId taskId = TaskId.fromString((String) rawTask.get("taskId"));
        String sourceAgent = (String) rawTask.getOrDefault("sourceAgent", "agent-sentinel");
        String targetAgent = (String) rawTask.getOrDefault("targetAgent", "agent-diagnostic");

        Map<String, Object> payloadMap = (Map<String, Object>) rawTask.getOrDefault("payload", Collections.emptyMap());
        String incidentId = (String) payloadMap.getOrDefault("incidentId", "INC-0001");
        String service = (String) payloadMap.getOrDefault("service", "mock-target-app");
        List<String> symptoms = (List<String>) payloadMap.getOrDefault("symptoms", List.of("Unknown error"));
        String logSnippet = (String) payloadMap.getOrDefault("logSnippet", "ERROR in service");

        double errorRate = 0.0;
        long latency = 0;
        if (payloadMap.containsKey("metricsSnapshot") && payloadMap.get("metricsSnapshot") instanceof Map<?, ?> m) {
            Object er = m.get("errorRate");
            if (er instanceof Number n) errorRate = n.doubleValue();
            Object lat = m.get("p99LatencyMs");
            if (lat instanceof Number n) latency = n.longValue();
        }

        TelemetrySnapshot snapshot = new TelemetrySnapshot(
                incidentId,
                service,
                symptoms,
                logSnippet,
                errorRate,
                latency
        );

        return new IncidentTask(
                taskId,
                sourceAgent,
                targetAgent,
                new TaskStatus.Submitted(),
                Instant.now(),
                Instant.now(),
                snapshot,
                Optional.empty()
        );
    }
}
