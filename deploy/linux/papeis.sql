-- Papéis do banco (revisão N5/N9 de 29/10/2026). Só funções TEMPORÁRIAS (pg_temp): somem quando a sessão acaba.
-- Quem chama: deploy/linux/papeis.sh (servidor, como postgres) e tools/teste (cópia anonimizada).
--
--   projecterp_separar_master(de, para)        tabelas do master (usuários, sessões, aparelhos, bases...) num schema só delas
--   projecterp_papel(nome, senha)              cria/atualiza o papel de login (senha NULL = não mexe na senha)
--   projecterp_aplicar(schema, papel, dono)    o schema passa a ser do "dono" (sem login); o papel da aplicação ganha USAGE/CREATE,
--                                          vira dono das tabelas comuns e só lê/insere nas TRILHAS (tabelas com a trava
--                                          tg_log_imutavel_api): não altera, não apaga, não desliga a trava, não derruba a tabela.
-- Tudo idempotente: rodar de novo (base nova criada pelo painel, tabela nova) só acerta o que falta.

CREATE OR REPLACE FUNCTION pg_temp.projecterp_papel(p_nome text, p_senha text, p_login boolean DEFAULT true) RETURNS void LANGUAGE plpgsql AS $f$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = p_nome) THEN
    EXECUTE format('CREATE ROLE %I %s NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT', p_nome, CASE WHEN p_login THEN 'LOGIN' ELSE 'NOLOGIN' END);
  END IF;
  IF p_senha IS NOT NULL THEN EXECUTE format('ALTER ROLE %I PASSWORD %L', p_nome, p_senha); END IF;
END $f$;

CREATE OR REPLACE FUNCTION pg_temp.projecterp_separar_master(p_de text, p_para text) RETURNS text LANGUAGE plpgsql AS $f$
DECLARE
  t text; n int := 0;
  tabs text[] := ARRAY['usuarios_api','sessoes_api','dispositivos_api','tenants_api','usuarios_empresas_api','senhas_hist_api','almox_cred_api',
                       'bases_cancelamento_api','bases_ativacoes_api','faces_grants_api','feriados_api','ia_auditoria_api','migracoes_master_api'];
BEGIN
  IF p_de = p_para THEN RETURN 'mesmo schema: nada a mover'; END IF;
  EXECUTE format('CREATE SCHEMA IF NOT EXISTS %I', p_para);
  EXECUTE format('CREATE OR REPLACE FUNCTION %I.log_imutavel_api() RETURNS trigger LANGUAGE plpgsql AS $x$ BEGIN RAISE EXCEPTION ''O log de auditoria (%%) não pode ser alterado nem apagado.'', TG_TABLE_NAME; END $x$', p_para);
  FOREACH t IN ARRAY tabs LOOP
    IF to_regclass(format('%I.%I', p_de, t)) IS NOT NULL AND to_regclass(format('%I.%I', p_para, t)) IS NULL THEN
      EXECUTE format('ALTER TABLE %I.%I SET SCHEMA %I', p_de, t, p_para);
      n := n + 1;
    END IF;
    -- a trava das trilhas passa a usar a função do schema novo
    IF EXISTS (SELECT 1 FROM pg_trigger WHERE tgname = 'tg_log_imutavel_api' AND tgrelid = to_regclass(format('%I.%I', p_para, t))) THEN
      EXECUTE format('DROP TRIGGER tg_log_imutavel_api ON %I.%I', p_para, t);
      EXECUTE format('CREATE TRIGGER tg_log_imutavel_api BEFORE UPDATE OR DELETE ON %I.%I FOR EACH ROW EXECUTE FUNCTION %I.log_imutavel_api()', p_para, t, p_para);
      EXECUTE format('DROP TRIGGER IF EXISTS tg_log_imutavel_trunc_api ON %I.%I', p_para, t);
      EXECUTE format('CREATE TRIGGER tg_log_imutavel_trunc_api BEFORE TRUNCATE ON %I.%I FOR EACH STATEMENT EXECUTE FUNCTION %I.log_imutavel_api()', p_para, t, p_para);
    END IF;
  END LOOP;
  RETURN format('%s tabela(s) do master movida(s) de %s para %s', n, p_de, p_para);
END $f$;

