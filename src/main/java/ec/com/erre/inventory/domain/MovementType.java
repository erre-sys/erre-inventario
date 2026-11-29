package ec.com.erre.inventory.domain;

/** Why the stock of an item moved, and in which direction. */
public enum MovementType {
    PURCHASE(Direction.IN),
    PURCHASE_VOID(Direction.OUT),
    CONSUMPTION(Direction.OUT),
    WASTE(Direction.OUT),
    /** A physical count: in or out, by the difference. */
    ADJUSTMENT(null),
    PRODUCTION_INPUT(Direction.OUT),
    PRODUCTION_OUTPUT(Direction.IN);

    /** Into or out of the stock. */
    public enum Direction {
        IN,
        OUT
    }

    private final Direction direction;

    MovementType(Direction direction) {
        this.direction = direction;
    }

    /** The fixed direction of the type; null for an adjustment, which can go both ways. */
    public Direction direction() {
        return direction;
    }
}
