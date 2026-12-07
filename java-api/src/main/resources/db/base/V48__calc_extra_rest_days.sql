-- Horário com qualquer combinação de dias (escala 5x2 etc.) no cálculo. Rotinas iguais às de todas as bases
-- (conferidas em 24/11/2026: idênticas nas 7 bases de produção e em db/structure/V4__routines.sql), só com:
--   calculo_001: os dias de cd_dsr_extra contam como DSR e os de cd_compensado_extra como Compensado, igual a
--                cd_dsr e cd_compensado;
--   calculo_008: os dias extras de DSR do horário entram nos DSR do mês e, com o parâmetro ck_dsr_desconta_todos,
--                no desconto da semana por falta (sem ele, desconta um DSR por semana, como sempre).
-- Horário sem dias extras (todos os existentes) calcula exatamente como antes. Só troca a rotina onde ela já está na
-- versão atual; uma base com rotina antiga fica como está.
DO $do$
BEGIN
    IF to_regprocedure('calculo_001(integer, timestamp without time zone, timestamp without time zone, integer, integer, integer, integer, integer)') IS NOT NULL THEN
        EXECUTE $exec$
CREATE OR REPLACE PROCEDURE calculo_001(
    p_id_funcionario   integer,
    p_data_inicial     timestamp,
    p_data_final       timestamp,
    p_limpa_inserido   integer,
    p_limpa_horario    integer,
    p_limpa_atividade  integer,
    p_limpa_virada     integer,
    p_limpa_parametro  integer)
LANGUAGE plpgsql AS $calc$
DECLARE
    c_pfx constant text[] := ARRAY['dom','seg','ter','qua','qui','sex','sab'];
    c_1760 constant timestamp(3) := timestamp '1760-01-01 00:00:00';

    v_data_inicial      timestamp(3) := p_data_inicial;
    v_data_final        timestamp(3) := p_data_final;
    v_limpa_inserido    boolean := p_limpa_inserido  <> 0;
    v_limpa_horario     boolean := p_limpa_horario   <> 0;
    v_limpa_atividade   boolean := p_limpa_atividade <> 0;
    v_limpa_virada      boolean := p_limpa_virada    <> 0;
    v_limpa_parametro   boolean := p_limpa_parametro <> 0;

    v_habilita_controlelocalizacao boolean;
    v_control_local_sentido char(1) := NULL;
    v_hor_ref_localizacao timestamp(3) := NULL;
    v_virada_ini_local    timestamp(3);

    v_horario_escala      varchar(1) COLLATE ci_as;
    v_id_horario          integer := 0;
    v_id_horario_prog     integer := NULL;
    v_id_escala           integer := 0;
    v_id_parametro        integer;
    v_id_horario_ant      integer := 0;
    v_id_escala_ant       integer := 0;
    v_horario_escala_ant  varchar(1) COLLATE ci_as := NULL;
    v_id_horario_ponte    integer;
    v_id_escala_ponte     integer;
    v_total_dias          integer := 0;
    v_id_calendario       integer;
    v_id_horario_anterior integer := NULL;
    v_data_admissao       timestamp(3);
    v_data_periodo_ini    timestamp(3);
    v_data_periodo_fin    timestamp(3);
    v_data_desligamento   timestamp(3);
    v_primeira_importac   boolean;
    v_preassinalado_ref   boolean;
    v_dia_semana          integer;
    v_control_localizacao integer;
    v_virada_alternativo  timestamp(3);
    v_virada_0000         boolean;
    v_virada_2359         boolean;
    v_virada_inicial      timestamp(3) := c_1760;
    v_virada_horario      timestamp(3);
    v_cod_horario         integer := NULL;
    v_horario_minute_referencia   integer;
    v_horario_marcacao_referencia timestamp(3);
    v_horario_ent         timestamp(3);
    v_horario_int_sai     timestamp(3);
    v_horario_int_ent     timestamp(3);
    v_horario_sai         timestamp(3);
    v_hor_flex_sai_ref    timestamp(3);
    v_hor_flex_ret_ref    timestamp(3);
    v_at1_flex_sai_ref    timestamp(3);
    v_at1_flex_ret_ref    timestamp(3);
    v_at2_flex_sai_ref    timestamp(3);
    v_at2_flex_ret_ref    timestamp(3);
    v_at3_flex_sai_ref    timestamp(3);
    v_at3_flex_ret_ref    timestamp(3);
    v_at1_minute_referencia   integer;
    v_at1_marcacao_referencia timestamp(3);
    v_at1_horario_ent     timestamp(3);
    v_at1_horario_int_sai timestamp(3);
    v_at1_horario_int_ent timestamp(3);
    v_at1_horario_sai     timestamp(3);
    v_virada_alten_1      timestamp(3);
    v_at2_minute_referencia   integer;
    v_at2_marcacao_referencia timestamp(3);
    v_at2_horario_ent     timestamp(3);
    v_at2_horario_int_sai timestamp(3);
    v_at2_horario_int_ent timestamp(3);
    v_at2_horario_sai     timestamp(3);
    v_virada_alten_2      timestamp(3);
    v_at3_minute_referencia   integer;
    v_at3_marcacao_referencia timestamp(3);
    v_at3_horario_ent     timestamp(3);
    v_at3_horario_int_sai timestamp(3);
    v_at3_horario_int_ent timestamp(3);
    v_at3_horario_sai     timestamp(3);
    v_virada_alten_3      timestamp(3);
    v_inserido_virada     timestamp(3);
    v_inserido_virada_ant timestamp(3);
    v_inserido_horario    integer;
    v_inserido_atividade  integer;

    v_existe_marc_poster  boolean;

    v_tipo_escala         varchar(11) COLLATE ci_as := NULL;
    v_horario_escala_tipo varchar(11);
    v_horario_fer_normal  boolean;
    v_horario_ponte_normal boolean;
    v_toler_alternativo   integer;
    v_horario             integer := NULL;
    v_hor_dsr             integer;
    v_hor_dsr_extra       integer;
    v_hor_compens_extra   integer;
    v_hor_compens         integer;

    v_primeiro_registro_alt timestamp(3);
    v_id_alternativo_1    integer := 0;
    v_at1_cod_horario     integer;
    v_at1_dsr             integer;
    v_at1_compens         integer;
    v_id_alternativo_2    integer := 0;
    v_at2_cod_horario     integer;
    v_at2_dsr             integer;
    v_at2_compens         integer;
    v_id_alternativo_3    integer := 0;
    v_at3_cod_horario     integer;
    v_at3_dsr             integer;
    v_at3_compens         integer;
    v_validado            boolean := false;
    v_calendario          varchar(1) COLLATE ci_as;
    v_ativa_feriado       boolean := false;
    v_considera_falta_feriado boolean := false;
    v_periodo_ant         integer := 360;
    v_atividade_          integer;
    v_horario_            integer;

    -- auxiliares
    v_criou_count_marc    boolean;
    v_dia_ts              timestamp(3);   -- (@DATA_INICIAL + @TOTAL_DIAS)
    v_dia                 timestamp(3);   -- CONVERT(VARCHAR, @DATA_INICIAL + @TOTAL_DIAS, 103) (meia-noite)
    v_pfx                 text;
    v_pfx_ant             text;
    v_pk                  integer;
    v_alt                 integer[];
    v_qtd                 bigint;
    v_tmp_ts              timestamp(3);
    v_tmp_i               integer;
    r                     record;
