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
import java.util.Objects;
import java.util.Optional;

/**
 * Inbound REST adapter exposing endpoints to trigger and query diagnostic tasks.
 */
@Path("/api/diagnostic/tasks")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public final class DiagnosticTaskResource {

    private final PerformDiagnosisUseCase performDiagnosisUseCase;
    private final ListDiagnosticTasksUseCase listDiagnosticTasksUseCase;

    public DiagnosticTaskResource(PerformDiagnosisUseCase performDiagnosisUseCase,
                                  ListDiagnosticTasksUseCase listDiagnosticTasksUseCase) {
        this.performDiagnosisUseCase = Objects.requireNonNull(performDiagnosisUseCase, "performDiagnosisUseCase must not be null");
        this.listDiagnosticTasksUseCase = Objects.requireNonNull(listDiagnosticTasksUseCase, "listDiagnosticTasksUseCase must not be null");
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
                .orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    @POST
    public Response diagnoseTask(Map<String, Object> body) {
        try {
            IncidentTask task = fromMap(body);
            IncidentTask result = performDiagnosisUseCase.diagnose(task);
            return Response.ok(toMap(result)).build();
        } catch (IllegalArgumentException e) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("error", e.getMessage()))
                    .build();
        }
    }

    @SuppressWarnings("unchecked")
    private IncidentTask fromMap(Map<String, Object> map) {
        String idStr = (String) map.getOrDefault("taskId", TaskId.generate().toString());
        TaskId taskId = TaskId.fromString(idStr);
        String sourceAgent = (String) map.getOrDefault("sourceAgent", "agent-sentinel");
        String targetAgent = (String) map.getOrDefault("targetAgent", "agent-diagnostic");

        Map<String, Object> payloadMap = (Map<String, Object>) map.getOrDefault("payload", Collections.emptyMap());
        String incidentId = (String) payloadMap.getOrDefault("incidentId", "INC-UNKNOWN");
        String service = (String) payloadMap.getOrDefault("service", "unknown-service");
        List<String> symptoms = (List<String>) payloadMap.getOrDefault("symptoms", List.of("Unknown symptom"));
        String logSnippet = (String) payloadMap.getOrDefault("logSnippet", "");
        double errorRate = ((Number) payloadMap.getOrDefault("errorRate", 0.0)).doubleValue();
        long p99 = ((Number) payloadMap.getOrDefault("p99LatencyMs", 0L)).longValue();

        TelemetrySnapshot snapshot = new TelemetrySnapshot(incidentId, service, symptoms, logSnippet, errorRate, p99);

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

    private Map<String, Object> toMap(IncidentTask task) {
        Map<String, Object> m = new HashMap<>();
        m.put("taskId", task.taskId().toString());
        m.put("sourceAgent", task.sourceAgent());
        m.put("targetAgent", task.targetAgent());
        m.put("status", task.status().name());
        m.put("createdAt", task.createdAt().toString());
        m.put("updatedAt", task.updatedAt().toString());

        Map<String, Object> p = new HashMap<>();
        p.put("incidentId", task.payload().incidentId());
        p.put("service", task.payload().service());
        p.put("symptoms", task.payload().symptoms());
        p.put("errorRate", task.payload().errorRate());
        p.put("p99LatencyMs", task.payload().p99LatencyMs());
        m.put("payload", p);

        task.diagnosis().ifPresent(d -> {
            Map<String, Object> diag = new HashMap<>();
            diag.put("rootCauseSummary", d.rootCauseSummary());
            diag.put("affectedFile", d.affectedFile());
            diag.put("affectedLine", d.affectedLine());
            diag.put("failureMechanism", d.failureMechanism());
            diag.put("confidenceScore", d.confidenceScore());
            m.put("diagnosis", diag);
        });

        if (task.status() instanceof TaskStatus.Failed f) {
            m.put("errorLog", f.errorLog());
        }

        return m;
    }
}
