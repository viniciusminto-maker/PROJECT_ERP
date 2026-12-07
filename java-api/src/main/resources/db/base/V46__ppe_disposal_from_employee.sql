-- EPI (ml-7): a disposal (DESCARTE) of an item that was WITH the employee (worn out or damaged and discarded by the
-- employee): the warehouse stock does not change, the item only leaves the employee's possession. Additive and
-- idempotent; every existing movement stays false (a disposal from the warehouse stock, as before).
ALTER TABLE epi_mov_api ADD COLUMN IF NOT EXISTS do_colaborador boolean NOT NULL DEFAULT false;
