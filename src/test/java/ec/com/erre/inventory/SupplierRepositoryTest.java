package ec.com.erre.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.com.erre.inventory.domain.Contact;
import ec.com.erre.inventory.domain.Identification;
import ec.com.erre.inventory.domain.IdentificationType;
import ec.com.erre.inventory.domain.Supplier;
import ec.com.erre.inventory.domain.port.SupplierRepository;
import ec.com.erre.inventory.domain.port.SupplierSearch;
import ec.com.erre.inventory.domain.port.SupplierSort;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

/** Migration V4 and the supplier adapter, against a real PostgreSQL (Testcontainers). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class SupplierRepositoryTest {

    @Autowired SupplierRepository suppliers;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void signIn() {
        SecurityContextHolder.getContext()
                .setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(
                                "eromero", null, List.of()));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    private static Identification ruc(String number) {
        return new Identification(IdentificationType.RUC, number);
    }

    private Supplier supplier(Identification identification, String legalName, String tradeName) {
        return suppliers.save(
                Supplier.create(
                        UUID.randomUUID(),
                        identification,
                        legalName,
                        tradeName,
                        Contact.NONE,
                        0,
                        null));
    }

    private static SupplierSearch search(String text, Boolean active, SupplierSort sort) {
        return new SupplierSearch(text, active, 0, 20, sort, true);
    }

    @Test
    void aSupplierIsStoredWithItsContactAndAudit() {
        var stored =
                suppliers.save(
                        Supplier.create(
                                UUID.randomUUID(),
                                ruc("1790012345001"),
                                "Avícola San Pedro S.A.",
                                "Huevos San Pedro",
                                new Contact(
                                        "María Pérez",
                                        "+593 99 123 4567",
                                        "ventas@sanpedro.ec",
                                        "Av. Amazonas N24"),
                                15,
                                "Entrega martes y viernes"));

        var read = suppliers.findById(stored.id()).orElseThrow();
        assertThat(read.identification()).isEqualTo(ruc("1790012345001"));
        assertThat(read.contact().email()).isEqualTo("ventas@sanpedro.ec");
        assertThat(read.creditDays()).isEqualTo(15);
        assertThat(read.notes()).isEqualTo("Entrega martes y viernes");
        assertThat(read.audit().createdBy()).isEqualTo("eromero");
        assertThat(read.audit().updatedAt()).isNull();
    }

    @Test
    void aSupplierIsChangedAndAudited() {
        var stored = supplier(ruc("1790012345001"), "Avícola San Pedro S.A.", null);

        var changed =
                suppliers.save(
                        stored.withIdentification(
                                        new Identification(IdentificationType.CEDULA, "1712345678"))
                                .withContact(Contact.NONE.withPhone("0991234567"))
                                .withActive(false));

        assertThat(changed.identification().type()).isEqualTo(IdentificationType.CEDULA);
        assertThat(changed.contact().phone()).isEqualTo("0991234567");
        assertThat(changed.active()).isFalse();
        assertThat(changed.audit().updatedBy()).isEqualTo("eromero");
        assertThat(changed.audit().createdAt()).isEqualTo(stored.audit().createdAt());
    }

    @Test
    void theIdentificationIsUnique() {
        var stored = supplier(ruc("1790012345001"), "Avícola San Pedro S.A.", null);

        assertThat(suppliers.existsByIdentification(ruc("1790012345001"), null)).isTrue();
        assertThat(suppliers.existsByIdentification(ruc("1790012345001"), stored.id())).isFalse();
        assertThat(suppliers.existsByIdentification(ruc("1790099999001"), null)).isFalse();
        assertThatThrownBy(() -> supplier(ruc("1790012345001"), "Otro", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theSameNumberWithAnotherTypeIsAnotherIdentification() {
        supplier(new Identification(IdentificationType.CEDULA, "1712345678"), "Juan Pérez", null);

        assertThat(
                        suppliers.existsByIdentification(
                                new Identification(IdentificationType.PASSPORT, "1712345678"),
                                null))
                .isFalse();
    }

    @Test
    void theDatabaseRefusesANumberWithoutTheFormatOfItsType() {
        assertThatThrownBy(() ->
                        jdbc.update(
                                """
                                INSERT INTO supplier (id, identification_type, identification_number,
                                    legal_name, created_by, created_at)
                                VALUES (gen_random_uuid(), 'RUC', '1712345678', 'X', 'test', now())
                                """))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theTextMatchesTheLegalNameTheTradeNameOrTheNumber() {
        supplier(ruc("1790012345001"), "Avícola San Pedro S.A.", "Huevos San Pedro");
        supplier(ruc("1790099999001"), "Distribuidora Andina", null);
        supplier(
                new Identification(IdentificationType.CEDULA, "1712345678"),
                "Juan Pérez",
                "Mercado");

        assertThat(suppliers.search(search("avícola", null, null)).content())
                .extracting(Supplier::legalName)
                .containsExactly("Avícola San Pedro S.A.");
        assertThat(suppliers.search(search("MERCADO", null, null)).content())
                .extracting(Supplier::legalName)
                .containsExactly("Juan Pérez");
        assertThat(suppliers.search(search("99999", null, null)).content())
                .extracting(Supplier::legalName)
                .containsExactly("Distribuidora Andina");
        assertThat(suppliers.search(search("%", null, null)).content()).isEmpty();
    }

    @Test
    void suppliersAreFilteredByStateAndSortedWithoutTradeNameLast() {
        supplier(ruc("1790012345001"), "Avícola San Pedro S.A.", "Huevos San Pedro");
        supplier(ruc("1790099999001"), "Distribuidora Andina", null);
        suppliers.save(
                supplier(ruc("1790088888001"), "Bodega Central", "Abarrotes Central")
                        .withActive(false));

        assertThat(suppliers.search(search(null, true, SupplierSort.LEGAL_NAME)).content())
                .extracting(Supplier::legalName)
                .containsExactly("Avícola San Pedro S.A.", "Distribuidora Andina");
        var byTradeName = suppliers.search(search(null, null, SupplierSort.TRADE_NAME));
        assertThat(byTradeName.content())
                .extracting(Supplier::legalName)
                .containsExactly(
                        "Bodega Central", "Avícola San Pedro S.A.", "Distribuidora Andina");
        assertThat(byTradeName.totalElements()).isEqualTo(3);
    }
}
