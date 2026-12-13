package ec.com.erre.inventory.application;

import ec.com.erre.inventory.domain.Lot;
import ec.com.erre.inventory.domain.Movement;
import ec.com.erre.inventory.domain.Movement.DocumentType;
import ec.com.erre.inventory.domain.Production;
import ec.com.erre.inventory.domain.Purchase;
import ec.com.erre.inventory.domain.Stock;
import ec.com.erre.inventory.domain.SupplierPayment;
import ec.com.erre.inventory.domain.port.LotRepository;
import ec.com.erre.inventory.domain.port.MovementRepository;
import ec.com.erre.inventory.domain.port.Payable;
import ec.com.erre.inventory.domain.port.ProductionRepository;
import ec.com.erre.inventory.domain.port.PurchaseRepository;
import ec.com.erre.inventory.domain.port.PurchaseSearch;
import ec.com.erre.inventory.domain.port.ResultPage;
import ec.com.erre.inventory.domain.port.StockEntry;
import ec.com.erre.inventory.domain.port.StockRepository;
import ec.com.erre.inventory.domain.port.StockSearch;
import ec.com.erre.inventory.domain.port.SupplierPaymentRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Fake stock, kardex, purchases and payments for the use case tests. */
final class InMemoryStock {

    private InMemoryStock() {}

    /** Stock of any item: empty until it moves. Records the order of the locks. */
    static class Stocks implements StockRepository {

        final Map<UUID, Stock> rows = new HashMap<>();
        final List<UUID> locks = new ArrayList<>();

        @Override
        public Stock lock(UUID itemId) {
            locks.add(itemId);
            return rows.getOrDefault(itemId, Stock.empty(itemId));
        }

        @Override
        public Stock save(Stock stock) {
            rows.put(stock.itemId(), stock);
            return stock;
        }

        Stock of(UUID itemId) {
            return rows.getOrDefault(itemId, Stock.empty(itemId));
        }

        @Override
        public ResultPage<StockEntry> search(StockSearch search) {
            return new ResultPage<>(List.of(), search.page(), search.size(), 0);
        }
    }

    /** The kardex, in the order the movements were added. */
    static class Movements implements MovementRepository {

        final List<Movement> added = new ArrayList<>();

        @Override
        public Movement add(Movement movement) {
            added.add(movement);
            return movement;
        }

        @Override
        public ResultPage<Movement> findByItem(
                UUID itemId, LocalDate from, LocalDate to, int page, int size) {
            var matching =
                    added.reversed().stream()
                            .filter(movement -> movement.item().id().equals(itemId))
                            .toList();
            return new ResultPage<>(matching, page, size, matching.size());
        }
    }

    /** Purchases; a new one takes the next number, like the database. */
    static class Purchases implements PurchaseRepository {

        final Map<UUID, Purchase> stored = new LinkedHashMap<>();
        private long next = 1;

        @Override
        public ResultPage<Purchase> search(PurchaseSearch search) {
            var matching =
                    stored.values().stream()
                            .sorted(Comparator.comparing(Purchase::number).reversed())
                            .toList();
            return new ResultPage<>(matching, search.page(), search.size(), matching.size());
        }

        @Override
        public Optional<Purchase> findById(UUID id) {
            return Optional.ofNullable(stored.get(id));
        }

        final List<UUID> locks = new ArrayList<>();

        @Override
        public Optional<Purchase> lock(UUID id) {
            locks.add(id);
            return findById(id);
        }

        @Override
        public List<Payable> payables(LocalDate today) {
            return List.of();
        }

        @Override
        public Purchase save(Purchase purchase) {
            var number = stored.containsKey(purchase.id()) ? purchase.number() : next++;
            var numbered =
                    new Purchase(
                            purchase.id(),
                            number,
                            purchase.supplier(),
                            purchase.date(),
                            purchase.dueDate(),
                            purchase.invoiceNumber(),
                            purchase.status(),
                            purchase.notes(),
                            purchase.lines(),
                            purchase.paid(),
                            purchase.confirmed(),
                            purchase.voided(),
                            purchase.audit());
            stored.put(purchase.id(), numbered);
            return numbered;
        }
    }

    /** Payments to suppliers; a new one takes the next number, like the database. */
    static class Payments implements SupplierPaymentRepository {

        final Map<UUID, SupplierPayment> stored = new LinkedHashMap<>();

