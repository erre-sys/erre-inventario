package ec.com.erre.inventory.domain;

import ec.com.erre.inventory.domain.MovementType.Direction;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A line of the kardex: what moved, at which cost per stock unit, and the stock and average costs
 * right after it. Only added, never changed.
 *
 * @param item the item, with its name for display
 * @param document what originated it (a purchase, a production); null for exits and adjustments
 * @param occurredAt when it was stored; null before
 * @param createdBy who made it; null before it is stored
 */
public record Movement(
        UUID id,
        ItemRef item,
        MovementType type,
        Direction direction,
        BigDecimal quantity,
        BigDecimal unitCost,
        BigDecimal unitCostWithVat,
        BigDecimal balance,
        BigDecimal averageCost,
        BigDecimal averageCostWithVat,
        DocumentRef document,
        String note,
        Instant occurredAt,
        String createdBy) {

    /** The document a movement comes from. */
    public record DocumentRef(DocumentType type, UUID id, long number) {}

    /** Kinds of documents that move the stock. */
    public enum DocumentType {
        PURCHASE,
        PRODUCTION
    }

    public Movement {
        if (id == null || item == null || type == null || direction == null) {
            throw new IllegalArgumentException("Id, item, type and direction are required");
        }
        if (type.direction() != null && type.direction() != direction) {
            throw new IllegalArgumentException(type + " moves " + type.direction());
        }
        if (quantity == null || quantity.signum() <= 0) {
            throw new IllegalArgumentException("A movement must have a positive quantity");
        }
    }

    /** The movement that took the stock from before to after, at the given costs per unit. */
    public static Movement of(
            ItemRef item,
            MovementType type,
            Stock before,
            Stock after,
            BigDecimal unitCost,
            BigDecimal unitCostWithVat,
            DocumentRef document,
            String note) {
        var difference = after.quantity().subtract(before.quantity());
        return new Movement(
                UUID.randomUUID(),
                item,
                type,
                difference.signum() >= 0 ? Direction.IN : Direction.OUT,
                difference.abs(),
                unitCost,
                unitCostWithVat,
                after.quantity(),
                after.averageCost(),
                after.averageCostWithVat(),
                document,
                note,
                null,
                null);
    }
}
