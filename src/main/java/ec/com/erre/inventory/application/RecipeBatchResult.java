package ec.com.erre.inventory.application;

import ec.com.erre.inventory.application.InvalidFieldException.Reason;
import ec.com.erre.inventory.domain.InsufficientStockException;
import ec.com.erre.inventory.domain.Production;

/** What became of a batch of erre-recetas: produced, or rejected and why. */
public sealed interface RecipeBatchResult {

    /** Produced now, or already before (the same batch arrived again). */
    record Produced(Production production) implements RecipeBatchResult {}

    /** A consumption needs more than there is. */
    record NotEnoughStock(InsufficientStockException shortage) implements RecipeBatchResult {}

    /** A field of the batch is wrong: an item that does not exist, a unit of another dimension. */
    record Invalid(String field, Reason reason) implements RecipeBatchResult {}
}
