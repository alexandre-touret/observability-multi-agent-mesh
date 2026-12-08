package info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.llm;

import info.touret.observabilityagent.diagnostic.domain.model.DiagnosticReport;
import info.touret.observabilityagent.diagnostic.domain.model.TelemetrySnapshot;
import info.touret.observabilityagent.diagnostic.domain.port.outbound.DiagnosticLlmPort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ApplicationScoped
public class GeminiDiagnosticAdapter implements DiagnosticLlmPort {

    private static final Logger LOG = LoggerFactory.getLogger(GeminiDiagnosticAdapter.class);

    private final GeminiDiagnosticAiService aiService;

    public GeminiDiagnosticAdapter(GeminiDiagnosticAiService aiService) {
        this.aiService = aiService;
    }

    @Override
    public DiagnosticReport analyzeRootCause(TelemetrySnapshot telemetry) {
        LOG.info("Calling Google Gemini LLM for Root Cause Analysis: service='{}', errorRate={}, p99LatencyMs={}ms, symptoms={}, logSnippet='{}'",
                telemetry.service(),
                telemetry.errorRate(),
                telemetry.p99LatencyMs(),
                telemetry.symptoms(),
                telemetry.logSnippet());

        try {
            GeminiDiagnosticAiService.LlmDiagnosticResponse response = aiService.analyze(
                    telemetry.service(),
                    telemetry.logSnippet(),
                    String.join(", ", telemetry.symptoms()),
                    telemetry.errorRate(),
                    telemetry.p99LatencyMs()
            );

            if (response != null && response.affectedFile() != null) {
                LOG.info("Google Gemini LLM diagnosis status=SUCCESS: affectedFile={}:{}, confidenceScore={}, rootCause='{}', failureMechanism='{}'",
                        response.affectedFile(),
                        response.affectedLine(),
                        response.confidenceScore(),
                        response.rootCauseSummary(),
                        response.failureMechanism());

                return new DiagnosticReport(
                        response.rootCauseSummary(),
                        response.affectedFile(),
                        Math.max(1, response.affectedLine()),
                        response.failureMechanism(),
                        Math.min(1.0, Math.max(0.0, response.confidenceScore()))
                );
            }
        } catch (WebApplicationException wae) {
            String errorDetail = wae.getMessage() != null ? wae.getMessage() : wae.getClass().getSimpleName();
            if (wae.getResponse() != null) {
                try {
                    String responseBody = wae.getResponse().readEntity(String.class);
                    errorDetail += " -> Body: " + responseBody;
                } catch (ProcessingException | IllegalStateException ignored) {}
            }
            LOG.error("Google Gemini LLM diagnosis status=FALLBACK (reason: {}), using deterministic diagnosis for PaymentProcessor.java:42",
                    errorDetail);
        } catch (RuntimeException re) {
            String errorDetail = re.getMessage() != null ? re.getMessage() : re.getClass().getSimpleName();
            LOG.error("Google Gemini LLM diagnosis status=FALLBACK (reason: {}), using deterministic diagnosis for PaymentProcessor.java:42",
                    errorDetail);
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
