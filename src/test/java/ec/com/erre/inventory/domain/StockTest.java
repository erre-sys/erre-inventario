package ec.com.erre.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StockTest {

    private static final UUID EGG = UUID.randomUUID();

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    @Test
    void theFirstEntrySetsTheAverageCosts() {
        var stock = Stock.empty(EGG).enter(d("45"), d("0.121111"), d("0.139278"));

        assertThat(stock.quantity()).isEqualByComparingTo("45");
        assertThat(stock.averageCost()).isEqualByComparingTo("0.121111");
        assertThat(stock.averageCostWithVat()).isEqualByComparingTo("0.139278");
    }

    @Test
    void anEntryWeighsTheStockThereWasAndWhatEnters() {
        // 10 at 0.10 and 30 at 0.20: (1 + 6) / 40 = 0.175
        var stock =
                Stock.empty(EGG)
                        .enter(d("10"), d("0.10"), d("0.10"))
                        .enter(d("30"), d("0.20"), d("0.23"));

        assertThat(stock.quantity()).isEqualByComparingTo("40");
        assertThat(stock.averageCost()).isEqualByComparingTo("0.175");
        assertThat(stock.averageCostWithVat()).isEqualByComparingTo("0.1975");
    }

    @Test
    void anExitKeepsTheAveragesAndCannotLeaveTheStockBelowZero() {
        var stock = Stock.empty(EGG).enter(d("12"), d("0.15"), d("0.15"));

        var left = stock.exit(d("2"), "Huevo", "unit");
        assertThat(left.quantity()).isEqualByComparingTo("10");
        assertThat(left.averageCost()).isEqualByComparingTo("0.15");
        assertThatThrownBy(() -> stock.exit(d("30"), "Huevo", "unit"))
                .isInstanceOfSatisfying(
                        InsufficientStockException.class,
                        missing -> {
                            assertThat(missing.itemName()).isEqualTo("Huevo");
                            assertThat(missing.available()).isEqualByComparingTo("12");
                            assertThat(missing.requested()).isEqualByComparingTo("30");
                            assertThat(missing.unit()).isEqualTo("unit");
                        });
    }

    @Test
    void takingAnEntryBackRestoresTheAverageThereWas() {
        var before = Stock.empty(EGG).enter(d("10"), d("0.10"), d("0.10"));
        var after = before.enter(d("30"), d("0.20"), d("0.20"));

        var reverted = after.takeBack(d("30"), d("0.20"), d("0.20"), "Huevo", "unit");

        assertThat(reverted.quantity()).isEqualByComparingTo("10");
        assertThat(reverted.averageCost()).isEqualByComparingTo("0.10");
    }

    @Test
    void takingEverythingBackKeepsTheAverages() {
        var stock = Stock.empty(EGG).enter(d("30"), d("0.20"), d("0.20"));

        var reverted = stock.takeBack(d("30"), d("0.20"), d("0.20"), "Huevo", "unit");

        assertThat(reverted.quantity()).isZero();
        assertThat(reverted.averageCost()).isEqualByComparingTo("0.20");
    }

    @Test
    void theLastCostsAreAReference() {
        var stock = Stock.empty(EGG).withLastCosts(d("0.12"), d("0.14"));

        assertThat(stock.lastCost()).isEqualByComparingTo("0.12");
        assertThat(stock.lastCostWithVat()).isEqualByComparingTo("0.14");
        assertThat(stock.averageCost()).isZero();
    }

    @Test
    void movementsNeedAPositiveQuantity() {
        var stock = Stock.empty(EGG);

        assertThatThrownBy(() -> stock.enter(BigDecimal.ZERO, d("1"), d("1")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> stock.exit(d("-1"), "Huevo", "unit"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
