package info.touret.observabilityagent.remediation.infrastructure.adapter.outbound.llm;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import io.quarkiverse.langchain4j.RegisterAiService;

@RegisterAiService
public interface GeminiRemediationAiService {

    @SystemMessage("""
            You are an expert SRE and automated software repair engineer.
            Given a root cause diagnosis and the existing Java source file, provide a minimal, non-regressive fix.
            For null pointer issues on method parameters, guard against null by throwing an IllegalArgumentException("Account must not be null").
            Output ONLY the unified diff patch or replacement code block.
            """)
    @UserMessage("""
            Root Cause: {rootCause}
            Affected File: {file}
            Affected Line: {line}
            Failure Mechanism: {mechanism}

            Current Source Code:
            {sourceCode}
            """)
    String generatePatch(String rootCause, String file, int line, String mechanism, String sourceCode);
}
