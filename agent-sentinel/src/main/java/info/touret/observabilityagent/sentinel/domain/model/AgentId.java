package info.touret.observabilityagent.sentinel.domain.model;

import java.util.Objects;

public record AgentId(String name) {

    public AgentId {
        Objects.requireNonNull(name, "Agent name must not be null");
        if (name.isBlank()) {
            throw new IllegalArgumentException("Agent name must not be blank");
        }
    }

    public static final AgentId SENTINEL = new AgentId("agent-sentinel");
    public static final AgentId DIAGNOSTIC = new AgentId("agent-diagnostic");
    public static final AgentId REMEDIATION = new AgentId("agent-remediation");
}
