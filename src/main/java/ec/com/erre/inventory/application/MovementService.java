package ec.com.erre.inventory.application;

import ec.com.erre.inventory.application.InvalidFieldException.Reason;
import ec.com.erre.inventory.domain.InsufficientStockException;
import ec.com.erre.inventory.domain.Item;
import ec.com.erre.inventory.domain.ItemKind;
import ec.com.erre.inventory.domain.ItemRef;
import ec.com.erre.inventory.domain.LotInfo;
import ec.com.erre.inventory.domain.Movement;
import ec.com.erre.inventory.domain.Movement.DocumentRef;
import ec.com.erre.inventory.domain.Movement.DocumentType;
import ec.com.erre.inventory.domain.MovementType;
import ec.com.erre.inventory.domain.Production;
import ec.com.erre.inventory.domain.Production.Consumption;
import ec.com.erre.inventory.domain.ProductionNotFoundException;
import ec.com.erre.inventory.domain.Quantity;
import ec.com.erre.inventory.domain.Stock;
import ec.com.erre.inventory.domain.Unit;
import ec.com.erre.inventory.domain.port.ItemRepository;
import ec.com.erre.inventory.domain.port.MovementRepository;
import ec.com.erre.inventory.domain.port.ProductionRepository;
import ec.com.erre.inventory.domain.port.ResultPage;
import ec.com.erre.inventory.domain.port.StockRepository;
import ec.com.erre.inventory.domain.port.UnitRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Exits, adjustments and productions: the movements of the stock that are not purchases. Exits use
 * the average cost and never leave the stock below zero. Permissions are checked by the REST
 * adapter.
 */
@Service
@Transactional(readOnly = true)
public class MovementService {

    /** Why stock leaves by hand. */
    public enum OutputReason {
        CONSUMPTION,
        /** An unexpected loss (a broken egg, something expired): it needs a note. */
        WASTE
    }

    static final String ITEM = "itemId";
    static final String UNIT = "unit";
    static final String QUANTITY = "quantity";
    static final String NOTE = "note";
    static final String COUNTED = "countedQuantity";
    static final String EXPIRY = "expiryDate";
    static final String LOT_CODE = "lotCode";

    private final ItemRepository items;
    private final UnitRepository units;
    private final StockRepository stocks;
    private final MovementRepository movements;
    private final ProductionRepository productions;
    private final LotService lots;
    private final InventoryEvents events;

    public MovementService(
            ItemRepository items,
            UnitRepository units,
            StockRepository stocks,
            MovementRepository movements,
            ProductionRepository productions,
            LotService lots,
            InventoryEvents events) {
        this.items = items;
        this.units = units;
        this.stocks = stocks;
        this.movements = movements;
        this.productions = productions;
        this.lots = lots;
        this.events = events;
    }

    /** Takes stock out at the average cost. */
    @Transactional
    public Movement output(
            UUID itemId, OutputReason reason, BigDecimal quantity, String unit, String note) {
        var item = existing(itemId, ITEM);
        var text = optional(note);
        if (reason == OutputReason.WASTE && text == null) {
            throw new InvalidFieldException(NOTE, Reason.REQUIRED);
        }
        var amount = inStockUnit(item, quantity, unit, UNIT, QUANTITY);
        var before = stocks.lock(itemId);
        var after = before.exit(amount, item.name(), item.stockUnit());
        stocks.save(after);
        lots.release(item, amount);
        return movements.add(
                Movement.of(
                        ItemRef.of(item),
                        MovementType.valueOf(reason.name()),
                        before,
                        after,
                        before.averageCost(),
                        before.averageCostWithVat(),
                        null,
                        text));
    }

    /** Sets the stock to a physical count: the difference enters or leaves at the average cost. */
    @Transactional
    public Movement adjust(UUID itemId, BigDecimal counted, String unit, String note) {
        var item = existing(itemId, ITEM);
        var text = optional(note);
        if (text == null) {
            throw new InvalidFieldException(NOTE, Reason.REQUIRED);
        }
        var stockUnit = units.findByCode(item.stockUnit()).orElseThrow();
        var countUnit = unitOf(item, unit, UNIT);
        var count = new Quantity(counted, countUnit).convertTo(stockUnit).value();
        var before = stocks.lock(itemId);
        var difference = count.subtract(before.quantity());
        if (difference.signum() == 0) {
            throw new InvalidFieldException(COUNTED, Reason.SAME_AS_STOCK);
        }
        var after =
                difference.signum() > 0
                        ? before.enter(
                                difference, before.averageCost(), before.averageCostWithVat())
                        : before.exit(difference.negate(), item.name(), item.stockUnit());
        stocks.save(after);
        events.costChanged(before, after);
        if (difference.signum() < 0) {
            lots.release(item, difference.negate());
        }
        return movements.add(
                Movement.of(
                        ItemRef.of(item),
                        MovementType.ADJUSTMENT,
                        before,
                        after,
                        before.averageCost(),
                        before.averageCostWithVat(),
                        null,
                        text));
    }

