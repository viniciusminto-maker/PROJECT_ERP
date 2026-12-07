# Contrato: Fechamento (ml-7, etapa 2)

Formato e regras gerais: [calendars.md](calendars.md) (sucesso = DTO direto; erros `{ status, message, code, errors|details }`;
400 validação, 404 não encontrado, 422 regra de negócio, mensagens PT-BR iguais às de antes).

Código: `controllers/ClosureController`, `services/closure/ClosureService` (sem segundo plano), `ClosureJobsService`
(operações que movem o período e os processamentos), `ClosureJobs` (lista de processamentos **em memória**, como antes),
`ClosureEmployeeProcessor` (um colaborador por transação, `REQUIRES_NEW`), `ClosurePublisher` (publicação para assinar,
implementada por `services/documents/ClosurePublicationAdapter` até o módulo de documentos ser migrado),
`dao/closure/ClosureDAO`, `dtos/closure/*`, `model/ClosureRules`, `enums/SettleMode`.

Papéis: `ROLE_CLOSURE_READ` (GET) e `ROLE_CLOSURE_WRITE` (POST), que todo usuário do painel tem (como hoje). Aparelho
(`Device`) não alcança nenhuma rota de fechamento (403 `DEVICE_ROUTE_FORBIDDEN`, como antes).

Escopo de empresa: `?companyId=` é conferido no filtro (403 `COMPANY_FORBIDDEN`); `companyId` do corpo é conferido no
service (`ScopeService.requireCompany`, mesma mensagem "Seu usuário não tem acesso a esta empresa.", 403). A lista de
empresas e o automático só trazem as empresas do usuário; um processamento de outra base ou de outra empresa responde 404.

