package ec.com.erre.inventory.application;

import ec.com.erre.inventory.application.InvalidFieldException.Reason;
import ec.com.erre.inventory.domain.Item;
import ec.com.erre.inventory.domain.ItemKind;
import ec.com.erre.inventory.domain.ItemRef;
import ec.com.erre.inventory.domain.LotInfo;
import ec.com.erre.inventory.domain.Movement;
import ec.com.erre.inventory.domain.Movement.DocumentRef;
import ec.com.erre.inventory.domain.Movement.DocumentType;
import ec.com.erre.inventory.domain.MovementType;
import ec.com.erre.inventory.domain.Purchase;
import ec.com.erre.inventory.domain.PurchaseLine;
import ec.com.erre.inventory.domain.PurchaseNotFoundException;
import ec.com.erre.inventory.domain.PurchaseStatus;
import ec.com.erre.inventory.domain.Quantity;
import ec.com.erre.inventory.domain.Stock;
import ec.com.erre.inventory.domain.Supplier;
import ec.com.erre.inventory.domain.port.ItemRepository;
import ec.com.erre.inventory.domain.port.MovementRepository;
import ec.com.erre.inventory.domain.port.PurchaseRepository;
import ec.com.erre.inventory.domain.port.PurchaseSearch;
import ec.com.erre.inventory.domain.port.ResultPage;
import ec.com.erre.inventory.domain.port.StockRepository;
import ec.com.erre.inventory.domain.port.SupplierRepository;
import ec.com.erre.inventory.domain.port.UnitRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of purchases. A draft does not touch the stock; confirming puts it in at the cost of
 * each line and updates the averages; voiding a confirmed purchase takes that stock back out.
 * Permissions are checked by the REST adapter.
 */
@Service
@Transactional(readOnly = true)
public class PurchaseService {

    static final String SUPPLIER = "supplierId";

    private final PurchaseRepository purchases;
    private final SupplierRepository suppliers;
    private final ItemRepository items;
    private final UnitRepository units;
    private final StockRepository stocks;
    private final MovementRepository movements;
    private final AuditorAware<String> auditor;
    private final Clock clock;
    private final LotService lots;
    private final InventoryEvents events;

    public PurchaseService(
            PurchaseRepository purchases,
            SupplierRepository suppliers,
            ItemRepository items,
            UnitRepository units,
            StockRepository stocks,
            MovementRepository movements,
            AuditorAware<String> auditor,
            Clock clock,
            LotService lots,
            InventoryEvents events) {
        this.purchases = purchases;
        this.suppliers = suppliers;
        this.items = items;
        this.units = units;
        this.stocks = stocks;
        this.movements = movements;
        this.auditor = auditor;
        this.clock = clock;
        this.lots = lots;
        this.events = events;
    }

    public ResultPage<Purchase> list(PurchaseSearch search) {
        return purchases.search(search);
    }

    public Purchase get(UUID id) {
        return purchases.findById(id).orElseThrow(() -> new PurchaseNotFoundException(id));
    }

    @Transactional
    public Purchase create(NewPurchase data) {
        return purchases.save(draft(UUID.randomUUID(), data));
    }

    /** Replaces a draft whole; a confirmed or voided purchase cannot change. */
    @Transactional
    public Purchase replace(UUID id, NewPurchase data) {
        var current = get(id);
        return purchases.save(current.replacedBy(draft(id, data)));
    }

    /**
     * Puts the stock of every line in and confirms the draft. The supplier and the items must still
     * be active. The stock rows are locked in the order of the item ids.
     */
    @Transactional
    public Purchase confirm(UUID id) {
        var purchase = get(id);
        var confirmed = purchase.confirm(user(), Instant.now(clock));
        activeSupplier(purchase.supplier().id());
        var bought = new ArrayList<Item>();
        for (int index = 0; index < purchase.lines().size(); index++) {
            var item = activeItem(purchase.lines().get(index).item().id(), index);
            if (item.tracksLots() && purchase.lines().get(index).lot() == null) {
                // It got lots after the draft was saved: the draft has to say the expiry.
                throw new InvalidFieldException(field(index, "expiryDate"), Reason.REQUIRED);
            }
            bought.add(item);
        }
        var document = new DocumentRef(DocumentType.PURCHASE, purchase.id(), purchase.number());
        var stock = locked(purchase);
        var before = Map.copyOf(stock);
        for (int index = 0; index < purchase.lines().size(); index++) {
            var line = purchase.lines().get(index);
            if (bought.get(index).tracksLots()) {
                lots.receive(bought.get(index), line.stockQuantity(), line.lot(), document);
            }
            var current = stock.get(line.item().id());
            var after =
                    current.enter(line.stockQuantity(), line.unitCost(), line.unitCostWithVat())
                            .withLastCosts(line.unitCost(), line.unitCostWithVat());
            stock.put(line.item().id(), after);
            movements.add(
                    Movement.of(
                            line.item(),
                            MovementType.PURCHASE,
                            current,
                            after,
                            line.unitCost(),
                            line.unitCostWithVat(),
                            document,
                            null));
        }
        stock.values().forEach(stocks::save);
        events.costsChanged(before, stock.values());
        return purchases.save(confirmed);
    }

