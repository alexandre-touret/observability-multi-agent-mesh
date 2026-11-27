package info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.llm;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import io.quarkiverse.langchain4j.RegisterAiService;

@RegisterAiService
public interface GeminiDiagnosticAiService {

    record LlmDiagnosticResponse(
            String rootCauseSummary,
            String affectedFile,
            int affectedLine,
            String failureMechanism,
            double confidenceScore
    ) {}

    @SystemMessage("""
            You are an expert SRE and Java Root Cause Analysis (RCA) diagnostic agent.
            Analyze the provided telemetry error log and symptoms to pinpoint the exact failure cause.
            Return a structured diagnosis identifying the faulty file, line number, failure mechanism, and confidence score.
            """)
    @UserMessage("""
            Service: {service}
            Log message: {logMessage}
            Symptoms: {symptoms}
            Error Rate: {errorRate}
            Latency (ms): {latency}
            """)
    LlmDiagnosticResponse analyze(String service, String logMessage, String symptoms, double errorRate, long latency);
}
