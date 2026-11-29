package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.domain.Movement;
import ec.com.erre.inventory.domain.Movement.DocumentType;
import ec.com.erre.inventory.domain.MovementType;
import ec.com.erre.inventory.domain.MovementType.Direction;
import java.time.Instant;
import java.util.UUID;

/** A line of the kardex (contract: {@code Movement}). */
record MovementResponse(
        UUID id,
        ItemRef item,
        MovementType type,
        Direction direction,
        String quantity,
        String unitCost,
        String unitCostWithVat,
        String balance,
        String averageCost,
        String averageCostWithVat,
        Document document,
        String note,
        Instant occurredAt,
        String createdBy) {

    record ItemRef(UUID id, String name) {}

    record Document(DocumentType type, UUID id, long number) {}

    static MovementResponse from(Movement movement) {
        var document = movement.document();
        return new MovementResponse(
                movement.id(),
                new ItemRef(movement.item().id(), movement.item().name()),
                movement.type(),
                movement.direction(),
                Decimals.compact(movement.quantity()),
                Decimals.money(movement.unitCost()),
                Decimals.money(movement.unitCostWithVat()),
                Decimals.compact(movement.balance()),
                Decimals.money(movement.averageCost()),
                Decimals.money(movement.averageCostWithVat()),
                document == null
                        ? null
                        : new Document(document.type(), document.id(), document.number()),
                movement.note(),
                movement.occurredAt(),
                movement.createdBy());
    }
}
