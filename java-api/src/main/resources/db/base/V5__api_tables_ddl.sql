-- ml-7 (17/11/2026): todo o DDL que a API rodava em tempo de execução nas bases de cliente (CREATE TABLE / ALTER TABLE
-- ... IF NOT EXISTS dentro dos DAOs, com um conjunto READY por base) passa a ser esta migração. É idempotente: as bases
-- de produção já têm tudo isto e aqui só é conferido. Nomes ainda os de antes (a troca para inglês é a pasta db/rename,
-- desligada até todos os módulos estarem migrados).
-- Trilhas de auditoria (hs_tb_01981, log_api, afd_repp_api, nr1_ativacoes_api) são do papel "dono" no servidor
-- (deploy/linux/papeis.sql): o que só o dono pode fazer fica dentro de um bloco que ignora a falta de permissão, como o
-- Sql.runIfOwner fazia.

-- ---------------------------------------------------------------- auditoria (era db/Audit.ensure)
DO $d$
BEGIN
    BEGIN
        CREATE OR REPLACE FUNCTION log_imutavel_api() RETURNS trigger LANGUAGE plpgsql AS $f$
        BEGIN RAISE EXCEPTION 'O log de auditoria (%) não pode ser alterado nem apagado.', TG_TABLE_NAME; END $f$;
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;
    IF to_regclass('hs_tb_01981') IS NOT NULL THEN
        BEGIN
            ALTER TABLE hs_tb_01981 ADD COLUMN IF NOT EXISTS ds_login_api VARCHAR(120), ADD COLUMN IF NOT EXISTS ds_ip_api VARCHAR(64);
        EXCEPTION WHEN insufficient_privilege THEN NULL;
        END;
        IF NOT EXISTS (SELECT 1 FROM pg_trigger WHERE tgname = 'tg_log_imutavel_api' AND tgrelid = 'hs_tb_01981'::regclass) THEN
            CREATE TRIGGER tg_log_imutavel_api BEFORE UPDATE OR DELETE ON hs_tb_01981 FOR EACH ROW EXECUTE FUNCTION log_imutavel_api();
        END IF;
        IF NOT EXISTS (SELECT 1 FROM pg_trigger WHERE tgname = 'tg_log_imutavel_trunc_api' AND tgrelid = 'hs_tb_01981'::regclass) THEN
            CREATE TRIGGER tg_log_imutavel_trunc_api BEFORE TRUNCATE ON hs_tb_01981 FOR EACH STATEMENT EXECUTE FUNCTION log_imutavel_api();
        END IF;
    END IF;
    -- NSR nunca repete na mesma série (zeros à esquerda não contam). Base com NSR repetido já gravado: a trava fica de
    -- fora e o /api/health avisa (db/Audit.checkLocks)
    IF to_regclass('hs_tb_01311') IS NOT NULL THEN
        BEGIN
            CREATE UNIQUE INDEX IF NOT EXISTS ux_01311_serie_nsr ON hs_tb_01311 (nm_ser_tb_01311, ltrim(nm_nsr_tb_01311, '0')) WHERE nm_nsr_tb_01311 IS NOT NULL;
        EXCEPTION WHEN unique_violation THEN
            RAISE WARNING 'NSR repetido já gravado nesta base: a trava de NSR único não foi criada';
        END;
    END IF;
END $d$;

