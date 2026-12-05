package ec.com.erre.inventory.domain;

import java.time.LocalDate;

/** A purchase cannot be voided: part of a lot it brought already left. */
public class LotAlreadyUsedException extends RuntimeException {

    private final String itemName;
    private final LocalDate expiryDate;

    public LotAlreadyUsedException(String itemName, LocalDate expiryDate) {
        super("The lot of " + itemName + " expiring " + expiryDate + " was already used");
        this.itemName = itemName;
        this.expiryDate = expiryDate;
    }

    public String itemName() {
        return itemName;
    }

    public LocalDate expiryDate() {
        return expiryDate;
    }
}
