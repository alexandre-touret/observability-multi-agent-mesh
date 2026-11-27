package info.touret.mock;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PaymentProcessorTest {

    @Test
    void shouldProcessPaymentForValidAccount() {
        PaymentProcessor processor = new PaymentProcessor();
        Account account = new Account("acc-1", 100.0);
        double remaining = processor.processPayment(account, 40.0);
        assertEquals(60.0, remaining);
    }

    @Test
    void shouldHandleNullAccountSafely() {
        PaymentProcessor processor = new PaymentProcessor();
        assertThrows(IllegalArgumentException.class, () -> processor.processPayment(null, 10.0));
    }
}
