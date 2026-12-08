package info.touret.observabilityagent.diagnostic.infrastructure.adapter.inbound.a2a;

import org.a2aproject.sdk.spec.AgentCard;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DiagnosticAgentCardTest {

    @Test
    void shouldProduceValidAgentCard() {
        AgentCardProducer producer = new AgentCardProducer();
        AgentCard card = producer.agentCard();

        assertNotNull(card);
        assertEquals("agent-diagnostic", card.name());
        assertFalse(card.skills().isEmpty());
        assertEquals("incident-diagnosis", card.skills().getFirst().id());
        assertFalse(card.supportedInterfaces().isEmpty());
    }
}
