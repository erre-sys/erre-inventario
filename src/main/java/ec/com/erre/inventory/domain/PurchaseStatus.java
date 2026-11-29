package ec.com.erre.inventory.domain;

/** DRAFT can change; CONFIRMED moved the stock; VOIDED stays only as history. */
public enum PurchaseStatus {
    DRAFT,
    CONFIRMED,
    VOIDED
}
