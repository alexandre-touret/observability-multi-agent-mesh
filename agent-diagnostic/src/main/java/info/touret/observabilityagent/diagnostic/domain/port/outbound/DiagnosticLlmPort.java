package info.touret.observabilityagent.diagnostic.domain.port.outbound;

import info.touret.observabilityagent.diagnostic.domain.exception.DiagnosisException;
import info.touret.observabilityagent.diagnostic.domain.model.DiagnosticReport;
import info.touret.observabilityagent.diagnostic.domain.model.TelemetrySnapshot;

/**
 * Outbound port (SPI) abstracting Root Cause Analysis performed by an external AI service.
 */
public interface DiagnosticLlmPort {

    /**
     * Analyzes incident telemetry using an LLM to identify defect location and root cause.
     *
     * @param telemetry incident telemetry containing symptoms and stack traces
     * @return a structured DiagnosticReport
     * @throws NullPointerException if {@code telemetry} is {@code null}
     * @throws DiagnosisException if LLM invocation or JSON parsing fails unrecoverably
     */
    DiagnosticReport analyzeRootCause(TelemetrySnapshot telemetry);
}
