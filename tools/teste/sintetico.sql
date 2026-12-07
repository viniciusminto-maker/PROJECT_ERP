-- Dados SINTÉTICOS para o teste no CI (revisão N18, 04/11/2026): nenhum dado real, nada copiado de banco nenhum.
-- Roda depois do schema do repositório (migracao/pg: 00_compat, 01_tables, 03_constraints e as rotinas).
-- Só o mínimo que os casos do CI usam: 2 empresas com CNPJ, colaboradores com CPF válido (gerado), horário,
-- parâmetro, evento, justificativa e motivo de marcação. Nomes no padrão "COLABORADOR n" (o mesmo da cópia anonimizada).

-- o Saturno tem muitas colunas NOT NULL sem padrão e chaves para tabelas de apoio; aqui só interessa o que o teste lê
SET session_replication_role = replica;

-- insere uma linha: as colunas informadas + valor neutro para cada NOT NULL sem padrão (0, '', false, 1900-01-01)
CREATE FUNCTION pg_temp.ins(tab text, v jsonb) RETURNS void LANGUAGE plpgsql AS $$
DECLARE cols text := ''; vals text := ''; r record; val text;
BEGIN
  FOR r IN SELECT column_name AS c, data_type AS t, is_nullable AS n, column_default AS d, is_identity AS i, is_generated AS g
             FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = tab ORDER BY ordinal_position LOOP
    IF v ? r.c THEN
      val := CASE WHEN jsonb_typeof(v -> r.c) = 'null' THEN 'NULL' ELSE quote_literal(v ->> r.c) END;
    ELSIF r.n = 'NO' AND r.d IS NULL AND r.i = 'NO' AND r.g = 'NEVER' THEN
      val := CASE WHEN r.t IN ('integer', 'bigint', 'smallint', 'numeric', 'real', 'double precision') THEN '0'
                  WHEN r.t = 'boolean' THEN 'false'
                  WHEN r.t LIKE 'timestamp%' OR r.t = 'date' THEN '''1900-01-01'''
                  WHEN r.t LIKE 'time%' THEN '''00:00'''
                  WHEN r.t = 'bytea' THEN '''\x'''
                  WHEN r.t = 'uuid' THEN 'gen_random_uuid()'
                  ELSE '''''' END;
    ELSE CONTINUE;
    END IF;
    cols := cols || CASE WHEN cols = '' THEN '' ELSE ', ' END || quote_ident(r.c);
    vals := vals || CASE WHEN vals = '' THEN '' ELSE ', ' END || val;
  END LOOP;
  IF cols = '' THEN RAISE EXCEPTION 'tabela % não encontrada', tab; END IF;
  EXECUTE format('INSERT INTO %I (%s) VALUES (%s)', tab, cols, vals);
END $$;

-- CPF com dígitos verificadores certos a partir de 9 dígitos
CREATE FUNCTION pg_temp.cpf(b text) RETURNS text LANGUAGE plpgsql AS $$
DECLARE s int := 0; d1 int; d2 int; i int;
BEGIN
  FOR i IN 1..9 LOOP s := s + substr(b, i, 1)::int * (11 - i); END LOOP;
  d1 := 11 - s % 11; IF d1 >= 10 THEN d1 := 0; END IF;
  s := 0;
  FOR i IN 1..9 LOOP s := s + substr(b, i, 1)::int * (12 - i); END LOOP;
  s := s + d1 * 2;
  d2 := 11 - s % 11; IF d2 >= 10 THEN d2 := 0; END IF;
  RETURN b || d1 || d2;
END $$;

-- CNPJ com dígitos verificadores certos a partir de 12 dígitos
CREATE FUNCTION pg_temp.cnpj(b text) RETURNS text LANGUAGE plpgsql AS $$
DECLARE p1 int[] := '{5,4,3,2,9,8,7,6,5,4,3,2}'; p2 int[] := '{6,5,4,3,2,9,8,7,6,5,4,3,2}'; s int := 0; d1 int; d2 int; i int;
BEGIN
  FOR i IN 1..12 LOOP s := s + substr(b, i, 1)::int * p1[i]; END LOOP;
  d1 := CASE WHEN s % 11 < 2 THEN 0 ELSE 11 - s % 11 END;
  s := 0;
  FOR i IN 1..12 LOOP s := s + substr(b, i, 1)::int * p2[i]; END LOOP;
  s := s + d1 * p2[13];
  d2 := CASE WHEN s % 11 < 2 THEN 0 ELSE 11 - s % 11 END;
  RETURN b || d1 || d2;
END $$;

