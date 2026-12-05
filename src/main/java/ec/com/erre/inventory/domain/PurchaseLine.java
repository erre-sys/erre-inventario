package ec.com.erre.inventory.domain;

import java.math.BigDecimal;

/**
 * A line of a purchase: what was bought and received, in the unit of the invoice and in the stock
 * unit of the item. What was paid is spread over everything received, bonus included.
 *
 * @param unit code of the unit of the invoice (kg, saco50...)
 * @param quantity bought and paid, in {@code unit}
 * @param bonusQuantity received for free, in {@code unit}
 * @param unitPrice price of one {@code unit} without VAT
 * @param vatRate VAT percent of the line (15, 0...)
 * @param stockQuantity everything received, in the stock unit
 * @param lot code and expiry of what was received; only for items with lots, else null
 */
public record PurchaseLine(
        int line,
        ItemRef item,
        String unit,
        BigDecimal quantity,
        BigDecimal bonusQuantity,
        BigDecimal unitPrice,
        BigDecimal vatRate,
        String stockUnit,
        BigDecimal stockQuantity,
        LotInfo lot) {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    /** A line without lot. */
    public PurchaseLine(
            int line,
            ItemRef item,
            String unit,
            BigDecimal quantity,
            BigDecimal bonusQuantity,
            BigDecimal unitPrice,
            BigDecimal vatRate,
            String stockUnit,
            BigDecimal stockQuantity) {
        this(
                line,
                item,
                unit,
                quantity,
                bonusQuantity,
                unitPrice,
                vatRate,
                stockUnit,
                stockQuantity,
                null);
    }

    public PurchaseLine {
        if (line < 1 || item == null || unit == null || stockUnit == null) {
            throw new IllegalArgumentException("Line, item and units are required");
        }
        if (quantity == null || quantity.signum() <= 0 || !Quantities.fits(quantity)) {
            throw new IllegalArgumentException("Quantity must be positive, up to 3 decimals");
        }
        if (bonusQuantity == null
                || bonusQuantity.signum() < 0
                || !Quantities.fits(bonusQuantity)) {
            throw new IllegalArgumentException("Bonus must be zero or more, up to 3 decimals");
        }
        if (unitPrice == null
                || unitPrice.signum() < 0
                || unitPrice.stripTrailingZeros().scale() > 4) {
            throw new IllegalArgumentException("Price must be zero or more, up to 4 decimals");
        }
        if (vatRate == null
                || vatRate.signum() < 0
                || vatRate.compareTo(HUNDRED) >= 0
                || vatRate.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("VAT rate must be from 0 to below 100");
        }
        if (stockQuantity == null || stockQuantity.signum() <= 0) {
            throw new IllegalArgumentException("What is received must be positive");
        }
    }

    /** quantity × unit price, in cents. */
    public BigDecimal net() {
        return Costs.cents(quantity.multiply(unitPrice));
    }

    /** net × VAT rate, in cents. */
    public BigDecimal vat() {
        return Costs.cents(net().multiply(vatRate).divide(HUNDRED));
    }

    public BigDecimal total() {
        return net().add(vat());
    }

    /** Cost of one stock unit without VAT: the net spread over everything received. */
    public BigDecimal unitCost() {
        return Costs.perUnit(net(), stockQuantity);
    }

    /** Cost of one stock unit with VAT. */
    public BigDecimal unitCostWithVat() {
        return Costs.perUnit(total(), stockQuantity);
    }
}
