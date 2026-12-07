-- ml-7 (17/11/2026): bloqueio do login no banco, não mais na memória (Auth.FAILURES), para valer com mais de uma
-- instância da API. Uma linha por chave ("u:<ip>:<login>", "ip:<ip>", "login:<login>"): erros seguidos e até quando a
-- chave fica travada. Mesma regra de antes: cada erro renova os 15 min; acertar a senha apaga a chave do usuário.
-- Tabela nova, já com nomes em inglês.
CREATE TABLE IF NOT EXISTS login_attempts_api (
    attempt_key   VARCHAR(200) PRIMARY KEY,
    failures      INTEGER NOT NULL,
    locked_until  TIMESTAMPTZ NOT NULL
);
CREATE INDEX IF NOT EXISTS ix_login_attempts_locked_until ON login_attempts_api (locked_until);
