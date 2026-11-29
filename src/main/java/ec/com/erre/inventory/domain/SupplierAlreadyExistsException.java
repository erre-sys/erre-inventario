package ec.com.erre.inventory.domain;

/** Another supplier already has the given identification. */
public class SupplierAlreadyExistsException extends RuntimeException {

    private final Identification identification;

    public SupplierAlreadyExistsException(Identification identification) {
        super("Supplier already exists: " + identification);
        this.identification = identification;
    }

    public Identification identification() {
        return identification;
    }
}
