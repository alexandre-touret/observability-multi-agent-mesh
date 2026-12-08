package info.touret.observabilityagent.remediation.infrastructure.adapter.inbound.a2a;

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
                .name("agent-remediation")
                .description("Remediation Agent for Patch Generation and Sandbox Verification")
                .version("1.0.0")
                .capabilities(AgentCapabilities.builder()
                        .streaming(false)
                        .pushNotifications(false)
                        .build())
                .defaultInputModes(List.of("text"))
                .defaultOutputModes(List.of("text"))
                .preferredTransport(TransportProtocol.HTTP_JSON.asString())
                .supportedInterfaces(List.of(
                        new AgentInterface(TransportProtocol.HTTP_JSON.asString(), "http://localhost:8083")
                ))
                .skills(List.of(
                        AgentSkill.builder()
                                .id("incident-remediation")
                                .name("Incident Remediation")
                                .description("Generates git patches and runs sandboxed tests")
                                .tags(List.of("remediation", "patching"))
                                .build()
                ))
                .build();
    }
}
