# Contrato do banco: nomes antigos → novos (ml-7)

Tabelas e colunas **criadas pela API** passam para o inglês por migração Flyway de **renome** (`ALTER TABLE ... RENAME`,
`RENAME COLUMN`), sem copiar dado; os valores de enum gravados em português passam por `UPDATE`. As tabelas do Saturno
(`hs_tb_*`) **não mudam**, nem as colunas que a API acrescentou nelas (`hs_tb_01981.ds_login_api`, `hs_tb_01600.ds_login_api`,
`hs_tb_01050.ds_caepf_api`...): ficam para a decisão do time sobre o Saturno.

- Migrações: `java-api/src/main/resources/db/rename/base/V100__english_names.sql` (cada base de cliente) e
  `db/rename/master/V100__english_names.sql` (master). Geradas da mesma tabela deste documento.
- Antes delas, `db/base/V5__api_tables_ddl.sql` e `db/master/V4__api_tables_ddl.sql` passaram a ter **todo** o DDL que a API
  rodava em tempo de execução (com os nomes antigos), e `db/master/V5__login_attempts.sql` cria `login_attempts_api`
  (já em inglês).

## Estado: escritas e DESLIGADAS

Nesta etapa os DAOs antigos ainda usam os nomes velhos, então a pasta `db/rename` **não** está nas locations do Flyway
(`db/Migrations`, constante `ENGLISH_NAMES = false`). Nada muda no banco até alguém ligar.

## Como ligar (só quando TODOS os módulos estiverem no padrão novo)

1. Todos os DAOs em jOOQ (nenhum SQL em string sobrando com nome antigo: `grep -rn "_api\b" java-api/src/main/java/**/dao`).
2. Em `db/Migrations`, `ENGLISH_NAMES = true`: as trilhas `base` e `master` passam a ler também `classpath:db/rename/base`
   e `classpath:db/rename/master` (versão 100, depois de todas as outras).
3. Regerar as classes do jOOQ com os nomes novos: `cd java-api && node tools/jooq/ddl-para-jooq.js --english && ./mvnw
   -Pjooq-codegen generate-sources`; o compilador aponta cada DAO que ainda usa nome velho.
4. Trocar os nomes também fora do Java, no mesmo commit: `deploy/linux/papeis.sql` (lista das tabelas do master e das
   trilhas), `deploy/linux/retencao.sh` (`bases_cancelamento_api`, `usuarios_api`, `dispositivos_api`, `sessoes_api`,
   `tenants_api` e os valores `pendente`/`restaurado`/`desfeito`/`offline`), `deploy/linux/encerrar-cliente.sh` (`faces`,
   `face_nr1_api`, `loc_batidas_api`, `tenants_api`), `deploy/linux/backup.sh`, `tools/teste` e `tools/anonimizar-copia.sql`.
5. A migração de renome roda com o papel **dono** (o `PG_USER` administrativo): o papel da aplicação não é dono das trilhas
   (`log_api`, `afd_repp_api`, `nr1_ativacoes_api`, `ia_auditoria_api`, `bases_ativacoes_api`). Publicação só com ok
   explícito e backup do banco antes (`deploy/linux/backup.sh`).

## O que NÃO muda

- `log_api`/`change_log_api`: as colunas mudam de nome, mas os **valores** já gravados (`API_CADASTRO`, `CRIAR`,
  `ALTERAR`...) ficam como estão: a tabela é trilha imutável (gatilho recusa UPDATE). Linhas novas, depois da troca, gravam
  os nomes em inglês (`API_REGISTRATIONS`, `CREATE`, `UPDATE`...); a tela de log mostra as duas formas.
- `hs_tb_01981` (log do Saturno) e todas as `hs_tb_*`.
- As tabelas de histórico do Flyway (`migracoes_base_api`, `migracoes_master_api`): o nome é configuração do Flyway e
  trocar exige mudar o `db/Migrations` e a tabela no mesmo passo; fica como está.
- `epi_material_api.tipo` (`EPI`...) e `doc_documentos_api.ds_tipo` (`pdf`, `html`): códigos, não texto em português.

## Bases de cliente (db/rename/base)

