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
                new Stamp(by, at),
                null,
                audit);
    }

    public Purchase voidIt(String by, Instant at, String reason) {
        if (status == PurchaseStatus.VOIDED) {
            throw new InvalidPurchaseStateException(number, status);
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

    private void requireStatus(PurchaseStatus required) {
        if (status != required) {
            throw new InvalidPurchaseStateException(number, status);
        }
    }
}
