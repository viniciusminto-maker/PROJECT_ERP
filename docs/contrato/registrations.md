# Contrato: Cadastros — empresas, horários, tabelas de hora extra e parâmetros (ml-7, etapa 2)

Módulo no padrão novo (ADR-004), no formato de [calendars.md](calendars.md) (as regras gerais de lá valem aqui: sucesso
com o DTO direto, lista = array, erros `{ status, message, code, errors|details }`).

Código: `controllers/RegistrationsController`; `services/registrations/` (`RegistrationLookupsService`, `CompaniesService`,
`SchedulesService`, `OvertimeTablesService`, `ParametersService`, `SimpleParameterService`, `RegistrationRules`);
`dao/registrations/` (`RegistrationLookupsDAO`, `RegistrationEventsDAO`, `CompaniesDAO`, `SchedulesDAO`,
`OvertimeTablesDAO`, `ParametersDAO`); `dtos/registrations/*`; `enums/ParameterEvent`, `enums/RegistrationType`.
Saíram: o `RegistrationsController` legado, `RegistrationsService` (1718 linhas) e `RegistrationsDAO` (SQL em texto).

## Quem acessa

| Papel | Rotas |
|---|---|
| `ROLE_REGISTRATIONS_READ` | todos os GET |
| `ROLE_REGISTRATIONS_WRITE` | POST, PUT, DELETE |

