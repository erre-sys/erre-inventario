package ec.com.erre.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.com.erre.inventory.domain.Purchase.SupplierRef;
import ec.com.erre.inventory.domain.SupplierPayment.Allocation;
import ec.com.erre.inventory.domain.SupplierPayment.Method;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SupplierPaymentTest {

    private static final SupplierRef SAN_PEDRO =
            new SupplierRef(UUID.randomUUID(), "Avícola San Pedro S.A.");
    private static final UUID FIRST = UUID.randomUUID();
    private static final UUID SECOND = UUID.randomUUID();

    private static Allocation allocation(UUID purchase, String amount) {
        return new Allocation(purchase, 1, null, new BigDecimal(amount));
    }

    private static SupplierPayment payment(List<Allocation> allocations) {
        return new SupplierPayment(
                UUID.randomUUID(),
                7,
                SAN_PEDRO,
                LocalDate.of(2026, 12, 5),
                Method.TRANSFER,
                "Transferencia 000123",
                null,
                allocations,
                null,
                null);
    }

    @Test
    void theAmountIsTheSumOfWhatItPays() {
        var payment = payment(List.of(allocation(FIRST, "5.45"), allocation(SECOND, "2.76")));

        assertThat(payment.amount()).isEqualByComparingTo("8.21");
        assertThat(payment.active()).isTrue();
    }

    @Test
    void itPaysFromOneToFiftyPurchasesOnceEach() {
        assertThatThrownBy(() -> payment(List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> payment(List.of(allocation(FIRST, "1"), allocation(FIRST, "2"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anAllocationIsPositiveInCents() {
        assertThatThrownBy(() -> allocation(FIRST, "0"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> allocation(FIRST, "1.005"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(allocation(FIRST, "1.50").amount()).isEqualByComparingTo("1.5");
    }

    @Test
    void aVoidedPaymentCannotBeVoidedAgainAndNeedsAReason() {
        var payment = payment(List.of(allocation(FIRST, "5")));

        assertThatThrownBy(() -> payment.voidIt("eromero", Instant.EPOCH, " "))
                .isInstanceOf(IllegalArgumentException.class);
        var voided = payment.voidIt("eromero", Instant.EPOCH, "Transferencia rechazada");
        assertThat(voided.active()).isFalse();
        assertThat(voided.voided().reason()).isEqualTo("Transferencia rechazada");
        assertThatThrownBy(() -> voided.voidIt("eromero", Instant.EPOCH, "Otra vez"))
                .isInstanceOfSatisfying(
                        PaymentAlreadyVoidedException.class,
                        ex -> assertThat(ex.number()).isEqualTo(7));
    }
}
