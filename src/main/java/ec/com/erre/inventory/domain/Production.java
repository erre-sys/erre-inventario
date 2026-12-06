package ec.com.erre.inventory.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * A batch of a PREPARED item: what was consumed (at its average cost) and what was produced, which
 * enters with the sum of those costs. Quantities in the stock unit of each item. Never changed.
 *
 * @param number consecutive number in the business; 0 until it is stored
 * @param portionSize what a portion of the preparation weighed then; null if it had none
 * @param audit who registered it and when; null until it is stored
 */
public record Production(
        UUID id,
        long number,
        ItemRef item,
        BigDecimal quantity,
        String stockUnit,
        String note,
        List<Consumption> consumptions,
        BigDecimal portionSize,
        Audit audit) {

    public static final int MAX_CONSUMPTIONS = 50;

    /** What a batch used, at the average costs of the moment. */
    public record Consumption(
            ItemRef item,
            BigDecimal quantity,
            String stockUnit,
            BigDecimal unitCost,
            BigDecimal unitCostWithVat) {

        public Consumption {
            if (item == null || stockUnit == null || unitCost == null || unitCostWithVat == null) {
                throw new IllegalArgumentException("Item, unit and costs are required");
            }
            if (quantity == null || quantity.signum() <= 0) {
                throw new IllegalArgumentException("A consumption must be positive");
            }
        }
    }

    public Production {
        if (id == null || item == null || stockUnit == null) {
            throw new IllegalArgumentException("Id, item and unit are required");
        }
        if (quantity == null || quantity.signum() <= 0) {
            throw new IllegalArgumentException("What is produced must be positive");
        }
        Texts.checkOptional(note, 200, "Note");
        if (consumptions == null
                || consumptions.isEmpty()
                || consumptions.size() > MAX_CONSUMPTIONS) {
            throw new IllegalArgumentException("From 1 to " + MAX_CONSUMPTIONS + " consumptions");
        }
        consumptions = List.copyOf(consumptions);
        if (portionSize != null && portionSize.signum() <= 0) {
            throw new IllegalArgumentException("A portion must be positive");
        }
    }

    /**
     * Whole portions (pax) produced: a portion not complete is not served. Null when the
     * preparation had no portion weight.
     */
    public Integer portions() {
        return portionSize == null
                ? null
                : quantity.divideToIntegralValue(portionSize).intValueExact();
    }

    /** What is left after the whole portions, in the stock unit; null without portion weight. */
    public BigDecimal leftover() {
        return portionSize == null ? null : quantity.remainder(portionSize);
    }

    /** Sum of the consumptions, without VAT. */
    public BigDecimal cost() {
        return consumptions.stream()
                .map(used -> used.quantity().multiply(used.unitCost()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal costWithVat() {
        return consumptions.stream()
                .map(used -> used.quantity().multiply(used.unitCostWithVat()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Cost of one stock unit of what was produced, without VAT. */
    public BigDecimal unitCost() {
        return Costs.perUnit(cost(), quantity);
    }

    public BigDecimal unitCostWithVat() {
        return Costs.perUnit(costWithVat(), quantity);
    }
}
