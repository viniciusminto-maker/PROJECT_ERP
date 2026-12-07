-- Revisão Q1 (04/11/2026): relatorio_funcionario_01 (herdada do T-SQL) montava SQL com fragmentos da tabela de filtros
-- (tipos 28 "data fixa" e 29 "intervalo") e rodava com EXECUTE, sem parâmetro. Nada no sistema usa esses dois filtros; aqui
-- eles passam a recusar com uma mensagem clara. Só mexe onde a rotina existe e só nos dois EXECUTE (o resto fica igual).
DO $q1$
DECLARE
    f oid;
    def text;
    novo text;
BEGIN
    FOR f IN SELECT p.oid FROM pg_proc p WHERE p.proname = 'relatorio_funcionario_01' AND p.pronamespace = current_schema()::regnamespace LOOP
        def := pg_get_functiondef(f);
        novo := regexp_replace(def, 'EXECUTE\s+''INSERT INTO tv_relatorio_funcionario_01_data_fixa[^;]*;',
            'RAISE EXCEPTION ''Filtros de data fixa e intervalo (tipos 28 e 29) desativados por segurança: montavam SQL dinâmico (revisão Q1).'';', 'g');
        IF novo <> def THEN EXECUTE novo; END IF;
    END LOOP;
END $q1$;
