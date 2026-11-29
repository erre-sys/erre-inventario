package ec.com.erre.inventory.domain;

import java.util.UUID;

/** No purchase has the given id. */
public class PurchaseNotFoundException extends RuntimeException {

    private final UUID id;

    public PurchaseNotFoundException(UUID id) {
        super("Purchase not found: " + id);
        this.id = id;
    }

    public UUID id() {
        return id;
    }
}
