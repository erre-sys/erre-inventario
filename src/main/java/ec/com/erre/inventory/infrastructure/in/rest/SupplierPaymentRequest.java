package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.application.NewSupplierPayment;
import ec.com.erre.inventory.domain.SupplierPayment;
import ec.com.erre.inventory.domain.SupplierPayment.Method;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Body of {@code POST /supplier-payments} (contract: {@code SupplierPaymentInput}). */
record SupplierPaymentRequest(
        @NotNull(message = "{field.required}") UUID supplierId,
        @NotNull(message = "{field.required}") LocalDate date,
        @NotNull(message = "{field.required}") Method method,
        @Size(min = 1, max = SupplierPayment.REFERENCE_MAX, message = "{payment.reference.invalid}")
                String reference,
        @Size(min = 1, max = 500, message = "{supplier.notes.invalid}") String notes,
        @NotNull(message = "{field.required}")
                @Size(
                        min = 1,
                        max = SupplierPayment.MAX_ALLOCATIONS,
                        message = "{payment.allocations.invalid}")
                List<@Valid @NotNull(message = "{field.required}") Allocation> allocations) {

    record Allocation(
            @NotNull(message = "{field.required}") UUID purchaseId,
            @NotNull(message = "{field.required}")
                    @DecimalMin(value = "0.01", message = "{payment.amount.invalid}")
                    @Digits(integer = 10, fraction = 2, message = "{payment.amount.invalid}")
                    BigDecimal amount) {}

    NewSupplierPayment toNewPayment() {
        return new NewSupplierPayment(
                supplierId,
                date,
                method,
                reference,
                notes,
                allocations.stream()
                        .map(it -> new NewSupplierPayment.Allocation(it.purchaseId(), it.amount()))
                        .toList());
    }
}
