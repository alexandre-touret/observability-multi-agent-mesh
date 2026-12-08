package info.touret.observabilityagent.remediation.infrastructure.adapter.inbound.a2a;

import info.touret.observabilityagent.remediation.domain.model.ApprovalDecision;
import info.touret.observabilityagent.remediation.domain.model.DiagnosticReport;
import info.touret.observabilityagent.remediation.domain.model.IncidentTask;
import info.touret.observabilityagent.remediation.domain.model.TaskId;
import info.touret.observabilityagent.remediation.domain.model.TaskStatus;
import info.touret.observabilityagent.remediation.domain.port.inbound.ListRemediationTasksUseCase;
import info.touret.observabilityagent.remediation.domain.port.inbound.PrepareRemediationUseCase;
import info.touret.observabilityagent.remediation.domain.port.inbound.ProcessHumanApprovalUseCase;
import info.touret.observabilityagent.remediation.domain.port.inbound.QueryTaskUseCase;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Path("/api/remediation/tasks")
@Produces(MediaType.APPLICATION_JSON)
public final class RemediationTaskResource {

    private final PrepareRemediationUseCase prepareRemediationUseCase;
    private final ListRemediationTasksUseCase listRemediationTasksUseCase;
    private final QueryTaskUseCase queryTaskUseCase;
    private final ProcessHumanApprovalUseCase processHumanApprovalUseCase;

    public RemediationTaskResource(PrepareRemediationUseCase prepareRemediationUseCase,
                                   ListRemediationTasksUseCase listRemediationTasksUseCase,
                                   QueryTaskUseCase queryTaskUseCase,
                                   ProcessHumanApprovalUseCase processHumanApprovalUseCase) {
        this.prepareRemediationUseCase = prepareRemediationUseCase;
        this.listRemediationTasksUseCase = listRemediationTasksUseCase;
        this.queryTaskUseCase = queryTaskUseCase;
        this.processHumanApprovalUseCase = processHumanApprovalUseCase;
    }

    @GET
    public Response listTasks(@QueryParam("status") String status) {
        List<IncidentTask> tasks = listRemediationTasksUseCase.listTasks(status);
        List<Map<String, Object>> response = tasks.stream().map(this::toMap).toList();
        return Response.ok(response).build();
    }

    @GET
    @Path("/{taskId}")
    public Response getTask(@PathParam("taskId") String taskId) {
        return queryTaskUseCase.getTask(taskId)
                .map(t -> Response.ok(toMap(t)).build())
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND).build());
    }

    @POST
    @Path("/{taskId}/approval")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response submitApproval(@PathParam("taskId") String taskId, Map<String, String> request) {
        if (request == null || !request.containsKey("decision")) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("error", "decision must be provided (APPROVE or REJECT)"))
                    .build();
        }

        try {
            ApprovalDecision decision = ApprovalDecision.valueOf(request.get("decision").toUpperCase());
            String decidedBy = request.getOrDefault("decidedBy", "operator");
            String reviewerNotes = request.getOrDefault("reviewerNotes", "");

            IncidentTask updatedTask = processHumanApprovalUseCase.processApproval(taskId, decision, decidedBy, reviewerNotes);
            return Response.ok(toMap(updatedTask)).build();
        } catch (IllegalArgumentException e) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(Map.of("error", e.getMessage()))
                    .build();
        } catch (IllegalStateException e) {
            return Response.status(Response.Status.CONFLICT)
                    .entity(Map.of("error", e.getMessage()))
                    .build();
        }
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
                "unifiedDiff", r.unifiedDiff(),
                "testResult", Map.of(
                        "testsRun", r.testResult().testsRun(),
                        "failures", r.testResult().failures(),
                        "errors", r.testResult().errors(),
                        "skipped", r.testResult().skipped(),
                        "executionTimeMs", r.testResult().executionTimeMs()
                )
        )));
        task.humanApproval().ifPresent(h -> {
            Map<String, Object> ha = new HashMap<>();
            ha.put("required", h.required());
            ha.put("actionsAllowed", h.actionsAllowed());
            ha.put("promptMessage", h.promptMessage());
            h.decision().ifPresent(d -> ha.put("decision", d));
            h.decidedBy().ifPresent(d -> ha.put("decidedBy", d));
            h.decidedAt().ifPresent(d -> ha.put("decidedAt", d.toString()));
            h.reviewerNotes().ifPresent(n -> ha.put("reviewerNotes", n));
            map.put("humanApproval", ha);
        });
        return map;
    }
}
