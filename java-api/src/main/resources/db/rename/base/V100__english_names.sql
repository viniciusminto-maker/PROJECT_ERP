-- GERADO junto com docs/contrato/banco.md (ml-7). DESLIGADA: esta pasta (db/rename/base) fica fora das locations do Flyway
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

-- log_api -> change_log_api
SELECT pg_temp.rename_table('log_api', 'change_log_api');
SELECT pg_temp.rename_column('change_log_api', 'pk_id', 'id');
SELECT pg_temp.rename_column('change_log_api', 'dt_quando', 'happened_at');
SELECT pg_temp.rename_column('change_log_api', 'ds_login', 'login');
SELECT pg_temp.rename_column('change_log_api', 'ds_ip', 'ip');
SELECT pg_temp.rename_column('change_log_api', 'ds_modulo', 'module');
SELECT pg_temp.rename_column('change_log_api', 'ds_acao', 'action');
SELECT pg_temp.rename_column('change_log_api', 'ds_metodo', 'http_method');
SELECT pg_temp.rename_column('change_log_api', 'ds_rota', 'route');
SELECT pg_temp.rename_column('change_log_api', 'ds_tabela', 'table_name');
SELECT pg_temp.rename_column('change_log_api', 'ds_registro', 'record_id');
SELECT pg_temp.rename_column('change_log_api', 'fk_pessoa', 'person_id');
SELECT pg_temp.rename_column('change_log_api', 'js_mudancas', 'changes');
SELECT pg_temp.rename_column('change_log_api', 'js_dados', 'data');

-- cad_feriados_base -> holiday_catalog_api
SELECT pg_temp.rename_table('cad_feriados_base', 'holiday_catalog_api');
SELECT pg_temp.rename_column('holiday_catalog_api', 'tipo', 'type');
SELECT pg_temp.rename_column('holiday_catalog_api', 'uf', 'state');
SELECT pg_temp.rename_column('holiday_catalog_api', 'cidade', 'city');
SELECT pg_temp.rename_column('holiday_catalog_api', 'cidade_norm', 'city_key');
SELECT pg_temp.rename_column('holiday_catalog_api', 'mes_dia', 'month_day');
SELECT pg_temp.rename_column('holiday_catalog_api', 'descricao', 'description');

-- loc_batidas_api -> punch_locations_api
SELECT pg_temp.rename_table('loc_batidas_api', 'punch_locations_api');
SELECT pg_temp.rename_column('punch_locations_api', 'pk_id', 'id');
SELECT pg_temp.rename_column('punch_locations_api', 'ds_serie', 'serial');
SELECT pg_temp.rename_column('punch_locations_api', 'fk_pessoa', 'person_id');
SELECT pg_temp.rename_column('punch_locations_api', 'dt_marc', 'punched_at');
SELECT pg_temp.rename_column('punch_locations_api', 'nm_lat', 'latitude');
SELECT pg_temp.rename_column('punch_locations_api', 'nm_lng', 'longitude');
SELECT pg_temp.rename_column('punch_locations_api', 'nm_precisao', 'accuracy');
SELECT pg_temp.rename_column('punch_locations_api', 'dt_criado', 'created_at');

-- faces -> faces
SELECT pg_temp.rename_table('faces', 'faces');
SELECT pg_temp.rename_column('faces', 'fk_id_hs_tb_01170', 'person_id');
SELECT pg_temp.rename_column('faces', 'img_bs_64', 'image_base64');
SELECT pg_temp.rename_column('faces', 'dt_cadastro', 'created_at');
SELECT pg_temp.rename_column('faces', 'nm_amostras_base', 'base_sample_count');

