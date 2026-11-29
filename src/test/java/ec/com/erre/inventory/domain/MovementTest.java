package ec.com.erre.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.com.erre.inventory.domain.MovementType.Direction;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MovementTest {

    private static final ItemRef EGG = new ItemRef(UUID.randomUUID(), "Huevo");

    @Test
    void theMovementIsTheDifferenceBetweenBeforeAndAfter() {
        var before =
                Stock.empty(EGG.id()).enter(new BigDecimal("12"), BigDecimal.ONE, BigDecimal.ONE);
        var after = before.exit(new BigDecimal("2"), "Huevo", "unit");

        var movement =
                Movement.of(
                        EGG,
                        MovementType.WASTE,
                        before,
                        after,
                        BigDecimal.ONE,
                        BigDecimal.ONE,
                        null,
                        "Rotos");

        assertThat(movement.direction()).isEqualTo(Direction.OUT);
        assertThat(movement.quantity()).isEqualByComparingTo("2");
        assertThat(movement.balance()).isEqualByComparingTo("10");
        assertThat(movement.note()).isEqualTo("Rotos");
    }

    @Test
    void anAdjustmentGoesBothWaysButOtherTypesHaveTheirDirection() {
        var before = Stock.empty(EGG.id());
        var after = before.enter(BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE);

        assertThat(
                        Movement.of(
                                        EGG,
                                        MovementType.ADJUSTMENT,
                                        before,
                                        after,
                                        BigDecimal.ONE,
                                        BigDecimal.ONE,
                                        null,
                                        "Conteo")
                                .direction())
                .isEqualTo(Direction.IN);
        assertThatThrownBy(() ->
                        Movement.of(
                                EGG,
                                MovementType.WASTE,
                                before,
                                after,
                                BigDecimal.ONE,
                                BigDecimal.ONE,
                                null,
                                null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
