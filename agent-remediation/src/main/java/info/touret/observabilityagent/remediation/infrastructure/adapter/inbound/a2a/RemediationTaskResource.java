package info.touret.observabilityagent.remediation.infrastructure.adapter.inbound.a2a;

import info.touret.observabilityagent.remediation.domain.model.CandidateRemediation;
import info.touret.observabilityagent.remediation.domain.model.DiagnosticReport;
import info.touret.observabilityagent.remediation.domain.model.IncidentTask;
import info.touret.observabilityagent.remediation.domain.model.TaskId;
import info.touret.observabilityagent.remediation.domain.model.TaskStatus;
import info.touret.observabilityagent.remediation.domain.port.inbound.PrepareRemediationUseCase;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Path("/api/remediation/tasks")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class RemediationTaskResource {

    private final PrepareRemediationUseCase prepareRemediationUseCase;

    public RemediationTaskResource(PrepareRemediationUseCase prepareRemediationUseCase) {
        this.prepareRemediationUseCase = prepareRemediationUseCase;
    }

    @POST
    public Response receiveDiagnosedTask(Map<String, Object> rawTask) {
        if (rawTask == null || !rawTask.containsKey("taskId")) {
            return Response.status(Response.Status.BAD_REQUEST).entity(Map.of("error", "taskId is required")).build();
        }

        TaskId taskId = TaskId.fromString((String) rawTask.get("taskId"));
        String sourceAgent = (String) rawTask.getOrDefault("sourceAgent", "agent-diagnostic");
        String targetAgent = (String) rawTask.getOrDefault("targetAgent", "agent-remediation");

        @SuppressWarnings("unchecked")
        Map<String, Object> payloadMap = (Map<String, Object>) rawTask.getOrDefault("payload", Collections.emptyMap());
        String incidentId = (String) payloadMap.getOrDefault("incidentId", "INC-0001");
        String service = (String) payloadMap.getOrDefault("service", "mock-target-app");

        @SuppressWarnings("unchecked")
        Map<String, Object> diagMap = (Map<String, Object>) rawTask.getOrDefault("diagnosis", Collections.emptyMap());
        String rootCause = (String) diagMap.getOrDefault("rootCauseSummary", "NullPointerException");
        String affectedFile = (String) diagMap.getOrDefault("affectedFile", "src/main/java/info/touret/mock/PaymentProcessor.java");
        int affectedLine = 42;
        if (diagMap.get("affectedLine") instanceof Number n) affectedLine = n.intValue();
        String failureMechanism = (String) diagMap.getOrDefault("failureMechanism", "null account reference");
        double confidence = 0.95;
        if (diagMap.get("confidenceScore") instanceof Number n) confidence = n.doubleValue();

        DiagnosticReport diagnosis = new DiagnosticReport(rootCause, affectedFile, affectedLine, failureMechanism, confidence);

        IncidentTask task = new IncidentTask(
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

        IncidentTask resultTask = prepareRemediationUseCase.remediate(task);
        return Response.ok(toMap(resultTask)).build();
    }

    private Map<String, Object> toMap(IncidentTask task) {
        Map<String, Object> map = new HashMap<>();
        map.put("taskId", task.taskId().toString());
        map.put("sourceAgent", task.sourceAgent());
        map.put("targetAgent", task.targetAgent());
        map.put("status", task.status().name());
        map.put("createdAt", task.createdAt().toString());
        map.put("updatedAt", task.updatedAt().toString());
        map.put("incidentId", task.incidentId());
        map.put("service", task.service());
        map.put("diagnosis", Map.of(
                "rootCauseSummary", task.diagnosis().rootCauseSummary(),
                "affectedFile", task.diagnosis().affectedFile(),
                "affectedLine", task.diagnosis().affectedLine(),
                "failureMechanism", task.diagnosis().failureMechanism()
        ));
        task.remediation().ifPresent(r -> map.put("remediation", Map.of(
                "gitBranch", r.gitBranch(),
                "diff", r.unifiedDiff(),
                "testResults", Map.of(
                        "testsRun", r.testResult().testsRun(),
                        "failures", r.testResult().failures(),
                        "errors", r.testResult().errors(),
                        "executionTimeMs", r.testResult().executionTimeMs()
                )
        )));
        task.humanApproval().ifPresent(h -> {
            Map<String, Object> ha = new HashMap<>();
            ha.put("required", h.required());
            ha.put("actionsAllowed", h.actionsAllowed());
            ha.put("promptMessage", h.promptMessage());
            h.decision().ifPresent(d -> ha.put("decision", d));
            map.put("humanApproval", ha);
        });
        return map;
    }
}
