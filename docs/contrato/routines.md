# Contrato: Rotinas (recálculo, AFD, limpeza, ponto diário, programação de abonos, exportação para a folha)

Módulo migrado na ml-7 etapa 2 (ADR-004), no formato de [calendars.md](calendars.md) (as regras gerais de sucesso,
erro, validação, 401/403 e empresa valem iguais aqui).

Código: `controllers/RoutinesController`; `services/routines/` (`RecalculationService`, `AfdImportService`,
`AfdReaderService`, `CleanupService`, `DailyPointService`, `AllowanceSchedulesService`, `RoutineJobsService`,
`RoutineStepsService`), `services/reports/PayrollExportService`; `dao/routines/` (`RoutinesDAO`, `CleanupDAO`,
`AllowanceSchedulesDAO`), `dao/reports/ReportsDAO`; `dtos/routines/*`, `dtos/reports/PayrollExportDTO`. Grade e motor:
`services/timesheet/GridService` e `dao/calculation/CalculationRoutinesDAO` (base comum do ponto).

Papéis: `ROLE_ROUTINES_READ` (GET e a exportação para a folha) e `ROLE_ROUTINES_WRITE` (recálculo, AFD, limpeza,
programação de abonos), que todo usuário do painel tem (como hoje). Aparelho não alcança nenhuma rota (403
`DEVICE_ROUTE_FORBIDDEN`, como antes). Limpeza: só o master (403 com a mesma mensagem de antes).

