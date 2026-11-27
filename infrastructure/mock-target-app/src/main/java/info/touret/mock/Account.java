package info.touret.mock;

public record Account(String id, double balance) {
    public double getBalance() {
        return balance;
    }
}