    public ResultPage<Production> productions(UUID itemId, int page, int size) {
        return productions.search(itemId, page, size);
    }

    public Production production(UUID id) {
        return productions.findById(id).orElseThrow(() -> new ProductionNotFoundException(id));
    }

    /**
     * Registers a batch: every consumption leaves at its average cost and the PREPARED item enters
     * with their sum. The stock rows are locked in the order of the item ids.
     *
     * @throws InvalidFieldException if the batch is not valid
     * @throws InsufficientStockException if a consumption needs more than there is
     */
    @Transactional
    public Production produce(NewProduction data) {
        return register(prepare(data));
    }

    /**
     * A batch that erre-recetas registered (ADR 0031, section 9): it is produced, or rejected with
     * its reason, and nothing of it is applied. The same batch is produced only once: if it arrives
     * again, the production it already became is returned.
     *
     * <p>A rejected batch is an answer, not a failure: it does not throw, so the transaction of the
     * event commits and the answer is sent.
     */
    @Transactional
    public RecipeBatchResult produceRecipeBatch(UUID batchId, NewProduction data) {
        var existing = productions.findByRecipeBatch(batchId);
        if (existing.isPresent()) {
            return new RecipeBatchResult.Produced(existing.get());
        }
        Prepared prepared;
        try {
            prepared = prepare(data);
        } catch (InvalidFieldException invalid) {
            return new RecipeBatchResult.Invalid(invalid.field(), invalid.reason());
        } catch (InsufficientStockException insufficient) {
            return new RecipeBatchResult.NotEnoughStock(insufficient);
        }
        var production = register(prepared);
        productions.linkToRecipeBatch(production.id(), batchId);
        return new RecipeBatchResult.Produced(production);
    }

    /**
     * Checks the batch and works out every movement, writing nothing: what it throws leaves the
     * database as it was. The stock rows stay locked until the transaction ends.
     */
    private Prepared prepare(NewProduction data) {
        var produced = existing(data.itemId(), ITEM);
        if (!produced.active()) {
            throw new InvalidFieldException(ITEM, Reason.INACTIVE);
        }
        if (produced.kind() != ItemKind.PREPARED) {
            throw new InvalidFieldException(ITEM, Reason.NOT_APPLICABLE);
        }
        var amount = inStockUnit(produced, data.quantity(), data.unit(), UNIT, QUANTITY);
        var lot = lot(produced, data);
        var used = new ArrayList<Used>();
        for (int index = 0; index < data.consumptions().size(); index++) {
            var line = data.consumptions().get(index);
            var item = existing(line.itemId(), field(index, ITEM));
            if (item.id().equals(produced.id())) {
                throw new InvalidFieldException(field(index, ITEM), Reason.NOT_APPLICABLE);
            }
            used.add(
                    new Used(
                            item,
                            inStockUnit(
                                    item,
                                    line.quantity(),
                                    line.unit(),
                                    field(index, UNIT),
                                    field(index, QUANTITY))));
        }
        var locked = new TreeMap<UUID, Stock>();
        locked.put(produced.id(), null);
        used.forEach(line -> locked.put(line.item().id(), null));
        locked.replaceAll((itemId, ignored) -> stocks.lock(itemId));

        var stock = new TreeMap<>(locked);
        var exits = new ArrayList<StockChange>();
        for (var line : used) {
            var before = stock.get(line.item().id());
            var after = before.exit(line.amount(), line.item().name(), line.item().stockUnit());
            stock.put(line.item().id(), after);
            exits.add(new StockChange(before, after));
        }
        return new Prepared(
                produced,
                amount,
                lot,
                optional(data.note()),
                used,
                exits,
                Map.copyOf(locked),
                stock);
    }