BEGIN
    -- TABELA CONTAGEM DE MARCACOES (contrato com calc_alinha_fm)
    v_criou_count_marc := to_regclass('pg_temp.count_marc') IS NULL;
    IF v_criou_count_marc THEN
        CREATE TEMP TABLE count_marc (marc timestamp(3));
    ELSE
        TRUNCATE TABLE count_marc;
    END IF;

    IF to_regclass('pg_temp.tv_calculo_001_check_alt') IS NOT NULL THEN DROP TABLE tv_calculo_001_check_alt; END IF;
    CREATE TEMP TABLE tv_calculo_001_check_alt (
        seq serial, diferenca_tempo integer, codigo_alternativo integer, entrada timestamp(3), saida_intervalo timestamp(3),
        volta_intervalo timestamp(3), saida timestamp(3), virada timestamp(3), dsr integer, conpensado integer);
    IF to_regclass('pg_temp.tv_calculo_001_bkp_01315') IS NOT NULL THEN DROP TABLE tv_calculo_001_bkp_01315; END IF;
    CREATE TEMP TABLE tv_calculo_001_bkp_01315 (seq serial, dt_data timestamp(3), dt_virada timestamp(3));
    IF to_regclass('pg_temp.tv_calculo_001_bkp_01310') IS NOT NULL THEN DROP TABLE tv_calculo_001_bkp_01310; END IF;
    CREATE TEMP TABLE tv_calculo_001_bkp_01310 (pk_id_01310 bigint, dt_data_01310 timestamp(3), cd_hor_01310 integer, id_parametro_dia integer);
    IF to_regclass('pg_temp.tv_calculo_001_horesc_trab') IS NOT NULL THEN DROP TABLE tv_calculo_001_horesc_trab; END IF;
    CREATE TEMP TABLE tv_calculo_001_horesc_trab (ord integer, fk_funcionario integer, flg_tipo char(1) COLLATE ci_as, cd_hor_esc integer,
        ds_hor_esc varchar(200), dt_inicial timestamp(3), dt_final timestamp(3));
    IF to_regclass('pg_temp.tv_calculo_001_pontes') IS NOT NULL THEN DROP TABLE tv_calculo_001_pontes; END IF;
    CREATE TEMP TABLE tv_calculo_001_pontes (dia_normal timestamp(3), dia_feriado timestamp(3));

    -- PEGA AS INFORMACOES DO FUNCIONARIO
    SELECT tb1.fk_hor_hs_tb_01140 AS id_horario_ant, tb1.fk_scal_hs_tb_01140 AS id_escala_ant,
           CASE coalesce(tb1.fk_scal_hs_tb_01140, 0) WHEN 0 THEN 'H' ELSE 'E' END AS horario_escala_ant,
           tb1.fk_prd_hs_tb_01120 AS id_parametro,
           tb1.fk_hr_alt1_hs_tb_01140 AS alt1, tb1.fk_hr_alt2_hs_tb_01140 AS alt2, tb1.fk_hr_alt3_hs_tb_01140 AS alt3,
           tb1.fk_caln_hs_tb_01130 AS id_calendario, tb1.dt_adms_hs_tb_01170 AS data_admissao,
           tb2.dt_fch_ini_tb_01050 AS periodo_ini, tb2.dt_fch_fim_tb_0105 AS periodo_fin,
           dateadd('day', 1, tb3.cd_hate_tb_01171) AS data_desligamento,
           tb1.ck_calc_hs_tb_01170 AS primeira_importac, tb1.ck_feriado_dianormal AS fer_normal,
           tb1.cd_toler_min_alternativo AS toler_alt, tb1.ck_preassinalado_refeicao AS preassinalado
      INTO r
      FROM hs_tb_01170 tb1
      JOIN hs_tb_01050 tb2 ON tb2.pk_id_tb_01050 = tb1.fk_empr_hs_tb_01170
      LEFT JOIN hs_tb_01171 tb3 ON tb3.fk_func_tb_01171 = tb1.pk_id_hs_tb_01170 AND tb3.ck_excl_01171 = 0
                               AND tb3.ds_sitac_tb_01171 = 'Desligado'
     WHERE tb1.pk_id_hs_tb_01170 = p_id_funcionario
     ORDER BY tb3.pk_id_tb_01171 DESC NULLS LAST
     LIMIT 1;
    IF FOUND THEN
        v_id_horario_ant     := r.id_horario_ant;
        v_id_escala_ant      := r.id_escala_ant;
        v_horario_escala_ant := r.horario_escala_ant;
        v_id_parametro       := r.id_parametro;
        v_id_alternativo_1   := r.alt1;
        v_id_alternativo_2   := r.alt2;
        v_id_alternativo_3   := r.alt3;
        v_id_calendario      := r.id_calendario;
        v_data_admissao      := r.data_admissao;
        v_data_periodo_ini   := r.periodo_ini;
        v_data_periodo_fin   := r.periodo_fin;
        v_data_desligamento  := r.data_desligamento;
        v_primeira_importac  := r.primeira_importac;
        v_horario_fer_normal := r.fer_normal;
        v_toler_alternativo  := r.toler_alt;
        v_preassinalado_ref  := r.preassinalado;
    END IF;

    -- ARMAZENA OS PROVAVEIS HORARIOS DE TRABALHO
    INSERT INTO tv_calculo_001_horesc_trab
    SELECT hh.pk_hist_hor_fun, hh.fk_funcionario, hh.flg_tipo, hh.cd_hor_esc, hh.ds_hor_esc, hh.dt_inicial,
           coalesce(hh.dt_final, timestamp '3050-12-01 00:00:00')
    FROM dt_hist_horario_fun hh
    WHERE hh.fk_usu_exclusao IS NULL
      AND hh.fk_funcionario = p_id_funcionario;

    -- VALIDA O PERIODO INICIAL DO FUNCIONARIO
    IF (v_primeira_importac = 0 OR v_primeira_importac IS NULL) THEN
        IF v_data_admissao < v_data_periodo_ini THEN
            v_data_inicial := v_data_periodo_ini;
        ELSE
            v_data_inicial := v_data_admissao;
        END IF;
        UPDATE hs_tb_01170 SET ck_calc_hs_tb_01170 = 1 WHERE pk_id_hs_tb_01170 = p_id_funcionario;
    ELSE
        IF v_data_inicial <= v_data_admissao THEN
            v_data_inicial := v_data_admissao;
        END IF;
    END IF;

    -- VALIDA O PERIODO FINAL DO FUNCIONARIO CASO ELE ESTEJA DESLIGADO
    IF v_data_desligamento IS NOT NULL THEN
        IF v_data_final > v_data_desligamento THEN
            v_data_final := date_trunc('day', v_data_desligamento) + interval '23:59:59';
            UPDATE hs_tb_01310 tb1 SET cd_atv_01310 = 4
             WHERE tb1.dt_data_01310 > v_data_final
               AND tb1.fk_func_01170 = p_id_funcionario
               AND tb1.ck_excl_01310 = 0;
        END IF;
    END IF;

    -- SNAPSHOT DAS MARCACOES DO FUNCIONARIO NO PERIODO (dia anterior .. dia posterior)
    IF to_regclass('pg_temp.tmp_calculo_001_hstb01310') IS NOT NULL THEN DROP TABLE tmp_calculo_001_hstb01310; END IF;
    CREATE TEMP TABLE tmp_calculo_001_hstb01310 AS
    SELECT m.* FROM hs_tb_01310 m
    WHERE m.fk_func_01170 = p_id_funcionario
      AND m.dt_data_01310::date BETWEEN dateadd('day', -1, v_data_inicial)::date AND dateadd('day', 1, v_data_final)::date;

    -- PEGA O HORARIO DO DIA ANTERIOR
    IF EXISTS (SELECT 1 FROM tmp_calculo_001_hstb01310 tbmarc
               WHERE tbmarc.dt_data_01310::date = dateadd('day', -1, v_data_inicial)::date
                 AND tbmarc.fk_func_01170 = p_id_funcionario
                 AND tbmarc.cd_hor_01310 IS NOT NULL
                 AND tbmarc.st_tip_01310 IN ('I','O','P','Y','>','<','X')
                 AND tbmarc.ck_excl_01310 = 0) THEN
        INSERT INTO tv_calculo_001_bkp_01315 (dt_data, dt_virada)
        SELECT a.dt_data, a.dt_virada
        FROM hs_tb_01315 a
        WHERE a.fk_01170 = p_id_funcionario
          AND a.dt_data::date BETWEEN dateadd('day', -1, v_data_inicial)::date AND v_data_final::date
          AND a.dt_virada IS NOT NULL;

        INSERT INTO tv_calculo_001_bkp_01310
        SELECT m.pk_id_01310, m.dt_data_01310, m.cd_hor_01310, m.id_parametro_dia
        FROM tmp_calculo_001_hstb01310 m
        WHERE m.fk_func_01170 = p_id_funcionario
          AND m.cd_hor_01310 IS NOT NULL
          AND m.st_tip_01310 IN ('I','O','P','Y','>','<','X')
          AND m.ck_excl_01310 = 0;
    END IF;

    -- PEGA O HORARIO DO DIA POSTERIOR
    v_existe_marc_poster := EXISTS (
        SELECT 1 FROM tmp_calculo_001_hstb01310 tbmarc
        WHERE tbmarc.dt_data_01310 BETWEEN dateadd('minute', 1, v_data_final) AND dateadd('day', 1, v_data_final)
          AND tbmarc.fk_func_01170 = p_id_funcionario
          AND tbmarc.cd_hor_01310 IS NOT NULL
          AND tbmarc.st_tip_01310 IN ('I','O','P','Y','>','<','X')
          AND tbmarc.ck_excl_01310 = 0);

    -- LIMPA OS X AS FALTAS E CASO FOR SETADO LIMPA AS MARCACOES INSERIDAS
    -- (@TABELA_MARCACOES = IDs do snapshot)
    DELETE FROM hs_tb_01982 a
     WHERE a.fk_id_tb_01310 IN (
           SELECT b.pk_id_01310 FROM tmp_calculo_001_hstb01310 b
           WHERE b.dt_data_01310 BETWEEN v_data_inicial AND v_data_final
             AND b.fk_func_01170 = p_id_funcionario
             AND b.st_tip_01310 IN ('F', CASE WHEN v_limpa_inserido THEN 'I' END, CASE WHEN v_limpa_inserido THEN 'Y' END,
                                    CASE WHEN v_limpa_inserido THEN '>' END, CASE WHEN v_limpa_inserido THEN '<' END,
                                    CASE WHEN v_limpa_inserido THEN 'P' END));

    DELETE FROM hs_tb_01310 a
     WHERE a.pk_id_01310 IN (
           SELECT b.pk_id_01310 FROM tmp_calculo_001_hstb01310 b
           WHERE b.dt_data_01310 BETWEEN v_data_inicial AND v_data_final
             AND b.fk_func_01170 = p_id_funcionario
             AND b.st_tip_01310 IN ('F', CASE WHEN v_limpa_inserido THEN 'I' END, CASE WHEN v_limpa_inserido THEN 'Y' END,
                                    CASE WHEN v_limpa_inserido THEN '>' END, CASE WHEN v_limpa_inserido THEN '<' END,
                                    CASE WHEN v_limpa_inserido THEN 'P' END));

    -- ALTERANDO AS MARCACOES ORIGINAIS "D" PARA "O"
    IF v_limpa_inserido THEN
        UPDATE hs_tb_01310 m SET st_tip_01310 = 'O', fk_just_01310 = NULL
         WHERE m.dt_data_01310 BETWEEN v_data_inicial AND v_data_final
           AND m.fk_func_01170 = p_id_funcionario
           AND m.st_tip_01310 = 'D'
           AND NOT EXISTS (SELECT 1 FROM tmp_calculo_001_hstb01310 tbmarc
                           WHERE tbmarc.st_tip_01310 IN ('O','P','>','<')
                             AND tbmarc.dt_dtm_01310 = m.dt_dtm_01310);
    END IF;

    -- PARAMETRO DO DIA
    IF v_limpa_parametro THEN
        UPDATE hs_tb_01310 SET id_parametro_dia = v_id_parametro
         WHERE dt_data_01310 BETWEEN v_data_inicial AND v_data_final
           AND fk_func_01170 = p_id_funcionario
           AND ck_excl_01310 = 0;
    ELSE
        IF EXISTS (SELECT 1 FROM tmp_calculo_001_hstb01310 tbmarc WHERE tbmarc.id_parametro_dia IS NULL) THEN
            UPDATE hs_tb_01310 m SET id_parametro_dia = v_id_parametro
              FROM tmp_calculo_001_hstb01310 ma
             WHERE ma.pk_id_01310 = m.pk_id_01310 AND ma.id_parametro_dia IS NULL;
        END IF;
    END IF;

    -- ZERANDO OS VALORES, QUANDO FOREM DIFERENTES DO TIPO X.
    UPDATE hs_tb_01310 SET dt_data_01310 = NULL, cd_hor_01310 = NULL, cd_atv_01310 = 0
     WHERE dt_data_01310 BETWEEN v_data_inicial AND v_data_final
       AND fk_func_01170 = p_id_funcionario
       AND dt_data_01310 IS NOT NULL
       AND st_tip_01310 <> 'X';

    -- LIMPANDO TABELA DE REFERENCIA DE VIRADA E HORARIOS
    IF v_limpa_horario AND v_limpa_atividade AND v_limpa_virada THEN
        DELETE FROM hs_tb_01315 a
         WHERE a.fk_01170 = p_id_funcionario
           AND a.dt_data BETWEEN v_data_inicial AND v_data_final;
    ELSE
        UPDATE hs_tb_01315 a
           SET fk_01140     = CASE WHEN v_limpa_horario   THEN NULL ELSE a.fk_01140     END,
               cd_atividade = CASE WHEN v_limpa_atividade THEN NULL ELSE a.cd_atividade END,
               dt_virada    = CASE WHEN v_limpa_virada    THEN NULL ELSE a.dt_virada    END
         WHERE a.fk_01170 = p_id_funcionario
           AND a.dt_data BETWEEN v_data_inicial AND v_data_final;

        DELETE FROM hs_tb_01315 a
         WHERE a.fk_01170 = p_id_funcionario
           AND a.dt_data BETWEEN v_data_inicial AND v_data_final
           AND a.fk_01140 IS NULL AND a.cd_atividade IS NULL AND a.dt_virada IS NULL;
    END IF;

    -- CONTROLE LOCALIZACAO ( VERIFICA O USO )
    IF EXISTS (SELECT 1 FROM hs_tb_01000 a WHERE a.ck_controlocalizacao_habilta = 1) THEN
        v_habilita_controlelocalizacao := true;
        v_control_local_sentido := (SELECT st_controlocalizacao_validacao FROM hs_tb_01000 LIMIT 1);
        IF v_limpa_inserido THEN
            DELETE FROM hs_tb_01314 a
             WHERE a.fk_id_tb_01170 = p_id_funcionario
               AND a.dt_data BETWEEN v_data_inicial AND v_data_final;
        END IF;
    ELSE
        v_habilita_controlelocalizacao := false;
    END IF;

    -- LACO DE REPETICAO PARA OS DIAS --
    WHILE v_total_dias <= datediff('day', v_data_inicial, v_data_final) LOOP
        v_dia_ts := dateadd('day', v_total_dias, v_data_inicial);
        v_dia    := date_trunc('day', v_dia_ts);

        v_id_horario          := 0;
        v_id_escala           := 0;
        v_id_horario_ponte    := 0;
        v_id_escala_ponte     := 0;
        v_horario_escala      := NULL;
        v_id_horario_anterior := NULL;

        -- HORARIO/ESCALA VINCULADO NA DATA (historico)
        SELECT CASE WHEN h.flg_tipo = 'H' THEN h.cd_hor_esc ELSE 0 END AS id_hor,
               CASE WHEN h.flg_tipo = 'E' THEN h.cd_hor_esc ELSE 0 END AS id_esc,
               h.flg_tipo
          INTO r
          FROM tv_calculo_001_horesc_trab h
         WHERE v_dia BETWEEN h.dt_inicial AND h.dt_final
         ORDER BY h.ord
         LIMIT 1;
        IF FOUND THEN
            v_id_horario     := r.id_hor;
            v_id_escala      := r.id_esc;
            v_horario_escala := r.flg_tipo;
        END IF;

        v_id_horario_ponte := v_id_horario;
        v_id_escala_ponte  := v_id_escala;

        IF v_id_horario = 0 AND v_id_escala = 0 THEN
            v_id_horario     := v_id_horario_ant;
            v_id_escala      := v_id_escala_ant;
            v_horario_escala := v_horario_escala_ant;
        END IF;

        -- FERIADO COMO DIA NORMAL (configuracao da escala)
        IF v_horario_fer_normal = 0 AND v_id_escala <> 0 THEN
            SELECT coalesce(ck_cons_fer_dia_normal, false) AS fer INTO r FROM hs_tb_01330 WHERE pk_id_tb_01330 = v_id_escala LIMIT 1;
            IF FOUND THEN v_horario_fer_normal := r.fer; END IF;
        END IF;

        -- "CONSIDERA PONTE COMO DIA NORMAL" / "CONSIDERA FALTA EM FERIADO"
        SELECT coalesce(ck_cons_ponte_compens, false) AS ponte, coalesce(ck_cons_falta_feriado, false) AS falta
          INTO r FROM hs_tb_01330 WHERE pk_id_tb_01330 = v_id_escala AND v_id_escala <> 0 LIMIT 1;
        IF FOUND THEN
            v_horario_ponte_normal    := r.ponte;
            v_considera_falta_feriado := r.falta;
        END IF;

        -- HORARIO DO DIA ANTERIOR (sempre em relacao a @DATA_INICIAL - 1, como no original)
        IF EXISTS (SELECT 1 FROM tv_calculo_001_bkp_01310 tbmarc
                   WHERE tbmarc.dt_data_01310::date = dateadd('day', -1, v_data_inicial)::date) THEN
            v_inserido_virada_ant := NULL;
            SELECT a.dt_virada INTO v_inserido_virada_ant
              FROM tv_calculo_001_bkp_01315 a
             WHERE a.dt_data::date = dateadd('day', -1, v_data_inicial)::date
               AND a.dt_virada IS NOT NULL
             ORDER BY a.seq LIMIT 1;

            SELECT tbmarc.cd_hor_01310 INTO v_id_horario_anterior
              FROM tv_calculo_001_bkp_01310 tbmarc
             WHERE tbmarc.dt_data_01310::date = dateadd('day', -1, v_data_inicial)::date
               AND tbmarc.cd_hor_01310 IS NOT NULL
             ORDER BY tbmarc.pk_id_01310 LIMIT 1;
        ELSE
            IF v_horario_escala = 'E' THEN
                v_horario_escala_tipo := return_horario_escala(v_id_escala, date_trunc('day', dateadd('day', -1, v_data_inicial)));
                SELECT a.cd_codigo INTO v_id_horario_anterior
                  FROM hs_tb_01140 a
                 WHERE a.pk_id_01140 = coalesce(nullif(trim(substring(v_horario_escala_tipo FROM 3 FOR len(v_horario_escala_tipo) - 2)), ''), '0')::int;
            ELSE
                SELECT a.cd_codigo INTO v_id_horario_anterior
                  FROM hs_tb_01140 a
                 WHERE a.pk_id_01140 = v_id_horario;
            END IF;
        END IF;

        -- LIMPA AS VARIAVEIS HORARIO
        v_horario_ent        := NULL;
        v_horario_int_sai    := NULL;
        v_horario_int_ent    := NULL;
        v_horario_sai        := NULL;
        v_inserido_virada    := NULL;
        v_inserido_horario   := NULL;
        v_inserido_atividade := NULL;

        -- OBTEM O DIA DA SEMANA
        v_dia_semana := datepart('dw', v_dia) - 1;

        -- INSERE OS X PARA CONTAGEM DOS DIAS, CASO O MESMO NAO EXISTA NA TABELA DE MARCACOES
        IF NOT EXISTS (SELECT 1 FROM tmp_calculo_001_hstb01310 a
                       WHERE a.dt_data_01310::date = v_dia::date
                         AND a.st_tip_01310 = 'X') THEN
            INSERT INTO hs_tb_01310 (fk_func_01170, dt_data_01310, cd_dsm_01310, st_tip_01310, id_parametro_dia)
            VALUES (p_id_funcionario, v_dia + interval '23:59:59', v_dia_semana, 'X', v_id_parametro);
        END IF;

        -- PROGRAMACAO DE HORARIOS
        v_id_horario_prog := NULL;
        SELECT a.fk_horario INTO v_id_horario_prog
          FROM hs_tb_02000 a
          JOIN hs_tb_02001 b ON b.fk_id_tb_02000 = a.pk_id_tb_02000 AND b.dt_data::date = v_dia::date
          JOIN hs_tb_02002 c ON c.fk_id_tb_02000 = a.pk_id_tb_02000 AND c.fk_id_tb_01170 = p_id_funcionario
         ORDER BY a.pk_id_tb_02000 DESC, b.pk_id_tb_02001 DESC, c.pk_id_tb_02002 DESC
         LIMIT 1;

        IF v_id_horario_prog IS NOT NULL THEN
            v_id_horario     := v_id_horario_prog;
            v_horario_escala := 'H';
        END IF;

        -- HORARIO / ATIVIDADE / VIRADA INSERIDOS
        -- (SELECT @v = ... fica com a ULTIMA linha; HS_TB_01315 e heap -> ORDER BY ctid DESC)
        SELECT a.fk_01140 INTO v_inserido_horario FROM hs_tb_01315 a
         WHERE a.fk_01170 = p_id_funcionario AND a.dt_data::date = v_dia::date AND a.fk_01140 IS NOT NULL ORDER BY a.ctid DESC LIMIT 1;
        SELECT a.cd_atividade INTO v_inserido_atividade FROM hs_tb_01315 a
         WHERE a.fk_01170 = p_id_funcionario AND a.dt_data::date = v_dia::date AND a.cd_atividade IS NOT NULL ORDER BY a.ctid DESC LIMIT 1;
        SELECT a.dt_virada INTO v_inserido_virada FROM hs_tb_01315 a
         WHERE a.fk_01170 = p_id_funcionario AND a.dt_data::date = v_dia::date AND a.dt_virada IS NOT NULL ORDER BY a.ctid DESC LIMIT 1;

        IF v_inserido_horario IS NULL THEN
            IF coalesce(v_id_horario_prog, 0) = 0 THEN
                IF v_horario_escala = 'E' THEN
                    v_tipo_escala := return_horario_escala(v_id_escala, v_dia_ts);
                    v_horario     := coalesce(nullif(trim(substring(v_tipo_escala FROM 3 FOR len(v_tipo_escala) - 2)), ''), '0')::int;
                    v_tipo_escala := substring(v_tipo_escala FROM 1 FOR 1);
                ELSE
                    v_horario := v_id_horario;
                END IF;
            ELSE
                v_horario := v_id_horario_prog;
            END IF;
        ELSE
            v_tipo_escala := 'T';
        END IF;

        -- HORARIO DO DIA DA SEMANA (7 blocos identicos no original, muda so o prefixo da coluna)
        v_pfx     := c_pfx[v_dia_semana + 1];
        v_pfx_ant := c_pfx[((v_dia_semana + 6) % 7) + 1];
        v_pk := CASE coalesce(v_inserido_horario, -1) WHEN -1 THEN v_horario ELSE v_inserido_horario END;

        SELECT * INTO r FROM calculo_001_aux_horario(v_pk, v_pfx, v_data_inicial, v_total_dias, v_inserido_virada);
        IF FOUND THEN
            v_cod_horario                 := r.o_cod;
            v_horario                     := r.o_pk;
            v_horario_minute_referencia   := r.o_minute_ref;
            v_horario_marcacao_referencia := r.o_marc_ref;
            v_horario_ent                 := r.o_ent;
            v_horario_int_sai             := r.o_int_sai;
            v_horario_int_ent             := r.o_int_ent;
            v_horario_sai                 := r.o_sai;
            v_hor_flex_sai_ref            := r.o_flex_sai;
            v_hor_flex_ret_ref            := r.o_flex_ret;
            v_virada_horario              := r.o_virada;
            v_hor_dsr                     := r.o_dsr;
            v_hor_compens                 := r.o_compens;
        END IF;

        IF v_id_alternativo_1 IS NOT NULL AND v_inserido_horario IS NULL THEN
            SELECT * INTO r FROM calculo_001_aux_horario(v_id_alternativo_1, v_pfx, v_data_inicial, v_total_dias, v_inserido_virada);
            IF FOUND THEN
                v_at1_cod_horario := r.o_cod; v_at1_minute_referencia := r.o_minute_ref; v_at1_marcacao_referencia := r.o_marc_ref;
                v_at1_horario_ent := r.o_ent; v_at1_horario_int_sai := r.o_int_sai; v_at1_horario_int_ent := r.o_int_ent;
                v_at1_horario_sai := r.o_sai; v_at1_flex_sai_ref := r.o_flex_sai; v_at1_flex_ret_ref := r.o_flex_ret;
                v_virada_alten_1 := r.o_virada; v_at1_dsr := r.o_dsr; v_at1_compens := r.o_compens;
            END IF;
        END IF;

        IF v_id_alternativo_2 IS NOT NULL AND v_inserido_horario IS NULL THEN
            SELECT * INTO r FROM calculo_001_aux_horario(v_id_alternativo_2, v_pfx, v_data_inicial, v_total_dias, v_inserido_virada);
            IF FOUND THEN
                v_at2_cod_horario := r.o_cod; v_at2_minute_referencia := r.o_minute_ref; v_at2_marcacao_referencia := r.o_marc_ref;
                v_at2_horario_ent := r.o_ent; v_at2_horario_int_sai := r.o_int_sai; v_at2_horario_int_ent := r.o_int_ent;
                v_at2_horario_sai := r.o_sai; v_at2_flex_sai_ref := r.o_flex_sai; v_at2_flex_ret_ref := r.o_flex_ret;
                v_virada_alten_2 := r.o_virada; v_at2_dsr := r.o_dsr; v_at2_compens := r.o_compens;
            END IF;
        END IF;

        IF v_id_alternativo_3 IS NOT NULL AND v_inserido_horario IS NULL THEN
            SELECT * INTO r FROM calculo_001_aux_horario(v_id_alternativo_3, v_pfx, v_data_inicial, v_total_dias, v_inserido_virada);
            IF FOUND THEN
                v_at3_cod_horario := r.o_cod; v_at3_minute_referencia := r.o_minute_ref; v_at3_marcacao_referencia := r.o_marc_ref;
                v_at3_horario_ent := r.o_ent; v_at3_horario_int_sai := r.o_int_sai; v_at3_horario_int_ent := r.o_int_ent;
                v_at3_horario_sai := r.o_sai; v_at3_flex_sai_ref := r.o_flex_sai; v_at3_flex_ret_ref := r.o_flex_ret;
                v_virada_alten_3 := r.o_virada; v_at3_dsr := r.o_dsr; v_at3_compens := r.o_compens;
            END IF;
        END IF;

        -- VIRADA INICIAL (1a vez): virada do dia da semana anterior do horario do dia anterior
        IF v_virada_inicial = c_1760 THEN
            IF v_inserido_virada_ant IS NULL THEN
                SELECT calculo_001_aux_hr(v_data_inicial,
                                          (to_jsonb(tbhor)->>('cd_'||v_pfx_ant||'_virada_referencia'))::int + -1,
                                          (to_jsonb(tbhor)->>('cd_'||v_pfx_ant||'_virada'))::int)
                  INTO v_tmp_ts
                  FROM hs_tb_01140 tbhor
                 WHERE tbhor.cd_codigo = v_id_horario_anterior
                   AND tbhor.ck_excluido = 0
                 ORDER BY tbhor.pk_id_01140 DESC
                 LIMIT 1;
                IF FOUND THEN v_virada_inicial := v_tmp_ts; END IF;
            ELSE
                v_virada_inicial := v_inserido_virada_ant;
            END IF;
        END IF;

        -- GARANTINDO INTEGRIDADE DA VIRADA
        v_virada_inicial := dateadd('minute', 1, v_virada_inicial);

        -- VALIDANDO A SITUACAO DO FUNCIONARIO ( DESLIGADO )
        IF NOT v_validado THEN
            IF EXISTS (SELECT 1 FROM hs_tb_01171 tb_sit WHERE tb_sit.fk_func_tb_01171 = p_id_funcionario
                         AND tb_sit.ck_excl_01171 = 0 AND tb_sit.ds_sitac_tb_01171 = 'Desligado'
                         AND tb_sit.cd_hate_tb_01171 <= v_dia_ts) THEN
                v_validado := true;
                CALL calculo_001_aux_atualiza(p_id_funcionario, v_dia, v_virada_inicial, v_virada_horario, 4, v_cod_horario, v_dia_semana);
                v_virada_inicial := v_virada_horario;
            END IF;
        END IF;

        -- VALIDANDO A SITUACAO DO FUNCIONARIO ( AFASTADO )
        IF NOT v_validado THEN
            IF EXISTS (SELECT 1 FROM hs_tb_01171 tb_sit WHERE tb_sit.fk_func_tb_01171 = p_id_funcionario
                         AND tb_sit.ck_excl_01171 = 0 AND tb_sit.ds_sitac_tb_01171 = 'Afastado'
                         AND ((tb_sit.cd_hde_tb_01171 <= v_dia_ts AND tb_sit.cd_hate_tb_01171 >= v_dia_ts)
                           OR (tb_sit.cd_hde_tb_01171 <= v_dia_ts AND tb_sit.cd_hate_tb_01171 IS NULL))) THEN
                v_validado := true;
                CALL calculo_001_aux_atualiza(p_id_funcionario, v_dia, v_virada_inicial, v_virada_horario, 3, v_cod_horario, v_dia_semana);
                v_virada_inicial := v_virada_horario;
                CALL calculo_001_aux_fm(p_id_funcionario, dateadd('minute', 1, dateadd('day', -1, v_virada_inicial)), v_virada_horario,
                                        v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai,
                                        v_data_inicial, v_total_dias, v_virada_inicial, v_hor_flex_sai_ref, v_hor_flex_ret_ref);
            END IF;
        END IF;

        -- VALIDANDO A SITUACAO DO FUNCIONARIO ( FERIAS )
        IF NOT v_validado THEN
            IF EXISTS (SELECT 1 FROM hs_tb_01171 tb_sit WHERE tb_sit.fk_func_tb_01171 = p_id_funcionario
                         AND tb_sit.ck_excl_01171 = 0 AND tb_sit.ds_sitac_tb_01171 = 'Férias'
                         AND tb_sit.cd_hde_tb_01171 <= v_dia_ts AND tb_sit.cd_hate_tb_01171 >= v_dia_ts) THEN
                v_validado := true;
                CALL calculo_001_aux_atualiza(p_id_funcionario, v_dia, v_virada_inicial, v_virada_horario, 2, v_cod_horario, v_dia_semana);
                v_virada_inicial := v_virada_horario;
                CALL calculo_001_aux_fm(p_id_funcionario, dateadd('minute', 1, dateadd('day', -1, v_virada_inicial)), v_virada_horario,
                                        v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai,
                                        v_data_inicial, v_total_dias, v_virada_inicial, v_hor_flex_sai_ref, v_hor_flex_ret_ref);
            END IF;
        END IF;

        -- VALIDANDO A SITUACAO DO FUNCIONARIO ( LICENCA MATERNIDADE )
        IF NOT v_validado THEN
            IF EXISTS (SELECT 1 FROM hs_tb_01171 tb_sit WHERE tb_sit.fk_func_tb_01171 = p_id_funcionario
                         AND tb_sit.ck_excl_01171 = 0 AND tb_sit.ds_sitac_tb_01171 = 'Auxilio Maternidade'
                         AND tb_sit.cd_hde_tb_01171 <= v_dia_ts AND tb_sit.cd_hate_tb_01171 >= v_dia_ts) THEN
                v_validado := true;
                CALL calculo_001_aux_atualiza(p_id_funcionario, v_dia, v_virada_inicial, v_virada_horario, 11, v_cod_horario, v_dia_semana);
                v_virada_inicial := v_virada_horario;
                CALL calculo_001_aux_fm(p_id_funcionario, dateadd('minute', 1, dateadd('day', -1, v_virada_inicial)), v_virada_horario,
                                        v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai,
                                        v_data_inicial, v_total_dias, v_virada_inicial, v_hor_flex_sai_ref, v_hor_flex_ret_ref);
            END IF;
        END IF;

        -- ------------------------------------------ CALCULOS ------------------------------------------
        IF coalesce(v_id_horario_prog, 0) = 0 AND v_inserido_horario IS NULL THEN
            -- VALIDANDO HORARIO ALTERNATIVOS --
            IF (v_id_alternativo_1 IS NOT NULL OR v_id_alternativo_2 IS NOT NULL OR v_id_alternativo_3 IS NOT NULL) THEN
                DELETE FROM tv_calculo_001_check_alt;
                v_virada_0000 := false;
                v_virada_2359 := false;
                v_alt := ARRAY[v_horario_minute_referencia, v_at1_minute_referencia, v_at2_minute_referencia, v_at3_minute_referencia];

                IF EXISTS (SELECT 1 FROM unnest(v_alt) h WHERE h IS NOT NULL AND h <= 60) THEN v_virada_0000 := true; END IF;
                IF EXISTS (SELECT 1 FROM unnest(v_alt) h WHERE h IS NOT NULL AND h >= 1380) THEN v_virada_2359 := true; END IF;

                IF NOT v_virada_0000 AND NOT v_virada_2359 THEN
                    v_virada_alternativo := v_dia + interval '23:59:59';
                END IF;
                IF v_virada_0000 AND v_virada_2359 THEN
                    v_virada_alternativo := v_dia + interval '23:59:59';
                END IF;
                IF v_virada_0000 AND NOT v_virada_2359 THEN
                    v_virada_alternativo := (SELECT dateadd('minute', min(h) - 60, v_dia + interval '23:59:59')
                                             FROM unnest(v_alt) h WHERE h IS NOT NULL AND h <= 60);
                END IF;
                IF NOT v_virada_0000 AND v_virada_2359 THEN
                    v_virada_alternativo := (SELECT dateadd('minute', 60 - (1439 - max(h)), v_dia + interval '23:59:59')
                                             FROM unnest(v_alt) h WHERE h IS NOT NULL AND h >= 1380);
                END IF;

                -- OBTEM O PRIMEIRO REGISTRO DO DIA --
                v_primeiro_registro_alt := NULL;
                SELECT tb_marc.dt_dtm_01310 INTO v_primeiro_registro_alt
                  FROM hs_tb_01310 tb_marc
                 WHERE tb_marc.dt_dtm_01310 BETWEEN v_virada_inicial AND v_virada_alternativo
                   AND tb_marc.fk_func_01170 = p_id_funcionario
                   AND tb_marc.ck_excl_01310 = 0
                   AND tb_marc.st_tip_01310 NOT IN ('X', 'D', 'P')
                 ORDER BY tb_marc.dt_dtm_01310
                 LIMIT 1;

                IF v_primeiro_registro_alt IS NOT NULL THEN
                    -- diferenca so pela hora do dia (CONVERT(VARCHAR, x, 108))
                    INSERT INTO tv_calculo_001_check_alt (diferenca_tempo, codigo_alternativo, entrada, saida_intervalo, volta_intervalo, saida, virada, dsr, conpensado)
                    VALUES (datediff('minute', timestamp '1900-01-01' + v_primeiro_registro_alt::time, timestamp '1900-01-01' + v_horario_marcacao_referencia::time),
                            v_cod_horario, v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai, v_virada_horario, v_hor_dsr, v_hor_compens);
                    IF v_id_alternativo_1 IS NOT NULL AND v_at1_minute_referencia IS NOT NULL THEN
                        INSERT INTO tv_calculo_001_check_alt (diferenca_tempo, codigo_alternativo, entrada, saida_intervalo, volta_intervalo, saida, virada, dsr, conpensado)
                        VALUES (datediff('minute', timestamp '1900-01-01' + v_primeiro_registro_alt::time, timestamp '1900-01-01' + v_at1_marcacao_referencia::time),
                                v_at1_cod_horario, v_at1_horario_ent, v_at1_horario_int_sai, v_at1_horario_int_ent, v_at1_horario_sai, v_virada_alten_1, v_at1_dsr, v_at1_compens);
                    END IF;
                    IF v_id_alternativo_2 IS NOT NULL AND v_at2_minute_referencia IS NOT NULL THEN
                        INSERT INTO tv_calculo_001_check_alt (diferenca_tempo, codigo_alternativo, entrada, saida_intervalo, volta_intervalo, saida, virada, dsr, conpensado)
                        VALUES (datediff('minute', timestamp '1900-01-01' + v_primeiro_registro_alt::time, timestamp '1900-01-01' + v_at2_marcacao_referencia::time),
                                v_at2_cod_horario, v_at2_horario_ent, v_at2_horario_int_sai, v_at2_horario_int_ent, v_at2_horario_sai, v_virada_alten_2, v_at2_dsr, v_at2_compens);
                    END IF;
                    IF v_id_alternativo_3 IS NOT NULL AND v_at3_minute_referencia IS NOT NULL THEN
                        INSERT INTO tv_calculo_001_check_alt (diferenca_tempo, codigo_alternativo, entrada, saida_intervalo, volta_intervalo, saida, virada, dsr, conpensado)
                        VALUES (datediff('minute', timestamp '1900-01-01' + v_primeiro_registro_alt::time, timestamp '1900-01-01' + v_at3_marcacao_referencia::time),
                                v_at3_cod_horario, v_at3_horario_ent, v_at3_horario_int_sai, v_at3_horario_int_ent, v_at3_horario_sai, v_virada_alten_3, v_at3_dsr, v_at3_compens);
                    END IF;
                    -- diferenca com data e hora
                    INSERT INTO tv_calculo_001_check_alt (diferenca_tempo, codigo_alternativo, entrada, saida_intervalo, volta_intervalo, saida, virada, dsr, conpensado)
                    VALUES (datediff('minute', v_primeiro_registro_alt, v_horario_marcacao_referencia),
                            v_cod_horario, v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai, v_virada_horario, v_hor_dsr, v_hor_compens);
                    IF v_id_alternativo_1 IS NOT NULL AND v_at1_minute_referencia IS NOT NULL THEN
                        INSERT INTO tv_calculo_001_check_alt (diferenca_tempo, codigo_alternativo, entrada, saida_intervalo, volta_intervalo, saida, virada, dsr, conpensado)
                        VALUES (datediff('minute', v_primeiro_registro_alt, v_at1_marcacao_referencia),
                                v_at1_cod_horario, v_at1_horario_ent, v_at1_horario_int_sai, v_at1_horario_int_ent, v_at1_horario_sai, v_virada_alten_1, v_at1_dsr, v_at1_compens);
                    END IF;
                    IF v_id_alternativo_2 IS NOT NULL AND v_at2_minute_referencia IS NOT NULL THEN
                        INSERT INTO tv_calculo_001_check_alt (diferenca_tempo, codigo_alternativo, entrada, saida_intervalo, volta_intervalo, saida, virada, dsr, conpensado)
                        VALUES (datediff('minute', v_primeiro_registro_alt, v_at2_marcacao_referencia),
                                v_at2_cod_horario, v_at2_horario_ent, v_at2_horario_int_sai, v_at2_horario_int_ent, v_at2_horario_sai, v_virada_alten_2, v_at2_dsr, v_at2_compens);
                    END IF;
                    IF v_id_alternativo_3 IS NOT NULL AND v_at3_minute_referencia IS NOT NULL THEN
                        INSERT INTO tv_calculo_001_check_alt (diferenca_tempo, codigo_alternativo, entrada, saida_intervalo, volta_intervalo, saida, virada, dsr, conpensado)
                        VALUES (datediff('minute', v_primeiro_registro_alt, v_at3_marcacao_referencia),
                                v_at3_cod_horario, v_at3_horario_ent, v_at3_horario_int_sai, v_at3_horario_int_ent, v_at3_horario_sai, v_virada_alten_3, v_at3_dsr, v_at3_compens);
                    END IF;

                    UPDATE tv_calculo_001_check_alt SET diferenca_tempo = abs(diferenca_tempo);

                    SELECT a.codigo_alternativo, a.entrada, a.saida_intervalo, a.volta_intervalo, a.saida, a.virada, a.dsr, a.conpensado
                      INTO r
                      FROM tv_calculo_001_check_alt a
                     WHERE a.diferenca_tempo IS NOT NULL
                     ORDER BY a.diferenca_tempo, a.seq
                     LIMIT 1;
                    IF FOUND THEN
                        v_cod_horario     := r.codigo_alternativo;
                        v_horario_ent     := r.entrada;
                        v_horario_int_sai := r.saida_intervalo;
                        v_horario_int_ent := r.volta_intervalo;
                        v_horario_sai     := r.saida;
                        v_virada_horario  := r.virada;
                        v_hor_dsr         := r.dsr;
                        v_hor_compens     := r.conpensado;
                    END IF;
                ELSE
                    v_virada_horario := dateadd('minute', -1, v_virada_inicial);
                END IF;
            END IF;
        END IF;

        -- [Ajuste 040] RETORNO DA REFEICAO E SAIDA = 00:00 -> NULOS
        IF to_char(v_horario_int_ent, 'HH24MI')::int = to_char(v_horario_sai, 'HH24MI')::int
           AND to_char(v_horario_int_ent, 'HH24MI')::int = 0
           AND to_char(v_horario_sai, 'HH24MI')::int = 0 THEN
            v_horario_int_ent := NULL;
            v_horario_sai     := NULL;
        END IF;

        -- VALIDANDO LANCAMENTO DE FOLGA
        IF NOT v_validado THEN
            IF EXISTS (SELECT 1 FROM hs_tb_01324 tbfol WHERE tbfol.dt_folg_tb_01324::date = v_dia::date
                         AND tbfol.fk_id_tb_01170 = p_id_funcionario) THEN
                v_validado := true;
                IF v_preassinalado_ref = 1 THEN
                    CALL alinhamento_carrega_preassinalado(p_id_funcionario, v_data_inicial, v_total_dias, v_virada_inicial, v_virada_horario,
                                                           v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai, v_cod_horario);
                END IF;
                CALL calculo_001_aux_fm(p_id_funcionario, v_virada_inicial, v_virada_horario,
                                        v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai,
                                        v_data_inicial, v_total_dias, v_virada_inicial, v_hor_flex_sai_ref, v_hor_flex_ret_ref);
                CALL calculo_001_aux_atualiza(p_id_funcionario, v_dia, v_virada_inicial, v_virada_horario, 5, v_cod_horario, v_dia_semana);
                v_virada_inicial := v_virada_horario;
            END IF;
        END IF;

        -- VALIDANDO O CALENDARIO
        IF NOT v_validado THEN
            v_calendario := '';
            SELECT tbcal.st_tpf_01131 INTO r
              FROM hs_tb_01131 tbcal
             WHERE tbcal.cd_cod_01131 = v_id_calendario
               AND ((tbcal.dt_dtf_01131::date = v_dia::date AND tbcal.st_rpf_01131 = 'N')
                 OR (to_char(tbcal.dt_dtf_01131, 'DD/MM') = to_char(v_dia, 'DD/MM') AND tbcal.st_rpf_01131 = 'S'))
             ORDER BY tbcal.ctid DESC   -- SELECT @v = ... fica com a ULTIMA linha (tabela heap: ordem de insercao)
             LIMIT 1;
            IF FOUND THEN v_calendario := r.st_tpf_01131; END IF;

            -- TROCA DE FERIADO CONFORME CADASTRO DE PONTES REALIZADAS NO CALENDARIO
            DELETE FROM tv_calculo_001_pontes;
            IF v_id_escala <> 0 THEN
                IF v_id_escala_ponte <> 0 THEN
                    INSERT INTO tv_calculo_001_pontes (dia_normal, dia_feriado)
                    SELECT gp.dt_orig_calend::timestamp, gp.dt_dest_calend::timestamp
                    FROM hs_tb_01330 e
                    JOIN grupo_trabalho gt ON gt.id = e.fk_grp_trabalho
                    JOIN grupo_ponte gp ON gp.fk_grupo_trab = gt.id AND gp.ck_inativo = 0
                         AND gp.dt_orig_calend::timestamp BETWEEN dateadd('day', -v_periodo_ant, v_data_inicial) AND dateadd('day', v_periodo_ant, v_data_final)
                    JOIN hs_tb_01170 f ON f.pk_id_hs_tb_01170 = p_id_funcionario
                    JOIN tv_calculo_001_horesc_trab ht ON ht.fk_funcionario = f.pk_id_hs_tb_01170 AND ht.cd_hor_esc = e.pk_id_tb_01330 AND ht.flg_tipo = 'E'
                    WHERE e.pk_id_tb_01330 = v_id_escala_ponte
                      AND gp.fk_calendario = v_id_calendario
                    GROUP BY gp.dt_orig_calend::timestamp, gp.dt_dest_calend::timestamp;
                ELSE
                    INSERT INTO tv_calculo_001_pontes (dia_normal, dia_feriado)
                    SELECT gp.dt_orig_calend::timestamp, gp.dt_dest_calend::timestamp
                    FROM hs_tb_01330 e
                    JOIN grupo_trabalho gt ON gt.id = e.fk_grp_trabalho
                    JOIN grupo_ponte gp ON gp.fk_grupo_trab = gt.id AND gp.ck_inativo = 0
                         AND gp.dt_orig_calend::timestamp BETWEEN dateadd('day', -v_periodo_ant, v_data_inicial) AND dateadd('day', v_periodo_ant, v_data_final)
                    JOIN hs_tb_01170 f ON f.pk_id_hs_tb_01170 = p_id_funcionario
                    WHERE e.pk_id_tb_01330 = v_id_escala
                      AND gp.fk_calendario = v_id_calendario
                    GROUP BY gp.dt_orig_calend::timestamp, gp.dt_dest_calend::timestamp;
                END IF;
            ELSE
                IF v_id_horario_ponte <> 0 THEN
                    INSERT INTO tv_calculo_001_pontes (dia_normal, dia_feriado)
                    SELECT gp.dt_orig_calend::timestamp, gp.dt_dest_calend::timestamp
                    FROM hs_tb_01140 h
                    JOIN grupo_trabalho gt ON gt.id = h.fk_grp_trabalho
                    JOIN grupo_ponte gp ON gp.fk_grupo_trab = gt.id AND gp.ck_inativo = 0
                         AND gp.dt_orig_calend::timestamp BETWEEN dateadd('day', -v_periodo_ant, v_data_inicial) AND dateadd('day', v_periodo_ant, v_data_final)
                    JOIN hs_tb_01170 f ON f.pk_id_hs_tb_01170 = p_id_funcionario
                    JOIN tv_calculo_001_horesc_trab ht ON ht.fk_funcionario = f.pk_id_hs_tb_01170 AND ht.cd_hor_esc = h.pk_id_01140 AND ht.flg_tipo = 'H'
                    WHERE h.pk_id_01140 = v_id_horario_ponte
                      AND gp.fk_calendario = v_id_calendario
                    GROUP BY gp.dt_orig_calend::timestamp, gp.dt_dest_calend::timestamp;
                ELSE
                    INSERT INTO tv_calculo_001_pontes (dia_normal, dia_feriado)
                    SELECT gp.dt_orig_calend::timestamp, gp.dt_dest_calend::timestamp
                    FROM hs_tb_01140 h
                    JOIN grupo_trabalho gt ON gt.id = h.fk_grp_trabalho
                    JOIN grupo_ponte gp ON gp.fk_grupo_trab = gt.id AND gp.ck_inativo = 0
                         AND gp.dt_orig_calend::timestamp BETWEEN dateadd('day', -v_periodo_ant, v_data_inicial) AND dateadd('day', v_periodo_ant, v_data_final)
                    JOIN hs_tb_01170 f ON f.pk_id_hs_tb_01170 = p_id_funcionario
                    WHERE h.pk_id_01140 = v_id_horario
                      AND gp.fk_calendario = v_id_calendario
                    GROUP BY gp.dt_orig_calend::timestamp, gp.dt_dest_calend::timestamp;
                END IF;
            END IF;

            IF (SELECT count(*) FROM tv_calculo_001_pontes) > 0 THEN
                IF EXISTS (SELECT 1 FROM tv_calculo_001_pontes WHERE dia_normal = v_dia) THEN
                    v_calendario := '';
                END IF;
                IF EXISTS (SELECT 1 FROM tv_calculo_001_pontes WHERE dia_feriado = v_dia) THEN
                    v_calendario := 'F';
                END IF;
            END IF;

            -- CASO SEJA ( FERIADO )
            IF v_calendario = 'F' AND coalesce(v_horario_fer_normal, false) = false THEN
                v_validado := true;
                v_ativa_feriado := true;   /* AJUSTE[039] */
                IF v_preassinalado_ref = 1 THEN
                    CALL alinhamento_carrega_preassinalado(p_id_funcionario, v_data_inicial, v_total_dias, v_virada_inicial, v_virada_horario,
                                                           v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai, v_cod_horario);
                END IF;
                CALL calculo_001_aux_fm(p_id_funcionario, v_virada_inicial, v_virada_horario,
                                        v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai,
                                        v_data_inicial, v_total_dias, v_virada_inicial, v_hor_flex_sai_ref, v_hor_flex_ret_ref);
                CALL calculo_001_aux_atualiza(p_id_funcionario, v_dia, v_virada_inicial, v_virada_horario, 9, v_cod_horario, v_dia_semana);
                v_virada_inicial := v_virada_horario;
            END IF;

            -- ALIMENTA A TABELA PARA CHECAGEM DE REGISTROS EXISTENTES
            DELETE FROM count_marc;
            INSERT INTO count_marc (marc)
            SELECT tb_marc.dt_dtm_01310 FROM hs_tb_01310 tb_marc
            WHERE tb_marc.dt_dtm_01310 BETWEEN v_virada_inicial AND v_virada_horario
              AND tb_marc.fk_func_01170 = p_id_funcionario
              AND tb_marc.ck_excl_01310 = 0
              AND tb_marc.st_tip_01310 NOT IN ('X', 'D', 'F');

            -- CASO SEJA ( PONTE ) E DIA CONSIDERADO NORMAL E SEM MARCACOES -> PONTE
            IF v_calendario = 'P' AND coalesce(v_horario_ponte_normal, false) = true AND (SELECT count(*) FROM count_marc) = 0 THEN
                v_validado := true;
                IF v_preassinalado_ref = 1 THEN
                    CALL alinhamento_carrega_preassinalado(p_id_funcionario, v_data_inicial, v_total_dias, v_virada_inicial, v_virada_horario,
                                                           v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai, v_cod_horario);
                END IF;
                CALL calculo_001_aux_fm(p_id_funcionario, v_virada_inicial, v_virada_horario,
                                        v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai,
                                        v_data_inicial, v_total_dias, v_virada_inicial, v_hor_flex_sai_ref, v_hor_flex_ret_ref);
                CALL calculo_001_aux_atualiza(p_id_funcionario, v_dia, v_virada_inicial, v_virada_horario, 7, v_cod_horario, v_dia_semana);
                v_virada_inicial := v_virada_horario;
            ELSE
                -- CASO SEJA ( PONTE ) E NAO SEJA CONSIDERADO COMO NORMAL -> PONTE
                IF v_calendario = 'P' AND coalesce(v_horario_ponte_normal, false) = false THEN
                    v_validado := true;
                    IF v_preassinalado_ref = 1 THEN
                        CALL alinhamento_carrega_preassinalado(p_id_funcionario, v_data_inicial, v_total_dias, v_virada_inicial, v_virada_horario,
                                                               v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai, v_cod_horario);
                    END IF;
                    CALL calculo_001_aux_fm(p_id_funcionario, v_virada_inicial, v_virada_horario,
                                            v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai,
                                            v_data_inicial, v_total_dias, v_virada_inicial, v_hor_flex_sai_ref, v_hor_flex_ret_ref);
                    CALL calculo_001_aux_atualiza(p_id_funcionario, v_dia, v_virada_inicial, v_virada_horario, 7, v_cod_horario, v_dia_semana);
                    v_virada_inicial := v_virada_horario;
                END IF;
            END IF;

            -- CASO SEJA ( COMPENSADO )
            IF v_calendario = 'C' THEN
                v_validado := true;
                IF v_preassinalado_ref = 1 THEN
                    CALL alinhamento_carrega_preassinalado(p_id_funcionario, v_data_inicial, v_total_dias, v_virada_inicial, v_virada_horario,
                                                           v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai, v_cod_horario);
                END IF;
                CALL calculo_001_aux_fm(p_id_funcionario, v_virada_inicial, v_virada_horario,
                                        v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai,
                                        v_data_inicial, v_total_dias, v_virada_inicial, v_hor_flex_sai_ref, v_hor_flex_ret_ref);
                CALL calculo_001_aux_atualiza(p_id_funcionario, v_dia, v_virada_inicial, v_virada_horario, 10, v_cod_horario, v_dia_semana);
                v_virada_inicial := v_virada_horario;
            END IF;
        END IF;

        -- VALIDANDO CICLO DE FOLGA
        IF NOT v_validado THEN
            IF EXISTS (SELECT 1 FROM hs_tb_01173 a WHERE a.fk_id_tb_01170 = p_id_funcionario
                         AND a.dt_data::date = v_dia::date AND a.st_tipo = 'F' AND a.dt_exclusao IS NULL) THEN
                v_validado := true;
                IF v_preassinalado_ref = 1 THEN
                    CALL alinhamento_carrega_preassinalado(p_id_funcionario, v_data_inicial, v_total_dias, v_virada_inicial, v_virada_horario,
                                                           v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai, v_cod_horario);
                END IF;
                CALL calculo_001_aux_fm(p_id_funcionario, v_virada_inicial, v_virada_horario,
                                        v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai,
                                        v_data_inicial, v_total_dias, v_virada_inicial, v_hor_flex_sai_ref, v_hor_flex_ret_ref);
                CALL calculo_001_aux_atualiza(p_id_funcionario, v_dia, v_virada_inicial, v_virada_horario, 5, v_cod_horario, v_dia_semana);
                v_virada_inicial := v_virada_horario;
            END IF;
        END IF;

        -- VALIDANDO CICLO DE DESCANSO
        IF NOT v_validado THEN
            IF EXISTS (SELECT 1 FROM hs_tb_01173 a WHERE a.fk_id_tb_01170 = p_id_funcionario
                         AND a.dt_data::date = v_dia::date AND a.st_tipo = 'D' AND a.dt_exclusao IS NULL) THEN
                v_validado := true;
                IF v_preassinalado_ref = 1 THEN
                    CALL alinhamento_carrega_preassinalado(p_id_funcionario, v_data_inicial, v_total_dias, v_virada_inicial, v_virada_horario,
                                                           v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai, v_cod_horario);
                END IF;
                CALL calculo_001_aux_fm(p_id_funcionario, v_virada_inicial, v_virada_horario,
                                        v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai,
                                        v_data_inicial, v_total_dias, v_virada_inicial, v_hor_flex_sai_ref, v_hor_flex_ret_ref);
                CALL calculo_001_aux_atualiza(p_id_funcionario, v_dia, v_virada_inicial, v_virada_horario, 8, v_cod_horario, v_dia_semana);
                v_virada_inicial := v_virada_horario;
            END IF;
        END IF;

        -- VALIDANDO HORARIO/ESCALA/ALTERNATIVO
        IF (NOT v_validado OR (v_tipo_escala = 'F' AND v_validado AND v_ativa_feriado AND v_considera_falta_feriado)) THEN  /* AJUSTE[039] */
            IF (v_horario_escala = 'H' OR v_tipo_escala = 'T') THEN
                -- dias extras de DSR e de Compensado (bit por dia da semana) do horário em uso: o principal ou o alternativo escolhido
                SELECT coalesce(h.cd_dsr_extra, 0), coalesce(h.cd_compensado_extra, 0)
                  INTO v_hor_dsr_extra, v_hor_compens_extra
                  FROM hs_tb_01140 h
                 WHERE h.cd_codigo = v_cod_horario
                   AND h.pk_id_01140 IN (v_horario, v_id_alternativo_1, v_id_alternativo_2, v_id_alternativo_3)
                 ORDER BY (h.pk_id_01140 = v_horario) DESC
                 LIMIT 1;
                v_hor_dsr_extra     := coalesce(v_hor_dsr_extra, 0);
                v_hor_compens_extra := coalesce(v_hor_compens_extra, 0);

                -- VALIDA NO HORARIO PRINCIPAL COMPENSADO
                IF ((datepart('dw', v_dia_ts) - 1) = v_hor_compens
                    OR (v_hor_compens_extra >> ((datepart('dw', v_dia_ts) - 1)::int)) & 1 = 1) AND NOT v_validado THEN
                    v_validado := true;
                    DELETE FROM count_marc;
                    INSERT INTO count_marc (marc)
                    SELECT tb_marc.dt_dtm_01310 FROM hs_tb_01310 tb_marc
                    WHERE tb_marc.dt_dtm_01310 BETWEEN v_virada_inicial AND v_virada_horario
                      AND tb_marc.fk_func_01170 = p_id_funcionario
                      AND tb_marc.ck_excl_01310 = 0
                      AND tb_marc.st_tip_01310 NOT IN ('X', 'D', 'F');
                    IF (SELECT count(*) % 2 FROM count_marc) <> 0 THEN
                        INSERT INTO hs_tb_01310 (fk_func_01170, dt_data_01310, cd_dsm_01310, st_tip_01310, dt_dtm_01310)
                        SELECT p_id_funcionario, v_dia, datepart('dw', v_dia) - 1, 'F', dateadd('minute', 1, max(marc))
                        FROM count_marc GROUP BY marc ORDER BY marc DESC LIMIT 1;
                    END IF;
                    CALL calculo_001_aux_atualiza(p_id_funcionario, v_dia, v_virada_inicial, v_virada_horario,
                                                  coalesce(v_inserido_atividade, 6), v_cod_horario, v_dia_semana);
                    v_virada_inicial := v_virada_horario;
                END IF;

                -- VALIDA NO HORARIO PRINCIPAL DSR
                IF ((datepart('dw', v_dia_ts) - 1) = v_hor_dsr
                    OR (v_hor_dsr_extra >> ((datepart('dw', v_dia_ts) - 1)::int)) & 1 = 1) AND NOT v_validado THEN
                    v_validado := true;
                    DELETE FROM count_marc;
                    INSERT INTO count_marc (marc)
                    SELECT tb_marc.dt_dtm_01310 FROM hs_tb_01310 tb_marc
                    WHERE tb_marc.dt_dtm_01310 BETWEEN v_virada_inicial AND v_virada_horario
                      AND tb_marc.fk_func_01170 = p_id_funcionario
                      AND tb_marc.ck_excl_01310 = 0
                      AND tb_marc.st_tip_01310 NOT IN ('X', 'D', 'F');
                    IF (SELECT count(*) % 2 FROM count_marc) <> 0 THEN
                        INSERT INTO hs_tb_01310 (fk_func_01170, dt_data_01310, cd_dsm_01310, st_tip_01310, dt_dtm_01310)
                        SELECT p_id_funcionario, v_dia, datepart('dw', v_dia) - 1, 'F', dateadd('minute', 1, max(marc))
                        FROM count_marc GROUP BY marc ORDER BY marc DESC LIMIT 1;
                    END IF;
                    CALL calculo_001_aux_atualiza(p_id_funcionario, v_dia, v_virada_inicial, v_virada_horario,
                                                  coalesce(v_inserido_atividade, 5), v_cod_horario, v_dia_semana);
                    v_virada_inicial := v_virada_horario;
                END IF;

                -- HORARIO NORMAL
                IF NOT v_validado THEN
                    v_validado := true;
                    IF v_preassinalado_ref = 1 THEN
                        CALL alinhamento_carrega_preassinalado(p_id_funcionario, v_data_inicial, v_total_dias, v_virada_inicial, v_virada_horario,
                                                               v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai, v_cod_horario);
                    END IF;
                    CALL calculo_001_aux_fm(p_id_funcionario, v_virada_inicial, v_virada_horario,
                                            v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai,
                                            v_data_inicial, v_total_dias, v_virada_inicial, v_hor_flex_sai_ref, v_hor_flex_ret_ref);
                    CALL calculo_001_aux_atualiza(p_id_funcionario, v_dia, v_virada_inicial, v_virada_horario,
                                                  coalesce(v_inserido_atividade, 1), v_cod_horario, v_dia_semana);
                    v_virada_inicial := v_virada_horario;
                END IF;
            ELSE
                -- CASO SEJA ESCALA E SEJA FOLGA
                IF (v_tipo_escala = 'F' AND NOT v_validado OR (v_tipo_escala = 'F' AND v_validado AND v_ativa_feriado AND v_considera_falta_feriado)) THEN  /* AJUSTE[039] */
                    v_validado := true;
                    CALL calculo_001_aux_fm(p_id_funcionario, v_virada_inicial, v_virada_horario,
                                            v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai,
                                            v_data_inicial, v_total_dias, v_virada_inicial, v_hor_flex_sai_ref, v_hor_flex_ret_ref);
                    CALL calculo_001_aux_atualiza(p_id_funcionario, v_dia, v_virada_inicial, v_virada_horario,
                                                  coalesce(v_inserido_atividade, 5), v_cod_horario, v_dia_semana);
                    v_virada_inicial := v_virada_horario;
                END IF;

                -- CASO SEJA ESCALA E SEJA DESCANSO
                IF v_tipo_escala = 'D' AND NOT v_validado THEN
                    v_validado := true;
                    CALL calculo_001_aux_fm(p_id_funcionario, v_virada_inicial, v_virada_horario,
                                            v_horario_ent, v_horario_int_sai, v_horario_int_ent, v_horario_sai,
                                            v_data_inicial, v_total_dias, v_virada_inicial, v_hor_flex_sai_ref, v_hor_flex_ret_ref);
                    CALL calculo_001_aux_atualiza(p_id_funcionario, v_dia, v_virada_inicial, v_virada_horario,
                                                  coalesce(v_inserido_atividade, 8), v_cod_horario, v_dia_semana);
                    v_virada_inicial := v_virada_horario;
                END IF;
            END IF;
        END IF;

        -- CONTROLE LOCALIZACAO ( INSERE AS DATAS )
        IF v_habilita_controlelocalizacao THEN
            v_hor_ref_localizacao := NULL;
            v_control_localizacao := NULL;
            v_virada_ini_local    := dateadd('day', -1, v_virada_inicial);

            SELECT tb_marc.dt_dtm_01310 INTO v_hor_ref_localizacao
              FROM hs_tb_01310 tb_marc
             WHERE tb_marc.dt_dtm_01310 BETWEEN v_virada_ini_local AND v_virada_horario
               AND tb_marc.fk_func_01170 = p_id_funcionario
               AND tb_marc.ck_excl_01310 = 0
               AND tb_marc.st_tip_01310 NOT IN ('X', 'D', 'P')
               AND tb_marc.dt_dtm_01310 IS NOT NULL
             ORDER BY tb_marc.dt_dtm_01310
             LIMIT 1;

            v_control_localizacao := (
                SELECT c.fk_id_tb_01400
                FROM hs_tb_01401 c
                JOIN hs_tb_01400 l ON l.pk_id_tb_01400 = c.fk_id_tb_01400 AND l.ck_excluido = 0
                JOIN hs_tb_01220 e ON c.fk_id_tb_01220 = e.pk_id_tb_01220 AND e.ck_excluido = 0
                JOIN hs_tb_01310 m ON (CASE WHEN m.nm_ser_01310 COLLATE "C" ~ '^\s*[-+]?\d+\s*$' THEN trim(m.nm_ser_01310)::bigint END)
                                    = (CASE WHEN e.nm_serial COLLATE "C" ~ '^\s*[-+]?\d+\s*$' THEN trim(e.nm_serial)::bigint END)
                WHERE m.dt_dtm_01310 BETWEEN v_virada_ini_local AND v_virada_horario
                  AND m.fk_func_01170 = p_id_funcionario
                  AND m.dt_dtm_01310 = v_hor_ref_localizacao
                  AND m.ck_excl_01310 = 0
                  AND m.dt_dtm_01310 IS NOT NULL
                  AND m.st_tip_01310 NOT IN ('X', 'D', 'P')
                LIMIT 1);

            DELETE FROM hs_tb_01314 WHERE fk_id_tb_01170 = p_id_funcionario AND dt_data::date = v_dia::date;

            IF v_control_localizacao IS NULL THEN
                SELECT tb1.fk_localizacao_tb_01400 INTO v_control_localizacao
                  FROM hs_tb_01170 tb1 WHERE tb1.pk_id_hs_tb_01170 = p_id_funcionario;
            END IF;

            INSERT INTO hs_tb_01314 (fk_id_tb_01170, fk_id_tb_01400, dt_data)
            VALUES (p_id_funcionario, v_control_localizacao, v_dia);
        END IF;

        -- LIMPA TABELA QUE ARMAZENA A CONTAGEM DE REGISTROS
        DELETE FROM count_marc;

        v_total_dias := v_total_dias + 1;

        -- LIMPA AS PRINCIPAIS VARIAVEIS
        v_validado        := false;
        v_horario         := NULL;
        v_tipo_escala     := NULL;
        v_cod_horario     := NULL;
        v_hor_dsr         := NULL;
        v_hor_compens     := NULL;
        v_at1_cod_horario := NULL; v_at1_dsr := NULL; v_at1_compens := NULL;
        v_at2_cod_horario := NULL; v_at2_dsr := NULL; v_at2_compens := NULL;
        v_at3_cod_horario := NULL; v_at3_dsr := NULL; v_at3_compens := NULL;
    END LOOP;

    -- Validacao do dia seguinte ao calculo: se estiver impar, insere F.M
    IF v_existe_marc_poster THEN
        IF (SELECT count(tbmarc.pk_id_01310) % 2
              FROM hs_tb_01310 tbmarc
             WHERE tbmarc.dt_data_01310::date = dateadd('day', 1, v_data_final)::date
               AND tbmarc.fk_func_01170 = p_id_funcionario
               AND tbmarc.cd_hor_01310 IS NOT NULL
               AND tbmarc.st_tip_01310 IN ('I','O','P','Y','>','<')
               AND tbmarc.ck_excl_01310 = 0) <> 0 THEN
            SELECT tbmarc.cd_atv_01310, tbmarc.cd_hor_01310 INTO v_atividade_, v_horario_
              FROM hs_tb_01310 tbmarc
             WHERE tbmarc.dt_data_01310::date = dateadd('day', 1, v_data_final)::date
               AND tbmarc.fk_func_01170 = p_id_funcionario
               AND tbmarc.cd_hor_01310 IS NOT NULL
               AND tbmarc.st_tip_01310 IN ('I','O','P','Y','>','<')
               AND tbmarc.ck_excl_01310 = 0
             ORDER BY tbmarc.pk_id_01310
             LIMIT 1;

            INSERT INTO hs_tb_01310 (fk_func_01170, dt_data_01310, cd_dsm_01310, st_tip_01310, dt_dtm_01310, cd_atva_01310, cd_hor_01310)
            VALUES (p_id_funcionario, date_trunc('day', dateadd('day', 1, v_data_final)),
                    datepart('dw', date_trunc('day', dateadd('day', 1, v_data_final))) - 1, 'F',
                    dateadd('minute', -1, dateadd('day', 1, v_data_final)), v_atividade_, v_horario_);
        END IF;
    END IF;

    -- DELETA REGISTROS DE FM INSERIDOS ERRADOS NA TABELA DE MARCACOES
    DELETE FROM hs_tb_01310
     WHERE dt_data_01310 BETWEEN v_data_inicial AND v_data_final
       AND fk_func_01170 = p_id_funcionario
       AND st_tip_01310 = 'F'
       AND cd_hor_01310 IS NULL
       AND dt_data_01310 IS NOT NULL
       AND cd_atva_01310 = 0;

    -- limpeza das temp tables
    DROP TABLE tmp_calculo_001_hstb01310;
    DROP TABLE tv_calculo_001_check_alt;
    DROP TABLE tv_calculo_001_bkp_01315;
    DROP TABLE tv_calculo_001_bkp_01310;
    DROP TABLE tv_calculo_001_horesc_trab;
    DROP TABLE tv_calculo_001_pontes;
    IF v_criou_count_marc THEN
        DROP TABLE count_marc;
    END IF;
