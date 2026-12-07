# Contrato: Pessoas — complementos (jornada, situações), tolerâncias e escalas

Módulo do antigo `pessoas-extra` no padrão novo (ADR-004), no formato de [calendars.md](calendars.md) (as regras gerais
do contrato novo valem iguais: sucesso = DTO direto, erros `{ status, message, code, errors|details }`, 400 validação,
422 regra, 404 inexistente, 409 duplicado).

Código: `controllers/PersonsExtraController` (jornada e situações), `TolerancesController`, `RostersController`;
`services/personsextra/` (`WorkdayService` + `WorkdayTimeline`, `SituationsService`, `TolerancesService`,
`RostersService`); `dao/personsextra/` (`WorkdayDAO`, `SituationsDAO`, `TolerancesDAO`, `RostersDAO`, jOOQ);
`dtos/personsextra/*`; `enums/ToleranceType`.

Papéis: jornada e situações `ROLE_PERSONS_READ` (GET) / `ROLE_PERSONS_WRITE`; tolerâncias e escalas
`ROLE_REGISTRATIONS_READ` / `ROLE_REGISTRATIONS_WRITE`. Todo usuário do painel tem os quatro (como hoje); aparelho
(`Device`) não alcança nenhuma destas rotas (403 `DEVICE_ROUTE_FORBIDDEN`, como antes).
Escopo de empresa: nas rotas `/api/persons/{personId}/...` o colaborador tem de ser de uma empresa do usuário (403
`COMPANY_FORBIDDEN` "Seu usuário não tem acesso a este colaborador (é de outra empresa)."), como o `escopo.js` fazia.
Tolerâncias e escalas são da base inteira (sem empresa).

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/persons/:pk/workday` | `/api/persons/{personId}/workday` | `ROLE_PERSONS_READ` |
| POST | `/api/persons/:pk/workday` | `/api/persons/{personId}/workday` (**201**) | `ROLE_PERSONS_WRITE` |
| PUT | `/api/persons/:pk/workday/:id` | `/api/persons/{personId}/workday/{id}` | `ROLE_PERSONS_WRITE` |
| PUT | `/api/persons/:pk/workday` (troca "a partir de", confirma sozinha) | `/api/persons/{personId}/workday` | `ROLE_PERSONS_WRITE` |
| DELETE | `/api/persons/:pk/workday/:id?confirmar=1` | `/api/persons/{personId}/workday/{id}?confirm=true` | `ROLE_PERSONS_WRITE` |
| GET | `/api/persons/:pk/situations` | `/api/persons/{personId}/situations` | `ROLE_PERSONS_READ` |
| POST | `/api/persons/:pk/situations` | `/api/persons/{personId}/situations` (**201**) | `ROLE_PERSONS_WRITE` |
| PUT | `/api/persons/:pk/situations/:id` | `/api/persons/{personId}/situations/{id}` | `ROLE_PERSONS_WRITE` |
| DELETE | `/api/persons/:pk/situations/:id` | `/api/persons/{personId}/situations/{id}` | `ROLE_PERSONS_WRITE` |
| GET | `/api/registrations/tolerances/:tipo(atrasos\|hextra)` | `/api/registrations/tolerances/{type}` (`late`\|`overtime`) | `ROLE_REGISTRATIONS_READ` |
| POST | `/api/registrations/tolerances/:tipo(atrasos\|hextra)` | `/api/registrations/tolerances/{type}` (`late`\|`overtime`) | `ROLE_REGISTRATIONS_WRITE` |
| GET | `/api/registrations/rosters` | igual | `ROLE_REGISTRATIONS_READ` |
| GET | `/api/registrations/rosters/:id` | `/api/registrations/rosters/{id}` | `ROLE_REGISTRATIONS_READ` |
| POST | `/api/registrations/rosters` | igual (**201**) | `ROLE_REGISTRATIONS_WRITE` |
| PUT | `/api/registrations/rosters/:id` | `/api/registrations/rosters/{id}` | `ROLE_REGISTRATIONS_WRITE` |
| DELETE | `/api/registrations/rosters/:id` | `/api/registrations/rosters/{id}` | `ROLE_REGISTRATIONS_WRITE` |

Total de rotas igual (16). Datas sempre `aaaa-mm-dd`. Os códigos gravados no Saturno continuam como valor: tipo de
jornada `H` (horário) / `E` (escala), tipo de dia da escala `T`/`F`/`D`, tipo de situação `Férias`, `Afastado`,
`Auxilio Maternidade`, `Aviso Prévio`, `Desligado` (texto gravado em `hs_tb_01171`).

## Jornada

### GET

| Antes | Agora |
|---|---|
| `{ ok, tipo, horarioId, escalaId, admissao, periodoAberto, atual, historico, alertas }` | `{ type, scheduleId, rosterId, admissionDate, openPeriodStart, current, history, alerts }` |
| `tipo` (`H`/`E`) | `type` |
| `horarioId` / `escalaId` | `scheduleId` / `rosterId` (`null` sem escala) |
| `admissao` / `periodoAberto` | `admissionDate` / `openPeriodStart` |
| `atual.{tipo,descricao,codigo}` | `current.{type,description,code}` |
| `historico[]` (mais nova primeiro) `.{id,tipo,ref,descricao,ini,fim,codigo}` | `history[].{id,type,referenceId,description,start,end,code}` (`end` `null` = em diante) |
| `alertas[]` | `alerts[]` (mesmos textos) |
| colaborador inexistente: 400 "Colaborador não encontrado." | **404** mesma mensagem |

### POST / PUT (corpo)

| Antes | Agora | Validação |
|---|---|---|
| `tipo` | `type` | `E` = escala; qualquer outro = horário |
| `horarioId` / `escalaId` | `scheduleId` / `rosterId` | inexistente ou excluído: 422 "Escolha um horário válido." / "Escolha uma escala válida." |
| `ini` (ou `desde`) | `start` | `aaaa-mm-dd` de um dia que existe (422 "Informe a data inicial da vigência.") |
| `fim` | `end` | vazio = em diante; inválida: 422 "Data final inválida." |
| `confirmar` | `confirm` | `true` grava mesmo com ajustes |

Regras iguais: não começa antes da admissão, fim não menor que o início (422 com o texto de antes); a vigência nova
divide, encurta, adia ou remove as que encosta, preenche buracos e junta vizinhas iguais.

### POST / PUT (resposta)

| Antes | Agora |
|---|---|
| `{ ok, alertas, historico, mensagem }` | `{ alerts, history, message }` |
| `historico[].{tipo,descricao,ini,fim,nova}` | `history[].{type,description,start,end,isNew}` |
| ajustes sem `confirmar`: **409** `{ ok:false, confirmar:true, error, alertas, previa }` | **409** `{ status, message, code: "CONFIRMATION_REQUIRED", details: { alerts, preview } }` (mesma mensagem "Confira os ajustes no histórico antes de gravar.") |
| vigência que não existe: 400 "Vigência não encontrada (atualize a tela)." | **404** mesma mensagem |

### DELETE

| Antes | Agora |
|---|---|
| `?confirmar=1` | `?confirm=true` |
| sem confirmar: 409 `{ confirmar, error, alertas, previa }` | 409 `CONFIRMATION_REQUIRED`, `details: { alerts, preview }` ("Confira como o histórico fica antes de excluir.") |
| `{ ok, mensagem, alertas }` | `{ message, alerts }` |
| única jornada: 400 | **422** mesma mensagem |

## Situações (férias, afastamentos, desligamento)

### GET

| Antes | Agora |
|---|---|
| `{ ok, tipos, items }` | `{ types, items }` |
| `items[].{id,tipo,inicio,fim,justificativa_id,justificativa,obs,dias}` | `items[].{id,type,start,end,justificationId,justification,notes,days}` |

### POST / PUT (corpo)

| Antes | Agora | Validação |
|---|---|---|
| `tipo` | `type` | um dos tipos gravados (422 "Escolha o tipo (Férias, Afastado, ...).") |
| `inicio` | `start` | obrigatório fora do desligamento (422 "Informe a data inicial.") |
| `fim` | `end` | 422 "Informe a data final (retorno previsto)." / "Informe a data do desligamento." |
| `justificativa` | `justificationId` | vazio/0 = sem justificativa |
| `obs` | `notes` | gravada com até 200 letras |

Regras iguais (admissão, sobreposição, desligamento antes do fim, férias acima de 30 dias, período fechado). Todas que
eram 400 viram **422** com a mesma mensagem; lançamento inexistente no PUT/DELETE: **404**
"Lançamento não encontrado (atualize a tela).".

### Respostas

| Antes | Agora |
|---|---|
| `{ ok, alertas, mensagem }` (POST/PUT/DELETE) | `{ alerts, message }`; POST **201** |

## Tolerâncias

| Antes | Agora |
|---|---|
| `:tipo` `atrasos` / `hextra` | `{type}` `late` / `overtime` |
| GET `{ ok, items }` | array |
| `id`, `codigo`, `descricao` | `id`, `code`, `description` |
| `mne` / `mneAbate` (entrada) | `entryMinutes` / `entryDeduct` |
| `mni` / `mniAbate` (intervalo) | `breakMinutes` / `breakDeduct` |
| `mns` / `mnsAbate` (saída) | `exitMinutes` / `exitDeduct` |
| `mnd` / `mndAbate` (diária) | `dailyMinutes` / `dailyDeduct` |
| POST corpo: os mesmos campos (+ `id` para alterar) | os campos novos (+ `id` para alterar) |
| POST resposta `{ ok, id, mensagem }` | `{ id, message }` (200: a rota cria ou altera) |
| código vazio/menor que 1, descrição vazia, minutos fora de 0–240: 400 | **400** `INVALID_FIELDS` com as mesmas mensagens por campo |
| código repetido, nenhum minuto preenchido: 400 | **422** mesma mensagem |
| chave única no banco: 409 "Já existe um registro com esse código." | 409 `DUPLICATED` "Registro duplicado." |

## Escalas

| Antes | Agora |
|---|---|
| GET lista `{ ok, items[].{id,codigo,descricao,inicio,trabalho,descanso,pessoas} }` | array `[].{id,code,description,start,workDays,restDays,activeEmployeeCount}` |
| GET um `{ ok, escala }` | o objeto direto |
| `escala.{id,codigo,descricao,inicio,horasBase}` | `{id,code,description,start,baseHours}` |
| `dsr`, `folgaDescanso`, `adicionalNoturno`, `feriadoDiaNormal`, `domingoNormal`, `faltaEmFeriado`, `feriasDiaNormal`, `ponteCompensado` | `dsr`, `restDayOff`, `nightShiftBonus`, `holidayAsNormalDay`, `sundayAsNormalDay`, `absenceOnHoliday`, `vacationAsNormalDay`, `compensatedBridge` |
| `dias[].{ordem,horario_id,tipo,horario_codigo,horario}` | `days[].{order,scheduleId,type,scheduleCode,schedule}` |
| inexistente: 400 "Escala não encontrada." | **404** mesma mensagem (também no PUT) |
| POST/PUT corpo `codigo`, `descricao`, `inicio`, `horasBase`, opções, `dias[].{tipo,horarioId}` | `code`, `description`, `start`, `baseHours`, opções, `days[].{type,scheduleId}` |
| POST/PUT resposta `{ ok, id, mensagem }` | `{ id, message }`; POST **201** |
| DELETE `{ ok, mensagem }` | `{ message }` |
| regras (código, descrição, início, 2–60 dias, tipo do dia, horário do dia trabalhado, código repetido, escala em uso): 400 | **422** mesma mensagem |

## Banco (sem mudança)

`dt_hist_horario_fun`, `hs_tb_01170`, `hs_tb_01171`, `hs_tb_01090`, `hs_tb_01080`, `hs_tb_01330`, `hs_tb_01331`
(Saturno). As colunas de usuário do Saturno (`fk_usu_criacao`, `fk_usu_exclusao`, `fk_idu_tb_01300`, `fk_id_01030`)
continuam com `1`, porque a tabela de usuários do Saturno não tem os usuários da API (pendência do ADR-004); o usuário
real (login e IP da sessão) vai para o log de operações `hs_tb_01981` (`AuditDAO`) e para o log de alterações
(`log_api`). Nenhum valor inicial gravado em tempo de execução: sem migração Flyway.

## O que muda para quem consome

- Painel: telas de pessoa (jornada, situações), Cadastros › Tolerâncias e Cadastros › Escalas passam aos campos novos
  na etapa 3.
- Planilhas (`SpreadsheetsController`): abas `tol-atrasos`/`tol-hextra`, `escalas` e a troca de horário do cadastro
  (PUT `/workday`) já usam o contrato novo (os nomes das abas e colunas da planilha não mudam).
- Maya: só lê (`/api/persons`, `/api/registrations`), sem mudança de código.
