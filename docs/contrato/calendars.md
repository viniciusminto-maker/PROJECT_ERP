# Contrato: Calendários (piloto da ml-7)

Primeiro módulo no padrão novo (ADR-004): `@RestController` + `@Secured`, DTOs em inglês validados, erros pelo
`GlobalExceptionHandler`. **Este é o formato que todo módulo migrado segue** e que o painel, o app e a bateria
`tools/teste` consomem na etapa 3 (troca de contrato numa versão só).

Código: `controllers/CalendarsController`, `services/calendars/CalendarsService` e `HolidaysService`,
`dao/calendars/CalendarsDAO` e `HolidaysCacheDAO`, `dtos/calendars/*`, `model/HolidayRules`, `cron/HolidayCacheJob`.

## Regras gerais do contrato novo (valem para todo módulo migrado)

| Tema | Antes (rotas legadas) | Agora (rotas migradas) |
|---|---|---|
| Sucesso | `200 { "ok": true, ...campos em PT }` | `200` (ou `201` na criação) com o DTO direto; lista = array JSON |
| Erro | `{ "ok": false, "error": "<texto>" }`, status variando (400/500) | `{ "status": <n>, "message": "<texto PT-BR>", "code": "<CÓDIGO>", "errors"\|"details": ... }` |
| Validação de campo | 400 com a primeira mensagem | **400** `code: INVALID_FIELDS`, `errors: { campo: mensagem }` e `details.fields: [{ field, code }]` (code estável: `REQUIRED`, `SIZE`, `RANGE`, `FORMAT`, `INVALID`); JSON mal formado: 400 `INVALID_JSON` |
| Regra de negócio | 400 | **422** `code: BUSINESS_RULE` (a `message` é a mesma de antes) |
| Registro inexistente | 400 (ou 404 em algumas rotas) | **404** `code: NOT_FOUND` |
| Duplicado no banco | 409/500 | **409** `code: DUPLICATED` |
| Erro inesperado | 500 com `e.getMessage()` | **500** `message: "Erro no servidor."`, `code: INTERNAL_ERROR` (o detalhe vai só para o log) |
| Sem sessão | 401 `{ ok:false, error:"token ausente" \| "sessão expirada" }` | 401 `code: TOKEN_MISSING` \| `SESSION_EXPIRED` \| `DEVICE_INVALID`... (mesmas mensagens) |
| Sem permissão | 403 `{ ok:false, error }`; MFA/senha com `mfaObrigatorio`/`senhaVencida: true` | 403 `code: FORBIDDEN` \| `DEVICE_ROUTE_FORBIDDEN` \| `WAREHOUSE_ROUTE_FORBIDDEN` \| `MFA_REQUIRED` \| `PASSWORD_EXPIRED` \| `CSRF` \| `COMPANY_FORBIDDEN` |
| Empresa pedida | `?empresa=` / corpo `empresa` | `?companyId=` (conferido no filtro); no corpo, conferido no service |
| Autenticação | `Bearer`, cookie `projecterp_s` + `X-CSRF`, `Device`, `X-Almox`, `X-Colaborador` | **igual** (mesmos tokens, sem novo login nem pareamento) |
| Rota | sem diferenciar maiúsculas, barra final aceita | exata (camelCase), sem barra final |

Papéis: `ROLE_CALENDARS_READ` (GET) e `ROLE_CALENDARS_WRITE` (POST/PUT), que todo usuário do painel tem (como hoje);
aparelho (`Device`) não alcança nenhuma rota de calendário (403 `DEVICE_ROUTE_FORBIDDEN`, como antes).
Aparelho só com a credencial do almoxarifado (`X-Almox`) alcança apenas as rotas de almoxarifado, como no legado: em
qualquer outra rota migrada, inclusive as de aparelho, 403 `WAREHOUSE_ROUTE_FORBIDDEN` ("rota não permitida").
Calendários são da base inteira (não têm empresa), então não há filtro por empresa nestas rotas.

## Rotas

