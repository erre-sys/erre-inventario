package ec.com.erre.inventory.application;

import ec.com.erre.inventory.domain.Item;
import ec.com.erre.inventory.domain.Stock;
import ec.com.erre.inventory.domain.Unit;
import ec.com.erre.inventory.domain.port.EventPublisher;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * What inventory tells the other services (ADR 0031; contract in {@code
 * asyncapi/inventory-events.yaml}). Each event carries the whole new state, so a service that keeps
 * a copy (erre-recetas) never has to call back. Amounts and quantities go as text.
 */
@Component
public class InventoryEvents {

    public static final String UNIT_CHANGED = "inventory.unit.changed";
    public static final String ITEM_CHANGED = "inventory.item.changed";
    public static final String ITEM_COST_CHANGED = "inventory.item-cost.changed";
    public static final String PRODUCTION_APPLIED = "inventory.production.applied";
    public static final String PRODUCTION_REJECTED = "inventory.production.rejected";

    private final EventPublisher events;

    public InventoryEvents(EventPublisher events) {
        this.events = events;
    }

    /**
     * Data of {@value #UNIT_CHANGED}, version 1: a unit of measure, so recipes shows and reads
     * quantities in the same units as inventory.
     *
     * @param baseFactor how many base units of its dimension it holds (1 kg = 1000 g)
     */
    public record UnitChanged(
            String code,
            String name,
            String dimension,
            String baseFactor,
            boolean standard,
            boolean active) {

        static UnitChanged of(Unit unit) {
            return new UnitChanged(
                    unit.code(),
                    unit.name(),
                    unit.dimension().name(),
                    text(unit.baseFactor()),
                    unit.standard(),
                    unit.active());
        }
    }

    /** Data of {@value #ITEM_CHANGED}, version 1. */
    public record ItemChanged(
            UUID itemId,
            String name,
            String kind,
            UUID categoryId,
            String stockUnit,
            String dimension,
            String gramsPerUnit,
            String yieldPercent,
            String portionSize,
            boolean tracksLots,
            boolean active) {

        static ItemChanged of(Item item) {
            return new ItemChanged(
                    item.id(),
                    item.name(),
                    item.kind().name(),
                    item.category().id(),
                    item.stockUnit(),
                    item.dimension().name(),
                    text(item.gramsPerUnit()),
                    text(item.yieldPercent()),
                    text(item.portionSize()),
                    item.tracksLots(),
                    item.active());
        }
    }

    /** Data of {@value #ITEM_COST_CHANGED}, version 1: costs per stock unit, 6 decimals. */
    public record ItemCostChanged(
            UUID itemId,
            String averageCost,
            String averageCostWithVat,
            String lastCost,
            String lastCostWithVat) {

        static ItemCostChanged of(Stock stock) {
            return new ItemCostChanged(
                    stock.itemId(),
                    text(stock.averageCost()),
                    text(stock.averageCostWithVat()),
                    text(stock.lastCost()),
                    text(stock.lastCostWithVat()));
        }
    }

    /**
     * Data of {@value #PRODUCTION_APPLIED}, version 1: the batch of erre-recetas became this
     * production, with the real cost of what it consumed.
     */
    public record ProductionApplied(
            UUID batchId,
            UUID productionId,
            long productionNumber,
            String quantity,
            String stockUnit,
            String unitCost,
            String unitCostWithVat) {}

    /**
     * Data of {@value #PRODUCTION_REJECTED}, version 1. Nothing of the batch was applied.
     *
     * @param code {@code INSUFFICIENT_STOCK} or {@code INVALID_BATCH}
     * @param detail in Spanish, to show it as it is
     * @param itemId the item that stopped it, when there is one
     * @param field the field of the batch that is wrong ({@code consumptions[0].unit}), when the
     *     code is {@code INVALID_BATCH}
     * @param available stock of the item, in its stock unit, for {@code INSUFFICIENT_STOCK}
     * @param requested what the batch needed of it, in the same unit
     */
    public record ProductionRejected(
            UUID batchId,
            String code,
            String detail,
            UUID itemId,
            String field,
            String available,
            String requested,
            String stockUnit) {}

    public void unitChanged(Unit unit) {
        events.publish(UNIT_CHANGED, 1, UnitChanged.of(unit));
    }

    public void itemChanged(Item item) {
        events.publish(ITEM_CHANGED, 1, ItemChanged.of(item));
    }

    /** Only when an average cost changed: entering at the average cost or leaving changes none. */
    public void costChanged(Stock before, Stock after) {
        if (before.averageCost().compareTo(after.averageCost()) != 0
                || before.averageCostWithVat().compareTo(after.averageCostWithVat()) != 0
                || !same(before.lastCost(), after.lastCost())
                || !same(before.lastCostWithVat(), after.lastCostWithVat())) {
            events.publish(ITEM_COST_CHANGED, 1, ItemCostChanged.of(after));
        }
    }

    /** Every item of a document: the stock before it, and after. */
    public void costsChanged(Map<UUID, Stock> before, Collection<Stock> after) {
        after.forEach(stock -> costChanged(before.get(stock.itemId()), stock));
    }

    /** The current costs, even if they did not change: for the initial load of other services. */
    public void costIs(Stock stock) {
        events.publish(ITEM_COST_CHANGED, 1, ItemCostChanged.of(stock));
    }

    public void productionApplied(ProductionApplied data) {
        events.publish(PRODUCTION_APPLIED, 1, data);
    }

    public void productionRejected(ProductionRejected data) {
        events.publish(PRODUCTION_REJECTED, 1, data);
    }

    /** Plain text, without exponent ({@code "0.000100"}); null stays null. */
    static String text(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static boolean same(BigDecimal one, BigDecimal other) {
        return one == null ? other == null : other != null && one.compareTo(other) == 0;
    }
}
