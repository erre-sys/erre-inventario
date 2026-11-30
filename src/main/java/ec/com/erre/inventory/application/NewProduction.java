package ec.com.erre.inventory.application;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Data of a batch: the PREPARED item produced and what it used, each in any unit of its dimension.
 */
public record NewProduction(
        UUID itemId, BigDecimal quantity, String unit, String note, List<Used> consumptions) {

    public record Used(UUID itemId, BigDecimal quantity, String unit) {}

    public NewProduction {
        consumptions = consumptions == null ? List.of() : List.copyOf(consumptions);
    }
}
