package ec.com.erre.inventory.domain.port;

import ec.com.erre.inventory.domain.PurchaseStatus;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A page of purchases. Null filters do not filter; {@code from} and {@code to} are included.
 *
 * @param payable true: confirmed and still owed; false: confirmed and fully paid
 * @param overdue true: still owed and due before {@code today}
 * @param today the day in the business, for {@code overdue}
 * @param dueBy only purchases due on or before this day
 */
public record PurchaseSearch(
        PurchaseStatus status,
        UUID supplierId,
        LocalDate from,
        LocalDate to,
        Boolean payable,
        Boolean overdue,
        LocalDate today,
        LocalDate dueBy,
        int page,
        int size) {

    public PurchaseSearch {
        Searches.checkPage(page, size);
        if (Boolean.TRUE.equals(overdue) && today == null) {
            throw new IllegalArgumentException("Overdue needs the day of today");
        }
    }

    /** Without a due limit. */
    public PurchaseSearch(
            PurchaseStatus status,
            UUID supplierId,
            LocalDate from,
            LocalDate to,
            Boolean payable,
            Boolean overdue,
            LocalDate today,
            int page,
            int size) {
        this(status, supplierId, from, to, payable, overdue, today, null, page, size);
    }

    /** Only status, supplier and dates. */
    public PurchaseSearch(
            PurchaseStatus status,
            UUID supplierId,
            LocalDate from,
            LocalDate to,
            int page,
            int size) {
        this(status, supplierId, from, to, null, null, null, null, page, size);
    }
}
