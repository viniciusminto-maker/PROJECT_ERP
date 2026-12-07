# Contrato: Rotinas › Manutenção geral

Módulo no padrão novo (ADR-004), no formato de [calendars.md](calendars.md) (regras gerais do contrato novo iguais).

Código: `controllers/MaintenanceController`, `services/maintenance/MaintenanceService` + `MaintenanceOptions`,
`dao/maintenance/MaintenanceDAO` e `BatchesDAO` (jOOQ), `dtos/maintenance/*`. Jornada e situações usam as regras do
cadastro (`WorkdayService`, `SituationsService`, ver [persons-extra.md](persons-extra.md)) na mesma transação.

Papéis: `ROLE_MAINTENANCE_READ` (GET) e `ROLE_MAINTENANCE_WRITE` (POST/DELETE), que todo usuário do painel tem (como
hoje); aparelho não alcança (403 `DEVICE_ROUTE_FORBIDDEN`). Escopo de empresa: `?companyId=` conferido no filtro; os
`personIds` do corpo têm de ser todos das empresas do usuário (403 `COMPANY_FORBIDDEN`, como o `escopo.js` fazia com
`pessoas`), e só os não excluídos entram; lista, detalhe e desfazer só olham as empresas do usuário.

## Rotas

Os caminhos não mudam (já estavam em inglês); muda o parâmetro de caminho, os da query, os campos e os erros.

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/routines/maintenance/options` | igual | `ROLE_MAINTENANCE_READ` |
| GET | `/api/routines/maintenance/persons?empresa=&departamento=&cargo=&centro=&horario=&escala=&parametro=&situacao=&q=&lote=` | `...?companyId=&departmentId=&jobTitleId=&costCenterId=&scheduleId=&rosterId=&parameterId=&status=&q=&batchId=` | `ROLE_MAINTENANCE_READ` |
| POST | `/api/routines/maintenance/apply` | igual | `ROLE_MAINTENANCE_WRITE` |
| GET | `/api/routines/maintenance/history` | igual | `ROLE_MAINTENANCE_READ` |
| GET | `/api/routines/maintenance/history/:seq` | `/api/routines/maintenance/history/{sequence}` | `ROLE_MAINTENANCE_READ` |
| POST | `/api/routines/maintenance/undo/:seq` | `/api/routines/maintenance/undo/{sequence}` | `ROLE_MAINTENANCE_WRITE` |
| GET | `/api/routines/maintenance/batches` | igual | `ROLE_MAINTENANCE_READ` |
| POST | `/api/routines/maintenance/batches` | igual | `ROLE_MAINTENANCE_WRITE` |
| DELETE | `/api/routines/maintenance/batches/:id` | `/api/routines/maintenance/batches/{id}` | `ROLE_MAINTENANCE_WRITE` |

## Campos

### GET options

| Antes | Agora |
|---|---|
| `{ ok, opcoes, situacoes }` | `{ options, situations }` |
| `opcoes[].cod` | `options[].code` (códigos do Saturno, gravados em `hs_tb_01600.cd_opcao`: não mudam) |
| `opcoes[].nome` | `options[].name` (texto da tela, igual) |
| `opcoes[].tipo` `ref`, `jornada`, `categoria`, `minutos`, `bool`, `pct`, `valor`, `facial`, `situacao` | `options[].type` `reference`, `workday`, `category`, `minutes`, `boolean`, `percent`, `amount`, `face`, `situation` |
| `opcoes[].lista` `empresas`, `cargos`, `departamentos`, `centroscusto`, `parametros`, `calendarios`, `tolatrasos`, `tolhextra`, `localizacoes`, `horarios`, `escalas` | `options[].list` `companies`, `jobTitles`, `departments`, `costCenters`, `parameters`, `calendars`, `lateTolerances`, `overtimeTolerances`, `locations`, `schedules`, `rosters` (o nome da lista no `GET /api/lookups` novo — **conferir com o contrato de Pessoas**) |
| `situacoes` | `situations` (os tipos gravados, sem `Desligado`) |

### GET persons

| Antes | Agora |
|---|---|
| `situacao` `todos` / `desligados` / outro = ativos | `status` `all` / `dismissed` / `active` (padrão); outro valor: 400 |
| `{ ok, items }` | array (até 5000, por nome) |
| `pk`, `nome`, `folha`, `cracha` | `personId`, `name`, `payrollCode`, `badge` |
| `empresa`, `departamento`, `cargo`, `jornada`, `parametro`, `desligado` | `company`, `department`, `jobTitle`, `workday`, `parameter`, `dismissed` |

### POST apply (corpo)

| Antes | Agora | Validação |
|---|---|---|
| `opcao` | `option` | vazio: 400 "Escolha o que alterar."; código desconhecido: 422 mesma mensagem |
| `pessoas[]` | `personIds[]` | vazio: **400** `INVALID_FIELDS` "Marque pelo menos um colaborador."; nenhum disponível: 422 |
| `valor` | `value` (texto; número e `true`/`false` aceitos) | id do cadastro, categoria 0–3, `HH:MM`, sim/não, percentual ou valor ("1.234,56") |
| `desde` | `since` | `aaaa-mm-dd` (horário/escala a partir de) |
| `tipo`, `inicio`, `fim`, `justificativa`, `obs` | `type`, `start`, `end`, `justificationId`, `notes` | situação (opções 26 e 27); `notes` com até 50 letras (padrão `DESLIGADO` no desligamento) |

Regras iguais (valor inexistente, empresa que o usuário não acessa, categoria, `HH:MM`, percentual entre -99 e 1000,
datas, tipo de situação): eram 400, agora **422** com a mesma mensagem. Quem não passa numa regra de pessoa (admissão,
sobreposição, já desligado, antes da admissão na jornada) fica de fora com o motivo, como antes.

### POST apply (resposta)

| Antes | Agora |
|---|---|
| `{ ok, sequencia, alterados, ignorados, avisos, mensagem }` | `{ sequence, changedCount, ignored, warnings, message }` |
| `ignorados[].{pk,nome,motivo}` | `ignored[].{personId,name,reason}` |

### GET history

| Antes | Agora |
|---|---|
| `{ ok, items }` | array (as 200 últimas) |
| `seq`, `opcao` (nome), `pessoas`, `quando`, `quem`, `para` | `sequence`, `option`, `personCount`, `when`, `who`, `to` (mesmo texto: "código – descrição", HH:MM, Sim/Não, %, categoria, situação, "(a partir de …)") |
| `revertido`, `revertidoEm`, `podeDesfazer` | `reverted`, `revertedAt`, `canUndo` |
| datas e horas como instante UTC do JS (`…Z`) | data e hora local ISO (`2026-11-23T10:15:00`) |

### GET history/{sequence}

| Antes | Agora |
|---|---|
| `{ ok, items[].{nome,folha,de,para} }` | array `[].{name,payrollCode,from,to}` |

### POST undo/{sequence}

| Antes | Agora |
|---|---|
| `{ ok, mensagem }` | `{ message }` |
| inexistente: 400 "Manutenção não encontrada." | **404** mesma mensagem |
| já desfeita, opção que não desfaz, posterior no mesmo campo, colaboradores de outras empresas: 400 | **422** mesma mensagem |

### Lotes

| Antes | Agora |
|---|---|
| GET `{ ok, items[].{id,nome,quem,pessoas} }` | array `[].{id,name,who,personCount}` |
| POST `{ nome, pessoas }` | `{ name, personIds }` (nome com até 30 letras; o lote com o mesmo nome é substituído) |
| nome vazio: 400 | **400** `INVALID_FIELDS` "Dê um nome ao lote (até 30 letras)." |
| POST `{ ok, id, mensagem }` | `{ id, message }` (200: cria ou substitui) |
| DELETE `{ ok, mensagem }` | `{ message }` |
| chave única: 409 "Já existe um lote com esse nome." | 409 `DUPLICATED` "Registro duplicado." |

## Banco (sem mudança)

`hs_tb_01600` (sequências, com `ds_login_api`, `ds_desde_api`, `ck_revertido_api`...), `hs_tb_01700`/`hs_tb_01701`
(lotes), `hs_tb_01170`, `hs_tb_01175`, `hs_tb_01171`, `dt_hist_horario_fun`. `id_usuario` continua `1` (usuário do
Saturno, pendência do ADR-004); o login real vai em `ds_login_api` / `ds_revertido_por_api` e no log `hs_tb_01981`
(`AuditDAO`, com IP). A coluna que cada opção muda está num mapa só no DAO, com as colunas geradas do jOOQ (antes o nome
da coluna era montado em texto). Sem migração Flyway (nenhum valor inicial gravado em tempo de execução).

## O que muda para quem consome

- Painel: Rotinas › Manutenção geral passa aos campos novos na etapa 3.
- `tools/teste`: `casos/01-seguranca.js` e `casos/05-cadastros.js` já mandam `{ option, personIds, value }` e leem
  `sequence`.
