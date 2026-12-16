package info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.a2a;

import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;
import info.touret.observabilityagent.diagnostic.domain.port.outbound.A2aRemediationDispatcherPort;
import info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.a2a.api.RemediationTaskApi;
import info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.a2a.model.DiagnosticReportDto;
import info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.a2a.model.ReceiveDiagnosedTaskRequestDto;
import info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.a2a.model.RemediationIncidentTaskDto;
import info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.a2a.model.RemediationTelemetryPayloadDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;

/**
 * Outbound A2A client adapter to dispatch diagnosed tasks to agent-remediation using OpenAPI-generated @RestClient.
 */
@ApplicationScoped
public final class A2aRemediationClientAdapter implements A2aRemediationDispatcherPort {

    private static final Logger LOG = LoggerFactory.getLogger(A2aRemediationClientAdapter.class);

    private final RemediationTaskApi remediationTaskApi;

    @Inject
    public A2aRemediationClientAdapter(@RestClient RemediationTaskApi remediationTaskApi) {
        this.remediationTaskApi = Objects.requireNonNull(remediationTaskApi, "remediationTaskApi must not be null");
    }

    @Override
    public void dispatchToRemediation(IncidentTask diagnosedTask) {
        Objects.requireNonNull(diagnosedTask, "diagnosedTask must not be null");
        LOG.info("Dispatching task {} to remediation agent via @RestClient", diagnosedTask.taskId());

        try {
            ReceiveDiagnosedTaskRequestDto request = toDto(diagnosedTask);
            RemediationIncidentTaskDto response = remediationTaskApi.receiveDiagnosedTask(request);
            LOG.info("Task {} dispatched successfully to remediation: response status {}", diagnosedTask.taskId(), response.getStatus());
        } catch (Exception e) {
            LOG.warn("Could not dispatch task {} to remediation agent (offline or unavailable): {}",
                    diagnosedTask.taskId(), e.getMessage());
        }
    }

    private ReceiveDiagnosedTaskRequestDto toDto(IncidentTask task) {
        ReceiveDiagnosedTaskRequestDto dto = new ReceiveDiagnosedTaskRequestDto();
        dto.setTaskId(task.taskId().toString());
        dto.setSourceAgent(task.sourceAgent());
        dto.setTargetAgent(task.targetAgent());
        dto.setStatus(task.status().name());
        dto.setIncidentId(task.payload().incidentId());
        dto.setService(task.payload().service());

        task.diagnosis().ifPresent(d -> {
            DiagnosticReportDto diagDto = new DiagnosticReportDto();
            diagDto.setRootCauseSummary(d.rootCauseSummary());
            diagDto.setAffectedFile(d.affectedFile());
            diagDto.setAffectedLine(d.affectedLine());
            diagDto.setFailureMechanism(d.failureMechanism());
            diagDto.setConfidenceScore(d.confidenceScore());
            dto.setDiagnosis(diagDto);
        });

        RemediationTelemetryPayloadDto payloadDto = new RemediationTelemetryPayloadDto();
        payloadDto.setIncidentId(task.payload().incidentId());
        payloadDto.setService(task.payload().service());
        payloadDto.setErrorRate(task.payload().errorRate());
        payloadDto.setP99LatencyMs(task.payload().p99LatencyMs());
        dto.setPayload(payloadDto);

        return dto;
    }
}
