package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.domain.Lot;
import ec.com.erre.inventory.domain.Movement.DocumentType;
import java.time.LocalDate;
import java.util.UUID;

/** A lot of an item (contract: {@code Lot}). Quantities in the stock unit. */
record LotResponse(
        UUID id,
        PurchaseResponse.ItemRef item,
        String stockUnit,
        String code,
        LocalDate expiryDate,
        LocalDate receivedOn,
        String received,
        String quantity,
        Source source) {

    record Source(DocumentType type, UUID id, long number) {}

    static LotResponse from(Lot lot) {
        return new LotResponse(
                lot.id(),
                new PurchaseResponse.ItemRef(lot.item().id(), lot.item().name()),
                lot.stockUnit(),
                lot.info().code(),
                lot.info().expiryDate(),
                lot.receivedOn(),
                Decimals.compact(lot.received()),
                Decimals.compact(lot.quantity()),
                new Source(lot.source().type(), lot.source().id(), lot.source().number()));
    }
}
