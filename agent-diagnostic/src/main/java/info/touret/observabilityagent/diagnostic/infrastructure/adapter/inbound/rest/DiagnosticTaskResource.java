package info.touret.observabilityagent.diagnostic.infrastructure.adapter.inbound.rest;

import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;
import info.touret.observabilityagent.diagnostic.domain.model.TaskId;
import info.touret.observabilityagent.diagnostic.domain.model.TaskStatus;
import info.touret.observabilityagent.diagnostic.domain.model.TelemetrySnapshot;
import info.touret.observabilityagent.diagnostic.domain.port.inbound.ListDiagnosticTasksUseCase;
import info.touret.observabilityagent.diagnostic.domain.port.inbound.PerformDiagnosisUseCase;
import info.touret.observabilityagent.diagnostic.infrastructure.adapter.inbound.rest.api.DiagnosticTaskApi;
import info.touret.observabilityagent.diagnostic.infrastructure.adapter.inbound.rest.dto.DiagnoseTaskRequestDto;
import info.touret.observabilityagent.diagnostic.infrastructure.adapter.inbound.rest.dto.DiagnosticTelemetryPayloadDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.Response;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Inbound REST adapter for Diagnostic tasks implementing OpenAPI-generated {@link DiagnosticTaskApi}.
 */
@ApplicationScoped
public final class DiagnosticTaskResource implements DiagnosticTaskApi {

    private final PerformDiagnosisUseCase performDiagnosisUseCase;
    private final ListDiagnosticTasksUseCase listDiagnosticTasksUseCase;

    public DiagnosticTaskResource(PerformDiagnosisUseCase performDiagnosisUseCase,
                                  ListDiagnosticTasksUseCase listDiagnosticTasksUseCase) {
        this.performDiagnosisUseCase = Objects.requireNonNull(performDiagnosisUseCase, "performDiagnosisUseCase must not be null");
        this.listDiagnosticTasksUseCase = Objects.requireNonNull(listDiagnosticTasksUseCase, "listDiagnosticTasksUseCase must not be null");
    }

    @Override
    public Response listTasks() {
        List<IncidentTask> tasks = listDiagnosticTasksUseCase.listTasks();
        List<Map<String, Object>> response = tasks.stream().map(this::toMap).toList();
        return Response.ok(response).build();
    }

    @Override
    public Response getTask(String taskId) {
        return performDiagnosisUseCase.getTask(taskId)
                .map(t -> Response.ok(toMap(t)).build())
                .orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    @Override
    public Response diagnoseTask(DiagnoseTaskRequestDto request) {
        try {
            IncidentTask task = fromDto(request);
            IncidentTask result = performDiagnosisUseCase.diagnose(task);
            return Response.ok(toMap(result)).build();
        } catch (IllegalArgumentException e) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("error", e.getMessage()))
                    .build();
        }
    }

    private IncidentTask fromDto(DiagnoseTaskRequestDto dto) {
        String idStr = dto.getTaskId() != null && !dto.getTaskId().isBlank() ? dto.getTaskId() : TaskId.generate().toString();
        TaskId taskId = TaskId.fromString(idStr);
        String sourceAgent = dto.getSourceAgent() != null ? dto.getSourceAgent() : "agent-sentinel";
        String targetAgent = dto.getTargetAgent() != null ? dto.getTargetAgent() : "agent-diagnostic";

        DiagnosticTelemetryPayloadDto payloadDto = dto.getPayload();
        String incidentId = payloadDto.getIncidentId() != null ? payloadDto.getIncidentId() : "INC-UNKNOWN";
        String service = payloadDto.getService() != null ? payloadDto.getService() : "unknown-service";
        List<String> symptoms = payloadDto.getSymptoms() != null ? payloadDto.getSymptoms() : List.of("Unknown symptom");
        String logSnippet = payloadDto.getLogSnippet() != null ? payloadDto.getLogSnippet() : "";
        double errorRate = payloadDto.getErrorRate() != null ? payloadDto.getErrorRate() : 0.0;
        long p99 = payloadDto.getP99LatencyMs() != null ? payloadDto.getP99LatencyMs() : 0L;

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

        return m;
    }
}