-- doc_documentos_api -> documents_api
SELECT pg_temp.rename_table('doc_documentos_api', 'documents_api');
SELECT pg_temp.rename_column('documents_api', 'pk_id', 'id');
SELECT pg_temp.rename_column('documents_api', 'ds_titulo', 'title');
SELECT pg_temp.rename_column('documents_api', 'ds_descricao', 'description');
SELECT pg_temp.rename_column('documents_api', 'ds_tipo', 'format');
SELECT pg_temp.rename_column('documents_api', 'ds_origem', 'origin');
SELECT pg_temp.rename_column('documents_api', 'bl_arquivo', 'file');
SELECT pg_temp.rename_column('documents_api', 'ds_nome_arquivo', 'file_name');
SELECT pg_temp.rename_column('documents_api', 'ds_html', 'html');
SELECT pg_temp.rename_column('documents_api', 'nm_pagina', 'signature_page');
SELECT pg_temp.rename_column('documents_api', 'nm_x', 'signature_x');
SELECT pg_temp.rename_column('documents_api', 'nm_y', 'signature_y');
SELECT pg_temp.rename_column('documents_api', 'nm_w', 'signature_width');
SELECT pg_temp.rename_column('documents_api', 'nm_h', 'signature_height');
SELECT pg_temp.rename_column('documents_api', 'ds_pos_html', 'signature_html_position');
SELECT pg_temp.rename_column('documents_api', 'dt_periodo_ini', 'period_start');
SELECT pg_temp.rename_column('documents_api', 'dt_periodo_fim', 'period_end');
SELECT pg_temp.rename_column('documents_api', 'fk_empresa', 'company_id');
SELECT pg_temp.rename_column('documents_api', 'ds_criado_por', 'created_by');
SELECT pg_temp.rename_column('documents_api', 'dt_criado', 'created_at');
SELECT pg_temp.rename_column('documents_api', 'ck_ativo', 'active');
SELECT pg_temp.rename_column('documents_api', 'ds_hash', 'hash');

-- doc_assinaturas_api -> document_signatures_api
SELECT pg_temp.rename_table('doc_assinaturas_api', 'document_signatures_api');
SELECT pg_temp.rename_column('document_signatures_api', 'pk_id', 'id');
SELECT pg_temp.rename_column('document_signatures_api', 'fk_doc', 'document_id');
SELECT pg_temp.rename_column('document_signatures_api', 'fk_pessoa', 'person_id');
SELECT pg_temp.rename_column('document_signatures_api', 'ds_html', 'html');
SELECT pg_temp.rename_column('document_signatures_api', 'ds_status', 'status');
SELECT pg_temp.rename_column('document_signatures_api', 'dt_visto', 'seen_at');
SELECT pg_temp.rename_column('document_signatures_api', 'dt_assinado', 'signed_at');
SELECT pg_temp.rename_column('document_signatures_api', 'bl_assinatura', 'signature_image');
SELECT pg_temp.rename_column('document_signatures_api', 'bl_foto', 'photo');
SELECT pg_temp.rename_column('document_signatures_api', 'nm_similaridade', 'face_similarity');
SELECT pg_temp.rename_column('document_signatures_api', 'ds_dispositivo', 'device');
SELECT pg_temp.rename_column('document_signatures_api', 'ds_ip', 'ip');
SELECT pg_temp.rename_column('document_signatures_api', 'ds_geo', 'geolocation');
SELECT pg_temp.rename_column('document_signatures_api', 'ds_hash', 'hash');

-- reps_api -> clocks_api
SELECT pg_temp.rename_table('reps_api', 'clocks_api');
SELECT pg_temp.rename_column('clocks_api', 'ds_serie', 'serial');
SELECT pg_temp.rename_column('clocks_api', 'ds_tipo', 'type');
SELECT pg_temp.rename_column('clocks_api', 'ds_cnpj', 'cnpj');
SELECT pg_temp.rename_column('clocks_api', 'ds_razao', 'company_name');
SELECT pg_temp.rename_column('clocks_api', 'dt_primeira', 'first_import_at');
SELECT pg_temp.rename_column('clocks_api', 'dt_ultima', 'last_import_at');
SELECT pg_temp.rename_column('clocks_api', 'nm_importacoes', 'import_count');

-- afd_repp_api -> repp_afd_records_api
SELECT pg_temp.rename_table('afd_repp_api', 'repp_afd_records_api');
SELECT pg_temp.rename_column('repp_afd_records_api', 'pk_id', 'id');
SELECT pg_temp.rename_column('repp_afd_records_api', 'ds_serie', 'serial');
SELECT pg_temp.rename_column('repp_afd_records_api', 'nm_nsr', 'nsr');
SELECT pg_temp.rename_column('repp_afd_records_api', 'nm_tipo', 'record_type');
SELECT pg_temp.rename_column('repp_afd_records_api', 'dt_ref', 'reference_at');
SELECT pg_temp.rename_column('repp_afd_records_api', 'ds_cpf', 'cpf');
SELECT pg_temp.rename_column('repp_afd_records_api', 'ds_linha', 'line');
SELECT pg_temp.rename_column('repp_afd_records_api', 'ds_hash', 'hash');
SELECT pg_temp.rename_column('repp_afd_records_api', 'ds_chave', 'record_key');
SELECT pg_temp.rename_column('repp_afd_records_api', 'ds_coletor', 'collector');
SELECT pg_temp.rename_column('repp_afd_records_api', 'ck_offline', 'offline');
SELECT pg_temp.rename_column('repp_afd_records_api', 'dt_gravado', 'recorded_at');
SELECT pg_temp.rename_column('repp_afd_records_api', 'ds_origem', 'origin');

