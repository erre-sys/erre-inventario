package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.application.MovementService.OutputReason;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

/** Body of {@code POST /stock-outputs} (contract: {@code OutputInput}). */
record OutputRequest(
        @NotNull(message = "{field.required}") UUID itemId,
        @NotNull(message = "{field.required}") OutputReason reason,
        @NotNull(message = "{field.required}")
                @Pattern(regexp = ApiPatterns.QUANTITY, message = "{quantity.positive.invalid}")
                @DecimalMin(value = "0", inclusive = false, message = "{quantity.positive.invalid}")
                String quantity,
        @NotNull(message = "{field.required}")
                @Pattern(regexp = ApiPatterns.UNIT_CODE, message = "{unit.code.invalid}")
                String unit,
        @Size(max = 200, message = "{note.invalid}") String note) {

    BigDecimal amount() {
        return new BigDecimal(quantity);
    }
}
