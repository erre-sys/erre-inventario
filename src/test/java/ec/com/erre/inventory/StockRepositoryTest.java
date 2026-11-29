package ec.com.erre.inventory;

import static org.assertj.core.api.Assertions.assertThat;

import ec.com.erre.inventory.domain.Contact;
import ec.com.erre.inventory.domain.Identification;
import ec.com.erre.inventory.domain.IdentificationType;
import ec.com.erre.inventory.domain.Item;
import ec.com.erre.inventory.domain.ItemCategory;
import ec.com.erre.inventory.domain.ItemKind;
import ec.com.erre.inventory.domain.ItemRef;
import ec.com.erre.inventory.domain.Movement;
import ec.com.erre.inventory.domain.Movement.DocumentRef;
import ec.com.erre.inventory.domain.Movement.DocumentType;
import ec.com.erre.inventory.domain.MovementType;
import ec.com.erre.inventory.domain.Purchase;
import ec.com.erre.inventory.domain.PurchaseLine;
import ec.com.erre.inventory.domain.PurchaseStatus;
import ec.com.erre.inventory.domain.Supplier;
import ec.com.erre.inventory.domain.port.ItemCategoryRepository;
import ec.com.erre.inventory.domain.port.ItemRepository;
import ec.com.erre.inventory.domain.port.MovementRepository;
import ec.com.erre.inventory.domain.port.PurchaseRepository;
import ec.com.erre.inventory.domain.port.PurchaseSearch;
import ec.com.erre.inventory.domain.port.StockEntry;
import ec.com.erre.inventory.domain.port.StockRepository;
import ec.com.erre.inventory.domain.port.StockSearch;
import ec.com.erre.inventory.domain.port.SupplierRepository;
import ec.com.erre.inventory.domain.port.UnitRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

