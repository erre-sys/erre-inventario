-- Stock, kardex and purchases. Quantities in the stock unit of the item, NUMERIC(15, 3).
-- Costs per stock unit with 6 decimals, NUMERIC(18, 6); amounts of documents in cents.

-- One row per item: its stock and its weighted average costs, without and with VAT.
CREATE TABLE item_stock (
    item_id               UUID           PRIMARY KEY REFERENCES item (id),
    quantity              NUMERIC(15, 3) NOT NULL DEFAULT 0 CHECK (quantity >= 0),
    average_cost          NUMERIC(18, 6) NOT NULL DEFAULT 0 CHECK (average_cost >= 0),
    average_cost_with_vat NUMERIC(18, 6) NOT NULL DEFAULT 0 CHECK (average_cost_with_vat >= 0),
    last_cost             NUMERIC(18, 6),
    last_cost_with_vat    NUMERIC(18, 6)
);
INSERT INTO item_stock (item_id) SELECT id FROM item;

CREATE SEQUENCE purchase_number_seq;

CREATE TABLE purchase (
    id             UUID          PRIMARY KEY,
    number         BIGINT        NOT NULL UNIQUE,
    supplier_id    UUID          NOT NULL REFERENCES supplier (id),
    purchase_date  DATE          NOT NULL,
    due_date       DATE          NOT NULL CHECK (due_date >= purchase_date),
    invoice_number VARCHAR(40),
    status         VARCHAR(10)   NOT NULL CHECK (status IN ('DRAFT', 'CONFIRMED', 'VOIDED')),
    notes          VARCHAR(500),
    confirmed_by   VARCHAR(100),
    confirmed_at   TIMESTAMPTZ,
    voided_by      VARCHAR(100),
    voided_at      TIMESTAMPTZ,
    void_reason    VARCHAR(200),
    created_by     VARCHAR(100)  NOT NULL,
    created_at     TIMESTAMPTZ   NOT NULL,
    updated_by     VARCHAR(100),
    updated_at     TIMESTAMPTZ
);
CREATE INDEX purchase_date_idx ON purchase (purchase_date DESC, number DESC);
CREATE INDEX purchase_supplier_idx ON purchase (supplier_id);

-- The unit of the invoice can be any unit of the dimension of the item; stock_quantity is
-- everything received (bonus included) in the stock unit.
CREATE TABLE purchase_line (
    purchase_id    UUID           NOT NULL REFERENCES purchase (id) ON DELETE CASCADE,
    line           INTEGER        NOT NULL CHECK (line >= 1),
    item_id        UUID           NOT NULL REFERENCES item (id),
    unit           VARCHAR(20)    NOT NULL REFERENCES unit (code),
    quantity       NUMERIC(15, 3) NOT NULL CHECK (quantity > 0),
    bonus_quantity NUMERIC(15, 3) NOT NULL DEFAULT 0 CHECK (bonus_quantity >= 0),
    unit_price     NUMERIC(14, 4) NOT NULL CHECK (unit_price >= 0),
    vat_rate       NUMERIC(4, 2)  NOT NULL CHECK (vat_rate >= 0 AND vat_rate < 100),
    stock_quantity NUMERIC(15, 3) NOT NULL CHECK (stock_quantity > 0),
    PRIMARY KEY (purchase_id, line)
);
CREATE INDEX purchase_line_item_idx ON purchase_line (item_id);

-- The kardex: only added. seq orders the movements that happen in the same instant.
CREATE TABLE stock_movement (
    id                    UUID           PRIMARY KEY,
    seq                   BIGSERIAL      NOT NULL UNIQUE,
    item_id               UUID           NOT NULL REFERENCES item (id),
    type                  VARCHAR(20)    NOT NULL CHECK (type IN ('PURCHASE', 'PURCHASE_VOID', 'CONSUMPTION', 'WASTE', 'ADJUSTMENT', 'PRODUCTION_INPUT', 'PRODUCTION_OUTPUT')),
    direction             VARCHAR(3)     NOT NULL CHECK (direction IN ('IN', 'OUT')),
    quantity              NUMERIC(15, 3) NOT NULL CHECK (quantity > 0),
    unit_cost             NUMERIC(18, 6) NOT NULL,
    unit_cost_with_vat    NUMERIC(18, 6) NOT NULL,
    balance               NUMERIC(15, 3) NOT NULL CHECK (balance >= 0),
    average_cost          NUMERIC(18, 6) NOT NULL,
    average_cost_with_vat NUMERIC(18, 6) NOT NULL,
    document_type         VARCHAR(10)    CHECK (document_type IN ('PURCHASE', 'PRODUCTION')),
    document_id           UUID,
    document_number       BIGINT,
    note                  VARCHAR(200),
    created_by            VARCHAR(100)   NOT NULL,
    created_at            TIMESTAMPTZ    NOT NULL
);
CREATE INDEX stock_movement_item_idx ON stock_movement (item_id, created_at DESC, seq DESC);
