package info.touret.mock;

public class PaymentProcessor {

    public double processPayment(Account account, double amount) {
        // Intentionally missing null check: triggers NullPointerException if account is null
        return account.getBalance() - amount;
    }
}