/** Migration V5 and the stock, kardex and purchase adapters, against a real PostgreSQL. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class StockRepositoryTest {

    @Autowired ItemCategoryRepository categories;
    @Autowired ItemRepository items;
    @Autowired UnitRepository units;
    @Autowired SupplierRepository suppliers;
    @Autowired StockRepository stocks;
    @Autowired MovementRepository movements;
    @Autowired PurchaseRepository purchases;

    private Item egg;
    private Item flour;
    private Supplier sanPedro;

    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext()
                .setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(
                                "eromero", null, List.of()));
        var dairy = categories.save(ItemCategory.create(UUID.randomUUID(), "Lácteos"));
        egg = item("Huevo", dairy, "unit", "30");
        flour = item("Harina", dairy, "g", "0");
        sanPedro =
                suppliers.save(
                        Supplier.create(
                                UUID.randomUUID(),
                                new Identification(IdentificationType.RUC, "1790012345001"),
                                "Avícola San Pedro S.A.",
                                null,
                                Contact.NONE,
                                15,
                                null));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    private Item item(String name, ItemCategory category, String unit, String minimum) {
        return items.save(
                Item.create(
                        UUID.randomUUID(),
                        name,
                        ItemKind.PURCHASED,
                        category,
                        units.findByCode(unit).orElseThrow(),
                        d(minimum),
                        null));
    }

    private Purchase draft(LocalDate date) {
        return Purchase.draft(
                UUID.randomUUID(),
                sanPedro,
                date,
                "001-002-1",
                null,
                List.of(
                        new PurchaseLine(
                                1,
                                ItemRef.of(egg),
                                "unit",
                                d("30"),
                                d("15"),
                                d("0.1817"),
                                d("0"),
                                "unit",
                                d("45")),
                        new PurchaseLine(
                                2,
                                ItemRef.of(flour),
                                "kg",
                                d("2"),
                                d("0"),
                                d("1.20"),
                                d("15"),
                                "g",
                                d("2000"))));
    }

    @Test
    void aNewItemHasAnEmptyStock() {
        var stock = stocks.lock(egg.id());

        assertThat(stock.quantity()).isZero();
        assertThat(stock.averageCost()).isZero();
        assertThat(stock.lastCost()).isNull();
    }

    @Test
    void theStockIsSavedAndListedWithItsItem() {
        stocks.save(
                stocks.lock(flour.id())
                        .enter(d("2000"), d("0.0012"), d("0.00138"))
                        .withLastCosts(d("0.0012"), d("0.00138")));

        var page = stocks.search(new StockSearch(null, null, null, null, 0, 20));

        assertThat(page.content()).extracting(StockEntry::name).containsExactly("Harina", "Huevo");
        var harina = page.content().getFirst();
        assertThat(harina.stock().quantity()).isEqualByComparingTo("2000");
        assertThat(harina.stock().averageCostWithVat()).isEqualByComparingTo("0.00138");
        assertThat(harina.stock().lastCost()).isEqualByComparingTo("0.0012");
        assertThat(harina.stockUnit()).isEqualTo("g");
        assertThat(harina.category()).isEqualTo("Lácteos");
    }

    @Test
    void theLowFilterComparesTheStockWithTheMinimum() {
        var low = stocks.search(new StockSearch(null, null, true, null, 0, 20));
        var enough = stocks.search(new StockSearch("har", null, false, null, 0, 20));

        assertThat(low.content()).extracting(StockEntry::name).containsExactly("Huevo");
        assertThat(low.content().getFirst().low()).isTrue();
        assertThat(enough.content()).extracting(StockEntry::name).containsExactly("Harina");
    }

    @Test
    void movementsAreAddedAndReadNewestFirstWithTheirDocument() {
        var before = stocks.lock(egg.id());
        var afterIn = before.enter(d("45"), d("0.121111"), d("0.121111"));
        var document = new DocumentRef(DocumentType.PURCHASE, UUID.randomUUID(), 7);
        movements.add(
                Movement.of(
                        ItemRef.of(egg),
                        MovementType.PURCHASE,
                        before,
                        afterIn,
                        d("0.121111"),
                        d("0.121111"),
                        document,
                        null));
        var afterOut = afterIn.exit(d("2"), "Huevo", "unit");
        movements.add(
                Movement.of(
                        ItemRef.of(egg),
                        MovementType.WASTE,
                        afterIn,
                        afterOut,
                        d("0.121111"),
                        d("0.121111"),
                        null,
                        "Rotos"));

        var kardex = movements.findByItem(egg.id(), null, null, 0, 20);

        assertThat(kardex.content())
                .extracting(Movement::type)
                .containsExactly(MovementType.WASTE, MovementType.PURCHASE);
        var purchase = kardex.content().get(1);
        assertThat(purchase.document()).isEqualTo(document);
        assertThat(purchase.balance()).isEqualByComparingTo("45");
        assertThat(purchase.createdBy()).isEqualTo("eromero");
        assertThat(purchase.item().name()).isEqualTo("Huevo");
        assertThat(movements.findByItem(flour.id(), null, null, 0, 20).content()).isEmpty();
        var today = LocalDate.now(java.time.ZoneId.of("America/Guayaquil"));
        assertThat(movements.findByItem(egg.id(), today.plusDays(1), null, 0, 20).content())
                .isEmpty();
        assertThat(movements.findByItem(egg.id(), today, today, 0, 20).content()).hasSize(2);
    }

    @Test
    void aPurchaseGetsConsecutiveNumbersAndKeepsItsLines() {
        var first = purchases.save(draft(LocalDate.of(2026, 11, 27)));
        var second = purchases.save(draft(LocalDate.of(2026, 11, 28)));

        assertThat(second.number()).isEqualTo(first.number() + 1);
        var read = purchases.findById(first.id()).orElseThrow();
        assertThat(read.lines()).hasSize(2);
        assertThat(read.lines().getFirst().item().name()).isEqualTo("Huevo");
        assertThat(read.lines().get(1).stockUnit()).isEqualTo("g");
        assertThat(read.total()).isEqualByComparingTo("8.21");
        assertThat(read.supplier().legalName()).isEqualTo("Avícola San Pedro S.A.");
        assertThat(read.audit().createdBy()).isEqualTo("eromero");
    }

    @Test
    void aDraftIsReplacedAndConfirmed() {
        var stored = purchases.save(draft(LocalDate.of(2026, 11, 28)));
        var oneLine =
                Purchase.draft(
                        UUID.randomUUID(),
                        sanPedro,
                        LocalDate.of(2026, 11, 29),
                        null,
                        "Solo huevos",
                        List.of(
                                new PurchaseLine(
                                        1,
                                        ItemRef.of(egg),
                                        "unit",
                                        d("12"),
                                        d("0"),
                                        d("0.20"),
                                        d("0"),
                                        "unit",
                                        d("12"))));

        var replaced = purchases.save(stored.replacedBy(oneLine));
        var confirmed =
                purchases.save(replaced.confirm("eromero", Instant.parse("2026-11-29T15:00:00Z")));

        var read = purchases.findById(stored.id()).orElseThrow();
        assertThat(read.lines()).hasSize(1);
        assertThat(read.notes()).isEqualTo("Solo huevos");
        assertThat(read.status()).isEqualTo(PurchaseStatus.CONFIRMED);
        assertThat(read.confirmed().at()).isEqualTo(Instant.parse("2026-11-29T15:00:00Z"));
        assertThat(confirmed.number()).isEqualTo(stored.number());
    }

    @Test
    void purchasesAreListedNewestFirstAndFiltered() {
        var older = purchases.save(draft(LocalDate.of(2026, 11, 1)));
        var newer = purchases.save(draft(LocalDate.of(2026, 11, 28)));
        purchases.save(newer.confirm("eromero", Instant.EPOCH));

        var all = purchases.search(new PurchaseSearch(null, null, null, null, 0, 20));
        var drafts =
                purchases.search(new PurchaseSearch(PurchaseStatus.DRAFT, null, null, null, 0, 20));
        var november =
                purchases.search(
                        new PurchaseSearch(
                                null,
                                sanPedro.id(),
                                LocalDate.of(2026, 11, 2),
                                LocalDate.of(2026, 11, 30),
                                0,
                                20));

        assertThat(all.content()).extracting(Purchase::id).containsExactly(newer.id(), older.id());
        assertThat(drafts.content()).extracting(Purchase::id).containsExactly(older.id());
        assertThat(november.content()).extracting(Purchase::id).containsExactly(newer.id());
        assertThat(all.content().getFirst().lines()).hasSize(2);
    }
}
