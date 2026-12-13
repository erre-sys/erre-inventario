package ec.com.erre.inventory.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.com.erre.inventory.application.InvalidFieldException.Reason;
import ec.com.erre.inventory.application.MovementService.OutputReason;
import ec.com.erre.inventory.domain.Contact;
import ec.com.erre.inventory.domain.Dimension;
import ec.com.erre.inventory.domain.Identification;
import ec.com.erre.inventory.domain.IdentificationType;
import ec.com.erre.inventory.domain.Item;
import ec.com.erre.inventory.domain.ItemCategory;
import ec.com.erre.inventory.domain.ItemKind;
import ec.com.erre.inventory.domain.Lot;
import ec.com.erre.inventory.domain.LotAlreadyUsedException;
import ec.com.erre.inventory.domain.Movement.DocumentType;
import ec.com.erre.inventory.domain.PurchaseStatus;
import ec.com.erre.inventory.domain.Supplier;
import ec.com.erre.inventory.domain.Unit;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/** Lots through the use cases that move the stock: purchases, exits, adjustments, productions. */
class LotServiceTest {

    private static final Unit UNIT =
            new Unit("unit", "Unidad", Dimension.COUNT, BigDecimal.ONE, true, true);
    private static final Unit LITER =
            new Unit("l", "Litro", Dimension.VOLUME, new BigDecimal("1000"), true, true);
    private static final Unit ML =
            new Unit("ml", "Mililitro", Dimension.VOLUME, BigDecimal.ONE, true, true);
    private static final ItemCategory DAIRY = ItemCategory.create(UUID.randomUUID(), "Lácteos");

    /** 2026-12-05 at 10:00 in Quito. */
    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-12-05T15:00:00Z"), ZoneOffset.UTC);

    private final InMemoryItemRepository items = new InMemoryItemRepository();
    private final InMemorySupplierRepository suppliers = new InMemorySupplierRepository();
    private final InMemoryUnitRepository units = new InMemoryUnitRepository().with(UNIT, LITER, ML);
    private final InMemoryStock.Stocks stocks = new InMemoryStock.Stocks();
    private final InMemoryStock.Movements movements = new InMemoryStock.Movements();
    private final InMemoryStock.Lots lots = new InMemoryStock.Lots();
    private final LotService service = lots.service(CLOCK);
    private final PurchaseService purchases =
            new PurchaseService(
                    new InMemoryStock.Purchases(),
                    suppliers,
                    items,
                    units,
                    stocks,
                    movements,
                    () -> Optional.of("eromero"),
                    CLOCK,
                    service,
                    new InventoryEvents(new RecordingEventPublisher()));
    private final MovementService moves =
            new MovementService(
                    items,
                    units,
                    stocks,
                    movements,
                    new InMemoryStock.Productions(),
                    service,
                    new InventoryEvents(new RecordingEventPublisher()));

    private final Item milk =
            items.save(
                    Item.create(
                                    UUID.randomUUID(),
                                    "Leche",
                                    ItemKind.PURCHASED,
                                    DAIRY,
                                    ML,
                                    BigDecimal.ZERO,
                                    null)
                            .withTracksLots(true));
    private final Item egg =
            items.save(
                    Item.create(
                            UUID.randomUUID(),
                            "Huevo",
                            ItemKind.PURCHASED,
                            DAIRY,
                            UNIT,
                            BigDecimal.ZERO,
                            null));
    private final Item yogurt =
            items.save(
                    Item.create(
                                    UUID.randomUUID(),
                                    "Yogur",
                                    ItemKind.PREPARED,
                                    DAIRY,
                                    ML,
                                    BigDecimal.ZERO,
                                    null)
                            .withTracksLots(true));
    private final Supplier dairyFarm =
            suppliers.save(
                    Supplier.create(
                            UUID.randomUUID(),
                            new Identification(IdentificationType.RUC, "1790012345001"),
                            "Lácteos del Valle",
                            null,
                            Contact.NONE,
                            0,
                            null));

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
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

    /** A confirmed purchase of liters of milk that expire that day. */
    private UUID bought(String liters, LocalDate expiry) {
        var draft =
                purchases.create(
                        new NewPurchase(
                                dairyFarm.id(),
                                LocalDate.of(2026, 12, 5),
                                null,
                                null,
                                List.of(
                                        new NewPurchase.Line(
                                                milk.id(),
                                                "l",
                                                d(liters),
                                                null,
                                                d("1.10"),
                                                d("0"),
                                                " L-" + liters + " ",
                                                expiry))));
        return purchases.confirm(draft.id()).id();
    }

    private List<Lot> milkLots() {
        return service.list(milk.id(), null, 0, 20).content();
    }

    @Test
    void aConfirmedPurchaseBringsALotPerLineReceivedToday() {
        var purchase = bought("10", LocalDate.of(2026, 12, 12));

        var lot = milkLots().getFirst();
        assertThat(lot.info().code()).isEqualTo("L-10");
        assertThat(lot.info().expiryDate()).isEqualTo(LocalDate.of(2026, 12, 12));
        assertThat(lot.receivedOn()).isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(lot.quantity()).isEqualByComparingTo("10000");
        assertThat(lot.stockUnit()).isEqualTo("ml");
        assertThat(lot.source().type()).isEqualTo(DocumentType.PURCHASE);
        assertThat(lot.source().id()).isEqualTo(purchase);
    }