END $calc$
$exec$;
    END IF;
END
$do$;

DO $do$
BEGIN
    IF to_regprocedure('calculo_008(integer, timestamp without time zone, timestamp without time zone, character, character)') IS NOT NULL THEN
        EXECUTE $exec$
CREATE OR REPLACE PROCEDURE calculo_008(
    p_id_funcionario   integer,
    p_data_inicial     timestamp(3),
    p_data_final       timestamp(3),
    p_horas_decimal    char(1),
    p_personalizacao   char(1))
LANGUAGE plpgsql AS $calc$
DECLARE
    v_data_referencia_i      timestamp(3);
    v_data_referencia_f      timestamp(3);
    v_data_referencia_i_base timestamp(3);
    v_data_referencia_f_base timestamp(3);
    v_dsr_desc_fer_afa       integer;
    v_valida_dsr             boolean;
    v_data_dsr_i             timestamp(3);
    v_data_dsr_f             timestamp(3);
    v_valida_while_a         timestamp(3);
    v_valida_while_b         timestamp(3);
    v_competencia            timestamp(3);
    v_feriados_dia_d         integer;
    v_dsr_mes_dia            integer;
    v_dsr_mes                integer;
    v_dsr_desconta_d         integer;
    v_dsr_desconta_f         integer;
    v_dsr_descontado         integer;
    v_dsr_extra              integer := 0;
    v_dsr_extra_semana       integer := 0;
    v_desconta_todos_dsr     boolean := false;
    v_data_desligamento      timestamp(3);
    v_data_admissao          timestamp(3);
    v_situacao               char(1);
    v_afastamento_dia        integer;
    v_ferias_dia             integer;
    v_maternidade_dia        integer;
    v_doming_folga           char(1);
    v_apontado               char(1);
    v_parametro              integer;
    v_categoria              integer;
    v_tem_horaaula           boolean;
    v_hora_base              integer;
    v_hora_dsr               integer;
    v_hora_ferias            integer;
    v_hora_feriado           integer;
    v_hora_afastame          integer;
    v_hora_abater_d          integer;
    v_hora_abater_n          integer;
    v_calendario             integer;
    v_ferias_tipo            char(1);
    v_afastam_tipo           char(1);
    v_hor_casc_tipo          char(1);
    v_tipo_adcional_not      integer;
    v_hbas_adcional_not      integer;
    v_evnt_adcional_not      integer;
    v_evnt_horas_normais     integer;
    v_evnt_dsr               integer;
    v_evnt_dsr_descont       integer;
    v_evnt_ferias            integer;
    v_evnt_afastamento       integer;
    v_lancamento_id          integer;
    v_lancamento_id_resumo   integer;
    v_lancamento_tipo        char(1);
    v_lancamento_valor       numeric(12,2);
    v_horaaula_evento        integer;
    v_horaaula_valor         integer;
    v_horaaula_tempo         integer;
    v_horaaula_valordata     timestamp(3);
    v_horaaula_valorcalc_a   numeric(11,1);
    v_horaaula_valorcalc_b   numeric(11,1);
    v_desc_semana_id         integer;
    v_desc_semana_conta      integer;
    v_desc_semana_origem     integer;
    v_desc_semana_detino     integer;
    v_desc_semana_deconto    integer;
    v_desc_semana_total      integer;
    v_validado_resumo        boolean;
    v_data_inicial_casc      timestamp(3);
    v_data_final_casc        timestamp(3);
    v_dia_ini_semana         integer;
    v_reflexo_dsr            integer;
    v_id_horario_ant         integer;
    v_id_escala_ant          integer;
    v_horario_escala_ant     char(1);
    v_horario_escala         char(1);
    v_id_horario             integer;
    v_id_escala              integer;
    v_total_dias             integer;
    v_calcula_fm             integer;
    v_casc_diario_total      integer := 0;
    v_casc_mensal_total      integer := 0;
    v_dt_processamento       timestamp(3);
    -- bloco de resumo
    v_contagem_eventos_resumo       integer;
    v_validacao_eventos_resumo      char(1);
    v_eventos_resumo_folha          boolean;
    v_eventos_resumo_transfe        char(1);
    v_eventos_resumo_div            char(1);
    v_soma_valores_evento_folha     integer;
    v_soma_valores_evento_folha_dia numeric(12,2);
    v_contagem_dias_diario          timestamp(3);
    v_professor_soma                numeric(10,2);
    v_professor_valorfracao         integer;
    v_professor_arredondamento      char(1);
    v_is_d                          boolean;
    r                               record;
