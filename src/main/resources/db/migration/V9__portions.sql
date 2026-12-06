-- Portions (pax) of a preparation: what one weighs, in its stock unit. A production keeps the
-- portion weight of its moment, so its portions do not change when the preparation changes.

ALTER TABLE item ADD COLUMN portion_size NUMERIC(15, 3) CHECK (portion_size > 0);
ALTER TABLE item ADD CONSTRAINT item_portion_only_prepared
    CHECK (portion_size IS NULL OR kind = 'PREPARED');

ALTER TABLE production ADD COLUMN portion_size NUMERIC(15, 3) CHECK (portion_size > 0);
