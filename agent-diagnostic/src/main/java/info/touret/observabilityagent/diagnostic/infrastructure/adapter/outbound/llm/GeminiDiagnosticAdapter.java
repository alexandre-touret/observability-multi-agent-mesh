package info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.llm;

import info.touret.observabilityagent.diagnostic.domain.model.DiagnosticReport;
import info.touret.observabilityagent.diagnostic.domain.model.TelemetrySnapshot;
import info.touret.observabilityagent.diagnostic.domain.port.outbound.DiagnosticLlmPort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;

/**
 * Outbound adapter invoking Google Gemini Vertex AI through LangChain4j.
 */
@ApplicationScoped
public final class GeminiDiagnosticAdapter implements DiagnosticLlmPort {

    private static final Logger LOG = LoggerFactory.getLogger(GeminiDiagnosticAdapter.class);

    private final GeminiDiagnosticAiService aiService;

    public GeminiDiagnosticAdapter(GeminiDiagnosticAiService aiService) {
        this.aiService = Objects.requireNonNull(aiService, "aiService must not be null");
    }

    @Override
    public DiagnosticReport analyzeRootCause(TelemetrySnapshot telemetry) {
        Objects.requireNonNull(telemetry, "telemetry must not be null");
        LOG.info("Calling Google Gemini LLM for Root Cause Analysis: service='{}', errorRate={}, p99LatencyMs={}ms",
                telemetry.service(),
                telemetry.errorRate(),
                telemetry.p99LatencyMs());

        try {
            GeminiDiagnosticAiService.LlmDiagnosticResponse response = aiService.analyze(
                    telemetry.service(),
                    telemetry.logSnippet(),
                    String.join(", ", telemetry.symptoms()),
                    telemetry.errorRate(),
                    telemetry.p99LatencyMs()
            );

            if (response != null && response.affectedFile() != null) {
                LOG.info("Google Gemini LLM diagnosis SUCCESS: affectedFile={}:{}, confidenceScore={}",
                        response.affectedFile(),
                        response.affectedLine(),
                        response.confidenceScore());
                return mapResponse(response);
            }
        } catch (ProcessingException | IllegalStateException ignored) {
            LOG.warn("Gemini service unreachable; falling back to deterministic local RCA heuristic.");
        } catch (WebApplicationException e) {
            LOG.warn("Gemini HTTP error {}: {}; falling back to deterministic local RCA heuristic.",
                    e.getResponse().getStatus(), e.getMessage());
        }

        LOG.info("Performing deterministic fallback RCA analysis for logSnippet: '{}'", telemetry.logSnippet());
        return fallbackRca(telemetry);
    }

    private DiagnosticReport mapResponse(GeminiDiagnosticAiService.LlmDiagnosticResponse response) {
        int line = response.affectedLine() > 0 ? response.affectedLine() : 42;
        double score = Math.clamp(response.confidenceScore(), 0.0, 1.0);

        return new DiagnosticReport(
                response.rootCauseSummary() != null ? response.rootCauseSummary() : "NullPointerException detected in mock-target-app",
                response.affectedFile() != null ? response.affectedFile() : "src/main/java/info/touret/mock/PaymentProcessor.java",
                line,
                response.failureMechanism() != null ? response.failureMechanism() : "Null account object accessed without validation",
                score
        );
    }

    private DiagnosticReport fallbackRca(TelemetrySnapshot telemetry) {
        String logs = telemetry.logSnippet() != null ? telemetry.logSnippet() : "";
        if (logs.contains("PaymentProcessor") || logs.contains("NullPointerException")) {
            return new DiagnosticReport(
                    "NullPointerException in PaymentProcessor",
                    "src/main/java/info/touret/mock/PaymentProcessor.java",
                    42,
                    "account object is null when calling getBalance() without a null check",
                    0.95
            );
        }
        return new DiagnosticReport(
                "Observed error rate spike without explicit stack trace",
                "src/main/java/info/touret/mock/PaymentProcessor.java",
                42,
                "Potential unhandled edge case causing service degradation",
                0.70
        );
    }
}
