-- PE-18: num banco criado do zero a V2 rodou antes de a V4 criar tenants_api, então a regra dos nomes (revisão Q2)
-- ficou de fora. A mesma regra, só quando ainda falta (no banco em uso ela já existe e nada muda).
DO $q2$
BEGIN
    IF to_regclass('tenants_api') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_tenants_nomes_api') THEN
        ALTER TABLE tenants_api ADD CONSTRAINT ck_tenants_nomes_api CHECK (
            ds_tenant ~ '^[a-z][a-z0-9_]{2,29}$'
            AND ds_schema ~ '^[a-z][a-z0-9_]{2,62}$'
            AND ds_database ~ '^[A-Za-z0-9_-]{1,63}$') NOT VALID;
    END IF;
END $q2$;
