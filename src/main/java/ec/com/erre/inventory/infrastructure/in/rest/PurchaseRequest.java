package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.application.NewPurchase;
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

/**
 * Body of {@code POST /purchases} and {@code PUT /purchases/{id}} (contract: {@code
 * PurchaseInput}). Errors of a line are reported as {@code items[0].quantity}.
 */
record PurchaseRequest(
        @NotNull(message = "{field.required}") UUID supplierId,
        @NotNull(message = "{field.required}") LocalDate date,
        @Size(min = 1, max = 40, message = "{purchase.invoiceNumber.invalid}")
                @Pattern(
                        regexp = ApiPatterns.NOT_BLANK,
                        message = "{purchase.invoiceNumber.invalid}")
                String invoiceNumber,
        @Size(min = 1, max = 500, message = "{supplier.notes.invalid}")
                @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{supplier.notes.invalid}")
                String notes,
        @NotNull(message = "{field.required}")
                @Size(min = 1, max = 100, message = "{purchase.items.invalid}")
                List<@Valid @NotNull(message = "{field.required}") Line> items) {

    /** A line as written on the invoice (contract: {@code PurchaseLineInput}). */
    record Line(
            @NotNull(message = "{field.required}") UUID itemId,
            @NotNull(message = "{field.required}")
                    @Pattern(regexp = ApiPatterns.UNIT_CODE, message = "{unit.code.invalid}")
                    String unit,
            @NotNull(message = "{field.required}")
                    @Pattern(regexp = ApiPatterns.QUANTITY, message = "{quantity.positive.invalid}")
                    @DecimalMin(
                            value = "0",
                            inclusive = false,
                            message = "{quantity.positive.invalid}")
                    String quantity,
            @Pattern(regexp = ApiPatterns.QUANTITY, message = "{quantity.value.invalid}")
                    String bonusQuantity,
            @NotNull(message = "{field.required}")
                    @Pattern(regexp = ApiPatterns.MONEY, message = "{money.invalid}")
                    String unitPrice,
            @NotNull(message = "{field.required}")
                    @Pattern(regexp = ApiPatterns.VAT_RATE, message = "{vatRate.invalid}")
                    String vatRate,
            @Size(min = 1, max = LotInfo.CODE_MAX, message = "{lot.code.invalid}")
                    @Pattern(regexp = ApiPatterns.NOT_BLANK, message = "{lot.code.invalid}")
                    String lotCode,
            LocalDate expiryDate) {

        NewPurchase.Line toLine() {
            return new NewPurchase.Line(
                    itemId,
                    unit,
                    new BigDecimal(quantity),
                    bonusQuantity == null ? BigDecimal.ZERO : new BigDecimal(bonusQuantity),
                    new BigDecimal(unitPrice),
                    new BigDecimal(vatRate),
                    lotCode,
                    expiryDate);
        }
    }

    NewPurchase toNewPurchase() {
        return new NewPurchase(
                supplierId, date, invoiceNumber, notes, items.stream().map(Line::toLine).toList());
    }
}
