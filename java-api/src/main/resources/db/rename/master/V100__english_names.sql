-- GERADO junto com docs/contrato/banco.md (ml-7). DESLIGADA: esta pasta (db/rename/master) fica fora das locations do Flyway
-- até TODOS os módulos estarem migrados para o padrão novo (os DAOs antigos ainda usam os nomes velhos). Como ligar:
-- docs/contrato/banco.md, seção "Como ligar". Só renomeia (sem copiar dado) e é idempotente: pula o que já tem o nome novo.
-- Tem de rodar com o papel DONO das tabelas (o PG_USER administrativo), porque as trilhas de auditoria não são do papel
-- da aplicação no servidor (deploy/linux/papeis.sql).

CREATE OR REPLACE FUNCTION pg_temp.rename_table(old_name text, new_name text) RETURNS void LANGUAGE plpgsql AS $f$
BEGIN
    IF old_name <> new_name AND to_regclass(quote_ident(old_name)) IS NOT NULL AND to_regclass(quote_ident(new_name)) IS NULL THEN
        EXECUTE format('ALTER TABLE %I RENAME TO %I', old_name, new_name);
    END IF;
END $f$;
CREATE OR REPLACE FUNCTION pg_temp.rename_column(table_name text, old_name text, new_name text) RETURNS void LANGUAGE plpgsql AS $f$
BEGIN
    IF to_regclass(quote_ident(table_name)) IS NOT NULL AND EXISTS (SELECT 1 FROM information_schema.columns
            WHERE table_schema = current_schema() AND information_schema.columns.table_name = rename_column.table_name AND column_name = old_name) THEN
        EXECUTE format('ALTER TABLE %I RENAME COLUMN %I TO %I', table_name, old_name, new_name);
    END IF;
END $f$;

-- usuarios_api -> users_api
SELECT pg_temp.rename_table('usuarios_api', 'users_api');
SELECT pg_temp.rename_column('users_api', 'pk_id_usuario', 'id');
SELECT pg_temp.rename_column('users_api', 'ds_login', 'login');
SELECT pg_temp.rename_column('users_api', 'ds_senha', 'password_hash');
SELECT pg_temp.rename_column('users_api', 'ds_tenant', 'tenant');
SELECT pg_temp.rename_column('users_api', 'ck_ativo', 'active');
SELECT pg_temp.rename_column('users_api', 'dt_criacao', 'created_at');
SELECT pg_temp.rename_column('users_api', 'dt_ultimo_login', 'last_login_at');
SELECT pg_temp.rename_column('users_api', 'ck_gerir_usuarios', 'can_manage_users');
SELECT pg_temp.rename_column('users_api', 'ck_master', 'master');
SELECT pg_temp.rename_column('users_api', 'ds_senha_off', 'offline_password_hash');
SELECT pg_temp.rename_column('users_api', 'ck_mfa', 'mfa_enabled');
SELECT pg_temp.rename_column('users_api', 'ds_mfa_segredo', 'mfa_secret');
SELECT pg_temp.rename_column('users_api', 'ds_mfa_pendente', 'mfa_pending_secret');
SELECT pg_temp.rename_column('users_api', 'nr_mfa_passo', 'mfa_last_step');
SELECT pg_temp.rename_column('users_api', 'dt_senha', 'password_changed_at');

-- sessoes_api -> sessions_api
SELECT pg_temp.rename_table('sessoes_api', 'sessions_api');
SELECT pg_temp.rename_column('sessions_api', 'pk_id_sessao', 'id');
SELECT pg_temp.rename_column('sessions_api', 'ds_token', 'token_hash');
SELECT pg_temp.rename_column('sessions_api', 'ds_refresh', 'refresh_hash');
SELECT pg_temp.rename_column('sessions_api', 'ds_login', 'login');
SELECT pg_temp.rename_column('sessions_api', 'ds_tenant', 'tenant');
SELECT pg_temp.rename_column('sessions_api', 'dt_criacao', 'created_at');
SELECT pg_temp.rename_column('sessions_api', 'dt_expira', 'expires_at');
SELECT pg_temp.rename_column('sessions_api', 'dt_refresh_exp', 'refresh_expires_at');
SELECT pg_temp.rename_column('sessions_api', 'dt_ultimo_uso', 'last_used_at');
SELECT pg_temp.rename_column('sessions_api', 'ck_ativo', 'active');