-- log de alterações da API (components/http/ApiLog)
CREATE TABLE IF NOT EXISTS log_api (
    pk_id        BIGSERIAL PRIMARY KEY,
    dt_quando    TIMESTAMP NOT NULL DEFAULT localtimestamp,
    ds_login     TEXT,
    ds_ip        TEXT,
    ds_modulo    VARCHAR(40) NOT NULL,
    ds_acao      VARCHAR(40) NOT NULL,
    ds_metodo    VARCHAR(8),
    ds_rota      TEXT,
    ds_tabela    TEXT,
    ds_registro  TEXT,
    fk_pessoa    INTEGER,
    js_mudancas  JSONB,
    js_dados     JSONB
);
DO $d$
BEGIN
    BEGIN
        CREATE INDEX IF NOT EXISTS ix_log_api_quando ON log_api (dt_quando);
        CREATE INDEX IF NOT EXISTS ix_log_api_pessoa ON log_api (fk_pessoa, dt_quando);
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;
    IF NOT EXISTS (SELECT 1 FROM pg_trigger WHERE tgname = 'tg_log_imutavel_api' AND tgrelid = 'log_api'::regclass) THEN
        CREATE TRIGGER tg_log_imutavel_api BEFORE UPDATE OR DELETE ON log_api FOR EACH ROW EXECUTE FUNCTION log_imutavel_api();
        CREATE TRIGGER tg_log_imutavel_trunc_api BEFORE TRUNCATE ON log_api FOR EACH STATEMENT EXECUTE FUNCTION log_imutavel_api();
    END IF;
END $d$;

-- ---------------------------------------------------------------- calendários: base de feriados estaduais/municipais
-- (era CalendarsDAO.createHolidayBase; a carga inicial está em V6)
CREATE TABLE IF NOT EXISTS cad_feriados_base (
    id           serial PRIMARY KEY,
    tipo         char(1) NOT NULL,
    uf           char(2) NOT NULL,
    cidade       varchar(100),
    cidade_norm  varchar(100),
    mes_dia      char(5) NOT NULL,
    descricao    varchar(100) NOT NULL,
    UNIQUE (tipo, uf, cidade_norm, mes_dia)
);

-- ---------------------------------------------------------------- batidas: localização (era ClockingDAO.ensureLocationTable)
CREATE TABLE IF NOT EXISTS loc_batidas_api (
    pk_id        serial PRIMARY KEY,
    ds_serie     text UNIQUE,
    fk_pessoa    int,
    dt_marc      timestamp,
    nm_lat       double precision,
    nm_lng       double precision,
    nm_precisao  real,
    dt_criado    timestamp DEFAULT now()
);
CREATE INDEX IF NOT EXISTS ix_loc_pessoa ON loc_batidas_api (fk_pessoa, dt_marc);

-- ---------------------------------------------------------------- rostos: amostras do cadastro (era FaceDAO.addBaseSamplesColumn)
DO $d$
BEGIN
    IF to_regclass('faces') IS NOT NULL THEN
        ALTER TABLE faces ADD COLUMN IF NOT EXISTS nm_amostras_base integer;
    END IF;
END $d$;

-- ---------------------------------------------------------------- documentos (era DocumentsDAO.createTables)
CREATE TABLE IF NOT EXISTS doc_documentos_api (
    pk_id            serial PRIMARY KEY,
    ds_titulo        text NOT NULL,
    ds_descricao     text,
    ds_tipo          text NOT NULL,
    ds_origem        text NOT NULL DEFAULT 'manual',
    bl_arquivo       bytea,
    ds_nome_arquivo  text,
    ds_html          text,
    nm_pagina        int,
    nm_x             real,
    nm_y             real,
    nm_w             real,
    nm_h             real,
    ds_pos_html      text,
    dt_periodo_ini   date,
    dt_periodo_fim   date,
    fk_empresa       int,
    ds_criado_por    text,
    dt_criado        timestamp DEFAULT now(),
    ck_ativo         boolean DEFAULT true,
    ds_hash          text
);
CREATE TABLE IF NOT EXISTS doc_assinaturas_api (
    pk_id            serial PRIMARY KEY,
    fk_doc           int NOT NULL REFERENCES doc_documentos_api (pk_id),
    fk_pessoa        int NOT NULL,
    ds_html          text,
    ds_status        text NOT NULL DEFAULT 'pendente',
    dt_visto         timestamp,
    dt_assinado      timestamp,
    bl_assinatura    bytea,
    bl_foto          bytea,
    nm_similaridade  real,
    ds_dispositivo   text,
    ds_ip            text,
    ds_geo           text,
    ds_hash          text,
    UNIQUE (fk_doc, fk_pessoa)
);
CREATE INDEX IF NOT EXISTS ix_doc_ass_pessoa ON doc_assinaturas_api (fk_pessoa, ds_status);

