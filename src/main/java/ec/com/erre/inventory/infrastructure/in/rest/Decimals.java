package ec.com.erre.inventory.infrastructure.in.rest;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Decimal values travel as strings to keep their exact precision (contract: {@code Decimal}). */
final class Decimals {

    private Decimals() {}

    /** Plain notation without trailing zeros: 1000.000000 becomes "1000", 0.001000 "0.001". */
    static String compact(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    /** Money (contract: {@code Money}): up to 4 decimals, half-up, without trailing zeros. */
    static String money(BigDecimal value) {
        return compact(value.setScale(4, RoundingMode.HALF_UP));
    }

    /** Money that may be absent. */
    static String moneyOrNull(BigDecimal value) {
        return value == null ? null : money(value);
    }

    /** Money in cents: always 2 decimals ("5.00"), so amounts read the same in every response. */
    static BigDecimal cents(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    /** Plain notation keeping the scale: a conversion result keeps its 3 decimal places. */
    static String plain(BigDecimal value) {
        return value.toPlainString();
    }
}
