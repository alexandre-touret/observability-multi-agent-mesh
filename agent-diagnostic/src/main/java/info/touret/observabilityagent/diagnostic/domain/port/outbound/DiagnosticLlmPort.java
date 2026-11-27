package info.touret.observabilityagent.diagnostic.domain.port.outbound;

import info.touret.observabilityagent.diagnostic.domain.model.DiagnosticReport;
import info.touret.observabilityagent.diagnostic.domain.model.TelemetrySnapshot;

public interface DiagnosticLlmPort {

    DiagnosticReport analyzeRootCause(TelemetrySnapshot telemetry);
}
