package ec.com.erre.inventory.application;

import ec.com.erre.inventory.application.InvalidFieldException.Reason;
import ec.com.erre.inventory.application.InventoryEvents.ProductionApplied;
import ec.com.erre.inventory.application.InventoryEvents.ProductionRejected;
import ec.com.erre.inventory.domain.port.EventHandler;
import ec.com.erre.inventory.domain.port.ReceivedEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * A batch registered in erre-recetas ({@value #TYPE}): inventory produces it and answers {@value
 * InventoryEvents#PRODUCTION_APPLIED}, or rejects it and answers {@value
 * InventoryEvents#PRODUCTION_REJECTED} with the reason (ADR 0031, section 9). The answer goes in
 * the same transaction as the production, so there is never one without the other.
 */
@Component
public class RecipeProductionHandler
        implements EventHandler<RecipeProductionHandler.ProductionRegistered> {

    public static final String TYPE = "recipes.production.registered";
    static final String INSUFFICIENT_STOCK = "INSUFFICIENT_STOCK";
    static final String INVALID_BATCH = "INVALID_BATCH";

    /**
     * Data of {@value #TYPE}, version 1 (contract of erre-recetas). Quantities as text, each in a
     * unit of the dimension of its item; the expiry as {@code yyyy-MM-dd}.
     */
    public record ProductionRegistered(
            UUID batchId,
            UUID itemId,
            String quantity,
            String unit,
            String note,
            String lotCode,
            String expiryDate,
            List<Used> consumptions) {

        public record Used(UUID itemId, String quantity, String unit) {}
    }

    private final MovementService movements;
    private final InventoryEvents events;

    public RecipeProductionHandler(MovementService movements, InventoryEvents events) {
        this.movements = movements;
        this.events = events;
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public Class<ProductionRegistered> dataType() {
        return ProductionRegistered.class;
    }

    @Override
    public void handle(ReceivedEvent<ProductionRegistered> event) {
        var batch = event.data();
        if (batch.batchId() == null) {
            // Without its id there is nobody to answer: it goes to the queue of failed ones
            throw new IllegalArgumentException("A batch without its id");
        }
        NewProduction production;
        try {
            production = read(batch);
        } catch (InvalidFieldException invalid) {
            rejectInvalid(batch.batchId(), invalid.field(), invalid.reason());
            return;
        }
        switch (movements.produceRecipeBatch(batch.batchId(), production)) {
            case RecipeBatchResult.Produced produced ->
                    events.productionApplied(
                            new ProductionApplied(
                                    batch.batchId(),
                                    produced.production().id(),
                                    produced.production().number(),
                                    InventoryEvents.text(produced.production().quantity()),
                                    produced.production().stockUnit(),
                                    InventoryEvents.text(produced.production().unitCost()),
                                    InventoryEvents.text(produced.production().unitCostWithVat())));
            case RecipeBatchResult.NotEnoughStock notEnough -> {
                var shortage = notEnough.shortage();
                events.productionRejected(
                        new ProductionRejected(
                                batch.batchId(),
                                INSUFFICIENT_STOCK,
                                "No alcanza "
                                        + shortage.itemName()
                                        + ": hay "
                                        + shortage.available().stripTrailingZeros().toPlainString()
                                        + " "
                                        + shortage.unit()
                                        + " y la tanda necesita "
                                        + shortage.requested().stripTrailingZeros().toPlainString()
                                        + " "
                                        + shortage.unit()
                                        + ".",
                                null,
                                null,
                                InventoryEvents.text(shortage.available()),
                                InventoryEvents.text(shortage.requested()),
                                shortage.unit()));
            }
            case RecipeBatchResult.Invalid invalid ->
                    rejectInvalid(batch.batchId(), invalid.field(), invalid.reason());
        }
    }

    /**
     * The batch as a production of inventory; a quantity or date that cannot be read is invalid.
     */
    private static NewProduction read(ProductionRegistered batch) {
        var used = new ArrayList<NewProduction.Used>();
        var lines =
                batch.consumptions() == null
                        ? List.<ProductionRegistered.Used>of()
                        : batch.consumptions();
        for (int index = 0; index < lines.size(); index++) {
            var line = lines.get(index);
            used.add(
                    new NewProduction.Used(
                            required(
                                    line.itemId(),
                                    MovementService.field(index, MovementService.ITEM)),
                            number(
                                    line.quantity(),
                                    MovementService.field(index, MovementService.QUANTITY)),
                            line.unit()));
        }
        if (used.isEmpty()) {
            throw new InvalidFieldException("consumptions", Reason.REQUIRED);
        }
        return new NewProduction(
                required(batch.itemId(), MovementService.ITEM),
                number(batch.quantity(), MovementService.QUANTITY),
                batch.unit(),
                batch.note(),
                used,
                batch.lotCode(),
                date(batch.expiryDate()));
    }

    private void rejectInvalid(UUID batchId, String field, Reason reason) {
        events.productionRejected(
                new ProductionRejected(
                        batchId,
                        INVALID_BATCH,
                        "La tanda tiene un dato que inventario no puede usar: "
                                + field
                                + " "
                                + spanish(reason)
                                + ".",
                        null,
                        field,
                        null,
                        null,
                        null));
    }

    private static String spanish(Reason reason) {
        return switch (reason) {
            case NOT_FOUND -> "no existe en inventario";
            case INACTIVE -> "está inactivo";
            case REQUIRED -> "es obligatorio";
            case INVALID_FORMAT -> "no tiene un formato válido";
            default -> "no corresponde";
        };
    }

    private static UUID required(UUID id, String field) {
        if (id == null) {
            throw new InvalidFieldException(field, Reason.REQUIRED);
        }
        return id;
    }

    private static BigDecimal number(String text, String field) {
        if (text == null) {
            throw new InvalidFieldException(field, Reason.REQUIRED);
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException wrong) {
            throw new InvalidFieldException(field, Reason.INVALID_FORMAT);
        }
    }

    private static LocalDate date(String text) {
        if (text == null) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException wrong) {
            throw new InvalidFieldException(MovementService.EXPIRY, Reason.INVALID_FORMAT);
        }
    }
}
