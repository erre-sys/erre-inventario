package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.domain.Production;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A batch (contract: {@code Production}). */
record ProductionResponse(
        UUID id,
        long number,
        ItemRef item,
        String quantity,
        String stockUnit,
        String cost,
        String costWithVat,
        String unitCost,
        String unitCostWithVat,
        String note,
        String portionSize,
        Integer portions,
        String leftover,
        List<Used> consumptions,
        String createdBy,
        Instant createdAt) {

    record ItemRef(UUID id, String name) {}

    record Used(
            ItemRef item,
            String quantity,
            String stockUnit,
            String unitCost,
            String unitCostWithVat) {}

    static ProductionResponse from(Production production) {
        var audit = production.audit();
        return new ProductionResponse(
                production.id(),
                production.number(),
                new ItemRef(production.item().id(), production.item().name()),
                Decimals.compact(production.quantity()),
                production.stockUnit(),
                Decimals.money(production.cost()),
                Decimals.money(production.costWithVat()),
                Decimals.money(production.unitCost()),
                Decimals.money(production.unitCostWithVat()),
                production.note(),
                production.portionSize() == null
                        ? null
                        : Decimals.compact(production.portionSize()),
                production.portions(),
                production.leftover() == null ? null : Decimals.compact(production.leftover()),
                production.consumptions().stream()
                        .map(used ->
                                new Used(
                                        new ItemRef(used.item().id(), used.item().name()),
                                        Decimals.compact(used.quantity()),
                                        used.stockUnit(),
                                        Decimals.money(used.unitCost()),
                                        Decimals.money(used.unitCostWithVat())))
                        .toList(),
                audit == null ? null : audit.createdBy(),
                audit == null ? null : audit.createdAt());
    }
}
