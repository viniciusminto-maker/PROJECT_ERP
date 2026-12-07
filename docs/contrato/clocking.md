# Contrato: Ponto (batida REP-P, espelho simples, rostos e sync do app, comprovante)

Módulo migrado na ml-7 etapa 2 (ADR-004), no formato de [calendars.md](calendars.md) (regras gerais de sucesso, erro,
validação, 401/403 valem iguais). Código: `controllers/ClockingController`, `services/clocking/` (`ClockingService`,
`MirrorService`, `FaceRecognitionService`, `PunchReceiptService`, `PunchQueue`, `FaceLearningPort`),
`dao/clocking/ClockingDAO`, `dtos/clocking/*`, `model/PunchTimeRules`; a ARP/comprovante em `services/fiscal`
([fiscal.md](fiscal.md)). Ponte temporária para os módulos ainda não migrados de rosto e NR-1:
`dao/legacy/LegacyFaceLearningBridge` (implementa `FaceLearningPort`; sai quando rosto/NR-1 migrarem).

## Regras gerais deste módulo

- `pk` (na query ou no corpo) vira **`employeeId`**; datas em `aaaa-mm-dd` (`data`→`date`, `ini`→`start`, `fim`→`end`).
- **Escopo de empresa** (antes no `Auth.scope`): o colaborador pedido tem de ser das empresas do usuário/aparelho — 403
  `COMPANY_FORBIDDEN`, "Seu usuário não tem acesso a este colaborador (é de outra empresa)." (igual).
- **Credencial do colaborador** (`X-Colaborador`, rotas de aparelho com dado de UM colaborador: `day`, `days`, `period`,
  `receipt`): sem ela ou sem cobrir o colaborador, 403 `EMPLOYEE_CREDENTIAL`, "Reconheça o rosto de novo para ver ou pedir
  algo deste colaborador." (antes `{ ok:false, credencialColaborador:true }`). Modo `aviso` continua liberando.
- Papéis: `ROLE_CLOCKING_READ`/`ROLE_CLOCKING_WRITE` (todo usuário do painel, como hoje), `ROLE_CLOSURE_READ` na lista do
  fechamento; as rotas de aparelho aceitam também `ROLE_DEVICE` e estão em `SecurityConfiguration.DEVICE_ROUTES`
  (`/api/sync/faces`, `/api/sync/faces/sample`, `/api/sync/punches`, `/api/clocking/day|days|period`, `/api/app/receipt`).
  `recognize` e `register` continuam **fora** do aparelho (403 `DEVICE_ROUTE_FORBIDDEN`, como antes).
- Gravação em dois passos (igual): (1) transação curta com a trava do NSR da série — NSR, bruto `hs_tb_01311` e ARP do
  REP-P, commit; (2) outra transação — importação (`calculo_010`), marcação e alinhar/calcular o dia em savepoints. Fila
  por base de 4 batidas simultâneas (`Constants.PUNCH_CONCURRENCY`, espera até 120 s): cheia, **503** `BUSY` "Muitas
  batidas ao mesmo tempo; tente de novo em instantes." (antes 503 `{ ok:false, error }`).

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| POST | `/api/clocking/recognize` | igual | `ROLE_CLOCKING_READ` |
| POST | `/api/clocking/register` | igual | `ROLE_CLOCKING_WRITE` |
| GET | `/api/clocking/days?pk=&dias=8` | `/api/clocking/days?employeeId=&days=8` | `ROLE_CLOCKING_READ`, aparelho |
| GET | `/api/clocking/day?pk=&data=` | `/api/clocking/day?employeeId=&date=` | `ROLE_CLOCKING_READ`, aparelho |
| GET | `/api/clocking/period?pk=&ini=&fim=` | `/api/clocking/period?employeeId=&start=&end=` | `ROLE_CLOCKING_READ`, aparelho |
| GET | `/api/closure/employees` | igual | `ROLE_CLOSURE_READ` |
| GET | `/api/sync/faces?desde=` | `/api/sync/faces?since=` | `ROLE_CLOCKING_READ`, aparelho |
| POST | `/api/sync/faces` | igual | `ROLE_CLOCKING_READ`, aparelho |
| POST | `/api/sync/faces/sample` | igual | `ROLE_CLOCKING_WRITE`, aparelho |
| POST | `/api/sync/punches` | igual | `ROLE_CLOCKING_WRITE`, aparelho |
| GET | `/api/app/receipt?pk=&nsr=&serie=&hash=` | `/api/app/receipt?employeeId=&nsr=&serial=&hash=` | `ROLE_CLOCKING_READ`, aparelho |

