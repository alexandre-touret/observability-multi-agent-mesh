package info.touret.observabilityagent.sentinel.infrastructure.adapter.outbound.a2a;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class A2aProtobufCompatibilityTest {

    @Test
    @DisplayName("Verify Protobuf RuntimeVersion is present and AgentCard class can be initialized without LinkageError")
    void shouldLoadA2aGrpcAgentCardWithoutNoClassDefFoundError() {
        assertDoesNotThrow(() -> {
            Class<?> agentCardClass = Class.forName("org.a2aproject.sdk.grpc.AgentCard");
            assertNotNull(agentCardClass);
        }, "A2A Protobuf classes must be loadable without NoClassDefFoundError or LinkageError");
    }
}
