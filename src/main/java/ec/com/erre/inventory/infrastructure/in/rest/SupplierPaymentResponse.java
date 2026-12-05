package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.domain.SupplierPayment;
import ec.com.erre.inventory.domain.SupplierPayment.Method;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** A payment to a supplier (contract: {@code SupplierPayment}). Amounts in cents. */
record SupplierPaymentResponse(
        UUID id,
        long number,
        PurchaseResponse.SupplierRef supplier,
        LocalDate date,
        Method method,
        String reference,
        String notes,
        String amount,
        Status status,
        List<Allocation> allocations,
        String voidedBy,
        Instant voidedAt,
        String voidReason,
        String createdBy,
        Instant createdAt) {

    /** Contract: {@code PaymentStatus}. */
    enum Status {
        ACTIVE,
        VOIDED
    }

    record Allocation(UUID purchaseId, long purchaseNumber, String invoiceNumber, String amount) {}

    static SupplierPaymentResponse from(SupplierPayment payment) {
        var voided = payment.voided();
        var audit = payment.audit();
        return new SupplierPaymentResponse(
                payment.id(),
                payment.number(),
                new PurchaseResponse.SupplierRef(
                        payment.supplier().id(), payment.supplier().legalName()),
                payment.date(),
                payment.method(),
                payment.reference(),
                payment.notes(),
                Decimals.plain(Decimals.cents(payment.amount())),
                payment.active() ? Status.ACTIVE : Status.VOIDED,
                payment.allocations().stream()
                        .map(it ->
                                new Allocation(
                                        it.purchaseId(),
                                        it.purchaseNumber(),
                                        it.invoiceNumber(),
                                        Decimals.plain(Decimals.cents(it.amount()))))
                        .toList(),
                voided == null ? null : voided.by(),
                voided == null ? null : voided.at(),
                voided == null ? null : voided.reason(),
                audit == null ? null : audit.createdBy(),
                audit == null ? null : audit.createdAt());
    }
}
