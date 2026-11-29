-- Suppliers: who the business buys from. Not tied to items (that comes from the purchases).
-- The identification (type and number together) is required and unique. Only its format is
-- checked, not the check digit. Nothing is deleted: rows are inactivated.

CREATE TABLE supplier (
    id                    UUID         PRIMARY KEY,
    identification_type   VARCHAR(10)  NOT NULL CHECK (identification_type IN ('RUC', 'CEDULA', 'PASSPORT')),
    identification_number VARCHAR(20)  NOT NULL,
    legal_name            VARCHAR(120) NOT NULL,
    trade_name            VARCHAR(120),
    contact_name          VARCHAR(80),
    phone                 VARCHAR(20),
    email                 VARCHAR(120),
    address               VARCHAR(200),
    credit_days           INTEGER      NOT NULL DEFAULT 0 CHECK (credit_days BETWEEN 0 AND 365),
    notes                 VARCHAR(500),
    active                BOOLEAN      NOT NULL DEFAULT TRUE,
    created_by            VARCHAR(100) NOT NULL,
    created_at            TIMESTAMPTZ  NOT NULL,
    updated_by            VARCHAR(100),
    updated_at            TIMESTAMPTZ,
    CONSTRAINT supplier_identification_format CHECK (
        (identification_type = 'RUC' AND identification_number ~ '^[0-9]{13}$')
        OR (identification_type = 'CEDULA' AND identification_number ~ '^[0-9]{10}$')
        OR (identification_type = 'PASSPORT' AND identification_number ~ '^[A-Z0-9]{1,20}$')
    )
);
CREATE UNIQUE INDEX supplier_identification_uk ON supplier (identification_type, identification_number);