-- afd_config_api -> afd_settings_api
SELECT pg_temp.rename_table('afd_config_api', 'afd_settings_api');
SELECT pg_temp.rename_column('afd_settings_api', 'pk_id', 'id');
SELECT pg_temp.rename_column('afd_settings_api', 'nm_inpi', 'inpi_number');
SELECT pg_temp.rename_column('afd_settings_api', 'ds_cpf_resp', 'responsible_cpf');
SELECT pg_temp.rename_column('afd_settings_api', 'ds_local', 'location');
SELECT pg_temp.rename_column('afd_settings_api', 'dt_alterado', 'updated_at');
SELECT pg_temp.rename_column('afd_settings_api', 'ds_alterado_por', 'updated_by');

-- cerca_locais_api -> geofences_api
SELECT pg_temp.rename_table('cerca_locais_api', 'geofences_api');
SELECT pg_temp.rename_column('geofences_api', 'pk_id', 'id');
SELECT pg_temp.rename_column('geofences_api', 'fk_pessoa', 'person_id');
SELECT pg_temp.rename_column('geofences_api', 'nm_lat', 'latitude');
SELECT pg_temp.rename_column('geofences_api', 'nm_lng', 'longitude');
SELECT pg_temp.rename_column('geofences_api', 'nm_raio', 'radius_m');
SELECT pg_temp.rename_column('geofences_api', 'ds_nome', 'name');
SELECT pg_temp.rename_column('geofences_api', 'ck_ativo', 'active');
SELECT pg_temp.rename_column('geofences_api', 'dt_alterado', 'updated_at');
SELECT pg_temp.rename_column('geofences_api', 'ds_alterado_por', 'updated_by');

-- msg_pessoas_api -> person_messages_api
SELECT pg_temp.rename_table('msg_pessoas_api', 'person_messages_api');
SELECT pg_temp.rename_column('person_messages_api', 'pk_id', 'id');
SELECT pg_temp.rename_column('person_messages_api', 'fk_pessoa', 'person_id');
SELECT pg_temp.rename_column('person_messages_api', 'ds_texto', 'text');
SELECT pg_temp.rename_column('person_messages_api', 'ds_modo', 'mode');
SELECT pg_temp.rename_column('person_messages_api', 'dt_inicio', 'start_date');
SELECT pg_temp.rename_column('person_messages_api', 'dt_fim', 'end_date');
SELECT pg_temp.rename_column('person_messages_api', 'ck_ativo', 'active');
SELECT pg_temp.rename_column('person_messages_api', 'dt_criado', 'created_at');
SELECT pg_temp.rename_column('person_messages_api', 'ds_criado_por', 'created_by');
SELECT pg_temp.rename_column('person_messages_api', 'dt_lida', 'read_at');
SELECT pg_temp.rename_column('person_messages_api', 'nm_exibicoes', 'display_count');
SELECT pg_temp.rename_column('person_messages_api', 'nm_duracao', 'duration_s');

-- nr1_empresas_api -> nr1_companies_api
SELECT pg_temp.rename_table('nr1_empresas_api', 'nr1_companies_api');
SELECT pg_temp.rename_column('nr1_companies_api', 'fk_empresa', 'company_id');
SELECT pg_temp.rename_column('nr1_companies_api', 'ck_ativo', 'active');
SELECT pg_temp.rename_column('nr1_companies_api', 'ds_base_legal', 'legal_basis');
SELECT pg_temp.rename_column('nr1_companies_api', 'dt_alterado', 'updated_at');
SELECT pg_temp.rename_column('nr1_companies_api', 'ds_alterado_por', 'updated_by');
SELECT pg_temp.rename_column('nr1_companies_api', 'ds_resp_nome', 'responsible_name');
SELECT pg_temp.rename_column('nr1_companies_api', 'ds_resp_cpf', 'responsible_cpf');

