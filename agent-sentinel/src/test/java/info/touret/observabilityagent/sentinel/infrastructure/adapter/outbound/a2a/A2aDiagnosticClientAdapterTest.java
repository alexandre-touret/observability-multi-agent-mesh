package info.touret.observabilityagent.sentinel.infrastructure.adapter.outbound.a2a;

import com.fasterxml.jackson.databind.ObjectMapper;
import info.touret.observabilityagent.sentinel.domain.model.AgentId;
import info.touret.observabilityagent.sentinel.domain.model.IncidentTask;
import info.touret.observabilityagent.sentinel.domain.model.MetricsSnapshot;
import info.touret.observabilityagent.sentinel.domain.model.TaskId;
import info.touret.observabilityagent.sentinel.domain.model.TelemetrySnapshot;
import org.a2aproject.sdk.client.Client;
import org.a2aproject.sdk.client.transport.rest.RestTransport;
import org.a2aproject.sdk.client.transport.rest.RestTransportConfigBuilder;
import org.a2aproject.sdk.spec.A2AClientException;
import org.a2aproject.sdk.spec.AgentCapabilities;
import org.a2aproject.sdk.spec.AgentCard;
import org.a2aproject.sdk.spec.AgentInterface;
import org.a2aproject.sdk.spec.AgentSkill;
import org.a2aproject.sdk.spec.TransportProtocol;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class A2aDiagnosticClientAdapterTest {

    private AgentCard createDiagnosticAgentCard() {
        return AgentCard.builder()
                .name("agent-diagnostic")
                .description("Diagnostic Agent for Root Cause Analysis")
                .version("1.0.0")
                .capabilities(AgentCapabilities.builder()
                        .streaming(false)
                        .pushNotifications(false)
                        .build())
                .defaultInputModes(List.of("text"))
                .defaultOutputModes(List.of("text"))
                .supportedInterfaces(List.of(
                        new AgentInterface(TransportProtocol.HTTP_JSON.asString(), "http://localhost:8082")
                ))
                .skills(List.of(
                        AgentSkill.builder()
                                .id("incident-diagnosis")
                                .name("Incident Diagnosis")
                                .description("Analyzes metrics and logs to identify root cause")
                                .tags(List.of("diagnosis", "observability"))
                                .build()
                ))
                .build();
    }

    @Test
    @DisplayName("Should fail with No compatible transport found when RestTransport is omitted")
    void shouldFailWhenRestTransportNotConfigured() {
        AgentCard card = createDiagnosticAgentCard();

        A2AClientException exception = assertThrows(A2AClientException.class, () -> {
            Client.builder(card).build();
        });

        assertTrue(exception.getMessage().contains("No compatible transport found"));
    }

    @Test
    @DisplayName("Should succeed in building Client when RestTransport is configured")
    void shouldSucceedWhenRestTransportConfigured() {
        AgentCard card = createDiagnosticAgentCard();

        Client client = assertDoesNotThrow(() ->
                Client.builder(card)
                        .withTransport(RestTransport.class, new RestTransportConfigBuilder())
                        .build()
        );

        assertNotNull(client);
    }

    @Test
    @DisplayName("Live test against running diagnostic agent if available on port 8082")
    void testLiveDispatchIfRunning() {
        boolean diagnosticRunning = false;
        try {
            HttpClient httpClient = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("http://localhost:8082/.well-known/agent-card.json"))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            diagnosticRunning = (response.statusCode() == 200);
        } catch (Exception ignored) {
        }

        if (diagnosticRunning) {
            A2aDiagnosticClientAdapter adapter = new A2aDiagnosticClientAdapter(
                    "http://localhost:8082",
                    new ObjectMapper()
            );

            TaskId taskId = TaskId.generate();
            IncidentTask task = IncidentTask.createSubmitted(
                    taskId,
                    AgentId.DIAGNOSTIC,
                    new TelemetrySnapshot(
                            "INC-TEST",
                            "mock-target-app",
                            List.of("NullPointerException in PaymentProcessor.java:42"),
                            "NullPointerException in PaymentProcessor.java:42",
                            new MetricsSnapshot(0.35, 1250)
                    )
            );

            boolean result = adapter.dispatch(task);
            assertTrue(result, "Dispatch to live diagnostic agent should succeed via A2A");
        }
    }
}
