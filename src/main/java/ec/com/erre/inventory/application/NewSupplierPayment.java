package ec.com.erre.inventory.application;

import ec.com.erre.inventory.domain.SupplierPayment.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Data of a payment to a supplier. Texts are stripped; blank means missing. */
public record NewSupplierPayment(
        UUID supplierId,
        LocalDate date,
        Method method,
        String reference,
        String notes,
        List<Allocation> allocations) {

    /** What to pay of a purchase, in cents. */
    public record Allocation(UUID purchaseId, BigDecimal amount) {}

    public NewSupplierPayment {
        allocations = allocations == null ? List.of() : List.copyOf(allocations);
    }
}