BEGIN
    v_data_inicial_casc  := NULL;
    v_data_final_casc    := NULL;
    v_dia_ini_semana     := NULL;
    v_reflexo_dsr        := 0;
    v_id_horario_ant     := 0;
    v_id_escala_ant      := 0;
    v_horario_escala_ant := NULL;
    v_horario_escala     := NULL;
    v_total_dias         := 0;
    v_calcula_fm         := 0;

    -- Tabela para armazenamento dos valores dos eventos
    DROP TABLE IF EXISTS tv_calculo_008_eventos;
    CREATE TEMP TABLE tv_calculo_008_eventos (
        marcacao        timestamp(3),
        evento          integer,
        valor           integer,
        dsr_mensal      boolean DEFAULT false,
        dsr_horista     boolean DEFAULT false,
        dsr_estagiario  boolean DEFAULT false,
        dsr_professor   boolean DEFAULT false
    );
    -- Eventos cascata 1ª faixa / 2ª faixa
    DROP TABLE IF EXISTS tv_calculo_008_ev_valid;
    CREATE TEMP TABLE tv_calculo_008_ev_valid (
        marcacao   timestamp(3),
        evento     integer,
        valor      integer,
        sequencial integer GENERATED BY DEFAULT AS IDENTITY
    );
    DROP TABLE IF EXISTS tv_calculo_008_ev_valid2;
    CREATE TEMP TABLE tv_calculo_008_ev_valid2 (
        marcacao   timestamp(3),
        evento     integer,
        valor      integer,
        sequencial integer GENERATED BY DEFAULT AS IDENTITY
    );
    -- Eventos calculados
    DROP TABLE IF EXISTS tv_calculo_008_eventos_calc;
    CREATE TEMP TABLE tv_calculo_008_eventos_calc (
        evento integer,
        valor  integer
    );
    -- Eventos que geram desconto de DSR do tipo falta injustificada
    DROP TABLE IF EXISTS tv_calculo_008_faltas_injustificadas;
    CREATE TEMP TABLE tv_calculo_008_faltas_injustificadas (idevento integer);
    -- Históricos de horários/escalas do funcionário (seq = ordem de inserção, p/ TOP 1 sem ORDER BY)
    DROP TABLE IF EXISTS tv_calculo_008_horesc_trab;
    CREATE TEMP TABLE tv_calculo_008_horesc_trab (
        seq            integer GENERATED BY DEFAULT AS IDENTITY,
        fk_funcionario integer,
        flg_tipo       char(1) COLLATE ci_as,
        cd_hor_esc     integer,
        ds_hor_esc     varchar(200),
        dt_inicial     timestamp(3),
        dt_final       timestamp(3)
    );

    INSERT INTO tv_calculo_008_faltas_injustificadas
    SELECT p.fk_hf_01120
      FROM hs_tb_01120 p
     WHERE p.ck_excl_01120 = 0
     GROUP BY p.fk_hf_01120;

    -- Valida o desligamento
    v_data_desligamento := NULL;
    v_situacao := 'A';

    SELECT afa.cd_hate_tb_01171 AS cd_hate
      INTO r
      FROM hs_tb_01171 afa
     WHERE afa.fk_func_tb_01171 = p_id_funcionario
       AND afa.ck_excl_01171 = 0
       AND afa.ds_sitac_tb_01171 = 'Desligado'
       AND afa.cd_hate_tb_01171 <= p_data_final
     ORDER BY afa.pk_id_tb_01171 DESC
     LIMIT 1;
    IF FOUND THEN
        v_data_desligamento := r.cd_hate;
        v_situacao := 'D';
    END IF;

    -- Carrega o mês de competência
    v_competencia := p_data_final;

    -- Cálculo de horas base (fevereiro)
    v_data_referencia_i_base := date_trunc('month', p_data_final);
    v_data_referencia_f_base := dateadd('day', -1, dateadd('month', 1, v_data_referencia_i_base));

    IF v_data_desligamento IS NULL THEN
        -- Primeiro e último dia do mês referente à data final
        v_data_referencia_i := date_trunc('month', p_data_final);
        v_data_referencia_f := dateadd('day', -1, dateadd('month', 1, v_data_referencia_i));
    ELSE
        p_data_final := v_data_desligamento;
        v_data_referencia_i := date_trunc('month', p_data_final);
        v_data_referencia_f := v_data_desligamento;
    END IF;

    -- Datas para desconto e contabilização dos feriados da semana
    v_data_dsr_i := CASE datepart('weekday', p_data_inicial)
                        WHEN 1 THEN dateadd('day', -7, p_data_inicial)
                        WHEN 2 THEN dateadd('day', -1, p_data_inicial)
                        WHEN 3 THEN dateadd('day', -2, p_data_inicial)
                        WHEN 4 THEN dateadd('day', -3, p_data_inicial)
                        WHEN 5 THEN dateadd('day', -4, p_data_inicial)
                        WHEN 6 THEN dateadd('day', -5, p_data_inicial)
                        WHEN 7 THEN dateadd('day', -6, p_data_inicial)
                    END;
    v_data_dsr_f := dateadd('day', (datepart('weekday', p_data_final) - 1) * -1, p_data_final);

    -- Tipo cascata (semanal ou mensal)
    SELECT p.st_cascat_me_pe_01120 AS casc_tipo, p.ck_fmmostr_01120::int AS calcula_fm, f.fk_prd_hs_tb_01120 AS parametro
      INTO r
      FROM hs_tb_01120 p
      JOIN hs_tb_01170 f ON f.fk_prd_hs_tb_01120 = p.pk_id_01120 AND f.pk_id_hs_tb_01170 = p_id_funcionario
     LIMIT 1;
    IF FOUND THEN
        v_hor_casc_tipo := r.casc_tipo;
        v_calcula_fm    := r.calcula_fm;
        v_parametro     := r.parametro;
    END IF;

    -- Existe evento configurado no cascata mensal e diário?
    v_casc_mensal_total := (SELECT count(*) FROM hs_tb_01125 WHERE fk_id_01120 = v_parametro);
    v_casc_diario_total := (SELECT count(*) FROM hs_tb_01126 WHERE fk_id_01120 = v_parametro);

    IF upper(p_personalizacao) = 'D' OR (upper(p_personalizacao) = 'F' AND upper(v_situacao) = 'A') THEN
        -- Personalização Prefeitura Guariba / Metalúrgica Rio Grande
        INSERT INTO tv_calculo_008_eventos
        SELECT * FROM fechamento_guariba(p_id_funcionario => p_id_funcionario,
                                         p_data_inicial   => p_data_inicial,
                                         p_data_final     => p_data_final);
    ELSE
        -- Eventos da tabela de apontamento e abonos
        INSERT INTO tv_calculo_008_eventos
        SELECT tb3.data, tb3.evento, tb3.total,
               tb4.ch_men_dsr_01100, tb4.ch_hor_dsr_01100, tb4.ch_est_dsr_01100, tb4.ch_prf_dsr_01100
          FROM (SELECT tb10.dt_marc_tb_01320 AS data, tb10.fk_evento_tb_01320 AS evento, tb10.cd_total_tb_01320 AS total
                  FROM hs_tb_01320 tb10
                 WHERE tb10.fk_func_tb_01320 = p_id_funcionario
                   AND tb10.dt_marc_tb_01320 BETWEEN dateadd('day', -20, p_data_inicial) AND p_data_final
                   AND tb10.ck_falt_tb_01320 = (CASE WHEN v_calcula_fm = 1 THEN tb10.ck_falt_tb_01320 ELSE false END)
                   AND tb10.fk_evento_tb_01320 IS NOT NULL
                UNION ALL
                SELECT tb11.dt_marc_tb_01321, tb11.fk_evt_p_tb_01321, tb11.cd_total_tb_01321
                  FROM hs_tb_01321 tb11
                 WHERE tb11.fk_func_tb_01321 = p_id_funcionario
                   AND tb11.dt_marc_tb_01321 BETWEEN dateadd('day', -20, p_data_inicial) AND p_data_final) tb3
          JOIN hs_tb_01100 tb4 ON tb3.evento = tb4.pk_id_01100
         WHERE tb3.total > 0;

        -- Banco de horas (lançamento)
        INSERT INTO tv_calculo_008_eventos (marcacao, evento, valor)
        SELECT tb21.dt_data_tb_01322, tb21.fk_evet_tb_01322, tb21.cd_totl_tb_01322
          FROM hs_tb_01322 tb21
         WHERE tb21.dt_data_tb_01322 BETWEEN dateadd('day', -20, p_data_inicial) AND p_data_final
           AND tb21.fk_func_tb_01322 = p_id_funcionario;

        -- Banco de horas (CD_TOTL DECIMAL -> coluna INT: trunca como no T-SQL)
        INSERT INTO tv_calculo_008_eventos (marcacao, evento, valor)
        SELECT tb1.dt_data_tb_01323, tb1.fk_id_tb_01100, trunc(tb1.cd_totl_tb_01323)::int
          FROM hs_tb_01323 tb1
         WHERE tb1.fk_id_tb_01170 = p_id_funcionario
           AND tb1.cd_ano_tb_01323 = datepart('year', v_competencia)
           AND tb1.cd_mes_tb_01323 = datepart('month', v_competencia);

        -- Cascata semanal
        IF upper(v_hor_casc_tipo) = 'S' AND v_casc_mensal_total > 0 THEN
            v_data_inicial_casc := p_data_inicial;

            WHILE v_data_inicial_casc <= p_data_final LOOP
                v_dia_ini_semana := datepart('dw', v_data_inicial_casc);

                IF v_dia_ini_semana <> 1 THEN
                    v_data_inicial_casc := p_data_inicial - make_interval(days => datepart('dw', p_data_inicial) - 1); -- domingo da semana inicial
                    v_data_final_casc   := dateadd('day', -1, p_data_inicial);                                          -- último dia antes da data início

                    INSERT INTO tv_calculo_008_ev_valid (marcacao, evento, valor)
                    SELECT * FROM calculo_007(p_id_funcionario => p_id_funcionario,
                                              p_data_inicial   => v_data_inicial_casc,
                                              p_data_final     => v_data_final_casc);

                    -- sábado da semana corrente
                    v_data_final_casc := dateadd('day', 7, v_data_inicial_casc) - interval '1 day';

                    INSERT INTO tv_calculo_008_ev_valid2 (marcacao, evento, valor)
                    SELECT * FROM calculo_007(p_id_funcionario => p_id_funcionario,
                                              p_data_inicial   => v_data_inicial_casc,
                                              p_data_final     => v_data_final_casc);

                    -- insere compensando o saldo já pago do início do período
                    -- (condição EV.SEQUENCIAL = EV.SEQUENCIAL mantida como no original)
                    INSERT INTO tv_calculo_008_eventos (marcacao, evento, valor)
                    SELECT ev2.marcacao, ev2.evento, abs(coalesce(ev.valor, 0) - coalesce(ev2.valor, 0))
                      FROM tv_calculo_008_ev_valid2 ev2
                      LEFT JOIN tv_calculo_008_ev_valid ev ON ev.evento = ev2.evento AND ev.sequencial = ev.sequencial;

                    v_data_inicial_casc := dateadd('day', 1, v_data_final_casc);
                ELSE
                    -- sábado da semana corrente
                    v_data_final_casc := dateadd('day', 7, v_data_inicial_casc) - interval '1 day';

                    IF v_data_final_casc <= p_data_final THEN
                        INSERT INTO tv_calculo_008_eventos (marcacao, evento, valor)
                        SELECT * FROM calculo_007(p_id_funcionario => p_id_funcionario,
                                                  p_data_inicial   => v_data_inicial_casc,
                                                  p_data_final     => v_data_final_casc);

                        v_data_inicial_casc := dateadd('day', 1, v_data_final_casc);
                    ELSE
                        -- fecha a semana no último dia do período
                        INSERT INTO tv_calculo_008_eventos (marcacao, evento, valor)
                        SELECT * FROM calculo_007(p_id_funcionario => p_id_funcionario,
                                                  p_data_inicial   => v_data_inicial_casc,
                                                  p_data_final     => p_data_final);

                        v_data_inicial_casc := v_data_final_casc;  -- encerra o while
                    END IF;
                END IF;
            END LOOP;
        ELSE
            IF v_casc_mensal_total > 0 THEN
                -- Cascata mensal
                INSERT INTO tv_calculo_008_eventos (marcacao, evento, valor)
                SELECT * FROM calculo_007(p_id_funcionario => p_id_funcionario,
                                          p_data_inicial   => p_data_inicial,
                                          p_data_final     => p_data_final);
            END IF;
        END IF;
    END IF;

    IF v_casc_diario_total > 0 THEN
        -- Cascata diário 1 e 2
        INSERT INTO tv_calculo_008_eventos (marcacao, evento, valor)
        SELECT * FROM calculo_013(p_id_funcionario => p_id_funcionario, p_data_inicial => p_data_inicial,
                                  p_data_final => p_data_final, p_cascata => 0);
        INSERT INTO tv_calculo_008_eventos (marcacao, evento, valor)
        SELECT * FROM calculo_013(p_id_funcionario => p_id_funcionario, p_data_inicial => p_data_inicial,
                                  p_data_final => p_data_final, p_cascata => 1);
    END IF;

    v_dsr_desc_fer_afa  := 0;
    v_parametro         := 0;
    v_categoria         := 1;
    v_tem_horaaula      := false;
    v_feriados_dia_d    := 0;
    v_dsr_mes_dia       := 0;
    v_dsr_mes           := 0;
    v_dsr_desconta_d    := 0;
    v_dsr_desconta_f    := 0;
    v_dsr_descontado    := 0;
    v_afastamento_dia   := 0;
    v_ferias_dia        := 0;
    v_maternidade_dia   := 0;
    v_doming_folga      := 'D';
    v_apontado          := 'H';
    v_hora_base         := 0;
    v_hora_dsr          := 0;
    v_hora_ferias       := 0;
    v_hora_feriado      := 0;
    v_hora_afastame     := 0;
    v_hora_abater_d     := 0;
    v_hora_abater_n     := 0;
    v_calendario        := 1;
    v_ferias_tipo       := 'M';
    v_afastam_tipo      := 'M';
    v_tipo_adcional_not := 0;
    v_hbas_adcional_not := 0;
    v_desc_semana_deconto := 0;

    -- Dados do funcionário / parâmetro
    SELECT tb2.fk_hn_01120 AS evnt_horas_normais,
           tb2.fk_dsr_01120 AS evnt_dsr,
           tb2.fk_hdsrd_01120 AS evnt_dsr_descont,
           tb2.fk_fers_01120 AS evnt_ferias,
           tb2.fk_afast_01120 AS evnt_afastamento,
           tb1.fk_prd_hs_tb_01120 AS parametro,
           tb1.cd_tip_catg_tb_01170 AS categoria,
           tb1.fk_caln_hs_tb_01130 AS calendario,
           coalesce(tb1.dt_adms_hs_tb_01170, getdate()) AS data_admissao,
           tb2.st_ferias_me_pe_01120 AS ferias_tipo,
           tb2.st_afasta_me_pe_01120 AS afastam_tipo,
           CASE tb1.cd_tip_catg_tb_01170
               WHEN 0 THEN   -- Mensalista
                   CASE WHEN (datediff('day', v_data_referencia_i_base, v_data_referencia_f_base) + 1) >= 30 THEN tb1.cd_base_horasmes
                        ELSE ((tb1.cd_base_horasmes / 30) * (datediff('day', v_data_referencia_i_base, v_data_referencia_f_base) + 1))
                   END
               WHEN 1 THEN   -- Horista
                   CASE tb2.st_cal_cbh_01120
                       WHEN 'H' THEN ((tb1.cd_base_horasmes / 30) * (datediff('day', v_data_referencia_i, v_data_referencia_f) + 1))
                       WHEN 'A' THEN (SELECT coalesce(sum(hor.valor), 0) FROM tv_calculo_008_eventos hor
                                       WHERE hor.marcacao BETWEEN p_data_inicial AND p_data_final AND hor.evento = tb2.fk_hn_01120)
                   END
               WHEN 2 THEN   -- Estagiário
                   CASE tb2.st_cal_cbh_01120
                       WHEN 'H' THEN
                           CASE WHEN datediff('day', v_data_referencia_i_base, v_data_referencia_f_base) >= 30 THEN tb1.cd_base_horasmes
                                ELSE ((tb1.cd_base_horasmes / 30) * (datediff('day', v_data_referencia_i_base, v_data_referencia_f_base)) + 1)
                           END
                       WHEN 'A' THEN (SELECT coalesce(sum(hor.valor), 0) FROM tv_calculo_008_eventos hor
                                       WHERE hor.marcacao BETWEEN p_data_inicial AND p_data_final AND hor.evento = tb2.fk_hn_01120)
                   END
               WHEN 3 THEN   -- Professor
                   (SELECT coalesce(sum(hor.valor), 0) FROM tv_calculo_008_eventos hor
                     WHERE hor.marcacao BETWEEN p_data_inicial AND p_data_final AND hor.evento = tb2.fk_hn_01120)
           END AS hora_base,
           CASE tb1.cd_tip_catg_tb_01170 WHEN 0 THEN 'H' WHEN 1 THEN tb2.st_cal_cbh_01120 END AS apontado,
           tb1.cd_base_folga AS hora_dsr,
           tb1.cd_base_feriado AS hora_feriado,
           tb1.cd_base_ferias AS hora_ferias,
           tb1.cd_base_afastamento AS hora_afastame,
           CASE WHEN coalesce(tb1.fk_hor_hs_tb_01140, 0) = 0 THEN
                     CASE WHEN tb4.ck_dsr_tb_01330 THEN 'D' ELSE 'F' END
                ELSE 'D'
           END AS doming_folga,
           tb2.fk_an_01120 AS evnt_adcional_not,
           coalesce(tb1.cd_tip_adcn_tb_01170, 0) AS tipo_adcional_not,
           CASE coalesce(tb1.cd_tip_adcn_tb_01170, 0)
               WHEN 0 THEN coalesce((SELECT sum(coalesce(tb.valor, 0)) FROM tv_calculo_008_eventos tb
                                      WHERE (tb.marcacao BETWEEN p_data_inicial AND p_data_final) AND tb.evento = tb2.fk_an_01120), 0)
               ELSE tb1.cd_val_adcn_tb_01170
           END AS hbas_adcional_not,
           trunc(coalesce(tb2.cd_dsr_fam_fx_01120, 0) * 100)::int AS desc_semana_deconto,
           tb2.pk_id_01120 AS desc_semana_id,
           coalesce(tb2.fk_rdsr_01120, 0) AS reflexo_dsr,
           tb1.fk_hor_hs_tb_01140 AS id_horario_ant,
           tb1.fk_scal_hs_tb_01140 AS id_escala_ant,
           CASE coalesce(tb1.fk_scal_hs_tb_01140, 0) WHEN 0 THEN 'H' ELSE 'E' END AS horario_escala_ant
      INTO r
      FROM hs_tb_01170 tb1
      JOIN hs_tb_01120 tb2 ON tb2.pk_id_01120 = tb1.fk_prd_hs_tb_01120
      LEFT JOIN hs_tb_01140 tb3 ON tb3.pk_id_01140 = tb1.fk_hor_hs_tb_01140
      LEFT JOIN hs_tb_01330 tb4 ON tb4.pk_id_tb_01330 = tb1.fk_scal_hs_tb_01140
     WHERE tb1.pk_id_hs_tb_01170 = p_id_funcionario
     LIMIT 1;
    IF FOUND THEN
        v_evnt_horas_normais  := r.evnt_horas_normais;
        v_evnt_dsr            := r.evnt_dsr;
        v_evnt_dsr_descont    := r.evnt_dsr_descont;
        v_evnt_ferias         := r.evnt_ferias;
        v_evnt_afastamento    := r.evnt_afastamento;
        v_parametro           := r.parametro;
        v_categoria           := r.categoria;
        v_calendario          := r.calendario;
        v_data_admissao       := r.data_admissao;
        v_ferias_tipo         := r.ferias_tipo;
        v_afastam_tipo        := r.afastam_tipo;
        v_hora_base           := r.hora_base;
        v_apontado            := r.apontado;
        v_hora_dsr            := r.hora_dsr;
        v_hora_feriado        := r.hora_feriado;
        v_hora_ferias         := r.hora_ferias;
        v_hora_afastame       := r.hora_afastame;
        v_doming_folga        := r.doming_folga;
        v_evnt_adcional_not   := r.evnt_adcional_not;
        v_tipo_adcional_not   := r.tipo_adcional_not;
        v_hbas_adcional_not   := r.hbas_adcional_not;
        v_desc_semana_deconto := r.desc_semana_deconto;
        v_desc_semana_id      := r.desc_semana_id;
        v_desc_semana_detino  := NULL;
        v_reflexo_dsr         := r.reflexo_dsr;
        v_id_horario_ant      := r.id_horario_ant;
        v_id_escala_ant       := r.id_escala_ant;
        v_horario_escala_ant  := r.horario_escala_ant;
    END IF;

    -- Funcionário tem faixas de hora aula?
    v_tem_horaaula := (SELECT count(a.fk_id_01170) FROM hs_tb_01177 a WHERE a.fk_id_01170 = p_id_funcionario) > 0;

    -- ==============================================================================================
    -- Validação do DSR. 'D' = por domingo (com desconto por semana); 'F' = por folga.
    -- O laço mensal e o laço semanal/diário são idênticos nos dois ramos do original, exceto pelos
    -- trechos marcados "somente 'D'".
    -- ==============================================================================================
    v_is_d := (v_doming_folga = 'D');

    -- Dias extras de DSR do horário do funcionário (fora o domingo, que já conta): entram nos DSR do mês e, se o
    -- parâmetro pedir, no desconto da semana. Horário sem dias extras: tudo como antes.
    v_dsr_extra := coalesce((SELECT coalesce(h.cd_dsr_extra, 0) & 126
                               FROM hs_tb_01170 f
                               JOIN hs_tb_01140 h ON h.pk_id_01140 = f.fk_hor_hs_tb_01140
                              WHERE f.pk_id_hs_tb_01170 = p_id_funcionario), 0);
    v_dsr_extra_semana := (SELECT count(*) FROM generate_series(1, 6) d WHERE (v_dsr_extra >> d) & 1 = 1);
    v_desconta_todos_dsr := coalesce((SELECT p.ck_dsr_desconta_todos FROM hs_tb_01120 p WHERE p.pk_id_01120 = v_parametro), false);

    -- Quantidade de domingos e feriados do mês
    v_valida_while_b := v_data_referencia_i;
    v_dsr_mes_dia := 0;

    WHILE v_valida_while_b <= v_data_referencia_f LOOP
        -- Férias (mensal)
        IF v_ferias_tipo = 'M' THEN
            IF (v_categoria IN (0, 2, 3) AND datepart('day', v_valida_while_b) <> 31) OR v_categoria = 1 THEN
                IF EXISTS (SELECT 1 FROM hs_tb_01171 afa
                            WHERE afa.fk_func_tb_01171 = p_id_funcionario AND afa.ck_excl_01171 = 0 AND afa.ds_sitac_tb_01171 = 'Férias'
                              AND (v_valida_while_b BETWEEN afa.cd_hde_tb_01171 AND afa.cd_hate_tb_01171)) THEN
                    v_ferias_dia := v_ferias_dia + 1;
                END IF;
            END IF;
        END IF;
        -- Afastamento (mensal)
        IF v_afastam_tipo = 'M' THEN
            IF (v_categoria IN (0, 2, 3) AND datepart('day', v_valida_while_b) <> 31) OR v_categoria = 1 THEN
                IF EXISTS (SELECT 1 FROM hs_tb_01171 afa
                            WHERE afa.fk_func_tb_01171 = p_id_funcionario AND afa.ck_excl_01171 = 0 AND afa.ds_sitac_tb_01171 = 'Afastado'
                              AND ((v_valida_while_b BETWEEN afa.cd_hde_tb_01171 AND afa.cd_hate_tb_01171)
                                   OR (afa.cd_hde_tb_01171 <= v_valida_while_b AND afa.cd_hate_tb_01171 IS NULL))) THEN
                    v_afastamento_dia := v_afastamento_dia + 1;
                END IF;
            END IF;
        END IF;

        -- Domingo ou feriado
        v_valida_dsr := false;

        IF v_data_admissao <= v_valida_while_b THEN
            IF datepart('weekday', v_valida_while_b) = 1 THEN
                v_dsr_mes_dia := v_dsr_mes_dia + 1;
                v_valida_dsr := true;
            ELSIF (v_dsr_extra >> ((datepart('weekday', v_valida_while_b) - 1)::int)) & 1 = 1 THEN
                -- dia extra de DSR do horário (ex.: sábado na escala 5x2)
                v_dsr_mes_dia := v_dsr_mes_dia + 1;
                v_valida_dsr := true;
            ELSE
                IF EXISTS (SELECT 1 FROM hs_tb_01130 tb1
                             JOIN hs_tb_01131 tb2 ON tb2.cd_cod_01131 = tb1.pk_id_01130
                            WHERE tb1.pk_id_01130 = v_calendario
                              AND tb2.st_tpf_01131 = 'F'
                              AND ((tb2.st_rpf_01131 = 'S' AND to_char(tb2.dt_dtf_01131, 'DD/MM') = to_char(v_valida_while_b, 'DD/MM'))
                                OR (tb2.st_rpf_01131 = 'N' AND tsql_fmt_date(tb2.dt_dtf_01131, 103) = tsql_fmt_date(v_valida_while_b, 103)))) THEN
                    v_dsr_mes_dia := v_dsr_mes_dia + 1;
                    v_valida_dsr := true;
                END IF;
            END IF;
        END IF;

        -- Desconto de DSR em férias e afastamento
        IF v_valida_dsr = 1 THEN
            IF EXISTS (SELECT 1 FROM hs_tb_01171 afa
                        WHERE afa.fk_func_tb_01171 = p_id_funcionario
                          AND afa.ck_excl_01171 = 0
                          AND (afa.ds_sitac_tb_01171 = 'Férias' OR afa.ds_sitac_tb_01171 = 'Afastado')
                          AND (v_valida_while_b BETWEEN afa.cd_hde_tb_01171 AND afa.cd_hate_tb_01171)) THEN
                v_dsr_desc_fer_afa := v_dsr_desc_fer_afa + 1;
            END IF;
        END IF;

        v_valida_while_b := v_valida_while_b + interval '1 day';
    END LOOP;

    -- Laço semanal
    v_valida_while_a := v_data_dsr_i;

    WHILE v_valida_while_a <= v_data_dsr_f LOOP
        v_feriados_dia_d    := 0;
        v_dsr_desconta_d    := 0;
        v_dsr_desconta_f    := 0;
        v_desc_semana_total := 0;   -- desconto por semana

        -- Feriados e faltas (dia)
        v_valida_while_b := v_valida_while_a;

        WHILE v_valida_while_b < dateadd('day', 7, v_valida_while_a) LOOP
            IF v_valida_while_b BETWEEN p_data_inicial AND p_data_final THEN
                IF v_data_admissao <= v_valida_while_b THEN
                    -- Feriados dentro do período (dia que não é domingo)
                    IF datepart('weekday', v_valida_while_b) <> 1 THEN
                        IF EXISTS (SELECT 1 FROM hs_tb_01130 tb1
                                     JOIN hs_tb_01131 tb2 ON tb2.cd_cod_01131 = tb1.pk_id_01130
                                    WHERE tb1.pk_id_01130 = v_calendario
                                      AND tb2.st_tpf_01131 = 'F'
                                      AND ((tb2.st_rpf_01131 = 'S' AND to_char(tb2.dt_dtf_01131, 'DD/MM') = to_char(v_valida_while_b, 'DD/MM'))
                                        OR (tb2.st_rpf_01131 = 'N' AND tsql_fmt_date(tb2.dt_dtf_01131, 103) = tsql_fmt_date(v_valida_while_b, 103)))) THEN
                            v_feriados_dia_d := v_feriados_dia_d + 1;
                        END IF;
                    END IF;
                    -- Eventos de falta dentro do período, conforme a categoria
                    IF v_categoria IN (0, 1, 2, 3) THEN
                        v_dsr_desconta_d := coalesce(v_dsr_desconta_d, 0)
                            + coalesce((SELECT sum(tbev.valor) FROM tv_calculo_008_eventos tbev
                                         WHERE tbev.marcacao = v_valida_while_b
                                           AND CASE v_categoria WHEN 0 THEN tbev.dsr_mensal
                                                                WHEN 1 THEN tbev.dsr_horista
                                                                WHEN 2 THEN tbev.dsr_estagiario
                                                                ELSE tbev.dsr_professor END), 0);
                    END IF;
                END IF;

                -- Férias (período)
                IF v_ferias_tipo = 'P' THEN
                    IF (v_categoria IN (0, 2, 3) AND datepart('day', v_valida_while_b) <> 31) OR v_categoria = 1 THEN
                        IF EXISTS (SELECT 1 FROM hs_tb_01171 afa
                                    WHERE afa.fk_func_tb_01171 = p_id_funcionario AND afa.ck_excl_01171 = 0 AND afa.ds_sitac_tb_01171 = 'Férias'
                                      AND (v_valida_while_b BETWEEN afa.cd_hde_tb_01171 AND afa.cd_hate_tb_01171)) THEN
                            v_ferias_dia := v_ferias_dia + 1;
                        END IF;
                    END IF;
                END IF;
                -- Afastamento (período)
                IF v_afastam_tipo = 'P' THEN
                    IF (v_categoria IN (0, 2, 3) AND datepart('day', v_valida_while_b) <> 31) OR v_categoria = 1 THEN
                        IF EXISTS (SELECT 1 FROM hs_tb_01171 afa
                                    WHERE afa.fk_func_tb_01171 = p_id_funcionario AND afa.ck_excl_01171 = 0 AND afa.ds_sitac_tb_01171 = 'Afastado'
                                      AND ((v_valida_while_b BETWEEN afa.cd_hde_tb_01171 AND afa.cd_hate_tb_01171)
                                           OR (afa.cd_hde_tb_01171 <= v_valida_while_b AND afa.cd_hate_tb_01171 IS NULL))) THEN
                            v_afastamento_dia := v_afastamento_dia + 1;
                        END IF;
                    END IF;
                END IF;
            ELSE
                IF v_data_admissao <= v_valida_while_b THEN
                    -- Eventos de falta fora do período
                    IF v_valida_while_b <= p_data_final THEN
                        IF v_categoria IN (0, 1, 2, 3) THEN
                            v_dsr_desconta_f := coalesce(v_dsr_desconta_f, 0)
                                + coalesce((SELECT sum(tbev.valor) FROM tv_calculo_008_eventos tbev
                                             WHERE tbev.marcacao = v_valida_while_b
                                               AND CASE v_categoria WHEN 0 THEN tbev.dsr_mensal
                                                                    WHEN 1 THEN tbev.dsr_horista
                                                                    WHEN 2 THEN tbev.dsr_estagiario
                                                                    ELSE tbev.dsr_professor END), 0);
                        END IF;
                    END IF;
                END IF;
            END IF;

            -- somente 'D': desconto por semana
            IF v_is_d THEN
                IF EXISTS (SELECT 1 FROM hs_tb_01124 a WHERE a.fk_id_01120 = v_desc_semana_id) THEN
                    IF ((v_valida_while_b BETWEEN v_data_dsr_i AND v_data_dsr_f) AND upper(v_situacao) = 'A') OR (upper(v_situacao) = 'D') THEN
                        v_desc_semana_conta := -1;

                        WHILE EXISTS (SELECT 1 FROM hs_tb_01124 a
                                       WHERE a.fk_id_01120 = v_desc_semana_id
                                         AND a.cd_id_tb_01124 > v_desc_semana_conta) LOOP
                            SELECT a.fk_orig_01124 AS orig, a.fk_dest_01124 AS dest, a.cd_id_tb_01124 AS cd_id
                              INTO r
                              FROM hs_tb_01124 a
                             WHERE a.fk_id_01120 = v_desc_semana_id
                               AND a.cd_id_tb_01124 > v_desc_semana_conta
                             ORDER BY a.cd_id_tb_01124
                             LIMIT 1;
                            v_desc_semana_origem := r.orig;
                            v_desc_semana_detino := coalesce(v_desc_semana_detino, r.dest);
                            v_desc_semana_conta  := r.cd_id;

                            v_desc_semana_total := coalesce(v_desc_semana_total, 0)
                                + coalesce((SELECT sum(tbev.valor) FROM tv_calculo_008_eventos tbev
                                             WHERE tbev.marcacao = v_valida_while_b
                                               AND tbev.evento = v_desc_semana_origem), 0);
                        END LOOP;
                    END IF;
                END IF;
            END IF;

            v_valida_while_b := v_valida_while_b + interval '1 day';
        END LOOP;

        -- somente 'D'
        IF v_is_d THEN
            -- Armazenando o desconto por semana
            IF v_desc_semana_conta >= 0 THEN
                IF v_desc_semana_total > 0 THEN
                    IF v_desc_semana_total > v_desc_semana_deconto THEN
                        INSERT INTO tv_calculo_008_eventos
                        SELECT v_data_referencia_i, a.pk_id_01100, v_desc_semana_total,
                               a.ch_men_dsr_01100, a.ch_hor_dsr_01100, a.ch_est_dsr_01100, a.ch_prf_dsr_01100
                          FROM hs_tb_01100 a
                         WHERE a.pk_id_01100 = v_desc_semana_detino;
                    END IF;
                END IF;
            END IF;

            -- Semana dentro do período de fechamento: total acumulado maior que a tolerância do parâmetro
            IF datediff('day', v_valida_while_a, p_data_final) >= 7 THEN
                IF EXISTS (SELECT 1 FROM hs_tb_01120 tbpar
                            WHERE tbpar.pk_id_01120 = v_parametro AND tbpar.cd_dsr_fol_01120 IS NOT NULL
                              AND (tbpar.cd_dsr_fol_01120 < coalesce(v_dsr_desconta_d, 0) OR tbpar.cd_dsr_fol_01120 < coalesce(v_dsr_desconta_f, 0))) THEN
                    -- um DSR por semana; com o parâmetro "desconta todos", também os dias extras de DSR do horário
                    v_dsr_descontado := v_dsr_descontado + 1 + CASE WHEN v_desconta_todos_dsr THEN v_dsr_extra_semana ELSE 0 END;
                END IF;
            END IF;

            IF EXISTS (SELECT 1 FROM hs_tb_01120 tbpar
                        WHERE tbpar.pk_id_01120 = v_parametro AND tbpar.cd_dsr_fel_01120 IS NOT NULL
                          AND (tbpar.cd_dsr_fel_01120 < coalesce(v_dsr_desconta_d, 0) OR tbpar.cd_dsr_fel_01120 < coalesce(v_dsr_desconta_f, 0))) THEN
                IF v_feriados_dia_d > 0 THEN
                    v_dsr_descontado := v_dsr_descontado + v_feriados_dia_d;
                END IF;
            END IF;

            -- Abate do DSR do mês
            v_dsr_mes := v_dsr_mes_dia - v_dsr_descontado;
        END IF;

        v_valida_while_a := dateadd('day', 7, v_valida_while_a);
    END LOOP;

    -- somente 'F': validação do DSR por folga
    IF NOT v_is_d THEN
        v_dt_processamento := p_data_inicial;
        v_dsr_descontado := 0;

        -- Horários/escalas do histórico do funcionário
        INSERT INTO tv_calculo_008_horesc_trab (fk_funcionario, flg_tipo, cd_hor_esc, ds_hor_esc, dt_inicial, dt_final)
        SELECT hh.fk_funcionario, hh.flg_tipo, hh.cd_hor_esc, hh.ds_hor_esc, hh.dt_inicial,
               coalesce(hh.dt_final, timestamp '3050-12-01 00:00:00')
          FROM dt_hist_horario_fun hh
         WHERE hh.fk_usu_exclusao IS NULL
           AND hh.fk_funcionario = p_id_funcionario
         ORDER BY hh.pk_hist_hor_fun;

        WHILE v_dt_processamento <= p_data_final LOOP
            v_id_horario     := 0;
            v_id_escala      := 0;
            v_horario_escala := NULL;

            -- Horário ou escala vinculado na data
            SELECT CASE WHEN h.flg_tipo = 'H' THEN h.cd_hor_esc ELSE 0 END AS id_horario,
                   CASE WHEN h.flg_tipo = 'E' THEN h.cd_hor_esc ELSE 0 END AS id_escala,
                   h.flg_tipo
              INTO r
              FROM tv_calculo_008_horesc_trab h
             WHERE v_dt_processamento BETWEEN h.dt_inicial AND h.dt_final
             ORDER BY h.seq
             LIMIT 1;
            IF FOUND THEN
                v_id_horario     := r.id_horario;
                v_id_escala      := r.id_escala;
                v_horario_escala := r.flg_tipo;
            END IF;

            -- Sem histórico: usa o cadastro atual do funcionário
            IF v_id_horario = 0 AND v_id_escala = 0 THEN
                v_id_horario     := v_id_horario_ant;
                v_id_escala      := v_id_escala_ant;
                v_horario_escala := v_horario_escala_ant;
            END IF;

            IF EXISTS (SELECT 1 FROM hs_tb_01330
                        WHERE cd_trab_tb_01330 = 1 AND cd_desc_tb_01330 = 1 AND ck_dsr_tb_01330 = 0 AND pk_id_tb_01330 = v_id_escala) THEN
                IF EXISTS (SELECT 1 FROM tv_calculo_008_eventos e
                             JOIN tv_calculo_008_faltas_injustificadas f ON f.idevento = e.evento
                            WHERE e.marcacao = v_dt_processamento
                              AND e.valor > 0) THEN
                    v_dsr_descontado := v_dsr_descontado + 1;
                END IF;
            END IF;

            v_dt_processamento := dateadd('day', 1, v_dt_processamento);

            -- Abate do DSR do mês
            v_dsr_mes := v_dsr_mes_dia - v_dsr_descontado;
        END LOOP;
    END IF;

    v_dsr_mes := v_dsr_mes - v_dsr_desc_fer_afa;

    -- ==============================================================================================
    -- Adicional noturno / eventos que sofrem redução
    -- ==============================================================================================
    INSERT INTO tv_calculo_008_eventos_calc
    SELECT b.evento_destino,
           return_hora_reduzida(p_minuto => coalesce(b.valor_horas, 0)::int, p_reducao => coalesce(b.fator, 1))
      FROM (SELECT tbpar.fk_dest_01123 AS evento_destino,
                   sum(coalesce(evnt.valor, 0)) AS valor_horas,
                   tbpar.vl_fato_01123 AS fator
              FROM hs_tb_01123 tbpar
              JOIN tv_calculo_008_eventos evnt ON evnt.evento = tbpar.fk_orig_01123 AND coalesce(evnt.valor, 0) > 0
             WHERE tbpar.fk_id_01120 = v_parametro
               AND tbpar.ck_diar_01123 = 0
               AND evnt.marcacao BETWEEN p_data_inicial AND p_data_final
               AND tbpar.fk_orig_01123 NOT IN (v_evnt_adcional_not)
             GROUP BY tbpar.fk_dest_01123, tbpar.vl_fato_01123) b;

    IF v_tipo_adcional_not = 0 THEN
        -- Adicional apontado
        IF EXISTS (SELECT 1 FROM hs_tb_01123 tbpar WHERE tbpar.fk_id_01120 = v_parametro AND tbpar.fk_orig_01123 IN (v_evnt_adcional_not)) THEN
            INSERT INTO tv_calculo_008_eventos_calc
            SELECT tbpar.fk_dest_01123,
                   CASE WHEN tbpar.ck_diar_01123 = 1 THEN 0
                        ELSE return_hora_reduzida(p_minuto => coalesce(v_hbas_adcional_not, 0), p_reducao => coalesce(tbpar.vl_fato_01123, 1))
                   END
              FROM hs_tb_01123 tbpar
             WHERE tbpar.fk_id_01120 = v_parametro
               AND tbpar.fk_orig_01123 IN (v_evnt_adcional_not);
        END IF;
    END IF;

    -- Gravando eventos de folha
    INSERT INTO tv_calculo_008_eventos (marcacao, evento, valor)
    SELECT p_data_final, ad.evento, ad.valor FROM tv_calculo_008_eventos_calc ad;

    -- Limpando o fechamento da competência
    DELETE FROM hs_tb_01900 fe
     WHERE fe.fk_id_tb_01170 = p_id_funcionario
       AND datepart('year', fe.dt_fecha_tb_01900) = datepart('year', v_competencia)
       AND datepart('month', fe.dt_fecha_tb_01900) = datepart('month', v_competencia);

    -- ==============================================================================================
    -- Exporta o resumo
    -- (N) normal com decimal, (C) corta decimal, (A) arredonda, (F) arredonda por fração
    -- ==============================================================================================
    v_professor_arredondamento := 'F';
    v_professor_valorfracao    := 79;
    v_contagem_eventos_resumo  := 0;
    v_validacao_eventos_resumo := 'S';

    WHILE coalesce(v_validacao_eventos_resumo, 'N') = 'S' LOOP
        v_validacao_eventos_resumo := 'N';
        v_eventos_resumo_folha     := false;
        v_validado_resumo          := false;

        -- Próximo evento de resumo a apurar
        SELECT tbres.pk_id_tb_01101 AS pk,
               CASE v_categoria WHEN 0 THEN tbres.ck_ctmen_tb_01101
                                WHEN 1 THEN tbres.ck_cthor_tb_01101
                                WHEN 2 THEN tbres.ck_ctest_tb_01101
                                WHEN 3 THEN tbres.ck_ctprof_tb_01101 END AS folha,
               CASE v_categoria WHEN 0 THEN tbres.st_trmen_tb_01101
                                WHEN 1 THEN tbres.st_trhor_tb_01101
                                WHEN 2 THEN tbres.st_trest_tb_01101
                                WHEN 3 THEN tbres.st_trprof_tb_01101 END AS transfe,
               CASE v_categoria WHEN 0 THEN tbres.st_dvmen_tb_01101
                                WHEN 1 THEN tbres.st_dvhor_tb_01101
                                WHEN 2 THEN tbres.st_dvest_tb_01101
                                WHEN 3 THEN tbres.st_dvprof_tb_01101 END AS div
          INTO r
          FROM hs_tb_01101 tbres
         WHERE tbres.pk_id_tb_01101 > v_contagem_eventos_resumo
           AND tbres.ck_excl_tb_01101 = 0
         ORDER BY tbres.pk_id_tb_01101
         LIMIT 1;
        IF FOUND THEN
            v_validacao_eventos_resumo := 'S';
            v_contagem_eventos_resumo  := r.pk;
            v_eventos_resumo_folha     := r.folha;
            v_eventos_resumo_transfe   := r.transfe;
            v_eventos_resumo_div       := r.div;
        END IF;

        IF coalesce(v_validacao_eventos_resumo, 'N') = 'S' THEN
          IF v_eventos_resumo_folha = 1 THEN

            v_soma_valores_evento_folha := 0;

            -- ---------------------------------------------------------------- Horas normais
            IF EXISTS (SELECT 1 FROM hs_tb_01102 tb WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo
                          AND tb.fk_id_tb_01100 IN (v_evnt_horas_normais) AND v_validado_resumo = 0) THEN
                v_validado_resumo := true;

                -- Horas base: cálculo de abatimento
                IF v_apontado = 'H' THEN
                    -- Admissão no mesmo período de fechamento
                    IF datepart('month', v_data_admissao) = datepart('month', v_data_referencia_f)
                       AND datepart('year', v_data_admissao) = datepart('year', v_data_referencia_f) THEN
                        IF v_situacao = 'D' THEN
                            -- horas base do início da admissão até o desligamento
                            IF datepart('month', v_competencia) = datepart('month', p_data_final) THEN
                                v_hora_base := coalesce(datediff('day', v_data_admissao, v_data_referencia_f), 0) * coalesce(v_hora_dsr, 0);
                            ELSE
                                v_hora_base := 0;
                            END IF;
                        ELSE
                            -- horas base do início até o fim (30 dias)
                            IF v_categoria IN (0, 2, 3) THEN
                                v_hora_base := (30 - (datepart('day', v_data_admissao) - 1)) * coalesce(v_hora_dsr, 0);
                            END IF;
                            IF v_categoria = 1 THEN
                                v_hora_base := coalesce(datediff('day', v_data_admissao, v_data_referencia_f) + 1, 0) * coalesce(v_hora_dsr, 0);
                            END IF;
                        END IF;
                    ELSE
                        -- Desligado com admissão fora do período
                        IF v_situacao = 'D' THEN
                            IF datepart('month', v_competencia) = datepart('month', p_data_final) THEN
                                v_hora_base := coalesce(datediff('day', v_data_referencia_i, v_data_referencia_f) + 1, 0) * coalesce(v_hora_dsr, 0);
                            ELSE
                                v_hora_base := 0;
                            END IF;
                        END IF;
                    END IF;

                    -- Somando todos os eventos
                    v_soma_valores_evento_folha := coalesce(v_hora_base, 0) + coalesce((
                        SELECT sum(CASE tb.fk_id_tb_01100
                                       WHEN v_evnt_horas_normais THEN v_hora_base
                                       WHEN v_evnt_dsr THEN (v_dsr_mes * v_hora_dsr)
                                       WHEN v_evnt_dsr_descont THEN (v_dsr_descontado * v_hora_dsr)
                                       WHEN v_evnt_ferias THEN (v_ferias_dia * v_hora_ferias)
                                       WHEN v_evnt_afastamento THEN (v_afastamento_dia * v_hora_afastame)
                                       ELSE coalesce(ev2.total, 0)
                                   END)
                          FROM hs_tb_01102 tb
                          LEFT JOIN (SELECT ev.evento, coalesce(sum(ev.valor), 0) AS total
                                       FROM tv_calculo_008_eventos ev
                                      WHERE ev.marcacao BETWEEN p_data_inicial AND p_data_final
                                      GROUP BY ev.evento) ev2 ON ev2.evento = tb.fk_id_tb_01100
                         WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo
                           AND tb.fk_id_tb_01100 NOT IN (v_evnt_horas_normais)), 0);

                    -- Abatendo da hora base obtida
                    -- *** Obs. Caso seja FREEWAY seta o IF para ( 1 = 2 ); caso não seja ( 1 = 1 ) (provisório) ***
                    IF (1 = 1) THEN
                        -- Abatimento (transferência horas) ou (dias - mensal)
                        v_soma_valores_evento_folha := v_soma_valores_evento_folha - coalesce((
                            SELECT sum(CASE ab.fk_origem_01122
                                           WHEN v_evnt_horas_normais THEN v_hora_base
                                           WHEN v_evnt_dsr THEN (v_dsr_mes * v_hora_dsr)
                                           WHEN v_evnt_dsr_descont THEN (v_dsr_descontado * v_hora_dsr)
                                           WHEN v_evnt_ferias THEN (v_ferias_dia * v_hora_ferias)
                                           WHEN v_evnt_afastamento THEN (v_afastamento_dia * v_hora_afastame)
                                           ELSE coalesce(ev2.total, 0)
                                       END)
                              FROM hs_tb_01122 ab
                              LEFT JOIN (SELECT ev.evento, coalesce(sum(ev.valor), 0) AS total
                                           FROM tv_calculo_008_eventos ev
                                          WHERE ev.marcacao BETWEEN p_data_inicial AND p_data_final
                                          GROUP BY ev.evento) ev2 ON ev2.evento = ab.fk_origem_01122
                             WHERE ab.fk_id_01120 = v_parametro
                               AND ab.st_tip_01122 = 'X'), 0);
                    ELSE
                        -- Ramo inalcançável no original (IF (1 = 1)); mantido para fidelidade.
                        v_soma_valores_evento_folha_dia := 0;
                        v_contagem_dias_diario := p_data_inicial;

                        WHILE v_contagem_dias_diario <= p_data_final LOOP
                            -- SELECT @v = @v + expr (acumulação por linha, arredondando a DECIMAL(12,2))
                            v_soma_valores_evento_folha_dia := v_soma_valores_evento_folha_dia + coalesce((
                                SELECT sum(round((CASE coalesce(tb2.jornada, 0) WHEN 0 THEN 0
                                                       ELSE (coalesce(tb1.total, 0)::numeric / nullif(coalesce(tb2.jornada, 0), 0)::numeric) END)
                                                 * coalesce(v_hora_dsr, 0), 2))
                                  FROM (SELECT ev.evento, coalesce(sum(ev.valor), 0) AS total
                                          FROM tv_calculo_008_eventos ev
                                         WHERE ev.marcacao::date = v_contagem_dias_diario::date
                                           AND coalesce(ev.valor, 0) > 0
                                           AND EXISTS (SELECT a.fk_origem_01122
                                                         FROM hs_tb_01122 a
                                                        WHERE a.fk_id_01120 = v_parametro
                                                          AND a.fk_origem_01122 = ev.evento
                                                          AND a.fk_origem_01122 = 51)
                                         GROUP BY ev.evento) tb1
                                 CROSS JOIN (SELECT CASE datepart('weekday', v_contagem_dias_diario) - 1
                                                        WHEN 0 THEN h.cd_dom_jornada_descontada
                                                        WHEN 1 THEN h.cd_seg_jornada_descontada
                                                        WHEN 2 THEN h.cd_ter_jornada_descontada
                                                        WHEN 3 THEN h.cd_qua_jornada_descontada
                                                        WHEN 4 THEN h.cd_qui_jornada_descontada
                                                        WHEN 5 THEN h.cd_sex_jornada_descontada
                                                        WHEN 6 THEN h.cd_sab_jornada_descontada
                                                    END AS jornada
                                               FROM hs_tb_01310 tbm
                                               JOIN hs_tb_01140 h ON h.cd_codigo = tbm.cd_hor_01310 AND h.ck_excluido = 0
                                              WHERE tbm.fk_func_01170 = p_id_funcionario
                                                AND tbm.dt_data_01310::date = v_contagem_dias_diario::date
                                                AND tbm.st_tip_01310 = 'X'
                                              ORDER BY tbm.pk_id_01310
                                              LIMIT 1) tb2), 0);

                            v_contagem_dias_diario := dateadd('day', 1, v_contagem_dias_diario);
                        END LOOP;

                        v_soma_valores_evento_folha := v_soma_valores_evento_folha - coalesce((
                            SELECT sum(CASE ab.fk_origem_01122
                                           WHEN v_evnt_horas_normais THEN v_hora_base
                                           WHEN v_evnt_dsr THEN (v_dsr_mes * v_hora_dsr)
                                           WHEN v_evnt_dsr_descont THEN (v_dsr_descontado * v_hora_dsr)
                                           WHEN v_evnt_ferias THEN (v_ferias_dia * v_hora_ferias)
                                           WHEN v_evnt_afastamento THEN (v_afastamento_dia * v_hora_afastame)
                                           ELSE coalesce(ev2.total, 0)
                                       END)
                              FROM hs_tb_01122 ab
                              LEFT JOIN (SELECT ev.evento, coalesce(sum(ev.valor), 0) AS total
                                           FROM tv_calculo_008_eventos ev
                                          WHERE ev.marcacao BETWEEN p_data_inicial AND p_data_final
                                            AND ev.evento <> 51
                                          GROUP BY ev.evento) ev2 ON ev2.evento = ab.fk_origem_01122
                             WHERE ab.fk_id_01120 = v_parametro
                               AND ab.st_tip_01122 = 'X'), 0);

                        v_soma_valores_evento_folha := trunc(v_soma_valores_evento_folha - v_soma_valores_evento_folha_dia);
                    END IF;
                ELSE
                    -- Apontado: valor das horas base calculadas
                    v_soma_valores_evento_folha := v_hora_base;

                    v_soma_valores_evento_folha := coalesce(v_hora_base, 0) + coalesce((
                        SELECT sum(ev2.total)
                          FROM hs_tb_01102 tb
                          LEFT JOIN (SELECT ev.evento, coalesce(sum(ev.valor), 0) AS total
                                       FROM tv_calculo_008_eventos ev
                                      WHERE ev.marcacao BETWEEN p_data_inicial AND p_data_final
                                      GROUP BY ev.evento) ev2 ON ev2.evento = tb.fk_id_tb_01100
                         WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo
                           AND tb.fk_id_tb_01100 NOT IN (v_evnt_horas_normais)), 0);
                END IF;

                IF v_soma_valores_evento_folha < 0 THEN
                    v_soma_valores_evento_folha := 0;
                END IF;

                IF v_eventos_resumo_transfe = 'H' THEN
                    INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                    VALUES (p_id_funcionario, v_contagem_eventos_resumo, p_horas_decimal, coalesce(v_soma_valores_evento_folha, 0), v_situacao, p_data_inicial, v_competencia);
                ELSE
                    IF v_categoria = 3 THEN
                        -- Arredondamento professor
                        v_professor_soma := calculo_008_arred_professor(
                            coalesce(coalesce(v_soma_valores_evento_folha, 0)::numeric / nullif(coalesce(v_hora_dsr, 0), 0)::numeric, 0),
                            v_professor_arredondamento, v_professor_valorfracao);
                        INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                        VALUES (p_id_funcionario, v_contagem_eventos_resumo, 'D', coalesce(v_professor_soma, 0), v_situacao, p_data_inicial, v_competencia);
                    ELSE
                        -- (os dois ramos de @EVENTOS_RESUMO_DIV são idênticos no original)
                        INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                        VALUES (p_id_funcionario, v_contagem_eventos_resumo, 'D',
                                coalesce(coalesce(v_soma_valores_evento_folha, 0)::numeric / nullif(coalesce(v_hora_dsr, 0), 0)::numeric, 0),
                                v_situacao, p_data_inicial, v_competencia);
                    END IF;
                END IF;
            END IF;

            -- ---------------------------------------------------------------- DSR
            IF EXISTS (SELECT 1 FROM hs_tb_01102 tb WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo
                          AND tb.fk_id_tb_01100 IN (v_evnt_dsr) AND v_validado_resumo = 0) THEN
                v_validado_resumo := true;

                IF v_situacao = 'D' THEN
                    IF datepart('month', v_competencia) <> datepart('month', p_data_final) THEN
                        v_dsr_mes := 0;
                    END IF;
                END IF;

                v_soma_valores_evento_folha := (v_dsr_mes * v_hora_dsr) + coalesce((
                    SELECT sum(CASE tb.fk_id_tb_01100
                                   WHEN v_evnt_horas_normais THEN v_hora_base
                                   WHEN v_evnt_dsr THEN (v_dsr_mes * v_hora_dsr)
                                   WHEN v_evnt_dsr_descont THEN (v_dsr_descontado * v_hora_dsr)
                                   WHEN v_evnt_ferias THEN (v_ferias_dia * v_hora_ferias)
                                   WHEN v_evnt_afastamento THEN (v_afastamento_dia * v_hora_afastame)
                                   ELSE coalesce(ev2.total, 0)
                               END)
                      FROM hs_tb_01102 tb
                      LEFT JOIN (SELECT ev.evento, coalesce(sum(ev.valor), 0) AS total
                                   FROM tv_calculo_008_eventos ev
                                  WHERE ev.marcacao BETWEEN p_data_inicial AND p_data_final
                                  GROUP BY ev.evento) ev2 ON ev2.evento = tb.fk_id_tb_01100
                     WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo
                       AND tb.fk_id_tb_01100 NOT IN (v_evnt_dsr)), 0);

                IF v_eventos_resumo_transfe = 'H' THEN
                    INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                    VALUES (p_id_funcionario, v_contagem_eventos_resumo, p_horas_decimal, coalesce(v_soma_valores_evento_folha, 0), v_situacao, p_data_inicial, v_competencia);
                ELSE
                    IF v_categoria = 3 THEN
                        v_professor_soma := calculo_008_arred_professor(
                            coalesce(v_soma_valores_evento_folha, 0)::numeric / nullif(coalesce(v_hora_dsr, 0), 0)::numeric,
                            v_professor_arredondamento, v_professor_valorfracao);
                        INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                        VALUES (p_id_funcionario, v_contagem_eventos_resumo, 'D', coalesce(v_professor_soma, 0), v_situacao, p_data_inicial, v_competencia);
                    ELSE
                        -- sem ISNULL no original (divisão por zero -> NULL -> violação de NOT NULL nos dois bancos)
                        INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                        VALUES (p_id_funcionario, v_contagem_eventos_resumo, 'D',
                                coalesce(v_soma_valores_evento_folha, 0)::numeric / nullif(coalesce(v_hora_dsr, 0), 0)::numeric,
                                v_situacao, p_data_inicial, v_competencia);
                    END IF;
                END IF;
            END IF;

            -- ---------------------------------------------------------------- DSR descontado
            IF EXISTS (SELECT 1 FROM hs_tb_01102 tb WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo
                          AND tb.fk_id_tb_01100 IN (v_evnt_dsr_descont) AND v_validado_resumo = 0) THEN
                v_validado_resumo := true;

                IF v_eventos_resumo_transfe = 'H' OR v_eventos_resumo_div = 'M' THEN
                    v_soma_valores_evento_folha := coalesce(coalesce(v_dsr_descontado, 0) * coalesce(v_hora_dsr, 0), 0) + coalesce((
                        SELECT sum(ev2.total)
                          FROM hs_tb_01102 tb
                          LEFT JOIN (SELECT ev.evento, coalesce(sum(ev.valor), 0) AS total
                                       FROM tv_calculo_008_eventos ev
                                      WHERE ev.marcacao BETWEEN p_data_inicial AND p_data_final
                                      GROUP BY ev.evento) ev2 ON ev2.evento = tb.fk_id_tb_01100
                         WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo), 0);
                ELSE
                    v_soma_valores_evento_folha_dia := 0;
                    v_soma_valores_evento_folha_dia := coalesce(v_dsr_descontado, 0);

                    v_soma_valores_evento_folha_dia := v_soma_valores_evento_folha_dia + coalesce((
                        SELECT sum(tb2.diario)
                          FROM hs_tb_01102 tb
                          LEFT JOIN (SELECT tsql_fmt_date(ev.marcacao, 103) AS data,
                                            ev.evento AS id_evento,
                                            a.hor_valor,
                                            coalesce(sum(ev.valor), 0) AS valor,
                                            CASE coalesce(a.hor_valor, 0)
                                                WHEN 0 THEN 0
                                                ELSE (coalesce(sum(ev.valor), 0)::numeric / nullif(coalesce(a.hor_valor, 0), 0)::numeric)
                                            END AS diario
                                       FROM tv_calculo_008_eventos ev
                                       JOIN (SELECT ma.dt_data_01310 AS hor_data,
                                                    CASE datepart('weekday', ma.dt_data_01310)
                                                        WHEN 1 THEN hr.cd_dom_jornada_descontada
                                                        WHEN 2 THEN hr.cd_seg_jornada_descontada
                                                        WHEN 3 THEN hr.cd_ter_jornada_descontada
                                                        WHEN 4 THEN hr.cd_qua_jornada_descontada
                                                        WHEN 5 THEN hr.cd_qui_jornada_descontada
                                                        WHEN 6 THEN hr.cd_sex_jornada_descontada
                                                        WHEN 7 THEN hr.cd_sab_jornada_descontada
                                                    END AS hor_valor
                                               FROM hs_tb_01310 ma
                                               JOIN hs_tb_01140 hr ON hr.cd_codigo = ma.cd_hor_01310 AND hr.ck_excluido = 0 AND ma.st_tip_01310 = 'X'
                                              WHERE ma.fk_func_01170 = p_id_funcionario) a ON a.hor_data::date = ev.marcacao::date
                                      WHERE ev.marcacao BETWEEN p_data_inicial AND p_data_final
                                      GROUP BY tsql_fmt_date(ev.marcacao, 103), ev.evento, a.hor_valor) tb2 ON tb2.id_evento = tb.fk_id_tb_01100
                         WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo), 0);
                END IF;

                IF v_eventos_resumo_transfe = 'H' THEN
                    INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                    VALUES (p_id_funcionario, v_contagem_eventos_resumo, p_horas_decimal, coalesce(v_soma_valores_evento_folha, 0), v_situacao, p_data_inicial, v_competencia);
                ELSE
                    IF v_categoria = 3 THEN
                        v_professor_soma := calculo_008_arred_professor(
                            coalesce(v_soma_valores_evento_folha, 0)::numeric / nullif(coalesce(v_hora_dsr, 0), 0)::numeric,
                            v_professor_arredondamento, v_professor_valorfracao);
                        INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                        VALUES (p_id_funcionario, v_contagem_eventos_resumo, 'D', coalesce(v_professor_soma, 0), v_situacao, p_data_inicial, v_competencia);
                    ELSE
                        IF v_eventos_resumo_div = 'M' THEN
                            INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                            VALUES (p_id_funcionario, v_contagem_eventos_resumo, 'D',
                                    coalesce(coalesce(v_soma_valores_evento_folha, 0)::numeric / nullif(coalesce(v_hora_dsr, 0), 0)::numeric, 0),
                                    v_situacao, p_data_inicial, v_competencia);
                        ELSE
                            INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                            VALUES (p_id_funcionario, v_contagem_eventos_resumo, 'D', coalesce(v_soma_valores_evento_folha_dia, 0), v_situacao, p_data_inicial, v_competencia);
                        END IF;
                    END IF;
                END IF;
            END IF;

            -- ---------------------------------------------------------------- Afastamento
            IF EXISTS (SELECT 1 FROM hs_tb_01102 tb WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo
                          AND tb.fk_id_tb_01100 IN (v_evnt_afastamento) AND v_validado_resumo = 0) THEN
                v_validado_resumo := true;

                v_soma_valores_evento_folha := (v_afastamento_dia * v_hora_dsr) + coalesce((
                    SELECT sum(CASE tb.fk_id_tb_01100
                                   WHEN v_evnt_horas_normais THEN v_hora_base
                                   WHEN v_evnt_dsr THEN (v_dsr_mes * v_hora_dsr)
                                   WHEN v_evnt_dsr_descont THEN (v_dsr_descontado * v_hora_dsr)
                                   WHEN v_evnt_ferias THEN (v_ferias_dia * v_hora_ferias)
                                   WHEN v_evnt_afastamento THEN (v_afastamento_dia * v_hora_afastame)
                                   ELSE coalesce(ev2.total, 0)
                               END)
                      FROM hs_tb_01102 tb
                      LEFT JOIN (SELECT ev.evento, coalesce(sum(ev.valor), 0) AS total
                                   FROM tv_calculo_008_eventos ev
                                  WHERE ev.marcacao BETWEEN p_data_inicial AND p_data_final
                                  GROUP BY ev.evento) ev2 ON ev2.evento = tb.fk_id_tb_01100
                     WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo
                       AND tb.fk_id_tb_01100 NOT IN (v_evnt_afastamento)), 0);

                IF v_eventos_resumo_transfe = 'H' THEN
                    INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                    VALUES (p_id_funcionario, v_contagem_eventos_resumo, p_horas_decimal, coalesce(v_soma_valores_evento_folha, 0), v_situacao, p_data_inicial, v_competencia);
                ELSE
                    IF v_categoria = 3 THEN
                        v_professor_soma := calculo_008_arred_professor(
                            coalesce(coalesce(v_soma_valores_evento_folha, 0)::numeric / nullif(coalesce(v_hora_dsr, 0), 0)::numeric, 0),
                            v_professor_arredondamento, v_professor_valorfracao);
                        INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                        VALUES (p_id_funcionario, v_contagem_eventos_resumo, 'D', coalesce(v_professor_soma, 0), v_situacao, p_data_inicial, v_competencia);
                    ELSE
                        -- (os dois ramos de @EVENTOS_RESUMO_DIV são idênticos no original)
                        INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                        VALUES (p_id_funcionario, v_contagem_eventos_resumo, 'D',
                                coalesce(coalesce(v_soma_valores_evento_folha, 0)::numeric / nullif(coalesce(v_hora_dsr, 0), 0)::numeric, 0),
                                v_situacao, p_data_inicial, v_competencia);
                    END IF;
                END IF;
            END IF;

            -- ---------------------------------------------------------------- Férias
            IF EXISTS (SELECT 1 FROM hs_tb_01102 tb WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo
                          AND tb.fk_id_tb_01100 IN (v_evnt_ferias) AND v_validado_resumo = 0) THEN
                v_validado_resumo := true;

                v_soma_valores_evento_folha := (v_ferias_dia * v_hora_dsr) + coalesce((
                    SELECT sum(CASE tb.fk_id_tb_01100
                                   WHEN v_evnt_horas_normais THEN v_hora_base
                                   WHEN v_evnt_dsr THEN (v_dsr_mes * v_hora_dsr)
                                   WHEN v_evnt_dsr_descont THEN (v_dsr_descontado * v_hora_dsr)
                                   WHEN v_evnt_ferias THEN (v_ferias_dia * v_hora_ferias)
                                   WHEN v_evnt_afastamento THEN (v_afastamento_dia * v_hora_afastame)
                                   ELSE coalesce(ev2.total, 0)
                               END)
                      FROM hs_tb_01102 tb
                      LEFT JOIN (SELECT ev.evento, coalesce(sum(ev.valor), 0) AS total
                                   FROM tv_calculo_008_eventos ev
                                  WHERE ev.marcacao BETWEEN p_data_inicial AND p_data_final
                                  GROUP BY ev.evento) ev2 ON ev2.evento = tb.fk_id_tb_01100
                     WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo
                       AND tb.fk_id_tb_01100 NOT IN (v_evnt_ferias)), 0);

                IF v_eventos_resumo_transfe = 'H' THEN
                    INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                    VALUES (p_id_funcionario, v_contagem_eventos_resumo, p_horas_decimal, coalesce(v_soma_valores_evento_folha, 0), v_situacao, p_data_inicial, v_competencia);
                ELSE
                    IF v_categoria = 3 THEN
                        v_professor_soma := calculo_008_arred_professor(
                            coalesce(coalesce(v_soma_valores_evento_folha, 0)::numeric / nullif(coalesce(v_hora_dsr, 0), 0)::numeric, 0),
                            v_professor_arredondamento, v_professor_valorfracao);
                        INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                        VALUES (p_id_funcionario, v_contagem_eventos_resumo, 'D', coalesce(v_professor_soma, 0), v_situacao, p_data_inicial, v_competencia);
                    ELSE
                        -- (os dois ramos de @EVENTOS_RESUMO_DIV são idênticos no original)
                        INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                        VALUES (p_id_funcionario, v_contagem_eventos_resumo, 'D',
                                coalesce(coalesce(v_soma_valores_evento_folha, 0)::numeric / nullif(coalesce(v_hora_dsr, 0), 0)::numeric, 0),
                                v_situacao, p_data_inicial, v_competencia);
                    END IF;
                END IF;
            END IF;

            -- ---------------------------------------------------------------- Adicional noturno
            IF EXISTS (SELECT 1 FROM hs_tb_01102 tb WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo
                          AND tb.fk_id_tb_01100 IN (v_evnt_adcional_not) AND v_validado_resumo = 0) THEN
                v_validado_resumo := true;

                IF v_tipo_adcional_not = 1 THEN
                    v_soma_valores_evento_folha := coalesce(v_hbas_adcional_not, 0) - coalesce((
                        SELECT sum(CASE ab.fk_origem_01122
                                       WHEN v_evnt_horas_normais THEN v_hora_base
                                       WHEN v_evnt_dsr THEN (v_dsr_mes * v_hora_dsr)
                                       WHEN v_evnt_dsr_descont THEN (v_dsr_descontado * v_hora_dsr)
                                       WHEN v_evnt_ferias THEN (v_ferias_dia * v_hora_ferias)
                                       WHEN v_evnt_afastamento THEN (v_afastamento_dia * v_hora_afastame)
                                       ELSE coalesce(ev2.total, 0)
                                   END)
                          FROM hs_tb_01122 ab
                          LEFT JOIN (SELECT ev.evento, coalesce(sum(ev.valor), 0) AS total
                                       FROM tv_calculo_008_eventos ev
                                      WHERE ev.marcacao BETWEEN p_data_inicial AND p_data_final
                                      GROUP BY ev.evento) ev2 ON ev2.evento = ab.fk_origem_01122
                         WHERE ab.fk_id_01120 = v_parametro
                           AND ab.st_tip_01122 = 'Y'), 0);

                    IF v_soma_valores_evento_folha < 0 THEN
                        v_soma_valores_evento_folha := 0;
                    END IF;
                ELSE
                    -- Somando todos os eventos horas apontado
                    v_soma_valores_evento_folha := coalesce((
                        SELECT sum(CASE tb.fk_id_tb_01100
                                       WHEN v_evnt_horas_normais THEN v_hora_base
                                       WHEN v_evnt_dsr THEN (v_dsr_mes * v_hora_dsr)
                                       WHEN v_evnt_dsr_descont THEN (v_dsr_descontado * v_hora_dsr)
                                       WHEN v_evnt_ferias THEN (v_ferias_dia * v_hora_ferias)
                                       WHEN v_evnt_afastamento THEN (v_afastamento_dia * v_hora_afastame)
                                       ELSE coalesce(ev2.total, 0)
                                   END)
                          FROM hs_tb_01102 tb
                          LEFT JOIN (SELECT ev.evento, coalesce(sum(ev.valor), 0) AS total
                                       FROM tv_calculo_008_eventos ev
                                      WHERE ev.marcacao BETWEEN p_data_inicial AND p_data_final
                                      GROUP BY ev.evento) ev2 ON ev2.evento = tb.fk_id_tb_01100
                         WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo), 0);
                END IF;

                IF v_eventos_resumo_transfe = 'H' THEN
                    INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                    VALUES (p_id_funcionario, v_contagem_eventos_resumo, p_horas_decimal, coalesce(v_soma_valores_evento_folha, 0), v_situacao, p_data_inicial, v_competencia);
                ELSE
                    IF v_categoria = 3 THEN
                        v_professor_soma := calculo_008_arred_professor(
                            coalesce(coalesce(v_soma_valores_evento_folha, 0)::numeric / nullif(coalesce(v_hora_dsr, 0), 0)::numeric, 0),
                            v_professor_arredondamento, v_professor_valorfracao);
                        INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                        VALUES (p_id_funcionario, v_contagem_eventos_resumo, 'D', coalesce(v_professor_soma, 0), v_situacao, p_data_inicial, v_competencia);
                    ELSE
                        -- (os dois ramos de @EVENTOS_RESUMO_DIV são idênticos no original)
                        INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                        VALUES (p_id_funcionario, v_contagem_eventos_resumo, 'D',
                                coalesce(coalesce(v_soma_valores_evento_folha, 0)::numeric / nullif(coalesce(v_hora_dsr, 0), 0)::numeric, 0),
                                v_situacao, p_data_inicial, v_competencia);
                    END IF;
                END IF;
            END IF;

            -- ---------------------------------------------------------------- Apuração (demais eventos)
            IF EXISTS (SELECT 1 FROM hs_tb_01102 tb
                        WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo
                          AND tb.fk_id_tb_01100 NOT IN (v_evnt_horas_normais, v_evnt_dsr, v_evnt_dsr_descont, v_evnt_afastamento, v_evnt_ferias, v_evnt_adcional_not)
                          AND v_validado_resumo = 0) THEN
                v_validado_resumo := true;

                -- Categoria que não é hora aula
                IF NOT (v_categoria = 3 AND v_tem_horaaula = 1) THEN
                    IF v_eventos_resumo_transfe = 'H' OR v_eventos_resumo_div = 'M' THEN
                        v_soma_valores_evento_folha := coalesce((
                            SELECT sum(CASE tb.fk_id_tb_01100
                                           WHEN v_evnt_horas_normais THEN v_hora_base
                                           WHEN v_evnt_dsr THEN (v_dsr_mes * v_hora_dsr)
                                           WHEN v_evnt_dsr_descont THEN (v_dsr_descontado * v_hora_dsr)
                                           WHEN v_evnt_ferias THEN (v_ferias_dia * v_hora_ferias)
                                           WHEN v_evnt_afastamento THEN (v_afastamento_dia * v_hora_afastame)
                                           ELSE coalesce(ev2.total, 0)
                                       END)
                              FROM hs_tb_01102 tb
                              LEFT JOIN (SELECT ev.evento, coalesce(sum(ev.valor), 0) AS total
                                           FROM tv_calculo_008_eventos ev
                                          WHERE ev.marcacao BETWEEN p_data_inicial AND p_data_final
                                          GROUP BY ev.evento) ev2 ON ev2.evento = tb.fk_id_tb_01100
                             WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo), 0);
                    ELSE
                        v_soma_valores_evento_folha_dia := 0;
                        v_contagem_dias_diario := p_data_inicial;

                        WHILE v_contagem_dias_diario <= p_data_final LOOP
                            -- SELECT @v = @v + expr (acumulação por linha, arredondando a DECIMAL(12,2))
                            v_soma_valores_evento_folha_dia := v_soma_valores_evento_folha_dia + coalesce((
                                SELECT sum(round(CASE coalesce(ev1.jornada, 0) WHEN 0 THEN 0
                                                      ELSE (coalesce(ev2.total, 0)::numeric / nullif(coalesce(ev1.jornada, 0), 0)::numeric)
                                                 END, 2))
                                  FROM hs_tb_01102 tb
                                  LEFT JOIN (SELECT ev.evento, coalesce(sum(ev.valor), 0) AS total
                                               FROM tv_calculo_008_eventos ev
                                              WHERE ev.marcacao::date = v_contagem_dias_diario::date
                                              GROUP BY ev.evento) ev2 ON ev2.evento = tb.fk_id_tb_01100
                                 CROSS JOIN (SELECT CASE datepart('weekday', v_contagem_dias_diario) - 1
                                                        WHEN 0 THEN h.cd_dom_jornada_descontada
                                                        WHEN 1 THEN h.cd_seg_jornada_descontada
                                                        WHEN 2 THEN h.cd_ter_jornada_descontada
                                                        WHEN 3 THEN h.cd_qua_jornada_descontada
                                                        WHEN 4 THEN h.cd_qui_jornada_descontada
                                                        WHEN 5 THEN h.cd_sex_jornada_descontada
                                                        WHEN 6 THEN h.cd_sab_jornada_descontada
                                                    END AS jornada
                                               FROM hs_tb_01310 tbm
                                               JOIN hs_tb_01140 h ON h.cd_codigo = tbm.cd_hor_01310 AND h.ck_excluido = 0
                                              WHERE tbm.fk_func_01170 = p_id_funcionario
                                                AND tbm.dt_data_01310::date = v_contagem_dias_diario::date
                                                AND tbm.st_tip_01310 = 'X'
                                              ORDER BY tbm.pk_id_01310
                                              LIMIT 1) ev1
                                 WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo), 0);

                            v_contagem_dias_diario := dateadd('day', 1, v_contagem_dias_diario);
                        END LOOP;
                    END IF;
                ELSE
                    IF v_eventos_resumo_transfe = 'D' OR v_eventos_resumo_div = 'D' THEN
                        v_horaaula_evento      := 0;
                        v_horaaula_valorcalc_b := 0;

                        -- Totalização de horas aula por quantidade
                        WHILE EXISTS (SELECT 1 FROM hs_tb_01102 a
                                        JOIN hs_tb_02020 ha ON ha.fk_01100_auladada = a.fk_id_tb_01100 OR ha.fk_01100_aulanaodada = a.fk_id_tb_01100
                                                            OR ha.fk_01100_aulafalta = a.fk_id_tb_01100 OR ha.fk_01100_aulaperimio = a.fk_id_tb_01100
                                        JOIN hs_tb_01177 fa ON fa.fk_id_02020 = ha.pk_id_02020 AND fa.fk_id_01170 = p_id_funcionario
                                                           AND fa.dt_data_aula::date BETWEEN p_data_inicial::date AND p_data_final::date
                                       WHERE a.fk_id_tb_01101 = v_contagem_eventos_resumo
                                         AND a.fk_id_tb_01100 > v_horaaula_evento) LOOP
                            v_horaaula_valor := 0;

                            -- Primeiro evento
                            SELECT a.fk_id_tb_01100
                              INTO v_horaaula_evento
                              FROM hs_tb_01102 a
                              JOIN hs_tb_02020 ha ON ha.fk_01100_auladada = a.fk_id_tb_01100 OR ha.fk_01100_aulanaodada = a.fk_id_tb_01100
                                                  OR ha.fk_01100_aulafalta = a.fk_id_tb_01100 OR ha.fk_01100_aulaperimio = a.fk_id_tb_01100
                              JOIN hs_tb_01177 fa ON fa.fk_id_02020 = ha.pk_id_02020 AND fa.fk_id_01170 = p_id_funcionario
                                                 AND fa.dt_data_aula::date BETWEEN p_data_inicial::date AND p_data_final::date
                             WHERE a.fk_id_tb_01101 = v_contagem_eventos_resumo
                               AND a.fk_id_tb_01100 > v_horaaula_evento
                             ORDER BY a.fk_id_tb_01100
                             LIMIT 1;

                            -- Fator
                            v_horaaula_tempo := NULL;
                            v_horaaula_tempo := (SELECT min(b.vl_tempo)
                                                   FROM hs_tb_02020 b
                                                   JOIN hs_tb_01177 fa ON fa.fk_id_02020 = b.pk_id_02020 AND fa.fk_id_01170 = p_id_funcionario
                                                                      AND fa.dt_data_aula::date BETWEEN p_data_inicial::date AND p_data_final::date
                                                  WHERE b.fk_01100_auladada = v_horaaula_evento
                                                     OR b.fk_01100_aulanaodada = v_horaaula_evento
                                                     OR b.fk_01100_aulafalta = v_horaaula_evento
                                                     OR b.fk_01100_aulaperimio = v_horaaula_evento);

                            v_horaaula_valordata   := p_data_inicial;
                            v_horaaula_valorcalc_a := 0;

                            WHILE v_horaaula_valordata <= p_data_final LOOP
                                v_horaaula_valorcalc_a := v_horaaula_valorcalc_a + (
                                    SELECT CASE coalesce(v_horaaula_tempo, -1)
                                               WHEN -1 THEN 0
                                               ELSE coalesce(round(round(coalesce(sum(c.valor), 0)::numeric, 1)
                                                                   / nullif(coalesce(v_horaaula_tempo, 0), 0)::numeric, 1), 0)
                                           END
                                      FROM tv_calculo_008_eventos c
                                     WHERE c.marcacao::date = v_horaaula_valordata::date
                                       AND c.evento = v_horaaula_evento);

                                v_horaaula_valordata := dateadd('day', 1, v_horaaula_valordata);
                            END LOOP;

                            IF v_horaaula_valorcalc_a >= 0 THEN
                                v_horaaula_valorcalc_b := v_horaaula_valorcalc_b + v_horaaula_valorcalc_a;
                            END IF;
                        END LOOP;

                        -- DECIMAL(11,1) -> INT trunca
                        v_soma_valores_evento_folha := trunc(v_horaaula_valorcalc_b);
                    ELSE
                        v_soma_valores_evento_folha := coalesce((
                            SELECT sum(CASE tb.fk_id_tb_01100
                                           WHEN v_evnt_horas_normais THEN v_hora_base
                                           WHEN v_evnt_dsr THEN (v_dsr_mes * v_hora_dsr)
                                           WHEN v_evnt_dsr_descont THEN (v_dsr_descontado * v_hora_dsr)
                                           WHEN v_evnt_ferias THEN (v_ferias_dia * v_hora_ferias)
                                           WHEN v_evnt_afastamento THEN (v_afastamento_dia * v_hora_afastame)
                                           ELSE coalesce(ev2.total, 0)
                                       END)
                              FROM hs_tb_01102 tb
                              LEFT JOIN (SELECT ev.evento, coalesce(sum(ev.valor), 0) AS total
                                           FROM tv_calculo_008_eventos ev
                                          WHERE ev.marcacao BETWEEN p_data_inicial AND p_data_final
                                          GROUP BY ev.evento) ev2 ON ev2.evento = tb.fk_id_tb_01100
                             WHERE tb.fk_id_tb_01101 = v_contagem_eventos_resumo), 0);
                    END IF;
                END IF;

                IF v_eventos_resumo_transfe = 'H' THEN
                    INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                    VALUES (p_id_funcionario, v_contagem_eventos_resumo, p_horas_decimal, coalesce(v_soma_valores_evento_folha, 0), v_situacao, p_data_inicial, v_competencia);
                ELSE
                    IF v_categoria = 3 THEN
                        IF v_eventos_resumo_div = 'M' THEN
                            v_professor_soma := calculo_008_arred_professor(
                                coalesce(v_soma_valores_evento_folha, 0)::numeric / nullif(coalesce(v_hora_dsr, 0), 0)::numeric,
                                v_professor_arredondamento, v_professor_valorfracao);
                            INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                            VALUES (p_id_funcionario, v_contagem_eventos_resumo, 'D', coalesce(v_professor_soma, 0), v_situacao, p_data_inicial, v_competencia);
                        ELSE
                            INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                            VALUES (p_id_funcionario, v_contagem_eventos_resumo, 'D', coalesce(v_horaaula_valorcalc_b, 0), v_situacao, p_data_inicial, v_competencia);
                        END IF;
                    ELSE
                        IF v_eventos_resumo_div = 'M' THEN
                            -- sem ISNULL no original
                            INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                            VALUES (p_id_funcionario, v_contagem_eventos_resumo, 'D',
                                    coalesce(v_soma_valores_evento_folha, 0)::numeric / nullif(coalesce(v_hora_dsr, 0), 0)::numeric,
                                    v_situacao, p_data_inicial, v_competencia);
                        ELSE
                            INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                            VALUES (p_id_funcionario, v_contagem_eventos_resumo, 'D', coalesce(v_soma_valores_evento_folha_dia, 0), v_situacao, p_data_inicial, v_competencia);
                        END IF;
                    END IF;
                END IF;
            END IF;
          END IF;
        END IF;
    END LOOP;

    -- ==============================================================================================
    -- Lançamentos manuais
    -- ==============================================================================================
    v_lancamento_id := 0;

    WHILE v_lancamento_id > -1 LOOP
        v_lancamento_id_resumo := 0;
        v_lancamento_tipo      := '';
        v_lancamento_valor     := 0;

        IF EXISTS (SELECT 1 FROM hs_tb_01360 a
                     JOIN hs_tb_01361 b ON b.fk_id_tb_01360 = a.pk_id_tb_01360
                    WHERE ((a.cd_mes = datepart('month', v_competencia) AND a.cd_ano = datepart('year', v_competencia))
                           OR (a.ck_repete = 1))
                      AND b.fk_id_tb_01170 = p_id_funcionario
                      AND a.pk_id_tb_01360 > v_lancamento_id) THEN

            SELECT a.pk_id_tb_01360 AS id, a.fk_id_tb_01101 AS id_resumo, a.st_tipo AS tipo, b.vl_valor AS valor
              INTO r
              FROM hs_tb_01360 a
              JOIN hs_tb_01361 b ON b.fk_id_tb_01360 = a.pk_id_tb_01360
             WHERE ((a.cd_mes = datepart('month', v_competencia) AND a.cd_ano = datepart('year', v_competencia))
                    OR (a.ck_repete = 1))
               AND b.fk_id_tb_01170 = p_id_funcionario
               AND a.pk_id_tb_01360 > v_lancamento_id
             ORDER BY a.pk_id_tb_01360
             LIMIT 1;
            v_lancamento_id        := r.id;
            v_lancamento_id_resumo := r.id_resumo;
            v_lancamento_tipo      := r.tipo;
            v_lancamento_valor     := r.valor;

            IF v_lancamento_id IS NOT NULL AND v_lancamento_id_resumo > 0 THEN
                IF EXISTS (SELECT 1 FROM hs_tb_01900 a
                            WHERE datepart('month', a.dt_fecha_tb_01900) = datepart('month', v_competencia)
                              AND datepart('year', a.dt_fecha_tb_01900) = datepart('year', v_competencia)
                              AND a.fk_id_tb_01170 = p_id_funcionario
                              AND a.st_tip_tb_01900 = v_lancamento_tipo
                              AND a.fk_id_tb_01101 = v_lancamento_id_resumo
                              AND a.st_sit_tb_01900 = v_situacao) THEN
                    UPDATE hs_tb_01900 a
                       SET nm_val_tb_01900 = a.nm_val_tb_01900 + v_lancamento_valor
                     WHERE datepart('month', a.dt_fecha_tb_01900) = datepart('month', v_competencia)
                       AND datepart('year', a.dt_fecha_tb_01900) = datepart('year', v_competencia)
                       AND a.fk_id_tb_01170 = p_id_funcionario
                       AND a.st_tip_tb_01900 = v_lancamento_tipo
                       AND a.fk_id_tb_01101 = v_lancamento_id_resumo
                       AND a.st_sit_tb_01900 = v_situacao;
                ELSE
                    INSERT INTO hs_tb_01900 (fk_id_tb_01170, fk_id_tb_01101, st_tip_tb_01900, nm_val_tb_01900, st_sit_tb_01900, dt_inicio_tb_01900, dt_fecha_tb_01900)
                    VALUES (p_id_funcionario, v_lancamento_id_resumo, v_lancamento_tipo, v_lancamento_valor, v_situacao, p_data_inicial, v_competencia);
                END IF;
            END IF;
        ELSE
            v_lancamento_id := -9999;
        END IF;
    END LOOP;

    -- Reflexo de adicional noturno e HE (personalização ATVOS)
    IF v_reflexo_dsr IS NOT NULL AND v_reflexo_dsr <> 0 THEN
        CALL retorna_reflexo_he_adnot(p_id_funcionario    => p_id_funcionario,
                                      p_idevento_reflexo  => v_reflexo_dsr,
                                      p_situacao          => v_situacao,
                                      p_data_inicial      => p_data_inicial,
                                      p_data_final        => p_data_final);
    END IF;

    DROP TABLE IF EXISTS tv_calculo_008_eventos;
    DROP TABLE IF EXISTS tv_calculo_008_ev_valid;
    DROP TABLE IF EXISTS tv_calculo_008_ev_valid2;
    DROP TABLE IF EXISTS tv_calculo_008_eventos_calc;
    DROP TABLE IF EXISTS tv_calculo_008_faltas_injustificadas;
    DROP TABLE IF EXISTS tv_calculo_008_horesc_trab;
EXCEPTION WHEN OTHERS THEN
    DROP TABLE IF EXISTS tv_calculo_008_eventos;
    DROP TABLE IF EXISTS tv_calculo_008_ev_valid;
    DROP TABLE IF EXISTS tv_calculo_008_ev_valid2;
    DROP TABLE IF EXISTS tv_calculo_008_eventos_calc;
    DROP TABLE IF EXISTS tv_calculo_008_faltas_injustificadas;
    DROP TABLE IF EXISTS tv_calculo_008_horesc_trab;
    RAISE;
END $calc$
$exec$;
    END IF;
END
$do$;