Total de rotas inalterado (11).

## Campos

### POST recognize

| Antes | Agora |
|---|---|
| `descriptor` (128 números) / `descriptors` (lista) | `descriptor` / `descriptors` (até 20) |
| `busca` (busca pelo rosto do gestor no EPI; ignorada no aparelho) | `search` |
| `{ ok, matched, autoConfirm, best, second, candidates }` | `{ matched, autoConfirm, best, second, candidates }` |
| `best/second/candidates[].{pk,nome,cracha,distance}` | `{employeeId, name, badge, distance}` (distância com 4 casas) |
| `best.vinculos[]` `{pk,nome,folha,cracha,empresaId,empresa,cargo,cnpj,vinculo}` | `best.links[]` `{employeeId,name,payrollCode,badge,companyId,company,jobTitle,cnpj,link}` |
| sem reconhecimento: `{ ok, matched:false, candidates:[] }` | `{ matched:false, autoConfirm:null, best:null, second:null, candidates:[] }` |
| descritor inválido: 400 "descriptor inválido" | **400** `INVALID_FIELDS`, "Leitura do rosto inválida." |

### POST register (corpo e resposta)

| Antes | Agora |
|---|---|
| `pk` (obrigatório, 400 "pk obrigatório") | `employeeId` (400 `INVALID_FIELDS`, `errors.employeeId: "Colaborador obrigatório."`, `details.fields: [{field: "employeeId", code: "REQUIRED"}]`) |
| `source` | `source` (padrão `WEB-FACE`, até 60) |
| `rosto` (leitura NR-1) | `face` |
| colaborador inexistente: 404 "não encontrada" | 404 `NOT_FOUND`, mesma mensagem |
| `{ ok, ponto, pessoa:{pk,nome}, aviso, nr1, comprovante }` | `{ punch, employee:{employeeId,name}, warning, nr1, receipt }` |
| `ponto` = linha de `hs_tb_01311` (`pk_id_tb_01311`, `nm_nsr_tb_01311`, `nm_ser_tb_01311`, `nm_pis_tb_01311`, `cpf`, `dt_marc_tb_01311`, `ds_fabr_tb_01311`, `ds_mode_tb_01311`, `dt_grav_tb_01311`, `dt_status_import`) | `punch` `{id, nsr, serial, pis, cpf, punchTime, manufacturer, model, recordedAt, imported}` |
| `nr1` `{id, dtMarc, serenidade, desconforto, estabilidade, quadro, faixa, cor}` | `{id, punchTime, serenity, discomfort, stability, board, band, color}` |
| `comprovante` | `receipt` (campos em [fiscal.md](fiscal.md#comprovante)) |

`warning` (textos iguais): empresa sem CNPJ/CPF, colaborador sem CPF, "Batida já registrada há N segundo(s); não foi
duplicada." (60 s, não gera NSR).

### GET days / day / period (espelho simples)

| Antes | Agora |
|---|---|
| `days`: `{ ok, items:[dia] }` | array de `DaySummary` (até 30 dias; `days` acima de 30 vale 30, como antes) |
| dia: `data`, `dsm`, `qtdMarc`, `temAbono`, `virada`, `previsto`, `slots`, `trabalhadoMin`, `abonoMin`, `totalMin`, `baseMin`, `saldoMin` | `date`, `weekdayIndex`, `punchCount`, `hasAllowance`, `rollover`, `planned`, `slots`, `hours:{workedMinutes, allowanceMinutes, totalMinutes, baseMinutes, balanceMinutes}` |
| `previsto.{e1,s1,e2,s2}` | `planned.{entry1,exit1,entry2,exit2}` |
| `slots[].{key(e1..s2), previsto, hora, dtMarc, id, atraso}` | `slots[].{key(entry1/exit1/entry2/exit2), planned, minute, punchTime, id, delay}` |
| `day`: `{ ok, data, marks, abonos, totais, virada, previsto, slots }` | `{ date, punches, allowances, totals, rollover, planned, slots }` |
| `marks[].{id, dtMarc, atividade, tipo, justificativa, excluida, virada}` | `punches[].{id, punchTime, activity, type, justificationId, deleted, rollover}` (aparelho: só as válidas) |
| `abonos[].{id, justificativa, dtMarc, totalMin, justificativaNome}` | `allowances[].{id, justificationId, date, totalMinutes, justificationName}` |
| `period`: `{ ok, periodo:{ini,fim}, dias, totais }` | `{ period:{start,end}, days, totals }` (`totals.baseMinutes` = null) |
| faltando pk/data: 400 "pk obrigatório"/"pk e data"/"pk, ini e fim" | 400 `INVALID_FIELDS` com o campo (`obrigatório`) |

### GET closure/employees

`{ ok, items:[{pk,nome,cracha,folha}] }` → array `[{employeeId, name, badge, payrollCode}]` (ativos, das empresas do usuário).

### GET/POST sync/faces

| Antes | Agora |
|---|---|
| `desde` | `since` (`aaaa-mm-dd` ou data-hora ISO; inválido: 400) |
| `{ ok, items }` | array |
| `pk`, `nome`, `cracha`, `folha`, `imagem`, `descriptor`, `base`, `grupo`, `cpfHash`, `empresa`, `duplo`, `vinculos`, `nr1` | `employeeId`, `name`, `badge`, `payrollCode`, `image`, `descriptor` (texto JSON, como gravado), `baseSamples`, `group`, `cpfHash`, `company`, `doubleBond`, `links`, `nr1` |
| `vinculos[].{pk,folha,cracha,empresa,cargo,cnpj,vinculo,nr1}` | `links[].{employeeId,payrollCode,badge,company,jobTitle,cnpj,link,nr1}` |

Aparelho: só as empresas dele, sem foto, sem `cpfHash` e `group` opaco (HMAC) — igual.

### POST sync/faces/sample

`{pk, descriptor}` → `{employeeId, descriptor}` (400 "amostra inválida" sem `employeeId`).
`{ ok, gravado, motivo, amostras, cadastro, aprendidas }` → `{ saved, reason, samples, enrolled, learned }` (motivos em PT-BR iguais).

### POST sync/punches

| Antes | Agora |
|---|---|
| `pontos[]` | `punches[]` (até 5000) |
| `idLocal`, `pk`, `dtMarc`, `rosto`, `offline`, `geo:{lat,lng,precisao}` | `localId`, `employeeId`, `punchTime`, `face`, `offline`, `geo:{lat,lng,accuracy}` |
| `{ ok, aceitos, duplicados, rejeitados, comprovantes }` | `{ accepted, duplicates, rejected, receipts }` (por `localId`) |

Recusas por batida (mesmos textos): hora inválida/no futuro (> 10 min)/com mais de 31 dias, "colaborador não encontrado",
"colaborador fora das empresas deste aparelho", erro interno com referência.

### GET app/receipt

| Antes | Agora |
|---|---|
| `pk`, `nsr` obrigatórios (400 "pk e nsr obrigatórios") | `employeeId`, `nsr` (400 `INVALID_FIELDS`) |
| `serie`, `hash` | `serial`, `hash` (aparelho precisa do `hash` do registro) |
| `{ ok, dados, nome, pdfBase64 }` | `{ data, fileName, pdfBase64 }` |
| outro colaborador/sem hash: 404 com a mensagem | 404 `NOT_FOUND`, mesmas mensagens |

## Banco (sem mudança)

`hs_tb_01311`, `hs_tb_01310`, `hs_tb_01321`, `hs_tb_01170/01175/01050/01140/01160/01180`, `faces`, `loc_batidas_api`,
`nr1_empresas_api`, `afd_repp_api`, `afd_config_api`. O motor (`calculo_001`, `apontamento_calculo`, `calculo_010`) é
chamado por `dao/calculation/CalculationRoutinesDAO`.

## O que muda para quem consome

- App (`mobile/`): sync de rostos e de batidas, espelho simples e comprovante passam aos campos novos na etapa 3.
- Painel: ponto web (reconhecer/registrar), busca do gestor (EPI) e lista do fechamento (`/api/closure/employees`).
- `tools/teste`: `casos/03`, `04`, `08`, `10`, `13`, `17` já no contrato novo.
