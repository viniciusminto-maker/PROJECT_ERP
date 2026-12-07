-- NR-1 (ml-7): the action "C" (Consulta) of the operations log. The Saturno list of log actions has no "C"; every query
-- of the NR-1 emotional index (sensitive data, master only) is logged with it. It was inserted at run time on the first
-- query (Nr1DAO.ensureQueryAction); now it is a migration, idempotent (only when missing).
INSERT INTO dt_evento_acao_log (id_evento_acao_log, ds_abreviacao, ds_acao_evento_log)
SELECT next_id, 'C', 'Consulta'
  FROM (SELECT COALESCE(max(id_evento_acao_log), 0) + 1 AS next_id FROM dt_evento_acao_log) n
 WHERE NOT EXISTS (SELECT 1 FROM dt_evento_acao_log WHERE ds_abreviacao = 'C');