-- usuário 1 do Saturno (as rotinas e o log usam o id 1): perfil (hs_tb_01030) e usuário (usuario)
SELECT pg_temp.ins('hs_tb_01030', '{"pk_id_tb_01030": 1, "ds_tipo_tb_01030": "ADMIN", "ds_desc_tb_01030": "ADMINISTRADOR"}');
SELECT pg_temp.ins('usuario', '{"id": 1, "nome": "ADMINISTRADOR", "login": "admin", "senha": "-", "st_perfil": "A"}');

-- ações do log (o Saturno traz estas)
SELECT pg_temp.ins('dt_evento_acao_log', jsonb_build_object('id_evento_acao_log', x.n, 'ds_abreviacao', x.a, 'ds_acao_evento_log', x.d))
  FROM (VALUES (1, 'I', 'Inclusão'), (2, 'U', 'Alteração'), (3, 'D', 'Exclusão')) x(n, a, d);

-- tabelas de apoio do cadastro de pessoa (UF, país, cidade)
SELECT pg_temp.ins('hs_tb_01010', '{"pk_id_tb_01010": 1, "ds_uf_tb_01010": "SP", "ds_masc_tb_01010": "##.###.###-#"}');
SELECT pg_temp.ins('hs_tb_01011', '{"ds_pais_tb_01011": "BRASIL"}');
SELECT pg_temp.ins('hs_tb_01020', '{"fk_est_tb_01010": 1, "ds_est_tb_01020": "SAO PAULO", "ds_cid_tb_01020": "CIDADE TESTE", "ds_cig_tb_01020": "SP", "cd_ddd_tb_01020": 16}');

-- 2 empresas (CNPJ fictício com 14 dígitos)
SELECT pg_temp.ins('hs_tb_01050', jsonb_build_object('cd_cod_tb_01050', n, 'ds_rz_tb_01050', 'EMPRESA TESTE ' || n,
    'ds_cnpj_tb_01050', pg_temp.cnpj(lpad((112223330001 + n * 10000)::text, 12, '0')), 'ck_exc_tb_01050', false,
    'dt_fch_ini_tb_01050', '2026-01-01', 'dt_fch_fim_tb_0105', '2026-01-31'))
  FROM generate_series(1, 2) n;

-- parâmetro, horário, evento, justificativa de abono e motivo de marcação
SELECT pg_temp.ins('hs_tb_01120', '{"cd_cod_01120": 1, "ds_desc_01120": "PARAMETRO TESTE", "ck_excl_01120": false}');
SELECT pg_temp.ins('hs_tb_01140', '{"cd_codigo": 1, "ds_descricao": "HORARIO TESTE 08-17", "ck_excluido": false}');
SELECT pg_temp.ins('hs_tb_01100', jsonb_build_object('cd_cod_01100', n, 'ds_desc_01100', d, 'ck_espelho_habilita', true, 'ds_espelho_texto', d, 'ck_web_habilita', true))
  FROM (VALUES (1, 'FALTAS'), (2, 'ATRASOS'), (3, 'ABONO')) x(n, d);
SELECT pg_temp.ins('hs_tb_01180', '{"cd_cod_01180": 1, "ds_desc_01180": "ATESTADO MEDICO"}');
SELECT pg_temp.ins('hs_tb_01210', '{"cd_cod_tb_01210": 1, "ds_desc_tb_01210": "ESQUECEU DE MARCAR"}');
SELECT pg_temp.ins('hs_tb_01150', '{"cd_cod_01150": "1", "ds_desc_01150": "CENTRO DE CUSTO TESTE", "ck_excl_01150": false}');
SELECT pg_temp.ins('hs_tb_01160', '{"cd_cod_01160": 1, "ds_desc_01160": "CARGO TESTE", "ck_excl_01160": false}');

-- 18 colaboradores: 12 na empresa 1 (o teste de concorrência usa 12 de um CNPJ) e 6 na empresa 2; CPF válido gerado
SELECT pg_temp.ins('hs_tb_01170', jsonb_build_object('nm_codch_hs_tb_01170', 1000 + n, 'nm_codf_hs_tb_01170', 2000 + n,
    'ds_nome_hs_tb_01170', 'COLABORADOR ' || n, 'ck_excl_01170', false, 'ck_desl_01170', false,
    'fk_empr_hs_tb_01170', (SELECT pk_id_tb_01050 FROM hs_tb_01050 WHERE cd_cod_tb_01050 = CASE WHEN n <= 12 THEN 1 ELSE 2 END)))
  FROM generate_series(1, 18) n;
SELECT pg_temp.ins('hs_tb_01175', jsonb_build_object('fk_id_tb_01170', p.pk_id_hs_tb_01170,
    'ds_cpf_numero', pg_temp.cpf(lpad((123456000 + p.nm_codch_hs_tb_01170)::text, 9, '0'))))
  FROM hs_tb_01170 p;

SET session_replication_role = origin;
