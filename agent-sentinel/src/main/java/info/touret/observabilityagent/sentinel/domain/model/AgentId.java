package info.touret.observabilityagent.sentinel.domain.model;

import java.util.Objects;

/**
 * Strongly-typed Value Object identifying a registered agent in the mesh.
 * <p>This object is immutable and unconditionally thread-safe.</p>
 *
 * @param name non-blank identifier name of the agent
 */
public record AgentId(String name) {

    public static final AgentId SENTINEL = new AgentId("agent-sentinel");
    public static final AgentId DIAGNOSTIC = new AgentId("agent-diagnostic");
    public static final AgentId REMEDIATION = new AgentId("agent-remediation");

    public AgentId {
        Objects.requireNonNull(name, "Agent name must not be null");
        if (name.isBlank()) {
            throw new IllegalArgumentException("Agent name must not be blank");
        }
    }

    /**
     * Creates an AgentId instance from a raw string.
     *
     * @param name agent name string
     * @return AgentId instance
     */
    public static AgentId of(String name) {
        return new AgentId(name);
    }
}