| Tabela antiga | Tabela nova | Colunas (antiga → nova) |
|---|---|---|
| `log_api` | `change_log_api` | `pk_id`→`id`, `dt_quando`→`happened_at`, `ds_login`→`login`, `ds_ip`→`ip`, `ds_modulo`→`module`, `ds_acao`→`action`, `ds_metodo`→`http_method`, `ds_rota`→`route`, `ds_tabela`→`table_name`, `ds_registro`→`record_id`, `fk_pessoa`→`person_id`, `js_mudancas`→`changes`, `js_dados`→`data` |
| `cad_feriados_base` | `holiday_catalog_api` | `tipo`→`type`, `uf`→`state`, `cidade`→`city`, `cidade_norm`→`city_key`, `mes_dia`→`month_day`, `descricao`→`description` |
| `loc_batidas_api` | `punch_locations_api` | `pk_id`→`id`, `ds_serie`→`serial`, `fk_pessoa`→`person_id`, `dt_marc`→`punched_at`, `nm_lat`→`latitude`, `nm_lng`→`longitude`, `nm_precisao`→`accuracy`, `dt_criado`→`created_at` |
| `faces` | `faces` (mesmo nome) | `fk_id_hs_tb_01170`→`person_id`, `img_bs_64`→`image_base64`, `dt_cadastro`→`created_at`, `nm_amostras_base`→`base_sample_count` |
| `doc_documentos_api` | `documents_api` | `pk_id`→`id`, `ds_titulo`→`title`, `ds_descricao`→`description`, `ds_tipo`→`format`, `ds_origem`→`origin`, `bl_arquivo`→`file`, `ds_nome_arquivo`→`file_name`, `ds_html`→`html`, `nm_pagina`→`signature_page`, `nm_x`→`signature_x`, `nm_y`→`signature_y`, `nm_w`→`signature_width`, `nm_h`→`signature_height`, `ds_pos_html`→`signature_html_position`, `dt_periodo_ini`→`period_start`, `dt_periodo_fim`→`period_end`, `fk_empresa`→`company_id`, `ds_criado_por`→`created_by`, `dt_criado`→`created_at`, `ck_ativo`→`active`, `ds_hash`→`hash` |
| `doc_assinaturas_api` | `document_signatures_api` | `pk_id`→`id`, `fk_doc`→`document_id`, `fk_pessoa`→`person_id`, `ds_html`→`html`, `ds_status`→`status`, `dt_visto`→`seen_at`, `dt_assinado`→`signed_at`, `bl_assinatura`→`signature_image`, `bl_foto`→`photo`, `nm_similaridade`→`face_similarity`, `ds_dispositivo`→`device`, `ds_ip`→`ip`, `ds_geo`→`geolocation`, `ds_hash`→`hash` |
| `reps_api` | `clocks_api` | `ds_serie`→`serial`, `ds_tipo`→`type`, `ds_cnpj`→`cnpj`, `ds_razao`→`company_name`, `dt_primeira`→`first_import_at`, `dt_ultima`→`last_import_at`, `nm_importacoes`→`import_count` |
| `afd_repp_api` | `repp_afd_records_api` | `pk_id`→`id`, `ds_serie`→`serial`, `nm_nsr`→`nsr`, `nm_tipo`→`record_type`, `dt_ref`→`reference_at`, `ds_cpf`→`cpf`, `ds_linha`→`line`, `ds_hash`→`hash`, `ds_chave`→`record_key`, `ds_coletor`→`collector`, `ck_offline`→`offline`, `dt_gravado`→`recorded_at`, `ds_origem`→`origin` |
| `afd_config_api` | `afd_settings_api` | `pk_id`→`id`, `nm_inpi`→`inpi_number`, `ds_cpf_resp`→`responsible_cpf`, `ds_local`→`location`, `dt_alterado`→`updated_at`, `ds_alterado_por`→`updated_by` |
| `cerca_locais_api` | `geofences_api` | `pk_id`→`id`, `fk_pessoa`→`person_id`, `nm_lat`→`latitude`, `nm_lng`→`longitude`, `nm_raio`→`radius_m`, `ds_nome`→`name`, `ck_ativo`→`active`, `dt_alterado`→`updated_at`, `ds_alterado_por`→`updated_by` |
| `msg_pessoas_api` | `person_messages_api` | `pk_id`→`id`, `fk_pessoa`→`person_id`, `ds_texto`→`text`, `ds_modo`→`mode`, `dt_inicio`→`start_date`, `dt_fim`→`end_date`, `ck_ativo`→`active`, `dt_criado`→`created_at`, `ds_criado_por`→`created_by`, `dt_lida`→`read_at`, `nm_exibicoes`→`display_count`, `nm_duracao`→`duration_s` |
| `nr1_empresas_api` | `nr1_companies_api` | `fk_empresa`→`company_id`, `ck_ativo`→`active`, `ds_base_legal`→`legal_basis`, `dt_alterado`→`updated_at`, `ds_alterado_por`→`updated_by`, `ds_resp_nome`→`responsible_name`, `ds_resp_cpf`→`responsible_cpf` |
| `nr1_ativacoes_api` | `nr1_activations_api` | `pk_id`→`id`, `dt_quando`→`happened_at`, `ds_base`→`tenant`, `fk_empresa`→`company_id`, `ck_ativo`→`active`, `ds_login`→`login`, `ds_resp_nome`→`responsible_name`, `ds_resp_cpf`→`responsible_cpf`, `ds_base_legal`→`legal_basis`, `ds_termo_versao`→`term_version`, `ds_termo`→`term`, `ds_hash`→`hash`, `ds_ip`→`ip` |
| `face_nr1_api` | `nr1_face_readings_api` | `pk_id`→`id`, `ds_serie`→`serial`, `fk_pessoa`→`person_id`, `dt_marc`→`punched_at`, `cd_serie`→`clock_serial`, `nm_serenidade`→`serenity`, `nm_tristeza`→`sadness`, `nm_tensao`→`tension`, `nm_fadiga`→`fatigue`, `nm_estresse`→`stress`, `ds_json`→`raw`, `dt_criado`→`created_at` |
| `solicitacoes_api` | `solicitations_api` | `pk_id`→`id`, `fk_pessoa`→`person_id`, `ds_tipo`→`type`, `dt_dia`→`day`, `dt_ate`→`until_day`, `js_horas`→`hours`, `ds_motivo`→`reason`, `bl_foto`→`photo`, `ds_foto_tipo`→`photo_type`, `ds_status`→`status`, `ds_resposta`→`answer`, `ds_resultado`→`result`, `dt_criado`→`created_at`, `ds_origem`→`origin`, `dt_decidido`→`decided_at`, `ds_decidido_por`→`decided_by`, `nr_evento_origem`→`source_event_number`, `ds_evento_origem`→`source_event_description` |
| `pessoas_gestor_api` | `people_managers_api` | `pk`→`person_id`, `desde`→`since`, `por`→`granted_by` |
| `epi_almox_api` | `ppe_warehouses_api` | `codigo`→`code`, `descricao`→`description`, `ativo`→`active` |
| `epi_material_api` | `ppe_materials_api` | `codigo`→`code`, `descricao`→`description`, `tipo`→`type`, `ca`→`ca_number`, `ca_validade`→`ca_valid_until`, `ca_situacao`→`ca_status`, `ca_fabricante`→`ca_manufacturer`, `ca_equipamento`→`ca_equipment`, `ca_descricao`→`ca_description`, `ca_conferido_em`→`ca_checked_at`, `foto`→`photo`, `foto_tipo`→`photo_type`, `foto_origem`→`photo_source`, `troca_dias`→`replacement_days`, `valor_unit`→`unit_price`, `estoque_minimo`→`minimum_stock`, `max_requisicao`→`max_request`, `controla_estoque`→`controls_stock`, `ativo`→`active`, `criado_em`→`created_at`, `atualizado_em`→`updated_at` |
| `epi_perfil_api` | `ppe_profiles_api` | `codigo`→`code`, `descricao`→`description`, `ativo`→`active` |
| `epi_perfil_material_api` | `ppe_profile_materials_api` | `perfil_id`→`profile_id`, `quantidade`→`quantity`, `troca_dias`→`replacement_days` |
| `epi_perfil_cargo_api` | `ppe_profile_positions_api` | `perfil_id`→`profile_id`, `cargo_id`→`position_id` |
| `epi_estoque_api` | `ppe_stock_api` | `almox`→`warehouse`, `quantidade`→`quantity`, `localizacao`→`location` |
| `epi_motivo_api` | `ppe_reasons_api` | `codigo`→`code`, `descricao`→`description`, `tipo`→`type`, `volta_estoque`→`returns_to_stock`, `ativo`→`active` |
| `epi_mov_api` | `ppe_movements_api` | `codigo`→`code`, `tipo`→`type`, `pessoa`→`person_id`, `almox`→`warehouse`, `almox_destino`→`destination_warehouse`, `motivo_id`→`reason_id`, `obs`→`notes`, `criado_por`→`created_by`, `criado_em`→`created_at`, `concluido_em`→`completed_at`, `concluido_por`→`completed_by`, `foto`→`photo`, `similaridade`→`face_similarity`, `geo`→`geolocation`, `texto_termo`→`term_text`, `chegada_em`→`arrived_at`, `chegada_por`→`received_by`, `cancelado_em`→`cancelled_at`, `cancelado_por`→`cancelled_by`, `motivo_cancel`→`cancel_reason`, `foto_item`→`item_photo`, `rosto_conferido`→`face_checked`, `confirmacao`→`confirmation`, `enviado_em`→`sent_at`, `assinatura`→`signature`, `do_colaborador`→`from_employee` |
| `epi_mov_item_api` | `ppe_movement_items_api` | `mov_id`→`movement_id`, `quantidade`→`quantity`, `ca`→`ca_number`, `ca_validade`→`ca_valid_until`, `valor_unit`→`unit_price`, `motivo_id`→`reason_id`, `proxima_troca`→`next_replacement` |
| `epi_transacao_api` | `ppe_stock_transactions_api` | `almox`→`warehouse`, `almox_destino`→`destination_warehouse`, `tipo`→`type`, `quantidade`→`quantity`, `data`→`happened_at`, `usuario`→`user_login`, `mov_id`→`movement_id`, `obs`→`notes` |
| `epi_param_api` | `ppe_settings_api` | `texto_entrega`→`delivery_text`, `texto_devolucao`→`return_text`, `texto_transporte`→`transfer_text`, `dias_alerta_ca`→`ca_alert_days`, `dias_alerta_troca`→`replacement_alert_days`, `bloqueia_sem_estoque`→`blocks_without_stock`, `texto_descarte`→`disposal_text` |
| `epi_gestor_api` | `ppe_managers_api` | `pk`→`person_id`, `desde`→`since`, `por`→`granted_by` |
| `epi_inventario_api` | `ppe_inventories_api` | `codigo`→`code`, `almox`→`warehouse`, `obs`→`notes`, `criado_por`→`created_by`, `criado_em`→`created_at` |
| `epi_inventario_item_api` | `ppe_inventory_items_api` | `inv_id`→`inventory_id`, `sistema`→`system_quantity`, `contado`→`counted_quantity` |

