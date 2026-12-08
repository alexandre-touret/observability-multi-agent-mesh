package info.touret.observabilityagent.remediation.infrastructure.adapter.inbound.a2a;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import info.touret.observabilityagent.remediation.domain.model.DiagnosticReport;
import info.touret.observabilityagent.remediation.domain.model.IncidentTask;
import info.touret.observabilityagent.remediation.domain.model.TaskId;
import info.touret.observabilityagent.remediation.domain.model.TaskStatus;
import info.touret.observabilityagent.remediation.domain.port.inbound.PrepareRemediationUseCase;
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
public final class RemediationAgentExecutor implements AgentExecutor {

    private static final Logger LOG = LoggerFactory.getLogger(RemediationAgentExecutor.class);

    private final PrepareRemediationUseCase prepareRemediationUseCase;
    private final ObjectMapper objectMapper;

    public RemediationAgentExecutor(PrepareRemediationUseCase prepareRemediationUseCase, ObjectMapper objectMapper) {
        this.prepareRemediationUseCase = prepareRemediationUseCase;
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

            LOG.info("A2A RemediationAgentExecutor processing task: {}", task.taskId());
            IncidentTask remediated = prepareRemediationUseCase.remediate(task);

            String remediatedJson = objectMapper.writeValueAsString(remediated);
            org.a2aproject.sdk.spec.Message resultMessage = org.a2aproject.sdk.spec.Message.builder()
                    .role(org.a2aproject.sdk.spec.Message.Role.ROLE_AGENT)
                    .parts(List.of(new TextPart(remediatedJson)))
                    .build();
            agentEmitter.complete(resultMessage);
        } catch (JsonProcessingException e) {
            LOG.error("Failed to parse or serialize task payload in A2A Remediation executor", e);
            agentEmitter.fail();
        } catch (RuntimeException e) {
            LOG.error("Runtime error executing remediation task via A2A", e);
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
        String sourceAgent = (String) rawTask.getOrDefault("sourceAgent", "agent-diagnostic");
        String targetAgent = (String) rawTask.getOrDefault("targetAgent", "agent-remediation");

        Map<String, Object> payloadMap = (Map<String, Object>) rawTask.getOrDefault("payload", Collections.emptyMap());
        String incidentId = (String) payloadMap.getOrDefault("incidentId", "INC-0001");
        String service = (String) payloadMap.getOrDefault("service", "mock-target-app");

        Map<String, Object> diagMap = (Map<String, Object>) rawTask.getOrDefault("diagnosis", Collections.emptyMap());
        String rootCause = (String) diagMap.getOrDefault("rootCauseSummary", "NullPointerException");
        String affectedFile = (String) diagMap.getOrDefault("affectedFile", "src/main/java/info/touret/mock/PaymentProcessor.java");
        int affectedLine = 42;
        if (diagMap.get("affectedLine") instanceof Number n) affectedLine = n.intValue();
        String failureMechanism = (String) diagMap.getOrDefault("failureMechanism", "null account reference");
        double confidence = 0.95;
        if (diagMap.get("confidenceScore") instanceof Number n) confidence = n.doubleValue();

        DiagnosticReport diagnosis = new DiagnosticReport(rootCause, affectedFile, affectedLine, failureMechanism, confidence);

        return new IncidentTask(
                taskId,
                sourceAgent,
                targetAgent,
                new TaskStatus.Working(),
                Instant.now(),
                Instant.now(),
                incidentId,
                service,
                diagnosis,
                Optional.empty(),
                Optional.empty()
        );
    }
}
