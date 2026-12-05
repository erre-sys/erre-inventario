package ec.com.erre.inventory.domain;

import ec.com.erre.inventory.domain.Purchase.SupplierRef;
import ec.com.erre.inventory.domain.Purchase.VoidStamp;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/**
 * A payment to a supplier: it pays one or more of its confirmed purchases, partly or whole. A
 * record only: no money moves through erre. Never changed; it can only be voided.
 *
 * @param number consecutive number in the business; 0 until it is stored
 * @param reference number of the transfer, check or voucher; optional
 * @param voided who voided it, when and why; null while it is active
 * @param audit who registered it and when; null until it is stored
 */
public record SupplierPayment(
        UUID id,
        long number,
        SupplierRef supplier,
        LocalDate date,
        Method method,
        String reference,
        String notes,
        List<Allocation> allocations,
        VoidStamp voided,
        Audit audit) {

    public static final int MAX_ALLOCATIONS = 50;
    public static final int REFERENCE_MAX = 60;

    /** How the supplier was paid. */
    public enum Method {
        CASH,
        TRANSFER,
        CHECK,
        CARD
    }

    /** What the payment paid of a purchase, in cents. */
    public record Allocation(
            UUID purchaseId, long purchaseNumber, String invoiceNumber, BigDecimal amount) {

        public Allocation {
            if (purchaseId == null) {
                throw new IllegalArgumentException("The purchase is required");
            }
            if (amount == null || amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 2) {
                throw new IllegalArgumentException("An allocation must be positive, in cents");
            }
        }
    }

    public SupplierPayment {
        if (id == null || supplier == null || date == null || method == null) {
            throw new IllegalArgumentException("Id, supplier, date and method are required");
        }
        Texts.checkOptional(reference, REFERENCE_MAX, "Reference");
        Texts.checkOptional(notes, Purchase.NOTES_MAX, "Notes");
        if (allocations == null || allocations.isEmpty() || allocations.size() > MAX_ALLOCATIONS) {
            throw new IllegalArgumentException("From 1 to " + MAX_ALLOCATIONS + " allocations");
        }
        var purchases = new HashSet<UUID>();
        for (var allocation : allocations) {
            if (!purchases.add(allocation.purchaseId())) {
                throw new IllegalArgumentException("A purchase is paid once per payment");
            }
        }
        allocations = List.copyOf(allocations);
    }

    public boolean active() {
        return voided == null;
    }

    /** The sum of the allocations. */
    public BigDecimal amount() {
        return allocations.stream()
                .map(Allocation::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * @throws PaymentAlreadyVoidedException if it was already voided
     */
    public SupplierPayment voidIt(String by, Instant at, String reason) {
        if (!active()) {
            throw new PaymentAlreadyVoidedException(number);
        }
        Texts.checkRequired(reason, 200, "Void reason");
        return new SupplierPayment(
                id,
                number,
                supplier,
                date,
                method,
                reference,
                notes,
                allocations,
                new VoidStamp(by, at, reason),
                audit);
    }
}
