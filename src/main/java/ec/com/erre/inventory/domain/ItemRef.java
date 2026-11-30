package ec.com.erre.inventory.domain;

import java.util.UUID;

/** An item referenced from a document or a movement, with its name for display. */
public record ItemRef(UUID id, String name) {

    public static ItemRef of(Item item) {
        return new ItemRef(item.id(), item.name());
    }
}
