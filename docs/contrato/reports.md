# Contrato: Relatórios (filtros, espelho de ponto, fechamento, ocorrências, totalizador, banco de horas)

Módulo migrado na ml-7 etapa 2 (ADR-004), no formato de [calendars.md](calendars.md) (as regras gerais de sucesso,
erro, validação, 401/403 e empresa valem iguais aqui). A exportação para a folha (`POST /api/routines/payroll`) está em
[routines.md](routines.md).

Código: `controllers/ReportsController`, `services/reports/ReportsService` (+ `ReportFormat`), `dao/reports/ReportsDAO`,
`dtos/reports/*`; a grade do espelho vem de `services/timesheet/GridService` (`dtos/timesheet/GridDTO`).

Papel: `ROLE_REPORTS_READ`, que todo usuário do painel tem. Aparelho: 403 `DEVICE_ROUTE_FORBIDDEN` (como antes).
Cada relatório roda numa transação que **sempre termina em rollback** (as funções do banco criam tabelas temporárias),
como antes. Escopo de empresa igual ao do middleware antigo: `companyId`/`employeeIds` do corpo fora do acesso = 403
`COMPANY_FORBIDDEN`; os colaboradores dos filtros só vêm das empresas do usuário.

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/reports/filters` | igual | `ROLE_REPORTS_READ` |
| POST | `/api/reports/time-card` | `/api/reports/timeCard` | `ROLE_REPORTS_READ` |
| POST | `/api/reports/closure` | igual | `ROLE_REPORTS_READ` |
| POST | `/api/reports/occurrences` | igual | `ROLE_REPORTS_READ` |
| POST | `/api/reports/totals` | igual | `ROLE_REPORTS_READ` |
| POST | `/api/reports/hour-bank` | `/api/reports/hourBank` | `ROLE_REPORTS_READ` |

## Corpo (todos os POST)

| Antes | Agora | Usado em |
|---|---|---|
| `ini`, `fim` | `start`, `end` | espelho (até 62 dias), ocorrências, totalizador, banco de horas (até 400 dias) |
| `referencia` | `referenceDate` | fechamento |
| `empresa`, `departamento`, `cargo` | `companyId`, `departmentId`, `jobTitleId` | todos |
| `pessoas[]` | `employeeIds[]` | todos |
| `desligados` | `includeDismissed` | todos |
| `somenteResumo` (padrão sim), `somenteFolha` | `summaryOnly`, `payrollOnly` | fechamento |
| `tipos.{fm,falta,horaExtra,atraso,semJornada,divergencia}` (padrão sim) | `types.{missingPunch,absence,overtime,lateness,noWorkday,scheduleDivergence}` | ocorrências |
| `tipos.{afastado,ferias,desligado,folga,descanso,feriado}` (padrão não) | `types.{onLeave,vacation,dismissed,dayOff,rest,holiday}` | ocorrências |
| `minimoHoraExtra`, `minimoAtraso` | `minimumOvertime`, `minimumLateness` | ocorrências |
| `eventos[]` | `eventIds[]` | totalizador |
| `mostrarZerados` | `showZeros` | totalizador |

Datas `aaaa-mm-dd` (mal formada: 400). Regras, agora **422** (antes 400), mesmos textos: "Informe a data inicial e a
final.", "A data inicial não pode ser maior que a final.", "Período muito grande. Use até N dias.", "Informe uma data
dentro do período de apuração que deseja ver.", "Escolha pelo menos um evento para totalizar.", "Nenhum colaborador
encontrado com esses filtros.", "Os filtros trouxeram N colaboradores. Filtre por empresa/departamento (máximo 300 por
vez).". Erro inesperado: 500 "Erro no servidor." (antes "Erro ao gerar o relatório: <exceção>").

## Respostas

### GET filters

| Antes | Agora |
|---|---|
| `{ ok, empresas, departamentos, cargos, pessoas }` | `{ companies, departments, jobTitles, employees }` |
| `empresas[].id`, `codigo`, `descricao`, `ini`, `fim` | `id`, `code`, `description`, `start`, `end` |
| `departamentos[]`/`cargos[]`: `id`, `codigo`, `descricao` | `id`, `code`, `description` |
| `pessoas[].pk`, `nome`, `cracha`, `empresa`, `departamento`, `cargo`, `desligado` | `id`, `name`, `badge`, `companyId`, `departmentId`, `jobTitleId`, `dismissed` |

### POST timeCard

| Antes | Agora |
|---|---|
| `{ ok, periodo, espelhos }` | `{ period: {start,end}, timeCards }` |
| `espelhos[].cabecalho.empresa`, `cnpj`, `tipoDoc`, `cei`, `endereco`, `horario`, `categoria` | `header.company`, `cnpj`, `documentType` (CNPJ\|CPF), `cei`, `address`, `schedule`, `category` |
| `cabecalho.nome`, `cracha`, `folha`, `admissao`, `departamento`, `cargo`, `pis`, `cpf`, `ctps` | `name`, `badge`, `payrollCode`, `admissionDate`, `department`, `jobTitle`, `pis`, `cpf`, `ctps` |
| `colunas`, `totais`, `outrosTotais`, `dias` | `columns`, `totals`, `otherTotals`, `days` (a grade: ver `timesheet.md`) |
| `resumo[].codigo`, `descricao`, `tipo`, `valor` | `summary[].code` (texto), `description`, `type`, `value` |
| `justificativas[].data`, `codigo`, `descricao` | `justifications[].date`, `code` (texto), `description` |
| `bh.anterior`, `credito`, `debito`, `saldo` (null se tudo zero) | `hourBank.previous`, `credit`, `debit`, `balance` (null se tudo zero) |

### POST closure (array; antes `{ ok, pessoas }`)

| Antes | Agora |
|---|---|
| `empresa`, `cnpj`, `periodo.ini/fim`, `departamento` | `company`, `cnpj`, `period.start/end`, `department` |
| `cracha`, `folha`, `nome`, `cargo`, `situacao` | `badge` (texto), `payrollCode`, `name`, `jobTitle`, `status` |
| `eventos[].codigo`, `descricao`, `valor`, `tipoValor` | `events[].code`, `description`, `value`, `valueType` |
| `eventos[].exibicao` (HH:MM ou "0,00"), `folha`, `resumo` | `display` (igual), `payroll` (booleano), `summary` (booleano) |

### POST occurrences

| Antes | Agora |
|---|---|
| `{ ok, periodo, ocorrencias }` | `{ period, occurrences }` |
| `data`, `semana`, `empresa`, `departamento`, `cargo` | `date` (como a função devolve), `weekday`, `company`, `department`, `jobTitle` |
| `pk`, `cracha`, `nome`, `tipo`, `horas` | `employeeId`, `badge` (texto), `name`, `type`, `hours` (HH:MM com sinal ou null) |

Ordem igual: nome e data (pt-BR).

### POST totals

| Antes | Agora |
|---|---|
| `{ ok, periodo, linhas, eventos }` | `{ period, rows, events }` |
| `linhas[].pk`, `empresa`, `departamento`, `cracha`, `nome`, `valores` (id do evento -> total) | `rows[].employeeId`, `company`, `department`, `badge`, `name`, `values` |
| `eventos[].id`, `codigo`, `descricao`, `monetario` | `events[].id`, `code`, `description`, `monetary` |

### POST hourBank

| Antes | Agora |
|---|---|
| `{ ok, periodo, linhas }` | `{ period, rows }` |
| `empresa`, `cracha`, `nome`, `departamento`, `cargo` | `company`, `badge`, `name`, `department`, `jobTitle` |
| `saldoAnterior`, `credito`, `debito`, `saldoAtual` (textos da função) | `previousBalance`, `credit`, `debit`, `currentBalance` |
| `pk` | `employeeId` |

## Banco (sem mudança nesta etapa)

Funções do Saturno `relatorio_espelho_ponto_retorna_*`, `relatorio_fechamento`, `relatorio_001`,
`relatorio_totalizador_valores`, `dt_retorna_banco_horas_sintetico`, chamadas por um template jOOQ mínimo
(`select * from fn(p_x => {0}, ...)`, nomes fixos no `ReportsDAO`, valores ligados) e lidas por nome de coluna em
registros tipados; tabelas `hs_tb_01050`, `01060`, `01100`, `01101`, `01160`, `01170`. Nenhuma migração nova.

## O que muda para quem consome

- Painel: `web/src/components/reports/*`, `web/src/utils/reports/*` (contratos e `REPORT_PATH`: `timeCard`,
  `hourBank`) e os outros usuários de `/api/reports/filters` (`dashboards/useDashboard.ts`, `useNr1.ts`,
  `fiscal/useFiscal.ts`, `routines/useCollective.ts`) passam aos campos novos na etapa 3.
- App e `tools/teste`: não usam estas rotas.