-- ---------------------------------------------------------------- fiscal: relógios físicos e ARP do REP-P (era ArpDAO)
CREATE TABLE IF NOT EXISTS reps_api (
    ds_serie        varchar(20) PRIMARY KEY,
    ds_tipo         varchar(10) NOT NULL,
    ds_cnpj         varchar(14),
    ds_razao        text,
    dt_primeira     timestamp NOT NULL DEFAULT localtimestamp,
    dt_ultima       timestamp NOT NULL DEFAULT localtimestamp,
    nm_importacoes  int NOT NULL DEFAULT 1
);
CREATE TABLE IF NOT EXISTS afd_repp_api (
    pk_id       bigserial PRIMARY KEY,
    ds_serie    varchar(20) NOT NULL,
    nm_nsr      bigint NOT NULL,
    nm_tipo     smallint NOT NULL,
    dt_ref      timestamp NOT NULL,
    ds_cpf      varchar(14),
    ds_linha    text NOT NULL,
    ds_hash     char(64),
    ds_chave    text,
    ds_coletor  char(2),
    ck_offline  boolean,
    dt_gravado  timestamp NOT NULL DEFAULT localtimestamp,
    UNIQUE (ds_serie, nm_nsr)
);
CREATE TABLE IF NOT EXISTS afd_config_api (
    pk_id            int PRIMARY KEY DEFAULT 1,
    nm_inpi          varchar(17),
    ds_cpf_resp      varchar(11),
    ds_local         text,
    dt_alterado      timestamp DEFAULT localtimestamp,
    ds_alterado_por  text
);
DO $d$
BEGIN
    BEGIN
        ALTER TABLE afd_repp_api ADD COLUMN IF NOT EXISTS ds_origem text;
        CREATE UNIQUE INDEX IF NOT EXISTS ux_afd_repp_origem ON afd_repp_api (ds_origem) WHERE ds_origem IS NOT NULL;
        CREATE INDEX IF NOT EXISTS ix_afd_repp_tipo ON afd_repp_api (ds_serie, nm_tipo, nm_nsr);
        CREATE OR REPLACE FUNCTION afd_repp_imutavel() RETURNS trigger LANGUAGE plpgsql AS $f$
            BEGIN RAISE EXCEPTION 'Registro da ARP do REP-P não pode ser alterado nem apagado (Portaria 671, Anexo IX, item 7)'; END $f$;
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;
    IF NOT EXISTS (SELECT 1 FROM pg_trigger WHERE tgname = 'tg_afd_repp_imutavel' AND tgrelid = 'afd_repp_api'::regclass) THEN
        CREATE TRIGGER tg_afd_repp_imutavel BEFORE UPDATE OR DELETE ON afd_repp_api FOR EACH ROW EXECUTE FUNCTION afd_repp_imutavel();
    END IF;
    -- batida do REP-P (série RP + CNPJ/CPF) só entra no bruto com o NSR que a sequência do estabelecimento gerou para ela
    BEGIN
        CREATE OR REPLACE FUNCTION nsr_repp_confere() RETURNS trigger LANGUAGE plpgsql AS $f$
        DECLARE ok boolean;
        BEGIN
          IF NEW.nm_ser_tb_01311 COLLATE "C" LIKE 'RP%' THEN
            IF NEW.nm_nsr_tb_01311 IS NULL OR NEW.nm_nsr_tb_01311 COLLATE "C" !~ '^[0-9]+$' THEN RAISE EXCEPTION 'Batida do REP-P sem NSR válido (série %)', NEW.nm_ser_tb_01311; END IF;
            EXECUTE format('SELECT EXISTS (SELECT 1 FROM %I.afd_repp_api WHERE ds_serie = $1 AND nm_nsr = $2 AND nm_tipo = 7)', TG_TABLE_SCHEMA)
              INTO ok USING NEW.nm_ser_tb_01311, NEW.nm_nsr_tb_01311::bigint;
            IF NOT ok THEN RAISE EXCEPTION 'NSR % da série % não foi gerado pela sequência do REP-P (registro tipo 7)', NEW.nm_nsr_tb_01311, NEW.nm_ser_tb_01311; END IF;
          END IF;
          RETURN NEW;
        END $f$;
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;
    IF to_regclass('hs_tb_01311') IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM pg_trigger WHERE tgname = 'tg_nsr_repp_confere' AND tgrelid = 'hs_tb_01311'::regclass) THEN
            CREATE TRIGGER tg_nsr_repp_confere BEFORE INSERT OR UPDATE OF nm_nsr_tb_01311, nm_ser_tb_01311 ON hs_tb_01311 FOR EACH ROW EXECUTE FUNCTION nsr_repp_confere();
        END IF;
    END IF;
