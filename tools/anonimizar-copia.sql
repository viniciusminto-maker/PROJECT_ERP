-- =====================================================================
-- Anonimiza uma CÓPIA do banco para testes (política de dados de teste: teste não usa dado pessoal real).
-- Troca nome, CPF (por CPF falso VÁLIDO, para AFD/AEJ continuarem funcionando), PIS, documentos, contatos,
-- e tira rostos, fotos, GPS, assinaturas e o log da Maya. Horários, batidas, eventos e cálculos ficam iguais.
--
--   psql -d <copia> -v ON_ERROR_STOP=1 -f tools/anonimizar-copia.sql
--
-- TRAVA: só roda em banco cujo nome tem teste, copia, paridade, sim ou termina em _t. NUNCA na produção.
-- =====================================================================
DO $trava$
BEGIN
  IF current_database() !~* '(teste|copia|paridade|simula|_t$)' OR current_database() IN ('project_erp', 'postgres') THEN
    RAISE EXCEPTION 'Recusado: "%" não parece uma cópia de teste. Nada foi alterado.', current_database();
  END IF;
END $trava$;

BEGIN;

-- CPF falso e válido a partir de um número (prefixo 9 + número, com os 2 dígitos verificadores certos)
CREATE OR REPLACE FUNCTION pg_temp.cpf_falso(n bigint) RETURNS text LANGUAGE plpgsql IMMUTABLE AS $f$
DECLARE b text := lpad('9' || (n % 100000000)::text, 9, '0'); s int; d1 int; d2 int; i int;
BEGIN
  s := 0; FOR i IN 1..9 LOOP s := s + substr(b, i, 1)::int * (11 - i); END LOOP; d1 := (s * 10) % 11 % 10;
  b := b || d1; s := 0; FOR i IN 1..10 LOOP s := s + substr(b, i, 1)::int * (12 - i); END LOOP; d2 := (s * 10) % 11 % 10;
  RETURN b || d2;
END $f$;

-- colaborador: nome e PIS
UPDATE hs_tb_01170 SET ds_nome_hs_tb_01170 = 'COLABORADOR ' || pk_id_hs_tb_01170,
  nm_pis_hs_tb_01170 = CASE WHEN nm_pis_hs_tb_01170 IS NULL THEN NULL ELSE 10000000000 + pk_id_hs_tb_01170 END;

-- documentos e contatos (só as colunas que existirem nesta base)
DO $doc$
DECLARE c text; v text;
BEGIN
  FOR c, v IN SELECT * FROM (VALUES
      ('ds_cpf_numero', 'pg_temp.cpf_falso(fk_id_tb_01170)'), ('ds_rg_numero', ''''''), ('ds_cnh_numero', ''''''),
      ('ds_nome_pai', ''''''), ('ds_nome_mae', ''''''), ('ds_endereco', '''RUA DE TESTE, 1'''), ('ds_cep', '''01001000'''),
      ('ds_telefone', ''''''), ('ds_celular', ''''''), ('ds_email', ''''''), ('dt_nascimento', 'date ''1990-01-01''')) x(c, v)
  LOOP
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = current_schema AND table_name = 'hs_tb_01175' AND column_name = c) THEN
      -- só onde havia valor (vazio continua vazio; '' em vez de NULL respeita as colunas NOT NULL)
      EXECUTE format('UPDATE hs_tb_01175 SET %I = %s WHERE %I IS NOT NULL', c, v, c);
    END IF;
  END LOOP;
END $doc$;

-- dependentes, marcações brutas (CPF/PIS) e o que é biometria/localização
DO $resto$
BEGIN
  IF to_regclass('hs_tb_01174') IS NOT NULL THEN UPDATE hs_tb_01174 SET ds_nome = 'DEPENDENTE DE TESTE'; END IF;
  IF to_regclass('hs_tb_01311') IS NOT NULL THEN
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = current_schema AND table_name = 'hs_tb_01311' AND column_name = 'cpf') THEN
      UPDATE hs_tb_01311 SET cpf = NULL WHERE cpf IS NOT NULL; END IF;
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = current_schema AND table_name = 'hs_tb_01311' AND column_name = 'nm_cpf') THEN
      UPDATE hs_tb_01311 SET nm_cpf = NULL WHERE nm_cpf IS NOT NULL; END IF;
  END IF;
  IF to_regclass('faces') IS NOT NULL THEN DELETE FROM faces; END IF;                         -- rostos e descritores
  IF to_regclass('face_nr1_api') IS NOT NULL THEN DELETE FROM face_nr1_api; END IF;           -- leituras NR-1
  IF to_regclass('loc_batidas_api') IS NOT NULL THEN                                           -- GPS: desloca tudo para um ponto fixo de teste
    UPDATE loc_batidas_api SET nm_lat = -23.5505 + (random() - 0.5) / 500, nm_lng = -46.6333 + (random() - 0.5) / 500;
  END IF;
  IF to_regclass('doc_assinaturas_api') IS NOT NULL THEN UPDATE doc_assinaturas_api SET ds_geo = NULL; END IF;
  IF to_regclass('msg_pessoas_api') IS NOT NULL THEN UPDATE msg_pessoas_api SET ds_texto = 'MENSAGEM DE TESTE' WHERE ds_texto IS NOT NULL; END IF;
EXCEPTION WHEN undefined_column THEN
  RAISE NOTICE 'coluna ausente nesta base (seguiu): %', SQLERRM;
END $resto$;

COMMIT;

SELECT 'anonimizada: ' || current_database() || ' (' || (SELECT count(*) FROM hs_tb_01170) || ' colaboradores)' AS resultado;
