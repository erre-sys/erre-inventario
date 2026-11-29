package ec.com.erre.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class SupplierTest {

    private static final Identification RUC =
            new Identification(IdentificationType.RUC, "1790012345001");

    private static Supplier sanPedro() {
        return Supplier.create(
                UUID.randomUUID(),
                RUC,
                "Avícola San Pedro S.A.",
                "Huevos San Pedro",
                Contact.NONE.withPhone("+593 99 123 4567"),
                15,
                null);
    }

    @Test
    void aNewSupplierIsActiveAndNotAudited() {
        var supplier = sanPedro();

        assertThat(supplier.active()).isTrue();
        assertThat(supplier.audit()).isNull();
        assertThat(supplier.identification()).isEqualTo(RUC);
    }

    @Test
    void theLegalNameIsRequired() {
        var supplier = sanPedro();

        assertThatThrownBy(() -> supplier.withLegalName(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Legal name");
        assertThatThrownBy(() -> supplier.withLegalName("a".repeat(Supplier.LEGAL_NAME_MAX + 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theTradeNameAndTheNotesCanBeRemoved() {
        var supplier = sanPedro().withNotes("Entrega martes y viernes");

        assertThat(supplier.withTradeName(null).tradeName()).isNull();
        assertThat(supplier.withNotes(null).notes()).isNull();
        assertThatThrownBy(() -> supplier.withNotes(""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void creditDaysGoFromZeroToAYear() {
        var supplier = sanPedro();

        assertThat(supplier.withCreditDays(0).creditDays()).isZero();
        assertThat(supplier.withCreditDays(365).creditDays()).isEqualTo(365);
        assertThatThrownBy(() -> supplier.withCreditDays(-1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> supplier.withCreditDays(366))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theIdentificationAndTheContactAreRequired() {
        var supplier = sanPedro();

        assertThatThrownBy(() -> supplier.withIdentification(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> supplier.withContact(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void changesKeepTheRest() {
        var supplier = sanPedro();
        var changed =
                supplier.withIdentification(
                                new Identification(IdentificationType.CEDULA, "1712345678"))
                        .withActive(false);

        assertThat(changed.id()).isEqualTo(supplier.id());
        assertThat(changed.legalName()).isEqualTo(supplier.legalName());
        assertThat(changed.contact()).isEqualTo(supplier.contact());
        assertThat(changed.creditDays()).isEqualTo(15);
        assertThat(changed.active()).isFalse();
    }
}
