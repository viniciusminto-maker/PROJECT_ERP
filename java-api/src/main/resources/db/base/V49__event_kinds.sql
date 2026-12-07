-- Categoria do evento para as regras que antes liam a descrição por regex (revisão: renomear "Atraso" para "Atrasos"
-- fazia a sugestão de ponto ignorar o evento sem erro nenhum). Tabela NOVA, ao lado do evento (hs_tb_01100, tabela do
-- Saturno, não é alterada: nas bases reais as linhas apontam para usuário inexistente por uma FK NOT VALID e o
-- PostgreSQL recusa qualquer UPDATE delas):
--   suggestion_kind    (sugestão de ponto): 'absence' (falta/débito), 'surplus' (extra/crédito), 'bank' (outro
--                      desvio: banco de horas) ou 'none' (não é desvio);
--   inconsistency_kind (tratamento coletivo): 'absence' (falta), 'late' (atraso), 'early_leave' (saída antecipada) ou
--                      'none'.
-- Evento sem linha aqui = ainda não classificado: a API classifica pela descrição (model/EventKinds.java), como antes.
-- Sem FK para hs_tb_01100 (event_id = pk_id_01100). O preenchimento usa exatamente os mesmos padrões e a mesma
-- precedência da API (EventKindsTest confere); ds_desc_01100 tem ordenação não determinística (ci_as), que não aceita
-- regex: a comparação usa COLLATE "default" (as letras acentuadas já estão nas duas caixas). Só insere o que falta:
-- rodar de novo não altera nada.
CREATE TABLE IF NOT EXISTS event_kinds (
    event_id integer PRIMARY KEY,
    suggestion_kind varchar(10) NOT NULL,
    inconsistency_kind varchar(12) NOT NULL
);

INSERT INTO event_kinds (event_id, suggestion_kind, inconsistency_kind)
SELECT pk_id_01100,
       CASE
           WHEN (coalesce(ds_desc_01100, '') COLLATE "default") ~* 'ATRASO|FALTA|D[EÉé]BITO|SA[IÍí]DA ANTECIP' THEN 'absence'
           WHEN (coalesce(ds_desc_01100, '') COLLATE "default") ~* 'EXTRA|CR[EÉé]DITO' THEN 'surplus'
           WHEN (coalesce(ds_desc_01100, '') COLLATE "default") ~* 'ATRASO|SA[IÍí]DA ANTECIP|FALTA|EXTRA|CR[EÉé]DITO|D[EÉé]BITO|BANCO' THEN 'bank'
           ELSE 'none'
       END,
       CASE
           WHEN (coalesce(ds_desc_01100, '') COLLATE "default") ~* 'FALTA' THEN 'absence'
           WHEN (coalesce(ds_desc_01100, '') COLLATE "default") ~* 'ATRASO' THEN 'late'
           WHEN (coalesce(ds_desc_01100, '') COLLATE "default") ~* 'SA[IÍí]DA ANTECIPADA|SAIDAS ANTECIPADAS' THEN 'early_leave'
           ELSE 'none'
       END
  FROM hs_tb_01100
    ON CONFLICT (event_id) DO NOTHING;
