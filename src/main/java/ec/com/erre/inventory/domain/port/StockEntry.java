package ec.com.erre.inventory.domain.port;

import ec.com.erre.inventory.domain.Dimension;
import ec.com.erre.inventory.domain.ItemKind;
import ec.com.erre.inventory.domain.Stock;
import java.math.BigDecimal;

/** A row of the stock list: the item, its minimum and its stock. */
public record StockEntry(
        Stock stock,
        String name,
        ItemKind kind,
        String category,
        String stockUnit,
        Dimension dimension,
        BigDecimal minimumStock,
        boolean active) {

    /** The stock is below the minimum. */
    public boolean low() {
        return stock.quantity().compareTo(minimumStock) < 0;
    }
}