-- nr1_ativacoes_api -> nr1_activations_api
SELECT pg_temp.rename_table('nr1_ativacoes_api', 'nr1_activations_api');
SELECT pg_temp.rename_column('nr1_activations_api', 'pk_id', 'id');
SELECT pg_temp.rename_column('nr1_activations_api', 'dt_quando', 'happened_at');
SELECT pg_temp.rename_column('nr1_activations_api', 'ds_base', 'tenant');
SELECT pg_temp.rename_column('nr1_activations_api', 'fk_empresa', 'company_id');
SELECT pg_temp.rename_column('nr1_activations_api', 'ck_ativo', 'active');
SELECT pg_temp.rename_column('nr1_activations_api', 'ds_login', 'login');
SELECT pg_temp.rename_column('nr1_activations_api', 'ds_resp_nome', 'responsible_name');
SELECT pg_temp.rename_column('nr1_activations_api', 'ds_resp_cpf', 'responsible_cpf');
SELECT pg_temp.rename_column('nr1_activations_api', 'ds_base_legal', 'legal_basis');
SELECT pg_temp.rename_column('nr1_activations_api', 'ds_termo_versao', 'term_version');
SELECT pg_temp.rename_column('nr1_activations_api', 'ds_termo', 'term');
SELECT pg_temp.rename_column('nr1_activations_api', 'ds_hash', 'hash');
SELECT pg_temp.rename_column('nr1_activations_api', 'ds_ip', 'ip');

-- face_nr1_api -> nr1_face_readings_api
SELECT pg_temp.rename_table('face_nr1_api', 'nr1_face_readings_api');
SELECT pg_temp.rename_column('nr1_face_readings_api', 'pk_id', 'id');
SELECT pg_temp.rename_column('nr1_face_readings_api', 'ds_serie', 'serial');
SELECT pg_temp.rename_column('nr1_face_readings_api', 'fk_pessoa', 'person_id');
SELECT pg_temp.rename_column('nr1_face_readings_api', 'dt_marc', 'punched_at');
SELECT pg_temp.rename_column('nr1_face_readings_api', 'cd_serie', 'clock_serial');
SELECT pg_temp.rename_column('nr1_face_readings_api', 'nm_serenidade', 'serenity');
SELECT pg_temp.rename_column('nr1_face_readings_api', 'nm_tristeza', 'sadness');
SELECT pg_temp.rename_column('nr1_face_readings_api', 'nm_tensao', 'tension');
SELECT pg_temp.rename_column('nr1_face_readings_api', 'nm_fadiga', 'fatigue');
SELECT pg_temp.rename_column('nr1_face_readings_api', 'nm_estresse', 'stress');
SELECT pg_temp.rename_column('nr1_face_readings_api', 'ds_json', 'raw');
SELECT pg_temp.rename_column('nr1_face_readings_api', 'dt_criado', 'created_at');

-- solicitacoes_api -> solicitations_api
SELECT pg_temp.rename_table('solicitacoes_api', 'solicitations_api');
SELECT pg_temp.rename_column('solicitations_api', 'pk_id', 'id');
SELECT pg_temp.rename_column('solicitations_api', 'fk_pessoa', 'person_id');
SELECT pg_temp.rename_column('solicitations_api', 'ds_tipo', 'type');
SELECT pg_temp.rename_column('solicitations_api', 'dt_dia', 'day');
SELECT pg_temp.rename_column('solicitations_api', 'dt_ate', 'until_day');
SELECT pg_temp.rename_column('solicitations_api', 'js_horas', 'hours');
SELECT pg_temp.rename_column('solicitations_api', 'ds_motivo', 'reason');
SELECT pg_temp.rename_column('solicitations_api', 'bl_foto', 'photo');
SELECT pg_temp.rename_column('solicitations_api', 'ds_foto_tipo', 'photo_type');
SELECT pg_temp.rename_column('solicitations_api', 'ds_status', 'status');
SELECT pg_temp.rename_column('solicitations_api', 'ds_resposta', 'answer');
SELECT pg_temp.rename_column('solicitations_api', 'ds_resultado', 'result');
SELECT pg_temp.rename_column('solicitations_api', 'dt_criado', 'created_at');
SELECT pg_temp.rename_column('solicitations_api', 'ds_origem', 'origin');
SELECT pg_temp.rename_column('solicitations_api', 'dt_decidido', 'decided_at');
SELECT pg_temp.rename_column('solicitations_api', 'ds_decidido_por', 'decided_by');
SELECT pg_temp.rename_column('solicitations_api', 'nr_evento_origem', 'source_event_number');
SELECT pg_temp.rename_column('solicitations_api', 'ds_evento_origem', 'source_event_description');

