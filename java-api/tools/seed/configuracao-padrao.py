# Gera src/main/resources/db/seed/configuracao-padrao.sql (configuração padrão da base modelo numa instalação nova).
# 1) Dump só de dados das tabelas de configuração NÃO vazias da base modelo (TenantCreationService.CONFIGURATION_TABLES):
#      pg_dump -d <banco> --data-only --column-inserts --no-owner --no-privileges -t <schema>.<tabela> ... > dump.sql
#    (a fonte de 26/11/2026 foi project_erp.project_erp_new em produção; o script troca "project_erp_new." pelo nome solto)
# 2) python tools/seed/configuracao-padrao.py dump.sql src/main/resources/db/seed/configuracao-padrao.sql src/main/resources/db/base
# Confira dados pessoais antes de commitar (e-mail, CPF/CNPJ, telefone, URL, senhas da hs_tb_01000).
import glob, io, re, sys

src, out, migrations = sys.argv[1], sys.argv[2], sys.argv[3]
rows, order = {}, []
for line in io.open(src, encoding='utf-8'):
    if not line.startswith('INSERT INTO project_erp_new.'):
        continue
    t = re.match(r'INSERT INTO project_erp_new\.([a-z0-9_]+) ', line).group(1)
    if t not in rows:
        rows[t] = []
        order.append(t)
    rows[t].append('        ' + line.rstrip('\n').replace('INSERT INTO project_erp_new.', 'INSERT INTO ', 1))

# not seeded: the holiday cache is a master table; hs_tb_01031 are permissions of Saturno USERS (usuario)
for t in ('feriados_api_cache', 'hs_tb_01031'):
    rows.pop(t, None)
    order.remove(t)

# FK order from the migrations, so plain inserts work with the constraints on
fks, user_fks = {}, []
txt = ''.join(io.open(f, encoding='utf-8').read() for f in sorted(glob.glob(migrations + '/V*.sql')))
for m in re.finditer(r'ALTER TABLE (?:ONLY )?(\w+)\s+ADD CONSTRAINT \w+ FOREIGN KEY \(([^)]*)\) REFERENCES (\w+)', txt):
    t, col, ref = m.groups()
    if t in rows and ref in rows and ref != t:
        fks.setdefault(t, set()).add(ref)
    if t in rows and ref == 'usuario':
        user_fks.append((t, col.strip()))
done, sorted_order = set(), []


def visit(t, path=()):
    if t in done:
        return
    assert t not in path, 'FK cycle: ' + ' -> '.join(path + (t,))
    for r in sorted(fks.get(t, ())):
        visit(r, path + (t,))
    done.add(t)
    sorted_order.append(t)


for t in order:
    visit(t)
# the employee example uses these configuration rows (ids of the source snapshot)
for t, pk in (('hs_tb_01140', 1), ('hs_tb_01120', 2), ('hs_tb_01130', 3), ('hs_tb_01160', 5), ('hs_tb_01090', 2), ('hs_tb_01080', 2)):
    assert any(f'VALUES ({pk},' in l for l in rows[t]), (t, pk)
order = sorted_order
assert not fks.get('hs_tb_90020'), 'the profile must not depend on other tables'

# the system row: SMTP/SMS/external log credentials (empty in the source too) stay empty
for col in ('ds_usuario_log', 'ds_senha_log', 'st_smtp_senha', 'st_sms_senha'):
    assert col in rows['hs_tb_01000'][0]


def block(t):
    return f'    IF NOT EXISTS (SELECT 1 FROM {t}) THEN\n' + '\n'.join(rows[t]) + '\n    END IF;\n'


H = '''-- Configuração padrão da BASE MODELO (PG_TEMPLATE_TENANT) numa instalação nova: o catálogo do Saturno que toda base
-- criada pela tela copia dela (TenantCreationService.CONFIGURATION_TABLES): eventos, parâmetros, horários, calendários,
-- cidades, perfis, justificativas... uma EMPRESA PADRÃO fictícia (CNPJ de teste) com dois departamentos, centro de custo e
-- calendário, e um COLABORADOR EXEMPLO fictício com horário (o modelo dos dados de exemplo da criação de base).
-- NÃO é migração Flyway: roda só pela API (db/StandardConfiguration), na base modelo e quando ela está VIRGEM (sem
-- eventos, parâmetros nem empresa). As bases criadas pela tela continuam copiando da modelo (PE-19), e nenhuma base em
-- uso muda.
-- Fonte: a configuração da base modelo acme de produção (project_erp_new), lida em 26/11/2026, só tabelas de
-- configuração (nenhum dado pessoal; credenciais de SMTP/SMS/log da hs_tb_01000 vazias). Fora: feriados_api_cache (tabela
-- do master) e hs_tb_01031 (permissões por usuário do Saturno). Gerada por tools/seed/configuracao-padrao.py.
DO $seed$
DECLARE
    r record;
BEGIN
    IF EXISTS (SELECT 1 FROM hs_tb_01100) OR EXISTS (SELECT 1 FROM hs_tb_01120) OR EXISTS (SELECT 1 FROM hs_tb_01050) THEN
        RETURN; -- base em uso
    END IF;

    -- the profile, then a BLOCKED placeholder of the Saturno user table (usuario) for the creator ids the configuration
    -- rows carry (1, 2, 3, 6, 7); the PROJECT_ERP login is usuarios_api (master), never this table. At the end every row
    -- points to user 1 "SISTEMA" and the other placeholders go away.
'''
body = [H, block('hs_tb_90020')]
body.append('''    INSERT INTO usuario (id, nome, login, senha, bloqueado, cpf, st_perfil, fk_perfil, usu_padrao)
    SELECT i, 'SISTEMA', 'sistema' || CASE WHEN i = 1 THEN '' ELSE i::text END, '!', true, '', 'A', 1, i = 1
    FROM unnest(ARRAY[1, 2, 3, 6, 7]) AS i
    WHERE NOT EXISTS (SELECT 1 FROM usuario u WHERE u.id = i);
''')
for t in order:
    if t != 'hs_tb_90020':
        body.append('\n' + block(t))
