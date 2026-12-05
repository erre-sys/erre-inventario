package ec.com.erre.inventory.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Data of a purchase draft, to create or replace it. Texts are stripped; blank means missing. */
public record NewPurchase(
        UUID supplierId, LocalDate date, String invoiceNumber, String notes, List<Line> lines) {

    /**
     * A line as written on the invoice.
     *
     * @param unit code of any unit of the dimension of the item
     * @param bonusQuantity null means 0
     * @param unitPrice without VAT, per {@code unit}
     * @param lotCode optional; only for an item with lots
     * @param expiryDate required for an item with lots, and only for it
     */
    public record Line(
            UUID itemId,
            String unit,
            BigDecimal quantity,
            BigDecimal bonusQuantity,
            BigDecimal unitPrice,
            BigDecimal vatRate,
            String lotCode,
            LocalDate expiryDate) {

        /** A line without lot. */
        public Line(
                UUID itemId,
                String unit,
                BigDecimal quantity,
                BigDecimal bonusQuantity,
                BigDecimal unitPrice,
                BigDecimal vatRate) {
            this(itemId, unit, quantity, bonusQuantity, unitPrice, vatRate, null, null);
        }
    }

    public NewPurchase {
        lines = lines == null ? List.of() : List.copyOf(lines);
    }
}
