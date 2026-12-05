package ec.com.erre.inventory.domain;

import java.util.UUID;

/** No payment has the given id. */
public class SupplierPaymentNotFoundException extends RuntimeException {

    private final UUID id;

    public SupplierPaymentNotFoundException(UUID id) {
        super("Supplier payment not found: " + id);
        this.id = id;
    }

    public UUID id() {
        return id;
    }
}
