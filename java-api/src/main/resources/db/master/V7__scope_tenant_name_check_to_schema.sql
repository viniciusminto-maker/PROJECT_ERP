-- Review of PE-18: V2, V4 and V6 look for ck_tenants_nomes_api in the WHOLE database (pg_constraint by name only), so a
-- master next to another one that already has the constraint (a test schema, for example) skipped it. This one looks only
-- at THIS master's tenants_api (Flyway runs with the master schema in the search_path; V4 guarantees the table).
-- The constraint name stays the same as in V2/V4 (it goes to db/rename/master when the rename is turned on).
DO $v7$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conrelid = 'tenants_api'::regclass AND conname = 'ck_tenants_nomes_api') THEN
        ALTER TABLE tenants_api ADD CONSTRAINT ck_tenants_nomes_api CHECK (
            ds_tenant ~ '^[a-z][a-z0-9_]{2,29}$'
            AND ds_schema ~ '^[a-z][a-z0-9_]{2,62}$'
            AND ds_database ~ '^[A-Za-z0-9_-]{1,63}$') NOT VALID;
    END IF;
END $v7$;
