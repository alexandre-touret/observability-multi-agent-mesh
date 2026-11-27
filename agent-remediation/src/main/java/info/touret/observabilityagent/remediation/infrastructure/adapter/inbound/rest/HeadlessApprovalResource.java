package info.touret.observabilityagent.remediation.infrastructure.adapter.inbound.rest;

import info.touret.observabilityagent.remediation.domain.model.ApprovalDecision;
import info.touret.observabilityagent.remediation.domain.model.IncidentTask;
import info.touret.observabilityagent.remediation.domain.port.inbound.ListRemediationTasksUseCase;
import info.touret.observabilityagent.remediation.domain.port.inbound.ListRemediationsUseCase;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Path("/api/remediation")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class HeadlessApprovalResource {

    private final ProcessHumanApprovalUseCase processHumanApprovalUseCase;
    private final QueryTaskUseCase queryTaskUseCase;
    private final ListRemediationTasksUseCase listRemediationTasksUseCase;
    private final ListRemediationsUseCase listRemediationsUseCase;

    public HeadlessApprovalResource(ProcessHumanApprovalUseCase processHumanApprovalUseCase,
                                    QueryTaskUseCase queryTaskUseCase,
                                    ListRemediationTasksUseCase listRemediationTasksUseCase,
                                    ListRemediationsUseCase listRemediationsUseCase) {
        this.processHumanApprovalUseCase = processHumanApprovalUseCase;
        this.queryTaskUseCase = queryTaskUseCase;
        this.listRemediationTasksUseCase = listRemediationTasksUseCase;
        this.listRemediationsUseCase = listRemediationsUseCase;
    }

    public record ApprovalRequest(String decision, String decidedBy, String reviewerNotes) {}

    @GET
    @Path("/tasks")
    public Response listTasks(@QueryParam("status") String status) {
        List<IncidentTask> tasks = listRemediationTasksUseCase.listTasks(status);
        List<Map<String, Object>> response = tasks.stream().map(this::toMap).toList();
        return Response.ok(response).build();
    }

    @GET
    @Path("/tasks/{taskId}")
    public Response getTask(@PathParam("taskId") String taskId) {
        return queryTaskUseCase.getTask(taskId)
                .map(t -> Response.ok(toMap(t)).build())
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND).build());
    }

    @GET
    @Path("/remediations")
    public Response listRemediations() {
        return Response.ok(listRemediationsUseCase.listRemediations()).build();
    }

    @POST
    @Path("/tasks/{taskId}/approval")
    public Response submitApproval(@PathParam("taskId") String taskId, ApprovalRequest request) {
        if (request == null || request.decision() == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("error", "decision must be provided (APPROVE or REJECT)"))
                    .build();
        }

        try {
            ApprovalDecision decision = ApprovalDecision.valueOf(request.decision().trim().toUpperCase());
            IncidentTask updated = processHumanApprovalUseCase.processApproval(
                    taskId,
                    decision,
                    request.decidedBy() != null ? request.decidedBy() : "anonymous",
                    request.reviewerNotes()
            );
            return Response.ok(toMap(updated)).build();
        } catch (IllegalArgumentException e) {
            return Response.status(Response.Status.BAD_REQUEST).entity(Map.of("error", e.getMessage())).build();
        } catch (IllegalStateException e) {
            return Response.status(Response.Status.CONFLICT).entity(Map.of("error", e.getMessage())).build();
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
            h.decidedBy().ifPresent(u -> ha.put("decidedBy", u));
            h.reviewerNotes().ifPresent(n -> ha.put("reviewerNotes", n));
            map.put("humanApproval", ha);
        });
        return map;
    }
}
