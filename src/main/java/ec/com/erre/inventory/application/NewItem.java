package ec.com.erre.inventory.application;

import ec.com.erre.inventory.domain.ItemKind;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Data to create an item.
 *
 * @param stockUnit code of the unit the stock is counted in; must be active
 * @param gramsPerUnit optional; only for a stock unit counted in units
 * @param tracksLots keep its stock in lots with an expiry date
 * @param portionSize optional; only for a preparation: what one portion weighs, in the stock unit
 */
public record NewItem(
        String name,
        ItemKind kind,
        UUID categoryId,
        String stockUnit,
        BigDecimal minimumStock,
        BigDecimal gramsPerUnit,
        boolean tracksLots,
        BigDecimal portionSize) {

    /** Without portions. */
    public NewItem(
            String name,
            ItemKind kind,
            UUID categoryId,
            String stockUnit,
            BigDecimal minimumStock,
            BigDecimal gramsPerUnit,
            boolean tracksLots) {
        this(name, kind, categoryId, stockUnit, minimumStock, gramsPerUnit, tracksLots, null);
    }

    /** Without lots. */
    public NewItem(
            String name,
            ItemKind kind,
            UUID categoryId,
            String stockUnit,
            BigDecimal minimumStock,
            BigDecimal gramsPerUnit) {
        this(name, kind, categoryId, stockUnit, minimumStock, gramsPerUnit, false);
    }
}
