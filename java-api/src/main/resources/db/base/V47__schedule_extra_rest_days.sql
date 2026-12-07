-- Horário com qualquer combinação de dias (escala 5x2, 4x3, dois dias compensados...).
-- cd_dsr e cd_compensado continuam com o primeiro dia (na ordem da semana) de DSR e de Compensado, como sempre.
-- Os outros dias ficam em cd_dsr_extra e cd_compensado_extra, um bit por dia da semana (bit 0 = domingo ... bit 6 =
-- sábado; 0 ou vazio = nenhum). Colunas novas, vazias: nenhum horário existente muda.
ALTER TABLE hs_tb_01140 ADD COLUMN IF NOT EXISTS cd_dsr_extra smallint;
ALTER TABLE hs_tb_01140 ADD COLUMN IF NOT EXISTS cd_compensado_extra smallint;

-- Parâmetro: numa semana com mais de um DSR, a falta acima da tolerância desconta todos os DSR da semana (true) ou
-- só um (vazio/false, como sempre foi).
ALTER TABLE hs_tb_01120 ADD COLUMN IF NOT EXISTS ck_dsr_desconta_todos boolean;
