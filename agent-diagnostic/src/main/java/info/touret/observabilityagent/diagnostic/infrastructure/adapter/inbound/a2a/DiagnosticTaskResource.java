package info.touret.observabilityagent.diagnostic.infrastructure.adapter.inbound.a2a;

import info.touret.observabilityagent.diagnostic.domain.model.DiagnosticReport;
import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;
import info.touret.observabilityagent.diagnostic.domain.model.TaskId;
import info.touret.observabilityagent.diagnostic.domain.model.TaskStatus;
import info.touret.observabilityagent.diagnostic.domain.model.TelemetrySnapshot;
import info.touret.observabilityagent.diagnostic.domain.port.inbound.ListDiagnosticTasksUseCase;
import info.touret.observabilityagent.diagnostic.domain.port.inbound.PerformDiagnosisUseCase;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Path("/api/diagnostic/tasks")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class DiagnosticTaskResource {

    private final PerformDiagnosisUseCase performDiagnosisUseCase;
    private final ListDiagnosticTasksUseCase listDiagnosticTasksUseCase;

    public DiagnosticTaskResource(PerformDiagnosisUseCase performDiagnosisUseCase,
                                  ListDiagnosticTasksUseCase listDiagnosticTasksUseCase) {
        this.performDiagnosisUseCase = performDiagnosisUseCase;
        this.listDiagnosticTasksUseCase = listDiagnosticTasksUseCase;
    }

    @POST
    public Response receiveTask(Map<String, Object> rawTask) {
        if (rawTask == null || !rawTask.containsKey("taskId")) {
            return Response.status(Response.Status.BAD_REQUEST).entity(Map.of("error", "taskId is required")).build();
        }

        TaskId taskId = TaskId.fromString((String) rawTask.get("taskId"));
        String sourceAgent = (String) rawTask.getOrDefault("sourceAgent", "agent-sentinel");
        String targetAgent = (String) rawTask.getOrDefault("targetAgent", "agent-diagnostic");

        @SuppressWarnings("unchecked")
        Map<String, Object> payloadMap = (Map<String, Object>) rawTask.getOrDefault("payload", Collections.emptyMap());
        String incidentId = (String) payloadMap.getOrDefault("incidentId", "INC-0001");
        String service = (String) payloadMap.getOrDefault("service", "mock-target-app");
        @SuppressWarnings("unchecked")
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

        IncidentTask task = new IncidentTask(
                taskId,
                sourceAgent,
                targetAgent,
                new TaskStatus.Submitted(),
                Instant.now(),
                Instant.now(),
                snapshot,
                Optional.empty()
        );

        IncidentTask diagnosed = performDiagnosisUseCase.diagnose(task);
        return Response.ok(toMap(diagnosed)).build();
    }

    @GET
    public Response listTasks() {
        List<IncidentTask> tasks = listDiagnosticTasksUseCase.listTasks();
        List<Map<String, Object>> response = tasks.stream().map(this::toMap).toList();
        return Response.ok(response).build();
    }

    @GET
    @Path("/{taskId}")
    public Response getTask(@PathParam("taskId") String taskId) {
        return performDiagnosisUseCase.getTask(taskId)
                .map(t -> Response.ok(toMap(t)).build())
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND).build());
    }

    private Map<String, Object> toMap(IncidentTask task) {
        Map<String, Object> map = new HashMap<>();
        map.put("taskId", task.taskId().toString());
        map.put("sourceAgent", task.sourceAgent());
        map.put("targetAgent", task.targetAgent());
        map.put("status", task.status().name());
        map.put("createdAt", task.createdAt().toString());
        map.put("updatedAt", task.updatedAt().toString());
        map.put("payload", Map.of(
                "incidentId", task.payload().incidentId(),
                "service", task.payload().service(),
                "symptoms", task.payload().symptoms(),
                "logSnippet", task.payload().logSnippet(),
                "metricsSnapshot", Map.of(
                        "errorRate", task.payload().errorRate(),
                        "p99LatencyMs", task.payload().p99LatencyMs()
                )
        ));
        task.diagnosis().ifPresent(d -> map.put("diagnosis", Map.of(
                "rootCauseSummary", d.rootCauseSummary(),
                "affectedFile", d.affectedFile(),
                "affectedLine", d.affectedLine(),
                "failureMechanism", d.failureMechanism(),
                "confidenceScore", d.confidenceScore()
        )));
        return map;
    }
}
