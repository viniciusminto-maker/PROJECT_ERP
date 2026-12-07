# Contrato: Tratamento de ponto (timesheet) e tratamento coletivo

Módulo no padrão novo (ADR-004), no formato de [calendars.md](calendars.md) — as **regras gerais do contrato novo**
(erros `{ status, message, code }`, 400/404/409/422, `companyId`, autenticação) estão lá e valem aqui.

Código: `controllers/TimesheetController`, `controllers/CollectiveTimesheetController`,
`services/timesheet/TimesheetService` (escritas), `TimesheetGridViewService` + `TimesheetImportService` (grade com a
importação antes), `TimesheetSuggestionService`, `CollectiveTimesheetService`, `GridService` (grade compartilhada),
`dao/timesheet/TimesheetDAO`, `CollectiveTimesheetDAO`, `GridDAO`, `dao/calculation/CalculationRoutinesDAO` (motor),
`dtos/timesheet/*`, `enums/PunchAction`, `TimesheetDayField`, `DayStatus`, `DayActivity`, `EventSource`.

Papéis: `ROLE_TIMESHEET_READ` (GET e o POST de leitura do coletivo) e `ROLE_TIMESHEET_WRITE` (POST de alteração), que
todo usuário do painel tem (como hoje). Aparelho (`Device`) não alcança nenhuma rota do tratamento (403
`DEVICE_ROUTE_FORBIDDEN`, como antes).

**Escopo por empresa (igual ao `escopo.js`):** `?companyId=` é conferido no filtro; o colaborador do corpo/consulta
(`employeeId`), o colaborador da batida em `/punches/{id}/...` e a empresa do corpo do coletivo (`companyId`) são
conferidos no service: fora das empresas do usuário = **403** `COMPANY_FORBIDDEN` com as mesmas mensagens
("Seu usuário não tem acesso a este colaborador (é de outra empresa)." / "... a esta empresa.").

