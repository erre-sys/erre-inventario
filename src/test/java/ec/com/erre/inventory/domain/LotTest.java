package ec.com.erre.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.com.erre.inventory.domain.Movement.DocumentRef;
import ec.com.erre.inventory.domain.Movement.DocumentType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LotTest {

    private static final ItemRef MILK = new ItemRef(UUID.randomUUID(), "Leche");
    private static final DocumentRef PURCHASE =
            new DocumentRef(DocumentType.PURCHASE, UUID.randomUUID(), 12);

    private static Lot lot(String quantity) {
        return Lot.received(
                MILK,
                "ml",
                new LotInfo("L-1", LocalDate.of(2026, 12, 12)),
                LocalDate.of(2026, 12, 5),
                new BigDecimal(quantity),
                PURCHASE);
    }

    @Test
    void aLotGivesUpToWhatItHas() {
        var lot = lot("1000");

        assertThat(lot.untouched()).isTrue();
        var taken = lot.take(new BigDecimal("400"));
        assertThat(taken.quantity()).isEqualByComparingTo("600");
        assertThat(taken.received()).isEqualByComparingTo("1000");
        assertThat(taken.untouched()).isFalse();
        assertThatThrownBy(() -> taken.take(new BigDecimal("601")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aLotNeedsItsExpiryAndAPositiveQuantity() {
        assertThatThrownBy(() -> new LotInfo("L-1", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LotInfo(" ", LocalDate.of(2026, 12, 12)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> lot("0")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anItemWithLotsKeepsThem() {
        var item =
                Item.create(
                                UUID.randomUUID(),
                                "Leche",
                                ItemKind.PURCHASED,
                                ItemCategory.create(UUID.randomUUID(), "Lácteos"),
                                new Unit(
                                        "ml",
                                        "Mililitro",
                                        Dimension.VOLUME,
                                        BigDecimal.ONE,
                                        true,
                                        true),
                                BigDecimal.ZERO,
                                null)
                        .withTracksLots(true);

        assertThat(item.tracksLots()).isTrue();
        assertThatThrownBy(() -> item.withTracksLots(false))
                .isInstanceOf(IllegalStateException.class);
    }
}