-- pessoas_gestor_api -> people_managers_api
SELECT pg_temp.rename_table('pessoas_gestor_api', 'people_managers_api');
SELECT pg_temp.rename_column('people_managers_api', 'pk', 'person_id');
SELECT pg_temp.rename_column('people_managers_api', 'desde', 'since');
SELECT pg_temp.rename_column('people_managers_api', 'por', 'granted_by');

-- epi_almox_api -> ppe_warehouses_api
SELECT pg_temp.rename_table('epi_almox_api', 'ppe_warehouses_api');
SELECT pg_temp.rename_column('ppe_warehouses_api', 'codigo', 'code');
SELECT pg_temp.rename_column('ppe_warehouses_api', 'descricao', 'description');
SELECT pg_temp.rename_column('ppe_warehouses_api', 'ativo', 'active');

-- epi_material_api -> ppe_materials_api
SELECT pg_temp.rename_table('epi_material_api', 'ppe_materials_api');
SELECT pg_temp.rename_column('ppe_materials_api', 'codigo', 'code');
SELECT pg_temp.rename_column('ppe_materials_api', 'descricao', 'description');
SELECT pg_temp.rename_column('ppe_materials_api', 'tipo', 'type');
SELECT pg_temp.rename_column('ppe_materials_api', 'ca', 'ca_number');
SELECT pg_temp.rename_column('ppe_materials_api', 'ca_validade', 'ca_valid_until');
SELECT pg_temp.rename_column('ppe_materials_api', 'ca_situacao', 'ca_status');
SELECT pg_temp.rename_column('ppe_materials_api', 'ca_fabricante', 'ca_manufacturer');
SELECT pg_temp.rename_column('ppe_materials_api', 'ca_equipamento', 'ca_equipment');
SELECT pg_temp.rename_column('ppe_materials_api', 'ca_descricao', 'ca_description');
SELECT pg_temp.rename_column('ppe_materials_api', 'ca_conferido_em', 'ca_checked_at');
SELECT pg_temp.rename_column('ppe_materials_api', 'foto', 'photo');
SELECT pg_temp.rename_column('ppe_materials_api', 'foto_tipo', 'photo_type');
SELECT pg_temp.rename_column('ppe_materials_api', 'foto_origem', 'photo_source');
SELECT pg_temp.rename_column('ppe_materials_api', 'troca_dias', 'replacement_days');
SELECT pg_temp.rename_column('ppe_materials_api', 'valor_unit', 'unit_price');
SELECT pg_temp.rename_column('ppe_materials_api', 'estoque_minimo', 'minimum_stock');
SELECT pg_temp.rename_column('ppe_materials_api', 'max_requisicao', 'max_request');
SELECT pg_temp.rename_column('ppe_materials_api', 'controla_estoque', 'controls_stock');
SELECT pg_temp.rename_column('ppe_materials_api', 'ativo', 'active');
SELECT pg_temp.rename_column('ppe_materials_api', 'criado_em', 'created_at');
SELECT pg_temp.rename_column('ppe_materials_api', 'atualizado_em', 'updated_at');

-- epi_perfil_api -> ppe_profiles_api
SELECT pg_temp.rename_table('epi_perfil_api', 'ppe_profiles_api');
SELECT pg_temp.rename_column('ppe_profiles_api', 'codigo', 'code');
SELECT pg_temp.rename_column('ppe_profiles_api', 'descricao', 'description');
SELECT pg_temp.rename_column('ppe_profiles_api', 'ativo', 'active');

-- epi_perfil_material_api -> ppe_profile_materials_api
SELECT pg_temp.rename_table('epi_perfil_material_api', 'ppe_profile_materials_api');
SELECT pg_temp.rename_column('ppe_profile_materials_api', 'perfil_id', 'profile_id');
SELECT pg_temp.rename_column('ppe_profile_materials_api', 'quantidade', 'quantity');
SELECT pg_temp.rename_column('ppe_profile_materials_api', 'troca_dias', 'replacement_days');

