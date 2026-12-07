-- ml-7 (17/11/2026): todo o DDL que a API rodava no master ao subir ou na primeira requisição (MasterSchemaDAO.
-- ensureApiTables, addDeviceTokenColumn, UsersDAO, OfflineAccessDAO, CaepiDAO e HolidaysCacheDAO) passa a ser esta
-- migração. Idempotente: o master de produção já tem tudo isto. A migração roda ANTES do resto da subida (admin inicial,
-- tokens só pelo hash). As trilhas (ia_auditoria_api, bases_ativacoes_api) são do papel "dono" no servidor: o que só o
-- dono pode fazer fica num bloco que ignora a falta de permissão (era o Sql.runIfOwner).

CREATE TABLE IF NOT EXISTS usuarios_api (
    pk_id_usuario    SERIAL PRIMARY KEY,
    ds_login         VARCHAR(100) NOT NULL UNIQUE,
    ds_senha         VARCHAR(200) NOT NULL,
    ds_tenant        VARCHAR(50) NOT NULL,
    ck_ativo         BOOLEAN NOT NULL DEFAULT TRUE,
    dt_criacao       TIMESTAMP NOT NULL DEFAULT NOW(),
    dt_ultimo_login  TIMESTAMP NULL
);
CREATE TABLE IF NOT EXISTS sessoes_api (
    pk_id_sessao    BIGSERIAL PRIMARY KEY,
    ds_token        VARCHAR(100) NOT NULL UNIQUE,
    ds_refresh      VARCHAR(100) NOT NULL UNIQUE,
    ds_login        VARCHAR(100) NOT NULL,
    ds_tenant       VARCHAR(50) NOT NULL,
    dt_criacao      TIMESTAMP NOT NULL DEFAULT NOW(),
    dt_expira       TIMESTAMP NOT NULL,
    dt_refresh_exp  TIMESTAMP NOT NULL,
    dt_ultimo_uso   TIMESTAMP NULL,
    ck_ativo        BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE INDEX IF NOT EXISTS ix_s_token ON sessoes_api (ds_token);
CREATE INDEX IF NOT EXISTS ix_s_refresh ON sessoes_api (ds_refresh);
CREATE TABLE IF NOT EXISTS dispositivos_api (
    pk_id_dispositivo  SERIAL PRIMARY KEY,
    ds_token           VARCHAR(100) NOT NULL UNIQUE,
    ds_nome            VARCHAR(100) NOT NULL,
    ds_tenant          VARCHAR(50) NOT NULL,
    ds_local           VARCHAR(100) NULL,
    ck_ativo           BOOLEAN NOT NULL DEFAULT TRUE,
    dt_criacao         TIMESTAMP NOT NULL DEFAULT NOW(),
    dt_ultimo_uso      TIMESTAMP NULL
);
CREATE INDEX IF NOT EXISTS ix_d_token ON dispositivos_api (ds_token);
-- revisão A1 (04/11/2026): permissão de gerir usuários (só o administrador concede)
ALTER TABLE usuarios_api ADD COLUMN IF NOT EXISTS ck_gerir_usuarios BOOLEAN NOT NULL DEFAULT FALSE;
-- revisão N6: empresas cujos rostos o aparelho recebe (vazio = todas)
ALTER TABLE dispositivos_api ADD COLUMN IF NOT EXISTS ds_empresas INTEGER[] NULL;
-- segregação: usuário master (todas as bases)
ALTER TABLE usuarios_api ADD COLUMN IF NOT EXISTS ck_master BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE usuarios_api ADD COLUMN IF NOT EXISTS ds_senha_off TEXT NULL;
-- revisão N6 (05/11/2026): verificador sem internet aposentado — apaga os que ficaram guardados
UPDATE usuarios_api SET ds_senha_off = NULL WHERE ds_senha_off IS NOT NULL;
-- segundo fator (security/Mfa): segredo cifrado, o que está sendo cadastrado e o último passo usado
ALTER TABLE usuarios_api ADD COLUMN IF NOT EXISTS ck_mfa BOOLEAN NOT NULL DEFAULT FALSE, ADD COLUMN IF NOT EXISTS ds_mfa_segredo TEXT NULL,
    ADD COLUMN IF NOT EXISTS ds_mfa_pendente TEXT NULL, ADD COLUMN IF NOT EXISTS nr_mfa_passo BIGINT NULL;
-- política de senha (security/PasswordPolicy): data da última troca e as senhas anteriores (só o hash)
ALTER TABLE usuarios_api ADD COLUMN IF NOT EXISTS dt_senha TIMESTAMP NOT NULL DEFAULT NOW();
CREATE TABLE IF NOT EXISTS senhas_hist_api (
    pk_id          BIGSERIAL PRIMARY KEY,
    fk_id_usuario  INTEGER NOT NULL REFERENCES usuarios_api (pk_id_usuario) ON DELETE CASCADE,
    ds_hash        TEXT NOT NULL,
    dt_troca       TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE TABLE IF NOT EXISTS usuarios_empresas_api (
    pk_id          SERIAL PRIMARY KEY,
    fk_id_usuario  INTEGER NOT NULL REFERENCES usuarios_api (pk_id_usuario) ON DELETE CASCADE,
    ds_tenant      VARCHAR(50) NOT NULL,
    fk_empresa     INTEGER NOT NULL,
    UNIQUE (fk_id_usuario, ds_tenant, fk_empresa)
);
CREATE TABLE IF NOT EXISTS tenants_api (
    ds_tenant    VARCHAR(50) PRIMARY KEY,
    ds_label     VARCHAR(100) NOT NULL,
    ds_database  VARCHAR(63) NOT NULL,
    ds_schema    VARCHAR(63) NOT NULL,
    ck_ativo     BOOLEAN NOT NULL DEFAULT TRUE,
    dt_criacao   TIMESTAMP NOT NULL DEFAULT NOW()
);
-- revisão Q2 (V2): num master novo a tabela só passa a existir aqui, então a trava de nomes é conferida de novo
DO $d$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_tenants_nomes_api') THEN
        ALTER TABLE tenants_api ADD CONSTRAINT ck_tenants_nomes_api CHECK (
            ds_tenant ~ '^[a-z][a-z0-9_]{2,29}$'
            AND ds_schema ~ '^[a-z][a-z0-9_]{2,62}$'
            AND ds_database ~ '^[A-Za-z0-9_-]{1,63}$') NOT VALID;
    END IF;
END $d$;
-- cancelamento de cliente (Bases > Cancelar)
CREATE TABLE IF NOT EXISTS bases_cancelamento_api (
    ds_tenant        VARCHAR(50) PRIMARY KEY,
    dt_cancelamento  DATE NOT NULL,
    ds_motivo        TEXT NOT NULL,
    ds_por           TEXT,
    dt_registro      TIMESTAMP NOT NULL DEFAULT NOW(),
    ds_situacao      TEXT NOT NULL DEFAULT 'pendente',
    ds_resultado     TEXT,
    dt_processado    TIMESTAMP,
    ds_reativar      JSONB
);
-- ativação de base cancelada (Bases > Ativar): não aceita alteração
CREATE TABLE IF NOT EXISTS bases_ativacoes_api (
    pk_id              BIGSERIAL PRIMARY KEY,
    ds_tenant          VARCHAR(50) NOT NULL,
    dt_quando          TIMESTAMP NOT NULL DEFAULT NOW(),
    ds_login           TEXT,
    ds_ip              TEXT,
    ds_situacao_antes  TEXT,
    ds_motivo          TEXT NOT NULL,
    ds_documento       TEXT NOT NULL,
    ds_anexo_nome      TEXT,
    ds_anexo_tipo      TEXT,
    bt_anexo           BYTEA
);
-- auditoria da Maya: quem perguntou o quê, o que ela respondeu, que ferramentas usou e que ações propôs
CREATE TABLE IF NOT EXISTS ia_auditoria_api (
    pk_id           BIGSERIAL PRIMARY KEY,
    dt_quando       TIMESTAMP NOT NULL DEFAULT NOW(),
    ds_login        TEXT,
    ds_tenant       TEXT,
    ds_tela         TEXT,
    ds_pergunta     TEXT,
    ds_resposta     TEXT,
    ds_ferramentas  TEXT,
    ds_acoes        JSONB,
    ck_erro         BOOLEAN NOT NULL DEFAULT FALSE
);
DO $d$
BEGIN
    BEGIN
        CREATE INDEX IF NOT EXISTS ix_ia_auditoria_quando ON ia_auditoria_api (dt_quando);
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;
    BEGIN
        CREATE OR REPLACE FUNCTION log_imutavel_api() RETURNS trigger LANGUAGE plpgsql AS $f$
        BEGIN RAISE EXCEPTION 'O log de auditoria (%) não pode ser alterado nem apagado.', TG_TABLE_NAME; END $f$;
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;
    IF NOT EXISTS (SELECT 1 FROM pg_trigger WHERE tgname = 'tg_log_imutavel_api' AND tgrelid = 'ia_auditoria_api'::regclass) THEN
        CREATE TRIGGER tg_log_imutavel_api BEFORE UPDATE OR DELETE ON ia_auditoria_api FOR EACH ROW EXECUTE FUNCTION log_imutavel_api();
        CREATE TRIGGER tg_log_imutavel_trunc_api BEFORE TRUNCATE ON ia_auditoria_api FOR EACH STATEMENT EXECUTE FUNCTION log_imutavel_api();
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_trigger WHERE tgname = 'tg_log_imutavel_api' AND tgrelid = 'bases_ativacoes_api'::regclass) THEN
        CREATE TRIGGER tg_log_imutavel_api BEFORE UPDATE OR DELETE ON bases_ativacoes_api FOR EACH ROW EXECUTE FUNCTION log_imutavel_api();
    END IF;
END $d$;
-- tokens dos aparelhos só pelo hash + o token cifrado para mostrar o QR de novo (MasterBootstrapService.hashTokens)
ALTER TABLE dispositivos_api ADD COLUMN IF NOT EXISTS ds_token_cifrado TEXT NULL;
-- credencial do almoxarifado no app (era UsersDAO.ensureWarehouseCredentialTable)
CREATE TABLE IF NOT EXISTS almox_cred_api (
    pk_id           serial PRIMARY KEY,
    ds_hash         text UNIQUE NOT NULL,
    ds_login        text NOT NULL,
    ds_tenant       text NOT NULL,
    fk_dispositivo  int NOT NULL,
    dt_criado       timestamptz NOT NULL DEFAULT now(),
    dt_expira       timestamptz NOT NULL,
    ck_ativo        boolean NOT NULL DEFAULT true
);
-- liberação do cadastro de rostos (era OfflineAccessDAO.ensureGrantsTable; a coluna do gestor está em V3)
CREATE TABLE IF NOT EXISTS faces_grants_api (
    pk_id        serial PRIMARY KEY,
    ds_hash      char(64) UNIQUE NOT NULL,
    ds_login     text NOT NULL,
    ds_tenant    text NOT NULL,
    ds_empresas  text,
    dt_criado    timestamp DEFAULT now(),
    dt_expira    timestamp NOT NULL,
    ck_ativo     boolean DEFAULT true
);
ALTER TABLE faces_grants_api ADD COLUMN IF NOT EXISTS fk_gestor_pessoa int;
-- base oficial de CA do EPI (era CaepiDAO.ensureCaepi)
CREATE TABLE IF NOT EXISTS epi_caepi_api (
    ca             text PRIMARY KEY,
    validade       date,
    situacao       text,
    cnpj           text,
    fabricante     text,
    natureza       text,
    equipamento    text,
    descricao      text,
    marca          text,
    referencia     text,
    cor            text,
    aprovado_para  text,
    norma          text,
    atualizado_em  timestamptz NOT NULL DEFAULT now()
);
-- cache dos feriados baixados das APIs (era HolidaysCacheDAO.ensureCache)
CREATE TABLE IF NOT EXISTS feriados_api_cache (
    ano         INT NOT NULL,
    uf          CHAR(2) NOT NULL DEFAULT '',
    data        DATE NOT NULL,
    nome        TEXT NOT NULL,
    tipo        TEXT,
    origem      TEXT NOT NULL,
    atualizado  TIMESTAMP NOT NULL DEFAULT NOW(),
    PRIMARY KEY (ano, uf, data, nome)
);
