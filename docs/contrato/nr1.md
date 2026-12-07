# Contrato: NR-1 (ml-7, etapa 2)

Módulo no padrão novo (ADR-004), no formato de [calendars.md](calendars.md) (regras gerais de sucesso, erro e
autenticação valem igual). O índice continua calculado no servidor, com a mesma régua do app
(`mobile/services/nr1.ts`).

Código: `controllers/Nr1Controller`, `services/nr1/` (`Nr1Engine` — régua pura, `Nr1SettingsService` — chave por
empresa e regras de ativação, `Nr1KeyService` — chave de todas as bases, `Nr1ReadingService` — leituras do app,
`Nr1PanelService` — monitor e histórico), `dao/nr1/Nr1DAO` (base da sessão) e `Nr1KeysDAO` (Configurações → NR-1:
outra base da lista configurada, só para o master), `dtos/nr1/*`, `enums/Nr1TrendState`. A leitura gravada **na
batida** continua no módulo de ponto (legado) por `dao/clocking/ClockingNr1DAO`, com o mesmo motor (`Nr1Engine`) e a
mesma tabela; sai quando o ponto for migrado e passar a chamar o service.

## Papéis e quem acessa

| Papel | Quem tem | Rotas |
|---|---|---|
| `ROLE_NR1_READ` | todo usuário do painel | `GET companies`, `GET data`, `GET person` |
| `ROLE_NR1_WRITE` | todo usuário do painel | `PUT companies/{id}`, `POST reading` |
| `ROLE_NR1_MANAGE` | só o master | `GET term`, `GET keys`, `PUT keys/{tenant}/{company}` |

