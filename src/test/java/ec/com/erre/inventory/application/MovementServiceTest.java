package ec.com.erre.inventory.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.com.erre.inventory.application.InvalidFieldException.Reason;
import ec.com.erre.inventory.application.MovementService.OutputReason;
import ec.com.erre.inventory.domain.Dimension;
import ec.com.erre.inventory.domain.InsufficientStockException;
import ec.com.erre.inventory.domain.Item;
import ec.com.erre.inventory.domain.ItemCategory;
import ec.com.erre.inventory.domain.ItemKind;
import ec.com.erre.inventory.domain.Movement;
import ec.com.erre.inventory.domain.MovementType;
import ec.com.erre.inventory.domain.MovementType.Direction;
import ec.com.erre.inventory.domain.ProductionNotFoundException;
import ec.com.erre.inventory.domain.Unit;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class MovementServiceTest {

    private static final Unit UNIT =
            new Unit("unit", "Unidad", Dimension.COUNT, BigDecimal.ONE, true, true);
    private static final Unit GRAM =
            new Unit("g", "Gramo", Dimension.MASS, BigDecimal.ONE, true, true);
    private static final Unit KILO =
            new Unit("kg", "Kilogramo", Dimension.MASS, new BigDecimal("1000"), true, true);
    private static final ItemCategory BAKERY = ItemCategory.create(UUID.randomUUID(), "Panadería");

    private final RecordingEventPublisher events = new RecordingEventPublisher();
    private final InMemoryItemRepository items = new InMemoryItemRepository();
    private final InMemoryStock.Stocks stocks = new InMemoryStock.Stocks();
    private final InMemoryStock.Movements movements = new InMemoryStock.Movements();
    private final InMemoryStock.Lots lots = new InMemoryStock.Lots();
    private final MovementService service =
            new MovementService(
                    items,
                    new InMemoryUnitRepository().with(UNIT, GRAM, KILO),
                    stocks,
                    movements,
                    new InMemoryStock.Productions(),
                    lots.service(
                            Clock.fixed(Instant.parse("2026-12-05T15:00:00Z"), ZoneOffset.UTC)),
                    new InventoryEvents(events));

    private final Item egg =
            items.save(
                    Item.create(
                            UUID.randomUUID(),
                            "Huevo",
                            ItemKind.PURCHASED,
                            BAKERY,
                            UNIT,
                            BigDecimal.ZERO,
                            null));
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
                            "Masa de focaccia",
                            ItemKind.PREPARED,
                            BAKERY,
                            GRAM,
                            BigDecimal.ZERO,
                            null));

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    /** 30 eggs at 0.15 and 5000 g of flour at 0.0012 (with VAT 0.00138). */
    private void stocked() {
        stocks.save(stocks.of(egg.id()).enter(d("30"), d("0.15"), d("0.15")));
        stocks.save(stocks.of(flour.id()).enter(d("5000"), d("0.0012"), d("0.00138")));
    }

    private static void assertInvalid(ThrowingCallable call, String field, Reason reason) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(
                        InvalidFieldException.class,
                        invalid -> {
                            assertThat(invalid.field()).isEqualTo(field);
                            assertThat(invalid.reason()).isEqualTo(reason);
                        });
    }

    // --- Exits --------------------------------------------------------------------------------

    @Test
    void anExitLeavesAtTheAverageCost() {
        stocked();

        var movement = service.output(flour.id(), OutputReason.CONSUMPTION, d("1.5"), "kg", null);

        assertThat(movement.type()).isEqualTo(MovementType.CONSUMPTION);
        assertThat(movement.quantity()).isEqualByComparingTo("1500");
        assertThat(movement.unitCost()).isEqualByComparingTo("0.0012");
        assertThat(movement.balance()).isEqualByComparingTo("3500");
        assertThat(stocks.of(flour.id()).averageCost()).isEqualByComparingTo("0.0012");
    }

    @Test
    void wasteNeedsAReason() {
        stocked();

        assertInvalid(
                () -> service.output(egg.id(), OutputReason.WASTE, d("2"), "unit", " "),
                MovementService.NOTE,
                Reason.REQUIRED);
        assertThat(service.output(egg.id(), OutputReason.WASTE, d("2"), "unit", " Rotos ").note())
                .isEqualTo("Rotos");
    }

    @Test
    void anExitCannotLeaveTheStockBelowZero() {
        stocked();

        assertThatThrownBy(() ->
                        service.output(egg.id(), OutputReason.CONSUMPTION, d("31"), "unit", null))
                .isInstanceOf(InsufficientStockException.class);
        assertThat(movements.added).isEmpty();
    }

    @Test
    void theUnitMustBeOfTheDimensionOfTheItem() {
        assertInvalid(
                () -> service.output(egg.id(), OutputReason.CONSUMPTION, d("1"), "kg", null),
                MovementService.UNIT,
                Reason.NOT_APPLICABLE);
        assertInvalid(
                () ->
                        service.output(
                                UUID.randomUUID(), OutputReason.CONSUMPTION, d("1"), "kg", null),
                MovementService.ITEM,
                Reason.NOT_FOUND);
    }

    // --- Adjustments --------------------------------------------------------------------------

    @Test
    void anAdjustmentMovesTheDifferenceToTheCount() {
        stocked();

        var down = service.adjust(egg.id(), d("28"), "unit", "Conteo del lunes");
        var up = service.adjust(egg.id(), d("29"), "unit", "Recontado");

        assertThat(down.direction()).isEqualTo(Direction.OUT);
        assertThat(down.quantity()).isEqualByComparingTo("2");
        assertThat(up.direction()).isEqualTo(Direction.IN);
        assertThat(up.balance()).isEqualByComparingTo("29");
        assertThat(stocks.of(egg.id()).averageCost()).isEqualByComparingTo("0.15");
    }

    @Test
    void aCountEqualToTheStockOrWithoutAReasonIsRefused() {
        stocked();

        assertInvalid(
                () -> service.adjust(egg.id(), d("30"), "unit", "Conteo"),
                MovementService.COUNTED,
                Reason.SAME_AS_STOCK);
        assertInvalid(
                () -> service.adjust(egg.id(), d("10"), "unit", null),
                MovementService.NOTE,
                Reason.REQUIRED);
    }

    // --- Productions --------------------------------------------------------------------------

    @Test
    void aBatchConsumesAtTheAverageCostAndThePreparedItemEntersWithTheSum() {
        stocked();

        var production =
                service.produce(
                        new NewProduction(
                                dough.id(),
                                d("1.2"),
                                "kg",
                                "Tanda de la mañana",
                                List.of(
                                        new NewProduction.Used(flour.id(), d("1"), "kg"),
                                        new NewProduction.Used(egg.id(), d("4"), "unit"))));

        // 1000 g × 0.0012 + 4 × 0.15 = 1.80, for 1200 g
        assertThat(production.number()).isEqualTo(1);
        assertThat(production.quantity()).isEqualByComparingTo("1200");
        assertThat(production.cost()).isEqualByComparingTo("1.80");
        assertThat(production.unitCost()).isEqualByComparingTo("0.0015");
        assertThat(stocks.of(dough.id()).quantity()).isEqualByComparingTo("1200");
        assertThat(stocks.of(dough.id()).averageCost()).isEqualByComparingTo("0.0015");
        assertThat(stocks.of(flour.id()).quantity()).isEqualByComparingTo("4000");
        assertThat(stocks.of(egg.id()).quantity()).isEqualByComparingTo("26");
        assertThat(movements.added)
                .extracting(Movement::type)
                .containsExactly(
                        MovementType.PRODUCTION_INPUT,
                        MovementType.PRODUCTION_INPUT,
                        MovementType.PRODUCTION_OUTPUT);
        assertThat(movements.added.getLast().document().number()).isEqualTo(1);
        assertThat(stocks.locks).isSorted();
        assertThat(service.production(production.id())).isEqualTo(production);
    }

    @Test
    void aBatchCountsItsWholePortionsWithThePortionWeightOfItsMoment() {
        stocked();
        items.save(dough.withPortionSize(d("300")));

        var production =
                service.produce(
                        new NewProduction(
                                dough.id(),
                                d("4"),
                                "kg",
                                null,
                                List.of(new NewProduction.Used(flour.id(), d("1"), "kg"))));

        // 4000 g in portions of 300 g: 13 pax and 100 g left
        assertThat(production.portionSize()).isEqualByComparingTo("300");
        assertThat(production.portions()).isEqualTo(13);
        assertThat(production.leftover()).isEqualByComparingTo("100");

        items.save(dough.withPortionSize(d("250")));
        assertThat(service.production(production.id()).portions()).isEqualTo(13);
    }

    @Test
    void aBatchWithoutPortionWeightHasNoPortions() {
        stocked();

        var production =
                service.produce(
                        new NewProduction(
                                dough.id(),
                                d("1"),
                                "kg",
                                null,
                                List.of(new NewProduction.Used(flour.id(), d("1"), "kg"))));

        assertThat(production.portions()).isNull();
        assertThat(production.leftover()).isNull();
    }

    @Test
    void onlyPreparedItemsAreProducedAndNotFromThemselves() {
        stocked();

        assertInvalid(
                () ->
                        service.produce(
                                new NewProduction(
                                        egg.id(),
                                        d("1"),
                                        "unit",
                                        null,
                                        List.of(new NewProduction.Used(flour.id(), d("1"), "g")))),
                MovementService.ITEM,
                Reason.NOT_APPLICABLE);
        assertInvalid(
                () ->
                        service.produce(
                                new NewProduction(
                                        dough.id(),
                                        d("1"),
                                        "g",
                                        null,
                                        List.of(new NewProduction.Used(dough.id(), d("1"), "g")))),
                "consumptions[0].itemId",
                Reason.NOT_APPLICABLE);
        assertInvalid(
                () ->
                        service.produce(
                                new NewProduction(
                                        dough.id(),
                                        d("1"),
                                        "g",
                                        null,
                                        List.of(new NewProduction.Used(egg.id(), d("1"), "kg")))),
                "consumptions[0].unit",
                Reason.NOT_APPLICABLE);
    }

    @Test
    void aBatchWithoutEnoughStockChangesNothing() {
        stocked();

        assertThatThrownBy(() ->
                        service.produce(
                                new NewProduction(
                                        dough.id(),
                                        d("1"),
                                        "kg",
                                        null,
                                        List.of(new NewProduction.Used(flour.id(), d("6"), "kg")))))
                .isInstanceOf(InsufficientStockException.class);
        assertThat(movements.added).isEmpty();
        assertThat(service.productions(null, 0, 20).content()).isEmpty();
    }

    @Test
    void aBatchTellsTheNewCostOfWhatItProducedAndNotOfWhatItConsumed() {
        stocked();

        service.produce(
                new NewProduction(
                        dough.id(),
                        d("1.2"),
                        "kg",
                        null,
                        List.of(new NewProduction.Used(flour.id(), d("1"), "kg"))));

        // Leaving at the average cost changes no cost: only the dough has a new one
        assertThat(events.published())
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.type()).isEqualTo(InventoryEvents.ITEM_COST_CHANGED);
                    var data = (InventoryEvents.ItemCostChanged) event.data();
                    assertThat(data.itemId()).isEqualTo(dough.id());
                    assertThat(data.averageCost()).isEqualTo("0.001000");
                });
    }

    // --- Batches of erre-recetas ----------------------------------------------------------------

    private NewProduction batchUsing(String flourKilos) {
        return new NewProduction(
                dough.id(),
                d("1"),
                "kg",
                null,
                List.of(new NewProduction.Used(flour.id(), d(flourKilos), "kg")));
    }

    @Test
    void aBatchOfRecipesIsProducedOnlyOnceEvenIfItArrivesAgain() {
        stocked();
        var batch = UUID.randomUUID();

        var first = service.produceRecipeBatch(batch, batchUsing("1"));
        var again = service.produceRecipeBatch(batch, batchUsing("1"));

        assertThat(first).isInstanceOf(RecipeBatchResult.Produced.class);
        assertThat(again).isEqualTo(first);
        assertThat(service.productions(null, 0, 20).content()).hasSize(1);
        assertThat(stocks.of(flour.id()).quantity()).isEqualByComparingTo("4000");
    }

    @Test
    void aBatchOfRecipesWithoutEnoughStockIsRejectedAndChangesNothing() {
        stocked();

        var result = service.produceRecipeBatch(UUID.randomUUID(), batchUsing("6"));

        assertThat(result)
                .isInstanceOfSatisfying(
                        RecipeBatchResult.NotEnoughStock.class,
                        rejected -> {
                            assertThat(rejected.shortage().itemName()).isEqualTo("Harina");
                            assertThat(rejected.shortage().available())
                                    .isEqualByComparingTo("5000");
                            assertThat(rejected.shortage().requested())
                                    .isEqualByComparingTo("6000");
                        });
        assertThat(movements.added).isEmpty();
        assertThat(service.productions(null, 0, 20).content()).isEmpty();
        assertThat(stocks.of(flour.id()).quantity()).isEqualByComparingTo("5000");
    }

    @Test
    void aBatchOfRecipesWithAWrongFieldIsRejected() {
        stocked();

        var result =
                service.produceRecipeBatch(
                        UUID.randomUUID(),
                        new NewProduction(
                                dough.id(),
                                d("1"),
                                "kg",
                                null,
                                List.of(new NewProduction.Used(egg.id(), d("1"), "kg"))));

        assertThat(result)
                .isEqualTo(
                        new RecipeBatchResult.Invalid(
                                "consumptions[0].unit", Reason.NOT_APPLICABLE));
        assertThat(movements.added).isEmpty();
    }

    @Test
    void anUnknownProductionIsNotFound() {
        assertThatThrownBy(() -> service.production(UUID.randomUUID()))
                .isInstanceOf(ProductionNotFoundException.class);
    }
}