CREATE OR REPLACE FUNCTION pg_temp.projecterp_aplicar(p_schema text, p_papel text, p_dono text) RETURNS text LANGUAGE plpgsql AS $f$
DECLARE r record; trilha boolean; nt int := 0; nc int := 0;
BEGIN
  PERFORM pg_temp.projecterp_papel(p_dono, NULL, false);
  EXECUTE format('GRANT CONNECT, TEMPORARY ON DATABASE %I TO %I', current_database(), p_papel);
  EXECUTE format('ALTER SCHEMA %I OWNER TO %I', p_schema, p_dono);
  EXECUTE format('REVOKE ALL ON SCHEMA %I FROM PUBLIC', p_schema);
  EXECUTE format('GRANT USAGE, CREATE ON SCHEMA %I TO %I', p_schema, p_papel);
  -- as trilhas conhecidas ganham a trava aqui mesmo se a API ainda não a criou (base nova, cópia)
  IF to_regprocedure(format('%I.log_imutavel_api()', p_schema)) IS NULL THEN
    EXECUTE format('CREATE FUNCTION %I.log_imutavel_api() RETURNS trigger LANGUAGE plpgsql AS $x$ BEGIN RAISE EXCEPTION ''O log de auditoria (%%) não pode ser alterado nem apagado.'', TG_TABLE_NAME; END $x$', p_schema);
  END IF;
  -- colunas que a API acrescenta na trilha (db/Auditoria): depois o papel não pode mais acrescentar
  IF to_regclass(format('%I.hs_tb_01981', p_schema)) IS NOT NULL THEN
    EXECUTE format('ALTER TABLE %I.hs_tb_01981 ADD COLUMN IF NOT EXISTS ds_login_api VARCHAR(120), ADD COLUMN IF NOT EXISTS ds_ip_api VARCHAR(64)', p_schema);
  END IF;
  FOR r IN SELECT c.oid, c.relname FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
           WHERE n.nspname = p_schema AND c.relkind = 'r' AND c.relname IN ('hs_tb_01981','log_api','ia_auditoria_api','bases_ativacoes_api') LOOP
    IF NOT EXISTS (SELECT 1 FROM pg_trigger WHERE tgrelid = r.oid AND tgname = 'tg_log_imutavel_api') THEN
      EXECUTE format('CREATE TRIGGER tg_log_imutavel_api BEFORE UPDATE OR DELETE ON %I.%I FOR EACH ROW EXECUTE FUNCTION %I.log_imutavel_api()', p_schema, r.relname, p_schema);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_trigger WHERE tgrelid = r.oid AND tgname = 'tg_log_imutavel_trunc_api') THEN
      EXECUTE format('CREATE TRIGGER tg_log_imutavel_trunc_api BEFORE TRUNCATE ON %I.%I FOR EACH STATEMENT EXECUTE FUNCTION %I.log_imutavel_api()', p_schema, r.relname, p_schema);
    END IF;
  END LOOP;
  -- tabelas, visões e materializadas
  FOR r IN SELECT c.oid, c.relname, c.relkind FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
           WHERE n.nspname = p_schema AND c.relkind IN ('r','p','v','m','f') LOOP
    trilha := r.relkind IN ('r','p') AND EXISTS (SELECT 1 FROM pg_trigger WHERE tgrelid = r.oid AND tgname = 'tg_log_imutavel_api');
    IF trilha THEN
      EXECUTE format('ALTER TABLE %I.%I OWNER TO %I', p_schema, r.relname, p_dono);
      EXECUTE format('REVOKE ALL ON %I.%I FROM %I', p_schema, r.relname, p_papel);
      EXECUTE format('GRANT SELECT, INSERT ON %I.%I TO %I', p_schema, r.relname, p_papel);
      nt := nt + 1;
    ELSE
      EXECUTE format('ALTER %s %I.%I OWNER TO %I', CASE r.relkind WHEN 'v' THEN 'VIEW' WHEN 'm' THEN 'MATERIALIZED VIEW' WHEN 'f' THEN 'FOREIGN TABLE' ELSE 'TABLE' END,
        p_schema, r.relname, p_papel);
      nc := nc + 1;
    END IF;
  END LOOP;
  -- sequências: as de tabela seguem a tabela; as soltas são do papel; as das trilhas, o papel só usa (nextval)
  FOR r IN SELECT c.relname, (SELECT t.oid FROM pg_depend d JOIN pg_class t ON t.oid = d.refobjid
                               WHERE d.objid = c.oid AND d.deptype IN ('a','i') AND d.classid = 'pg_class'::regclass LIMIT 1) AS tab
           FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = p_schema AND c.relkind = 'S' LOOP
    IF r.tab IS NULL THEN EXECUTE format('ALTER SEQUENCE %I.%I OWNER TO %I', p_schema, r.relname, p_papel);
    ELSIF EXISTS (SELECT 1 FROM pg_trigger WHERE tgrelid = r.tab AND tgname = 'tg_log_imutavel_api') THEN
      EXECUTE format('GRANT USAGE, SELECT ON SEQUENCE %I.%I TO %I', p_schema, r.relname, p_papel);
    END IF;
  END LOOP;
  -- funções e procedures (a trava é do dono: o papel não a troca por uma que deixe apagar)
  FOR r IN SELECT p.oid::regprocedure AS sig, p.proname, p.prokind FROM pg_proc p JOIN pg_namespace n ON n.oid = p.pronamespace
           WHERE n.nspname = p_schema AND p.prokind IN ('f','p') LOOP
    EXECUTE format('ALTER ROUTINE %s OWNER TO %I', r.sig, CASE WHEN r.proname = 'log_imutavel_api' THEN p_dono ELSE p_papel END);
  END LOOP;
  -- tipos soltos (enum, domínio, composto sem tabela)
  FOR r IN SELECT t.oid::regtype AS tp FROM pg_type t JOIN pg_namespace n ON n.oid = t.typnamespace
           WHERE n.nspname = p_schema AND (t.typtype IN ('e','d') OR (t.typtype = 'c' AND (SELECT relkind FROM pg_class WHERE oid = t.typrelid) = 'c')) LOOP
    EXECUTE format('ALTER TYPE %s OWNER TO %I', r.tp, p_papel);
  END LOOP;
  RETURN format('%s: papel %s com %s objeto(s); %s trilha(s) só SELECT/INSERT (dono %s)', p_schema, p_papel, nc, nt, p_dono);
END $f$;
