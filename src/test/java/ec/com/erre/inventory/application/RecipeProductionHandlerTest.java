package ec.com.erre.inventory.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.com.erre.inventory.application.InventoryEvents.ProductionApplied;
import ec.com.erre.inventory.application.InventoryEvents.ProductionRejected;
import ec.com.erre.inventory.application.RecipeProductionHandler.ProductionRegistered;
import ec.com.erre.inventory.domain.Dimension;
import ec.com.erre.inventory.domain.Item;
import ec.com.erre.inventory.domain.ItemCategory;
import ec.com.erre.inventory.domain.ItemKind;
import ec.com.erre.inventory.domain.Unit;
import ec.com.erre.inventory.domain.port.ReceivedEvent;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** A batch of erre-recetas: the answer inventory gives in each case. */
class RecipeProductionHandlerTest {

    private static final Unit GRAM =
            new Unit("g", "Gramo", Dimension.MASS, BigDecimal.ONE, true, true);
    private static final Unit KILO =
            new Unit("kg", "Kilogramo", Dimension.MASS, new BigDecimal("1000"), true, true);
    private static final ItemCategory BAKERY = ItemCategory.create(UUID.randomUUID(), "Panadería");

    private final RecordingEventPublisher published = new RecordingEventPublisher();
    private final InMemoryItemRepository items = new InMemoryItemRepository();
    private final InMemoryStock.Stocks stocks = new InMemoryStock.Stocks();
    private final InMemoryStock.Lots lots = new InMemoryStock.Lots();
    private final InventoryEvents events = new InventoryEvents(published);
    private final RecipeProductionHandler handler =
            new RecipeProductionHandler(
                    new MovementService(
                            items,
                            new InMemoryUnitRepository().with(GRAM, KILO),
                            stocks,
                            new InMemoryStock.Movements(),
                            new InMemoryStock.Productions(),
                            lots.service(
                                    Clock.fixed(
                                            Instant.parse("2026-12-12T15:00:00Z"), ZoneOffset.UTC)),
                            events),
                    events);

    private final Item flour =
            items.save(
                    Item.create(
                            UUID.randomUUID(),
                            "Harina",
                            ItemKind.PURCHASED,
                            BAKERY,
                            GRAM,
                            BigDecimal.ZERO,
                            null));
    private final Item dough =
            items.save(
                    Item.create(
                            UUID.randomUUID(),
                            "Masa",
                            ItemKind.PREPARED,
                            BAKERY,
                            GRAM,
                            BigDecimal.ZERO,
                            null));

    private final UUID batch = UUID.randomUUID();

    RecipeProductionHandlerTest() {
        stocks.save(
                stocks.of(flour.id())
                        .enter(
                                new BigDecimal("5000"),
                                new BigDecimal("0.0012"),
                                new BigDecimal("0.00138")));
    }

    private ProductionRegistered batch(
            String quantity, String expiry, List<ProductionRegistered.Used> used) {
        return new ProductionRegistered(
                batch, dough.id(), quantity, "kg", null, null, expiry, used);
    }

    private ProductionRegistered.Used flour(String kilos) {
        return new ProductionRegistered.Used(flour.id(), kilos, "kg");
    }

    private void handle(ProductionRegistered data) {
        handler.handle(new ReceivedEvent<>(UUID.randomUUID(), Instant.now(), data));
    }

    /** The one answer published, of the type expected. */
    private <T> T answer(String type, Class<T> data) {
        var answers =
                published.published().stream()
                        .filter(event -> event.type().startsWith("inventory.production."))
                        .toList();
        assertThat(answers).hasSize(1);
        assertThat(answers.getFirst().type()).isEqualTo(type);
        return data.cast(answers.getFirst().data());
    }

    @Test
    void itHandlesTheBatchesOfRecipes() {
        assertThat(handler.type()).isEqualTo("recipes.production.registered");
        assertThat(handler.dataType()).isEqualTo(ProductionRegistered.class);
    }

