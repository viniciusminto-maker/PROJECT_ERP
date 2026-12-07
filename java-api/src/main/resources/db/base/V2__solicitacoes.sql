-- Solicitações do app (marcação esquecida, abono, atestado com foto). Antes era criada na 1ª requisição (SolicitacoesRotas.garantir);
-- agora é migração versionada. IF NOT EXISTS: nas bases em que a tabela já existe, só confere.
CREATE TABLE IF NOT EXISTS solicitacoes_api (
    pk_id            serial PRIMARY KEY,
    fk_pessoa        int NOT NULL,
    ds_tipo          varchar(12) NOT NULL,
    dt_dia           date NOT NULL,
    dt_ate           date,
    js_horas         jsonb,
    ds_motivo        text,
    bl_foto          bytea,
    ds_foto_tipo     varchar(20),
    ds_status        varchar(12) NOT NULL DEFAULT 'PENDENTE',
    ds_resposta      text,
    ds_resultado     text,
    dt_criado        timestamp NOT NULL DEFAULT localtimestamp,
    ds_origem        text,
    dt_decidido      timestamp,
    ds_decidido_por  text
);
CREATE INDEX IF NOT EXISTS ix_solic_status ON solicitacoes_api (ds_status, dt_criado);
CREATE INDEX IF NOT EXISTS ix_solic_pessoa ON solicitacoes_api (fk_pessoa, dt_criado);
-- abono/atestado: o evento calculado no dia que o colaborador escolheu abonar
ALTER TABLE solicitacoes_api ADD COLUMN IF NOT EXISTS nr_evento_origem int, ADD COLUMN IF NOT EXISTS ds_evento_origem text;