Os processamentos rodam em segundo plano (thread virtual) com as credenciais de quem os iniciou
(`security/CredentialsContext`), então todas as consultas continuam na base dele. O log de operações (`hs_tb_01981`)
grava o login e o IP reais (`AuditDAO`).

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/closure/companies` | igual | `ROLE_CLOSURE_READ` |
| GET | `/api/closure/job/:id` | `/api/closure/job/{id}` | `ROLE_CLOSURE_READ` |
| POST | `/api/closure/close` | igual | `ROLE_CLOSURE_WRITE` |
| POST | `/api/closure/period` | igual | `ROLE_CLOSURE_WRITE` |
| POST | `/api/closure/reopen` | igual | `ROLE_CLOSURE_WRITE` |
| POST | `/api/closure/revert` | igual | `ROLE_CLOSURE_WRITE` |
| POST | `/api/closure/auto` | igual | `ROLE_CLOSURE_WRITE` |
| POST | `/api/closure/open` | igual | `ROLE_CLOSURE_WRITE` |
| GET | `/api/closure/history?empresa=` | `/api/closure/history?companyId=` | `ROLE_CLOSURE_READ` |
| GET | `/api/closure/hour-bank?empresa=&ini=&fim=` | `/api/closure/hourBank?companyId=&start=&end=` | `ROLE_CLOSURE_READ` |
| POST | `/api/closure/settle` | igual (sempre recusa: **422**, mesma mensagem) | `ROLE_CLOSURE_WRITE` |
| POST | `/api/closure/undo-settlement` | `/api/closure/undoSettlement` | `ROLE_CLOSURE_WRITE` |

`GET /api/closure/employees` não é deste módulo (fica com o ponto/batidas, `ClockingController`).

## Campos

### Tipos comuns

| Antes | Agora |
|---|---|
| período `{ ini, fim }` | `{ start, end }` (`aaaa-mm-dd`) |
| empresa `{ id, codigo, nome, ini, fim }` | `{ id, code, name, start, end }` |
| pulo/refaz `{ de, ate, dias }` | `{ from, to, days }` |
| processamento `{ id, tipo, empresa: "base\|id", total, feitos, erros, status, mensagem, inicio }` | `{ id, type, companyId, total, done, errors, status, message, startedAt }` |
| `tipo` `fechar` \| `auto` | `type` `close` \| `auto` |
| `status` `rodando` \| `ok` \| `erro` | `status` `running` \| `ok` \| `error` |
| `erros[]` `{ pk, nome, erro }` | `errors[]` `{ employeeId, name, error }` (texto do banco, sem o SQL) |
| `inicio` (ms) | `startedAt` (ms) |

### GET companies

| Antes `{ ok, motor, hoje, items }` | Agora `{ engineAvailable, today, items }` |
|---|---|
| `items[].id`, `codigo`, `nome`, `ini`, `fim` | `id`, `code`, `name`, `start`, `end` |
| `pessoas` | `activeEmployees` |
| `vencido` | `expired` |
| `proximo`, `anterior` | `next`, `previous` (períodos) |
| `natural` | `natural` |
| `reaberto` | `reopened` |
| `job` | `job` (último processamento da empresa ou `null`) |

### GET job/{id}

`{ ok, job }` → o processamento direto. Inexistente (ou de outra base/empresa): **404** "Processamento não encontrado (o
servidor pode ter reiniciado)." (antes 404 com `{ ok:false, error }`).

### POST close (corpo)

| Antes | Agora | Validação |
|---|---|---|
| `empresa` | `companyId` | obrigatório, inteiro positivo (400) |
| `periodoIni`, `periodoFim` | `periodStart`, `periodEnd` | têm de ser o período aberto da empresa (422 "O período da empresa mudou desde que a tela foi aberta...") |
| `ini`, `fim` | `start`, `end` | `aaaa-mm-dd` (400 se mal formada; antes era ignorada); vazio = o período aberto; início > fim e mais de 400 dias: 422 (mesmas mensagens) |
| `confirmarPulo` | `confirmSkip` | sem ele, pular dias do período aberto responde **409** `code: SKIP_NOT_CONFIRMED`, `details: { from, to, days }` (antes 409 `{ ok:false, pulo, error }`); mesma mensagem |
| `quitar` `positivo\|negativo\|ambos` | `settle` `positive\|negative\|both` | outro valor: 400 `INVALID_JSON`; ausente = transfere pelo parâmetro |
| `publicar.espelho` | `publish.timeCard` | |
| `publicar.anexos[]` `{ titulo, nome, html, base64 }` | `publish.attachments[]` `{ title, name, html, base64 }` | só os 10 primeiros são publicados (como antes) |

Resposta: `{ ok, job }` → o processamento direto (`status: running`). Empresa já com processamento: 422 "Já existe um
processamento em andamento para esta empresa. Aguarde terminar." (antes 400). A mensagem final do processamento é a mesma
de antes (fechados X de Y, novo período, publicação, quitação).

### POST period / reopen (corpo)

| Antes | Agora |
|---|---|
| `empresa` | `companyId` |
| `ini`, `fim` | `start`, `end` (obrigatórios: 422 "Informe a data inicial e a final do período." / "Escolha o período do histórico.") |
| `confirmarPulo` | `confirmSkip` (period; 409 `SKIP_NOT_CONFIRMED` como no close) |

Resposta (period, reopen, revert e open): `{ ok, periodo, mensagem }` → `{ period, message }`. Processamento rodando:
422 "Há um processamento em andamento para esta empresa. Aguarde terminar." (antes 400). Período fora do histórico: 422.

### POST revert / open (corpo)

`{ empresa }` → `{ companyId }`. revert no período aberto: 422 "A empresa já está no período aberto.".

### POST auto

`{ ok, executado, vencidas }` → `{ executed, expired }`; `expired[]` `{ id, nome, ini, fim }` → `{ id, code, name, start, end }`.
Continua no máximo a cada 4 h por base (memória do servidor).

### GET history

| Antes `{ ok, empresa, natural, reaberto, itens }` | Agora `{ company, natural, reopened, items }` |
|---|---|
| `itens[].ini`, `fim` | `start`, `end` |
| `pessoas` | `employees` |
| `gravado` (data/hora em UTC) | `savedAt` (data/hora local `aaaa-mm-ddThh:mm:ss`) |
| `fechadoEm` | `closedAt` (data/hora local) |
| `quitou` | `settled` |
| `origem` `sistema\|legado` | `source` `system\|legacy` |
| `bancoPessoas` | `bankEmployees` |
| `aberto` | `open` |

Empresa fora do acesso: **403** `COMPANY_FORBIDDEN` "Seu usuário não tem acesso a esta empresa." (antes 400 "Empresa fora do
seu acesso."). Empresa inexistente: **404** "Empresa não encontrada." (antes 400).

### GET hourBank

| Antes `{ ok, periodo, itens, eventos, sugestao, semParametro, totais }` | Agora `{ period, items, events, suggestion, withoutParameter, totals }` |
|---|---|
| `itens[].pk`, `nome`, `departamento`, `saldo`, `minutos` | `employeeId`, `name`, `department`, `balance`, `minutes` |
| `eventos[].id`, `codigo`, `descricao` | `id`, `code`, `description` |
| `sugestao.pagamento`, `desconto` | `suggestion.payment`, `discount` |
| `semParametro` | `withoutParameter` (nomes) |
| `totais.positivos`, `negativos` | `totals.positive`, `negative` |

### POST undoSettlement

| Antes | Agora |
|---|---|
| `empresa`, `fim`, `simular` | `companyId`, `end` (um dia do mês; vazio = mês do período anterior), `simulate` |
| simulação `{ ok, simulado, mes, n, pessoas }` | `{ simulated: true, month, postings, employees, removed: null, message: null }` |
| feito `{ ok, mes, removidos, mensagem }` | `{ simulated: false, month, postings: null, employees: null, removed, message }` |

## Banco

Sem mudança de tabela (sem migração nesta etapa). `hs_tb_01050`, `hs_tb_01981`, `hs_tb_01900`, `hs_tb_01323`, `hs_tb_01322`,
`hs_tb_01121`, `hs_tb_01171`, `hs_tb_01100` (Saturno). As rotinas `calculo_006`, `calculo_008` e a função
`dt_retorna_banco_horas_sintetico` são plpgsql com argumentos nomeados e não são geradas pelo jOOQ: são os únicos templates
jOOQ do módulo (`call ...({0}, ...)` com valores ligados), todos em `ClosureDAO`; o motor (`calculo_001`,
`apontamento_calculo`, `calculo_010`) fica em `CalculationRoutinesDAO`.

## O que muda para quem consome

- Painel: `web/src/components/closure/*` (`useClosure`, `useHistory`, `CompanyCard`, `CloseDialog`, `BatchDialog`,
  `UndoDialog`, `History`, `OverduePeriodNotice`, `PeriodParts`), `web/src/app/Layout.tsx` (automático no login) e
  `web/src/components/routines/*` (lista de empresas) passam aos campos novos na etapa 3.
- `tools/teste`: nenhum caso chama as rotas de fechamento diretamente; `casos/14-matriz-rotas.js` lê as rotas do jar.
