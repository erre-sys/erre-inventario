package ec.com.erre.inventory.domain;

import ec.com.erre.inventory.domain.Movement.DocumentRef;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Part of the stock of an item that entered together and expires the same day. Exits take the lot
 * that expires first (FEFO). Quantities in the stock unit of the item.
 *
 * @param received what entered
 * @param quantity what is left
 * @param source the purchase or production it came from
 */
public record Lot(
        UUID id,
        ItemRef item,
        String stockUnit,
        LotInfo info,
        LocalDate receivedOn,
        BigDecimal received,
        BigDecimal quantity,
        DocumentRef source) {

    public Lot {
        if (id == null || item == null || stockUnit == null || info == null || receivedOn == null) {
            throw new IllegalArgumentException("Id, item, unit, lot and day are required");
        }
        if (received == null || received.signum() <= 0) {
            throw new IllegalArgumentException("What enters must be positive");
        }
        if (quantity == null || quantity.signum() < 0 || quantity.compareTo(received) > 0) {
            throw new IllegalArgumentException("What is left goes from 0 to what entered");
        }
        if (source == null) {
            throw new IllegalArgumentException("The source is required");
        }
    }

    /** A new lot, whole. */
    public static Lot received(
            ItemRef item,
            String stockUnit,
            LotInfo info,
            LocalDate on,
            BigDecimal quantity,
            DocumentRef source) {
        return new Lot(UUID.randomUUID(), item, stockUnit, info, on, quantity, quantity, source);
    }

    /** Nothing of it has left. */
    public boolean untouched() {
        return quantity.compareTo(received) == 0;
    }

    /** The lot with less left; at most what it has. */
    public Lot take(BigDecimal amount) {
        if (amount.signum() < 0 || amount.compareTo(quantity) > 0) {
            throw new IllegalArgumentException("A lot gives from 0 to what it has");
        }
        return new Lot(
                id, item, stockUnit, info, receivedOn, received, quantity.subtract(amount), source);
    }
}
