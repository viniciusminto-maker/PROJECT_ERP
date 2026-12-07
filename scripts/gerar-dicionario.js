'use strict';
/*
 * Gera docs/DICIONARIO_DE_DADOS.md a partir da ESTRUTURA real do banco (information_schema / pg_catalog) — nunca lê dados.
 *  - Tabelas usadas pelo PROJECT_ERP = as citadas na java-api (com as rotas que usam cada uma).
 *  - Descrição das tabelas e colunas: mapa abaixo + regras pelos prefixos do legado (pk_, fk_, ds_, cd_, dt_, ck_…).
 * Uso:  node scripts/gerar-dicionario.js [schema]      (padrão: project_erp_new; conexão pelas variáveis PG* / PGPASSFILE)
 */
const fs = require('fs');
const path = require('path');
const { Pool } = require('pg');

const RAIZ = path.join(__dirname, '..');
const SCHEMA = process.argv[2] || 'project_erp_new';
const SAIDA = path.join(RAIZ, 'docs', 'DICIONARIO_DE_DADOS.md');

/* ---------------- módulos e descrição das tabelas ---------------- */
const MOD = {
    base: 'Tabelas de apoio (localidades)', org: 'Estrutura da empresa', pessoas: 'Colaboradores', jornada: 'Horários, escalas e regras de cálculo',
    eventos: 'Eventos, resumos e parâmetros de cálculo', ponto: 'Marcações e apuração do ponto', fech: 'Fechamento e banco de horas',
    abono: 'Abonos', rep: 'Relógios de ponto (REP) e integração', audit: 'Auditoria, logs e controle', app: 'App, acesso e sistema (tabelas *_api)',
    docs: 'Documentos e mensagens', epi: 'EPI / materiais', outros: 'Outras tabelas do legado usadas',
};
const T = {
    hs_tb_01010: ['base', 'Unidades da federação (UF).'],
    hs_tb_01011: ['base', 'Países e nacionalidades.'],
    hs_tb_01020: ['base', 'Cidades (com UF, código IBGE e DDD).'],
    hs_tb_01040: ['audit', 'Registro de acessos dos usuários do legado (data e se houve erro).'],
    hs_tb_01050: ['org', 'Empresas (empregadores): razão social, fantasia, CNPJ/CPF, CEI, endereço e parâmetros de impressão do legado.'],
    hs_tb_01060: ['org', 'Departamentos.'],
    hs_tb_01080: ['jornada', 'Tolerâncias de HORA EXTRA (minutos de tolerância por entrada, intervalo, saída, dia e período).'],
    hs_tb_01090: ['jornada', 'Tolerâncias de ATRASO / falta (minutos por entrada, intervalo, saída, dia, período e DSR).'],
    hs_tb_01100: ['eventos', 'Eventos de cálculo (horas normais, extras, faltas, adicional noturno, DSR…), com código da folha e uso no espelho.'],
    hs_tb_01101: ['eventos', 'Resumos (agrupamentos de eventos usados no fechamento e no espelho).'],
    hs_tb_01102: ['eventos', 'Eventos que compõem cada resumo (ordem).'],
    hs_tb_01120: ['eventos', 'Parâmetros de cálculo: qual evento recebe cada tipo de hora (normal, extra, noturna, falta, DSR, férias, afastamento…) e regras especiais.'],
    hs_tb_01121: ['eventos', 'Faixas do parâmetro de cálculo (conversão de evento de origem para destino por percentual/ordem).'],
    hs_tb_01130: ['jornada', 'Calendários (conjuntos de feriados).'],
    hs_tb_01131: ['jornada', 'Feriados e pontes de cada calendário.'],
    hs_tb_01140: ['jornada', 'Horários de trabalho: entrada/refeição/saída por dia da semana, virada, referência, flexível, cafés, apuração pela jornada (britânico) e compensação de atraso.'],
    hs_tb_01150: ['org', 'Centros de custo.'],
    hs_tb_01160: ['org', 'Cargos (no módulo EPI os cargos são as "funções" ligadas aos perfis de materiais).'],
    hs_tb_01170: ['pessoas', 'Colaboradores (vínculos): crachá, Folha, PIS, nome, empresa, cargo, horário, parâmetros, calendário, tolerâncias, admissão e situação.'],
    hs_tb_01171: ['pessoas', 'Situações do colaborador por período: férias, afastamentos e desligamento.'],
    hs_tb_01172: ['rep', 'Biometria: templates digitais do colaborador enviados ao REP.'],
    hs_tb_01173: ['pessoas', 'Lançamentos por data do colaborador (legado), com usuário e exclusão lógica.'],
    hs_tb_01174: ['pessoas', 'Dependentes do colaborador.'],
    hs_tb_01175: ['pessoas', 'Dados pessoais e documentos do colaborador (CPF, RG, CNH, CTPS, endereço, contatos…).'],
    hs_tb_01176: ['pessoas', 'Regras de evento específicas do colaborador (troca de evento de origem por destino com condições).'],
    hs_tb_01177: ['pessoas', 'Aulas do colaborador (hora-aula) por data.'],
    hs_tb_01180: ['abono', 'Justificativas / motivos (usadas em abonos, marcações e situações), ligadas a um evento.'],
    hs_tb_01190: ['jornada', 'Tabelas de hora extra (como distribuir as extras por faixa, dia e tipo).'],
    hs_tb_01191: ['jornada', 'Faixas da tabela de hora extra (semana, tipo, sequência, evento e total).'],
    hs_tb_01220: ['rep', 'Relógios de ponto (REP) / equipamentos: modelo, série, IP, porta, recursos e capacidades.'],
    hs_tb_01221: ['rep', 'Modelos de controle de acesso dos equipamentos.'],
    hs_tb_01222: ['rep', 'Mensagens do controle de acesso.'],
    hs_tb_01223: ['rep', 'Leitores / catracas do controle de acesso.'],
    hs_tb_01224: ['rep', 'Credenciais de comunicação com equipamentos (tipo 1).'],
    hs_tb_01225: ['rep', 'Credenciais de comunicação com equipamentos (tipo 2).'],
    hs_tb_01226: ['rep', 'Credenciais de comunicação com equipamentos (tipo 3).'],
    hs_tb_01227: ['rep', 'Credenciais de comunicação com equipamentos (tipo 4).'],
    hs_tb_01230: ['rep', 'Relógios liberados por usuário.'],
    hs_tb_01231: ['rep', 'Fila de sincronismo de pessoas, cartões e biometria com os REPs.'],
    hs_tb_01310: ['ponto', 'MARCAÇÕES tratadas de cada dia (as que entram no cálculo), com origem, NSR, série e justificativa.'],
    hs_tb_01311: ['ponto', 'BATIDAS BRUTAS recebidas (REP, AFD, app): NSR, série do REP, PIS/CPF e data/hora — nunca alteradas.'],
    hs_tb_01312: ['ponto', 'Coletas/importações de marcações por usuário (período coletado).'],
    hs_tb_01313: ['ponto', 'Marcações em área de importação (antes de virar batida bruta).'],
    hs_tb_01314: ['ponto', 'Localização (posto/obra) do colaborador por dia.'],
    hs_tb_01315: ['ponto', 'Alterações do dia: horário, atividade e virada específicos de uma data.'],
    hs_tb_01320: ['ponto', 'EVENTOS CALCULADOS por dia (resultado da apuração: horas por evento, faltas, referências).'],
    hs_tb_01321: ['abono', 'Abonos lançados por dia (evento abonado, evento destino, justificativa e total).'],
    hs_tb_01322: ['fech', 'Banco de horas: créditos, débitos, quitações e lançamentos por data.'],
    hs_tb_01323: ['fech', 'Lançamentos do período / fechamento por evento (mês/ano, situação e total).'],
    hs_tb_01324: ['fech', 'Folgas lançadas.'],
    hs_tb_01325: ['ponto', 'Anexos (ex.: atestados) ligados a eventos calculados.'],
    hs_tb_01330: ['jornada', 'Escalas de trabalho (revezamento) e suas regras.'],
    hs_tb_01331: ['jornada', 'Horários de cada posição da escala.'],
    hs_tb_01340: ['eventos', 'Ordem/tipo dos eventos (sequência usada em telas e no dashboard).'],
    hs_tb_01370: ['abono', 'Programação de abonos (como no legado): evento origem → destino, justificativa, valores.'],
    hs_tb_01371: ['abono', 'Datas de cada programação de abono.'],
    hs_tb_01372: ['abono', 'Colaboradores de cada programação de abono.'],
    hs_tb_01380: ['ponto', 'Configuração de colunas do tratamento de ponto.'],
    hs_tb_01381: ['ponto', 'Colunas da configuração do tratamento.'],
    hs_tb_01382: ['ponto', 'Eventos de cada coluna da configuração do tratamento.'],
    hs_tb_01383: ['ponto', 'Parâmetros ligados à configuração do tratamento.'],
    hs_tb_01400: ['org', 'Localizações (postos/obras).'],
    hs_tb_01600: ['audit', 'Histórico de alterações cadastrais do colaborador (de → para).'],
    hs_tb_01900: ['fech', 'Períodos de apuração/fechamento por colaborador e resumo (início, fim e situação).'],
    hs_tb_01980: ['audit', 'Versão da estrutura do banco.'],
    hs_tb_01981: ['audit', 'Log de operações (fechamento, abertura de período, calendário…).'],
    hs_tb_01982: ['audit', 'Log de exclusão/alteração de marcações (aponta para hs_tb_01310 — apagar antes da marcação).'],
    hs_tb_01983: ['audit', 'Auditoria de alterações (original × modificado).'],
    hs_tb_01990: ['pessoas', 'Fotos do colaborador (legado).'],
    hs_tb_02002: ['outros', 'Colaboradores por grupo (legado).'],
    hs_tb_02010: ['outros', 'Grupos por período (legado).'],
    hs_tb_02011: ['outros', 'Colaboradores de cada grupo por período (legado).'],
    hs_tb_03006: ['outros', 'Área temporária de relatório apurado (legado).'],
    hs_tb_09000: ['audit', 'Controle de cálculo em andamento (bloqueio por empresa/colaborador).'],
    faces: ['app', 'Faces cadastradas para o reconhecimento facial: foto (base64) e descritor de 128 números por colaborador.'],
    faces_grants_api: ['app', 'Liberações temporárias de cadastro de face.'],
    afd_config_api: ['rep', 'Configuração da geração/leitura de AFD por empresa.'],
    afd_repp_api: ['rep', 'Controle do REP-P (app como registrador de ponto por programa): NSR e dados do AFD.'],
    cerca_pessoas_api: ['app', 'Cerca virtual: locais permitidos por colaborador para bater ponto no app.'],
    loc_batidas_api: ['app', 'Localização (GPS) de cada batida feita pelo app.'],
    dispositivos_api: ['app', 'Aparelhos (celulares/tablets) conectados: token, base e uso.'],
    sessoes_api: ['app', 'Sessões de login do site (token Bearer).'],
    tenants_api: ['app', 'Bases (clientes): schema, nome e configuração de cada base.'],
    usuarios_api: ['app', 'Usuários do site (login, senha em hash SHA-256, perfil, ativo).'],
    usuarios_empresas_api: ['app', 'Empresas que cada usuário pode ver (escopo).'],
    doc_documentos_api: ['docs', 'Documentos enviados para assinatura (PDF, destinatários, prazos).'],
    doc_assinaturas_api: ['docs', 'Assinaturas dos documentos (rosto, data/hora, IP, localização, hash).'],
    msg_pessoas_api: ['docs', 'Mensagens para colaboradores (aparecem no app) e leitura.'],
    epi_caepi_api: ['epi', 'Base OFICIAL de CAs do Ministério do Trabalho (CAEPI) — schema master, atualizada sozinha a cada 20 h.'],
    epi_almox_api: ['epi', 'Almoxarifados.'],
    epi_material_api: ['epi', 'Materiais / EPIs (material e CA na mesma tabela), foto, troca em dias, estoque mínimo.'],
    epi_perfil_api: ['epi', 'Perfis de materiais.'],
    epi_perfil_material_api: ['epi', 'Itens de cada perfil (quantidade e troca em dias).'],
    epi_perfil_cargo_api: ['epi', 'Cargos que usam cada perfil (função = cargo).'],
    epi_estoque_api: ['epi', 'Saldo de cada material em cada almoxarifado.'],
    epi_motivo_api: ['epi', 'Motivos de movimento: 0 entrega, 1 devolução, 2 perda, 3 descarte.'],
    epi_mov_api: ['epi', 'Movimentos (ENTREGA, DEVOLUCAO, TRANSPORTE, DESCARTE): requisição → conclusão com rosto/senha, fotos e termo.'],
    epi_mov_item_api: ['epi', 'Itens de cada movimento (quantidade, CA e validade congelados, próxima troca).'],
    epi_transacao_api: ['epi', 'Extrato do estoque (entrada, entrega, devolução, transferência, ajuste, inventário, descarte).'],
    epi_param_api: ['epi', 'Parâmetros do EPI (textos dos termos, alertas, impedir entrega sem estoque).'],
    epi_gestor_api: ['epi', 'Gestores de materiais (marcação no cadastro de pessoas): usam o almoxarifado pelo app.'],
    epi_inventario_api: ['epi', 'Inventários de cada almoxarifado (código INV-, responsável, hash).'],
    epi_inventario_item_api: ['epi', 'Contagem do inventário: quantidade do sistema × contada.'],
};
const MASTER = new Set(['tenants_api', 'usuarios_api', 'usuarios_empresas_api', 'dispositivos_api', 'sessoes_api', 'epi_caepi_api']);

