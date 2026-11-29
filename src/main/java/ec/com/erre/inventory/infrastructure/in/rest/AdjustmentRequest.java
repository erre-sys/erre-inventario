package ec.com.erre.inventory.infrastructure.in.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

/** Body of {@code POST /stock-adjustments} (contract: {@code AdjustmentInput}). */
record AdjustmentRequest(
        @NotNull(message = "{field.required}") UUID itemId,
        @NotNull(message = "{field.required}")
                @Pattern(regexp = ApiPatterns.QUANTITY, message = "{quantity.value.invalid}")
                String countedQuantity,
        @NotNull(message = "{field.required}")
                @Pattern(regexp = ApiPatterns.UNIT_CODE, message = "{unit.code.invalid}")
                String unit,
        @NotBlank(message = "{field.required}") @Size(max = 200, message = "{note.invalid}")
                String note) {

    BigDecimal counted() {
        return new BigDecimal(countedQuantity);
    }
}
