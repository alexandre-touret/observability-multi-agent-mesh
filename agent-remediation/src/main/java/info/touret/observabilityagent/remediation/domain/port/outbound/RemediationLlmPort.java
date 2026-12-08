package info.touret.observabilityagent.remediation.domain.port.outbound;

import info.touret.observabilityagent.remediation.domain.model.DiagnosticReport;

/**
 * Outbound port (SPI) for generating code patch diffs via LLM.
 */
public interface RemediationLlmPort {

    /**
     * Generates a unified git patch diff from the diagnostic report and existing source code.
     *
     * @param diagnosis diagnostic analysis
     * @param sourceCode original source code content
     * @return unified diff string
     */
    String generatePatchDiff(DiagnosticReport diagnosis, String sourceCode);
}
