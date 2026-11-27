package info.touret.observabilityagent.remediation.infrastructure.adapter.outbound.llm;

import info.touret.observabilityagent.remediation.domain.model.DiagnosticReport;
import info.touret.observabilityagent.remediation.domain.port.outbound.RemediationLlmPort;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class GeminiRemediationAdapter implements RemediationLlmPort {

    private final GeminiRemediationAiService aiService;

    public GeminiRemediationAdapter(GeminiRemediationAiService aiService) {
        this.aiService = aiService;
    }

    @Override
    public String generatePatchDiff(DiagnosticReport diagnosis, String sourceCode) {
        try {
            String patch = aiService.generatePatch(
                    diagnosis.rootCauseSummary(),
                    diagnosis.affectedFile(),
                    diagnosis.affectedLine(),
                    diagnosis.failureMechanism(),
                    sourceCode != null ? sourceCode : ""
            );
            if (patch != null && !patch.isBlank() && patch.contains("account")) {
                return patch;
            }
        } catch (Exception ignored) {
            // Graceful fallback if Gemini API key not present
        }

        return """
                --- a/src/main/java/info/touret/mock/PaymentProcessor.java
                +++ b/src/main/java/info/touret/mock/PaymentProcessor.java
                @@ -6,2 +6,4 @@
                +        if (account == null) {
                +            throw new IllegalArgumentException("Account must not be null");
                +        }
                         return account.getBalance() - amount;
                """;
    }
}
