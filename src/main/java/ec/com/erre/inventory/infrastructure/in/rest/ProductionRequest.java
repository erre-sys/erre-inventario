package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.application.NewProduction;
import ec.com.erre.inventory.domain.LotInfo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Body of {@code POST /productions} (contract: {@code ProductionInput}). */
record ProductionRequest(
        @NotNull(message = "{field.required}") UUID itemId,
        @NotNull(message = "{field.required}")
                @Pattern(regexp = ApiPatterns.QUANTITY, message = "{quantity.positive.invalid}")
                @DecimalMin(value = "0", inclusive = false, message = "{quantity.positive.invalid}")
                String quantity,
        @NotNull(message = "{field.required}")
                @Pattern(regexp = ApiPatterns.UNIT_CODE, message = "{unit.code.invalid}")
                String unit,
        @Size(max = 200, message = "{note.invalid}") String note,
        @Size(min = 1, max = LotInfo.CODE_MAX, message = "{lot.code.invalid}")
                @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{lot.code.invalid}")
                String lotCode,
        LocalDate expiryDate,
        @NotNull(message = "{field.required}")
                @Size(min = 1, max = 50, message = "{production.consumptions.invalid}")
                List<@Valid @NotNull(message = "{field.required}") Used> consumptions) {

    /** What the batch used (contract: an element of {@code consumptions}). */
    record Used(
            @NotNull(message = "{field.required}") UUID itemId,
            @NotNull(message = "{field.required}")
                    @Pattern(regexp = ApiPatterns.QUANTITY, message = "{quantity.positive.invalid}")
                    @DecimalMin(
                            value = "0",
                            inclusive = false,
                            message = "{quantity.positive.invalid}")
                    String quantity,
            @NotNull(message = "{field.required}")
                    @Pattern(regexp = ApiPatterns.UNIT_CODE, message = "{unit.code.invalid}")
                    String unit) {}

    NewProduction toNewProduction() {
        return new NewProduction(
                itemId,
                new BigDecimal(quantity),
                unit,
                note,
                consumptions.stream()
                        .map(used ->
                                new NewProduction.Used(
                                        used.itemId(),
                                        new BigDecimal(used.quantity()),
                                        used.unit()))
                        .toList(),
                lotCode,
                expiryDate);
    }
}
