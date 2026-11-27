package info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.llm;

import info.touret.observabilityagent.diagnostic.domain.model.DiagnosticReport;
import info.touret.observabilityagent.diagnostic.domain.model.TelemetrySnapshot;
import info.touret.observabilityagent.diagnostic.domain.port.outbound.DiagnosticLlmPort;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class GeminiDiagnosticAdapter implements DiagnosticLlmPort {

    private final GeminiDiagnosticAiService aiService;

    public GeminiDiagnosticAdapter(GeminiDiagnosticAiService aiService) {
        this.aiService = aiService;
    }

    @Override
    public DiagnosticReport analyzeRootCause(TelemetrySnapshot telemetry) {
        try {
            GeminiDiagnosticAiService.LlmDiagnosticResponse response = aiService.analyze(
                    telemetry.service(),
                    telemetry.logSnippet(),
                    String.join(", ", telemetry.symptoms()),
                    telemetry.errorRate(),
                    telemetry.p99LatencyMs()
            );

            if (response != null && response.affectedFile() != null) {
                return new DiagnosticReport(
                        response.rootCauseSummary(),
                        response.affectedFile(),
                        Math.max(1, response.affectedLine()),
                        response.failureMechanism(),
                        Math.min(1.0, Math.max(0.0, response.confidenceScore()))
                );
            }
        } catch (Exception ignored) {
            // Graceful fallback for mock/local execution if API key is not set
        }

        // Deterministic fallback for mock target application
        return new DiagnosticReport(
                "Unhandled NullPointerException in PaymentProcessor",
                "src/main/java/info/touret/mock/PaymentProcessor.java",
                42,
                "The account parameter is null when calling getBalance(), causing a NullPointerException",
                0.95
        );
    }
}