    @Test
    void exitsTakeTheLotThatExpiresFirst() {
        bought("10", LocalDate.of(2026, 12, 20));
        bought("4", LocalDate.of(2026, 12, 8));

        moves.output(milk.id(), OutputReason.CONSUMPTION, d("5"), "l", null);

        var left = milkLots();
        assertThat(left).hasSize(1);
        assertThat(left.getFirst().info().expiryDate()).isEqualTo(LocalDate.of(2026, 12, 20));
        assertThat(left.getFirst().quantity()).isEqualByComparingTo("9000");
    }

    @Test
    void theStockWithoutLotLeavesAfterTheLots() {
        bought("2", LocalDate.of(2026, 12, 8));
        moves.adjust(milk.id(), d("3"), "l", "Conteo: sobraba un litro sin etiqueta");

        assertThat(lots.left(milk.id())).isEqualByComparingTo("2000");
        moves.output(milk.id(), OutputReason.WASTE, d("2.5"), "l", "Se cortó");

        assertThat(lots.left(milk.id())).isEqualByComparingTo("0");
        assertThat(stocks.of(milk.id()).quantity()).isEqualByComparingTo("500");
    }

    @Test
    void anAdjustmentDownTakesFromTheLots() {
        bought("2", LocalDate.of(2026, 12, 8));

        moves.adjust(milk.id(), d("1500"), "ml", "Se derramó");

        assertThat(lots.left(milk.id())).isEqualByComparingTo("1500");
    }

    @Test
    void anItemWithLotsNeedsTheExpiryAndOneWithoutLotsDoesNotTakeIt() {
        assertInvalid(
                () ->
                        purchases.create(
                                new NewPurchase(
                                        dairyFarm.id(),
                                        LocalDate.of(2026, 12, 5),
                                        null,
                                        null,
                                        List.of(
                                                new NewPurchase.Line(
                                                        milk.id(), "l", d("1"), null, d("1"),
                                                        d("0"))))),
                "items[0].expiryDate",
                Reason.REQUIRED);
        assertInvalid(
                () ->
                        purchases.create(
                                new NewPurchase(
                                        dairyFarm.id(),
                                        LocalDate.of(2026, 12, 5),
                                        null,
                                        null,
                                        List.of(
                                                new NewPurchase.Line(
                                                        egg.id(),
                                                        "unit",
                                                        d("30"),
                                                        null,
                                                        d("0.15"),
                                                        d("0"),
                                                        null,
                                                        LocalDate.of(2026, 12, 20))))),
                "items[0].expiryDate",
                Reason.NOT_APPLICABLE);
    }

    @Test
    void aPurchaseWhoseLotStartedToLeaveCannotBeVoided() {
        var used = bought("2", LocalDate.of(2026, 12, 8));
        var whole = bought("3", LocalDate.of(2026, 12, 30));
        moves.output(milk.id(), OutputReason.CONSUMPTION, d("1"), "l", null);

        assertThatThrownBy(() -> purchases.voidIt(used, "Error"))
                .isInstanceOf(LotAlreadyUsedException.class);

        assertThat(purchases.voidIt(whole, "Error").status()).isEqualTo(PurchaseStatus.VOIDED);
        assertThat(lots.left(milk.id())).isEqualByComparingTo("1000");
        assertThat(stocks.of(milk.id()).quantity()).isEqualByComparingTo("1000");
    }

    @Test
    void aBatchOfAnItemWithLotsBringsItsLotAndUsesTheOnesThatExpireFirst() {
        bought("5", LocalDate.of(2026, 12, 9));

        assertInvalid(
                () ->
                        moves.produce(
                                new NewProduction(
                                        yogurt.id(),
                                        d("2"),
                                        "l",
                                        null,
                                        List.of(new NewProduction.Used(milk.id(), d("2"), "l")))),
                "expiryDate",
                Reason.REQUIRED);

        var production =
                moves.produce(
                        new NewProduction(
                                yogurt.id(),
                                d("2"),
                                "l",
                                null,
                                List.of(new NewProduction.Used(milk.id(), d("2"), "l")),
                                null,
                                LocalDate.of(2026, 12, 15)));

        assertThat(lots.left(milk.id())).isEqualByComparingTo("3000");
        var batch = service.list(yogurt.id(), null, 0, 20).content().getFirst();
        assertThat(batch.quantity()).isEqualByComparingTo("2000");
        assertThat(batch.info().code()).isNull();
        assertThat(batch.source().type()).isEqualTo(DocumentType.PRODUCTION);
        assertThat(batch.source().id()).isEqualTo(production.id());
    }

    @Test
    void theListFiltersTheLotsThatExpireByADay() {
        bought("1", LocalDate.of(2026, 12, 4));
        bought("1", LocalDate.of(2026, 12, 7));
        bought("1", LocalDate.of(2026, 12, 30));

        assertThat(service.list(null, LocalDate.of(2026, 12, 7), 0, 20).content())
                .extracting(lot -> lot.info().expiryDate())
                .containsExactly(LocalDate.of(2026, 12, 4), LocalDate.of(2026, 12, 7));
    }
}