        @Override
        public ResultPage<SupplierPayment> search(
                UUID supplierId,
                UUID purchaseId,
                Boolean active,
                LocalDate from,
                LocalDate to,
                int page,
                int size) {
            var matching =
                    stored.values().stream()
                            .filter(payment ->
                                    supplierId == null
                                            || payment.supplier().id().equals(supplierId))
                            .filter(payment ->
                                    purchaseId == null
                                            || payment.allocations().stream()
                                                    .anyMatch(allocation ->
                                                            allocation
                                                                    .purchaseId()
                                                                    .equals(purchaseId)))
                            .filter(payment -> active == null || payment.active() == active)
                            .toList()
                            .reversed();
            return new ResultPage<>(matching, page, size, matching.size());
        }

        @Override
        public Optional<SupplierPayment> findById(UUID id) {
            return Optional.ofNullable(stored.get(id));
        }

        @Override
        public SupplierPayment save(SupplierPayment payment) {
            var number = stored.containsKey(payment.id()) ? payment.number() : stored.size() + 1L;
            var numbered =
                    new SupplierPayment(
                            payment.id(),
                            number,
                            payment.supplier(),
                            payment.date(),
                            payment.method(),
                            payment.reference(),
                            payment.notes(),
                            payment.allocations(),
                            payment.voided(),
                            payment.audit());
            stored.put(payment.id(), numbered);
            return numbered;
        }
    }

    /** Lots, in the order they entered. */
    static class Lots implements LotRepository {

        final Map<UUID, Lot> stored = new LinkedHashMap<>();

        /** A lot service on these lots, for the use case tests. */
        LotService service(Clock clock) {
            return new LotService(this, clock, ZoneId.of("America/Guayaquil"));
        }

        @Override
        public List<Lot> available(UUID itemId) {
            return stored.values().stream()
                    .filter(lot -> lot.item().id().equals(itemId) && lot.quantity().signum() > 0)
                    .sorted(Comparator.comparing((Lot lot) -> lot.info().expiryDate()))
                    .toList();
        }

        @Override
        public List<Lot> bySource(DocumentType type, UUID sourceId) {
            return stored.values().stream()
                    .filter(lot ->
                            lot.source().type() == type && lot.source().id().equals(sourceId))
                    .toList();
        }

        @Override
        public ResultPage<Lot> search(UUID itemId, LocalDate expiringBy, int page, int size) {
            var matching =
                    stored.values().stream()
                            .filter(lot -> lot.quantity().signum() > 0)
                            .filter(lot -> itemId == null || lot.item().id().equals(itemId))
                            .filter(lot ->
                                    expiringBy == null
                                            || !lot.info().expiryDate().isAfter(expiringBy))
                            .sorted(Comparator.comparing((Lot lot) -> lot.info().expiryDate()))
                            .toList();
            return new ResultPage<>(matching, page, size, matching.size());
        }

        @Override
        public Lot save(Lot lot) {
            stored.put(lot.id(), lot);
            return lot;
        }

        /** What is left of the lots of an item. */
        BigDecimal left(UUID itemId) {
            return stored.values().stream()
                    .filter(lot -> lot.item().id().equals(itemId))
                    .map(Lot::quantity)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }

    /** Productions; a new one takes the next number, like the database. */
    static class Productions implements ProductionRepository {

        final Map<UUID, Production> stored = new LinkedHashMap<>();

        @Override
        public ResultPage<Production> search(UUID itemId, int page, int size) {
            var matching =
                    stored.values().stream()
                            .filter(production ->
                                    itemId == null || production.item().id().equals(itemId))
                            .toList()
                            .reversed();
            return new ResultPage<>(matching, page, size, matching.size());
        }

        @Override
        public Optional<Production> findById(UUID id) {
            return Optional.ofNullable(stored.get(id));
        }

        @Override
        public Production add(Production production) {
            var numbered =
                    new Production(
                            production.id(),
                            stored.size() + 1L,
                            production.item(),
                            production.quantity(),
                            production.stockUnit(),
                            production.note(),
                            production.consumptions(),
                            production.portionSize(),
                            production.audit());
            stored.put(production.id(), numbered);
            return numbered;
        }

        /** Batch of erre-recetas → production, unique like its table. */
        final Map<UUID, UUID> byRecipeBatch = new LinkedHashMap<>();

        @Override
        public Optional<Production> findByRecipeBatch(UUID recipeBatchId) {
            return Optional.ofNullable(byRecipeBatch.get(recipeBatchId)).map(stored::get);
        }

        @Override
        public void linkToRecipeBatch(UUID productionId, UUID recipeBatchId) {
            if (byRecipeBatch.putIfAbsent(recipeBatchId, productionId) != null) {
                throw new IllegalStateException("The batch already became a production");
            }
        }
    }
}
