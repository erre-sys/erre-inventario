package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.domain.Purchase;
import ec.com.erre.inventory.domain.PurchaseStatus;
import java.time.LocalDate;
import java.util.UUID;

/** A purchase in a list (contract: {@code PurchaseSummary}). */
record PurchaseSummaryResponse(
        UUID id,
        long number,
        PurchaseResponse.SupplierRef supplier,
        LocalDate date,
        LocalDate dueDate,
        String invoiceNumber,
        PurchaseStatus status,
        int lines,
        String total,
        String balance,
        Purchase.PaymentState paymentStatus) {

    static PurchaseSummaryResponse from(Purchase purchase) {
        return new PurchaseSummaryResponse(
                purchase.id(),
                purchase.number(),
                new PurchaseResponse.SupplierRef(
                        purchase.supplier().id(), purchase.supplier().legalName()),
                purchase.date(),
                purchase.dueDate(),
                purchase.invoiceNumber(),
                purchase.status(),
                purchase.lines().size(),
                Decimals.plain(purchase.total()),
                Decimals.plain(Decimals.cents(purchase.balance())),
                purchase.paymentState());
    }
}
