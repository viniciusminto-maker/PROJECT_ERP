# Contrato: Eventos e eventos de resumo/folha (ml-7, etapa 2)

Formato e regras gerais: [calendars.md](calendars.md).

Código: `controllers/EventsController`, `services/events/EventsService`, `dao/events/EventsDAO`, `dtos/events/*`,
`enums/EventNature`. Tabelas `hs_tb_01100` (evento), `hs_tb_01340` (natureza), `hs_tb_01101`/`hs_tb_01102` (resumo/folha),
sem mudança.

Papéis: `ROLE_REGISTRATIONS_READ` (GET) e `ROLE_REGISTRATIONS_WRITE` (POST/PUT/DELETE), que todo usuário do painel tem.
Aparelho: 403 `DEVICE_ROUTE_FORBIDDEN`. Eventos são da base inteira (sem empresa).

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/registrations/event-registrations` | `/api/registrations/eventRegistrations` | `ROLE_REGISTRATIONS_READ` |
| GET | `/api/registrations/event-registrations/:id` | `/api/registrations/eventRegistrations/{id}` | `ROLE_REGISTRATIONS_READ` |
| POST | `/api/registrations/event-registrations` | `/api/registrations/eventRegistrations` (**201**) | `ROLE_REGISTRATIONS_WRITE` |
| PUT | `/api/registrations/event-registrations/:id` | `/api/registrations/eventRegistrations/{id}` | `ROLE_REGISTRATIONS_WRITE` |
| DELETE | `/api/registrations/event-registrations/:id` | `/api/registrations/eventRegistrations/{id}` | `ROLE_REGISTRATIONS_WRITE` |
| GET | `/api/registrations/summaries` | igual | `ROLE_REGISTRATIONS_READ` |
| POST | `/api/registrations/summaries` | igual (200: cria sem `id`, salva com `id`) | `ROLE_REGISTRATIONS_WRITE` |

## Campos

### GET lista

| Antes | Agora |
|---|---|
| `{ ok, categorias: { DN: { nome, sinal }, ... }, items }` | `{ categories: [ { code, name, sign } ], items }` (mesma ordem DN, NN, DE, DC, FA, DP) |
| `items[].id`, `codigo`, `descricao` | `id`, `code`, `description` |
| `items[].fator` | `factor` (número) |
| `items[].categoria`, `sinal` | `category`, `sign` (`null` sem natureza) |
| `items[].resumo_codigo`, `resumo` | `summaryCode`, `summary` |
| `items[].folha`, `gera_resumo` | `payroll`, `generatesSummary` |

### GET um evento / POST / PUT (corpo)

| Antes (`evento`) | Agora | Validação (422, mesma mensagem) |
|---|---|---|
| `{ ok, evento }` | o objeto direto | inexistente: 400 → **404** "Evento não encontrado." |
| `codigo` | `code` | maior que 0; único entre os não excluídos |
| `descricao` | `description` | obrigatória, gravada com até 100 |
| `fator` (texto `"1,60"` aceito) | `factor` (número) | 0 a 99; vazio = 0 |
| `categoria` | `category` | `DN`, `NN`, `DE`, `DC`, `FA`, `DP` ou vazio ("Natureza inválida.") |
| `dsrHorista`, `dsrMensalista`, `dsrEstagiario`, `dsrProfessor` | `hourlyDsr`, `monthlyDsr`, `internDsr`, `teacherDsr` | |
| `espelho`, `espelhoTexto` | `mirror`, `mirrorText` | com `mirror`, texto obrigatório; gravado com até 30 |
| `web`, `monetario`, `atestado` | `web`, `monetary`, `medicalCertificate` | |
| `resumoId` | `summaryId` | evento de resumo ativo ("Evento de resumo/folha não encontrado.") |

Resposta: `{ ok, id, mensagem }` → `{ id, message }` (DELETE só `message`). PUT de evento inexistente: antes gravava a natureza
de um id que não existe; agora **404**. Regras: 400 → **422**. Código duplicado no banco (corrida): 409 → **409** `DUPLICATED`
"Registro duplicado." (antes "Já existe um evento com esse código."; a checagem antes de gravar continua com a mensagem de antes).

### Eventos de resumo/folha

| Antes | Agora |
|---|---|
| `{ ok, items }` | `[ ... ]` |
| `id`, `codigo`, `descricao` | `id`, `code`, `description` |
| `gera_resumo` (GET) / `geraResumo` (POST) | `generatesSummary` |
| `folha` | `payroll` |
| POST resposta `{ ok, id, mensagem }` | `{ id, message }` |

## O que muda para quem consome

- Painel (etapa 3): `registrations/Events.tsx`, `EditEvent.tsx`, `EditSummary.tsx`, `useEventEditor.ts`.
- Planilhas (aba "eventos"): já usa o contrato novo (colunas da planilha iguais).
- Log de alterações: `ApiLog.TABLES` com `/api/registrations/eventRegistrations/{id}` (módulo `API_CADASTRO`).