-- epi_perfil_cargo_api -> ppe_profile_positions_api
SELECT pg_temp.rename_table('epi_perfil_cargo_api', 'ppe_profile_positions_api');
SELECT pg_temp.rename_column('ppe_profile_positions_api', 'perfil_id', 'profile_id');
SELECT pg_temp.rename_column('ppe_profile_positions_api', 'cargo_id', 'position_id');

-- epi_estoque_api -> ppe_stock_api
SELECT pg_temp.rename_table('epi_estoque_api', 'ppe_stock_api');
SELECT pg_temp.rename_column('ppe_stock_api', 'almox', 'warehouse');
SELECT pg_temp.rename_column('ppe_stock_api', 'quantidade', 'quantity');
SELECT pg_temp.rename_column('ppe_stock_api', 'localizacao', 'location');

-- epi_motivo_api -> ppe_reasons_api
SELECT pg_temp.rename_table('epi_motivo_api', 'ppe_reasons_api');
SELECT pg_temp.rename_column('ppe_reasons_api', 'codigo', 'code');
SELECT pg_temp.rename_column('ppe_reasons_api', 'descricao', 'description');
SELECT pg_temp.rename_column('ppe_reasons_api', 'tipo', 'type');
SELECT pg_temp.rename_column('ppe_reasons_api', 'volta_estoque', 'returns_to_stock');
SELECT pg_temp.rename_column('ppe_reasons_api', 'ativo', 'active');

-- epi_mov_api -> ppe_movements_api
SELECT pg_temp.rename_table('epi_mov_api', 'ppe_movements_api');
SELECT pg_temp.rename_column('ppe_movements_api', 'codigo', 'code');
SELECT pg_temp.rename_column('ppe_movements_api', 'tipo', 'type');
SELECT pg_temp.rename_column('ppe_movements_api', 'pessoa', 'person_id');
SELECT pg_temp.rename_column('ppe_movements_api', 'almox', 'warehouse');
SELECT pg_temp.rename_column('ppe_movements_api', 'almox_destino', 'destination_warehouse');
SELECT pg_temp.rename_column('ppe_movements_api', 'motivo_id', 'reason_id');
SELECT pg_temp.rename_column('ppe_movements_api', 'obs', 'notes');
SELECT pg_temp.rename_column('ppe_movements_api', 'criado_por', 'created_by');
SELECT pg_temp.rename_column('ppe_movements_api', 'criado_em', 'created_at');
SELECT pg_temp.rename_column('ppe_movements_api', 'concluido_em', 'completed_at');
SELECT pg_temp.rename_column('ppe_movements_api', 'concluido_por', 'completed_by');
SELECT pg_temp.rename_column('ppe_movements_api', 'foto', 'photo');
SELECT pg_temp.rename_column('ppe_movements_api', 'similaridade', 'face_similarity');
SELECT pg_temp.rename_column('ppe_movements_api', 'geo', 'geolocation');
SELECT pg_temp.rename_column('ppe_movements_api', 'texto_termo', 'term_text');
SELECT pg_temp.rename_column('ppe_movements_api', 'chegada_em', 'arrived_at');
SELECT pg_temp.rename_column('ppe_movements_api', 'chegada_por', 'received_by');
SELECT pg_temp.rename_column('ppe_movements_api', 'cancelado_em', 'cancelled_at');
SELECT pg_temp.rename_column('ppe_movements_api', 'cancelado_por', 'cancelled_by');
SELECT pg_temp.rename_column('ppe_movements_api', 'motivo_cancel', 'cancel_reason');
SELECT pg_temp.rename_column('ppe_movements_api', 'foto_item', 'item_photo');
SELECT pg_temp.rename_column('ppe_movements_api', 'rosto_conferido', 'face_checked');
SELECT pg_temp.rename_column('ppe_movements_api', 'confirmacao', 'confirmation');
SELECT pg_temp.rename_column('ppe_movements_api', 'enviado_em', 'sent_at');
SELECT pg_temp.rename_column('ppe_movements_api', 'assinatura', 'signature');
SELECT pg_temp.rename_column('ppe_movements_api', 'do_colaborador', 'from_employee');

