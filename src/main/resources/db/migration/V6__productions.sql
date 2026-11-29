-- Productions: batches of PREPARED items. Written once; quantities in the stock unit of each item.
CREATE SEQUENCE production_number_seq;

CREATE TABLE production (
    id         UUID           PRIMARY KEY,
    number     BIGINT         NOT NULL UNIQUE,
    item_id    UUID           NOT NULL REFERENCES item (id),
    quantity   NUMERIC(15, 3) NOT NULL CHECK (quantity > 0),
    note       VARCHAR(200),
    created_by VARCHAR(100)   NOT NULL,
    created_at TIMESTAMPTZ    NOT NULL
);
CREATE INDEX production_item_idx ON production (item_id, created_at DESC);

-- The average costs of each consumed item at the moment of the batch.
CREATE TABLE production_consumption (
    production_id      UUID           NOT NULL REFERENCES production (id),
    line               INTEGER        NOT NULL CHECK (line >= 1),
    item_id            UUID           NOT NULL REFERENCES item (id),
    quantity           NUMERIC(15, 3) NOT NULL CHECK (quantity > 0),
    unit_cost          NUMERIC(18, 6) NOT NULL,
    unit_cost_with_vat NUMERIC(18, 6) NOT NULL,
    PRIMARY KEY (production_id, line)
);
