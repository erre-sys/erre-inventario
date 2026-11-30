package ec.com.erre.inventory.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Rounding of money: amounts of a document in cents, costs per stock unit with 6 decimals. */
public final class Costs {

    /** Decimals of a cost per stock unit while it is calculated and stored. */
    public static final int COST_SCALE = 6;

    private Costs() {}

    /** An amount of a document (net, VAT, total), rounded half-up to cents. */
    public static BigDecimal cents(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    /** {@code value / quantity} as a cost per unit; zero when there is no quantity. */
    public static BigDecimal perUnit(BigDecimal value, BigDecimal quantity) {
        return quantity.signum() == 0
                ? BigDecimal.ZERO.setScale(COST_SCALE)
                : value.divide(quantity, COST_SCALE, RoundingMode.HALF_UP);
    }
}