Os caminhos já estavam em inglês e em camelCase: **não mudam**. Mudam os parâmetros, os campos e os erros.

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/registrations/calendars` | igual | `ROLE_CALENDARS_READ` |
| GET | `/api/registrations/calendars/cities?q=` | igual (`q`) | `ROLE_CALENDARS_READ` |
| GET | `/api/registrations/calendars/suggestions?cidade=&carnaval=1` | `/api/registrations/calendars/suggestions?cityId=&carnival=true` | `ROLE_CALENDARS_READ` |
| GET | `/api/registrations/calendars/:id` | `/api/registrations/calendars/{id}` | `ROLE_CALENDARS_READ` |
| POST | `/api/registrations/calendars` | igual (responde **201**) | `ROLE_CALENDARS_WRITE` |
| PUT | `/api/registrations/calendars/:id` | `/api/registrations/calendars/{id}` | `ROLE_CALENDARS_WRITE` |

## Campos

### GET lista

| Antes (`items[]`) | Agora (array) |
|---|---|
| `{ ok, items: [...] }` | `[ ... ]` |
| `id` | `id` |
| `codigo` | `code` |
| `descricao` | `description` |
| `feriados` (número) | `holidayCount` |
| `pessoas` (número) | `activeEmployeeCount` |

### GET cidades

| Antes | Agora |
|---|---|
| `{ ok, items: [...] }` | `[ ... ]` (até 30; com menos de 2 letras, `[]`) |
| `id`, `nome`, `uf` | `id`, `name`, `state` |

### GET sugestões

| Antes | Agora |
|---|---|
| parâmetro `cidade` | `cityId` (inteiro positivo; vazio = só nacionais) |
| parâmetro `carnaval=1` | `carnival=true` (`1`/`0` também aceitos) |
| `{ ok, cidade, anos, items }` | `{ city, years, items }` |
| `cidade.{id,nome,uf}` | `city.{id,name,state}` (ou `null`) |
| `anos` | `years` (inteiros: este ano e os dois seguintes) |
| `items[].data` | `items[].date` (`aaaa-mm-dd`; anual em `2000-mm-dd`) |
| `items[].repete` | `items[].repeatsYearly` |
| `items[].descricao` | `items[].description` |
| `items[].origem` | `items[].source` (texto da tela, igual: "Nacional", "Estadual (SP)", "Municipal (MONTE ALTO)"...) |
| `items[].facultativo` | `items[].optional` (só nas sugestões vindas das APIs; ausente nas outras) |

### GET um calendário

| Antes | Agora |
|---|---|
| `{ ok, calendario, feriados }` | `{ calendar, holidays }` |
| `calendario.{id,codigo,descricao}` | `calendar.{id,code,description}` |
| `feriados[].data` | `holidays[].date` |
| `feriados[].repete` | `holidays[].repeatsYearly` |
| `feriados[].tipo` | `holidays[].type` (código gravado, `F`) |
| `feriados[].descricao` | `holidays[].description` |
| `feriados[].movel` | `holidays[].movable` |
| inexistente: 400 "Calendário não encontrado." | **404** mesma mensagem |

### POST / PUT (corpo)

| Antes | Agora | Validação |
|---|---|---|
| `descricao` | `description` | obrigatório (422 "Informe o nome do calendário..."), até 200 no envio, gravado em maiúsculas com até 50 |
| `feriados[]` | `holidays[]` | até 1000; a lista substitui a do calendário |
| `feriados[].data` | `holidays[].date` | `aaaa-mm-dd` de um dia que existe (422 "Linha N: data inválida.") |
| `feriados[].descricao` | `holidays[].description` | obrigatória, gravada com até 21 letras |
| `feriados[].repete` | `holidays[].repeatsYearly` | feriado móvel não pode ser anual (422) |
| `feriados[].municipal` | `holidays[].municipal` | anual + municipal entra na base da cidade |
| `cidade` | `cityId` | inteiro positivo (400); cidade inexistente: 422 "Escolha a cidade." |

### POST / PUT (resposta)

| Antes | Agora |
|---|---|
| `{ ok, id, codigo, mensagem }` (POST) / `{ ok, id, mensagem }` (PUT) | `{ id, code, message, municipalHolidaysSaved }` (os dois) |
| status 200 | POST **201**, PUT 200 |

## Banco (sem mudança nesta etapa)

`hs_tb_01130`, `hs_tb_01131`, `hs_tb_01020`, `hs_tb_01170` (Saturno, não mudam), `cad_feriados_base`
(→ `holiday_catalog_api` quando o renome for ligado, ver `banco.md`) e `feriados_api_cache` no master
(→ `holiday_cache_api`). A carga inicial da base de feriados virou a migração `db/base/V6`.

## O que muda para quem consome

- Painel: `web/src/components/registrations/Calendars.tsx`, `CalendarDialogs.tsx`, `HolidaysTable.tsx`,
  `useCalendarEditor.ts` e o mapa de telas da Maya (`web/src/utils/ai/screens.ts`) passam aos campos novos na etapa 3.
  **Até lá a tela de calendários do painel desta branch não lê o contrato novo** (a branch não é publicada antes).
- Planilhas (Configurações → Planilhas, aba "calendarios"): já usa o contrato novo (`SpreadsheetsController`).
- `tools/teste`: `casos/07-epi-fiscal-feriados.js` usa o contrato novo e testa criar/ler/salvar/erros;
  `casos/14-matriz-rotas.js` manda também `companyId` (as rotas migradas leem a empresa por esse nome).
