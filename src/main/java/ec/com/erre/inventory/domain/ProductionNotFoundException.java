package ec.com.erre.inventory.domain;

import java.util.UUID;

/** No production has the given id. */
public class ProductionNotFoundException extends RuntimeException {

    private final UUID id;

    public ProductionNotFoundException(UUID id) {
        super("Production not found: " + id);
        this.id = id;
    }

    public UUID id() {
        return id;
    }
}
