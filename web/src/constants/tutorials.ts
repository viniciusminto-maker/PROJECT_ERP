/*
 * Passo a passo guiado da Maya (porte de src/js/tutoriais.js para o painel React).
 * Cada passo: rota (abre antes, opcional), alvo descrito pelo que a pessoa vê (botão, campo, título da seção, menu;
 * `sel` só em último caso; sem alvo o balão fica no centro), texto curto e imperativo, e espera (o alvo só aparece
 * depois de uma ação do usuário). Plataforma 'app' = só texto. O código da folha se chama "Folha" (nunca "Matrícula").
 */
import type { Tutorial } from "../utils/ai/target";

const PERSON_ROW = { sel: ".tabela tbody tr" };

export const TUTORIALS: Tutorial[] = [
  /* ===================================================== CADASTROS ===================================================== */
  {
    id: "cadastrar-colaborador",
    title: "Cadastrar colaborador",
    platform: "site",
    keywords: [
      "cadastrar colaborador",
      "novo colaborador",
      "cadastrar pessoa",
      "nova pessoa",
      "cadastrar funcionario",
      "novo funcionario",
      "admitir funcionario",
      "incluir colaborador",
    ],
    steps: [
      {
        route: "/persons",
        target: { button: "Novo cadastro" },
        text: 'Clique em "Novo cadastro" para abrir o cadastro de um novo colaborador.',
      },
      {
        target: { field: "Nome completo" },
        wait: true,
        text: "Digite o nome completo. O sistema coloca em maiúsculas sozinho.",
      },
      {
        target: { field: "CPF" },
        wait: true,
        text: "Informe CPF e PIS: o sistema confere os números na hora e avisa se o CPF já existe em outro vínculo.",
      },
      {
        target: { field: "Crachá" },
        wait: true,
        text: "Confira o crachá (já vem o próximo livre) e a Folha, logo ao lado.",
      },
      {
        target: { title: "Vínculo" },
        wait: true,
        text: 'Na seção "Vínculo", preencha admissão, empresa, departamento, centro de custo, cargo, horário e parâmetros.',
      },
      {
        target: { field: "Empresa" },
        wait: true,
        text: 'Escolha a empresa. O "+" ao lado cria um item novo na hora.',
      },
      {
        target: { title: "Jornada" },
        wait: true,
        text: 'Em "Jornada", escolha horário fixo ou escala. Depois confira as tolerâncias e o contato logo abaixo.',
      },
      {
        target: { button: "Salvar" },
        text: 'Clique em "Salvar". Os campos obrigatórios que faltarem ficam destacados.',
      },
    ],
  },
  {
    id: "cadastrar-rosto-site",
    title: "Cadastrar o rosto (foto) do colaborador no site",
    platform: "site",
    keywords: [
      "cadastrar rosto",
      "cadastrar face",
      "cadastrar foto",
      "foto do colaborador",
      "biometria facial",
      "trocar foto",
      "face do funcionario",
      "reconhecimento facial",
    ],
    steps: [
      {
        route: "/persons",
        target: { field: "Buscar" },
        text: 'Busque a pessoa pelo nome, crachá ou CPF. O filtro "Rosto" mostra quem ainda não tem rosto.',
      },
      { target: PERSON_ROW, text: "Clique na pessoa para abrir o cadastro." },
      {
        target: { title: "Foto" },
        wait: true,
        text: "Esta é a foto do cadastro: ela também é usada no reconhecimento facial do ponto.",
      },
      {
        target: { button: "Tirar foto" },
        wait: true,
        text: 'Clique em "Tirar foto" para usar a câmera (ou em "Escolher arquivo" para enviar um JPG/PNG).',
      },
      {
        target: { button: "Capturar" },
        wait: true,
        text: 'Centralize o rosto, de frente e com boa luz, e clique em "Capturar".',
      },
      {
        target: { button: "Salvar" },
        wait: true,
        text: 'Clique em "Salvar": só aí a foto é gravada.',
      },
    ],
  },
  {
    id: "trocar-horario-pessoa",
    title: "Trocar o horário de uma pessoa",
    platform: "site",
    keywords: [
      "trocar horario",
      "mudar horario",
      "alterar horario",
      "trocar jornada",
      "mudar escala da pessoa",
      "trocar escala",
      "horario do colaborador",
    ],
    steps: [
      {
        route: "/persons",
        target: { field: "Buscar" },
        text: "Busque a pessoa pelo nome, crachá ou CPF.",
      },
      { target: PERSON_ROW, text: "Clique na pessoa para abrir o cadastro." },
      {
        target: { title: "Jornada" },
        wait: true,
        text: 'Na seção "Jornada" fica o histórico: a troca vale a partir da data informada e o passado continua como estava.',
      },
      {
        target: { button: "Incluir vigência" },
        wait: true,
        text: 'Em "Nova vigência", escolha Horário ou Escala, o novo horário e a data "De", e clique em "Incluir vigência".',
      },
      {
        text: "Confira a prévia do histórico e confirme. Para trocar de vários de uma vez, use Rotinas › Manutenção geral.",
      },
    ],
  },
  {
    id: "trocar-horario-manutencao-geral",
    title: "Trocar o horário de vários colaboradores (Manutenção geral)",
    platform: "site",
    keywords: [
      "manutencao geral",
      "trocar horario em lote",
      "alterar varios colaboradores",
      "trocar horario de varios",
      "alteracao em massa",
      "mudar horario de todos",
    ],
    steps: [
      {
        route: "/routines/maintenance",
        target: { title: "1 · Colaboradores" },
        text: "Filtre os colaboradores por empresa, departamento, cargo, horário atual ou nome, e marque todos da lista ou só os que vão mudar.",
      },
      { target: { field: "Campo" }, text: 'Em "Campo", escolha "Horário" (ou "Escala").' },
      { target: { field: "Novo horário" }, wait: true, text: "Escolha o novo horário." },
      {
        target: { field: "A partir de" },
        wait: true,
        text: "Informe a partir de quando vale. Antes dessa data continua o horário antigo.",
      },
      { target: { button: "Aplicar" }, text: 'Clique em "Aplicar" e confirme.' },
      { target: { button: "Histórico" }, text: 'Dá para desfazer pela aba "Histórico".' },
    ],
  },
  {
    id: "cadastrar-horario",
    title: "Cadastrar horário",
    platform: "site",
    keywords: [
      "cadastrar horario",
      "novo horario",
      "criar horario",
      "horario de trabalho",
      "jornada semanal",
      "horario britanico",
    ],
    steps: [
      {
        route: "/registrations/schedules",
        target: { button: "Novo" },
        text: 'Clique em "Novo" para criar um horário.',
      },
      {
        target: { field: "Nome" },
        wait: true,
        text: 'Dê um nome ao horário, por exemplo "08:00 12:00 13:00 17:00".',
      },
      {
        target: { field: "Apuração" },
        wait: true,
        text: "Escolha a apuração: Britânico (horário fixo) ou Jornada.",
      },
      {
        target: { title: "Configuração dos dias" },
        wait: true,
        text: 'Na segunda-feira, informe entrada, saída para refeição, volta e saída. Use o "2" quando passar da meia-noite.',
      },
      {
        target: { button: "Copiar" },
        wait: true,
        text: 'Clique em "Copiar" para repetir a segunda nos outros dias de jornada.',
      },
      {
        target: { title: "Configuração dos dias" },
        wait: true,
        text: "Ajuste o tipo dos dias de folga: um DSR, um Compensado e os demais como Dia livre.",
      },
      {
        target: { button: "Salvar" },
        wait: true,
        text: 'Confira a jornada semanal e clique em "Salvar".',
      },
    ],
  },
  {
    id: "cadastrar-escala",
    title: "Cadastrar escala",
    platform: "site",
    keywords: [
      "cadastrar escala",
      "nova escala",
      "escala 12x36",
      "escala 6x1",
      "revezamento",
      "criar escala",
    ],
    steps: [
      {
        route: "/registrations/rosters",
        target: { button: "Novo" },
        text: 'Clique em "Novo" para criar uma escala.',
      },
      {
        target: { field: "Descrição" },
        wait: true,
        text: 'Dê um nome à escala, por exemplo "12x36 NOTURNO".',
      },
      {
        target: { field: "Início do ciclo" },
        wait: true,
        text: "Informe o início do ciclo: o 1º dia da sequência.",
      },
      {
        target: { title: "Sequência de dias" },
        wait: true,
        text: "Use um modelo pronto (12x36, 6x1, 5x2...) ou monte a sequência: para cada dia de trabalho, escolha o horário.",
      },
      {
        target: { button: "Adicionar dia" },
        wait: true,
        text: 'Use "+ Adicionar dia" para aumentar a sequência. Logo abaixo aparece a prévia dos próximos 14 dias.',
      },
      { target: { button: "Salvar" }, wait: true, text: 'Clique em "Salvar".' },
    ],
  },
  {
    id: "calendario-feriados",
    title: "Calendário e feriados da cidade",
    platform: "site",
    keywords: [
      "calendario",
      "feriados",
      "cadastrar feriado",
      "feriado municipal",
      "buscar feriados",
      "feriados da cidade",
      "novo calendario",
    ],
    steps: [
      {
        route: "/registrations/calendars",
        target: { button: "Novo calendário" },
        text: 'Clique em "Novo calendário" (ou clique num calendário da lista para editar).',
      },
      {
        target: { field: "Cidade" },
        wait: true,
        text: "Digite o nome da cidade e escolha na lista.",
      },
      {
        target: { field: "Nome do calendário" },
        wait: true,
        text: "Confira o nome do calendário (vem da cidade escolhida).",
      },
      {
        target: { button: "Buscar feriados da cidade" },
        wait: true,
        text: 'Clique em "Buscar feriados da cidade": nacionais, estaduais e municipais.',
      },
      {
        target: { button: "Aprovar marcados" },
        wait: true,
        text: 'Desmarque o que não vale e clique em "Aprovar marcados". Facultativos vêm desmarcados.',
      },
      {
        target: { button: "Salvar" },
        wait: true,
        text: 'Clique em "Salvar". Se mudou feriado que já passou, o sistema oferece recalcular.',
      },
    ],
  },
  {
    id: "hora-aula-professor",
    title: "Hora-aula e aulas do professor",
    platform: "site",
    keywords: [
      "hora aula",
      "cadastrar hora aula",
      "aulas do professor",
      "professor",
      "lancar aulas",
      "vincular professor",
    ],
    steps: [
      {
        route: "/registrations/class-hours",
        target: { button: "Novo" },
        text: 'Clique em "Novo" para cadastrar uma hora-aula.',
      },
      {
        target: { field: "Início" },
        wait: true,
        text: "Informe início, fim e quanto a aula vale em minutos.",
      },
      {
        target: { field: "Aula dada" },
        wait: true,
        text: "Escolha os eventos de aula dada, não dada e falta.",
      },
      {
        target: { button: "Salvar" },
        wait: true,
        text: 'Clique em "Salvar". Depois de salvar aparece a seção "Professores".',
      },
      {
        target: { title: "Professores" },
        wait: true,
        text: 'Em "Vincular professor", escolha o professor, o período e os dias da semana.',
      },
      { target: { button: "Vincular" }, wait: true, text: 'Clique em "Vincular".' },
      {
        route: "/persons",
        target: PERSON_ROW,
        text: 'Também dá pelo cadastro: abra a pessoa, coloque o tipo "Professor" e use a seção "Aulas do professor".',
      },
    ],
  },
  {
    id: "lancar-ferias-afastamento",
    title: "Lançar férias ou afastamento no cadastro",
    platform: "site",
    keywords: [
      "lancar ferias",
      "cadastrar ferias",
      "cadastro de ferias",
      "ferias",
      "afastamento",
      "licenca",
      "licenca maternidade",
      "inss",
      "atestado longo",
      "desligar colaborador",
      "desligamento",
      "demitir",
    ],
    steps: [
      {
        route: "/persons",
        target: { field: "Buscar" },
        text: "Busque a pessoa pelo nome, crachá ou CPF.",
      },
      { target: PERSON_ROW, text: "Clique na pessoa para abrir o cadastro." },
      {
        target: { title: "Férias, afastamentos" },
        wait: true,
        text: 'Na seção "Férias, afastamentos e desligamento", escolha o tipo (Férias, afastamento ou Desligado) e informe o início e o fim (retorno previsto).',
      },
      {
        target: { button: "Lançar" },
        wait: true,
        text: 'Clique em "Lançar". Para vários colaboradores de uma vez, use Rotinas › Manutenção geral.',
      },
    ],
  },

  /* ===================================================== PONTO E ROTINAS ===================================================== */
  {
    id: "registrar-ponto-navegador",
    title: "Registrar ponto pelo navegador",
    platform: "site",
    keywords: [
      "registrar ponto",
      "bater ponto",
      "bater ponto no site",
      "ponto pelo navegador",
      "marcar ponto",
      "ponto pela camera",
    ],
    steps: [
      {
        route: "/clock-in",
        target: { menu: "Registrar ponto" },
        text: 'Use "Registrar ponto", no menu Início, para abrir esta tela.',
      },
      {
        target: { button: "Ativar" },
        text: 'Clique em "Ativar" e permita o uso da câmera no navegador.',
      },
      {
        target: { title: "Câmera" },
        text: "Olhe para a câmera, de frente e com boa luz. O sistema confere se é uma pessoa de verdade.",
      },
      {
        target: { sel: ".pt-resultado" },
        text: "Aqui aparecem o nome e a foto de quem foi reconhecido.",
      },
      {
        target: { button: "Confirmar" },
        wait: true,
        text: 'Confira a pessoa e clique em "Confirmar" para gravar o ponto.',
      },
      {
        text: "Depois do primeiro ponto, o resumo dos últimos dias mostra as batidas registradas.",
      },
    ],
  },
  {
    id: "tratamento-ponto",
    title: "Tratamento de ponto",
    platform: "site",
    keywords: [
      "tratamento de ponto",
      "tratar ponto",
      "incluir marcacao",
      "incluir batida",
      "esqueceu de bater",
      "desconsiderar batida",
      "abonar dia",
      "corrigir ponto",
      "atestado",
      "lancar atestado",
      "abonar atestado",
      "lancar abono",
      "abonar falta",
    ],
    steps: [
      {
        route: "/timesheet",
        target: { button: "Buscar outros" },
        text: 'Clique em "Buscar outros" para escolher o colaborador.',
      },
      {
        target: { sel: ".tr-busca" },
        wait: true,
        text: "Digite parte do nome ou o crachá e tecle Enter.",
      },
      { target: { field: "De" }, text: 'Ajuste o período em "De" e "Até" e clique em "Carregar".' },
      {
        target: { sel: ".tr-vazio" },
        wait: true,
        text: 'Para incluir batida, clique num "-" vazio do dia, digite as horas (ex.: 08:00 12:00) e tecle Enter.',
      },
      {
        target: { field: "Justificativa" },
        wait: true,
        text: 'Escolha a justificativa (obrigatória) e confirme. O "+" cria uma justificativa nova.',
      },
      {
        target: { sel: ".tr-marca.O" },
        wait: true,
        text: 'Para tirar uma batida do relógio do cálculo, clique nela e escolha "Desconsiderar (tirar do cálculo)".',
      },
      {
        target: { button: "Abono" },
        wait: true,
        text: 'Para abonar, marque o dia na caixinha à esquerda e clique em "Abono".',
      },
      {
        target: { field: "Evento a abonar" },
        wait: true,
        text: "Escolha o evento a abonar, onde lançar o abono e a justificativa, e confirme.",
      },
    ],
  },
  {
    id: "tratamento-coletivo",
    title: "Tratamento coletivo",
    platform: "site",
    keywords: [
      "tratamento coletivo",
      "tratar varios",
      "inconsistencias",
      "abonar em lote",
      "tratar em lote",
      "faltas de varios",
    ],
    steps: [
      {
        route: "/timesheet/collective",
        target: { field: "Empresa" },
        text: "Escolha a empresa, departamento e cargo (ou deixe todos).",
      },
      {
        target: { field: "De" },
        text: 'Confira o período. "Período da empresa" volta para o período aberto. Logo abaixo, marque os tipos de inconsistência que quer ver.',
      },
      { target: { button: "Buscar inconsistências" }, text: 'Clique em "Buscar inconsistências".' },
      {
        target: { sel: '.tabela thead input[type="checkbox"]' },
        wait: true,
        text: "Marque as linhas que vai tratar (ou todas as visíveis).",
      },
      {
        target: { button: "Sugestão de inclusão" },
        wait: true,
        text: "Escolha a ação: sugestão de inclusão, abonar, trocar atividade do dia ou lançar evento.",
      },
    ],
  },
  {
    id: "programacao-abonos",
    title: "Programação de abonos",
    platform: "site",
    keywords: [
      "programacao de abonos",
      "programar abono",
      "abono programado",
      "ponte de feriado",
      "acordo sindical",
      "abono por data",
      "abono para varios",
    ],
    steps: [
      {
        route: "/routines/allowance-schedules",
        target: { button: "Nova programação" },
        text: 'Clique em "Nova programação" (ou clique numa da lista para editar).',
      },
      {
        target: { field: "Descrição" },
        wait: true,
        text: 'Dê uma descrição, por exemplo "ACORDO SINDICAL".',
      },
      {
        target: { field: "Evento a abonar" },
        wait: true,
        text: "Escolha o evento a abonar (ex.: falta) e o evento de abono de destino.",
      },
      {
        target: { field: "Quanto abonar" },
        wait: true,
        text: "Escolha se abona todo o evento do dia ou só algumas horas.",
      },
      {
        target: { title: "Datas" },
        wait: true,
        text: "Informe as datas (uma a uma ou um intervalo) e adicione.",
      },
      {
        target: { title: "Colaboradores" },
        wait: true,
        text: "Marque os colaboradores (filtre por nome ou crachá).",
      },
      {
        target: { button: "Salvar" },
        wait: true,
        text: 'Clique em "Salvar". Se houver datas passadas, o sistema oferece recalcular.',
      },
    ],
  },
  {
    id: "recalculo",
    title: "Recálculo",
    platform: "site",
    keywords: [
      "recalculo",
      "recalcular",
      "recalcular periodo",
      "calcular de novo",
      "refazer calculo",
    ],
    steps: [
      {
        route: "/routines/recalculation",
        target: { field: "Empresa" },
        text: "Escolha a empresa (ou todas).",
      },
      {
        target: { field: "De" },
        text: 'Informe o período em "De" e "Até". Dia futuro nunca é calculado.',
      },
      {
        target: { field: "Quem" },
        text: 'Escolha todos os colaboradores ativos ou "Escolher colaboradores…".',
      },
      { target: { button: "Recalcular" }, text: 'Clique em "Recalcular" e confirme.' },
      {
        target: { sel: ".fp-prog" },
        wait: true,
        text: "Acompanhe o progresso aqui. Período fechado: reabra no Fechamento e feche de novo.",
      },
    ],
  },
  {
    id: "fechamento-periodo",
    title: "Fechamento de período",
    platform: "site",
    keywords: [
      "fechamento de periodo",
      "fechar periodo",
      "fechar mes",
      "reabrir periodo",
      "abrir periodo anterior",
      "fechamento",
    ],
    steps: [
      {
        route: "/closure",
        target: { sel: ".fp-card" },
        text: "Cada empresa tem um cartão com o período de apuração aberto.",
      },
      { target: { sel: ".fp-periodo" }, text: "Confira o período atual e o próximo." },
      {
        target: { button: "Fechar período" },
        text: 'Clique em "Fechar período" e confirme. O andamento aparece no cartão.',
      },
      {
        target: { button: "Abrir período anterior" },
        text: 'Precisa tratar o mês anterior? Use "Abrir período anterior" e feche de novo depois.',
      },
      {
        target: { button: "Histórico de fechamentos" },
        text: 'Em "Histórico de fechamentos" ficam os fechamentos já feitos.',
      },
    ],
  },
  {
    id: "importar-afd-relogio",
    title: "Importar AFD do relógio",
    platform: "site",
    keywords: [
      "importar afd",
      "afd do relogio",
      "importar marcacoes",
      "arquivo do relogio",
      "importar batidas",
      "rep",
    ],
    steps: [
      {
        route: "/routines/import-afd",
        target: { field: "Arquivo AFD" },
        text: "Escolha o arquivo AFD (.txt) tirado do relógio.",
      },
      {
        target: { field: "Importar a partir de" },
        text: 'Se quiser, informe a data a partir da qual importar. Deixe marcado "Recalcular os dias importados".',
      },
      { target: { button: "Conferir arquivo" }, text: 'Clique em "Conferir arquivo".' },
      {
        target: { sel: ".cartao .tabela" },
        wait: true,
        text: "Confira o resumo: novas, já importadas e sem colaborador com esse PIS/CPF.",
      },
      {
        target: { button: "Importar" },
        wait: true,
        text: 'Clique em "Importar" para gravar as marcações novas.',
      },
    ],
  },
  {
    id: "exportar-folha",
    title: "Exportar para a folha",
    platform: "site",
    keywords: [
      "exportar folha",
      "arquivo da folha",
      "integracao folha",
      "exportar para a folha",
      "gerar arquivo folha de pagamento",
    ],
    steps: [
      {
        route: "/routines/payroll",
        target: { field: "Empresa" },
        text: "Escolha a empresa e uma data dentro do período.",
      },
      {
        target: { field: "Arquivo" },
        text: "Escolha o arquivo (CSV ou TXT) e como mostrar as horas.",
      },
      {
        target: { field: "Identificar o colaborador" },
        text: "Escolha identificar o colaborador pelo número da Folha ou pelo crachá.",
      },
      { target: { button: "Prévia" }, text: 'Clique em "Prévia" para conferir os valores.' },
      {
        target: { button: "Gerar arquivo" },
        text: 'Clique em "Gerar arquivo". Feche o período antes para os valores não mudarem.',
      },
    ],
  },

  /* ===================================================== RELATÓRIOS ===================================================== */
  {
    id: "espelho-de-ponto",
    title: "Espelho de ponto (PDF)",
    platform: "site",
    keywords: [
      "espelho de ponto",
      "gerar espelho",
      "imprimir espelho",
      "espelho em pdf",
      "cartao ponto",
      "folha de ponto",
    ],
    steps: [
      {
        route: "/reports/time-card",
        target: { field: "Empresa" },
        text: "Filtre por empresa, departamento ou cargo.",
      },
      {
        target: { field: "Colaboradores" },
        text: "Escolha os colaboradores (ou deixe todos os filtrados).",
      },
      {
        target: { button: "Período da empresa" },
        text: 'Use "Período da empresa" ou informe as datas De e Até.',
      },
      { target: { button: "Gerar" }, text: 'Clique em "Gerar".' },
      {
        target: { button: "Imprimir / PDF" },
        wait: true,
        text: 'Clique em "Imprimir / PDF" e escolha "Salvar como PDF" na impressão.',
      },
    ],
  },
  {
    id: "banco-de-horas",
    title: "Banco de horas",
    platform: "site",
    keywords: [
      "banco de horas",
      "saldo de horas",
      "relatorio banco de horas",
      "quitar banco de horas",
      "pagar banco de horas",
      "saldo do banco",
    ],
    steps: [
      {
        route: "/reports/hour-bank",
        target: { field: "Empresa" },
        text: "Filtre por empresa, departamento, cargo ou colaboradores.",
      },
      {
        target: { button: "Período da empresa" },
        text: 'Use "Período da empresa" ou informe as datas.',
      },
      {
        target: { button: "Gerar" },
        text: 'Clique em "Gerar": saldo anterior, créditos, débitos e saldo atual.',
      },
      {
        target: { button: "Excel (CSV)" },
        wait: true,
        text: 'Baixe em Excel (CSV) ou use "Imprimir / PDF".',
      },
      {
        route: "/closure",
        target: { button: "Banco de horas" },
        text: 'Para pagar ou descontar e zerar o saldo, use "Banco de horas" no cartão da empresa.',
      },
    ],
  },
  {
    id: "relatorio-ocorrencias",
    title: "Relatório de ocorrências",
    platform: "site",
    keywords: [
      "relatorio de ocorrencias",
      "ocorrencias",
      "faltas e atrasos",
      "relatorio de faltas",
      "relatorio de atrasos",
      "horas extras do periodo",
      "falta de marcacao",
    ],
    steps: [
      {
        route: "/reports/occurrences",
        target: { field: "Empresa" },
        text: "Filtre por empresa, departamento, cargo ou colaboradores.",
      },
      { target: { field: "De" }, text: 'Informe o período (ou use "Período da empresa").' },
      {
        target: { sel: ".rel-filtros > .rel-opcoes" },
        text: "Marque as ocorrências: faltas, F.M., atrasos, horas extras... e os minutos mínimos.",
      },
      { target: { button: "Gerar" }, text: 'Clique em "Gerar".' },
      {
        target: { button: "Excel (CSV)" },
        wait: true,
        text: 'Baixe em Excel (CSV) ou use "Imprimir / PDF".',
      },
    ],
  },
  {
    id: "locais-registro-cerca",
    title: "Locais de registro e cerca virtual",
    platform: "site",
    keywords: [
      "locais de registro",
      "cerca virtual",
      "mapa das batidas",
      "gps",
      "fora da cerca",
      "local do ponto",
      "geolocalizacao",
    ],
    steps: [
      {
        route: "/reports/locations",
        target: { field: "Colaborador" },
        text: "Filtre por colaborador, empresa, departamento e período.",
      },
      {
        target: { sel: "label.fp-ck" },
        text: 'Marque "Só fora da cerca" para ver só as batidas fora do local permitido.',
      },
      {
        target: { button: "Pesquisar" },
        text: 'Clique em "Pesquisar" e escolha o colaborador na lista.',
      },
      {
        target: { sel: ".loc-mapa" },
        text: "Os pontos aparecem no mapa (GPS das batidas pelo app e das assinaturas).",
      },
      {
        target: { button: "Exportar inconsistências" },
        text: '"Exportar inconsistências" baixa a planilha das batidas fora da cerca.',
      },
      {
        route: "/persons",
        target: PERSON_ROW,
        text: "Para definir a cerca, clique na pessoa para abrir o cadastro.",
      },
      {
        target: { title: "Cerca virtual" },
        wait: true,
        text: 'Desça até a seção "Cerca virtual (local do ponto)".',
      },
      {
        target: { button: "Adicionar cerca" },
        wait: true,
        text: 'Toque no mapa para marcar o centro, ajuste o raio em metros e clique em "Adicionar cerca".',
      },
    ],
  },

  /* ===================================================== FISCAIS ===================================================== */
  {
    id: "gerar-afd-fiscal",
    title: "Gerar AFD fiscal (Portaria 671)",
    platform: "site",
    keywords: [
      "gerar afd",
      "afd fiscal",
      "arquivo fonte de dados",
      "portaria 671",
      "afd para fiscalizacao",
      "rep-p",
    ],
    steps: [
      {
        route: "/fiscal/afd",
        target: { field: "Empresa" },
        text: "Escolha a empresa (estabelecimento).",
      },
      {
        target: { field: "Nº de registro do REP-P" },
        text: "Confira o nº de registro do REP-P no INPI, o CPF do responsável e o local.",
      },
      {
        target: { button: "Salvar configuração" },
        text: 'Se mudou algo, clique em "Salvar configuração".',
      },
      {
        target: { button: "Gerar e baixar" },
        text: 'Clique em "Gerar e baixar". O arquivo sai com a assinatura digital (.p7s).',
      },
    ],
  },
  {
    id: "gerar-aej",
    title: "Gerar AEJ",
    platform: "site",
    keywords: ["gerar aej", "aej", "arquivo eletronico de jornada", "arquivo de jornada"],
    steps: [
      { route: "/fiscal/aej", target: { field: "Empresa" }, text: "Escolha a empresa." },
      {
        target: { field: "Colaboradores" },
        text: "Se quiser, escolha só alguns colaboradores (opcional).",
      },
      { target: { field: "De" }, text: 'Informe o período (ou use "Período da empresa").' },
      {
        target: { button: "Gerar e baixar" },
        text: 'Clique em "Gerar e baixar" e confira no Validador do MTE.',
      },
    ],
  },

  /* ===================================================== DOCUMENTOS ===================================================== */
  {
    id: "documentos-assinatura",
    title: "Publicar documento para assinatura",
    platform: "site",
    keywords: [
      "publicar documento",
      "documento para assinar",
      "assinatura de documento",
      "enviar documento",
      "assinatura digital",
      "aviso de ferias para assinar",
    ],
    steps: [
      {
        route: "/documents",
        target: { button: "Publicar documento" },
        text: 'Clique em "Publicar documento".',
      },
      {
        target: { field: "Título" },
        wait: true,
        text: "Digite o título (e uma descrição, se quiser).",
      },
      {
        target: { button: "Enviar arquivo" },
        wait: true,
        text: 'Escolha "Enviar arquivo" (PDF, Word, imagem) ou "Escrever o documento".',
      },
      {
        target: { button: "Continuar" },
        wait: true,
        text: 'Clique em "Continuar", marque onde fica a assinatura e continue.',
      },
      {
        target: { field: "Buscar" },
        wait: true,
        text: "Filtre e marque os colaboradores que vão assinar.",
      },
      {
        target: { button: "Publicar para assinar" },
        wait: true,
        text: 'Clique em "Publicar para assinar". Eles assinam no app, com foto.',
      },
      {
        target: { menu: "Buscar e baixar" },
        text: 'Em "Buscar e baixar" você acompanha e baixa os assinados.',
      },
    ],
  },

  /* ===================================================== MATERIAIS E EPIs ===================================================== */
  {
    id: "entregar-epi",
    title: "Entregar EPI",
    platform: "site",
    keywords: [
      "entregar epi",
      "entrega de epi",
      "termo de epi",
      "dar epi",
      "entregar material",
      "entregar uniforme",
      "epi pelo rosto",
    ],
    steps: [
      {
        route: "/ppe/deliver",
        target: { sel: ".epi-busca input" },
        text: "Digite o nome ou o crachá da pessoa e escolha na lista.",
      },
      {
        target: { button: "Pelo rosto" },
        text: 'Ou clique em "Pelo rosto" para achar a pessoa pela câmera.',
      },
      {
        target: { button: "Tirar foto da pessoa" },
        wait: true,
        text: 'Enquadre o rosto e clique em "Tirar foto da pessoa". Se houver dúvida, escolha a pessoa na lista.',
      },
      {
        target: { sel: ".epi-itens" },
        wait: true,
        text: "Os itens do cargo já vêm marcados. Ajuste quantidades ou adicione outro item abaixo.",
      },
      {
        target: { field: "Motivo" },
        wait: true,
        text: "Escolha o motivo e de qual almoxarifado sai.",
      },
      {
        target: { button: "Entregar selecionados" },
        wait: true,
        text: 'Clique em "Entregar selecionados".',
      },
      {
        target: { sel: ".epi-conf" },
        wait: true,
        text: "Confirme por leitura facial (foto da pessoa e do item) ou com a senha.",
      },
      {
        target: { button: "Confirmar assinatura" },
        wait: true,
        text: 'A pessoa assina no quadro e você clica em "Confirmar assinatura". Depois é só abrir o termo.',
      },
    ],
  },
  {
    id: "requisicao-epi",
    title: "Montar requisição de EPI e entregar depois",
    platform: "site",
    keywords: [
      "requisicao de epi",
      "montar requisicao",
      "entregar depois",
      "requisicao pendente",
      "separar epi",
      "pedido de epi",
    ],
    steps: [
      {
        route: "/ppe/deliver",
        target: { sel: ".epi-busca input" },
        text: 'Busque a pessoa pelo nome ou crachá (ou "Pelo rosto").',
      },
      { target: { sel: ".epi-itens" }, wait: true, text: "Marque os itens e as quantidades." },
      { target: { field: "Motivo" }, wait: true, text: "Escolha o motivo e o almoxarifado." },
      {
        target: { button: "Só montar a requisição" },
        wait: true,
        text: 'Clique em "Só montar a requisição": ela fica aguardando a retirada.',
      },
      {
        target: { button: "Entregar agora" },
        wait: true,
        text: 'Quando a pessoa vier, clique em "Entregar agora" e faça a confirmação.',
      },
      {
        route: "/ppe/movements",
        target: { field: "Situação" },
        text: 'As pendentes também aparecem em Movimentos: filtre a situação pendente e use "Concluir".',
      },
    ],
  },
  {
    id: "devolver-epi",
    title: "Devolver EPI",
    platform: "site",
    keywords: [
      "devolver epi",
      "devolucao de epi",
      "receber epi",
      "devolucao de material",
      "epi devolvido",
    ],
    steps: [
      {
        route: "/ppe/deliver",
        target: { sel: ".epi-busca input" },
        text: 'Busque a pessoa pelo nome ou crachá (ou "Pelo rosto").',
      },
      { target: { button: "Devolver" }, wait: true, text: 'Clique em "Devolver".' },
      {
        target: { sel: ".epi-itens" },
        wait: true,
        text: "Marque os itens devolvidos, ajuste a quantidade e escolha o motivo de cada um.",
      },
      {
        target: { field: "Almoxarifado" },
        wait: true,
        text: "Escolha o almoxarifado que recebe.",
      },
      {
        target: { button: "Devolver selecionados" },
        wait: true,
        text: 'Clique em "Devolver selecionados" e confirme com foto ou senha.',
      },
    ],
  },
  {
    id: "cadastrar-material-ca",
    title: "Cadastrar material e CA",
    platform: "site",
    keywords: [
      "cadastrar material",
      "cadastrar epi",
      "cadastrar ca",
      "novo material",
      "certificado de aprovacao",
      "foto do epi",
      "consultaca",
    ],
    steps: [
      {
        route: "/ppe/materials",
        target: { button: "Novo material" },
        text: 'Clique em "Novo material".',
      },
      {
        target: { field: "CA" },
        wait: true,
        text: "Se tiver CA, digite o número: validade e fabricante vêm da base oficial.",
      },
      {
        target: { sel: ".epi-ca-card" },
        wait: true,
        text: "Confira aqui a situação e a validade do CA.",
      },
      {
        target: { field: "Descrição" },
        wait: true,
        text: "Confira a descrição e o tipo (EPI, uniforme, ferramenta...).",
      },
      {
        target: { field: "Troca a cada" },
        wait: true,
        text: "Informe a troca em dias, o estoque mínimo e o valor unitário.",
      },
      { target: { button: "Salvar" }, wait: true, text: 'Clique em "Salvar".' },
      {
        target: { title: "Foto do item" },
        wait: true,
        text: "Depois de salvo, anexe a foto: arraste do ConsultaCA, envie um arquivo ou tire pela câmera.",
      },
    ],
  },
  {
    id: "perfis-epi-cargo",
    title: "Perfis de EPI por cargo",
    platform: "site",
    keywords: [
      "perfil de epi",
      "perfis por cargo",
      "epi por cargo",
      "epi por funcao",
      "itens do cargo",
      "kit de epi",
    ],
    steps: [
      {
        route: "/ppe/profiles",
        target: { button: "Novo perfil" },
        text: 'Clique em "Novo perfil" (ou clique num perfil da lista).',
      },
      {
        target: { field: "Nome do perfil" },
        wait: true,
        text: 'Dê um nome ao perfil, por exemplo "OPERACIONAL / PRODUÇÃO".',
      },
      {
        target: { sel: ".epi-add input" },
        wait: true,
        text: "Adicione os itens pelo nome, código ou CA.",
      },
      {
        target: { title: "Itens" },
        wait: true,
        text: "Ajuste a quantidade e a troca em dias de cada item.",
      },
      {
        target: { title: "Cargos que usam" },
        wait: true,
        text: "Marque os cargos que usam este perfil.",
      },
      {
        target: { button: "Salvar" },
        wait: true,
        text: 'Clique em "Salvar". Na entrega, os itens do cargo já aparecem marcados.',
      },
    ],
  },
  {
    id: "estoque-entrada-inventario",
    title: "Entrada de estoque e inventário",
    platform: "site",
    keywords: [
      "entrada de estoque",
      "dar entrada",
      "compra de epi",
      "inventario",
      "contagem de estoque",
      "ajustar estoque",
      "nota fiscal",
    ],
    steps: [
      {
        route: "/ppe/stock",
        target: { button: "Entrada" },
        text: 'Para receber material, clique em "Entrada".',
      },
      {
        target: { sel: ".epi-lanc" },
        wait: true,
        text: "Escolha o almoxarifado e digite a quantidade e o valor de cada item recebido.",
      },
      {
        target: { field: "Observação" },
        wait: true,
        text: 'Anote a nota fiscal ou o fornecedor e clique em "Dar entrada".',
      },
      {
        target: { button: "Inventário" },
        wait: true,
        text: 'Para contar o estoque, clique em "Inventário".',
      },
      {
        target: { sel: ".epi-qtd" },
        wait: true,
        text: "Digite o que foi contado. A diferença aparece ao lado.",
      },
      {
        target: { button: "Concluir inventário" },
        wait: true,
        text: 'Clique em "Concluir inventário": o estoque é ajustado e sai o termo.',
      },
    ],
  },
  {
    id: "exportar-estoque",
    title: "Exportar estoque",
    platform: "site",
    keywords: [
      "exportar estoque",
      "relatorio de estoque",
      "estoque em excel",
      "estoque em pdf",
      "baixar estoque",
      "valor do estoque",
    ],
    steps: [
      {
        route: "/ppe/stock",
        target: { field: "Almoxarifado" },
        text: "Se quiser, escolha um almoxarifado.",
      },
      { target: { button: "Baixar" }, text: 'Clique em "Baixar".' },
      {
        target: { sel: ".epi-baixar-menu" },
        wait: true,
        text: "Escolha Excel (.xlsx) ou PDF com as fotos dos itens.",
      },
      {
        target: { title: "Exportar estoque" },
        wait: true,
        text: "Escolha: completo, este estoque ou selecionar estoques.",
      },
      {
        target: { button: "Exportar" },
        wait: true,
        text: 'Clique em "Exportar". Os valores saem somados por almoxarifado.',
      },
    ],
  },

  /* ===================================================== CONFIGURAÇÕES ===================================================== */
  {
    id: "criar-usuario-empresas",
    title: "Criar usuário e liberar empresas (master)",
    platform: "site",
    keywords: [
      "criar usuario",
      "novo usuario",
      "liberar empresas",
      "acesso do usuario",
      "permissao de empresa",
      "usuario master",
      "nova senha",
    ],
    steps: [
      {
        route: "/users",
        target: { button: "Novo usuário" },
        text: 'Clique em "Novo usuário". Você cria usuários da sua base (restrito: só das suas empresas); administrador só outro administrador cria.',
      },
      {
        target: { field: "Login" },
        wait: true,
        text: 'Digite o login do novo usuário. Se aparecer "Base", escolha a base (cliente).',
      },
      {
        target: { field: "Senha provisória" },
        wait: true,
        text: "Digite uma senha ou deixe em branco para gerar. No primeiro acesso ele cria a dele.",
      },
      {
        target: { sel: ".modal fieldset" },
        wait: true,
        text: "Marque as empresas liberadas. Nenhuma marcada = todas as empresas da base.",
      },
      {
        target: { button: "Salvar" },
        wait: true,
        text: 'Clique em "Salvar" e copie a senha mostrada.',
      },
      {
        target: { button: "Nova senha" },
        text: 'Na lista, "Editar" muda base e empresas; "Nova senha" define outra senha.',
      },
    ],
  },
  {
    id: "qr-dispositivo-reativar",
    title: "Gerar QR de aparelho e reativar usuário ou aparelho",
    platform: "site",
    keywords: [
      "gerar qr",
      "qr do aparelho",
      "qr code",
      "dispositivo",
      "novo aparelho",
      "reativar aparelho",
      "reativar usuario",
      "revogar aparelho",
      "tablet",
    ],
    steps: [
      {
        route: "/devices",
        target: { button: "Novo aparelho" },
        text: 'Clique em "Novo aparelho".',
      },
      {
        target: { field: "Nome" },
        wait: true,
        text: 'Dê um nome ao aparelho, por exemplo "Tablet Portaria".',
      },
      {
        target: { field: "Local" },
        wait: true,
        text: "Informe o local e marque as empresas cujos rostos ele recebe (nenhuma = todas).",
      },
      {
        target: { button: "Cadastrar e mostrar o QR" },
        wait: true,
        text: 'Clique em "Cadastrar e mostrar o QR".',
      },
      {
        target: { sel: ".modal img" },
        wait: true,
        text: "Leia este QR no app, na primeira vez que ele abrir.",
      },
      {
        target: { sel: ".tabela" },
        text: 'Na lista: "Ver QR" mostra o código de novo, "Desativar" revoga e "Reativar" faz o QR antigo voltar a valer.',
      },
      {
        route: "/users",
        target: { sel: ".tabela" },
        text: 'Usuário desativado também tem o botão "Reativar": ele volta com a senha que tinha.',
      },
    ],
  },
  {
    id: "log-alteracoes",
    title: "Consultar o log de alterações",
    platform: "site",
    keywords: [
      "log de alteracoes",
      "auditoria",
      "quem alterou",
      "historico de alteracoes",
      "quem mudou",
      "log",
    ],
    steps: [
      {
        route: "/log/changes",
        target: { field: "De" },
        text: 'Informe o período em "De" e "Até".',
      },
      {
        target: { field: "Colaborador" },
        text: "Para ver um colaborador, digite o nome ou crachá e escolha na lista.",
      },
      { target: { field: "Módulo" }, text: "Filtre por módulo, usuário, ação ou texto." },
      {
        target: { button: "Filtrar" },
        text: 'Clique em "Filtrar". A tabela mostra quem, quando, de onde e o que mudou.',
      },
      { target: { button: "Exportar (CSV)" }, text: 'Use "Exportar (CSV)" para baixar a lista.' },
    ],
  },

  /* ===================================================== APP (celular): só texto ===================================================== */
  {
    id: "bater-ponto-app",
    title: "Bater ponto no app",
    platform: "app",
    keywords: [
      "bater ponto no app",
      "ponto no celular",
      "registrar ponto no app",
      "marcacao de ponto app",
      "ponto pelo celular",
    ],
    steps: [
      { text: 'No menu do app, toque em "Marcação de Ponto".' },
      { text: "Olhe para a câmera, de frente e com boa luz, até aparecer o seu nome." },
      { text: 'Toque em "Registrar Ponto". Com duplo vínculo, escolha a empresa.' },
      { text: 'Aguarde a contagem ou toque em "Registrar agora". "Cancelar" desiste.' },
      {
        text: 'Aparece "Ponto registrado" com a hora. Sem internet, o ponto fica guardado e é enviado quando a rede voltar.',
      },
    ],
  },
  {
    id: "comprovante-app",
    title: "Ver comprovante e PDF no app",
    platform: "app",
    keywords: [
      "comprovante no app",
      "comprovante de ponto",
      "pdf do comprovante",
      "espelho no app",
      "ver minhas batidas",
      "nsr",
    ],
    steps: [
      { text: 'No menu do app, toque em "Comprovantes".' },
      { text: "Confirme o seu rosto na câmera." },
      { text: "Cada batida mostra a hora, o NSR e os dados do comprovante." },
      { text: 'Toque em "Comprovante completo (PDF)" e depois em "Salvar / compartilhar".' },
      {
        text: 'Para o espelho do período, toque em "Espelho" no menu e em "Ver / baixar em PDF".',
      },
    ],
  },
  {
    id: "cadastrar-face-app",
    title: "Cadastrar face no app (RH)",
    platform: "app",
    keywords: [
      "cadastrar face no app",
      "foto no app",
      "cadastro de faces",
      "editar fotos",
      "face pelo celular",
      "rh cadastrar rosto",
    ],
    steps: [
      {
        text: 'No menu inicial, toque em "Mais opções" e em "Editar fotos (RH)". Também dá pelo menu da tela de ponto: "Cadastro de faces (RH)".',
      },
      { text: "Entre com o usuário e a senha do painel web." },
      { text: 'Busque por nome, crachá ou CPF. O filtro "Sem foto" mostra quem falta.' },
      {
        text: 'Toque na pessoa e em "Cadastrar foto (câmera da frente)" ou "Usar câmera de trás".',
      },
      { text: "Centralize o rosto no círculo e toque no botão de foto." },
      {
        text: 'Confira e toque em "Salvar foto" (ou "Tirar outra"). Sem internet, a foto vai para a fila.',
      },
    ],
  },
  {
    id: "entregar-epi-app",
    title: "Entregar EPI no app",
    platform: "app",
    keywords: [
      "entregar epi no app",
      "epi pelo celular",
      "almoxarifado no app",
      "buscar pelo rosto",
      "entrega de epi app",
    ],
    steps: [
      { text: 'No menu, toque em "Materiais e EPIs" (ou arraste para o lado).' },
      {
        text: 'Em Almoxarifado, toque em "Entregar". Entre com o login do portal ou o rosto do gestor.',
      },
      {
        text: 'Digite o nome ou crachá, ou toque em "Buscar pelo rosto" e aponte a câmera para a pessoa.',
      },
      {
        text: 'Os itens da função já vêm marcados. Ajuste com + e −; outros itens ficam em "Outros itens".',
      },
      {
        text: 'Toque em "Entregar agora" (ou "Só salvar a requisição" para entregar depois, em "Pendentes").',
      },
      {
        text: 'Confirme com a foto da pessoa e do item. No fim, toque em "Ver e compartilhar o termo".',
      },
    ],
  },
  {
    id: "configurar-aparelho-qr",
    title: "Configurar aparelho novo pelo QR",
    platform: "app",
    keywords: [
      "configurar aparelho",
      "aparelho novo",
      "ler qr code",
      "conectar app",
      "instalar app",
      "modo quiosque",
      "token do dispositivo",
    ],
    steps: [
      {
        text: 'No painel web, abra Administração › Dispositivos (QR), clique em "Novo aparelho" e depois em "Cadastrar e mostrar o QR".',
      },
      {
        text: 'Abra o app no aparelho e escolha o uso: "Celular pessoal" ou "Quiosque" (usado por todos).',
      },
      { text: 'Toque em "Ler QR code" e aponte a câmera para o QR da tela do painel.' },
      {
        text: 'Sem câmera? Toque em "Digitar manualmente" e informe o endereço do servidor e o token (dvc_...), depois "Conectar".',
      },
      { text: "Conectado, o app baixa as faces e funciona até sem internet." },
    ],
  },
];
