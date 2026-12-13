package ec.com.erre.inventory.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.com.erre.inventory.application.InvalidFieldException.Reason;
import ec.com.erre.inventory.domain.Contact;
import ec.com.erre.inventory.domain.Dimension;
import ec.com.erre.inventory.domain.Identification;
import ec.com.erre.inventory.domain.IdentificationType;
import ec.com.erre.inventory.domain.InsufficientStockException;
import ec.com.erre.inventory.domain.InvalidPurchaseStateException;
import ec.com.erre.inventory.domain.Item;
import ec.com.erre.inventory.domain.ItemCategory;
import ec.com.erre.inventory.domain.ItemKind;
import ec.com.erre.inventory.domain.Movement;
import ec.com.erre.inventory.domain.MovementType;
import ec.com.erre.inventory.domain.MovementType.Direction;
import ec.com.erre.inventory.domain.PurchaseNotFoundException;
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

class PurchaseServiceTest {

    private static final Unit UNIT =
            new Unit("unit", "Unidad", Dimension.COUNT, BigDecimal.ONE, true, true);
    private static final Unit GRAM =
            new Unit("g", "Gramo", Dimension.MASS, BigDecimal.ONE, true, true);
    private static final Unit KILO =
            new Unit("kg", "Kilogramo", Dimension.MASS, new BigDecimal("1000"), true, true);
    private static final ItemCategory DAIRY = ItemCategory.create(UUID.randomUUID(), "Lácteos");
    private static final Instant NOW = Instant.parse("2026-11-29T15:00:00Z");

    private final RecordingEventPublisher events = new RecordingEventPublisher();
    private final InMemoryItemRepository items = new InMemoryItemRepository();
    private final InMemorySupplierRepository suppliers = new InMemorySupplierRepository();
    private final InMemoryStock.Stocks stocks = new InMemoryStock.Stocks();
    private final InMemoryStock.Movements movements = new InMemoryStock.Movements();
    private final InMemoryStock.Lots lots = new InMemoryStock.Lots();
    private final PurchaseService service =
            new PurchaseService(
                    new InMemoryStock.Purchases(),
                    suppliers,
                    items,
                    new InMemoryUnitRepository().with(UNIT, GRAM, KILO),
                    stocks,
                    movements,
                    () -> Optional.of("eromero"),
                    Clock.fixed(NOW, ZoneOffset.UTC),
                    lots.service(Clock.fixed(NOW, ZoneOffset.UTC)),
                    new InventoryEvents(events));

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
    private final Item flour =
            items.save(
                    Item.create(
                            UUID.randomUUID(),
                            "Harina",
                            ItemKind.PURCHASED,
                            DAIRY,
                            GRAM,
                            BigDecimal.ZERO,
                            null));
    private final Item focaccia =
            items.save(
                    Item.create(
                            UUID.randomUUID(),
                            "Focaccia",
                            ItemKind.PREPARED,
                            DAIRY,
                            UNIT,
                            BigDecimal.ZERO,
                            null));
    private final Supplier sanPedro =
            suppliers.save(
                    Supplier.create(
                            UUID.randomUUID(),
                            new Identification(IdentificationType.RUC, "1790012345001"),
                            "Avícola San Pedro S.A.",
                            null,
                            Contact.NONE,
                            15,
                            null));

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    private NewPurchase.Line eggs() {
        return new NewPurchase.Line(egg.id(), "unit", d("30"), d("15"), d("0.1817"), d("0"));
    }

    private NewPurchase.Line flourInKilos() {
        return new NewPurchase.Line(flour.id(), "kg", d("2"), null, d("1.20"), d("15"));
    }

