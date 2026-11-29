package ec.com.erre.inventory.domain.port;

import ec.com.erre.inventory.domain.PurchaseStatus;
import java.time.LocalDate;
import java.util.UUID;

/** A page of purchases. Null filters do not filter; {@code from} and {@code to} are included. */
public record PurchaseSearch(
        PurchaseStatus status, UUID supplierId, LocalDate from, LocalDate to, int page, int size) {

    public PurchaseSearch {
        Searches.checkPage(page, size);
    }
}
