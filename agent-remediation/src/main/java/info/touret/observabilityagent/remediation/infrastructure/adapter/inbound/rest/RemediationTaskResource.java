package info.touret.observabilityagent.remediation.infrastructure.adapter.inbound.rest;

import info.touret.observabilityagent.remediation.domain.model.ApprovalDecision;
import info.touret.observabilityagent.remediation.domain.model.DiagnosticReport;
import info.touret.observabilityagent.remediation.domain.model.IncidentTask;
import info.touret.observabilityagent.remediation.domain.model.TaskId;
import info.touret.observabilityagent.remediation.domain.model.TaskStatus;
import info.touret.observabilityagent.remediation.domain.port.inbound.ListRemediationTasksUseCase;
import info.touret.observabilityagent.remediation.domain.port.inbound.PrepareRemediationUseCase;
import info.touret.observabilityagent.remediation.domain.port.inbound.ProcessHumanApprovalUseCase;
import info.touret.observabilityagent.remediation.domain.port.inbound.QueryTaskUseCase;
import info.touret.observabilityagent.remediation.infrastructure.adapter.inbound.rest.api.RemediationTaskApi;
import info.touret.observabilityagent.remediation.infrastructure.adapter.inbound.rest.dto.ApprovalRequestDto;
import info.touret.observabilityagent.remediation.infrastructure.adapter.inbound.rest.dto.DiagnosticReportDto;
import info.touret.observabilityagent.remediation.infrastructure.adapter.inbound.rest.dto.ReceiveDiagnosedTaskRequestDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.Response;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Inbound REST adapter for remediation tasks implementing OpenAPI-generated {@link RemediationTaskApi}.
 */
@ApplicationScoped
public final class RemediationTaskResource implements RemediationTaskApi {

    private final PrepareRemediationUseCase prepareRemediationUseCase;
    private final ListRemediationTasksUseCase listRemediationTasksUseCase;
    private final QueryTaskUseCase queryTaskUseCase;
    private final ProcessHumanApprovalUseCase processHumanApprovalUseCase;

    public RemediationTaskResource(PrepareRemediationUseCase prepareRemediationUseCase,
                                   ListRemediationTasksUseCase listRemediationTasksUseCase,
                                   QueryTaskUseCase queryTaskUseCase,
                                   ProcessHumanApprovalUseCase processHumanApprovalUseCase) {
        this.prepareRemediationUseCase = Objects.requireNonNull(prepareRemediationUseCase, "prepareRemediationUseCase must not be null");
        this.listRemediationTasksUseCase = Objects.requireNonNull(listRemediationTasksUseCase, "listRemediationTasksUseCase must not be null");
        this.queryTaskUseCase = Objects.requireNonNull(queryTaskUseCase, "queryTaskUseCase must not be null");
        this.processHumanApprovalUseCase = Objects.requireNonNull(processHumanApprovalUseCase, "processHumanApprovalUseCase must not be null");
    }

    @Override
    public Response listTasks(String status) {
        List<IncidentTask> tasks = listRemediationTasksUseCase.listTasks(status);
        List<Map<String, Object>> response = tasks.stream().map(this::toMap).toList();
        return Response.ok(response).build();
    }

    @Override
    public Response getTask(String taskId) {
        return queryTaskUseCase.getTask(taskId)
                .map(t -> Response.ok(toMap(t)).build())
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND).build());
    }

    @Override
    public Response receiveDiagnosedTask(ReceiveDiagnosedTaskRequestDto request) {
        try {
            IncidentTask task = fromDto(request);
            IncidentTask remediated = prepareRemediationUseCase.remediate(task);
            return Response.ok(toMap(remediated)).build();
        } catch (IllegalArgumentException e) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("error", e.getMessage()))
                    .build();
        }
    }

    @Override
    public Response submitApproval(String taskId, ApprovalRequestDto request) {
        try {
            ApprovalDecision decision = ApprovalDecision.valueOf(request.getDecision().name());
            String decidedBy = request.getDecidedBy() != null ? request.getDecidedBy() : "operator";
            String reviewerNotes = request.getReviewerNotes() != null ? request.getReviewerNotes() : "";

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

    private IncidentTask fromDto(ReceiveDiagnosedTaskRequestDto dto) {
        TaskId taskId = TaskId.fromString(dto.getTaskId());
        String sourceAgent = dto.getSourceAgent() != null ? dto.getSourceAgent() : "agent-diagnostic";
        String targetAgent = dto.getTargetAgent() != null ? dto.getTargetAgent() : "agent-remediation";
        String incidentId = dto.getIncidentId();
        if (incidentId == null && dto.getPayload() != null) {
            incidentId = dto.getPayload().getIncidentId();
        }
        if (incidentId == null) {
            incidentId = "INC-UNKNOWN";
        }

        String service = dto.getService();
        if (service == null && dto.getPayload() != null) {
            service = dto.getPayload().getService();
        }
        if (service == null) {
            service = "unknown-service";
        }

        DiagnosticReport diagnosis;
        DiagnosticReportDto diagDto = dto.getDiagnosis();
        if (diagDto != null) {
            int line = diagDto.getAffectedLine() != null ? diagDto.getAffectedLine() : 1;
            double score = diagDto.getConfidenceScore() != null ? diagDto.getConfidenceScore() : 1.0;
            diagnosis = DiagnosticReport.of(
                    diagDto.getRootCauseSummary() != null ? diagDto.getRootCauseSummary() : "Defect identified",
                    diagDto.getAffectedFile() != null ? diagDto.getAffectedFile() : "unknown-file",
                    line > 0 ? line : 1,
                    diagDto.getFailureMechanism() != null ? diagDto.getFailureMechanism() : "Failure",
                    score >= 0.0 && score <= 1.0 ? score : 1.0
            );
        } else {
            diagnosis = DiagnosticReport.of("Root cause diagnosis", "unknown-file", 1, "Failure", 1.0);
        }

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
