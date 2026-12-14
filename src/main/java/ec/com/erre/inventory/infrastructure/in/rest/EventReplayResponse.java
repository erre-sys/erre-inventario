package ec.com.erre.inventory.infrastructure.in.rest;

/** How many units, items and costs were published again. */
public record EventReplayResponse(int units, int items, int costs) {}