    @Test
    void aBatchThatCanBeProducedIsAnsweredAsApplied() {
        handle(batch("1", null, List.of(flour("1"))));

        var applied = answer(InventoryEvents.PRODUCTION_APPLIED, ProductionApplied.class);
        assertThat(applied.batchId()).isEqualTo(batch);
        assertThat(applied.productionNumber()).isEqualTo(1);
        assertThat(applied.stockUnit()).isEqualTo("g");
        assertThat(new BigDecimal(applied.unitCost())).isEqualByComparingTo("0.0012");
    }

    @Test
    void withoutEnoughStockItIsRejectedSayingWhatThereIs() {
        handle(batch("1", null, List.of(flour("6"))));

        var rejected = answer(InventoryEvents.PRODUCTION_REJECTED, ProductionRejected.class);
        assertThat(rejected.code()).isEqualTo("INSUFFICIENT_STOCK");
        assertThat(rejected.detail())
                .isEqualTo("No alcanza Harina: hay 5000 g y la tanda necesita 6000 g.");
        assertThat(new BigDecimal(rejected.available())).isEqualByComparingTo("5000");
        assertThat(new BigDecimal(rejected.requested())).isEqualByComparingTo("6000");
        assertThat(stocks.of(flour.id()).quantity()).isEqualByComparingTo("5000");
    }

    @Test
    void aQuantityThatIsNotANumberIsRejected() {
        handle(batch("uno", null, List.of(flour("1"))));

        var rejected = answer(InventoryEvents.PRODUCTION_REJECTED, ProductionRejected.class);
        assertThat(rejected.code()).isEqualTo("INVALID_BATCH");
        assertThat(rejected.field()).isEqualTo("quantity");
        assertThat(rejected.detail()).endsWith("quantity no tiene un formato válido.");
    }

    @Test
    void aMissingQuantityOrItemIsRejected() {
        handle(batch(null, null, List.of(flour("1"))));
        assertThat(answer(InventoryEvents.PRODUCTION_REJECTED, ProductionRejected.class).detail())
                .endsWith("quantity es obligatorio.");
    }

    @Test
    void aBatchWithoutConsumptionsIsRejected() {
        handle(batch("1", null, null));

        assertThat(answer(InventoryEvents.PRODUCTION_REJECTED, ProductionRejected.class).field())
                .isEqualTo("consumptions");
    }

    @Test
    void anExpiryThatIsNotADateIsRejected() {
        handle(batch("1", "mañana", List.of(flour("1"))));

        assertThat(answer(InventoryEvents.PRODUCTION_REJECTED, ProductionRejected.class).field())
                .isEqualTo("expiryDate");
    }

    @Test
    void anItemThatDoesNotExistInInventoryIsRejected() {
        handle(
                batch(
                        "1",
                        null,
                        List.of(new ProductionRegistered.Used(UUID.randomUUID(), "1", "kg"))));

        var rejected = answer(InventoryEvents.PRODUCTION_REJECTED, ProductionRejected.class);
        assertThat(rejected.field()).isEqualTo("consumptions[0].itemId");
        assertThat(rejected.detail()).endsWith("consumptions[0].itemId no existe en inventario.");
    }

    @Test
    void aConsumptionWithoutItemOrQuantityIsRejected() {
        handle(batch("1", null, List.of(new ProductionRegistered.Used(null, "1", "kg"))));
        assertThat(answer(InventoryEvents.PRODUCTION_REJECTED, ProductionRejected.class).field())
                .isEqualTo("consumptions[0].itemId");
    }

    @Test
    void anExpiryForAnItemWithoutLotsDoesNotApply() {
        handle(batch("1", "2026-12-20", List.of(flour("1"))));

        var rejected = answer(InventoryEvents.PRODUCTION_REJECTED, ProductionRejected.class);
        assertThat(rejected.field()).isEqualTo("expiryDate");
        assertThat(rejected.detail()).endsWith("expiryDate no corresponde.");
    }

    @Test
    void aBatchWithoutItsIdCannotBeAnswered() {
        var data =
                new ProductionRegistered(
                        null, dough.id(), "1", "kg", null, null, null, List.of(flour("1")));

        assertThatThrownBy(() -> handle(data)).isInstanceOf(IllegalArgumentException.class);
        assertThat(published.published()).isEmpty();
    }
}