body.append('\n    -- every configuration row created by user 1 "SISTEMA"\n')
for t, col in sorted(user_fks):
    body.append(f'    UPDATE {t} SET {col} = 1 WHERE {col} IS NOT NULL AND {col} <> 1;\n')
body.append('''    DELETE FROM usuario WHERE id IN (2, 3, 6, 7) AND nome = 'SISTEMA';

    -- EMPRESA PADRÃO (fictícia: CNPJ de teste, endereço de exemplo), como a empresa de exemplo da criação de base
    INSERT INTO hs_tb_01050 (pk_id_tb_01050, cd_cod_tb_01050, ds_rz_tb_01050, ds_nm_tb_01050, ds_end_tb_01050,
            ds_brr_tb_01050, ds_cep_tb_01050, ds_cnpj_tb_01050, fk_id_tb_01020, fk_id_tb_01030, ck_exc_tb_01050,
            ck_exf_tb_01050, ds_dimep_p1_tb_01050, ds_dimep_p2_tb_01050, ds_dimep_p3_tb_01050, ds_dimep_p4_tb_01050,
            ds_dimep_p5_tb_01050, ds_dimep_p6_tb_01050, ds_dimep_p7_tb_01050, ds_dimep_p8_tb_01050, ds_dimep_m1_tb_01050,
            ds_dimep_m2_tb_01050, ds_dimep_m3_tb_01050, ds_dimep_m4_tb_01050, ds_dimep_m5_tb_01050, ds_dimep_m6_tb_01050,
            ds_dimep_m7_tb_01050, ds_dimep_m8_tb_01050, ds_zpm_l1_tb_01050, ds_zpm_l2_tb_01050, dt_fch_ini_tb_01050,
            dt_fch_fim_tb_0105, dt_web_ini_tb_01050, dt_web_fim_tb_01050)
    VALUES (1, 1, 'EMPRESA PADRÃO LTDA', 'EMPRESA PADRÃO', 'RUA EXEMPLO, 100', 'CENTRO', '01001-000', '11.222.333/0001-81',
            (SELECT min(pk_id_tb_01020) FROM hs_tb_01020 WHERE ds_cid_tb_01020 = 'SAO PAULO' AND ds_cig_tb_01020 = 'SP'),
            1, false, true, '', '', '', '', '', '', '', '', '', '', '', '', '', '', '', '', '', '',
            date_trunc('month', localtimestamp), date_trunc('month', localtimestamp) + interval '1 month - 1 day',
            date_trunc('month', localtimestamp), date_trunc('month', localtimestamp) + interval '1 month - 1 day');
    INSERT INTO hs_tb_01060 (pk_id_tb_01060, fk_ide_tb_01050, cd_cod_tb_01060, ds_des_tb_01060, ck_tde_tb_01060,
            ck_excl_tb_01060, dt_cri_tb_01060)
    VALUES (1, 1, '1', 'ADMINISTRATIVO', true, false, localtimestamp), (2, 1, '2', 'PRODUÇÃO', true, false, localtimestamp);
    INSERT INTO hs_tb_01150 (pk_id_01150, fk_enpr_01050, ds_desc_01150, cd_cod_01150, ck_excl_01150, dt_cric_01150)
    VALUES (1, 1, 'GERAL', '1', false, localtimestamp);
    INSERT INTO empresa_calendario (id, id_empresa, ds_empresa, id_calendario, ds_calendario)
    SELECT 1, 1, 'EMPRESA PADRÃO', pk_id_01130, ds_desc_01130 FROM hs_tb_01130 ORDER BY pk_id_01130 LIMIT 1;

    -- COLABORADOR EXEMPLO (fictício), com a configuração do colaborador da base modelo: horário 1, parâmetro 2,
    -- calendário 3, cargo 5. É o modelo que a criação de base com dados de exemplo copia (TenantProvisioningDAO).
    INSERT INTO hs_tb_01170 (pk_id_hs_tb_01170, nm_codch_hs_tb_01170, nm_codf_hs_tb_01170, nm_pis_hs_tb_01170,
            ds_nome_hs_tb_01170, fk_empr_hs_tb_01170, fk_dpt_hs_tb_01170, fk_ctrc_hs_tb_01170, fk_carg_hs_tb_01170,
            fk_hor_hs_tb_01140, fk_prd_hs_tb_01120, fk_caln_hs_tb_01130, fk_tatr_hs_tb_01190, fk_thex_hs_tb_01180,
            dt_adms_hs_tb_01170, ck_dplv_hs_tb_01170, vl_sal_hs_tb_01170, ck_excl_01170, ck_desl_01170, ck_calc_hs_tb_01170,
            ck_istmarc_tb_01170, ck_hintnes_tb_01170, cd_int_val_tb_01170, cd_tip_catg_tb_01170, cd_tip_adcn_tb_01170,
            cd_val_adcn_tb_01170, st_status_01170, cd_toler_min_alternativo, ck_feriado_dianormal, ck_horaextra_refeicao,
            cd_base_horasmes, cd_base_folga, cd_base_feriado, cd_base_ferias, cd_base_afastamento,
            ck_preassinalado_refeicao, dt_criacao, nm_verif_lider, nm_sem_pis_hs_tb_01170)
    VALUES (1, 1001, '1001', NULL, 'COLABORADOR EXEMPLO', 1, 1, 1, 5, 1, 2, 3, 2, 2,
            make_timestamp(extract(year FROM localtimestamp)::int, 1, 2, 0, 0, 0), false, 2500, false, false, true,
            false, false, 0, 0, 0, 0, 'ATIVO', 180, false, true, 13200, 440, 440, 440, 440, false, localtimestamp, false,
            true);
    INSERT INTO hs_tb_01175 (fk_id_tb_01170, dt_nascimento, ds_rg_numero, ds_rg_orgaoemissor, ds_cpf_numero,
            ds_cnh_numero, cd_cnh_categoria, ds_carteira_numero, ds_carteira_serie, ds_carteira_uf_tb_01010, cd_sexo,
            cd_estadocivil, cd_escolaridade, cd_racacor, fk_nacionaldade_tb_01011, fk_naturalidade_tb_01011, ds_apelido,
            ds_nome_pai, ds_nome_mae, ck_portadornecessidade, ds_endereco, ds_bairro, ds_complemento, ds_cep,
            fk_cidade_tb_01020, ds_ddd_telefone, ds_telefone, ds_ddd_celelular, ds_celular, ds_email, ds_obs,
            cd_tipo_admissao, ck_insalubridade, nm_pinsalubridade_valor, ck_periculosidade, nm_periculosidade_valor,
            nm_quebracaixa, cd_tipo_contribucao, ck_habilita_rec_facial, dt_criacao)
    SELECT 1, timestamp '1990-05-10', '', '', '390.533.447-05', '', 0, '', '', c.fk_est_tb_01010, 'M', 1, 5, 1, 26,
           c.pk_id_tb_01020, 'COLABORADOR', '', '', false, '', '', '', '', c.pk_id_tb_01020, '', '', '', '', '',
           'CADASTRO DE EXEMPLO', 2, false, 0, false, 0, 0, 1, false, localtimestamp
    FROM hs_tb_01020 c WHERE c.ds_cid_tb_01020 = 'SAO PAULO' AND c.ds_cig_tb_01020 = 'SP' ORDER BY c.pk_id_tb_01020 LIMIT 1;

    -- every sequence/identity of this schema after its table's highest value (as the tenant creation does)
    FOR r IN
        SELECT c.relname AS t, a.attname AS col,
               pg_get_serial_sequence(format('%I.%I', n.nspname, c.relname), a.attname) AS seq
        FROM pg_class c
        JOIN pg_namespace n ON n.oid = c.relnamespace
        JOIN pg_attribute a ON a.attrelid = c.oid AND a.attnum > 0 AND NOT a.attisdropped
        WHERE n.nspname = current_schema() AND c.relkind = 'r'
          AND pg_get_serial_sequence(format('%I.%I', n.nspname, c.relname), a.attname) IS NOT NULL
    LOOP
        EXECUTE format('SELECT setval(%L, COALESCE((SELECT max(%I) FROM %I), 0) + 1, false)', r.seq, r.col, r.t);
    END LOOP;
END $seed$;
''')
io.open(out, 'w', encoding='utf-8', newline='\n').write(''.join(body))
print(len(order), 'tables', sum(len(v) for v in rows.values()), 'rows;', len(user_fks), 'user FKs')
