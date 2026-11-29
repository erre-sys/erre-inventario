package ec.com.erre.inventory.domain;

/** The purchase is not in a state that allows the operation (a confirmed one cannot change). */
public class InvalidPurchaseStateException extends RuntimeException {

    private final long number;
    private final PurchaseStatus status;

    public InvalidPurchaseStateException(long number, PurchaseStatus status) {
        super("Purchase " + number + " is " + status);
        this.number = number;
        this.status = status;
    }

    public long number() {
        return number;
    }

    public PurchaseStatus status() {
        return status;
    }
}