/* ---------------- colunas: descrições específicas ---------------- */
const C = {
    'hs_tb_01310.st_tip_01310': 'Tipo da marcação: O = original (do relógio/app), I = incluída, D = desconsiderada, F = folga/pré-assinalada, X = abertura do dia (sem hora), Y/P/>/< = incluída furando a virada (mostradas como I).',
    'hs_tb_01310.dt_dtm_01310': 'Data e hora da marcação (NULL na abertura do dia X).',
    'hs_tb_01310.dt_data_01310': 'Dia de apuração ao qual a marcação pertence.',
    'hs_tb_01310.nm_nsr_01310': 'NSR (número sequencial do registro) da batida no REP.',
    'hs_tb_01310.nm_ser_01310': 'Série/número do REP (17 dígitos) de origem.',
    'hs_tb_01310.fk_just_01310': 'Justificativa da inclusão/desconsideração → hs_tb_01180.',
    'hs_tb_01311.nm_nsr_tb_01311': 'NSR da batida (gravado com 10 dígitos).',
    'hs_tb_01311.nm_ser_tb_01311': 'Número do REP de origem (17 dígitos).',
    'hs_tb_01311.dt_marc_tb_01311': 'Data e hora da batida.',
    'hs_tb_01170.nm_codch_hs_tb_01170': 'Crachá.',
    'hs_tb_01170.nm_codf_hs_tb_01170': 'Folha (código do colaborador na folha de pagamento).',
    'hs_tb_01170.nm_pis_hs_tb_01170': 'PIS/PASEP (identifica as batidas no AFD 1510).',
    'hs_tb_01170.dt_adms_hs_tb_01170': 'Data de admissão (o banco de horas conta a partir dela).',
    'hs_tb_01170.ck_dplv_hs_tb_01170': 'Duplo vínculo (mesmo CPF em mais de um cadastro).',
    'hs_tb_01170.ck_desl_01170': 'Desligado.',
    'hs_tb_01170.fk_hor_hs_tb_01140': 'Horário de trabalho → hs_tb_01140.',
    'hs_tb_01170.fk_prd_hs_tb_01120': 'Parâmetros de cálculo → hs_tb_01120.',
    'hs_tb_01170.fk_tatr_hs_tb_01190': 'Tolerância de atrasos → hs_tb_01090.',
    'hs_tb_01170.fk_thex_hs_tb_01180': 'Tolerância de horas extras → hs_tb_01080.',
    'hs_tb_01140.ck_aponta_pela_jornada': 'Apuração pela JORNADA (britânico = desligado: aponta pelo horário).',
    'hs_tb_01140.ck_compensa_atraso': 'Compensa atraso com extra no mesmo dia (só no britânico).',
    'hs_tb_01140.ck_flexivel_unico': 'Flexível único: uma só faixa de flexibilidade para o dia.',
    'hs_tb_01171.ds_sitac_tb_01171': 'Situação: Férias, Afastado, Desligado…',
    'hs_tb_01171.cd_hde_tb_01171': 'Data inicial da situação.',
    'hs_tb_01171.cd_hate_tb_01171': 'Data final da situação.',
    'faces.face_descriptor': 'Descritor facial (JSON com 128 números, um ou mais por pessoa).',
    'faces.img_bs_64': 'Foto do rosto em base64 (usada nos termos e documentos).',
    'usuarios_api.ds_senha': 'Senha em hash SHA-256 (hexadecimal) — nunca em texto.',
    'epi_mov_api.status': 'PENDENTE, EM_TRANSITO (transporte retirado), CONCLUIDO ou CANCELADO.',
    'epi_mov_api.tipo': 'ENTREGA, DEVOLUCAO, TRANSPORTE ou DESCARTE.',
    'epi_mov_api.codigo': 'Código do movimento: ENT-, DEV-, TRA-, DES- ou REQ- (requisição do app) + número.',
    'epi_mov_api.pessoa': 'Colaborador (ou transportador / responsável pelo descarte) → hs_tb_01170.',
    'epi_mov_api.foto': 'Foto da pessoa no momento (JPEG).',
    'epi_mov_api.foto_item': 'Foto do item no momento (JPEG).',
    'epi_mov_api.similaridade': '% de semelhança do rosto com o cadastro.',
    'epi_mov_api.rosto_conferido': 'Rosto conferido com o cadastro (sem trava: falso também conclui).',
    'epi_mov_api.confirmacao': "Como foi confirmado: 'FACE' ou 'SENHA:<login>'.",
    'epi_mov_api.hash': 'SHA-256 do conteúdo do termo + fotos (código de verificação).',
    'epi_mov_api.texto_termo': 'Texto do termo congelado na conclusão.',
    'epi_motivo_api.tipo': '0 = entrega, 1 = devolução, 2 = perda, 3 = descarte.',
    'epi_motivo_api.volta_estoque': 'Na devolução: o item volta para o estoque.',
    'epi_transacao_api.tipo': 'ENTRADA, ENTREGA, DEVOLUCAO, TRANSFERENCIA_SAIDA, TRANSFERENCIA_ENTRADA, AJUSTE, INVENTARIO ou DESCARTE.',
    'epi_transacao_api.quantidade': 'Quantidade com sinal (+ entra, − sai).',
    'epi_material_api.ca': 'Número do CA (opcional).',
    'epi_material_api.troca_dias': 'Periodicidade de troca em dias (o perfil pode sobrescrever).',
    'epi_material_api.foto_origem': 'De onde veio a foto (ConsultaCA, arquivo ou câmera).',
    'epi_mov_item_api.proxima_troca': 'Data da próxima troca calculada na entrega.',
    'epi_inventario_item_api.sistema': 'Quantidade que o sistema tinha no almoxarifado na hora da contagem.',
    'epi_inventario_item_api.contado': 'Quantidade contada (passa a ser o estoque).',
    'epi_param_api.bloqueia_sem_estoque': 'Impede entrega sem estoque (desligado = roda liso; estoque pode ficar negativo).',
};
// abreviações dos nomes do legado
const AB = {
    nome: 'nome', nom: 'nome', cod: 'código', codigo: 'código', desc: 'descrição', des: 'descrição', descricao: 'descrição', dsc: 'descrição',
    excl: 'excluído (exclusão lógica)', excluido: 'excluído (exclusão lógica)', cri: 'data de criação', cric: 'data de criação', criacao: 'data de criação', cria: 'data de criação', criad: 'data de criação', criac: 'data de criação',
    grav: 'data de gravação', grv: 'data de gravação', emp: 'empresa', empr: 'empresa', enpr: 'empresa', ide: 'empresa', func: 'colaborador', funcionario: 'colaborador', fun: 'colaborador',
    carg: 'cargo', hor: 'horário', dpt: 'departamento', ctrc: 'centro de custo', caln: 'calendário', pis: 'PIS', cpf: 'CPF', cnpj: 'CNPJ', rz: 'razão social', nm: 'nome fantasia',
    end: 'endereço', endereco: 'endereço', brr: 'bairro', bairro: 'bairro', cple: 'complemento', complemento: 'complemento', fon: 'telefone', telefone: 'telefone', cep: 'CEP', mail: 'e-mail', email: 'e-mail',
    adms: 'admissão', desl: 'desligado', sal: 'salário', just: 'justificativa', evt: 'evento', evento: 'evento', even: 'evento', evet: 'evento', motv: 'motivo',
    marc: 'marcação', nsr: 'NSR', ser: 'série do REP', seri: 'série do REP', data: 'data', dtm: 'data e hora', tip: 'tipo', tipo: 'tipo', sit: 'situação', sitac: 'situação',
    obs: 'observação', usu: 'usuário', usua: 'usuário', usuario: 'usuário', idu: 'usuário', ini: 'início', inicio: 'início', fim: 'fim', fecha: 'fechamento', totl: 'total', total: 'total',
    mes: 'mês', ano: 'ano', lanc: 'lançamento', lancamento: 'lançamento', seq: 'sequência', sequencia: 'sequência', seqe: 'sequência', seqc: 'sequência', ordn: 'ordem', res: 'responsável',
    uf: 'UF', pais: 'país', cid: 'cidade', est: 'estado', ddd: 'DDD', val: 'valor', valor: 'valor', ativo: 'ativo', serial: 'número de série', ip: 'endereço IP', porta: 'porta',
    escl: 'escala', dsr: 'DSR', folg: 'folga', ferias: 'férias', afast: 'afastamento', referencia: 'referência', refern: 'referência', entrada: 'entrada', saida: 'saída', virada: 'virada do dia', jornada: 'jornada',
    flexivel: 'flexível', utiliza: 'utiliza', proc: 'processamento', perc: 'percentual', mne: 'tolerância na entrada (min)', mns: 'tolerância na saída (min)', mni: 'tolerância no intervalo (min)',
    mnd: 'tolerância no dia (min)', mnsm: 'tolerância na semana (min)', mnp: 'tolerância no período (min)', soma: 'soma as tolerâncias', diasm: 'dia da semana', menos: 'horas negativas', falt: 'falta',
    cred: 'credencial', relg: 'relógio', fabr: 'fabricante', mode: 'modelo', model: 'modelo', templ: 'template', jpg: 'imagem JPEG', byte: 'conteúdo binário', anexo: 'anexo',
    rpf: 'repete todo ano', tpf: 'tipo (feriado/ponte)', dsf: 'descrição do feriado', dtf: 'data do feriado', blc: 'bloqueado', tmp: 'momento', hde: 'data inicial', hate: 'data final',
    // dias da semana e horário
    dom: 'domingo', seg: 'segunda', ter: 'terça', qua: 'quarta', qui: 'quinta', sex: 'sexta', sab: 'sábado', cafe: 'café', a: 'A', b: 'B',
    saidarefeicao: 'saída para refeição', entradarefeicao: 'volta da refeição', refeicao: 'refeição', trabalhada: 'trabalhada', descontada: 'descontada', manual: 'manual',
    alternativo: 'alternativo', compensa: 'compensa', compensado: 'compensado', semanal: 'semanal', aponta: 'aponta', pela: 'pela', atraso: 'atraso', unico: 'único',
    descanso: 'descanso', concatena: 'concatena', noturno: 'noturno', herefeicao: 'hora extra na refeição', sobreaviso: 'sobreaviso', semana: 'semana', tempo: 'tempo',
    // colaborador
    codch: 'crachá', codf: 'Folha', prd: 'parâmetros de cálculo', tatr: 'tolerância de atrasos', thex: 'tolerância de horas extras', alt1: 'alternativo 1', alt2: 'alternativo 2', alt3: 'alternativo 3',
    scal: 'escala', dplv: 'duplo vínculo', calc: 'calcula o ponto', istmarc: 'isento de marcação', catg: 'categoria', adcn: 'adicional', int: 'intervalo', toler: 'tolerância',
    min: 'minutos', dianormal: 'como dia normal', horaextra: 'hora extra', horasmes: 'horas por mês', base: 'base', folga: 'folga', localizacao: 'localização',
    preassinalado: 'intervalo pré-assinalado', lider: 'líder', gral: 'grau', parentesco: 'parentesco', ir: 'IR', salariofamilia: 'salário-família', emissao: 'emissão',
    orgaoemissor: 'órgão emissor', vencimento: 'vencimento', categoria: 'categoria', estadocivil: 'estado civil', racacor: 'raça/cor', nacionaldade: 'nacionalidade', nacionalidade: 'nacionalidade',
    naturalidade: 'naturalidade', apelido: 'apelido', pai: 'pai', mae: 'mãe', cidade: 'cidade', celelular: 'celular', celular: 'celular', admissao: 'admissão', insalubridade: 'insalubridade',
    pinsalubridade: 'percentual de insalubridade', periculosidade: 'periculosidade', experiencia: 'experiência', exame: 'exame', medico: 'médico', quebracaixa: 'quebra de caixa', rais: 'RAIS',
    contribucao: 'contribuição', rg: 'RG', cnh: 'CNH', carteira: 'CTPS', serie: 'série', nascimento: 'nascimento', escolaridade: 'escolaridade', sexo: 'sexo',
    portadornecessidade: 'pessoa com deficiência', calculo: 'cálculo', aula: 'aula', facial: 'facial', numero: 'número', masc: 'máscara', masf: 'máscara', cig: 'código IBGE',
    ist: 'inscrição estadual', cei: 'CEI/CNO', exf: 'exibe no filtro', mal: 'e-mail', tde: 'todas as empresas', bhmat: 'banco de horas', avptip: 'tipo de aviso prévio', avptemp: 'tempo de aviso prévio',
    // eventos / parâmetros
    habilita: 'habilita', espelho: 'espelho', texto: 'texto', web: 'web', verba: 'verba', monetaria: 'monetária', atestado: 'atestado', fto: 'fator', folh: 'folha',
    utilizar: 'utilizar', difere: 'diferencia', diferenciar: 'diferenciar', cons: 'considera', fer: 'férias', afastamento: 'afastamento', atuacao: 'atuação', condicao: 'condição',
    minima: 'mínima', maxima: 'máxima', minimo: 'mínimo', maximo: 'máximo', origem: 'origem', destino: 'destino', orig: 'origem', destin: 'destino', excedn: 'excedente', porc: 'percentual',
    ideven: 'evento', idevnt: 'evento', abonar: 'a abonar', justific: 'justificativa', normal: 'normal', falta: 'falta', ponte: 'ponte', compens: 'compensação', feriado: 'feriado',
    trabalho: 'trabalho', grp: 'grupo', agrupamento: 'agrupamento', dia: 'dia', ult: 'último', trab: 'trabalho', hbase: 'horas base', indc: 'índice',
    // marcações / REP
    rel: 'relógio', crd: 'credencial', dsm: 'dia da semana', atv: 'atividade', atva: 'atividade alternativa', atividade: 'atividade', parametro: 'parâmetro', import: 'importação',
    cartao: 'cartão', cartoes: 'cartões', biometria: 'biometria', capac: 'capacidade', quant: 'quantidade', qtd: 'quantidade', usa: 'usa', max: 'máximo', senha: 'senha', chave: 'chave',
    mascara: 'máscara de rede', getware: 'gateway', timeout: 'tempo limite', barras: 'código de barras', proximidade: 'proximidade', teclado: 'teclado', rep: 'REP', mrp: 'MRP',
    mac: 'endereço MAC', bobina: 'bobina', marcacoes: 'marcações', testado: 'testado', ping: 'ping', formatacao: 'formatação', controlador: 'controlador', funcao: 'função',
    sinaleiro: 'sinaleiro', turno: 'turno', mensal: 'mensal', periodica: 'periódica', cionamento: 'acionamento', acionamento: 'acionamento', controlado: 'controlado', primeiro: 'primeiro',
    segundo: 'segundo', digitos: 'dígitos', digito: 'dígito', sentido: 'sentido', passagem: 'passagem', leitors: 'leitores', leitor: 'leitor', sincronismo: 'sincronismo', template: 'template',
    sincronizado: 'sincronizado', erro: 'erro', provisorio: 'provisório', envio: 'envio', equipamento: 'equipamento', modelo: 'modelo', gsm: 'GSM', firmware: 'firmware',
    credencial: 'credencial', checagem: 'checagem', via: 'via', terminal: 'terminal', digital: 'digital', rsa: 'RSA', expoente: 'expoente', mensagem: 'mensagem', acesso: 'acesso',
    scerr: 'com erro', opcao: 'opção', de: 'de', para: 'para', alteracao: 'alteração', habilitado: 'habilitado', ver: 'versão', tab: 'tabela', original: 'original',
    modificado: 'modificado', datahora: 'data e hora', exclusao: 'exclusão', lancam: 'lançamento', arquivo: 'arquivo', content: 'tipo de conteúdo', type: '',
    // app / EPI / documentos
    raio: 'raio (m)', lat: 'latitude', lng: 'longitude', precisao: 'precisão (m)', dispositivo: 'aparelho', token: 'token', uso: 'uso', expira: 'expira', refresh: 'renovação',
    tenant: 'base', login: 'login', hash: 'hash SHA-256', criado: 'criado', por: 'por', em: 'em', alterado: 'alterado', validade: 'validade', status: 'situação', ultimo: 'último',
    html: 'HTML', estoque: 'estoque', item: 'item', conferido: 'conferido', dias: 'dias', unit: 'unitário', troca: 'troca', alerta: 'alerta', horario: 'horário',
    pessoa: 'pessoa', empresa: 'empresa', empresas: 'empresas', periodo: 'período', local: 'local', titulo: 'título', pagina: 'página', modo: 'modo', lida: 'lida',
    exibicoes: 'exibições', duracao: 'duração', situacao: 'situação', fabricante: 'fabricante', requisicao: 'requisição', termo: 'termo', cancel: 'cancelamento',
    entrega: 'entrega', devolucao: 'devolução', transporte: 'transporte', ca: 'CA', descarte: 'descarte', inicial: 'inicial', final: 'final', perfil: 'perfil',
    apuracao: 'apuração', marcacao: 'marcação', foto: 'foto', similaridade: 'similaridade (%)', geo: 'localização', assinatura: 'assinatura', assinado: 'assinado', visto: 'visto',
    doc: 'documento', descriptor: 'descritor facial', amostras: 'amostras', cadastro: 'cadastro', sessao: 'sessão', exp: 'expiração', label: 'rótulo', database: 'banco',
    schema: 'schema', master: 'master', minutos: 'minutos', horas: 'horas', hora: 'hora', coletor: 'coletor', offline: 'offline', gravado: 'gravado', linha: 'linha', resp: 'responsável',
    almox: 'almoxarifado', concluido: 'concluído', motivo: 'motivo', material: 'material', inv: 'inventário', mov: 'movimento', perfil_: '', cargo: 'cargo', quantidade: 'quantidade', ativo: 'ativo', obs: 'observação', ip: 'endereço IP', usuario: 'usuário', chegada: 'chegada', cancelado: 'cancelado', desde: 'desde', localizacao: 'localização',
    x: 'posição X', y: 'posição Y', w: 'largura', h: 'altura', pos: 'posição', alert: 'alerta', ciclo: 'ciclo', trans: 'transação', deb: 'débito', ref: 'referência',
};
const PREF = { pk: 'Identificador (chave primária)', fk: 'Referência', ds: 'Texto', cd: 'Código/valor', dt: 'Data', ck: 'Sim/não', st: 'Situação/tipo (código)', vl: 'Valor', nm: 'Número',
    nr: 'Número (minutos/quantidade)', hr: 'Hora', id: 'Identificador', bn: 'Conteúdo binário', fl: 'Indicador', ch: 'Indicador', bs: 'Conteúdo' };

