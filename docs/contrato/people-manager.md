# Contrato: Gestor de pessoas (PE-13; grupo ACESSO, ml-7 etapa 2)

Regras gerais do contrato novo: [calendars.md](calendars.md#regras-gerais-do-contrato-novo-valem-para-todo-módulo-migrado).

Código: `controllers/PeopleManagerController`, `services/peoplemanager/PeopleManagerService`,
`dao/peoplemanager/PeopleManagerDAO`, `dtos/peoplemanager/*`, `model/PeopleManagerGrant`. O cadastro do rosto
(`POST /api/sync/faces/registration`, módulo de pessoas) confere a liberação chamando direto
`PeopleManagerService.registrationGrant` (`services/persons/DeviceAccessService`). O escopo de empresa é o
`CompanyScopeService` de todos os módulos.

Quem pode: painel `ROLE_PEOPLE_MANAGER_READ`/`WRITE` (todo usuário do painel, com o escopo de empresa conferido no service);
aparelho `ROLE_DEVICE` (rotas em `SecurityConfiguration.DEVICE_ROUTES`). Aparelho nas rotas do painel e painel nas do
aparelho: 403 (`DEVICE_ROUTE_FORBIDDEN` / `FORBIDDEN`; antes "Só pelo painel." / "somente aparelho").

## Rotas

| Método | Rota antiga | Rota nova | Papel |
|---|---|---|---|
| GET | `/api/persons/:pk/people-manager` | **`/api/persons/{id}/peopleManager`** | `ROLE_PEOPLE_MANAGER_READ` |
| POST | `/api/persons/:pk/people-manager` | **PUT** `/api/persons/{id}/peopleManager` | `ROLE_PEOPLE_MANAGER_WRITE` |
| POST | `/api/app/persons/manager` | igual | `ROLE_DEVICE` |
| POST | `/api/app/persons/list` | igual | `ROLE_DEVICE` |
| POST | `/api/app/persons/photo` | igual | `ROLE_DEVICE` |
| POST | `/api/sync/faces/remove` | igual | `ROLE_DEVICE` |

## Campos

### Painel

| Antes | Agora |
|---|---|
| GET `{ ok, gestor }` | `{ manager }` |
| POST corpo `{ gestor }` | PUT corpo `{ manager }` (obrigatório: 400 `INVALID_FIELDS`) |
| `{ ok, gestor, mensagem }` | `{ manager, message }` (mesmos textos) |
| 404 "Colaborador não encontrado." | 404 `NOT_FOUND` (igual) |
| colaborador de outra empresa: 403 (escopo) | 403 `COMPANY_FORBIDDEN` (mesma mensagem) |

### Aparelho

| Rota | Antes | Agora |
|---|---|---|
| manager | corpo `{ pk }` + `X-Colaborador` do gestor | `{ employeeId }` + `X-Colaborador` (igual) |
| | `{ ok, grant, expira, nome }` | `{ grant, expiresAt, name }` (7 dias) |
| | 403 `{ credencialColaborador: true }` "Reconheça o rosto do gestor..." | 403 `EMPLOYEE_CREDENTIAL_REQUIRED` (mesma mensagem) |
| | 403 "Só quem é gestor de pessoas altera pessoas pelo app..." | 403 `NOT_A_PEOPLE_MANAGER` (mesma) |
| list | corpo `{ grant }` → `{ ok, items }` | `{ grant }` → array |
| | `items[].PK_ID_HS_TB_01170` (texto), `NOME`, `CRACHA`, `FOLHA`, `CARGO`, `HAS_FACE` (0/1), `HAS_DESCRIPTOR` (0/1) | `id` (número), `name`, `badge`, `payrollCode`, `jobTitle`, `hasFace`, `hasDescriptor` (booleanos) |
| photo | corpo `{ grant, pk }` → `{ ok, foto }` | `{ grant, employeeId }` → `{ photo }` (JPEG 96 px em data URI) |
| | 404 "Sem foto." | 404 `NOT_FOUND` (igual) |
| faces/remove | corpo `{ grant, pk }` → `{ ok, updated }` | `{ grant, employeeId }` → `{ updated }` |

Liberação inválida (todas as rotas do aparelho com `grant`):

| Antes | Agora |
|---|---|
| `{ ok:false, erroGrant:true, error }` 401/403 | 401/403 `GRANT_INVALID` (mesmas mensagens: inválida, de outra base, vencida, não é mais gestor, usuário do RH desativado) — o app pede outra liberação quando vê esse código |

`POST /api/sync/faces/registration` (contrato de pessoas) responde os mesmos códigos (`GRANT_INVALID`, `NOT_FOUND`, `COMPANY_FORBIDDEN`).

## Banco

`pessoas_gestor_api` (base) e `faces_grants_api` (master, a mesma tabela da liberação do RH), `hs_tb_01170`, `hs_tb_01160`,
`faces` por jOOQ. `ds_empresas` continua uma lista JSON de números.

## O que muda para quem consome

- Painel (etapa 3): `web/src/components/persons/PersonManagers.tsx` (marcar/desmarcar).
- App (etapa 3): `mobile/hooks/useHrPeople.ts`, `hooks/useHrFaceCapture.ts`, `components/hr/Thumbnail.tsx`.
- `tools/teste`: caso 19 no contrato novo.