## Master (db/rename/master)

| Tabela antiga | Tabela nova | Colunas (antiga → nova) |
|---|---|---|
| `usuarios_api` | `users_api` | `pk_id_usuario`→`id`, `ds_login`→`login`, `ds_senha`→`password_hash`, `ds_tenant`→`tenant`, `ck_ativo`→`active`, `dt_criacao`→`created_at`, `dt_ultimo_login`→`last_login_at`, `ck_gerir_usuarios`→`can_manage_users`, `ck_master`→`master`, `ds_senha_off`→`offline_password_hash`, `ck_mfa`→`mfa_enabled`, `ds_mfa_segredo`→`mfa_secret`, `ds_mfa_pendente`→`mfa_pending_secret`, `nr_mfa_passo`→`mfa_last_step`, `dt_senha`→`password_changed_at` |
| `sessoes_api` | `sessions_api` | `pk_id_sessao`→`id`, `ds_token`→`token_hash`, `ds_refresh`→`refresh_hash`, `ds_login`→`login`, `ds_tenant`→`tenant`, `dt_criacao`→`created_at`, `dt_expira`→`expires_at`, `dt_refresh_exp`→`refresh_expires_at`, `dt_ultimo_uso`→`last_used_at`, `ck_ativo`→`active` |
| `dispositivos_api` | `devices_api` | `pk_id_dispositivo`→`id`, `ds_token`→`token_hash`, `ds_nome`→`name`, `ds_tenant`→`tenant`, `ds_local`→`location`, `ck_ativo`→`active`, `dt_criacao`→`created_at`, `dt_ultimo_uso`→`last_used_at`, `ds_empresas`→`company_ids`, `ds_token_cifrado`→`token_encrypted` |
| `senhas_hist_api` | `password_history_api` | `pk_id`→`id`, `fk_id_usuario`→`user_id`, `ds_hash`→`password_hash`, `dt_troca`→`changed_at` |
| `usuarios_empresas_api` | `user_companies_api` | `pk_id`→`id`, `fk_id_usuario`→`user_id`, `ds_tenant`→`tenant`, `fk_empresa`→`company_id` |
| `tenants_api` | `tenants_api` (mesmo nome) | `ds_tenant`→`tenant`, `ds_label`→`label`, `ds_database`→`database_name`, `ds_schema`→`schema_name`, `ck_ativo`→`active`, `dt_criacao`→`created_at` |
| `bases_cancelamento_api` | `tenant_cancellations_api` | `ds_tenant`→`tenant`, `dt_cancelamento`→`cancellation_date`, `ds_motivo`→`reason`, `ds_por`→`requested_by`, `dt_registro`→`registered_at`, `ds_situacao`→`status`, `ds_resultado`→`result`, `dt_processado`→`processed_at`, `ds_reativar`→`reactivation` |
| `bases_ativacoes_api` | `tenant_activations_api` | `pk_id`→`id`, `ds_tenant`→`tenant`, `dt_quando`→`happened_at`, `ds_login`→`login`, `ds_ip`→`ip`, `ds_situacao_antes`→`previous_status`, `ds_motivo`→`reason`, `ds_documento`→`document`, `ds_anexo_nome`→`attachment_name`, `ds_anexo_tipo`→`attachment_type`, `bt_anexo`→`attachment` |
| `ia_auditoria_api` | `ai_audit_api` | `pk_id`→`id`, `dt_quando`→`happened_at`, `ds_login`→`login`, `ds_tenant`→`tenant`, `ds_tela`→`screen`, `ds_pergunta`→`question`, `ds_resposta`→`answer`, `ds_ferramentas`→`tools`, `ds_acoes`→`actions`, `ck_erro`→`error` |
| `almox_cred_api` | `warehouse_credentials_api` | `pk_id`→`id`, `ds_hash`→`credential_hash`, `ds_login`→`login`, `ds_tenant`→`tenant`, `fk_dispositivo`→`device_id`, `dt_criado`→`created_at`, `dt_expira`→`expires_at`, `ck_ativo`→`active` |
| `faces_grants_api` | `face_grants_api` | `pk_id`→`id`, `ds_hash`→`grant_hash`, `ds_login`→`login`, `ds_tenant`→`tenant`, `ds_empresas`→`company_ids`, `dt_criado`→`created_at`, `dt_expira`→`expires_at`, `ck_ativo`→`active`, `fk_gestor_pessoa`→`manager_person_id` |
| `epi_caepi_api` | `ppe_ca_catalog_api` | `ca`→`ca_number`, `validade`→`valid_until`, `situacao`→`status`, `fabricante`→`manufacturer`, `natureza`→`nature`, `equipamento`→`equipment`, `descricao`→`description`, `marca`→`brand`, `referencia`→`reference`, `cor`→`color`, `aprovado_para`→`approved_for`, `norma`→`standard`, `atualizado_em`→`updated_at` |
| `feriados_api_cache` | `holiday_cache_api` | `ano`→`year`, `uf`→`state`, `data`→`holiday_date`, `nome`→`name`, `tipo`→`type`, `origem`→`source`, `atualizado`→`updated_at` |

