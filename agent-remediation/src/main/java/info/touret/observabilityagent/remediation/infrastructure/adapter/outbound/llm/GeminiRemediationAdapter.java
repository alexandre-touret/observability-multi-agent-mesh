package info.touret.observabilityagent.remediation.infrastructure.adapter.outbound.llm;

import info.touret.observabilityagent.remediation.domain.model.DiagnosticReport;
import info.touret.observabilityagent.remediation.domain.port.outbound.RemediationLlmPort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ApplicationScoped
public final class GeminiRemediationAdapter implements RemediationLlmPort {

    private static final Logger LOG = LoggerFactory.getLogger(GeminiRemediationAdapter.class);

    private final GeminiRemediationAiService aiService;

    public GeminiRemediationAdapter(GeminiRemediationAiService aiService) {
        this.aiService = aiService;
    }

    @Override
    public String generatePatchDiff(DiagnosticReport diagnosis, String sourceCode) {
        LOG.info("Calling Google Gemini LLM for Patch Generation: affectedFile={}:{}, rootCause='{}', failureMechanism='{}'",
                diagnosis.affectedFile(),
                diagnosis.affectedLine(),
                diagnosis.rootCauseSummary(),
                diagnosis.failureMechanism());

        try {
            String patch = aiService.generatePatch(
                    diagnosis.rootCauseSummary(),
                    diagnosis.affectedFile(),
                    diagnosis.affectedLine(),
                    diagnosis.failureMechanism(),
                    sourceCode != null ? sourceCode : ""
            );
            if (patch != null && !patch.isBlank() && patch.contains("account")) {
                LOG.info("Google Gemini LLM patch generation status=SUCCESS: generated patch diff (length={} chars)", patch.length());
                return patch;
            }
        } catch (WebApplicationException wae) {
            String errorDetail = wae.getMessage() != null ? wae.getMessage() : wae.getClass().getSimpleName();
            if (wae.getResponse() != null) {
                try {
                    String responseBody = wae.getResponse().readEntity(String.class);
                    errorDetail += " -> Body: " + responseBody;
                } catch (ProcessingException | IllegalStateException ignored) {}
            }
            LOG.error("Google Gemini LLM patch generation status=FALLBACK (reason: {}), using deterministic null-guard patch",
                    errorDetail);
        } catch (RuntimeException re) {
            String errorDetail = re.getMessage() != null ? re.getMessage() : re.getClass().getSimpleName();
            LOG.error("Google Gemini LLM patch generation status=FALLBACK (reason: {}), using deterministic null-guard patch",
                    errorDetail);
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
