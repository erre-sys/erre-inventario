package ec.com.erre.inventory.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * A purchase from a supplier. A DRAFT can be replaced; confirming it puts its stock in; voiding a
 * confirmed one takes that stock back out.
 *
 * @param number consecutive number in the business; 0 until it is stored
 * @param dueDate date plus the credit days of the supplier
 * @param paid what the active payments paid of it; 0 unless it is confirmed
 * @param confirmed who confirmed it and when; null until then
 * @param voided who voided it, when and why; null until then
 * @param audit who created and changed it; null until it is stored
 */
public record Purchase(
        UUID id,
        long number,
        SupplierRef supplier,
        LocalDate date,
        LocalDate dueDate,
        String invoiceNumber,
        PurchaseStatus status,
        String notes,
        List<PurchaseLine> lines,
        BigDecimal paid,
        Stamp confirmed,
        VoidStamp voided,
        Audit audit) {

    public static final int MAX_LINES = 100;
    public static final int INVOICE_MAX = 40;
    public static final int NOTES_MAX = 500;

    /** The supplier, with its legal name for display. */
    public record SupplierRef(UUID id, String legalName) {}

    /** Who did something and when. */
    public record Stamp(String by, Instant at) {}

    /** Who voided the purchase, when and why. */
    public record VoidStamp(String by, Instant at, String reason) {}

    public Purchase {
        if (id == null || supplier == null || date == null || dueDate == null || status == null) {
            throw new IllegalArgumentException("Id, supplier, dates and status are required");
        }
        if (dueDate.isBefore(date)) {
            throw new IllegalArgumentException("The due date cannot be before the date");
        }
        Texts.checkOptional(invoiceNumber, INVOICE_MAX, "Invoice number");
        Texts.checkOptional(notes, NOTES_MAX, "Notes");
        if (lines == null || lines.isEmpty() || lines.size() > MAX_LINES) {
            throw new IllegalArgumentException("From 1 to " + MAX_LINES + " lines");
        }
        lines = List.copyOf(lines);
        if (paid == null || paid.signum() < 0) {
            throw new IllegalArgumentException("What is paid cannot be negative");
        }
        if (status != PurchaseStatus.CONFIRMED && paid.signum() != 0) {
            throw new IllegalArgumentException("Only a confirmed purchase is paid");
        }
        var total =
                lines.stream().map(PurchaseLine::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (paid.compareTo(total) > 0) {
            throw new IllegalArgumentException("A purchase cannot be paid beyond its total");
        }
    }

    /** A new draft, due after the credit days of the supplier. */
    public static Purchase draft(
            UUID id,
            Supplier supplier,
            LocalDate date,
            String invoiceNumber,
            String notes,
            List<PurchaseLine> lines) {
        return new Purchase(
                id,
                0,
                new SupplierRef(supplier.id(), supplier.legalName()),
                date,
                date.plusDays(supplier.creditDays()),
                invoiceNumber,
                PurchaseStatus.DRAFT,
                notes,
                lines,
                BigDecimal.ZERO,
                null,
                null,
                null);
    }

    /** The draft with a new header and lines; it keeps its id, number and audit. */
    public Purchase replacedBy(Purchase draft) {
        requireStatus(PurchaseStatus.DRAFT);
        return new Purchase(
                id,
                number,
                draft.supplier(),
                draft.date(),
                draft.dueDate(),
                draft.invoiceNumber(),
                status,
                draft.notes(),
                draft.lines(),
                BigDecimal.ZERO,
                null,
                null,
                audit);
    }

    public Purchase confirm(String by, Instant at) {
        requireStatus(PurchaseStatus.DRAFT);
        return new Purchase(
                id,
                number,
                supplier,
                date,
                dueDate,
                invoiceNumber,
                PurchaseStatus.CONFIRMED,
                notes,
                lines,
                BigDecimal.ZERO,
                new Stamp(by, at),
                null,
                audit);
    }

    /**
     * @throws PurchaseHasPaymentsException if active payments paid part of it: void them first
     */
    public Purchase voidIt(String by, Instant at, String reason) {
        if (status == PurchaseStatus.VOIDED) {
            throw new InvalidPurchaseStateException(number, status);
        }
        if (paid.signum() > 0) {
            throw new PurchaseHasPaymentsException(number);
        }
        Texts.checkRequired(reason, 200, "Void reason");
        return new Purchase(
                id,
                number,
                supplier,
                date,
                dueDate,
                invoiceNumber,
                PurchaseStatus.VOIDED,
                notes,
                lines,
                BigDecimal.ZERO,
                confirmed,
                new VoidStamp(by, at, reason),
                audit);
    }

    public BigDecimal net() {
        return lines.stream().map(PurchaseLine::net).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal vat() {
        return lines.stream().map(PurchaseLine::vat).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal total() {
        return net().add(vat());
    }

    /** Still owed: total − paid. 0 for drafts and voided purchases. */
    public BigDecimal balance() {
        return status == PurchaseStatus.CONFIRMED ? total().subtract(paid) : BigDecimal.ZERO;
    }

    /** Of a confirmed purchase; null for drafts and voided purchases. */
    public PaymentState paymentState() {
        if (status != PurchaseStatus.CONFIRMED) {
            return null;
        }
        if (balance().signum() == 0) {
            return PaymentState.PAID;
        }
        return paid.signum() == 0 ? PaymentState.UNPAID : PaymentState.PARTIAL;
    }

    /** How much of a confirmed purchase is paid. */
    public enum PaymentState {
        UNPAID,
        PARTIAL,
        PAID
    }

    /**
     * A confirmed purchase with an amount more paid.
     *
     * @throws InvalidPurchaseStateException if it is not confirmed
     * @throws IllegalArgumentException if the amount is not positive or exceeds the balance
     */
    public Purchase pay(BigDecimal amount) {
        requireStatus(PurchaseStatus.CONFIRMED);
        if (amount == null || amount.signum() <= 0 || amount.compareTo(balance()) > 0) {
            throw new IllegalArgumentException("A payment must be positive and within the balance");
        }
        return withPaid(paid.add(amount));
    }

    /** The purchase owing again what a voided payment had paid. */
    public Purchase unpay(BigDecimal amount) {
        return withPaid(paid.subtract(amount));
    }

    private Purchase withPaid(BigDecimal newPaid) {
        return new Purchase(
                id,
                number,
                supplier,
                date,
                dueDate,
                invoiceNumber,
                status,
                notes,
                lines,
                newPaid,
                confirmed,
                voided,
                audit);
    }

    private void requireStatus(PurchaseStatus required) {
        if (status != required) {
            throw new InvalidPurchaseStateException(number, status);
        }
    }
}