Escopo de empresa (o mesmo do middleware antigo): `?companyId=` conferido no filtro; `companyId` e `employeeIds` do corpo
conferidos no service (403 `COMPANY_FORBIDDEN`: "Seu usuário não tem acesso a esta empresa." / "... a este colaborador (é de
outra empresa)."); as listas de pessoas só trazem as empresas do usuário.

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/routines/job/:id` | `/api/routines/job/{id}` | `ROLE_ROUTINES_READ` |
| GET | `/api/routines/persons?empresa=&calendario=` | `/api/routines/persons?companyId=&calendarId=` | `ROLE_ROUTINES_READ` |
| POST | `/api/routines/recalculate` | igual | `ROLE_ROUTINES_WRITE` |
| POST | `/api/routines/afd/import` | igual | `ROLE_ROUTINES_WRITE` |
| POST | `/api/routines/cleanup` | igual | `ROLE_ROUTINES_WRITE` + master |
| GET | `/api/routines/daily?empresa=&dia=` | `/api/routines/daily?companyId=&day=` | `ROLE_ROUTINES_READ` |
| GET | `/api/routines/allowance-schedules` | `/api/routines/allowanceSchedules` | `ROLE_ROUTINES_READ` |
| GET | `/api/routines/allowance-schedules/:id` | `/api/routines/allowanceSchedules/{id}` | `ROLE_ROUTINES_READ` |
| POST | `/api/routines/allowance-schedules` | `/api/routines/allowanceSchedules` | `ROLE_ROUTINES_WRITE` |
| DELETE | `/api/routines/allowance-schedules/:id` | `/api/routines/allowanceSchedules/{id}` | `ROLE_ROUTINES_WRITE` |
| POST | `/api/routines/payroll` | igual | `ROLE_ROUTINES_READ` |

As rotas `/api/routines/maintenance/*` (manutenção de cadastro) são de outro módulo (`MaintenanceController`, [maintenance.md](maintenance.md)).
Total de rotas da API: igual (314).

## Rotinas em segundo plano (`job`)

Recálculo, importação de AFD e limpeza respondem logo com o `job` e seguem em segundo plano; o painel consulta
`GET /api/routines/job/{id}`. A lista fica **na memória da instância** (como antes): uma rotina por base de cada vez,
terminadas saem depois de 6 h, reinício perde a lista. A rotina roda com as credenciais de quem a iniciou.

| Antes (`{ ok, job }`) | Agora (o `job` direto) |
|---|---|
| `id` | `id` |
| `tipo` (`recalculo`\|`afd`\|`limpeza`) | `type` (`recalculation`\|`afd`\|`cleanup`) |
| `base` | — (não sai mais) |
| `total`, `feitos` | `total`, `done` |
| `erros[]` (`pk`, `nome`, `erro`) | `errors[]` (`employeeId`, `name`, `error`) |
| `status` (`rodando`\|`ok`\|`erro`) | `status` (`running`\|`ok`\|`error`) |
| `mensagem` | `message` (mesmos textos) |
| `inicio` | `startedAt` (epoch ms) |
| inexistente/de outra base: 404 `{ok:false,error}` | **404** `NOT_FOUND`, mesma mensagem |
| já existe rotina na base: 400 | **422** "Já existe uma rotina em andamento nesta base. Aguarde terminar." |

Erro de um colaborador ou da rotina inteira: a mensagem de regra aparece como antes; erro inesperado vira "Erro no
servidor." (o detalhe vai só para o log; antes ia o texto da exceção, às vezes com SQL).

## Campos

### GET persons (array; antes `{ ok, items }`)

| Antes | Agora |
|---|---|
| `pk`, `nome`, `cracha`, `empresa` | `id`, `name`, `badge`, `companyId` |
| `aberto` (início do período aberto da empresa, texto) | `openPeriodStart` (`aaaa-mm-dd`) |

### POST recalculate

| Antes (corpo) | Agora | Validação |
|---|---|---|
| `ini`, `fim` | `start`, `end` | `aaaa-mm-dd` (400 se mal formada); sem uma das duas: 422 "Informe a data inicial e a final."; início > fim: 422; mais de 400 dias: 422 "Período muito grande: use até 13 meses por vez."; o fim é cortado em hoje |
| `datas[]` | `dates[]` | vence o período; dia inválido é ignorado; dias seguidos viram faixas; dia futuro sai |
| `pessoas[]` | `employeeIds[]` | até 5000 (o resto é ignorado, como antes) |
| `empresa`, `calendario` | `companyId`, `calendarId` | inteiro positivo (400) |

| Antes (resposta) | Agora |
|---|---|
| `{ ok, job, faixas, pessoas, fechados }` | `{ job, bands, employees, closedEmployees }` |
| `faixas[].ini/fim` | `bands[].start/end` |

Mensagens 422 iguais: "O motor de cálculo não está instalado nesta base.", "Nenhum colaborador ativo para recalcular.",
"Nada a recalcular: só dias que já passaram...". A auditoria (`hs_tb_01981`, "RECALCULO ...") grava o login real.

### POST afd/import

| Antes (corpo) | Agora |
|---|---|
| `texto` | `text` |
| `nome` | `fileName` (até 120 letras no resumo) |
| `aPartir` | `fromDate` (`aaaa-mm-dd`; inválida = sem corte) |
| `simular` | `simulate` |
| `calcular` | `calculate` (padrão: sim, se o motor estiver instalado) |

| Antes (resposta) | Agora |
|---|---|
| `{ ok, simulado?, resumo, mensagem?, job? }` | `{ simulated, summary, message, job }` |
| `resumo.arquivo`, `leiaute`, `serie`, `cnpj`, `razao` | `summary.fileName`, `layout` ("Portaria 671"\|"Portaria 1510"), `serial`, `cnpj`, `companyName` |
| `lidas`, `ignoradas`, `futuras`, `antesDoCorte` | `read`, `ignored`, `future`, `beforeCutoff` |
| `jaImportadas`, `novas`, `semColaborador` | `alreadyImported`, `newPunches`, `withoutEmployee` |
| `de`, `ate` | `from`, `to` |

Erros do arquivo: **422** (antes 400) com os mesmos textos ("Arquivo vazio.", "Não é um AFD: falta o cabeçalho (registro
tipo 1).", "Não achei o número do REP (17 dígitos) no cabeçalho do AFD."). Uma data de batida que não existe no
calendário (ex.: 30/02) agora conta como ignorada.

O relógio físico do arquivo é registrado em `reps_api` pelo módulo fiscal (`ArpRecordService.registerClock`, como
antes o `ArpService.registerClock`).

### POST cleanup (só master)

| Antes (corpo) | Agora |
|---|---|
| `modo` (`dias`\|`admissao`) | `mode` (`days`\|`admission`; outro valor: 400) |
| `de`, `ate` | `from`, `until` |
| `empresa`, `pessoas[]` | `companyId`, `employeeIds[]` |
| `simular`, `confirmacao` | `simulate`, `confirmation` ("LIMPAR") |

| Antes (resposta) | Agora |
|---|---|
| `{ ok, simulado, total, itens[] }` | `{ simulated: true, total, items[] }` |
| `itens[].item`, `rotulo`, `linhas` | `items[].item` (mesmas chaves: `brutas`, `marcacoes`...), `label`, `rows` |
| `{ ok, mensagem }` (nada a apagar) | `{ message }` |
| `{ ok, job, total }` | `{ job, total }` |
| não master: 403 `{ok:false,error}` | **403** `FORBIDDEN`, mesma mensagem |

422 iguais: "Informe até que dia apagar.", "Escolha uma empresa do seu acesso.", "Digite LIMPAR para confirmar.",
"Nada foi apagado: ..." (na mensagem do job).

### GET daily

| Antes | Agora |
|---|---|
| `?dia=` | `?day=` (`aaaa-mm-dd`; mal formado: 400; ausente: 422 "Escolha o dia.") |
| `?empresa=` | `?companyId=` (ausente: 422 "Escolha a empresa.") |
| `{ ok, dia, futuro, itens }` | `{ day, future, items }` |
| `itens[].pk`, `nome`, `cracha`, `departamento` | `items[].id`, `name`, `badge`, `department` |
| `itens[].jaFechado`, `dia`, `erro` | `alreadyClosed`, `day` (o dia da grade, ver `timesheet.md`), `error` |

### Programação de abonos

| Antes | Agora |
|---|---|
| lista `{ ok, items, proximoCodigo }` | `{ items, nextCode }` |
| `items[].id`, `codigo`, `descricao`, `tipo`, `valor`, `origem`, `destino`, `justificativa` | `id`, `code`, `description`, `type`, `value`, `origin`, `destination`, `justification` |
| `items[].datas`, `primeira`, `ultima`, `pessoas` | `dateCount`, `firstDate`, `lastDate`, `employeeCount` |
| um: `{ ok, programacao, datas, pessoas }` | `{ schedule, dates, employees }` |
| `programacao.atuacao`, `tipo`, `valor`, `minimo`, `maximo` | `schedule.acting`, `type`, `value`, `minimum`, `maximum` |
| `programacao.origem`, `destino`, `justificativa` | `originEventId`, `destinationEventId`, `justificationId` |
| `pessoas[].pk`, `nome`, `cracha`, `empresa` | `employees[].id`, `name`, `badge`, `companyId` |
| inexistente: 400 | **404** "Programação não encontrada." |
| salvar (corpo): `id`, `codigo`, `descricao`, `atuacao`, `tipo`, `valor`, `minimo`, `maximo`, `origem`, `destino`, `justificativa`, `datas`, `pessoas` | `id`, `code`, `description`, `acting`, `type`, `value`, `minimum`, `maximum`, `originEventId`, `destinationEventId`, `justificationId`, `dates`, `employeeIds` |
| resposta `{ ok, id?, mensagem, antes: { datas, pessoas } }` | `{ id, message, previous: { dates, employeeIds } }` |

Validações iguais, agora **422**: "Código inválido.", "Informe a descrição.", "Evento a abonar inválido.", "O máximo não
pode ser menor que o mínimo.", "Inclua pelo menos uma data.", "Máximo de 1000 datas por programação.", "Escolha pelo
menos um colaborador.", "Há colaborador fora do seu acesso."; recusa da função do banco: 422 com a mensagem dela.
Número não inteiro no campo: 400 (JSON).

### POST payroll (exportação para a folha)

| Antes (corpo) | Agora |
|---|---|
| `referencia` | `referenceDate` (ausente: 422 "Informe uma data dentro do período de apuração que deseja exportar.") |
| `empresa`, `departamento`, `cargo`, `pessoas`, `desligados` | `companyId`, `departmentId`, `jobTitleId`, `employeeIds`, `includeDismissed` |
| `formato` (`previa`\|`csv`\|`txt`) | `format` (`preview`\|`csv`\|`txt`; outro: 400 "Formato inválido.") |
| `horas` (`decimal`\|`hhmm`) | `hours` (igual) |
| `id` (`folha`\|`cracha`) | `idField` (`payrollCode`\|`badge`) |
| `codificacao` (`ansi`\|`utf8`) | `encoding` (igual) |
| `cabecalho` | `header` (padrão sim) |

| Antes (prévia) | Agora |
|---|---|
| `{ ok, periodo, linhas, semIdentificacao, eventosFolha, pessoas }` | `{ period, lines, withoutId, payrollEvents, employees }` |
| `periodo.ini/fim` (`{}` quando desconhecido) | `period.start/end` (`null` quando desconhecido) |
| `linhas[].folha`, `cracha`, `nome`, `empresa`, `codigo`, `descricao`, `tipo`, `valor`, `quantidade` | `payrollCode`, `badge`, `name`, `company`, `code`, `description`, `type`, `value`, `quantity` |
| `semIdentificacao[].cracha`, `nome` | `withoutId[].badge`, `name` |

CSV e TXT: **iguais** (mesmo cabeçalho `FOLHA;CRACHA;...`, mesmo leiaute de 32 posições, mesmo nome
`folha_<data>.csv|txt`, mesmo `Content-Type` e codificação windows-1252/UTF-8).

## Banco (sem mudança nesta etapa)

`hs_tb_01170`, `hs_tb_01175`, `hs_tb_01310`, `hs_tb_01311`, `hs_tb_01320`–`01323`, `hs_tb_01370`–`01372`,
`hs_tb_01900`, `hs_tb_01982`, `loc_batidas_api`, `reps_api` e as funções do Saturno `calculo_001`, `calculo_010`,
`apontamento_calculo`, `retorna_programacao_abono`, `salva_programacao_abonos`, `exclui_programacao_abono`. As funções
não são geradas pelo jOOQ (o `DDLDatabase` não lê plpgsql): são chamadas por um template jOOQ mínimo (`call fn(...)` /
`select * from fn(...)`) com valores ligados, só nos DAOs. Nenhuma migração nova.

## O que muda para quem consome

- Painel: `web/src/components/routines/*` (`Recalculation`, `useImportAfd`, `useCleanup`, `useDaily`,
  `AllowanceSchedule`, `useEditAllowanceSchedule`, `usePayroll`, `shared.tsx` — o job), e
  `registrations/CalendarDialogs.tsx`/`useCalendarEditor.ts` (recálculo e pessoas do calendário) passam aos campos novos
  na etapa 3.
- App: não usa estas rotas.
- `tools/teste`: nenhum caso usa estas rotas (os de `/api/routines/maintenance` são de outro módulo).