    /**
     * Voids a purchase. A confirmed one takes back the stock it put in, at the cost it entered
     * with; if part of it was used, nothing changes ({@code InsufficientStockException}). The
     * purchase is locked, so a payment cannot pay it while it is voided.
     */
    @Transactional
    public Purchase voidIt(UUID id, String reason) {
        var purchase = purchases.lock(id).orElseThrow(() -> new PurchaseNotFoundException(id));
        var voided =
                purchase.voidIt(user(), Instant.now(clock), reason == null ? null : reason.strip());
        if (purchase.status() == PurchaseStatus.CONFIRMED) {
            var document = new DocumentRef(DocumentType.PURCHASE, purchase.id(), purchase.number());
            var stock = locked(purchase);
            var before = Map.copyOf(stock);
            lots.takeBack(document);
            for (var line : purchase.lines()) {
                var current = stock.get(line.item().id());
                var after =
                        current.takeBack(
                                line.stockQuantity(),
                                line.unitCost(),
                                line.unitCostWithVat(),
                                line.item().name(),
                                line.stockUnit());
                stock.put(line.item().id(), after);
                movements.add(
                        Movement.of(
                                line.item(),
                                MovementType.PURCHASE_VOID,
                                current,
                                after,
                                line.unitCost(),
                                line.unitCostWithVat(),
                                document,
                                voided.voided().reason()));
            }
            stock.values().forEach(stocks::save);
            events.costsChanged(before, stock.values());
        }
        return purchases.save(voided);
    }

    /** The stock of every item of the purchase, locked in the order of the ids. */
    private Map<UUID, Stock> locked(Purchase purchase) {
        var stock = new TreeMap<UUID, Stock>();
        purchase.lines().forEach(line -> stock.put(line.item().id(), null));
        stock.replaceAll((itemId, ignored) -> stocks.lock(itemId));
        return stock;
    }

    private Purchase draft(UUID id, NewPurchase data) {
        var supplier = activeSupplier(data.supplierId());
        var lines = new ArrayList<PurchaseLine>();
        for (int index = 0; index < data.lines().size(); index++) {
            lines.add(line(index, data.lines().get(index)));
        }
        return Purchase.draft(
                id,
                supplier,
                data.date(),
                optional(data.invoiceNumber()),
                optional(data.notes()),
                lines);
    }

    /** A line in the unit of the invoice, with what it adds converted to the stock unit. */
    private PurchaseLine line(int index, NewPurchase.Line data) {
        var item = activeItem(data.itemId(), index);
        if (item.kind() != ItemKind.PURCHASED) {
            throw new InvalidFieldException(field(index, "itemId"), Reason.NOT_APPLICABLE);
        }
        var unit =
                units.findByCode(data.unit())
                        .orElseThrow(() ->
                                new InvalidFieldException(field(index, "unit"), Reason.NOT_FOUND));
        if (unit.dimension() != item.dimension()) {
            throw new InvalidFieldException(field(index, "unit"), Reason.NOT_APPLICABLE);
        }
        var stockUnit = units.findByCode(item.stockUnit()).orElseThrow();
        var bonus = data.bonusQuantity() == null ? BigDecimal.ZERO : data.bonusQuantity();
        var received = new Quantity(data.quantity().add(bonus), unit).convertTo(stockUnit).value();
        if (received.signum() == 0) {
            throw new InvalidFieldException(field(index, "quantity"), Reason.NOT_APPLICABLE);
        }
        return new PurchaseLine(
                index + 1,
                ItemRef.of(item),
                unit.code(),
                data.quantity(),
                bonus,
                data.unitPrice(),
                data.vatRate(),
                item.stockUnit(),
                received,
                lot(index, item, data));
    }

    /** The lot of a line: required (its expiry) for an item with lots, and only for it. */
    private static LotInfo lot(int index, Item item, NewPurchase.Line data) {
        var code = optional(data.lotCode());
        if (!item.tracksLots()) {
            if (data.expiryDate() != null) {
                throw new InvalidFieldException(field(index, "expiryDate"), Reason.NOT_APPLICABLE);
            }
            if (code != null) {
                throw new InvalidFieldException(field(index, "lotCode"), Reason.NOT_APPLICABLE);
            }
            return null;
        }
        if (data.expiryDate() == null) {
            throw new InvalidFieldException(field(index, "expiryDate"), Reason.REQUIRED);
        }
        return new LotInfo(code, data.expiryDate());
    }

    private Supplier activeSupplier(UUID id) {
        var supplier =
                suppliers
                        .findById(id)
                        .orElseThrow(() -> new InvalidFieldException(SUPPLIER, Reason.NOT_FOUND));
        if (!supplier.active()) {
            throw new InvalidFieldException(SUPPLIER, Reason.INACTIVE);
        }
        return supplier;
    }

    private Item activeItem(UUID id, int index) {
        var item =
                items.findById(id)
                        .orElseThrow(() ->
                                new InvalidFieldException(
                                        field(index, "itemId"), Reason.NOT_FOUND));
        if (!item.active()) {
            throw new InvalidFieldException(field(index, "itemId"), Reason.INACTIVE);
        }
        return item;
    }

    /** The name of a field of a line, as the API reports it: {@code items[0].unit}. */
    static String field(int index, String name) {
        return "items[" + index + "]." + name;
    }

    private String user() {
        return auditor.getCurrentAuditor().orElse("system");
    }

    private static String optional(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
