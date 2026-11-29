package ec.com.erre.inventory.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.com.erre.inventory.application.InvalidFieldException.Reason;
import ec.com.erre.inventory.domain.Contact;
import ec.com.erre.inventory.domain.Identification;
import ec.com.erre.inventory.domain.IdentificationType;
import ec.com.erre.inventory.domain.Supplier;
import ec.com.erre.inventory.domain.SupplierAlreadyExistsException;
import ec.com.erre.inventory.domain.SupplierNotFoundException;
import ec.com.erre.inventory.domain.port.SupplierSearch;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class SupplierServiceTest {

    private final SupplierService service = new SupplierService(new InMemorySupplierRepository());

    private static NewSupplier sanPedro() {
        return new NewSupplier(
                IdentificationType.RUC,
                " 1790012345001 ",
                " Avícola San Pedro S.A. ",
                "Huevos San Pedro",
                " ",
                "+593 99 123 4567",
                null,
                null,
                15,
                "");
    }

    private static NewSupplier withIdentification(IdentificationType type, String number) {
        return new NewSupplier(type, number, "Proveedor", null, null, null, null, null, null, null);
    }

    private static SupplierChanges changes() {
        return new SupplierChanges(
                null, null, null, null, null, null, null, null, null, null, null);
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

    // --- Create -------------------------------------------------------------------------------

    @Test
    void aNewSupplierIsStrippedAndBlankOptionalTextsAreMissing() {
        var created = service.create(sanPedro());

        assertThat(created.identification())
                .isEqualTo(new Identification(IdentificationType.RUC, "1790012345001"));
        assertThat(created.legalName()).isEqualTo("Avícola San Pedro S.A.");
        assertThat(created.contact().name()).isNull();
        assertThat(created.contact().phone()).isEqualTo("+593 99 123 4567");
        assertThat(created.notes()).isNull();
        assertThat(created.creditDays()).isEqualTo(15);
        assertThat(created.active()).isTrue();
        assertThat(service.get(created.id())).isEqualTo(created);
    }

    @Test
    void withoutCreditDaysItIsCash() {
        var created = service.create(withIdentification(IdentificationType.CEDULA, "1712345678"));

        assertThat(created.creditDays()).isZero();
        assertThat(created.contact()).isEqualTo(Contact.NONE);
    }

    @Test
    void theIdentificationIsUnique() {
        service.create(sanPedro());

        assertThatThrownBy(() ->
                        service.create(withIdentification(IdentificationType.RUC, "1790012345001")))
                .isInstanceOfSatisfying(
                        SupplierAlreadyExistsException.class,
                        exists ->
                                assertThat(exists.identification().number())
                                        .isEqualTo("1790012345001"));
    }

    @Test
    void theSamePassportInLowerCaseIsTheSameIdentification() {
        service.create(withIdentification(IdentificationType.PASSPORT, "ab123"));

        assertThatThrownBy(() ->
                        service.create(withIdentification(IdentificationType.PASSPORT, "AB123")))
                .isInstanceOf(SupplierAlreadyExistsException.class);
    }

    @Test
    void theNumberMustHaveTheFormatOfItsType() {
        assertInvalid(
                () -> service.create(withIdentification(IdentificationType.RUC, "1712345678")),
                SupplierService.IDENTIFICATION_NUMBER,
                Reason.INVALID_FORMAT);
        assertInvalid(
                () -> service.create(withIdentification(IdentificationType.CEDULA, "17123456ab")),
                SupplierService.IDENTIFICATION_NUMBER,
                Reason.INVALID_FORMAT);
    }

    @Test
    void theIdentificationIsRequired() {
        assertInvalid(
                () -> service.create(withIdentification(null, "1712345678")),
                SupplierService.IDENTIFICATION_TYPE,
                Reason.REQUIRED);
        assertInvalid(
                () -> service.create(withIdentification(IdentificationType.CEDULA, " ")),
                SupplierService.IDENTIFICATION_NUMBER,
                Reason.REQUIRED);
    }

    // --- Read ---------------------------------------------------------------------------------

    @Test
    void anUnknownSupplierIsNotFound() {
        var id = UUID.randomUUID();

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOfSatisfying(
                        SupplierNotFoundException.class,
                        notFound -> assertThat(notFound.id()).isEqualTo(id));
    }

    @Test
    void suppliersAreListedByPage() {
        service.create(sanPedro());
        service.create(withIdentification(IdentificationType.CEDULA, "1712345678"));

        var page = service.list(SupplierSearch.firstPage());

        assertThat(page.content())
                .extracting(Supplier::legalName)
                .containsExactly("Avícola San Pedro S.A.", "Proveedor");
    }

    // --- Update -------------------------------------------------------------------------------

    @Test
    void anEmptyPatchChangesNothing() {
        var created = service.create(sanPedro());

        assertThat(service.update(created.id(), changes())).isEqualTo(created);
    }

    @Test
    void onlyTheSentFieldsChangeAndOptionalTextsCanBeRemoved() {
        var created = service.create(sanPedro());

        var updated =
                service.update(
                        created.id(),
                        new SupplierChanges(
                                null,
                                null,
                                " Avícola San Pedro Cía. Ltda. ",
                                Change.remove(),
                                Change.to("María Pérez"),
                                Change.remove(),
                                Change.to("ventas@sanpedro.ec"),
                                null,
                                30,
                                Change.to(" Entrega martes "),
                                false));

        assertThat(updated.legalName()).isEqualTo("Avícola San Pedro Cía. Ltda.");
        assertThat(updated.tradeName()).isNull();
        assertThat(updated.contact())
                .isEqualTo(new Contact("María Pérez", null, "ventas@sanpedro.ec", null));
        assertThat(updated.creditDays()).isEqualTo(30);
        assertThat(updated.notes()).isEqualTo("Entrega martes");
        assertThat(updated.active()).isFalse();
        assertThat(updated.identification()).isEqualTo(created.identification());
    }

    @Test
    void theIdentificationChangesWithItsTypeAndNumberTogether() {
        var created = service.create(sanPedro());

        var updated =
                service.update(
                        created.id(),
                        new SupplierChanges(
                                IdentificationType.CEDULA,
                                "1712345678",
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null));

        assertThat(updated.identification())
                .isEqualTo(new Identification(IdentificationType.CEDULA, "1712345678"));
        assertInvalid(
                () ->
                        service.update(
                                created.id(),
                                new SupplierChanges(
                                        null,
                                        "1790012345001",
                                        null,
                                        null,
                                        null,
                                        null,
                                        null,
                                        null,
                                        null,
                                        null,
                                        null)),
                SupplierService.IDENTIFICATION_TYPE,
                Reason.REQUIRED);
    }

    @Test
    void aNewIdentificationCannotBelongToAnotherSupplier() {
        service.create(sanPedro());
        var other = service.create(withIdentification(IdentificationType.CEDULA, "1712345678"));

        assertThatThrownBy(() ->
                        service.update(
                                other.id(),
                                new SupplierChanges(
                                        IdentificationType.RUC,
                                        "1790012345001",
                                        null,
                                        null,
                                        null,
                                        null,
                                        null,
                                        null,
                                        null,
                                        null,
                                        null)))
                .isInstanceOf(SupplierAlreadyExistsException.class);
    }

    @Test
    void sendingTheSameIdentificationIsNotADuplicate() {
        var created = service.create(sanPedro());

        var updated =
                service.update(
                        created.id(),
                        new SupplierChanges(
                                IdentificationType.RUC,
                                "1790012345001",
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                5,
                                null,
                                null));

        assertThat(updated.creditDays()).isEqualTo(5);
    }

    @Test
    void anUnknownSupplierCannotBeChanged() {
        assertThatThrownBy(() -> service.update(UUID.randomUUID(), changes()))
                .isInstanceOf(SupplierNotFoundException.class);
    }
}