    private NewPurchase purchase(NewPurchase.Line... lines) {
        return new NewPurchase(
                sanPedro.id(), LocalDate.of(2026, 11, 28), " 001-002-1 ", " ", List.of(lines));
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

    // --- Drafts -------------------------------------------------------------------------------

    @Test
    void aDraftConvertsEachLineToTheStockUnitAndDoesNotMoveTheStock() {
        var draft = service.create(purchase(eggs(), flourInKilos()));

        assertThat(draft.status()).isEqualTo(PurchaseStatus.DRAFT);
        assertThat(draft.number()).isEqualTo(1);
        assertThat(draft.invoiceNumber()).isEqualTo("001-002-1");
        assertThat(draft.notes()).isNull();
        assertThat(draft.dueDate()).isEqualTo(LocalDate.of(2026, 12, 13));
        assertThat(draft.lines().getFirst().stockQuantity()).isEqualByComparingTo("45");
        assertThat(draft.lines().get(1).stockQuantity()).isEqualByComparingTo("2000");
        assertThat(draft.lines().get(1).bonusQuantity()).isZero();
        assertThat(movements.added).isEmpty();
    }

    @Test
    void theSupplierAndTheItemsMustExistAndBeActive() {
        assertInvalid(
                () ->
                        service.create(
                                new NewPurchase(
                                        UUID.randomUUID(),
                                        LocalDate.now(),
                                        null,
                                        null,
                                        List.of(eggs()))),
                PurchaseService.SUPPLIER,
                Reason.NOT_FOUND);
        suppliers.save(sanPedro.withActive(false));
        assertInvalid(
                () -> service.create(purchase(eggs())), PurchaseService.SUPPLIER, Reason.INACTIVE);
    }

    @Test
    void eachLineIsCheckedWithItsIndex() {
        assertInvalid(
                () ->
                        service.create(
                                purchase(
                                        eggs(),
                                        new NewPurchase.Line(
                                                UUID.randomUUID(),
                                                "unit",
                                                d("1"),
                                                null,
                                                d("1"),
                                                d("0")))),
                "items[1].itemId",
                Reason.NOT_FOUND);
        assertInvalid(
                () ->
                        service.create(
                                purchase(
                                        new NewPurchase.Line(
                                                focaccia.id(),
                                                "unit",
                                                d("1"),
                                                null,
                                                d("1"),
                                                d("0")))),
                "items[0].itemId",
                Reason.NOT_APPLICABLE);
        assertInvalid(
                () ->
                        service.create(
                                purchase(
                                        new NewPurchase.Line(
                                                egg.id(), "kg", d("1"), null, d("1"), d("0")))),
                "items[0].unit",
                Reason.NOT_APPLICABLE);
        assertInvalid(
                () ->
                        service.create(
                                purchase(
                                        new NewPurchase.Line(
                                                egg.id(), "saco", d("1"), null, d("1"), d("0")))),
                "items[0].unit",
                Reason.NOT_FOUND);
    }

    @Test
    void aDraftIsReplacedWhole() {
        var draft = service.create(purchase(eggs(), flourInKilos()));

        var replaced = service.replace(draft.id(), purchase(flourInKilos()));

        assertThat(replaced.number()).isEqualTo(draft.number());
        assertThat(replaced.lines()).hasSize(1);
        assertThat(replaced.lines().getFirst().item().name()).isEqualTo("Harina");
    }

    @Test
    void anUnknownPurchaseIsNotFound() {
        assertThatThrownBy(() -> service.get(UUID.randomUUID()))
                .isInstanceOf(PurchaseNotFoundException.class);
    }

    // --- Confirm ------------------------------------------------------------------------------

    @Test
    void confirmingPutsTheStockInAtTheCostOfEachLine() {
        var draft = service.create(purchase(eggs(), flourInKilos()));

        var confirmed = service.confirm(draft.id());

        assertThat(confirmed.status()).isEqualTo(PurchaseStatus.CONFIRMED);
        assertThat(confirmed.confirmed().by()).isEqualTo("eromero");
        assertThat(confirmed.confirmed().at()).isEqualTo(NOW);
        var eggs = stocks.of(egg.id());
        assertThat(eggs.quantity()).isEqualByComparingTo("45");
        assertThat(eggs.averageCost()).isEqualByComparingTo("0.121111");
        assertThat(eggs.lastCost()).isEqualByComparingTo("0.121111");
        var flourStock = stocks.of(flour.id());
        assertThat(flourStock.quantity()).isEqualByComparingTo("2000");
        assertThat(flourStock.averageCostWithVat()).isEqualByComparingTo("0.00138");
        assertThat(movements.added).extracting(Movement::type).containsOnly(MovementType.PURCHASE);
        assertThat(movements.added.getFirst().document().number()).isEqualTo(draft.number());
        assertThat(stocks.locks).isSorted();
    }

    @Test
    void aSecondPurchaseWeighsTheAverage() {
        service.confirm(
                service.create(
                                purchase(
                                        new NewPurchase.Line(
                                                egg.id(), "unit", d("10"), null, d("0.10"),
                                                d("0"))))
                        .id());

        service.confirm(
                service.create(
                                purchase(
                                        new NewPurchase.Line(
                                                egg.id(), "unit", d("30"), null, d("0.20"),
                                                d("0"))))
                        .id());

        assertThat(stocks.of(egg.id()).averageCost()).isEqualByComparingTo("0.175");
        assertThat(stocks.of(egg.id()).lastCost()).isEqualByComparingTo("0.20");
    }

    @Test
    void theSameItemInTwoLinesAddsUp() {
        service.confirm(service.create(purchase(eggs(), eggs())).id());

        assertThat(stocks.of(egg.id()).quantity()).isEqualByComparingTo("90");
        assertThat(movements.added.get(1).balance()).isEqualByComparingTo("90");
    }

    @Test
    void aConfirmedPurchaseCannotBeConfirmedOrReplacedAgain() {
        var confirmed = service.confirm(service.create(purchase(eggs())).id());

        assertThatThrownBy(() -> service.confirm(confirmed.id()))
                .isInstanceOf(InvalidPurchaseStateException.class);
        assertThatThrownBy(() -> service.replace(confirmed.id(), purchase(eggs())))
                .isInstanceOf(InvalidPurchaseStateException.class);
    }

    @Test
    void anItemDeactivatedAfterTheDraftStopsTheConfirmation() {
        var draft = service.create(purchase(eggs()));
        items.save(egg.withActive(false));

        assertInvalid(() -> service.confirm(draft.id()), "items[0].itemId", Reason.INACTIVE);
        assertThat(movements.added).isEmpty();
    }

    // --- Void ---------------------------------------------------------------------------------

    @Test
    void voidingADraftDoesNotTouchTheStock() {
        var voided = service.voidIt(service.create(purchase(eggs())).id(), " Factura repetida ");

        assertThat(voided.status()).isEqualTo(PurchaseStatus.VOIDED);
        assertThat(voided.voided().reason()).isEqualTo("Factura repetida");
        assertThat(movements.added).isEmpty();
    }

    @Test
    void voidingAConfirmedPurchaseTakesItsStockBack() {
        service.confirm(
                service.create(
                                purchase(
                                        new NewPurchase.Line(
                                                egg.id(), "unit", d("10"), null, d("0.10"),
                                                d("0"))))
                        .id());
        var second =
                service.confirm(
                        service.create(
                                        purchase(
                                                new NewPurchase.Line(
                                                        egg.id(), "unit", d("30"), null, d("0.20"),
                                                        d("0"))))
                                .id());

        service.voidIt(second.id(), "Devuelta");

        assertThat(stocks.of(egg.id()).quantity()).isEqualByComparingTo("10");
        assertThat(stocks.of(egg.id()).averageCost()).isEqualByComparingTo("0.10");
        var reversal = movements.added.getLast();
        assertThat(reversal.type()).isEqualTo(MovementType.PURCHASE_VOID);
        assertThat(reversal.direction()).isEqualTo(Direction.OUT);
        assertThat(reversal.note()).isEqualTo("Devuelta");
    }

    @Test
    void aPurchaseWhoseStockWasUsedCannotBeVoided() {
        var confirmed = service.confirm(service.create(purchase(eggs())).id());
        stocks.save(stocks.of(egg.id()).exit(d("10"), "Huevo", "unit"));

        assertThatThrownBy(() -> service.voidIt(confirmed.id(), "Devuelta"))
                .isInstanceOf(InsufficientStockException.class);
    }
}