-- dispositivos_api -> devices_api
SELECT pg_temp.rename_table('dispositivos_api', 'devices_api');
SELECT pg_temp.rename_column('devices_api', 'pk_id_dispositivo', 'id');
SELECT pg_temp.rename_column('devices_api', 'ds_token', 'token_hash');
SELECT pg_temp.rename_column('devices_api', 'ds_nome', 'name');
SELECT pg_temp.rename_column('devices_api', 'ds_tenant', 'tenant');
SELECT pg_temp.rename_column('devices_api', 'ds_local', 'location');
SELECT pg_temp.rename_column('devices_api', 'ck_ativo', 'active');
SELECT pg_temp.rename_column('devices_api', 'dt_criacao', 'created_at');
SELECT pg_temp.rename_column('devices_api', 'dt_ultimo_uso', 'last_used_at');
SELECT pg_temp.rename_column('devices_api', 'ds_empresas', 'company_ids');
SELECT pg_temp.rename_column('devices_api', 'ds_token_cifrado', 'token_encrypted');

-- senhas_hist_api -> password_history_api
SELECT pg_temp.rename_table('senhas_hist_api', 'password_history_api');
SELECT pg_temp.rename_column('password_history_api', 'pk_id', 'id');
SELECT pg_temp.rename_column('password_history_api', 'fk_id_usuario', 'user_id');
SELECT pg_temp.rename_column('password_history_api', 'ds_hash', 'password_hash');
SELECT pg_temp.rename_column('password_history_api', 'dt_troca', 'changed_at');

-- usuarios_empresas_api -> user_companies_api
SELECT pg_temp.rename_table('usuarios_empresas_api', 'user_companies_api');
SELECT pg_temp.rename_column('user_companies_api', 'pk_id', 'id');
SELECT pg_temp.rename_column('user_companies_api', 'fk_id_usuario', 'user_id');
SELECT pg_temp.rename_column('user_companies_api', 'ds_tenant', 'tenant');
SELECT pg_temp.rename_column('user_companies_api', 'fk_empresa', 'company_id');

-- tenants_api -> tenants_api
SELECT pg_temp.rename_table('tenants_api', 'tenants_api');
SELECT pg_temp.rename_column('tenants_api', 'ds_tenant', 'tenant');
SELECT pg_temp.rename_column('tenants_api', 'ds_label', 'label');
SELECT pg_temp.rename_column('tenants_api', 'ds_database', 'database_name');
SELECT pg_temp.rename_column('tenants_api', 'ds_schema', 'schema_name');
SELECT pg_temp.rename_column('tenants_api', 'ck_ativo', 'active');
SELECT pg_temp.rename_column('tenants_api', 'dt_criacao', 'created_at');

-- bases_cancelamento_api -> tenant_cancellations_api
SELECT pg_temp.rename_table('bases_cancelamento_api', 'tenant_cancellations_api');
SELECT pg_temp.rename_column('tenant_cancellations_api', 'ds_tenant', 'tenant');
SELECT pg_temp.rename_column('tenant_cancellations_api', 'dt_cancelamento', 'cancellation_date');
SELECT pg_temp.rename_column('tenant_cancellations_api', 'ds_motivo', 'reason');
SELECT pg_temp.rename_column('tenant_cancellations_api', 'ds_por', 'requested_by');
SELECT pg_temp.rename_column('tenant_cancellations_api', 'dt_registro', 'registered_at');
SELECT pg_temp.rename_column('tenant_cancellations_api', 'ds_situacao', 'status');
SELECT pg_temp.rename_column('tenant_cancellations_api', 'ds_resultado', 'result');
SELECT pg_temp.rename_column('tenant_cancellations_api', 'dt_processado', 'processed_at');
SELECT pg_temp.rename_column('tenant_cancellations_api', 'ds_reativar', 'reactivation');