function descreverColuna(tab, col, tipo, fks) {
    const k = `${tab}.${col}`; if (C[k]) return C[k];
    if (tab === 'hs_tb_01140') {          // horário: campos por dia da semana gravados em MINUTOS desde 00:00
        const m = /^cd_(dom|seg|ter|qua|qui|sex|sab)_(.+)$/.exec(col);
        if (m) {
            const dia = AB[m[1]], campo = m[2].split('_').map(p => (p in AB ? AB[p] : p)).filter(Boolean).join(' ');
            if (/_referencia$/.test(col)) return `${dia}: dia da jornada de "${campo.replace(/ referência$/, '')}" (0 = mesmo dia, 1 = dia seguinte, 2 = dois dias depois).`;
            if (/jornada/.test(col)) return `${dia}: ${campo} (minutos).`;
            return `${dia}: ${campo} (hora gravada em minutos desde 00:00).`;
        }
        if (col === 'cd_dsr' || col === 'cd_compensado') return `Dia da semana do ${col === 'cd_dsr' ? 'DSR' : 'dia compensado'} (0 = domingo … 6 = sábado).`;
        if (/^cd_tempo_cafe_/.test(col) || col === 'cd_jornada_semanal') return `${col === 'cd_jornada_semanal' ? 'Jornada semanal' : 'Tempo do café ' + col.slice(-1).toUpperCase()} (minutos).`;
    }
    const fk = fks.find(f => f.coluna === col);
    if (fk) return `Referência → ${fk.alvo}${T[fk.alvo] ? ' (' + T[fk.alvo][1].split(/[.(:]/)[0].trim().toLowerCase() + ')' : ''}.`;
    if (col === 'id') return 'Identificador (sequencial).';
    const ref = /^([a-z]+)_id$/.exec(col); if (ref) return `Referência ao(à) ${AB[ref[1]] || ref[1]} (id).`;
    const partes = col.toLowerCase().split('_');
    const pre = PREF[partes[0]] && partes.length > 1 ? partes[0] : null;
    // referência pelo número de outra tabela no nome (padrão do legado: fk_xxx_hs_tb_01140, fk_id_tb_01170, fk_01170)
    const num = (col.match(/(\d{5})/g) || []).find(n => !tab.endsWith(n));
    const palavras = partes.slice(pre ? 1 : 0).filter(p => !/^(hs|tb|\d{4,5})$/.test(p) && p !== 'id');
    const sig = palavras.map(p => (p in AB ? AB[p] : p)).filter((v, i, a) => v && a.indexOf(v) === i).join(' ');
    if (pre === 'pk') return 'Identificador (chave primária).';
    if (pre === 'fk' || (num && /^(fk|id)/.test(col))) return `Referência${num ? ' → hs_tb_' + num + (T['hs_tb_' + num] ? ' (' + T['hs_tb_' + num][1].split(/[.(:]/)[0].trim().toLowerCase() + ')' : '') : ''}${sig && !num ? ': ' + sig : ''}.`;
    if (pre === 'ck' || tipo === 'boolean') return `Sim/não: ${sig || col}.`;
    if (pre === 'dt' || /timestamp|date/.test(tipo)) return `Data${/timestamp/.test(tipo) ? ' e hora' : ''}: ${sig || col}.`;
    if (pre) return `${PREF[pre]}: ${sig || col}.`;
    return sig ? sig.charAt(0).toUpperCase() + sig.slice(1) + '.' : col;
}

