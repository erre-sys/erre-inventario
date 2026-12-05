-- Payments to suppliers. A purchase keeps its total and what is paid of it, so lists and the
-- payables can filter by what is still owed without adding the lines every time.

ALTER TABLE purchase ADD COLUMN total NUMERIC(14, 2) NOT NULL DEFAULT 0;
ALTER TABLE purchase ADD COLUMN paid  NUMERIC(14, 2) NOT NULL DEFAULT 0 CHECK (paid >= 0);

-- The total of the existing purchases, with the same rounding as the application: net and VAT
-- of each line in cents, half-up.
UPDATE purchase p SET total = lines.total
FROM (
    SELECT purchase_id,
           SUM(ROUND(quantity * unit_price, 2)
               + ROUND(ROUND(quantity * unit_price, 2) * vat_rate / 100, 2)) AS total
    FROM purchase_line
    GROUP BY purchase_id
) lines
WHERE lines.purchase_id = p.id;

ALTER TABLE purchase ADD CONSTRAINT purchase_paid_within_total CHECK (paid <= total);
CREATE INDEX purchase_payable_idx ON purchase (supplier_id, due_date) WHERE status = 'CONFIRMED' AND paid < total;

CREATE SEQUENCE supplier_payment_number_seq;

CREATE TABLE supplier_payment (
    id           UUID          PRIMARY KEY,
    number       BIGINT        NOT NULL UNIQUE,
    supplier_id  UUID          NOT NULL REFERENCES supplier (id),
    payment_date DATE          NOT NULL,
    method       VARCHAR(10)   NOT NULL CHECK (method IN ('CASH', 'TRANSFER', 'CHECK', 'CARD')),
    reference    VARCHAR(60),
    notes        VARCHAR(500),
    voided_by    VARCHAR(100),
    voided_at    TIMESTAMPTZ,
    void_reason  VARCHAR(200),
    created_by   VARCHAR(100)  NOT NULL,
    created_at   TIMESTAMPTZ   NOT NULL
);
CREATE INDEX supplier_payment_supplier_idx ON supplier_payment (supplier_id, payment_date DESC);

-- What a payment paid of each purchase.
CREATE TABLE supplier_payment_allocation (
    payment_id  UUID          NOT NULL REFERENCES supplier_payment (id),
    line        INTEGER       NOT NULL CHECK (line >= 1),
    purchase_id UUID          NOT NULL REFERENCES purchase (id),
    amount      NUMERIC(14, 2) NOT NULL CHECK (amount > 0),
    PRIMARY KEY (payment_id, line),
    UNIQUE (payment_id, purchase_id)
);
CREATE INDEX supplier_payment_allocation_purchase_idx ON supplier_payment_allocation (purchase_id);