-- bases_ativacoes_api -> tenant_activations_api
SELECT pg_temp.rename_table('bases_ativacoes_api', 'tenant_activations_api');
SELECT pg_temp.rename_column('tenant_activations_api', 'pk_id', 'id');
SELECT pg_temp.rename_column('tenant_activations_api', 'ds_tenant', 'tenant');
SELECT pg_temp.rename_column('tenant_activations_api', 'dt_quando', 'happened_at');
SELECT pg_temp.rename_column('tenant_activations_api', 'ds_login', 'login');
SELECT pg_temp.rename_column('tenant_activations_api', 'ds_ip', 'ip');
SELECT pg_temp.rename_column('tenant_activations_api', 'ds_situacao_antes', 'previous_status');
SELECT pg_temp.rename_column('tenant_activations_api', 'ds_motivo', 'reason');
SELECT pg_temp.rename_column('tenant_activations_api', 'ds_documento', 'document');
SELECT pg_temp.rename_column('tenant_activations_api', 'ds_anexo_nome', 'attachment_name');
SELECT pg_temp.rename_column('tenant_activations_api', 'ds_anexo_tipo', 'attachment_type');
SELECT pg_temp.rename_column('tenant_activations_api', 'bt_anexo', 'attachment');

-- ia_auditoria_api -> ai_audit_api
SELECT pg_temp.rename_table('ia_auditoria_api', 'ai_audit_api');
SELECT pg_temp.rename_column('ai_audit_api', 'pk_id', 'id');
SELECT pg_temp.rename_column('ai_audit_api', 'dt_quando', 'happened_at');
SELECT pg_temp.rename_column('ai_audit_api', 'ds_login', 'login');
SELECT pg_temp.rename_column('ai_audit_api', 'ds_tenant', 'tenant');
SELECT pg_temp.rename_column('ai_audit_api', 'ds_tela', 'screen');
SELECT pg_temp.rename_column('ai_audit_api', 'ds_pergunta', 'question');
SELECT pg_temp.rename_column('ai_audit_api', 'ds_resposta', 'answer');
SELECT pg_temp.rename_column('ai_audit_api', 'ds_ferramentas', 'tools');
SELECT pg_temp.rename_column('ai_audit_api', 'ds_acoes', 'actions');
SELECT pg_temp.rename_column('ai_audit_api', 'ck_erro', 'error');

-- almox_cred_api -> warehouse_credentials_api
SELECT pg_temp.rename_table('almox_cred_api', 'warehouse_credentials_api');
SELECT pg_temp.rename_column('warehouse_credentials_api', 'pk_id', 'id');
SELECT pg_temp.rename_column('warehouse_credentials_api', 'ds_hash', 'credential_hash');
SELECT pg_temp.rename_column('warehouse_credentials_api', 'ds_login', 'login');
SELECT pg_temp.rename_column('warehouse_credentials_api', 'ds_tenant', 'tenant');
SELECT pg_temp.rename_column('warehouse_credentials_api', 'fk_dispositivo', 'device_id');
SELECT pg_temp.rename_column('warehouse_credentials_api', 'dt_criado', 'created_at');
SELECT pg_temp.rename_column('warehouse_credentials_api', 'dt_expira', 'expires_at');
SELECT pg_temp.rename_column('warehouse_credentials_api', 'ck_ativo', 'active');

