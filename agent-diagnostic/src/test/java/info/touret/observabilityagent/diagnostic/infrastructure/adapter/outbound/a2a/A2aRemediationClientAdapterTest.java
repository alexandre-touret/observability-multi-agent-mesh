package info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.a2a;

import info.touret.observabilityagent.diagnostic.domain.model.DiagnosticReport;
import info.touret.observabilityagent.diagnostic.domain.model.IncidentTask;
import info.touret.observabilityagent.diagnostic.domain.model.TaskId;
import info.touret.observabilityagent.diagnostic.domain.model.TaskStatus;
import info.touret.observabilityagent.diagnostic.domain.model.TelemetrySnapshot;
import info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.a2a.api.RemediationTaskApi;
import info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.a2a.model.ApprovalRequestDto;
import info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.a2a.model.ReceiveDiagnosedTaskRequestDto;
import info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.a2a.model.RemediationIncidentTaskDto;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class A2aRemediationClientAdapterTest {

    @Test
    void shouldDispatchDiagnosedTaskViaRestClient() {
        FakeRemediationTaskApi fakeApi = new FakeRemediationTaskApi();
        A2aRemediationClientAdapter adapter = new A2aRemediationClientAdapter(fakeApi);

        TaskId taskId = TaskId.generate();
        TelemetrySnapshot snapshot = new TelemetrySnapshot(
                "INC-1234",
                "payment-service",
                List.of("NPE in PaymentProcessor"),
                "NullPointerException at line 42",
                0.05,
                120L
        );
        DiagnosticReport diagnosis = new DiagnosticReport(
                "Null pointer access",
                "PaymentProcessor.java",
                42,
                "Account is null",
                0.95
        );

        IncidentTask task = new IncidentTask(
                taskId,
                "agent-diagnostic",
                "agent-remediation",
                new TaskStatus.Working(),
                Instant.now(),
                Instant.now(),
                snapshot,
                Optional.of(diagnosis)
        );

        adapter.dispatchToRemediation(task);

        ReceiveDiagnosedTaskRequestDto sent = fakeApi.capturedRequest;
        assertThat(sent).isNotNull();
        assertThat(sent.getTaskId()).isEqualTo(taskId.toString());
        assertThat(sent.getIncidentId()).isEqualTo("INC-1234");
        assertThat(sent.getService()).isEqualTo("payment-service");
        assertThat(sent.getDiagnosis()).isNotNull();
        assertThat(sent.getDiagnosis().getRootCauseSummary()).isEqualTo("Null pointer access");
        assertThat(sent.getDiagnosis().getAffectedLine()).isEqualTo(42);
        assertThat(sent.getPayload()).isNotNull();
        assertThat(sent.getPayload().getP99LatencyMs()).isEqualTo(120L);
    }

    @Test
    void shouldHandleExceptionGracefullyWhenRemediationFails() {
        FakeRemediationTaskApi fakeApi = new FakeRemediationTaskApi();
        fakeApi.throwException = true;

        A2aRemediationClientAdapter adapter = new A2aRemediationClientAdapter(fakeApi);

        TaskId taskId = TaskId.generate();
        TelemetrySnapshot snapshot = new TelemetrySnapshot("INC-1", "srv", List.of("Symptom"), "", 0.0, 0L);
        IncidentTask task = new IncidentTask(
                taskId, "diag", "remed", new TaskStatus.Working(),
                Instant.now(), Instant.now(), snapshot, Optional.empty()
        );

        // Must not throw uncaught exception
        adapter.dispatchToRemediation(task);
        assertThat(fakeApi.invoked).isTrue();
    }

    static class FakeRemediationTaskApi implements RemediationTaskApi {
        ReceiveDiagnosedTaskRequestDto capturedRequest;
        boolean throwException = false;
        boolean invoked = false;

        @Override
        public RemediationIncidentTaskDto receiveDiagnosedTask(ReceiveDiagnosedTaskRequestDto request) {
            this.invoked = true;
            this.capturedRequest = request;
            if (throwException) {
                throw new RuntimeException("Connection refused");
            }
            RemediationIncidentTaskDto response = new RemediationIncidentTaskDto();
            response.setStatus("INPUT_REQUIRED");
            return response;
        }

        @Override
        public RemediationIncidentTaskDto getTask(String taskId) {
            return null;
        }

        @Override
        public List<RemediationIncidentTaskDto> listTasks(String status) {
            return List.of();
        }

        @Override
        public RemediationIncidentTaskDto submitApproval(String taskId, ApprovalRequestDto approvalRequestDto) {
            return null;
        }
    }
}
