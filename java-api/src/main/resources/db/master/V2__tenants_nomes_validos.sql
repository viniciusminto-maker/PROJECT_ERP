-- Revisão Q2 (04/11/2026): o identificador, o banco e o schema de cada base entram em comandos dos scripts de servidor
-- (psql como superusuário). O Java já valida; agora o banco também recusa nome fora do padrão (NOT VALID: vale para o que
-- for gravado daqui em diante sem reprovar linha antiga; os scripts também conferem antes de usar).
DO $q2$
BEGIN
    IF to_regclass('tenants_api') IS NOT NULL AND NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_tenants_nomes_api') THEN
        ALTER TABLE tenants_api ADD CONSTRAINT ck_tenants_nomes_api CHECK (
            ds_tenant ~ '^[a-z][a-z0-9_]{2,29}$'
            AND ds_schema ~ '^[a-z][a-z0-9_]{2,62}$'
            AND ds_database ~ '^[A-Za-z0-9_-]{1,63}$') NOT VALID;
    END IF;
END $q2$;