-- faces_grants_api -> face_grants_api
SELECT pg_temp.rename_table('faces_grants_api', 'face_grants_api');
SELECT pg_temp.rename_column('face_grants_api', 'pk_id', 'id');
SELECT pg_temp.rename_column('face_grants_api', 'ds_hash', 'grant_hash');
SELECT pg_temp.rename_column('face_grants_api', 'ds_login', 'login');
SELECT pg_temp.rename_column('face_grants_api', 'ds_tenant', 'tenant');
SELECT pg_temp.rename_column('face_grants_api', 'ds_empresas', 'company_ids');
SELECT pg_temp.rename_column('face_grants_api', 'dt_criado', 'created_at');
SELECT pg_temp.rename_column('face_grants_api', 'dt_expira', 'expires_at');
SELECT pg_temp.rename_column('face_grants_api', 'ck_ativo', 'active');
SELECT pg_temp.rename_column('face_grants_api', 'fk_gestor_pessoa', 'manager_person_id');

-- epi_caepi_api -> ppe_ca_catalog_api
SELECT pg_temp.rename_table('epi_caepi_api', 'ppe_ca_catalog_api');
SELECT pg_temp.rename_column('ppe_ca_catalog_api', 'ca', 'ca_number');
SELECT pg_temp.rename_column('ppe_ca_catalog_api', 'validade', 'valid_until');
SELECT pg_temp.rename_column('ppe_ca_catalog_api', 'situacao', 'status');
SELECT pg_temp.rename_column('ppe_ca_catalog_api', 'fabricante', 'manufacturer');
SELECT pg_temp.rename_column('ppe_ca_catalog_api', 'natureza', 'nature');
SELECT pg_temp.rename_column('ppe_ca_catalog_api', 'equipamento', 'equipment');
SELECT pg_temp.rename_column('ppe_ca_catalog_api', 'descricao', 'description');
SELECT pg_temp.rename_column('ppe_ca_catalog_api', 'marca', 'brand');
SELECT pg_temp.rename_column('ppe_ca_catalog_api', 'referencia', 'reference');
SELECT pg_temp.rename_column('ppe_ca_catalog_api', 'cor', 'color');
SELECT pg_temp.rename_column('ppe_ca_catalog_api', 'aprovado_para', 'approved_for');
SELECT pg_temp.rename_column('ppe_ca_catalog_api', 'norma', 'standard');
SELECT pg_temp.rename_column('ppe_ca_catalog_api', 'atualizado_em', 'updated_at');

-- feriados_api_cache -> holiday_cache_api
SELECT pg_temp.rename_table('feriados_api_cache', 'holiday_cache_api');
SELECT pg_temp.rename_column('holiday_cache_api', 'ano', 'year');
SELECT pg_temp.rename_column('holiday_cache_api', 'uf', 'state');
SELECT pg_temp.rename_column('holiday_cache_api', 'data', 'holiday_date');
SELECT pg_temp.rename_column('holiday_cache_api', 'nome', 'name');
SELECT pg_temp.rename_column('holiday_cache_api', 'tipo', 'type');
SELECT pg_temp.rename_column('holiday_cache_api', 'origem', 'source');
SELECT pg_temp.rename_column('holiday_cache_api', 'atualizado', 'updated_at');

-- valores gravados em português -> inglês (o enum do código lê só o valor novo)
-- (os valores do log de alterações change_log_api e do hs_tb_01981 NÃO mudam: são trilhas imutáveis; ver banco.md)
DO $d$
BEGIN
    IF to_regclass('tenant_cancellations_api') IS NOT NULL THEN
        UPDATE tenant_cancellations_api SET status = 'PENDING' WHERE status = 'pendente';
        UPDATE tenant_cancellations_api SET status = 'OFFLINE' WHERE status = 'offline';
        UPDATE tenant_cancellations_api SET status = 'RESTORED' WHERE status = 'restaurado';
        UPDATE tenant_cancellations_api SET status = 'UNDONE' WHERE status = 'desfeito';
        UPDATE tenant_cancellations_api SET status = 'ACTIVATED' WHERE status = 'ativado';
        ALTER TABLE tenant_cancellations_api ALTER COLUMN status SET DEFAULT 'PENDING';
    END IF;
END $d$;
