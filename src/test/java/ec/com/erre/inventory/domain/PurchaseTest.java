package ec.com.erre.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PurchaseTest {

    private static final ItemRef EGG = new ItemRef(UUID.randomUUID(), "Huevo");
    private static final ItemRef FLOUR = new ItemRef(UUID.randomUUID(), "Harina");
    private static final Supplier SAN_PEDRO =
            Supplier.create(
                    UUID.randomUUID(),
                    new Identification(IdentificationType.RUC, "1790012345001"),
                    "Avícola San Pedro S.A.",
                    null,
                    Contact.NONE,
                    15,
                    null);

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    /** 30 eggs at 0.1817 + 15 free: 5.45 spread over 45 eggs. */
    private static PurchaseLine eggs() {
        return new PurchaseLine(
                1, EGG, "unit", d("30"), d("15"), d("0.1817"), d("0"), "unit", d("45"));
    }

    /** 2 kg of flour at 1.20 + 15 % VAT, stocked in grams. */
    private static PurchaseLine flour() {
        return new PurchaseLine(2, FLOUR, "kg", d("2"), d("0"), d("1.20"), d("15"), "g", d("2000"));
    }

    private static Purchase draft() {
        return Purchase.draft(
                UUID.randomUUID(),
                SAN_PEDRO,
                LocalDate.of(2026, 11, 28),
                "001-002-1",
                null,
                List.of(eggs(), flour()));
    }

    @Test
    void theBonusLowersTheCostOfEveryUnitReceived() {
        var line = eggs();

        assertThat(line.net()).isEqualByComparingTo("5.45");
        assertThat(line.vat()).isEqualByComparingTo("0");
        assertThat(line.unitCost()).isEqualByComparingTo("0.121111");
        assertThat(line.unitCostWithVat()).isEqualByComparingTo("0.121111");
    }

    @Test
    void theVatOfTheLineGoesIntoTheCostWithVat() {
        var line = flour();

        assertThat(line.net()).isEqualByComparingTo("2.40");
        assertThat(line.vat()).isEqualByComparingTo("0.36");
        assertThat(line.total()).isEqualByComparingTo("2.76");
        assertThat(line.unitCost()).isEqualByComparingTo("0.0012");
        assertThat(line.unitCostWithVat()).isEqualByComparingTo("0.00138");
    }

    @Test
    void aDraftIsDueAfterTheCreditDaysAndAddsItsLines() {
        var purchase = draft();

        assertThat(purchase.status()).isEqualTo(PurchaseStatus.DRAFT);
        assertThat(purchase.dueDate()).isEqualTo(LocalDate.of(2026, 12, 13));
        assertThat(purchase.net()).isEqualByComparingTo("7.85");
        assertThat(purchase.vat()).isEqualByComparingTo("0.36");
        assertThat(purchase.total()).isEqualByComparingTo("8.21");
    }

    @Test
    void onlyADraftIsReplacedOrConfirmed() {
        var confirmed = draft().confirm("eromero", Instant.EPOCH);

        assertThat(confirmed.status()).isEqualTo(PurchaseStatus.CONFIRMED);
        assertThat(confirmed.confirmed().by()).isEqualTo("eromero");
        assertThatThrownBy(() -> confirmed.confirm("eromero", Instant.EPOCH))
                .isInstanceOf(InvalidPurchaseStateException.class);
        assertThatThrownBy(() -> confirmed.replacedBy(draft()))
                .isInstanceOf(InvalidPurchaseStateException.class);
    }

    @Test
    void aVoidedPurchaseCannotBeVoidedAgainAndNeedsAReason() {
        var voided = draft().voidIt("eromero", Instant.EPOCH, "Factura repetida");

        assertThat(voided.status()).isEqualTo(PurchaseStatus.VOIDED);
        assertThat(voided.voided().reason()).isEqualTo("Factura repetida");
        assertThatThrownBy(() -> voided.voidIt("eromero", Instant.EPOCH, "Otra vez"))
                .isInstanceOf(InvalidPurchaseStateException.class);
        assertThatThrownBy(() -> draft().voidIt("eromero", Instant.EPOCH, " "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aReplacedDraftKeepsItsIdAndNumber() {
        var original = draft();
        var replaced = original.replacedBy(draft());

        assertThat(replaced.id()).isEqualTo(original.id());
        assertThat(replaced.number()).isEqualTo(original.number());
    }

    @Test
    void aLineNeedsAPositiveQuantityAndAVatBelowOneHundred() {
        assertThatThrownBy(() ->
                        new PurchaseLine(
                                1, EGG, "unit", d("0"), d("0"), d("1"), d("0"), "unit", d("1")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() ->
                        new PurchaseLine(
                                1, EGG, "unit", d("1"), d("0"), d("1"), d("100"), "unit", d("1")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() ->
                        new PurchaseLine(
                                1,
                                EGG,
                                "unit",
                                d("1"),
                                d("0"),
                                d("0.12345"),
                                d("0"),
                                "unit",
                                d("1")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // --- What is paid ----------------------------------------------------------------------------

    @Test
    void aConfirmedPurchaseOwesItsTotalUntilItIsPaid() {
        var confirmed = draft().confirm("eromero", Instant.EPOCH);

        assertThat(confirmed.balance()).isEqualByComparingTo("8.21");
        assertThat(confirmed.paymentState()).isEqualTo(Purchase.PaymentState.UNPAID);

        var part = confirmed.pay(d("3.00"));
        assertThat(part.paid()).isEqualByComparingTo("3.00");
        assertThat(part.balance()).isEqualByComparingTo("5.21");
        assertThat(part.paymentState()).isEqualTo(Purchase.PaymentState.PARTIAL);

        var whole = part.pay(d("5.21"));
        assertThat(whole.balance()).isEqualByComparingTo("0");
        assertThat(whole.paymentState()).isEqualTo(Purchase.PaymentState.PAID);

        var owedAgain = whole.unpay(d("3.00"));
        assertThat(owedAgain.balance()).isEqualByComparingTo("3.00");
        assertThat(owedAgain.paymentState()).isEqualTo(Purchase.PaymentState.PARTIAL);
    }

    @Test
    void aDraftOwesNothingAndCannotBePaid() {
        var purchase = draft();

        assertThat(purchase.balance()).isEqualByComparingTo("0");
        assertThat(purchase.paymentState()).isNull();
        assertThatThrownBy(() -> purchase.pay(d("1")))
                .isInstanceOf(InvalidPurchaseStateException.class);
    }

    @Test
    void aPaymentIsPositiveAndWithinTheBalance() {
        var confirmed = draft().confirm("eromero", Instant.EPOCH);

        assertThatThrownBy(() -> confirmed.pay(d("8.22")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> confirmed.pay(d("0")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> confirmed.unpay(d("0.01")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aPurchaseWithPaymentsCannotBeVoided() {
        var paid = draft().confirm("eromero", Instant.EPOCH).pay(d("1.00"));

        assertThatThrownBy(() -> paid.voidIt("eromero", Instant.EPOCH, "Error"))
                .isInstanceOfSatisfying(
                        PurchaseHasPaymentsException.class,
                        ex -> assertThat(ex.number()).isEqualTo(paid.number()));
        assertThat(paid.unpay(d("1.00")).voidIt("eromero", Instant.EPOCH, "Error").status())
                .isEqualTo(PurchaseStatus.VOIDED);
    }
}
