package info.touret.observabilityagent.diagnostic.infrastructure.adapter.inbound.a2a;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import org.a2aproject.sdk.server.PublicAgentCard;
import org.a2aproject.sdk.spec.AgentCapabilities;
import org.a2aproject.sdk.spec.AgentCard;
import org.a2aproject.sdk.spec.AgentInterface;
import org.a2aproject.sdk.spec.AgentSkill;
import org.a2aproject.sdk.spec.TransportProtocol;

import java.util.List;

@ApplicationScoped
public final class AgentCardProducer {

    @Produces
    @PublicAgentCard
    public AgentCard agentCard() {
        return AgentCard.builder()
                .name("agent-diagnostic")
                .description("Diagnostic Agent for Root Cause Analysis")
                .version("1.0.0")
                .capabilities(AgentCapabilities.builder()
                        .streaming(false)
                        .pushNotifications(false)
                        .build())
                .defaultInputModes(List.of("text"))
                .defaultOutputModes(List.of("text"))
                .preferredTransport(TransportProtocol.HTTP_JSON.asString())
                .supportedInterfaces(List.of(
                        new AgentInterface(TransportProtocol.HTTP_JSON.asString(), "http://localhost:8082")
                ))
                .skills(List.of(
                        AgentSkill.builder()
                                .id("incident-diagnosis")
                                .name("Incident Diagnosis")
                                .description("Analyzes metrics and logs to identify root cause")
                                .tags(List.of("diagnosis", "observability"))
                                .build()
                ))
                .build();
    }
}
