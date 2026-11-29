package ec.com.erre.inventory.domain;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Stock of an item, in its stock unit, with its weighted average costs per stock unit without and
 * with VAT (both are kept: each business chooses which one its recipes use), and the costs of the
 * last purchase as a reference.
 */
public record Stock(
        UUID itemId,
        BigDecimal quantity,
        BigDecimal averageCost,
        BigDecimal averageCostWithVat,
        BigDecimal lastCost,
        BigDecimal lastCostWithVat) {

    public Stock {
        if (itemId == null
                || quantity == null
                || averageCost == null
                || averageCostWithVat == null) {
            throw new IllegalArgumentException("Item, quantity and average costs are required");
        }
        if (quantity.signum() < 0 || averageCost.signum() < 0 || averageCostWithVat.signum() < 0) {
            throw new IllegalArgumentException("Stock and costs cannot be negative");
        }
    }

    /** No stock and no cost: an item that never moved. */
    public static Stock empty(UUID itemId) {
        return new Stock(itemId, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, null, null);
    }

    /**
     * Stock that enters at the given costs per unit. The averages weigh the stock there was and
     * what enters; with no stock before, they are the costs of what enters.
     */
    public Stock enter(BigDecimal amount, BigDecimal cost, BigDecimal costWithVat) {
        requirePositive(amount);
        var total = quantity.add(amount);
        return new Stock(
                itemId,
                total,
                weighted(averageCost, cost, amount, total),
                weighted(averageCostWithVat, costWithVat, amount, total),
                lastCost,
                lastCostWithVat);
    }

    /** The costs of a confirmed purchase, kept as the reference of the last one. */
    public Stock withLastCosts(BigDecimal cost, BigDecimal costWithVat) {
        return new Stock(itemId, quantity, averageCost, averageCostWithVat, cost, costWithVat);
    }

    /**
     * Stock that leaves at the average costs, which do not change.
     *
     * @throws InsufficientStockException if it would leave the stock below zero
     */
    public Stock exit(BigDecimal amount, String itemName, String unit) {
        requirePositive(amount);
        if (amount.compareTo(quantity) > 0) {
            throw new InsufficientStockException(itemName, quantity, amount, unit);
        }
        return new Stock(
                itemId,
                quantity.subtract(amount),
                averageCost,
                averageCostWithVat,
                lastCost,
                lastCostWithVat);
    }

    /**
     * Stock that leaves at the costs it entered with (the reversal of a purchase): what remains
     * keeps the value it had without that entry. When nothing remains, the averages stay.
     *
     * @throws InsufficientStockException if it would leave the stock below zero
     */
    public Stock takeBack(
            BigDecimal amount,
            BigDecimal cost,
            BigDecimal costWithVat,
            String itemName,
            String unit) {
        var left = exit(amount, itemName, unit).quantity();
        if (left.signum() == 0) {
            return new Stock(
                    itemId, left, averageCost, averageCostWithVat, lastCost, lastCostWithVat);
        }
        return new Stock(
                itemId,
                left,
                remaining(averageCost, cost, amount, left),
                remaining(averageCostWithVat, costWithVat, amount, left),
                lastCost,
                lastCostWithVat);
    }

    private BigDecimal weighted(
            BigDecimal average, BigDecimal cost, BigDecimal amount, BigDecimal total) {
        var value = quantity.multiply(average).add(amount.multiply(cost));
        return Costs.perUnit(value, total);
    }

    private BigDecimal remaining(
            BigDecimal average, BigDecimal cost, BigDecimal amount, BigDecimal left) {
        var value = quantity.multiply(average).subtract(amount.multiply(cost));
        return value.signum() <= 0
                ? BigDecimal.ZERO.setScale(Costs.COST_SCALE)
                : Costs.perUnit(value, left);
    }

    private static void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("A movement must have a positive quantity");
        }
    }
}
