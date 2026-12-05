-- Lots and expiry dates, only for the items marked with lots. Exits take the lot that expires
-- first (FEFO); the stock without lot leaves after the lots, so the lots never add up to more
-- than the stock of the item.

ALTER TABLE item ADD COLUMN tracks_lots BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE purchase_line ADD COLUMN lot_code    VARCHAR(40);
ALTER TABLE purchase_line ADD COLUMN expiry_date DATE;

CREATE TABLE stock_lot (
    id          UUID           PRIMARY KEY,
    item_id     UUID           NOT NULL REFERENCES item (id),
    code        VARCHAR(40),
    expiry_date DATE           NOT NULL,
    received_on DATE           NOT NULL,
    received    NUMERIC(15, 3) NOT NULL CHECK (received > 0),
    quantity    NUMERIC(15, 3) NOT NULL CHECK (quantity >= 0 AND quantity <= received),
    source_type VARCHAR(10)    NOT NULL CHECK (source_type IN ('PURCHASE', 'PRODUCTION')),
    source_id   UUID           NOT NULL,
    source_number BIGINT       NOT NULL,
    created_at  TIMESTAMPTZ    NOT NULL
);
-- The lots with something left, by expiry: FEFO exits and the expiry alerts.
CREATE INDEX stock_lot_available_idx ON stock_lot (item_id, expiry_date) WHERE quantity > 0;
CREATE INDEX stock_lot_expiry_idx ON stock_lot (expiry_date) WHERE quantity > 0;
CREATE INDEX stock_lot_source_idx ON stock_lot (source_type, source_id);
