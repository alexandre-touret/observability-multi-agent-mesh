package info.touret.observabilityagent.remediation.infrastructure.adapter.inbound.a2a;

import org.a2aproject.sdk.spec.AgentCard;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RemediationAgentCardTest {

    @Test
    void shouldProduceValidAgentCard() {
        AgentCardProducer producer = new AgentCardProducer();
        AgentCard card = producer.agentCard();

        assertNotNull(card);
        assertEquals("agent-remediation", card.name());
        assertFalse(card.skills().isEmpty());
        assertEquals("incident-remediation", card.skills().getFirst().id());
        assertFalse(card.supportedInterfaces().isEmpty());
    }
}
