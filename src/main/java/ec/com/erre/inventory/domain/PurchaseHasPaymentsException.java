package ec.com.erre.inventory.domain;

/** A purchase with active payments cannot be voided: its payments are voided first. */
public class PurchaseHasPaymentsException extends RuntimeException {

    private final long number;

    public PurchaseHasPaymentsException(long number) {
        super("Purchase " + number + " has active payments");
        this.number = number;
    }

    public long number() {
        return number;
    }
}