-- epi_mov_item_api -> ppe_movement_items_api
SELECT pg_temp.rename_table('epi_mov_item_api', 'ppe_movement_items_api');
SELECT pg_temp.rename_column('ppe_movement_items_api', 'mov_id', 'movement_id');
SELECT pg_temp.rename_column('ppe_movement_items_api', 'quantidade', 'quantity');
SELECT pg_temp.rename_column('ppe_movement_items_api', 'ca', 'ca_number');
SELECT pg_temp.rename_column('ppe_movement_items_api', 'ca_validade', 'ca_valid_until');
SELECT pg_temp.rename_column('ppe_movement_items_api', 'valor_unit', 'unit_price');
SELECT pg_temp.rename_column('ppe_movement_items_api', 'motivo_id', 'reason_id');
SELECT pg_temp.rename_column('ppe_movement_items_api', 'proxima_troca', 'next_replacement');

-- epi_transacao_api -> ppe_stock_transactions_api
SELECT pg_temp.rename_table('epi_transacao_api', 'ppe_stock_transactions_api');
SELECT pg_temp.rename_column('ppe_stock_transactions_api', 'almox', 'warehouse');
SELECT pg_temp.rename_column('ppe_stock_transactions_api', 'almox_destino', 'destination_warehouse');
SELECT pg_temp.rename_column('ppe_stock_transactions_api', 'tipo', 'type');
SELECT pg_temp.rename_column('ppe_stock_transactions_api', 'quantidade', 'quantity');
SELECT pg_temp.rename_column('ppe_stock_transactions_api', 'data', 'happened_at');
SELECT pg_temp.rename_column('ppe_stock_transactions_api', 'usuario', 'user_login');
SELECT pg_temp.rename_column('ppe_stock_transactions_api', 'mov_id', 'movement_id');
SELECT pg_temp.rename_column('ppe_stock_transactions_api', 'obs', 'notes');

-- epi_param_api -> ppe_settings_api
SELECT pg_temp.rename_table('epi_param_api', 'ppe_settings_api');
SELECT pg_temp.rename_column('ppe_settings_api', 'texto_entrega', 'delivery_text');
SELECT pg_temp.rename_column('ppe_settings_api', 'texto_devolucao', 'return_text');
SELECT pg_temp.rename_column('ppe_settings_api', 'texto_transporte', 'transfer_text');
SELECT pg_temp.rename_column('ppe_settings_api', 'dias_alerta_ca', 'ca_alert_days');
SELECT pg_temp.rename_column('ppe_settings_api', 'dias_alerta_troca', 'replacement_alert_days');
SELECT pg_temp.rename_column('ppe_settings_api', 'bloqueia_sem_estoque', 'blocks_without_stock');
SELECT pg_temp.rename_column('ppe_settings_api', 'texto_descarte', 'disposal_text');

-- epi_gestor_api -> ppe_managers_api
SELECT pg_temp.rename_table('epi_gestor_api', 'ppe_managers_api');
SELECT pg_temp.rename_column('ppe_managers_api', 'pk', 'person_id');
SELECT pg_temp.rename_column('ppe_managers_api', 'desde', 'since');
SELECT pg_temp.rename_column('ppe_managers_api', 'por', 'granted_by');

-- epi_inventario_api -> ppe_inventories_api
SELECT pg_temp.rename_table('epi_inventario_api', 'ppe_inventories_api');
SELECT pg_temp.rename_column('ppe_inventories_api', 'codigo', 'code');
SELECT pg_temp.rename_column('ppe_inventories_api', 'almox', 'warehouse');
SELECT pg_temp.rename_column('ppe_inventories_api', 'obs', 'notes');
SELECT pg_temp.rename_column('ppe_inventories_api', 'criado_por', 'created_by');
SELECT pg_temp.rename_column('ppe_inventories_api', 'criado_em', 'created_at');

-- epi_inventario_item_api -> ppe_inventory_items_api
SELECT pg_temp.rename_table('epi_inventario_item_api', 'ppe_inventory_items_api');
SELECT pg_temp.rename_column('ppe_inventory_items_api', 'inv_id', 'inventory_id');
SELECT pg_temp.rename_column('ppe_inventory_items_api', 'sistema', 'system_quantity');
SELECT pg_temp.rename_column('ppe_inventory_items_api', 'contado', 'counted_quantity');

