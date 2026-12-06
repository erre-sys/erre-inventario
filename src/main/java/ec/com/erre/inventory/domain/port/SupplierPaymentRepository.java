package ec.com.erre.inventory.domain.port;

import ec.com.erre.inventory.domain.SupplierPayment;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/** Payments to suppliers. Implemented by the infrastructure. */
public interface SupplierPaymentRepository {

    /**
     * Newest first. Null filters do not filter; the days are included.
     *
     * @param purchaseId only the payments that paid this purchase
     * @param active true for the active payments, false for the voided ones
     */
    ResultPage<SupplierPayment> search(
            UUID supplierId,
            UUID purchaseId,
            Boolean active,
            LocalDate from,
            LocalDate to,
            int page,
            int size);

    Optional<SupplierPayment> findById(UUID id);

    /** Stores a new payment (giving it its number) or the voiding of one. */
    SupplierPayment save(SupplierPayment payment);
}
