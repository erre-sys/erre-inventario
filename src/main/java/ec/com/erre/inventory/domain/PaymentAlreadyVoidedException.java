package ec.com.erre.inventory.domain;

/** The payment was already voided. */
public class PaymentAlreadyVoidedException extends RuntimeException {

    private final long number;

    public PaymentAlreadyVoidedException(long number) {
        super("Payment " + number + " is already voided");
        this.number = number;
    }

    public long number() {
        return number;
    }
}