## Valores gravados

| Tabela (nome novo) | Coluna | Antigo → novo | Padrão novo |
|---|---|---|---|
| `solicitations_api` | `status` | `PENDENTE`→`PENDING`, `APLICANDO`→`APPLYING`, `APROVADA`→`APPROVED`, `RECUSADA`→`REJECTED`, `CANCELADA`→`CANCELLED` | `PENDING` |
| `solicitations_api` | `type` | `MARCACAO`→`MISSING_PUNCH`, `ABONO`→`ALLOWANCE`, `ATESTADO`→`MEDICAL_CERTIFICATE` | — |
| `ppe_movements_api` | `status` | `PENDENTE`→`PENDING`, `EM_TRANSITO`→`IN_TRANSIT`, `CONCLUIDO`→`COMPLETED`, `CANCELADO`→`CANCELLED` | `PENDING` |
| `ppe_movements_api` | `type` | `ENTREGA`→`DELIVERY`, `DEVOLUCAO`→`RETURN`, `DESCARTE`→`DISPOSAL`, `TRANSPORTE`→`TRANSFER` | — |
| `ppe_stock_transactions_api` | `type` | `ENTREGA`→`DELIVERY`, `DEVOLUCAO`→`RETURN`, `DESCARTE`→`DISPOSAL`, `TRANSFERENCIA_ENTRADA`→`TRANSFER_IN`, `TRANSFERENCIA_SAIDA`→`TRANSFER_OUT`, `ENTRADA`→`STOCK_IN`, `AJUSTE`→`ADJUSTMENT`, `INVENTARIO`→`INVENTORY` | — |
| `document_signatures_api` | `status` | `pendente`→`PENDING`, `assinado`→`SIGNED` | `PENDING` |
| `documents_api` | `origin` | `manual`→`MANUAL`, `fechamento`→`CLOSURE` | `MANUAL` |
| `person_messages_api` | `mode` | `sempre`→`ALWAYS`, `uma_vez`→`ONCE` | `ALWAYS` |
| `tenant_cancellations_api` | `status` | `pendente`→`PENDING`, `offline`→`OFFLINE`, `restaurado`→`RESTORED`, `desfeito`→`UNDONE`, `ativado`→`ACTIVATED` | `PENDING` |
