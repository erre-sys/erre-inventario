package ec.com.erre.inventory.domain;

import java.util.UUID;

/** No supplier has the given id. */
public class SupplierNotFoundException extends RuntimeException {

    private final UUID id;

    public SupplierNotFoundException(UUID id) {
        super("Supplier not found: " + id);
        this.id = id;
    }

    public UUID id() {
        return id;
    }
}
