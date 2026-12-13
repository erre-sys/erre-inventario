package ec.com.erre.inventory.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.com.erre.inventory.application.InvalidFieldException.Reason;
import ec.com.erre.inventory.domain.Contact;
import ec.com.erre.inventory.domain.Dimension;
import ec.com.erre.inventory.domain.Identification;
import ec.com.erre.inventory.domain.IdentificationType;
import ec.com.erre.inventory.domain.Item;
import ec.com.erre.inventory.domain.ItemCategory;
import ec.com.erre.inventory.domain.ItemKind;
import ec.com.erre.inventory.domain.PaymentAlreadyVoidedException;
import ec.com.erre.inventory.domain.Purchase;
import ec.com.erre.inventory.domain.PurchaseHasPaymentsException;
import ec.com.erre.inventory.domain.PurchaseStatus;
import ec.com.erre.inventory.domain.Supplier;
import ec.com.erre.inventory.domain.SupplierPayment.Method;
import ec.com.erre.inventory.domain.SupplierPaymentNotFoundException;
import ec.com.erre.inventory.domain.Unit;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class SupplierPaymentServiceTest {

    private static final Unit UNIT =
            new Unit("unit", "Unidad", Dimension.COUNT, BigDecimal.ONE, true, true);
    private static final ItemCategory DAIRY = ItemCategory.create(UUID.randomUUID(), "Lácteos");

    /** 2026-12-05 at 22:00 in Quito, already 2026-12-06 in UTC. */
    private static final Instant NOW = Instant.parse("2026-12-06T03:00:00Z");

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 5);

    private final InMemoryItemRepository items = new InMemoryItemRepository();
    private final InMemorySupplierRepository suppliers = new InMemorySupplierRepository();
    private final InMemoryStock.Purchases purchaseStore = new InMemoryStock.Purchases();
    private final InMemoryStock.Payments paymentStore = new InMemoryStock.Payments();
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final InMemoryStock.Lots lots = new InMemoryStock.Lots();
    private final PurchaseService purchases =
            new PurchaseService(
                    purchaseStore,
                    suppliers,
                    items,
                    new InMemoryUnitRepository().with(UNIT),
                    new InMemoryStock.Stocks(),
                    new InMemoryStock.Movements(),
                    () -> Optional.of("eromero"),
                    clock,
                    lots.service(clock),
                    new InventoryEvents(new RecordingEventPublisher()));
    private final SupplierPaymentService service =
            new SupplierPaymentService(
                    paymentStore,
                    purchaseStore,
                    suppliers,
                    () -> Optional.of("eromero"),
                    clock,
                    ZoneId.of("America/Guayaquil"));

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
    private final Supplier sanPedro = supplier("1790012345001", "Avícola San Pedro S.A.");
    private final Supplier other = supplier("1790098765001", "Distribuidora Andina");

    private Supplier supplier(String ruc, String name) {
        return suppliers.save(
                Supplier.create(
                        UUID.randomUUID(),
                        new Identification(IdentificationType.RUC, ruc),
                        name,
                        null,
                        Contact.NONE,
                        15,
                        null));
    }

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    /** A confirmed purchase of 10 eggs at the given price, without VAT: its total is 10 × price. */
    private Purchase confirmed(Supplier supplier, String price) {
        var draft =
                purchases.create(
                        new NewPurchase(
                                supplier.id(),
                                LocalDate.of(2026, 11, 28),
                                null,
                                null,
                                List.of(
                                        new NewPurchase.Line(
                                                egg.id(), "unit", d("10"), null, d(price),
                                                d("0")))));
        return purchases.confirm(draft.id());
    }

    private NewSupplierPayment pay(
            Supplier supplier, NewSupplierPayment.Allocation... allocations) {
        return new NewSupplierPayment(
                supplier.id(), TODAY, Method.TRANSFER, " 000123 ", " ", List.of(allocations));
    }

    private static NewSupplierPayment.Allocation of(Purchase purchase, String amount) {
        return new NewSupplierPayment.Allocation(purchase.id(), d(amount));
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

    @Test
    void aPartialPaymentLowersWhatIsOwedOfThePurchase() {
        var purchase = confirmed(sanPedro, "0.50");

        var payment = service.register(pay(sanPedro, of(purchase, "3.00")));

        assertThat(payment.number()).isEqualTo(1);
        assertThat(payment.reference()).isEqualTo("000123");
        assertThat(payment.notes()).isNull();
        assertThat(payment.amount()).isEqualByComparingTo("3.00");
        assertThat(payment.allocations().getFirst().purchaseNumber()).isEqualTo(purchase.number());
        var after = purchases.get(purchase.id());
        assertThat(after.paid()).isEqualByComparingTo("3.00");
        assertThat(after.balance()).isEqualByComparingTo("2.00");
        assertThat(after.paymentState()).isEqualTo(Purchase.PaymentState.PARTIAL);
    }

    @Test
    void onePaymentPaysSeveralPurchasesLockedInTheOrderOfTheirIds() {
        var first = confirmed(sanPedro, "0.50");
        var second = confirmed(sanPedro, "0.25");
        purchaseStore.locks.clear();

        var payment = service.register(pay(sanPedro, of(second, "2.50"), of(first, "5.00")));

        assertThat(payment.amount()).isEqualByComparingTo("7.50");
        assertThat(purchases.get(first.id()).paymentState()).isEqualTo(Purchase.PaymentState.PAID);
        assertThat(purchases.get(second.id()).paymentState()).isEqualTo(Purchase.PaymentState.PAID);
        assertThat(purchaseStore.locks)
                .containsExactlyElementsOf(
                        List.of(first.id(), second.id()).stream().sorted().toList());
    }

    @Test
    void aPaymentCannotPayMoreThanWhatIsOwed() {
        var purchase = confirmed(sanPedro, "0.50");

        assertInvalid(
                () -> service.register(pay(sanPedro, of(purchase, "5.01"))),
                "allocations[0].amount",
                Reason.EXCEEDS_BALANCE);
        assertThat(purchases.get(purchase.id()).paid()).isEqualByComparingTo("0");
        assertThat(paymentStore.stored).isEmpty();
    }

    @Test
    void onlyConfirmedPurchasesOfTheSameSupplierArePaid() {
        var ofOther = confirmed(other, "0.50");
        var draft =
                purchases.create(
                        new NewPurchase(
                                sanPedro.id(),
                                TODAY,
                                null,
                                null,
                                List.of(
                                        new NewPurchase.Line(
                                                egg.id(), "unit", d("1"), null, d("1"), d("0")))));
        var mine = confirmed(sanPedro, "0.50");

        assertInvalid(
                () -> service.register(pay(sanPedro, of(mine, "1"), of(ofOther, "1"))),
                "allocations[1].purchaseId",
                Reason.NOT_APPLICABLE);
        assertInvalid(
                () -> service.register(pay(sanPedro, of(draft, "1"))),
                "allocations[0].purchaseId",
                Reason.NOT_APPLICABLE);
        assertInvalid(
                () ->
                        service.register(
                                pay(
                                        sanPedro,
                                        new NewSupplierPayment.Allocation(
                                                UUID.randomUUID(), d("1")))),
                "allocations[0].purchaseId",
                Reason.NOT_FOUND);
        assertInvalid(
                () -> service.register(pay(sanPedro, of(mine, "1"), of(mine, "1"))),
                "allocations[1].purchaseId",
                Reason.DUPLICATE);
    }

    @Test
    void theSupplierMustExistAndTheDateCannotBeInTheFuture() {
        var purchase = confirmed(sanPedro, "0.50");

        assertInvalid(
                () ->
                        service.register(
                                new NewSupplierPayment(
                                        UUID.randomUUID(),
                                        TODAY,
                                        Method.CASH,
                                        null,
                                        null,
                                        List.of(of(purchase, "1")))),
                "supplierId",
                Reason.NOT_FOUND);
        assertInvalid(
                () ->
                        service.register(
                                new NewSupplierPayment(
                                        sanPedro.id(),
                                        TODAY.plusDays(1),
                                        Method.CASH,
                                        null,
                                        null,
                                        List.of(of(purchase, "1")))),
                "date",
                Reason.NOT_APPLICABLE);
    }

    @Test
    void voidingAPaymentMakesItsPurchasesOweAgain() {
        var purchase = confirmed(sanPedro, "0.50");
        var payment = service.register(pay(sanPedro, of(purchase, "5.00")));

        var voided = service.voidIt(payment.id(), " Transferencia rechazada ");

        assertThat(voided.active()).isFalse();
        assertThat(voided.voided().reason()).isEqualTo("Transferencia rechazada");
        assertThat(voided.voided().by()).isEqualTo("eromero");
        assertThat(purchases.get(purchase.id()).balance()).isEqualByComparingTo("5.00");
        assertThatThrownBy(() -> service.voidIt(payment.id(), "Otra vez"))
                .isInstanceOf(PaymentAlreadyVoidedException.class);
    }

    @Test
    void aPurchaseWithActivePaymentsIsVoidedOnlyAfterItsPayments() {
        var purchase = confirmed(sanPedro, "0.50");
        var payment = service.register(pay(sanPedro, of(purchase, "1.00")));

        assertThatThrownBy(() -> purchases.voidIt(purchase.id(), "Factura errada"))
                .isInstanceOf(PurchaseHasPaymentsException.class);

        service.voidIt(payment.id(), "Factura errada");
        assertThat(purchases.voidIt(purchase.id(), "Factura errada").status())
                .isEqualTo(PurchaseStatus.VOIDED);
    }

    @Test
    void anUnknownPaymentIsNotFound() {
        assertThatThrownBy(() -> service.get(UUID.randomUUID()))
                .isInstanceOf(SupplierPaymentNotFoundException.class);
    }

    @Test
    void theListFiltersBySupplierAndStatus() {
        var purchase = confirmed(sanPedro, "0.50");
        var first = service.register(pay(sanPedro, of(purchase, "1.00")));
        service.register(pay(sanPedro, of(purchase, "1.00")));
        service.voidIt(first.id(), "Duplicado");

        assertThat(service.list(sanPedro.id(), null, true, null, null, 0, 20).content()).hasSize(1);
        assertThat(service.list(sanPedro.id(), null, false, null, null, 0, 20).content())
                .hasSize(1);
        assertThat(service.list(other.id(), null, null, null, null, 0, 20).content()).isEmpty();
    }

    @Test
    void theListFiltersByThePurchaseItPaid() {
        var first = confirmed(sanPedro, "0.50");
        var second = confirmed(sanPedro, "0.50");
        service.register(pay(sanPedro, of(first, "1.00")));
        service.register(pay(sanPedro, of(second, "1.00")));
        service.register(pay(sanPedro, of(first, "1.00"), of(second, "1.00")));

        assertThat(service.list(null, first.id(), null, null, null, 0, 20).content())
                .extracting(payment -> payment.number())
                .containsExactly(3L, 1L);
    }
}
