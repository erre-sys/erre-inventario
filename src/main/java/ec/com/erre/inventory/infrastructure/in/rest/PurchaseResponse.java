package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.domain.Purchase;
import ec.com.erre.inventory.domain.PurchaseLine;
import ec.com.erre.inventory.domain.PurchaseStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * A purchase with its lines (contract: {@code Purchase}). Amounts in cents, costs up to 4 decimals.
 */
record PurchaseResponse(
        UUID id,
        long number,
        SupplierRef supplier,
        LocalDate date,
        LocalDate dueDate,
        String invoiceNumber,
        PurchaseStatus status,
        String notes,
        List<Line> items,
        String net,
        String vat,
        String total,
        String paid,
        String balance,
        Purchase.PaymentState paymentStatus,
        String confirmedBy,
        Instant confirmedAt,
        String voidedBy,
        Instant voidedAt,
        String voidReason,
        String createdBy,
        Instant createdAt,
        String updatedBy,
        Instant updatedAt) {

    record SupplierRef(UUID id, String legalName) {}

    record ItemRef(UUID id, String name) {}

    record Line(
            int line,
            ItemRef item,
            String unit,
            String quantity,
            String bonusQuantity,
            String unitPrice,
            String vatRate,
            String net,
            String vat,
            String total,
            String stockQuantity,
            String stockUnit,
            String unitCost,
            String unitCostWithVat,
            String lotCode,
            LocalDate expiryDate) {

        static Line from(PurchaseLine line) {
            return new Line(
                    line.line(),
                    new ItemRef(line.item().id(), line.item().name()),
                    line.unit(),
                    Decimals.compact(line.quantity()),
                    Decimals.compact(line.bonusQuantity()),
                    Decimals.compact(line.unitPrice()),
                    Decimals.compact(line.vatRate()),
                    Decimals.plain(line.net()),
                    Decimals.plain(line.vat()),
                    Decimals.plain(line.total()),
                    Decimals.compact(line.stockQuantity()),
                    line.stockUnit(),
                    Decimals.money(line.unitCost()),
                    Decimals.money(line.unitCostWithVat()),
                    line.lot() == null ? null : line.lot().code(),
                    line.lot() == null ? null : line.lot().expiryDate());
        }
    }

    static PurchaseResponse from(Purchase purchase) {
        var audit = purchase.audit();
        var confirmed = purchase.confirmed();
        var voided = purchase.voided();
        return new PurchaseResponse(
                purchase.id(),
                purchase.number(),
                new SupplierRef(purchase.supplier().id(), purchase.supplier().legalName()),
                purchase.date(),
                purchase.dueDate(),
                purchase.invoiceNumber(),
                purchase.status(),
                purchase.notes(),
                purchase.lines().stream().map(Line::from).toList(),
                Decimals.plain(purchase.net()),
                Decimals.plain(purchase.vat()),
                Decimals.plain(purchase.total()),
                Decimals.plain(Decimals.cents(purchase.paid())),
                Decimals.plain(Decimals.cents(purchase.balance())),
                purchase.paymentState(),
                confirmed == null ? null : confirmed.by(),
                confirmed == null ? null : confirmed.at(),
                voided == null ? null : voided.by(),
                voided == null ? null : voided.at(),
                voided == null ? null : voided.reason(),
                audit == null ? null : audit.createdBy(),
                audit == null ? null : audit.createdAt(),
                audit == null ? null : audit.updatedBy(),
                audit == null ? null : audit.updatedAt());
    }
}