- Como antes, o **índice** (`data`, `person`) e a **troca da chave** (`PUT companies/{id}`) são do master: o service
  recusa os demais com **403** e a mesma mensagem ("O índice emocional do NR-1 é dado pessoal sensível (uso restrito):
  só o usuário master pode consultar." / "Somente o usuário master pode ligar ou desligar o NR-1.").
- Toda consulta ao índice do master vai para o log de operações (`hs_tb_01981`, tipo `C`, login e IP reais). A ação
  `C` da lista do Saturno era gravada na 1ª consulta; agora vem da migração `db/base/V45__nr1_query_log_action.sql`.
- Aparelho (`Device`) não alcança nenhuma rota do NR-1 (403 `DEVICE_ROUTE_FORBIDDEN`, como antes: `/api/nr1/*` não
  estava nas rotas de aparelho). A leitura do app chega junto com a batida.
- Filtro de empresa no monitor: `?companyId=` é conferido no filtro de autenticação (403 `COMPANY_FORBIDDEN`), como o
  `?empresa=` era no `Auth.scope`. A lista de empresas (`GET companies`) só traz as empresas do usuário.

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/nr1/companies` | igual | `ROLE_NR1_READ` |
| PUT | `/api/nr1/companies/:id` | `/api/nr1/companies/{id}` | `ROLE_NR1_WRITE` (+ master no service) |
| POST | `/api/nr1/reading` | igual | `ROLE_NR1_WRITE` |
| GET | `/api/nr1/data?ini=&fim=&janela=&horas=&empresa=&departamento=&cargo=&pessoa=` | `/api/nr1/data?from=&to=&window=&hours=&companyId=&departmentId=&jobTitleId=&personId=` | `ROLE_NR1_READ` (+ master no service) |
| GET | `/api/nr1/person?pk=&ini=&fim=&janela=&horas=` | `/api/nr1/person?personId=&from=&to=&window=&hours=` | `ROLE_NR1_READ` (+ master no service) |
| GET | `/api/nr1/term` | igual | `ROLE_NR1_MANAGE` |
| GET | `/api/nr1/keys` | igual | `ROLE_NR1_MANAGE` |
| PUT | `/api/nr1/keys/:base/:empresa` (`:empresa` = número ou `todas`) | `/api/nr1/keys/{tenant}/{company}` (`{company}` = número ou `all`) | `ROLE_NR1_MANAGE` |

Total de rotas igual (8). `janela` → `window` com os valores `24h` e `day` (era `dia`).

## Campos

### Ativação (corpo de `PUT companies/{id}` e `PUT keys/{tenant}/{company}`)

| Antes | Agora | Regra |
|---|---|---|
| `ativo` | `active` | `true` liga; qualquer outra coisa desliga |
| `baseLegal` | `legalBasis` | para ligar, ao menos 10 letras (422); até 4000 (400) |
| `responsavelNome` | `responsibleName` | nome completo (ligar e desligar; 422) |
| `responsavelCpf` | `responsibleCpf` | CPF válido (ligar e desligar; 422) |
| `aceiteTermo` | `termAccepted` | obrigatório para ligar (422) |

Resposta de `PUT companies/{id}`: `{ ok, mensagem }` → `{ message }` (mesmos textos). Resposta de `PUT keys/...`:
`{ ok, empresas, mensagem }` → `{ companies, message }`.

### GET companies

| Antes | Agora |
|---|---|
| `{ ok, podeAlterar, items }` | `{ canChange, items }` |
| `items[].{id, nome, ativo, base_legal, alterado, por}` | `items[].{id, name, active, legalBasis, changedAt, changedBy}` (`changedAt` ISO-8601 com fuso) |

### GET term

`{ ok, versao, texto }` → `{ version, text }` (mesmo texto, versão `NR1-ATIV-1`).

### GET keys

| Antes | Agora |
|---|---|
| `{ ok, bases: [...] }` | `[ ... ]` |
| `id`, `ids`, `nome`, `banco`, `atual` | `id`, `ids`, `name`, `database`, `current` |
| `erro` (`"base inacessível: <detalhe>"`, só quando falha) | `error` (`"base inacessível"`, sem o detalhe interno; `null` quando leu) |
| `empresas[].{id, codigo, nome, ativo, base_legal, alterado, por, responsavel, responsavel_cpf}` | `companies[].{id, code, name, active, legalBasis, changedAt, changedBy, responsibleName, responsibleCpf}` (CPF mascarado igual: `***.456.789-**`) |
| `empresas[].{pessoas, rostos, leituras, ultima, batidas_hoje}` | `companies[].{employees, faces, readings, lastReading, punchesToday}` |

### POST reading

| Antes | Agora |
|---|---|
| `{ leituras: [...], fonte }` ou um objeto só com `leitura` | `{ readings: [...], source }` (a forma de objeto único saiu: nenhum cliente usava) |
| `leituras[].serie` / `idLocal` | `readings[].serial` / `localId` |
| `pk` | `employeeId` |
| `dtMarc` | `punchedAt` (ISO; vazio ou inválido = agora) |
| `fonte` | `source` |
| `regua`, `bocaCurvaRel`, `olhoRel`/`olhoAvRel`, `sobraRel`, `sobRel`, `bocaAbertRel`, `sorriso`, `rugaRel`, `qualidade`, `confianca`, `quando` | `ruler`, `mouthCurveRel`, `eyeRel`/`eyeAvgRel`, `browRel`, `browEyeRel`, `mouthOpenRel`, `smile`, `wrinkleRel`, `quality`, `confidence`, `takenAt` |
| `estabilidade`, `amostras`, `sorrisoAmostras`, `quadro` | `stability`, `samples`, `smileSamples`, `frame` |
| `{ ok, itens: { <serie>: {...} }, aviso }` | `{ items: { <serial>: {...} }, warning }` |
| `itens[s].{ok:false, motivo}` | `items[s].{saved:false, reason}` (mesmos textos: "NR-1 desligado para a empresa", "leitura incompleta") |
| `itens[s].{ok:true, id, dtMarc, serenidade, desconforto, estabilidade, quadro, faixa, cor}` | `items[s].{saved:true, id, punchedAt, serenity, discomfort, stability, frame, band, color}` |

Só as 20 primeiras leituras são lidas (como antes). O JSON gravado em `face_nr1_api.ds_json` continua com as chaves
de antes (é dado do banco, não contrato).

### GET data (monitor) e GET person (histórico)

| Antes | Agora |
|---|---|
| `ini`, `fim` | `from`, `to` |
| `janela.{modo, horas, de, ate, leituras}` | `window.{mode, hours, from, to, readings}` (`mode`: `24h` \| `day`) |
| `aviso` | `warning` |
| `parametros.{regua, olhoBase, olhoFechado, bocaBase, bocaPrensada, bocaNeutra, bocaCurva, bocaTriste, sobraBase, sobraFranzida, sobBase, sobTesta, rugaBase, rugaFranzida, pesoObs, pesoFadiga, pesoEstresse, repouso, sorrisoBonus, ganhoBase, estabBonus, estabTeto, diasEstab, diasAlerta, diasMemoria, minLeiturasDia, quedaAlerta}` | `parameters.{ruler, eyeBase, eyeClosed, mouthBase, mouthPressed, mouthNeutral, mouthCurve, mouthSad, browGapBase, browGapFrowned, browEyeBase, browEyeRaised, wrinkleBase, wrinkleFrowned, weightSadness, weightFatigue, weightStress, rest, smileBonus, baseGain, stabilityBonus, stabilityCap, stabilityDays, alertDays, memoryDays, minReadingsPerDay, dropAlert}` |
| `faixas[].{de, ate, rotulo, cor, nivel, conselho}` | `bands[].{from, to, label, color, level, advice}` |
| `resumo.{pessoas, leituras, indice, faixa, cor, nivel, conselho, estabilidade, emObservacao, favoraveis, piorando, melhorando, tendenciaEquipe, ultimoDia}` | `summary.{people, readings, index, band, color, level, advice, stability, inObservation, favorable, worsening, improving, teamTrend, lastDay}` |
| `series[].{dia, pessoas, media, mediana, pior, melhor, estabilidade, alerta, favoravel, leituras}` | `series[].{day, people, average, median, worst, best, stability, alert, favorable, readings}` |
| `itens[].{pk, nome, cracha, empresa, empresaNome, departamento, departamentoNome, cargo, cargoNome, desligado}` | `items[].{personId, name, badge, companyId, companyName, departmentId, departmentName, jobTitleId, jobTitleName, dismissed}` |
| `itens[].{indice, faixa, cor, nivel, conselho, tendencia, dias, totalLeituras, ultimoDia, estabilidade, diasObservar, abaixo80}` | `items[].{index, band, color, level, advice, trend, days, totalReadings, lastDay, stability, daysToObserve, daysBelow80}` |
| `tendencia.{variacao, estado, rotulo, mediaRecente, mediaAnterior, janela}` | `trend.{change, state, label, recentAverage, previousAverage, window}`; `state`: `sem-dados`/`piorando`/`melhorando`/`estavel` → `NO_DATA`/`WORSENING`/`IMPROVING`/`STABLE` (`label` com o mesmo texto) |
| `dias[].{dia, indice, media, pior, estabilidade, leituras, faixa, cor, nivel, conselho, desconforto}` | `days[].{day, index, average, worst, stability, readings, band, color, level, advice, discomfort}` |
| `dias[].leituras[].{dt, fonte, serie, confianca, serenidade, desconforto, tristeza, tensao, fadiga, estresse, sorriso, tracos}` | `days[].readings[].{takenAt, source, serial, confidence, serenity, discomfort, sadness, tension, fatigue, stress, smile, traits}` |
| `tracos.{bocaCurva, bocaAbertura, olhoAbertura, sobraSobrancelha, sobrancelhaOlho, rugaTesta}` | `traits.{mouthCurve, mouthOpening, eyeOpening, browGap, browToEye, foreheadWrinkle}` |
| histórico: `pessoa.{pk, nome, cracha}` | `person.{personId, name, badge}` |
| histórico: `indice, faixa, cor, nivel, conselho, tendencia, dias, totalLeituras` | `index, band, color, level, advice, trend, days, totalReadings` |

Os horários das leituras (`takenAt`) e a janela de 24 h continuam em ISO UTC com milissegundos
(`2026-11-18T11:00:00.000Z`), e o dia de uma leitura continua sendo os 10 primeiros caracteres desse texto (como antes).

## Status que mudaram

| Situação | Antes | Agora |
|---|---|---|
| `data` sem `from`/`to` ou fora de `aaaa-mm-dd` | 400 | **400** `INVALID_FIELDS` (mesma mensagem), conferido **antes** do master: um não master recebe 400 em vez de 403 |
| `data` com `from > to` ou mais de 400 dias | 400 | **422** `BUSINESS_RULE` (mesma mensagem) |
| `person` sem `personId` | 400 | **400** `INVALID_FIELDS` ("Informe o colaborador.") |
| `person` de empresa com o NR-1 desligado | 403 | **403** `NR1_OFF` (mesma mensagem) |
| ativação sem base legal / responsável / CPF / aceite | 400 | **422** `BUSINESS_RULE` (mesmas mensagens) |
| empresa inexistente / base inexistente | 404 | **404** `NOT_FOUND` (mesmas mensagens) |
| `PUT keys/{tenant}/{company}` com empresa que não é número nem `all` | 400 "Empresa inválida." | **404** (a rota não casa) |
| `term`, `keys`, `PUT keys` por quem não é master | 403 "Somente o usuário master pode fazer isso." | **403** `FORBIDDEN` "Sem permissão para esta operação." (papel `ROLE_NR1_MANAGE`) |
| erro inesperado | 500 com `e.getMessage()` | **500** `INTERNAL_ERROR` "Erro no servidor." |

## Comportamento

- A troca da chave (empresa ou todas da base) grava a chave, a ciência imutável (`nr1_ativacoes_api`, com o SHA-256
  do que foi aceito) e a linha do log **na mesma transação**: antes o log era gravado à parte e uma falha nele era
  ignorada; agora sem o log a troca não acontece.
- Na tela de todas as bases (`Nr1KeysDAO`), a outra base vem só da lista configurada (`TenantDatabases`), nunca de
  texto livre, e a rota é só do master.
- As verificações `to_regclass('face_nr1_api')`/`to_regclass('faces')` saíram: as tabelas vêm das migrações.

## O que muda para quem consome

- Painel: `web/src/components/dashboards/Nr1*.tsx`, `useNr1.ts`, `web/src/model/nr1.ts` passam aos campos novos na
  etapa 3.
- App: nada (a leitura vai na batida, que é do módulo de ponto e não mudou).
- `tools/teste`: não há caso de NR-1 na bateria.