Toda escrita roda numa transação (`@Transactional`), com as mesmas rotinas do banco e os mesmos argumentos
(`calculo_001/002/005/010/011/012`, `apontamento_calculo`). A auditoria de "restaurar batida" (hs_tb_01981) grava o
login e o IP reais da sessão.

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/timesheet/employees?q=&empresa=&desligados=1` | `/api/timesheet/employees?search=&companyId=&dismissed=true` | READ |
| GET | `/api/timesheet/grid?pk=&ini=&fim=&desconsideradas=1` | `/api/timesheet/grid?employeeId=&start=&end=&showDisregarded=true` | READ |
| POST | `/api/timesheet/punches` | igual | WRITE |
| POST | `/api/timesheet/punches/batch` | igual | WRITE |
| POST | `/api/timesheet/punches/:id/:acao(desconsiderar\|restaurar\|excluir)` | `/api/timesheet/punches/{id}/{action}` com `action` = `disregard` \| `restore` \| `delete` | WRITE |
| POST | `/api/timesheet/days/:campo(atividade\|horario\|parametro)` | `/api/timesheet/days/{field}` com `field` = `activity` \| `schedule` \| `parameter` | WRITE |
| POST | `/api/timesheet/allowance` | igual | WRITE |
| POST | `/api/timesheet/posting` | igual | WRITE |
| GET | `/api/timesheet/on-call?pk=&ini=&fim=` | `/api/timesheet/onCall?employeeId=&start=&end=` | READ |
| POST | `/api/timesheet/on-call` | `/api/timesheet/onCall` | WRITE |
| POST | `/api/timesheet/on-call/delete` | `/api/timesheet/onCall/delete` | WRITE |
| POST | `/api/timesheet/calculate` | igual | WRITE |
| POST | `/api/timesheet/restore` | igual | WRITE |
| GET | `/api/timesheet/suggestions?pk=&ini=&fim=&simular=0` | `/api/timesheet/suggestions?employeeId=&start=&end=&simulate=false` | READ |
| POST | `/api/timesheet/suggestions/approve` | igual | WRITE |
| GET | `/api/timesheet/options` | igual | READ |
| POST | `/api/timesheet/collective/pending` | igual | READ |

Datas: sempre `aaaa-mm-dd`. Uma data mal escrita na consulta (`?start=20/10/2026`) ou no corpo é **400**
(`INVALID_FIELDS` / `INVALID_JSON`); antes a data inválida numa lista era ignorada em silêncio.

## Respostas de escrita (todas as rotas POST de alteração)

| Antes | Agora |
|---|---|
| `{ ok, mensagem, recalculado?, aviso? }` | `{ message, recalculated, warning }` (`recalculated`/`warning` podem vir `null`) |
| `mensagem` | `message` (mesmos textos: "1 batida(s) incluída(s).", "Batida desconsiderada."...) |
| `recalculado` | `recalculated` |
| `aviso` | `warning` ("Dia futuro: nada a calcular.", motor em migração) |
| regra recusada: 400 | **422** `BUSINESS_RULE`, mesma mensagem |
| batida inexistente ("Batida não encontrada. Atualize a tela."): 400 | **404** `NOT_FOUND` |
| sobreaviso inexistente ("Sobreaviso não encontrado."): 400 | **404** |
| colaborador inexistente ao abrir o dia ("Colaborador não encontrado."): 400 | **404** |
| erro inesperado: 500 com `e.getMessage()` | 500 `INTERNAL_ERROR` ("Erro no servidor.") |

## Campos de entrada

| Rota | Antes | Agora |
|---|---|---|
| punches | `pk`, `data`, `horas[{hora, deslocamento}]`, `justificativa` | `employeeId`, `date`, `hours[{time, dayOffset}]`, `justificationId` |
| punches/batch | `pk`, `justificativa`, `dias[{data, horas[]}]` | `employeeId`, `justificationId`, `days[{date, hours[]}]` |
| punches/{id}/{action} | `justificativa` | `justificationId` (motivo gravado na original desconsiderada) |
| days/{field} | `pk`, `datas[]`, `valor` | `employeeId`, `dates[]`, `value` (atividade 1–11, código do horário, id do parâmetro) |
| allowance | `pk`, `datas[]`, `eventoOrigem`, `eventoDestino`, `justificativa`, `integral`, `horas` | `employeeId`, `dates[]`, `sourceEventId`, `targetEventId`, `justificationId`, `wholeDay`, `hours` ("HH:MM") |
| posting | `pk`, `datas[]`, `evento`, `horas` | `employeeId`, `dates[]`, `eventId`, `hours` ("HHH:MM") |
| onCall (POST) | `pk`, `datas[]`, `inicio`, `fim` | `employeeId`, `dates[]`, `start`, `end` ("HH:MM"; fim ≤ início termina no dia seguinte) |
| onCall/delete | `pk`, `ids[]` | `employeeId`, `ids[]` |
| calculate | `pk`, `ini`, `fim` | `employeeId`, `start`, `end` |
| restore | `pk`, `datas[]`, `opcoes{batidas, horario, atividade, virada, parametro, abonos}` | `employeeId`, `dates[]`, `options{punches, schedule, activity, rollover, parameter, allowances}` |
| suggestions/approve | `pk`, `justificativa`, `itens[{data, desconsiderar[], incluir[{hora, deslocamento}]}]` | `employeeId`, `justificationId`, `items[{date, disregard[] (ids), include[{time, dayOffset}]}]` |
| collective/pending | `ini`, `fim`, `empresa`, `departamento`, `cargo`, `minimoAtraso`, `tipos{fm, falta, atraso, saida}` | `start`, `end`, `companyId`, `departmentId`, `roleId`, `minimumLateMinutes`, `types{missingPunch, absence, late, earlyLeave}` (cada um ligado se não vier `false`) |

Limites e mensagens iguais: até 62 dias por lista ("Selecione no máximo 62 dias por vez."), período da grade até 62 dias
("Período muito grande (N dias). Use até 62 dias por vez."), coletivo até 62 dias entre início e fim ("Use um período de
até 62 dias."), hora `HH:MM`, deslocamento -1/0/1 (outro valor = 0).

## Campos de saída

### GET employees

| Antes `{ ok, items }` | Agora (array) |
|---|---|
| `pk`, `nome`, `cracha`, `empresa`, `desligado` | `id`, `name`, `badge`, `company`, `dismissed` |

### GET grid (GridDTO — também usada por relatórios, documentos do fechamento e a apuração do app)

| Antes | Agora |
|---|---|
| `{ ok, ... }` | o objeto direto |
| `periodo.{ini,fim}` | `period.{start,end}` |
| `motorDisponivel` | `engineAvailable` |
| `jaFechado` | `alreadyClosed` (banco de horas do mês do fim já fechado) |
| `colaborador.{pk,nome,cracha,folha,empresa,empresaId,desligado,periodoEmpresa{ini,fim},admissao}` | `employee.{id,name,badge,payrollCode,company,companyId,dismissed,companyPeriod{start,end},admissionDate}` |
| `colunas[]` | `columns[]` (títulos das colunas do parâmetro) |
| `totais[]` | `totals[]` ("HH:MM" por coluna, `null` quando zero) |
| `outrosTotais[{descricao,total}]` | `otherTotals[{description,total}]` |
| `atividades{código: nome}` | `activities{código: nome}` (nomes em PT-BR, iguais) |
| `dias[]` | `days[]` |
| `dias[].data`, `diaSemana`, `dsm` | `date`, `weekday` (texto igual: "Segunda-Feira"...), `weekdayIndex` (0 = domingo) |
| `dias[].status` | `status`: `not_calculated` (nao_calculado), `day_off` (folga), `holiday` (feriado), `vacation` (ferias), `leave` (afastamento), `dismissed` (desligado), `absence` (falta), `alert` (alerta), `ok` |
| `dias[].jornada`, `horario`, `atividade`, `atividadeNome` | `workday` ("08:00 - 17:00" ou "Sem jornada"), `schedule`, `activity`, `activityName` |
| `dias[].parametro`, `parametroId` | `parameter`, `parameterId` |
| `dias[].marcas[{id,hora,tipo,deslocamento,relogio,local{lat,lng,precisao},justificativa}]` | `punches[{id,time,type,dayOffset,clock,location{lat,lng,accuracy},justification}]` (`type`: O, I, F, D — códigos gravados) |
| `dias[].eventos[]` | `columnTotals[]` |
| `dias[].outros[{codigo,descricao,total}]` | `others[{code,description,total}]` |
| `dias[].eventosDia[{id,codigo,descricao,minutos,total,origem}]` | `dayEvents[{id,code,description,minutes,total,source}]`; `source`: `calculation` (calculo), `allowance` (abono), `posting` (lancamento) |
| `dias[].abono{total,motivo}` | `allowance{total,reason}` |
| colaborador inexistente: 400 | **404** "Colaborador não encontrado." |
| sem `pk`: 400 "Escolha um colaborador." | 422 mesma mensagem |

Diferença conhecida: os dias da grade são contados por `LocalDate` (antes repetia o `new Date()` do JS, que no início do
horário de verão podia pular o último dia; o Brasil não tem horário de verão desde 2019).

### GET onCall

| Antes `{ ok, itens }` | Agora (array) |
|---|---|
| `id`, `inicio`, `fim` ("aaaa-mm-ddTHH:MM") | `id`, `start`, `end` (mesmo formato) |

### GET suggestions

| Antes | Agora |
|---|---|
| `{ ok, periodo, sugestoes, costume, simulado }` | `{ period, suggestions, habit, simulated }` |
| `costume{saida,dias}` | `habit{mealExit,days}` (`null` com menos de 5 dias) |
| `sugestoes[].{data,diaSemana,jornada,existentes,incluir,desconsiderar,resultado}` | `suggestions[].{date,weekday,workday,existing,include,disregard,result}` |
| `incluir[{hora,deslocamento,motivo,j}]` | `include[{time,dayOffset,reason}]` (sem o `j` interno) |
| `desconsiderar[{id,hora,motivo}]` | `disregard[{id,time,reason}]` |
| `resultado{ok,texto}` | `result{ok,text}` (textos iguais) |

A simulação roda na transação do pedido, em savepoints, e a transação **sempre** volta atrás no fim (antes: conexão
própria com `BEGIN` ... `ROLLBACK`).

### GET options

| Antes | Agora |
|---|---|
| `horarios[{codigo,descricao}]` | `schedules[{id:null,code,description}]` |
| `parametros`, `eventos`, `justificativas`, `motivos` `[{id,codigo,descricao}]` | `parameters`, `events`, `justifications`, `punchReasons` `[{id,code,description}]` |
| `atividades` | `activities` |
| `motor{calculo,abono,lancamento}` | `engine{calculation,allowance,posting}` |

### POST collective/pending

| Antes `{ ok, itens }` | Agora (array, mesma ordem: nome, data, tipo) |
|---|---|
| `pk`, `data`, `tipo` (`fm`, `falta`, `atraso`, `saida`) | `employeeId`, `date`, `type` (`missing_punch`, `absence`, `late`, `early_leave`) |
| `detalhe`, `atividade`, `evento`, `minutos` | `detail` (texto igual), `activity`, `eventId`, `minutes` |
| `nome`, `cracha`, `departamento`, `empresa` (id) | `name`, `badge`, `department`, `companyId` |

## O que muda para quem consome

- Painel (etapa 3): `web/src/components/timesheet/*` (grade, inclusão, trocas em lote, abono, lançamento, sobreaviso,
  sugestões, coletivo) e o mapa de telas da Maya passam aos campos e rotas acima.
- Maya (dentro da API): a ferramenta da grade agora chama `/api/timesheet/grid?employeeId=&start=&end=`
  (`AiController.gridRoute`).
- Log de alterações (ApiLog): o colaborador envolvido também é lido de `employeeId` no corpo.
- `tools/teste`: as chamadas de `/api/timesheet/options` (caso 10) usam o contrato novo.