/* ---------------- código: quais tabelas e rotas ---------------- */
// a API é a java-api: todos os .java dela
const JAVA = path.join(RAIZ, 'java-api', 'src', 'main', 'java');
const arquivosJava = (d = JAVA) => fs.readdirSync(d, { withFileTypes: true })
    .flatMap(e => e.isDirectory() ? arquivosJava(path.join(d, e.name)) : e.name.endsWith('.java') ? [path.join(d, e.name)] : []);
function lerUso() {
    const arqs = arquivosJava();
    const uso = {};
    for (const a of arqs) {
        let rota = null;
        for (const l of fs.readFileSync(a, 'utf8').split('\n')) {
            const r = /app\.(get|post|put|delete)\(\s*"([^"]+)/.exec(l); if (r) rota = `${r[1].toUpperCase()} ${r[2].replace(/\(\\\\d\+\)|\(\\d\+\)/g, '')}`;
            for (const t of l.match(/\b(hs_tb_\d{5}|faces|[a-z][a-z0-9_]*_api)\b/g) || []) {
                const u = (uso[t] = uso[t] || { arquivos: new Set(), rotas: new Set() });
                u.arquivos.add(path.basename(a)); if (rota) u.rotas.add(rota);
            }
        }
    }
    return uso;
}

(async () => {
    const pool = new Pool({ host: process.env.PGHOST || 'localhost', database: process.env.PGDATABASE || 'project_erp', user: process.env.PGUSER || 'postgres', port: +(process.env.PGPORT || 5432) });
    const q = async (s, p) => (await pool.query(s, p)).rows;
    const uso = lerUso();
    const tabelas = await q(`SELECT c.relname AS t, obj_description(c.oid) AS comentario FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE n.nspname = $1 AND c.relkind IN ('r','p') ORDER BY 1`, [SCHEMA]);
    const cols = await q(`SELECT c.table_name t, c.column_name c, c.ordinal_position o, c.is_nullable n, c.column_default d,
            CASE WHEN c.data_type IN ('character varying','character') THEN c.data_type || COALESCE('(' || c.character_maximum_length || ')', '')
                 WHEN c.data_type = 'numeric' AND c.numeric_precision IS NOT NULL THEN 'numeric(' || c.numeric_precision || ',' || c.numeric_scale || ')'
                 WHEN c.data_type = 'USER-DEFINED' THEN c.udt_name ELSE c.data_type END AS tipo,
            col_description(format('%I.%I', c.table_schema, c.table_name)::regclass, c.ordinal_position) AS comentario
        FROM information_schema.columns c WHERE c.table_schema = $1 ORDER BY c.table_name, c.ordinal_position`, [SCHEMA]);
    const pks = await q(`SELECT tc.table_name t, kcu.column_name c FROM information_schema.table_constraints tc JOIN information_schema.key_column_usage kcu
        ON kcu.constraint_name = tc.constraint_name AND kcu.table_schema = tc.table_schema WHERE tc.table_schema = $1 AND tc.constraint_type = 'PRIMARY KEY'`, [SCHEMA]);
    const fks = await q(`SELECT cl.relname t, a.attname coluna, cf.relname alvo, af.attname alvo_col
        FROM pg_constraint co JOIN pg_class cl ON cl.oid = co.conrelid JOIN pg_namespace n ON n.oid = cl.relnamespace JOIN pg_class cf ON cf.oid = co.confrelid
        JOIN LATERAL unnest(co.conkey, co.confkey) WITH ORDINALITY AS k(a1, a2, i) ON true
        JOIN pg_attribute a ON a.attrelid = co.conrelid AND a.attnum = k.a1 JOIN pg_attribute af ON af.attrelid = co.confrelid AND af.attnum = k.a2
        WHERE co.contype = 'f' AND n.nspname = $1`, [SCHEMA]);
    const idx = await q(`SELECT tablename t, indexname i, indexdef d FROM pg_indexes WHERE schemaname = $1 ORDER BY 1, 2`, [SCHEMA]);
    const funcs = await q(`SELECT p.proname nome, pg_get_function_identity_arguments(p.oid) args, obj_description(p.oid) comentario FROM pg_proc p JOIN pg_namespace n ON n.oid = p.pronamespace
        WHERE n.nspname = $1 ORDER BY 1`, [SCHEMA]);
    await pool.end();

    const porT = (arr, k = 't') => arr.reduce((m, x) => ((m[x[k]] = m[x[k]] || []).push(x), m), {});
    const C_ = porT(cols), PK = porT(pks), FK = porT(fks), IX = porT(idx);
    const existe = new Set(tabelas.map(x => x.t));
    // só as tabelas do PROJECT_ERP (criadas por ele: *_api e faces); as hs_tb_* do legado ficam fora (pedido)
    const doLite = t => /_api$/.test(t) || t === 'faces';
    const usadas = tabelas.filter(x => uso[x.t] && doLite(x.t)).map(x => x.t);
    const naoExistem = Object.keys(uso).filter(t => !existe.has(t) && T[t] && doLite(t));
    const codigo = arquivosJava().map(f => fs.readFileSync(f, 'utf8')).join('\n');
    const funcsUsadas = funcs.filter(f => new RegExp('\\b' + f.nome + '\\s*\\(').test(codigo));
    const esc = s => String(s ?? '').replace(/\|/g, '\\|').replace(/\r?\n/g, ' ');
    const anc = t => t.replace(/[^a-z0-9_]/g, '');

    const L = [];
    L.push('# Dicionário de dados — PROJECT_ERP', '');
    L.push(`> Gerado automaticamente por \`scripts/gerar-dicionario.js\` a partir da **estrutura** do banco (schema \`${SCHEMA}\`) em ${new Date().toLocaleString('pt-BR', { timeZone: 'America/Sao_Paulo' })}. Não contém dados de pessoas.`);
    L.push('> Para atualizar depois de mudar o banco: `node scripts/gerar-dicionario.js`.', '');
    L.push('## Como ler', '',
        '- **Banco**: PostgreSQL. Cada cliente (base) tem o seu *schema* com as mesmas tabelas; o schema **master** guarda as bases, usuários, aparelhos e a base oficial de CA.',
        '- Este dicionário traz **só as tabelas do PROJECT_ERP** (as `*_api` e `faces`). As tabelas `hs_tb_NNNNN` do sistema legado (cadastros, marcações, cálculo) não entram aqui; quando uma coluna aponta para uma delas, a descrição diz qual é.',
        '- **Tabelas `*_api`** (e `faces`): criadas pelo PROJECT_ERP (site, app, documentos, EPI). As do EPI são criadas sozinhas no primeiro uso em cada base.',
        '- **Exclusão lógica**: colunas `ck_excl…` / `ck_excluido` = registro apagado para o sistema, mas mantido no banco.',
        '- **Chave**: PK = chave primária; FK = chave estrangeira declarada no banco. Muitas referências do legado **não** são FK declaradas — a descrição indica a tabela de destino pelo número no nome.', '',
        '| Prefixo | Significado | | Prefixo | Significado |', '|---|---|---|---|---|',
        '| `pk_` | identificador (chave primária) | | `ck_` | sim/não (boolean) |', '| `fk_` | referência a outra tabela | | `st_` | situação/tipo (código) |',
        '| `ds_` | texto/descrição | | `dt_` | data ou data/hora |', '| `cd_` | código ou valor | | `nm_` / `nr_` | número (NSR, PIS, minutos…) |',
        '| `vl_` | valor | | `bn_` / `bs_` | conteúdo binário / base64 |', '');
    // índice
    L.push('## Índice por módulo', '');
    const grupos = {};
    for (const t of usadas) (grupos[(T[t] || ['outros'])[0]] = grupos[(T[t] || ['outros'])[0]] || []).push(t);
    for (const g of Object.keys(MOD)) if (grupos[g]) {
        L.push(`### ${MOD[g]}`, '', '| Tabela | Descrição | Colunas |', '|---|---|---|');
        for (const t of grupos[g]) L.push(`| [\`${t}\`](#${anc(t)}) | ${esc((T[t] || [, ''])[1])}${MASTER.has(t) ? ' *(schema master)*' : ''} | ${(C_[t] || []).length} |`);
        L.push('');
    }
    // tabelas
    L.push('## Tabelas', '');
    for (const g of Object.keys(MOD)) for (const t of grupos[g] || []) {
        const cs = C_[t] || [], pk = new Set((PK[t] || []).map(x => x.c)), fk = FK[t] || [];
        L.push(`### ${t}`, '', `**${(T[t] || [, 'Tabela do legado.'])[1]}**`, '');
        L.push(`- Módulo: ${MOD[g]}${MASTER.has(t) ? ' · fica no schema **master**' : ''}`);
        if (tabelas.find(x => x.t === t)?.comentario) L.push(`- Comentário no banco: ${tabelas.find(x => x.t === t).comentario}`);
        const u = uso[t];
        if (u) L.push(`- Usada em: ${[...u.arquivos].map(a => '`' + a + '`').join(', ')}${u.rotas.size ? ` — rotas: ${[...u.rotas].slice(0, 12).map(r => '`' + r + '`').join(', ')}${u.rotas.size > 12 ? ` e mais ${u.rotas.size - 12}` : ''}` : ''}`);
        L.push('', '| # | Coluna | Tipo | Nulo | Padrão | Chave | Descrição |', '|---|---|---|---|---|---|---|');
        for (const c of cs) {
            const ch = [pk.has(c.c) ? 'PK' : '', ...fk.filter(f => f.coluna === c.c).map(f => `FK → ${f.alvo}.${f.alvo_col}`)].filter(Boolean).join(' ');
            L.push(`| ${c.o} | \`${c.c}\` | ${esc(c.tipo)} | ${c.n === 'YES' ? 'sim' : 'não'} | ${c.d ? '`' + esc(String(c.d).slice(0, 40)) + '`' : ''} | ${ch} | ${esc(c.comentario || descreverColuna(t, c.c, c.tipo, fk))} |`);
        }
        const ix = (IX[t] || []).filter(i => !/_pkey$/.test(i.i));
        if (ix.length) L.push('', 'Índices: ' + ix.map(i => `\`${i.i}\` (${esc(/\((.*)\)/.exec(i.d)?.[1] || '')}${/UNIQUE/.test(i.d) ? ', único' : ''})`).join('; '));
        L.push('');
    }
    if (naoExistem.length) L.push('## Tabelas citadas no código e ausentes neste schema', '', 'Ficam em outro schema (master) ou são criadas no primeiro uso:', '', ...naoExistem.map(t => `- \`${t}\` — ${(T[t] || [, ''])[1]}`), '');
    fs.mkdirSync(path.dirname(SAIDA), { recursive: true });
    fs.writeFileSync(SAIDA, L.join('\n'));
    console.log(`OK ${SAIDA}: ${usadas.length} tabelas do Lite, ${cols.filter(c => usadas.includes(c.t)).length} colunas.`);
})().catch(e => { console.error(e.message); process.exit(1); });
