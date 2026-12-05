package ec.com.erre.inventory.application;

import java.math.BigDecimal;
import java.util.List;

/**
 * Something to look at: stock below its minimum, lots expired or about to, purchases due or
 * overdue. Only alerts with something to look at exist.
 *
 * @param count how many items, lots or purchases
 * @param names the first few names, to say which ones
 * @param amount what is owed, for purchases; else null
 * @param days the days ahead it looks, for what is about to happen; else 0
 */
public record Alert(Kind kind, int count, List<String> names, BigDecimal amount, int days) {

    /** What the alert is about, from the most urgent. */
    public enum Kind {
        LOT_EXPIRED(Severity.DANGER),
        PURCHASE_OVERDUE(Severity.DANGER),
        LOW_STOCK(Severity.WARNING),
        LOT_EXPIRING(Severity.WARNING),
        PURCHASE_DUE(Severity.WARNING);

        private final Severity severity;

        Kind(Severity severity) {
            this.severity = severity;
        }

        public Severity severity() {
            return severity;
        }
    }

    /** DANGER: already happened; WARNING: about to, or below the minimum. */
    public enum Severity {
        DANGER,
        WARNING
    }

    public Alert {
        if (kind == null || count <= 0) {
            throw new IllegalArgumentException("An alert has a kind and something to look at");
        }
        names = names == null ? List.of() : List.copyOf(names);
    }
}
