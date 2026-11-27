package info.touret.observabilityagent.sentinel.infrastructure.adapter.inbound.rest;

import info.touret.observabilityagent.sentinel.domain.model.IncidentTask;
import info.touret.observabilityagent.sentinel.domain.model.TaskId;
import info.touret.observabilityagent.sentinel.domain.port.inbound.IngestTelemetryUseCase;
import info.touret.observabilityagent.sentinel.domain.port.inbound.ListSentinelTasksUseCase;
import info.touret.observabilityagent.sentinel.domain.port.inbound.QuerySentinelStatusUseCase;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.Map;

@Path("/api/sentinel")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class SentinelResource {

    private final IngestTelemetryUseCase ingestTelemetryUseCase;
    private final QuerySentinelStatusUseCase querySentinelStatusUseCase;
    private final ListSentinelTasksUseCase listSentinelTasksUseCase;

    public SentinelResource(IngestTelemetryUseCase ingestTelemetryUseCase,
                            QuerySentinelStatusUseCase querySentinelStatusUseCase,
                            ListSentinelTasksUseCase listSentinelTasksUseCase) {
        this.ingestTelemetryUseCase = ingestTelemetryUseCase;
        this.querySentinelStatusUseCase = querySentinelStatusUseCase;
        this.listSentinelTasksUseCase = listSentinelTasksUseCase;
    }

    public record IngestLogRequest(String service, String logMessage) {}

    @POST
    @Path("/logs")
    public Response ingestLog(IngestLogRequest request) {
        if (request == null || request.logMessage() == null) {
            return Response.status(Response.Status.BAD_REQUEST).entity(Map.of("error", "logMessage must not be null")).build();
        }

        IngestTelemetryUseCase.IngestionResult result = ingestTelemetryUseCase.ingestLog(request.service(), request.logMessage());

        String taskId = result.task().map(t -> t.taskId().toString()).orElse(null);
        Map<String, Object> body = Map.of(
                "actionTaken", result.outcome().name(),
                "taskId", taskId != null ? taskId : ""
        );

        return Response.accepted().entity(body).build();
    }

    @GET
    @Path("/status")
    public Response getStatus() {
        QuerySentinelStatusUseCase.SentinelStatus status = querySentinelStatusUseCase.getStatus();
        Map<String, Object> body = Map.of(
                "activeIncident", status.activeIncident(),
                "activeTaskId", status.activeTaskId().map(TaskId::toString).orElse("")
        );
        return Response.ok(body).build();
    }

    @GET
    @Path("/tasks")
    public Response listTasks() {
        List<IncidentTask> tasks = listSentinelTasksUseCase.listTasks();
        return Response.ok(tasks).build();
    }

    @POST
    @Path("/lock/release")
    public Response releaseLock(Map<String, String> body) {
        String taskIdStr = body != null ? body.get("taskId") : null;
        TaskId taskId = taskIdStr != null && !taskIdStr.isBlank() ? TaskId.fromString(taskIdStr) : null;
        querySentinelStatusUseCase.releaseLock(taskId);
        return Response.ok(Map.of("status", "LOCK_RELEASED")).build();
    }
}