-- valores gravados em português -> inglês (o enum do código lê só o valor novo)
-- (os valores do log de alterações change_log_api e do hs_tb_01981 NÃO mudam: são trilhas imutáveis; ver banco.md)
DO $d$
BEGIN
    IF to_regclass('solicitations_api') IS NOT NULL THEN
        UPDATE solicitations_api SET status = 'PENDING' WHERE status = 'PENDENTE';
        UPDATE solicitations_api SET status = 'APPLYING' WHERE status = 'APLICANDO';
        UPDATE solicitations_api SET status = 'APPROVED' WHERE status = 'APROVADA';
        UPDATE solicitations_api SET status = 'REJECTED' WHERE status = 'RECUSADA';
        UPDATE solicitations_api SET status = 'CANCELLED' WHERE status = 'CANCELADA';
        ALTER TABLE solicitations_api ALTER COLUMN status SET DEFAULT 'PENDING';
    END IF;
    IF to_regclass('solicitations_api') IS NOT NULL THEN
        UPDATE solicitations_api SET type = 'MISSING_PUNCH' WHERE type = 'MARCACAO';
        UPDATE solicitations_api SET type = 'ALLOWANCE' WHERE type = 'ABONO';
        UPDATE solicitations_api SET type = 'MEDICAL_CERTIFICATE' WHERE type = 'ATESTADO';
    END IF;
    IF to_regclass('ppe_movements_api') IS NOT NULL THEN
        UPDATE ppe_movements_api SET status = 'PENDING' WHERE status = 'PENDENTE';
        UPDATE ppe_movements_api SET status = 'IN_TRANSIT' WHERE status = 'EM_TRANSITO';
        UPDATE ppe_movements_api SET status = 'COMPLETED' WHERE status = 'CONCLUIDO';
        UPDATE ppe_movements_api SET status = 'CANCELLED' WHERE status = 'CANCELADO';
        ALTER TABLE ppe_movements_api ALTER COLUMN status SET DEFAULT 'PENDING';
    END IF;
    IF to_regclass('ppe_movements_api') IS NOT NULL THEN
        UPDATE ppe_movements_api SET type = 'DELIVERY' WHERE type = 'ENTREGA';
        UPDATE ppe_movements_api SET type = 'RETURN' WHERE type = 'DEVOLUCAO';
        UPDATE ppe_movements_api SET type = 'DISPOSAL' WHERE type = 'DESCARTE';
        UPDATE ppe_movements_api SET type = 'TRANSFER' WHERE type = 'TRANSPORTE';
    END IF;
    IF to_regclass('ppe_stock_transactions_api') IS NOT NULL THEN
        UPDATE ppe_stock_transactions_api SET type = 'DELIVERY' WHERE type = 'ENTREGA';
        UPDATE ppe_stock_transactions_api SET type = 'RETURN' WHERE type = 'DEVOLUCAO';
        UPDATE ppe_stock_transactions_api SET type = 'DISPOSAL' WHERE type = 'DESCARTE';
        UPDATE ppe_stock_transactions_api SET type = 'TRANSFER_IN' WHERE type = 'TRANSFERENCIA_ENTRADA';
        UPDATE ppe_stock_transactions_api SET type = 'TRANSFER_OUT' WHERE type = 'TRANSFERENCIA_SAIDA';
        UPDATE ppe_stock_transactions_api SET type = 'STOCK_IN' WHERE type = 'ENTRADA';
        UPDATE ppe_stock_transactions_api SET type = 'ADJUSTMENT' WHERE type = 'AJUSTE';
        UPDATE ppe_stock_transactions_api SET type = 'INVENTORY' WHERE type = 'INVENTARIO';
    END IF;
    IF to_regclass('document_signatures_api') IS NOT NULL THEN
        UPDATE document_signatures_api SET status = 'PENDING' WHERE status = 'pendente';
        UPDATE document_signatures_api SET status = 'SIGNED' WHERE status = 'assinado';
        ALTER TABLE document_signatures_api ALTER COLUMN status SET DEFAULT 'PENDING';
    END IF;
    IF to_regclass('documents_api') IS NOT NULL THEN
        UPDATE documents_api SET origin = 'MANUAL' WHERE origin = 'manual';
        UPDATE documents_api SET origin = 'CLOSURE' WHERE origin = 'fechamento';
        ALTER TABLE documents_api ALTER COLUMN origin SET DEFAULT 'MANUAL';
    END IF;
    IF to_regclass('person_messages_api') IS NOT NULL THEN
        UPDATE person_messages_api SET mode = 'ALWAYS' WHERE mode = 'sempre';
        UPDATE person_messages_api SET mode = 'ONCE' WHERE mode = 'uma_vez';
        ALTER TABLE person_messages_api ALTER COLUMN mode SET DEFAULT 'ALWAYS';
    END IF;
END $d$;