    /** Writes a prepared batch: lots, the production, its movements and the stock. */
    private Production register(Prepared batch) {
        var consumptions = new ArrayList<Consumption>();
        for (int index = 0; index < batch.used().size(); index++) {
            var line = batch.used().get(index);
            var before = batch.exits().get(index).before();
            lots.release(line.item(), line.amount());
            consumptions.add(
                    new Consumption(
                            ItemRef.of(line.item()),
                            line.amount(),
                            line.item().stockUnit(),
                            before.averageCost(),
                            before.averageCostWithVat()));
        }
        var produced = batch.produced();
        var production =
                productions.add(
                        new Production(
                                UUID.randomUUID(),
                                0,
                                ItemRef.of(produced),
                                batch.amount(),
                                produced.stockUnit(),
                                batch.note(),
                                consumptions,
                                produced.portionSize(),
                                null));
        var document =
                new DocumentRef(DocumentType.PRODUCTION, production.id(), production.number());
        for (int index = 0; index < consumptions.size(); index++) {
            var consumption = consumptions.get(index);
            movements.add(
                    Movement.of(
                            consumption.item(),
                            MovementType.PRODUCTION_INPUT,
                            batch.exits().get(index).before(),
                            batch.exits().get(index).after(),
                            consumption.unitCost(),
                            consumption.unitCostWithVat(),
                            document,
                            null));
        }
        var stock = batch.stock();
        var before = stock.get(produced.id());
        var after =
                before.enter(batch.amount(), production.unitCost(), production.unitCostWithVat());
        stock.put(produced.id(), after);
        if (batch.lot() != null) {
            lots.receive(produced, batch.amount(), batch.lot(), document);
        }
        movements.add(
                Movement.of(
                        production.item(),
                        MovementType.PRODUCTION_OUTPUT,
                        before,
                        after,
                        production.unitCost(),
                        production.unitCostWithVat(),
                        document,
                        production.note()));
        stock.values().forEach(stocks::save);
        events.costsChanged(batch.locked(), stock.values());
        return production;
    }

    /**
     * A batch checked and worked out, not written yet.
     *
     * @param locked the stock of every item as it was locked, before the batch
     * @param stock the stock after the consumptions; the produced item is added by {@link
     *     #register}
     */
    private record Prepared(
            Item produced,
            BigDecimal amount,
            LotInfo lot,
            String note,
            List<Used> used,
            List<StockChange> exits,
            Map<UUID, Stock> locked,
            TreeMap<UUID, Stock> stock) {}

    /** The lot of the batch: required (its expiry) for an item with lots, and only for it. */
    private static LotInfo lot(Item produced, NewProduction data) {
        var code = optional(data.lotCode());
        if (!produced.tracksLots()) {
            if (data.expiryDate() != null) {
                throw new InvalidFieldException(EXPIRY, Reason.NOT_APPLICABLE);
            }
            if (code != null) {
                throw new InvalidFieldException(LOT_CODE, Reason.NOT_APPLICABLE);
            }
            return null;
        }
        if (data.expiryDate() == null) {
            throw new InvalidFieldException(EXPIRY, Reason.REQUIRED);
        }
        return new LotInfo(code, data.expiryDate());
    }

    /** The stock of an item before and after a movement. */
    private record StockChange(Stock before, Stock after) {}

    /** A line of a batch, already in the stock unit of its item. */
    private record Used(Item item, BigDecimal amount) {}

    private Item existing(UUID id, String field) {
        return items.findById(id)
                .orElseThrow(() -> new InvalidFieldException(field, Reason.NOT_FOUND));
    }

    private Unit unitOf(Item item, String code, String field) {
        var unit =
                units.findByCode(code)
                        .orElseThrow(() -> new InvalidFieldException(field, Reason.NOT_FOUND));
        if (unit.dimension() != item.dimension()) {
            throw new InvalidFieldException(field, Reason.NOT_APPLICABLE);
        }
        return unit;
    }

    /** The quantity in the stock unit of the item; it must not round to zero. */
    private BigDecimal inStockUnit(
            Item item, BigDecimal quantity, String code, String unitField, String quantityField) {
        var unit = unitOf(item, code, unitField);
        var stockUnit = units.findByCode(item.stockUnit()).orElseThrow();
        var amount = new Quantity(quantity, unit).convertTo(stockUnit).value();
        if (amount.signum() <= 0) {
            throw new InvalidFieldException(quantityField, Reason.NOT_APPLICABLE);
        }
        return amount;
    }

    /**
     * The name of a field of a consumption, as the API reports it: {@code consumptions[0].unit}.
     */
    static String field(int index, String name) {
        return "consumptions[" + index + "]." + name;
    }

    private static String optional(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
