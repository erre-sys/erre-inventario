package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.domain.Dimension;
import ec.com.erre.inventory.domain.ItemKind;
import ec.com.erre.inventory.domain.port.StockEntry;
import java.util.UUID;

/** Stock and costs of an item (contract: {@code StockEntry}). */
record StockEntryResponse(
        ItemRef item,
        ItemKind kind,
        String category,
        String stockUnit,
        Dimension dimension,
        String quantity,
        String minimumStock,
        boolean low,
        String averageCost,
        String averageCostWithVat,
        String lastCost,
        String lastCostWithVat,
        boolean active) {

    record ItemRef(UUID id, String name) {}

    static StockEntryResponse from(StockEntry entry) {
        var stock = entry.stock();
        return new StockEntryResponse(
                new ItemRef(stock.itemId(), entry.name()),
                entry.kind(),
                entry.category(),
                entry.stockUnit(),
                entry.dimension(),
                Decimals.compact(stock.quantity()),
                Decimals.compact(entry.minimumStock()),
                entry.low(),
                Decimals.money(stock.averageCost()),
                Decimals.money(stock.averageCostWithVat()),
                Decimals.moneyOrNull(stock.lastCost()),
                Decimals.moneyOrNull(stock.lastCostWithVat()),
                entry.active());
    }
}
