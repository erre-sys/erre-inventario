package ec.com.erre.inventory.domain;

import java.math.BigDecimal;

/** An exit would leave the stock of an item below zero. Quantities in its stock unit. */
public class InsufficientStockException extends RuntimeException {

    private final String itemName;
    private final BigDecimal available;
    private final BigDecimal requested;
    private final String unit;

    public InsufficientStockException(
            String itemName, BigDecimal available, BigDecimal requested, String unit) {
        super("Insufficient stock of " + itemName + ": " + available + " < " + requested);
        this.itemName = itemName;
        this.available = available;
        this.requested = requested;
        this.unit = unit;
    }

    public String itemName() {
        return itemName;
    }

    public BigDecimal available() {
        return available;
    }

    public BigDecimal requested() {
        return requested;
    }

    public String unit() {
        return unit;
    }
}
