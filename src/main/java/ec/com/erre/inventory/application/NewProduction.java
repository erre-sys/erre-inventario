package ec.com.erre.inventory.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Data of a batch: the PREPARED item produced and what it used, each in any unit of its dimension.
 * An item with lots needs the expiry date of the batch ({@code lotCode} is optional).
 */
public record NewProduction(
        UUID itemId,
        BigDecimal quantity,
        String unit,
        String note,
        List<Used> consumptions,
        String lotCode,
        LocalDate expiryDate) {

    /** A batch of an item without lots. */
    public NewProduction(
            UUID itemId, BigDecimal quantity, String unit, String note, List<Used> consumptions) {
        this(itemId, quantity, unit, note, consumptions, null, null);
    }

    public record Used(UUID itemId, BigDecimal quantity, String unit) {}

    public NewProduction {
        consumptions = consumptions == null ? List.of() : List.copyOf(consumptions);
    }
}
