-- PE-13: liberação do cadastro de rostos pelo app. Além da do RH (login + senha do site), agora também a do GESTOR DE
-- PESSOAS (rosto conferido no servidor): fk_gestor_pessoa guarda o colaborador gestor, para o servidor conferir a cada uso
-- se ele ainda é gestor (tirar a marcação corta a liberação na hora). A tabela era criada pela API na 1ª liberação
-- (PessoasRotas.garantirGrant); aqui ela passa a existir já com a coluna.
CREATE TABLE IF NOT EXISTS faces_grants_api (
    pk_id             serial PRIMARY KEY,
    ds_hash           char(64) UNIQUE NOT NULL,
    ds_login          text NOT NULL,
    ds_tenant         text NOT NULL,
    ds_empresas       text,
    dt_criado         timestamp DEFAULT now(),
    dt_expira         timestamp NOT NULL,
    ck_ativo          boolean DEFAULT true
);
ALTER TABLE faces_grants_api ADD COLUMN IF NOT EXISTS fk_gestor_pessoa int;