Todo usuário do painel tem os dois (como antes). Aparelho (`Device`) não alcança nenhuma rota: 403
`DEVICE_ROUTE_FORBIDDEN` (como antes). Escopo de empresa (igual ao `escopo.js` legado, agora no service):
usuário restrito a algumas empresas só vê essas empresas na lista, recebe 403 `COMPANY_FORBIDDEN` ("Seu usuário não tem
acesso a esta empresa.") em `GET/PUT/DELETE /companies/{id}` e no logo de outra empresa, e 403 `COMPANY_FORBIDDEN`
("Seu usuário é restrito a algumas empresas e não pode criar empresas novas.") no `POST /companies`. "Quem usa" lista só
os colaboradores das empresas dele. `?companyId=` fora do escopo: 403 no filtro.

## Rotas

| Método | Rota antiga | Rota nova | Status novo |
|---|---|---|---|
| GET | `/api/registrations/events` | igual | |
| GET | `/api/registrations/cities?uf=&q=` | `/api/registrations/cities?state=&q=` | |
| GET | `/api/registrations/used-by/:tipo(empresa\|horario\|escala\|parametro)/:id` | `/api/registrations/usedBy/{type}/{id}` com `type` = `company\|schedule\|roster\|parameter` | |
| GET | `/api/registrations/companies` | igual | |
| GET | `/api/registrations/companies/:id` | `/api/registrations/companies/{id}` | |
| GET | `/api/registrations/companies/:id/logo` | `/api/registrations/companies/{id}/logo` | sem logo: 404 JSON (antes 404 vazio) |
| POST | `/api/registrations/companies` | igual | **201** |
| PUT | `/api/registrations/companies/:id` | `/api/registrations/companies/{id}` | |
| DELETE | `/api/registrations/companies/:id` | `/api/registrations/companies/{id}` | em uso: **422** (antes 409) |
| GET | `/api/registrations/schedules` | igual | |
| GET | `/api/registrations/schedules/:id` | `/api/registrations/schedules/{id}` | |
| POST | `/api/registrations/schedules` | igual | **201** |
| PUT | `/api/registrations/schedules/:id` | `/api/registrations/schedules/{id}` | inexistente: **404** (antes 400) |
| DELETE | `/api/registrations/schedules/:id` | `/api/registrations/schedules/{id}` | em uso: **422** (antes 409) |
| GET | `/api/registrations/overtime-tables` | `/api/registrations/overtimeTables` | |
| GET | `/api/registrations/overtime-tables/:id` | `/api/registrations/overtimeTables/{id}` | |
| GET | `/api/registrations/parameters` | igual | |
| GET | `/api/registrations/parameters/:id` | `/api/registrations/parameters/{id}` | |
| POST | `/api/registrations/parameters` | igual | **201** |
| PUT | `/api/registrations/parameters/:id` | `/api/registrations/parameters/{id}` | inexistente: **404** (antes 400) |
| DELETE | `/api/registrations/parameters/:id` | `/api/registrations/parameters/{id}` | em uso: **422** (antes 409) |
| GET | `/api/registrations/parameters/:id/simple` | `/api/registrations/parameters/{id}/simple` | |
| PUT | `/api/registrations/parameters/:id/simple` | `/api/registrations/parameters/{id}/simple` | inexistente: **404** (antes 400) |
| POST | `/api/registrations/parameters/simple` | igual | **201** |

Total de rotas da API: não muda (24 rotas neste módulo, antes e depois).

## Erros (todas as rotas)

| Antes | Agora |
|---|---|
| 400 `{ ok:false, error, campos:[...] }` (regra de cadastro) | **422** `code: BUSINESS_RULE`, a mesma `message`, `details.fields: [...]` com os nomes novos (ex.: `code`, `legalName`, `mon.start`, `calculations.nightPremiumStart`, `hourBank.cycleStart`) |
| "não encontrado" (400/404) | **404** `NOT_FOUND`, mesma mensagem |
| 409 "Já existe um registro com esse código." (chave única do banco) | 409 `DUPLICATED` "Registro duplicado." (o código repetido continua barrado antes, com a mensagem da tela) |
| 409 "Este registro está em uso e não pode ser alterado dessa forma." (chave estrangeira) | 400 `INVALID_DATA` "Dados inválidos." |
| 500 "Erro ao gravar: \<detalhe\>" | 500 `INTERNAL_ERROR` "Erro no servidor." (detalhe só no log) |
| exclusão com colaborador ativo: 409 | **422** `BUSINESS_RULE`, mesma mensagem ("Não é possível excluir: N pessoa(s) ativa(s) ...") |

## Campos

### GET events

| Antes (`{ ok, items }`) | Agora (array) |
|---|---|
| `id`, `codigo`, `descricao` | `id`, `code`, `description` |
| `fator` (texto, ex. "1.5000") | `factor` (número ou `null`) |

### GET cities

| Antes | Agora |
|---|---|
| parâmetro `uf` | `state` (2 letras; vazio = todas) |
| parâmetro `q` | `q` (começo do nome) |
| `{ ok, items }` com `id`, `cidade`, `uf` | array com `id`, `name`, `state` (até 50) |

### GET usedBy (CSV)

Mesmo conteúdo (`;`, UTF-8 com BOM, colunas "Código/Descrição \<tipo\>", Folha, Nome, CPF, Empresa); arquivo
`colaboradores_<type>_<id>.csv` com o tipo em inglês (antes `colaboradores_<tipo>_<id>.csv`, tipo em português).

### Empresa (GET lista / GET um / POST / PUT)

| Antes | Agora | Observação |
|---|---|---|
| `{ ok, items }` / `{ ok, empresa }` | array / o objeto | |
| `id`, `codigo` | `id`, `code` | código: inteiro > 0 (422) |
| `razaoSocial`, `nomeFantasia` | `legalName`, `tradeName` | |
| `tipoDocumento` (`CNPJ`/`CPF`), `documento` | `documentType`, `document` | CNPJ numérico ou alfanumérico; gravado só com letras/números |
| `cei`, `caepf`, `cno`, `inscricaoEstadual` | `cei`, `caepf`, `cno`, `stateRegistration` | |
| `cep`, `endereco`, `numero`, `complemento`, `bairro` | `zipCode`, `address`, `number`, `complement`, `district` | endereço gravado como "rua, número" |
| `cidadeId`, `cidade`, `uf` | `cityId`, `city`, `state` | sem `cityId`, procura a cidade pelo nome na UF |
| `telefone`, `mensagemReciboBH` | `phone`, `hourBankReceiptMessage` | |
| `periodoInicio`, `periodoFim` (`""` sem data) | `periodStart`, `periodEnd` (`aaaa-mm-dd` ou `null`) | nova sem período: o mês atual |
| `temLogo` | `hasLogo` | só na saída |
| `pessoas` (lista) | `activeEmployeeCount` (lista; `null` no detalhe) | |
| `logoBase64` (entrada; `null` apagava) | `logoBase64` (novo logo, até 5 MB) e **`removeLogo: true`** para apagar | sem os dois o logo fica |
| resposta `{ ok, id, mensagem, aviso }` | `{ id, message, warning }` | `warning`: outra empresa com o mesmo CNPJ/CPF (só aviso) |

### Horário

| Antes | Agora |
|---|---|
| lista `{ ok, items }`: `id`, `codigo`, `descricao`, `tipo`, `jornadaSemanal`, `pessoas`, `resumo` | array: `id`, `code`, `description`, `type`, `weeklyHours`, `activeEmployeeCount`, `summary` |
| `{ ok, horario }` | o objeto (o mesmo formato vale para POST/PUT) |
| `tipo`: `jornada` \| `compensa` \| `britanico` | `type`: `workday` \| `compensatesLateness` \| `british` |
| `tempoCafeA`, `tempoCafeB`, `flexivelUnico`, `art71Tempo` | `breakATime`, `breakBTime`, `singleFlexible`, `art71Time` |
| `dias[]` (7, domingo primeiro) | `days[]` |
| `dias[].indice`, `nome`, `tipo` | `index`, `name`, `type`: `jornada` \| `dsr` \| `compensado` \| `livre` → `workday` \| `weeklyRest` \| `compensated` \| `free` |
| `jornada`, `descontada` | `workedHours`, `deductedHours` |
| `flexivel`, `cafeA`, `cafeB`, `art71` | `flexible`, `breakA`, `breakB`, `art71` |
| `entrada`, `saidarefeicao`, `entradarefeicao`, `saida`, `virada` | `start`, `mealStart`, `mealEnd`, `end`, `dayRollover` |
| `flexivel_entrada`, `flexivel_saida` | `flexibleStart`, `flexibleEnd` |
| `cafe_a_entrada`, `cafe_a_saida`, `cafe_b_entrada`, `cafe_b_saida` | `breakAStart`, `breakAEnd`, `breakBStart`, `breakBEnd` |
| `<campo>_dia` (1, 2, 3) | `<campo>Day` (ex.: `startDay`, `dayRolloverDay`) |
| resposta `{ ok, id, mensagem }` | `{ id, message }` |

**Qualquer combinação de dias (escala 5x2 etc., 24/11/2026).** Cada dia pode ter qualquer `type` (`workday`,
`weeklyRest`, `compensated`, `free`): dois ou mais DSR (5x2 com sábado e domingo, 4x3), dois ou mais Compensados. Só
continua obrigatório ter pelo menos um dia de jornada. No banco, o primeiro DSR e o primeiro Compensado (na ordem da
semana) ficam em `hs_tb_01140.cd_dsr` / `cd_compensado`, como sempre; os outros nas colunas novas `cd_dsr_extra` /
`cd_compensado_extra`, um bit por dia (bit 0 = domingo ... bit 6 = sábado; vazio = nenhum, como em todos os horários
existentes). Migração `db/base/V47`.

No cálculo (migração `db/base/V48`): o `calculo_001` marca os dias extras como DSR (atividade 5) e Compensado
(atividade 6), igual aos dias de `cd_dsr` / `cd_compensado`; o `calculo_008` (fechamento) soma os dias extras de DSR
(fora o domingo, que já conta) nos DSR do mês. Horário sem dias extras calcula como antes.

**Parâmetro, aba Mensal:** `monthly.weeklyRestDiscountAll` (coluna nova `hs_tb_01120.ck_dsr_desconta_todos`). Numa
semana com mais de um DSR, a falta acima da tolerância desconta todos os DSR da semana (`true`) ou um só (`false`,
padrão, como sempre foi). Só o `true` é gravado; desmarcado fica vazio.

Horas em "HH:MM" (um número inteiro de minutos também é aceito, como antes). Regras e mensagens iguais (ordem das
marcações, 24 h, virada depois do fim, um DSR e um Compensado, pelo menos um dia de jornada).

### Tabela de hora extra (GET e dentro do parâmetro)

| Antes | Agora |
|---|---|
| lista: `id`, `codigo`, `descricao`, `tipo` | `id`, `code`, `description`, `type` (`D` diurna / `N` noturna) |
| `{ ok, tabela }` | o objeto |
| `difereDescanso`, `difereCompensado`, `concatenaNoturno`, `difereRefeicaoSobreaviso` | `distinguishesRest`, `distinguishesCompensated`, `concatenatesNight`, `distinguishesMealStandby` |
| `semana[]` (11: dom..sáb, feriado, folga, descanso, compensado) | `week[]` |
| `semana[].semana`, `nome` | `weekday` (0..10), `name` |
| `horaExtra[]` (4, `null` = vazia): `eventoId`, `codigo`, `descricao`, `fator`, `ate` | `overtime[]`: `eventId`, `code`, `description`, `factor` (número), `until` ("HH:MM"; vazio = 99:59) |
| `sobreaviso`, `refeicao`, `art71` (`eventoId`, `codigo`, `descricao`, `fator`) | `standby`, `meal`, `art71` (`eventId`, `code`, `description`, `factor`) |

### Parâmetro

| Antes | Agora |
|---|---|
| lista `{ ok, items }`: `id`, `codigo`, `descricao`, `pessoas` | array: `id`, `code`, `description`, `activeEmployeeCount` |
| `{ ok, parametro }` | o objeto (o mesmo formato vale para POST/PUT) |
| `eventos.<campo>` = `{ eventoId, codigo, descricao }` (ou só o id na entrada) | `events.<campo>` = `{ eventId, code, description }` (na entrada só `eventId`); evento apagado: `code: null`, "(evento excluído)" (antes `codigo: "?"`) |
| `horasNormais`, `horasNormaisNoturnas`, `faltas`, `atrasoRefeicao`, `atrasos`, `saidaAntecipada`, `adicionalNoturno`, `dsr`, `dsrDescontado`, `complementoCompensacao`, `creditoCompensacao`, `debitoCompensacao`, `complementoFalta`, `horasCredoras`, `horasCredorasNoturnas`, `horasDevedoras`, `ferias`, `afastamento`, `avisoPrevio`, `maternidade`, `intervalo11h`, `inItinere`, `sobreaviso`, `reflexoDsr`, `intervalo35h`, `complementoRefeicao` | `normalHours`, `nightNormalHours`, `absences`, `mealLateness`, `lateness`, `earlyLeave`, `nightPremium`, `weeklyRest`, `weeklyRestDeducted`, `compensationComplement`, `compensationCredit`, `compensationDebit`, `absenceComplement`, `creditHours`, `nightCreditHours`, `debitHours`, `vacation`, `leave`, `noticePeriod`, `maternity`, `rest11h`, `inItinere`, `standby`, `weeklyRestReflex`, `rest35h`, `mealComplement` (`enums/ParameterEvent`; obrigatórios como antes) |
| `calculos` | `calculations` |
| `apontaIntervaloDiaLivre`, `preCalculoFM`, `pagamentoIntegralIntervalo`, `intervaloAutomatico`, `anSobreHoraExtra`, `anDescontaIntervalo`, `anAteFimJornada`, `anToleranciaExtremidades`, `dsrTrabalhado`, `intervalo11h`, `intervalo35h` | `freeDayBreakTracking`, `preCalculationFm`, `fullBreakPayment`, `automaticBreak`, `nightPremiumOnOvertime`, `nightPremiumDeductsBreak`, `nightPremiumUntilWorkdayEnd`, `nightPremiumToleranceAtEnds`, `workedWeeklyRest`, `rest11h`, `rest35h` (`null` = nunca configurado) |
| `cltDescontaIntervaloAcima`, `minimoDiaLivre`, `intervaloDiaLivreAcimaA`, `intervaloDiaLivreDescontaA`, `intervaloDiaLivreAcimaB`, `intervaloDiaLivreDescontaB`, `anInicio`, `anFim`, `anTolerancia` | `cltBreakDeductionAbove`, `freeDayMinimum`, `freeDayBreakAboveA`, `freeDayBreakDeductA`, `freeDayBreakAboveB`, `freeDayBreakDeductB`, `nightPremiumStart`, `nightPremiumEnd`, `nightPremiumTolerance` ("HH:MM") |
| `tipoHoraExtra`: `diaEntrada` \| `diaMarcacao` \| `diaLivreInteiro` | `overtimeType`: `entryDay` \| `punchDay` \| `wholeFreeDay` |
| `anDescontoIntervaloTipo`, `anHoraLimiteFimJornada`, `intervalo35hCondicao` | `nightPremiumBreakDeductionType` (1/2), `nightPremiumWorkdayEndLimitHour` (0..23), `rest35hCondition` (0/1/`null`) |
| `tabelaDiurnaId`, `tabelaNoturnaId` | `dayOvertimeTableId`, `nightOvertimeTableId` |
| `mensal`: `feriasTipo`, `afastamentoTipo`, `cascataTipo`, `calculoHorista`, `dsrToleranciaFolga`, `dsrToleranciaFeriado` | `monthly`: `vacationType`, `leaveType` (M/P), `cascadeType` (M/S), `hourlyCalculation` (H/A), `weeklyRestDayOffTolerance`, `weeklyRestHolidayTolerance`, `weeklyRestDiscountAll` (novo; ver Horário) |
| `bancoHoras`: `transfereCredito`, `transfereDebito`, `percentualCredito`, `percentualDebito` (`""` sem valor) | `hourBank`: `transferCredit`, `transferDebit`, `creditPercentage`, `debitPercentage` (`null` sem valor) |
| `limiteCredito`, `limiteDebito`, `tolerancia`, `personalizacao`, `inicioCiclo` | `creditLimit`, `debitLimit` ("HH:MM", até 99999:59), `tolerance` (min), `customization` (A/H), `cycleStart` (`aaaa-mm-dd`/`null`) |
| `validadeCredito`, `tipoValidadeCredito`, `validadeDebito`, `tipoValidadeDebito`, `contabilizacao` | `creditValidity`, `creditValidityType`, `debitValidity`, `debitValidityType` (A/M/D), `accountingType` (P/D/`""`) |
| `creditos[]`, `debitos[]`: `tipo`, `origem`, `percentual`, `destino`, `excedente`, `mostrarPercentual` | `credits[]`, `debits[]`: `type`, `origin`, `percentage`, `destination`, `excess`, `showPercentage` (eventos como `{ eventId, ... }`) |
| `tabelaDiurna`, `tabelaNoturna` | `dayOvertimeTable`, `nightOvertimeTable` (com `code` ou `id`, a tabela é gravada junto, como antes) |
| resposta `{ ok, id, mensagem }` | `{ id, message }` |

### Assistente do parâmetro (`/simple`)

| Antes | Agora |
|---|---|
| GET `{ ok, id, codigo, descricao, pessoas, modalidade, descricaoAtual, pct, dsrBanco, dsrComp }` | `{ id, code, description, activeEmployeeCount, mode, currentDescription, percentages, weeklyRestBank, weeklyRestCompensation }` |
| `modalidade`: `banco` \| `extra` \| `comp` \| `outro` | `mode`: `bank` \| `overtime` \| `compensation` \| `other` |
| `pct.{semana,sabado,domingo}` | `percentages.{weekdays,saturday,sunday}` (texto, como antes) |
| `dsrBanco`: `he100` \| `bh100` \| `bh11` | `weeklyRestBank`: `overtime100` \| `bank100` \| `bank` |
| `dsrComp`: `pagar100` \| `comp11` | `weeklyRestCompensation`: `pay100` \| `compensation` |
| corpo (PUT/POST) `codigo`, `descricao`, `modalidade`, `pct.{semana,sabado,domingo}`, `dsrBanco`, `dsrComp` | `code`, `description`, `mode`, `percentages.{weekdays,saturday,sunday}` (50 a 300), `weeklyRestBank`, `weeklyRestCompensation` |
| resposta `{ ok, id, codigo, mensagem }` | `{ id, code, message }` |

## Banco (sem mudança de estrutura)

`hs_tb_01050`, `hs_tb_01140`, `hs_tb_01120`, `hs_tb_01121`, `hs_tb_01190`, `hs_tb_01191`, `hs_tb_01100`, `hs_tb_01340`,
`hs_tb_01102`, `hs_tb_01020`, `hs_tb_01330`, `hs_tb_01170`, `hs_tb_01175` (Saturno, não mudam). Nenhuma migração Flyway:
o módulo não gravava valor inicial em tempo de execução. Os campos de dono do Saturno (`fk_id_tb_01030`, `fk_id_01030`,
`fk_idu_hs_tb_01300`) continuam com `1` (constante nomeada nos DAOs; a tabela de usuários do Saturno não tem os usuários da
API, pendência do ADR-004); quem fez a alteração vai para o log de alterações (`log_api`/`hs_tb_01981`, com o login real)
pelo `MvcAuditFilter`.

## O que muda para quem consome

- Painel (etapa 3): `web/src/components/registrations/` (Empresas, Horários, Parâmetros, Tabelas de HE, assistente) e o
  mapa de telas da Maya passam aos campos e rotas novos (`overtimeTables`, `usedBy/{type}`, `cities?state=`).
- Planilhas (`SpreadsheetsController`): abas `empresas`, `horarios`, `parametros` e as listas de horários (escalas,
  pessoas) e de eventos (horas-aula) já usam o contrato novo. Os títulos das colunas e os códigos da planilha (`he100`,
  `pagar100`...) não mudaram; a exportação dos parâmetros passou a trazer a modalidade (antes lia uma chave que não
  existia e saía vazia).
- `tools/teste`: `casos/05-cadastros.js` (eventos) e `casos/12-planilhas.js` (horário criado pela planilha) no contrato
  novo; `casos/14-matriz-rotas.js` lê as rotas do jar (sem mudança).
