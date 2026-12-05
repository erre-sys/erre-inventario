package ec.com.erre.inventory.domain.port;

import ec.com.erre.inventory.domain.Purchase.SupplierRef;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * What is owed to a supplier.
 *
 * @param purchases confirmed purchases still owed
 * @param overdue what is owed of the purchases due before today
 */
public record Payable(
        SupplierRef supplier,
        int purchases,
        BigDecimal balance,
        BigDecimal overdue,
        LocalDate nextDueDate) {}