END $d$;

-- ---------------------------------------------------------------- cerca virtual (era LocationsDAO.createFenceTable)
CREATE TABLE IF NOT EXISTS cerca_locais_api (
    pk_id            serial PRIMARY KEY,
    fk_pessoa        int NOT NULL,
    nm_lat           double precision NOT NULL,
    nm_lng           double precision NOT NULL,
    nm_raio          bigint NOT NULL DEFAULT 200,
    ds_nome          text,
    ck_ativo         boolean NOT NULL DEFAULT true,
    dt_alterado      timestamp DEFAULT localtimestamp,
    ds_alterado_por  text
);
CREATE INDEX IF NOT EXISTS ix_cerca_locais_pessoa ON cerca_locais_api (fk_pessoa);
-- a tabela antiga (uma cerca por pessoa) é copiada para a nova, só para quem ainda não tem cerca nela
DO $d$
BEGIN
    IF to_regclass('cerca_pessoas_api') IS NOT NULL THEN
        INSERT INTO cerca_locais_api (fk_pessoa, nm_lat, nm_lng, nm_raio, ds_nome, ck_ativo, dt_alterado, ds_alterado_por)
        SELECT o.fk_pessoa, o.nm_lat, o.nm_lng, o.nm_raio, o.ds_nome, o.ck_ativo, o.dt_alterado, o.ds_alterado_por FROM cerca_pessoas_api o
        WHERE NOT EXISTS (SELECT 1 FROM cerca_locais_api n WHERE n.fk_pessoa = o.fk_pessoa);
    END IF;
END $d$;

