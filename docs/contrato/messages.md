# Contrato: Mensagens para o colaborador no app (ml-7, etapa 2)

Formato e regras gerais: [calendars.md](calendars.md).

Código: `controllers/MessagesController` (só lê o pedido e chama o service: a regra que estava no controller foi para
`services/messages/MessagesService`), `dao/messages/MessagesDAO`, `dtos/messages/*`, `enums/MessageMode`. Tabela
`msg_pessoas_api` (Flyway `db/base/V5`; o `CREATE TABLE` em tempo de requisição já tinha saído), sem mudança.

Papéis:
- painel (cadastro de pessoas): `ROLE_PERSONS_READ` (GET) e `ROLE_PERSONS_WRITE` (POST/DELETE); aparelho: 403 `DEVICE_ROUTE_FORBIDDEN`;
- app: `ROLE_DEVICE` ou `ROLE_USER` (como antes, aparelho e sessão do painel alcançam); as duas rotas estão em
  `SecurityConfiguration.DEVICE_ROUTES`.

Escopo: o colaborador tem de estar nas empresas do usuário (403 `COMPANY_FORBIDDEN`). No app, a credencial do colaborador
(`X-Colaborador`) tem de cobrir o `personId` (403 `EMPLOYEE_CREDENTIAL`, "Reconheça o rosto de novo para ver ou pedir algo
deste colaborador.") e o aparelho com empresas definidas só alcança colaboradores delas.

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/persons/:pk/messages` | `/api/persons/{personId}/messages` | `ROLE_PERSONS_READ` |
| POST | `/api/persons/:pk/messages` | `/api/persons/{personId}/messages` (**201**) | `ROLE_PERSONS_WRITE` |
| DELETE | `/api/persons/messages/:id` | `/api/persons/messages/{id}` (**204**) | `ROLE_PERSONS_WRITE` |
| GET | `/api/app/messages?pk=` | `/api/app/messages?personId=` | `ROLE_DEVICE`, `ROLE_USER` |
| POST | `/api/app/messages/:id/read` | `/api/app/messages/{id}/read` (**204**) | `ROLE_DEVICE`, `ROLE_USER` |

## Campos

### Mensagem (GET do cadastro → array; `item` do POST)

| Antes | Agora |
|---|---|
| `{ ok, items }` | `[ ... ]` (as 100 últimas, ativas primeiro) |
| `id`, `texto` | `id`, `text` |
| `modo` (`uma_vez` \| `sempre`) | `mode` (`once` \| `always`; o banco continua com o valor antigo até o renome) |
| `inicio`, `fim` | `start`, `end` (`aaaa-mm-dd` ou `null`) |
| `ativo` | `active` |
| `criado`, `por` | `createdAt` (data e hora local, sem fuso), `createdBy` |
| `lida`, `exibicoes` | `readAt`, `views` |
| `duracao` | `durationSeconds` |

### POST (corpo)

| Antes | Agora | Regra |
|---|---|---|
| `texto` | `text` | obrigatório (400 → **422** "Escreva a mensagem."), gravado com até 600 |
| `modo` | `mode` | `once`; qualquer outro = `always` |
| `inicio`, `fim` | `start`, `end` | `aaaa-mm-dd`; inválido = período aberto; início depois do fim: 400 → **422** (mesma mensagem) |
| `duracao` | `durationSeconds` | 3 a 120; vazio/0 = 10 |
| resposta `{ ok, item, mensagem }` | `{ item, message }` | |

O autor gravado é o login da sessão (como antes).

### DELETE / app

- DELETE: `{ ok:true }` → **204** sem corpo; inexistente: 404 "Mensagem não encontrada." (igual).
- Colaborador inexistente: 404 "Colaborador não encontrado." (igual); de outra empresa: 403 "Sem acesso a este colaborador." (igual).
- GET app: parâmetro `pk` → `personId` (sem ele: 400 "pk obrigatório." → **400** `INVALID_FIELDS`, `errors.personId`);
  `{ ok, items: [ { id, texto, modo, duracao } ] }` → `[ { id, text, mode, durationSeconds } ]`.
- POST lida: `{ ok:true }` → **204**.

## O que muda para quem consome

- Painel (etapa 3): `persons/useAppMessages.ts`.
- App (etapa 3, APK 3.2.0): `mobile/api/timeClock.ts` (`/api/app/messages?personId=`, campos novos, 204 na leitura).
- `tools/teste`: `casos/18-credencial-colaborador.js` usa `personId`; `casos/14-matriz-rotas.js` sem mudança (mesmos caminhos).
