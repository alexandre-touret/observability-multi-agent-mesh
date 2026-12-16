package info.touret.observabilityagent.sentinel.infrastructure.adapter.inbound.rest;

import info.touret.observabilityagent.sentinel.domain.model.IncidentTask;
import info.touret.observabilityagent.sentinel.domain.model.TaskId;
import info.touret.observabilityagent.sentinel.domain.port.inbound.IngestTelemetryUseCase;
import info.touret.observabilityagent.sentinel.domain.port.inbound.ListSentinelTasksUseCase;
import info.touret.observabilityagent.sentinel.domain.port.inbound.QuerySentinelStatusUseCase;
import info.touret.observabilityagent.sentinel.infrastructure.adapter.inbound.rest.api.SentinelApi;
import info.touret.observabilityagent.sentinel.infrastructure.adapter.inbound.rest.dto.IngestLogRequestDto;
import info.touret.observabilityagent.sentinel.infrastructure.adapter.inbound.rest.dto.ReleaseLockRequestDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Inbound REST adapter for Sentinel operations implementing OpenAPI-generated {@link SentinelApi}.
 */
@ApplicationScoped
public final class SentinelResource implements SentinelApi {

    private final IngestTelemetryUseCase ingestTelemetryUseCase;
    private final QuerySentinelStatusUseCase querySentinelStatusUseCase;
    private final ListSentinelTasksUseCase listSentinelTasksUseCase;

    public SentinelResource(IngestTelemetryUseCase ingestTelemetryUseCase,
                            QuerySentinelStatusUseCase querySentinelStatusUseCase,
                            ListSentinelTasksUseCase listSentinelTasksUseCase) {
        this.ingestTelemetryUseCase = Objects.requireNonNull(ingestTelemetryUseCase, "ingestTelemetryUseCase must not be null");
        this.querySentinelStatusUseCase = Objects.requireNonNull(querySentinelStatusUseCase, "querySentinelStatusUseCase must not be null");
        this.listSentinelTasksUseCase = Objects.requireNonNull(listSentinelTasksUseCase, "listSentinelTasksUseCase must not be null");
    }

    @Override
    public Response ingestLog(IngestLogRequestDto request) {
        IngestTelemetryUseCase.IngestionResult result = ingestTelemetryUseCase.ingestLog(request.getService(), request.getLogMessage());

        String taskId = result.task().map(t -> t.taskId().toString()).orElse(null);
        Map<String, Object> body = Map.of(
                "actionTaken", result.outcome().name(),
                "taskId", taskId != null ? taskId : ""
        );

        return Response.accepted().entity(body).build();
    }

    @Override
    public Response getStatus() {
        QuerySentinelStatusUseCase.SentinelStatus status = querySentinelStatusUseCase.getStatus();
        Map<String, Object> body = Map.of(
                "activeIncident", status.activeIncident(),
                "activeTaskId", status.activeTaskId().map(TaskId::toString).orElse("")
        );
        return Response.ok(body).build();
    }

    @Override
    public Response listTasks() {
        List<IncidentTask> tasks = listSentinelTasksUseCase.listTasks();
        return Response.ok(tasks).build();
    }

    @Override
    public Response releaseLock(ReleaseLockRequestDto request) {
        String taskIdStr = request != null ? request.getTaskId() : null;
        TaskId taskId = taskIdStr != null && !taskIdStr.isBlank() ? TaskId.fromString(taskIdStr) : null;
        querySentinelStatusUseCase.releaseLock(taskId);
        return Response.ok(Map.of("status", "LOCK_RELEASED")).build();
    }
}