-- ---------------------------------------------------------------- mensagens do app (era MessagesDAO.ensureTable)
CREATE TABLE IF NOT EXISTS msg_pessoas_api (
    pk_id          serial PRIMARY KEY,
    fk_pessoa      int NOT NULL,
    ds_texto       text NOT NULL,
    ds_modo        text NOT NULL DEFAULT 'sempre',
    dt_inicio      date,
    dt_fim         date,
    ck_ativo       boolean NOT NULL DEFAULT true,
    dt_criado      timestamp DEFAULT now(),
    ds_criado_por  text,
    dt_lida        timestamp,
    nm_exibicoes   int NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS ix_msg_pessoa ON msg_pessoas_api (fk_pessoa, ck_ativo);
ALTER TABLE msg_pessoas_api ADD COLUMN IF NOT EXISTS nm_duracao int NOT NULL DEFAULT 10;

-- ---------------------------------------------------------------- NR-1 (era Nr1DAO.createSettingsTables / createReadingsTable)
CREATE TABLE IF NOT EXISTS nr1_empresas_api (
    fk_empresa       int PRIMARY KEY,
    ck_ativo         boolean NOT NULL DEFAULT false,
    ds_base_legal    text,
    dt_alterado      timestamp DEFAULT localtimestamp,
    ds_alterado_por  text
);
ALTER TABLE nr1_empresas_api ADD COLUMN IF NOT EXISTS ds_resp_nome text, ADD COLUMN IF NOT EXISTS ds_resp_cpf text;
-- termo de ciência de quem liga/desliga: só acrescenta (UPDATE e DELETE são recusados pelo gatilho)
CREATE TABLE IF NOT EXISTS nr1_ativacoes_api (
    pk_id            bigserial PRIMARY KEY,
    dt_quando        timestamp NOT NULL DEFAULT localtimestamp,
    ds_base          text,
    fk_empresa       int NOT NULL,
    ck_ativo         boolean NOT NULL,
    ds_login         text,
    ds_resp_nome     text,
    ds_resp_cpf      text,
    ds_base_legal    text,
    ds_termo_versao  text,
    ds_termo         text,
    ds_hash          text,
    ds_ip            text
);
DO $d$
BEGIN
    BEGIN
        CREATE OR REPLACE FUNCTION nr1_ativacoes_imutavel() RETURNS trigger LANGUAGE plpgsql AS $f$
        BEGIN RAISE EXCEPTION 'nr1_ativacoes_api não aceita alteração nem exclusão (registro de ciência)'; END $f$;
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;
    IF NOT EXISTS (SELECT 1 FROM pg_trigger WHERE tgname = 'tg_nr1_ativacoes_imutavel' AND tgrelid = 'nr1_ativacoes_api'::regclass) THEN
        CREATE TRIGGER tg_nr1_ativacoes_imutavel BEFORE UPDATE OR DELETE ON nr1_ativacoes_api FOR EACH ROW EXECUTE FUNCTION nr1_ativacoes_imutavel();
    END IF;
END $d$;
CREATE TABLE IF NOT EXISTS face_nr1_api (
    pk_id           serial PRIMARY KEY,
    ds_serie        text UNIQUE NOT NULL,
    fk_pessoa       int,
    dt_marc         timestamp,
    cd_serie        text,
    nm_serenidade   real,
    nm_tristeza     real,
    nm_tensao       real,
    nm_fadiga       real,
    nm_estresse     real,
    ds_json         jsonb,
    dt_criado       timestamp DEFAULT now()
);
CREATE INDEX IF NOT EXISTS ix_face_nr1_pessoa ON face_nr1_api (fk_pessoa, dt_marc);
CREATE INDEX IF NOT EXISTS ix_face_nr1_dia ON face_nr1_api (dt_marc);

-- ---------------------------------------------------------------- manutenção de pessoas (era MaintenanceDAO.ensureColumns)
-- e documentos da empresa (era RegistrationsDAO.ensureCompanyDocs): colunas que o Saturno não tem
DO $d$
BEGIN
    IF to_regclass('hs_tb_01600') IS NOT NULL THEN
        ALTER TABLE hs_tb_01600 ADD COLUMN IF NOT EXISTS ds_login_api text, ADD COLUMN IF NOT EXISTS ds_desde_api date,
            ADD COLUMN IF NOT EXISTS ck_revertido_api boolean NOT NULL DEFAULT false, ADD COLUMN IF NOT EXISTS dt_revertido_api timestamp,
            ADD COLUMN IF NOT EXISTS ds_revertido_por_api text;
    END IF;
    IF to_regclass('hs_tb_01700') IS NOT NULL THEN
        ALTER TABLE hs_tb_01700 ADD COLUMN IF NOT EXISTS ds_login_api text, ADD COLUMN IF NOT EXISTS dt_alterado_api timestamp;
    END IF;
    IF to_regclass('hs_tb_01050') IS NOT NULL THEN
        ALTER TABLE hs_tb_01050 ADD COLUMN IF NOT EXISTS ds_caepf_api varchar(14), ADD COLUMN IF NOT EXISTS ds_cno_api varchar(12);
    END IF;
END $d$;

-- ---------------------------------------------------------------- EPI (era PpeDAO.ensureSchema; os valores iniciais com
-- texto do sistema, parâmetros e motivos, continuam no PpeService até o módulo ser migrado)
CREATE TABLE IF NOT EXISTS epi_almox_api (codigo text PRIMARY KEY, descricao text NOT NULL, ativo boolean NOT NULL DEFAULT true);
CREATE TABLE IF NOT EXISTS epi_material_api (
    id                serial PRIMARY KEY,
    codigo            text UNIQUE NOT NULL,
    descricao         text NOT NULL,
    tipo              text NOT NULL DEFAULT 'EPI',
    ca                text,
    ca_validade       date,
    ca_situacao       text,
    ca_fabricante     text,
    ca_equipamento    text,
    ca_descricao      text,
    ca_conferido_em   timestamptz,
    foto              bytea,
    foto_tipo         text,
    foto_origem       text,
    troca_dias        int,
    valor_unit        numeric(12,2),
    estoque_minimo    int NOT NULL DEFAULT 0,
    max_requisicao    int,
    controla_estoque  boolean NOT NULL DEFAULT true,
    ativo             boolean NOT NULL DEFAULT true,
    criado_em         timestamptz NOT NULL DEFAULT now(),
    atualizado_em     timestamptz
);
CREATE TABLE IF NOT EXISTS epi_perfil_api (id serial PRIMARY KEY, codigo text UNIQUE NOT NULL, descricao text NOT NULL, ativo boolean NOT NULL DEFAULT true);
CREATE TABLE IF NOT EXISTS epi_perfil_material_api (
    perfil_id    int NOT NULL REFERENCES epi_perfil_api (id) ON DELETE CASCADE,
    material_id  int NOT NULL REFERENCES epi_material_api (id),
    quantidade   int NOT NULL DEFAULT 1,
    troca_dias   int,
    PRIMARY KEY (perfil_id, material_id)
);
CREATE TABLE IF NOT EXISTS epi_perfil_cargo_api (
    perfil_id  int NOT NULL REFERENCES epi_perfil_api (id) ON DELETE CASCADE,
    cargo_id   int NOT NULL,
    PRIMARY KEY (perfil_id, cargo_id)
);
CREATE TABLE IF NOT EXISTS epi_estoque_api (
    almox        text NOT NULL REFERENCES epi_almox_api (codigo),
    material_id  int NOT NULL REFERENCES epi_material_api (id),
    quantidade   int NOT NULL DEFAULT 0,
    localizacao  text,
    PRIMARY KEY (almox, material_id)
);
CREATE TABLE IF NOT EXISTS epi_motivo_api (
    id             serial PRIMARY KEY,
    codigo         text UNIQUE NOT NULL,
    descricao      text NOT NULL,
    tipo           int NOT NULL DEFAULT 0,
    volta_estoque  boolean NOT NULL DEFAULT true,
    ativo          boolean NOT NULL DEFAULT true
);
CREATE TABLE IF NOT EXISTS epi_mov_api (
    id             serial PRIMARY KEY,
    codigo         text,
    tipo           text NOT NULL,
    status         text NOT NULL DEFAULT 'PENDENTE',
    pessoa         int NOT NULL,
    almox          text,
    almox_destino  text,
    motivo_id      int,
    obs            text,
    criado_por     text,
    criado_em      timestamptz NOT NULL DEFAULT now(),
    concluido_em   timestamptz,
    concluido_por  text,
    foto           bytea,
    similaridade   numeric(5,1),
    hash           text,
    ip             text,
    geo            text,
    texto_termo    text,
    chegada_em     timestamptz,
    chegada_por    text,
    cancelado_em   timestamptz,
    cancelado_por  text,
    motivo_cancel  text
);
CREATE TABLE IF NOT EXISTS epi_mov_item_api (
    mov_id         int NOT NULL REFERENCES epi_mov_api (id) ON DELETE CASCADE,
    material_id    int NOT NULL REFERENCES epi_material_api (id),
    quantidade     int NOT NULL,
    ca             text,
    ca_validade    date,
    valor_unit     numeric(12,2),
    motivo_id      int,
    proxima_troca  date,
    PRIMARY KEY (mov_id, material_id)
);
CREATE TABLE IF NOT EXISTS epi_transacao_api (
    id             bigserial PRIMARY KEY,
    material_id    int NOT NULL,
    almox          text,
    almox_destino  text,
    tipo           text NOT NULL,
    quantidade     int NOT NULL,
    data           timestamptz NOT NULL DEFAULT now(),
    usuario        text,
    mov_id         int,
    obs            text
);
CREATE TABLE IF NOT EXISTS epi_param_api (
    id                    boolean PRIMARY KEY DEFAULT true,
    texto_entrega         text,
    texto_devolucao       text,
    texto_transporte      text,
    dias_alerta_ca        int NOT NULL DEFAULT 30,
    dias_alerta_troca     int NOT NULL DEFAULT 7,
    bloqueia_sem_estoque  boolean NOT NULL DEFAULT false
);
ALTER TABLE epi_mov_api ADD COLUMN IF NOT EXISTS foto_item bytea;
ALTER TABLE epi_mov_api ADD COLUMN IF NOT EXISTS rosto_conferido boolean;
ALTER TABLE epi_mov_api ADD COLUMN IF NOT EXISTS confirmacao text;
CREATE TABLE IF NOT EXISTS epi_gestor_api (pk int PRIMARY KEY, desde timestamptz NOT NULL DEFAULT now(), por text);
ALTER TABLE epi_param_api ADD COLUMN IF NOT EXISTS texto_descarte text;
-- app sem internet: cada operação leva um id do aparelho (reenvio não duplica) e a hora real em que aconteceu
ALTER TABLE epi_mov_api ADD COLUMN IF NOT EXISTS offline_id text;
ALTER TABLE epi_mov_api ADD COLUMN IF NOT EXISTS enviado_em timestamptz;
-- assinatura desenhada pela pessoa (PNG), vai no termo
ALTER TABLE epi_mov_api ADD COLUMN IF NOT EXISTS assinatura bytea;
CREATE UNIQUE INDEX IF NOT EXISTS epi_mov_offline_idx ON epi_mov_api (offline_id) WHERE offline_id IS NOT NULL;
CREATE TABLE IF NOT EXISTS epi_inventario_api (
    id          serial PRIMARY KEY,
    codigo      text,
    almox       text NOT NULL REFERENCES epi_almox_api (codigo),
    obs         text,
    criado_por  text,
    criado_em   timestamptz NOT NULL DEFAULT now(),
    hash        text
);
CREATE TABLE IF NOT EXISTS epi_inventario_item_api (
    inv_id       int NOT NULL REFERENCES epi_inventario_api (id) ON DELETE CASCADE,
    material_id  int NOT NULL REFERENCES epi_material_api (id),
    sistema      int NOT NULL,
    contado      int NOT NULL,
    PRIMARY KEY (inv_id, material_id)
);
ALTER TABLE epi_inventario_api ADD COLUMN IF NOT EXISTS offline_id text;
CREATE UNIQUE INDEX IF NOT EXISTS epi_inv_offline_idx ON epi_inventario_api (offline_id) WHERE offline_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS epi_mov_pessoa_idx ON epi_mov_api (pessoa, status);
CREATE INDEX IF NOT EXISTS epi_transacao_mat_idx ON epi_transacao_api (material_id, data);
INSERT INTO epi_almox_api (codigo, descricao) VALUES ('1', 'ALMOXARIFADO CENTRAL') ON CONFLICT DO NOTHING;
